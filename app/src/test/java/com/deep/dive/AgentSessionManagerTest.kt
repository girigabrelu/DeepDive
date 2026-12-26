package com.deep.dive

import com.deep.dive.agent.AgentSessionManager
import com.deep.dive.core.AgentState
import com.deep.dive.core.CommandStatus
import com.deep.dive.core.TaskState
import com.deep.dive.domain.agent.FoundationCommandProcessor
import com.deep.dive.domain.model.CommandHistoryItem
import com.deep.dive.domain.model.UserSettings
import com.deep.dive.domain.repository.HistoryRepository
import com.deep.dive.domain.voice.SpeechEvent
import com.deep.dive.domain.voice.SpeechRecognizerEngine
import com.deep.dive.domain.voice.TextToSpeechEngine
import com.deep.dive.domain.voice.TtsEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgentSessionManagerTest {

    private class FakeSpeechEngine(available: Boolean = true) : SpeechRecognizerEngine {
        private val _events = MutableSharedFlow<SpeechEvent>(extraBufferCapacity = 32)
        override val events: SharedFlow<SpeechEvent> = _events.asSharedFlow()

        private val _isAvailable = MutableStateFlow(available)
        override val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

        var startCount = 0
        var cancelCount = 0

        override fun checkAvailability(): Boolean = _isAvailable.value
        override fun setLanguage(languageTag: String) = Unit
        override fun startListening() {
            startCount += 1
        }
        override fun stopListening() = Unit
        override fun cancel() {
            cancelCount += 1
        }
        override fun release() = Unit

        fun emit(event: SpeechEvent) {
            _events.tryEmit(event)
        }
    }

    private class FakeTtsEngine(initialized: Boolean = true) : TextToSpeechEngine {
        private val _events = MutableSharedFlow<TtsEvent>(extraBufferCapacity = 32)
        override val events: SharedFlow<TtsEvent> = _events.asSharedFlow()

        private val _isInitialized = MutableStateFlow(initialized)
        override val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

        val spoken = mutableListOf<String>()
        var stopCount = 0

        override fun initialize() = Unit
        override fun updateConfig(rate: Float, volume: Float) = Unit
        override fun speak(text: String): String {
            spoken += text
            return "utt-${spoken.size}"
        }
        override fun stop() {
            stopCount += 1
        }
        override fun release() = Unit

        fun emit(event: TtsEvent) {
            _events.tryEmit(event)
        }
    }

    private class FakeHistoryRepository : HistoryRepository {
        val records = MutableStateFlow<List<CommandHistoryItem>>(emptyList())

        override fun observeHistory(): Flow<List<CommandHistoryItem>> = records.asStateFlow()

        override suspend fun record(item: CommandHistoryItem): Long {
            val id = (records.value.size + 1).toLong()
            records.value = listOf(item.copy(id = id)) + records.value
            return id
        }

        override suspend fun clearAll() {
            records.value = emptyList()
        }
    }

    @Test
    fun startWithoutMicPermissionMovesToErrorWithoutCrashing() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val speech = FakeSpeechEngine()
        val tts = FakeTtsEngine()
        val history = FakeHistoryRepository()
        val manager = AgentSessionManager(
            speechEngine = speech,
            ttsEngine = tts,
            commandProcessor = FoundationCommandProcessor(),
            historyRepository = history,
            backgroundDispatcher = dispatcher,
            externalScope = backgroundScope
        )
        runCurrent()

        manager.startAgent()
        advanceUntilIdle()

        assertEquals(AgentState.ERROR, manager.state.value.agentState)
        assertFalse(manager.state.value.isSessionActive)
        assertEquals(0, speech.startCount)
        assertNotNull(manager.state.value.errorMessage)
    }

    @Test
    fun fullCommandFlowRecordsHistorySpeaksAndResumesListening() = runTest {
        val dispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)
        val speech = FakeSpeechEngine()
        val tts = FakeTtsEngine()
        val history = FakeHistoryRepository()
        val manager = AgentSessionManager(
            speechEngine = speech,
            ttsEngine = tts,
            commandProcessor = FoundationCommandProcessor(),
            historyRepository = history,
            backgroundDispatcher = dispatcher,
            echoGuardDelayMs = 100L,
            retryDelayMs = 200L,
            maxAutoRetries = 2,
            externalScope = backgroundScope
        )
        runCurrent()

        manager.updateSettings(UserSettings(ttsEnabled = true, voiceFeedbackEnabled = true))
        manager.updateMicPermission(true)
        manager.startAgent()
        runCurrent()

        assertEquals(AgentState.STARTING, manager.state.value.agentState)
        assertTrue(manager.state.value.isSessionActive)

        speech.emit(SpeechEvent.ReadyForSpeech)
        runCurrent()
        assertEquals(AgentState.LISTENING, manager.state.value.agentState)

        speech.emit(SpeechEvent.PartialResult("open"))
        runCurrent()
        assertEquals("open", manager.state.value.partialTranscript)

        speech.emit(SpeechEvent.FinalResult("hello deep dive"))
        runCurrent()

        assertEquals("hello deep dive", manager.state.value.lastCommand)
        assertEquals(TaskState.COMPLETED, manager.state.value.taskState)
        assertEquals(AgentState.SPEAKING, manager.state.value.agentState)
        assertEquals(1, history.records.value.size)
        assertEquals(CommandStatus.COMPLETED, history.records.value.first().status)
        assertEquals(1, tts.spoken.size)

        // Recognizer must have been cancelled before TTS spoke to prevent echo transcription
        assertTrue(speech.cancelCount >= 1)

        val startCountBeforeDone = speech.startCount
        tts.emit(TtsEvent.SpeechDone("utt-1"))
        runCurrent()
        advanceTimeBy(150L)
        runCurrent()

        // Resumes listening after TTS completes and stays active
        assertTrue(manager.state.value.isSessionActive)
        assertEquals(startCountBeforeDone + 1, speech.startCount)
    }

    @Test
    fun recoverableErrorsStopAfterMaxRetriesNoInfiniteLoop() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val speech = FakeSpeechEngine()
        val tts = FakeTtsEngine()
        val history = FakeHistoryRepository()
        val manager = AgentSessionManager(
            speechEngine = speech,
            ttsEngine = tts,
            commandProcessor = FoundationCommandProcessor(),
            historyRepository = history,
            backgroundDispatcher = dispatcher,
            retryDelayMs = 100L,
            maxAutoRetries = 2,
            externalScope = backgroundScope
        )
        runCurrent()

        manager.updateMicPermission(true)
        manager.startAgent()
        advanceUntilIdle()

        // 1st recoverable error -> auto retry 1
        speech.emit(SpeechEvent.Error(code = 7, message = "No match", isRecoverable = true))
        advanceTimeBy(150L)
        advanceUntilIdle()
        assertEquals(2, speech.startCount)

        // 2nd recoverable error -> auto retry 2
        speech.emit(SpeechEvent.Error(code = 7, message = "No match", isRecoverable = true))
        advanceTimeBy(150L)
        advanceUntilIdle()
        assertEquals(3, speech.startCount)

        // 3rd recoverable error -> stops retrying and transitions to ERROR
        speech.emit(SpeechEvent.Error(code = 7, message = "No match", isRecoverable = true))
        advanceTimeBy(500L)
        advanceUntilIdle()
        assertEquals(AgentState.ERROR, manager.state.value.agentState)
        assertEquals(3, speech.startCount)
    }

    @Test
    fun turnOffAgentCancelsSessionAndClearsError() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val speech = FakeSpeechEngine()
        val tts = FakeTtsEngine()
        val history = FakeHistoryRepository()
        val manager = AgentSessionManager(
            speechEngine = speech,
            ttsEngine = tts,
            commandProcessor = FoundationCommandProcessor(),
            historyRepository = history,
            backgroundDispatcher = dispatcher,
            externalScope = backgroundScope
        )

        manager.updateMicPermission(true)
        manager.startAgent()
        advanceUntilIdle()

        manager.turnOffAgent()
        advanceUntilIdle()

        assertEquals(AgentState.OFF, manager.state.value.agentState)
        assertEquals(TaskState.IDLE, manager.state.value.taskState)
        assertFalse(manager.state.value.isSessionActive)
        assertNull(manager.state.value.errorMessage)
        assertTrue(speech.cancelCount >= 1)
        assertTrue(tts.stopCount >= 1)
    }
}
