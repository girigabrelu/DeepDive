package com.deep.dive.agent

import com.deep.dive.automation.ActionPlan
import com.deep.dive.automation.ConfirmationType
import com.deep.dive.core.AgentState
import com.deep.dive.core.CommandStatus
import com.deep.dive.core.TaskState
import com.deep.dive.domain.agent.CommandProcessor
import com.deep.dive.domain.model.CommandHistoryItem
import com.deep.dive.domain.model.UserSettings
import com.deep.dive.domain.repository.HistoryRepository
import com.deep.dive.domain.voice.SpeechEvent
import com.deep.dive.domain.voice.SpeechRecognizerEngine
import com.deep.dive.domain.voice.TextToSpeechEngine
import com.deep.dive.domain.voice.TtsEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Immutable snapshot of the voice agent session shared by the main Activity,
 * Settings screen, ForegroundService notification, and floating overlay card.
 */
data class AgentSessionSnapshot(
    val agentState: AgentState = AgentState.OFF,
    val taskState: TaskState = TaskState.IDLE,
    val isSessionActive: Boolean = false,
    val hasMicPermission: Boolean = false,
    val isRecognitionAvailable: Boolean = true,
    val isTtsReady: Boolean = false,
    val partialTranscript: String = "",
    val lastCommand: String = "",
    val currentTask: String = "",
    val lastResponse: String = "",
    val errorMessage: String? = null,
    val pendingConfirmation: PendingConfirmation? = null,
    val pendingDeleteConfirmation: Boolean = false
)

/**
 * Central state coordinator for DEEP-DIVE V1 autonomous voice sessions.
 *
 * Key invariants:
 * - Individual task completion or failure (including invalid AI JSON, missing apps, or
 *   recoverable accessibility errors) NEVER turns off the agent session.
 * - Only explicit [turnOffAgent] stops the session.
 * - Speech recognition is always stopped before TTS speaks to prevent echo transcription.
 */
class AgentSessionManager(
    private val speechEngine: SpeechRecognizerEngine,
    private val ttsEngine: TextToSpeechEngine,
    private val commandProcessor: CommandProcessor,
    private val historyRepository: HistoryRepository,
    private val taskSessionManager: TaskSessionManager? = null,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val echoGuardDelayMs: Long = 350L,
    private val retryDelayMs: Long = 1200L,
    private val maxAutoRetries: Int = 2,
    externalScope: CoroutineScope? = null
) {
    private val ownsScope = externalScope == null
    private val scope = externalScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(
        AgentSessionSnapshot(
            isRecognitionAvailable = speechEngine.isAvailable.value,
            isTtsReady = ttsEngine.isInitialized.value
        )
    )
    val state: StateFlow<AgentSessionSnapshot> = _state.asStateFlow()

    @Volatile
    private var currentSettings: UserSettings = UserSettings()

    @Volatile
    private var taskCancelled = false

    private var consecutiveRetries = 0
    private var pendingResumeJob: Job? = null
    private var activeTaskJob: Job? = null
    private var activeUtteranceId: String? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null

    init {
        scope.launch {
            speechEngine.isAvailable.collect { available ->
                _state.update { it.copy(isRecognitionAvailable = available) }
            }
        }
        scope.launch {
            ttsEngine.isInitialized.collect { ready ->
                _state.update { it.copy(isTtsReady = ready) }
            }
        }
        scope.launch {
            speechEngine.events.collect { handleSpeechEvent(it) }
        }
        scope.launch {
            ttsEngine.events.collect { handleTtsEvent(it) }
        }
        ttsEngine.initialize()
    }

    fun updateSettings(settings: UserSettings) {
        currentSettings = settings
        speechEngine.setLanguage(settings.speechLanguage.tag)
        ttsEngine.updateConfig(settings.speechRate, settings.speechVolume)
        if (!settings.ttsEnabled) {
            ttsEngine.stop()
        }
    }

    fun updateMicPermission(granted: Boolean) {
        val wasGranted = _state.value.hasMicPermission
        _state.update { it.copy(hasMicPermission = granted) }

        if (!granted && _state.value.isSessionActive) {
            cancelPendingResume()
            speechEngine.cancel()
            ttsEngine.stop()
            _state.update {
                it.copy(
                    agentState = AgentState.ERROR,
                    taskState = TaskState.FAILED,
                    isSessionActive = false,
                    partialTranscript = "",
                    errorMessage = "Microphone permission was revoked. Grant permission to restart DeepDive."
                )
            }
        } else if (granted && !wasGranted) {
            if (_state.value.agentState == AgentState.ERROR &&
                _state.value.errorMessage?.contains("permission", ignoreCase = true) == true
            ) {
                _state.update {
                    it.copy(
                        agentState = AgentState.OFF,
                        taskState = TaskState.IDLE,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun refreshRecognitionAvailability(): Boolean {
        val available = speechEngine.checkAvailability()
        _state.update { it.copy(isRecognitionAvailable = available) }
        return available
    }

    fun startAgent() {
        cancelPendingResume()
        consecutiveRetries = 0
        taskCancelled = false

        if (!_state.value.hasMicPermission) {
            _state.update {
                it.copy(
                    agentState = AgentState.ERROR,
                    taskState = TaskState.IDLE,
                    isSessionActive = false,
                    errorMessage = "Microphone permission is required to start DeepDive."
                )
            }
            return
        }

        if (!refreshRecognitionAvailability()) {
            _state.update {
                it.copy(
                    agentState = AgentState.ERROR,
                    taskState = TaskState.IDLE,
                    isSessionActive = false,
                    errorMessage = "Speech recognition is not available on this device."
                )
            }
            return
        }

        if (!ttsEngine.isInitialized.value) {
            ttsEngine.initialize()
        }

        ttsEngine.stop()
        activeUtteranceId = null

        _state.update {
            it.copy(
                agentState = AgentState.STARTING,
                taskState = TaskState.IDLE,
                isSessionActive = true,
                partialTranscript = "",
                currentTask = "",
                errorMessage = null,
                pendingConfirmation = null,
                pendingDeleteConfirmation = false
            )
        }

        speechEngine.startListening()
    }

    fun restartListening() {
        if (!_state.value.hasMicPermission) {
            _state.update {
                it.copy(
                    agentState = AgentState.ERROR,
                    isSessionActive = false,
                    errorMessage = "Microphone permission is required to listen."
                )
            }
            return
        }

        if (!refreshRecognitionAvailability()) {
            _state.update {
                it.copy(
                    agentState = AgentState.ERROR,
                    isSessionActive = false,
                    errorMessage = "Speech recognition is not available on this device."
                )
            }
            return
        }

        cancelPendingResume()
        consecutiveRetries = 0
        ttsEngine.stop()
        activeUtteranceId = null

        _state.update {
            it.copy(
                agentState = AgentState.STARTING,
                isSessionActive = true,
                partialTranscript = "",
                errorMessage = null
            )
        }

        speechEngine.startListening()
    }

    fun turnOffAgent() {
        taskCancelled = true
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        activeTaskJob?.cancel()
        activeTaskJob = null
        cancelPendingResume()
        consecutiveRetries = 0
        activeUtteranceId = null
        speechEngine.cancel()
        ttsEngine.stop()

        _state.update {
            it.copy(
                agentState = AgentState.OFF,
                taskState = if (it.taskState in setOf(TaskState.PLANNING, TaskState.EXECUTING, TaskState.VERIFYING)) {
                    TaskState.CANCELLED
                } else {
                    TaskState.IDLE
                },
                isSessionActive = false,
                partialTranscript = "",
                currentTask = "",
                errorMessage = null,
                pendingConfirmation = null,
                pendingDeleteConfirmation = false
            )
        }
    }

    fun confirmPendingAction() {
        confirmationDeferred?.complete(true)
        confirmationDeferred = null
        _state.update { it.copy(pendingConfirmation = null, pendingDeleteConfirmation = false) }
    }

    fun cancelPendingConfirmation() {
        taskCancelled = true
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        _state.update { it.copy(pendingConfirmation = null, pendingDeleteConfirmation = false) }
    }

    fun stopSpeaking() {
        activeUtteranceId = null
        ttsEngine.stop()
        if (_state.value.isSessionActive && _state.value.agentState == AgentState.SPEAKING) {
            scheduleResumeListening(echoGuardDelayMs)
        }
    }

    /**
     * Activity leaving foreground does NOT terminate the agent session when the
     * foreground service is active.
     */
    fun onActivityResume() {
        refreshRecognitionAvailability()
    }

    private fun handleSpeechEvent(event: SpeechEvent) {
        when (event) {
            SpeechEvent.ReadyForSpeech -> {
                if (_state.value.isSessionActive) {
                    _state.update {
                        it.copy(
                            agentState = AgentState.LISTENING,
                            errorMessage = null
                        )
                    }
                }
            }

            SpeechEvent.BeginningOfSpeech -> {
                if (_state.value.isSessionActive) {
                    _state.update { it.copy(agentState = AgentState.LISTENING) }
                }
            }

            SpeechEvent.EndOfSpeech -> Unit

            is SpeechEvent.PartialResult -> {
                if (_state.value.isSessionActive && _state.value.agentState != AgentState.SPEAKING) {
                    _state.update {
                        it.copy(
                            agentState = AgentState.LISTENING,
                            partialTranscript = event.text
                        )
                    }
                }
            }

            is SpeechEvent.FinalResult -> {
                if (!_state.value.isSessionActive ||
                    _state.value.agentState == AgentState.SPEAKING ||
                    _state.value.agentState == AgentState.EXECUTING
                ) {
                    return
                }
                consecutiveRetries = 0
                val command = event.text.trim()
                if (command.isEmpty()) {
                    handleRecoverableError("No speech text was recognized.")
                    return
                }
                processCommand(command)
            }

            is SpeechEvent.Error -> {
                if (!_state.value.isSessionActive ||
                    _state.value.agentState == AgentState.SPEAKING ||
                    _state.value.agentState == AgentState.EXECUTING
                ) {
                    return
                }
                if (event.isRecoverable) {
                    handleRecoverableError(event.message)
                } else {
                    cancelPendingResume()
                    _state.update {
                        it.copy(
                            agentState = AgentState.ERROR,
                            taskState = TaskState.FAILED,
                            partialTranscript = "",
                            errorMessage = event.message
                        )
                    }
                }
            }
        }
    }

    private fun handleRecoverableError(message: String) {
        if (consecutiveRetries < maxAutoRetries) {
            consecutiveRetries += 1
            _state.update {
                it.copy(
                    agentState = AgentState.LISTENING,
                    partialTranscript = "",
                    errorMessage = "$message (Retry $consecutiveRetries/$maxAutoRetries)"
                )
            }
            scheduleResumeListening(retryDelayMs)
        } else {
            consecutiveRetries = 0
            _state.update {
                it.copy(
                    agentState = AgentState.ERROR,
                    taskState = TaskState.IDLE,
                    partialTranscript = "",
                    errorMessage = "$message Tap Restart Listening to try again."
                )
            }
        }
    }

    private fun processCommand(command: String) {
        // Stop recognizer before planning/speaking to avoid echo transcription
        speechEngine.cancel()
        taskCancelled = false

        _state.update {
            it.copy(
                agentState = AgentState.PROCESSING,
                taskState = TaskState.PLANNING,
                lastCommand = command,
                currentTask = "Planning...",
                partialTranscript = "",
                errorMessage = null
            )
        }

        activeTaskJob?.cancel()
        activeTaskJob = scope.launch(backgroundDispatcher) {
            val outcome = if (taskSessionManager != null) {
                taskSessionManager.executeCommand(
                    command = command,
                    settings = currentSettings,
                    onTaskState = { taskState, taskDescription ->
                        _state.update { snapshot ->
                            snapshot.copy(
                                agentState = when (taskState) {
                                    TaskState.PLANNING -> AgentState.PROCESSING
                                    TaskState.EXECUTING, TaskState.VERIFYING -> AgentState.EXECUTING
                                    else -> snapshot.agentState
                                },
                                taskState = taskState,
                                currentTask = taskDescription
                            )
                        }
                    },
                    onCountdownUpdate = { pending ->
                        _state.update { it.copy(pendingConfirmation = pending) }
                    },
                    isCancelled = { taskCancelled || !_state.value.isSessionActive },
                    awaitConfirmation = { plan -> awaitSafetyConfirmation(plan) }
                )
            } else {
                val res = commandProcessor.process(command)
                TaskExecutionOutcome(res.responseText, res.status)
            }

            // Record history off the main thread
            try {
                historyRepository.record(
                    CommandHistoryItem(
                        command = command,
                        response = outcome.responseText,
                        timestamp = System.currentTimeMillis(),
                        status = outcome.status
                    )
                )
            } catch (_: Exception) {
                // Keep session alive even if DB write fails
            }

            val finalTaskState = when (outcome.status) {
                CommandStatus.COMPLETED -> TaskState.COMPLETED
                CommandStatus.FAILED -> TaskState.FAILED
                CommandStatus.CANCELLED -> TaskState.CANCELLED
            }

            if (!_state.value.isSessionActive) {
                _state.update {
                    it.copy(
                        lastResponse = outcome.responseText,
                        taskState = finalTaskState,
                        pendingConfirmation = null,
                        pendingDeleteConfirmation = false
                    )
                }
                return@launch
            }

            val shouldSpeak = currentSettings.ttsEnabled &&
                currentSettings.voiceFeedbackEnabled &&
                ttsEngine.isInitialized.value

            if (shouldSpeak) {
                _state.update {
                    it.copy(
                        agentState = AgentState.SPEAKING,
                        taskState = finalTaskState,
                        currentTask = "",
                        lastResponse = outcome.responseText,
                        errorMessage = if (outcome.status == CommandStatus.FAILED) outcome.responseText else null
                    )
                }
                val utteranceId = ttsEngine.speak(outcome.responseText)
                if (utteranceId != null) {
                    activeUtteranceId = utteranceId
                } else {
                    scheduleResumeListening(echoGuardDelayMs)
                }
            } else {
                _state.update {
                    it.copy(
                        taskState = finalTaskState,
                        currentTask = "",
                        lastResponse = outcome.responseText,
                        errorMessage = if (outcome.status == CommandStatus.FAILED) outcome.responseText else null
                    )
                }
                scheduleResumeListening(echoGuardDelayMs)
            }
        }
    }

    private suspend fun awaitSafetyConfirmation(plan: ActionPlan): Boolean {
        val label = plan.confirmationTarget.ifBlank { plan.summary }
        if (plan.confirmationType == ConfirmationType.SEND_MESSAGE) {
            // 3-second floating countdown with CANCEL button
            val deferred = CompletableDeferred<Boolean>()
            confirmationDeferred = deferred
            for (sec in 3 downTo 1) {
                if (deferred.isCompleted || taskCancelled || !_state.value.isSessionActive) {
                    return false
                }
                _state.update {
                    it.copy(
                        pendingConfirmation = PendingConfirmation(
                            type = ConfirmationType.SEND_MESSAGE,
                            description = "Sending: $label",
                            secondsRemaining = sec
                        )
                    )
                }
                delay(1_000L)
            }
            val cancelled = deferred.isCompleted && !deferred.await()
            confirmationDeferred = null
            _state.update { it.copy(pendingConfirmation = null) }
            return !cancelled && !taskCancelled && _state.value.isSessionActive
        } else {
            // Explicit confirmation required for DELETE actions
            val deferred = CompletableDeferred<Boolean>()
            confirmationDeferred = deferred
            _state.update {
                it.copy(
                    pendingConfirmation = PendingConfirmation(
                        type = ConfirmationType.DELETE,
                        description = "Confirm delete: $label",
                        secondsRemaining = 0
                    ),
                    pendingDeleteConfirmation = true
                )
            }
            val approved = deferred.await()
            confirmationDeferred = null
            _state.update { it.copy(pendingConfirmation = null, pendingDeleteConfirmation = false) }
            return approved
        }
    }

    private fun handleTtsEvent(event: TtsEvent) {
        when (event) {
            TtsEvent.Ready -> _state.update { it.copy(isTtsReady = true) }
            is TtsEvent.SpeechStarted -> Unit
            is TtsEvent.SpeechDone -> {
                if (event.utteranceId == activeUtteranceId || activeUtteranceId == null) {
                    activeUtteranceId = null
                    if (_state.value.isSessionActive) {
                        scheduleResumeListening(echoGuardDelayMs)
                    }
                }
            }
            is TtsEvent.Error -> {
                activeUtteranceId = null
                _state.update { it.copy(errorMessage = event.message) }
                if (_state.value.isSessionActive) {
                    scheduleResumeListening(echoGuardDelayMs)
                }
            }
        }
    }

    private fun scheduleResumeListening(delayMs: Long) {
        cancelPendingResume()
        pendingResumeJob = scope.launch {
            delay(delayMs)
            val snapshot = _state.value
            if (snapshot.isSessionActive &&
                snapshot.hasMicPermission &&
                snapshot.isRecognitionAvailable
            ) {
                _state.update {
                    it.copy(
                        agentState = AgentState.STARTING,
                        partialTranscript = ""
                    )
                }
                speechEngine.startListening()
            }
        }
    }

    private fun cancelPendingResume() {
        pendingResumeJob?.cancel()
        pendingResumeJob = null
    }

    fun release() {
        cancelPendingResume()
        activeTaskJob?.cancel()
        speechEngine.release()
        ttsEngine.release()
        if (ownsScope) {
            (scope.coroutineContext[Job])?.cancel()
        }
    }
}
