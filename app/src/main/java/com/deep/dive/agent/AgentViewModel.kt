package com.deep.dive.agent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.deep.dive.core.AppPreferences
import com.deep.dive.domain.model.CommandHistoryItem
import com.deep.dive.domain.model.UserSettings
import com.deep.dive.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel backing the Agent and History screens.
 */
class AgentViewModel(
    private val sessionManager: AgentSessionManager,
    private val historyRepository: HistoryRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    val sessionState: StateFlow<AgentSessionSnapshot> = sessionManager.state

    val settings: StateFlow<UserSettings> = preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettings()
        )

    val historyItems: StateFlow<List<CommandHistoryItem>> = historyRepository
        .observeHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private var launchAutoStartEvaluated = false

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { updated ->
                sessionManager.updateSettings(updated)
            }
        }
    }

    fun evaluateAutoStartOnLaunch(hasMicPermission: Boolean, onAutoStart: () -> Unit) {
        sessionManager.updateMicPermission(hasMicPermission)
        if (launchAutoStartEvaluated) return
        launchAutoStartEvaluated = true

        if (hasMicPermission) {
            viewModelScope.launch {
                val current = preferences.settingsFlow.first()
                if (current.startOnLaunch && !sessionManager.state.value.isSessionActive) {
                    onAutoStart()
                }
            }
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        sessionManager.updateMicPermission(granted)
    }

    fun onStartAgent() = sessionManager.startAgent()

    fun onRestartListening() = sessionManager.restartListening()

    fun onTurnOffAgent() = sessionManager.turnOffAgent()

    fun onStopSpeaking() = sessionManager.stopSpeaking()

    fun onConfirmPendingAction() = sessionManager.confirmPendingAction()

    fun onCancelPendingConfirmation() = sessionManager.cancelPendingConfirmation()

    fun onActivityResume() = sessionManager.onActivityResume()

    fun onClearHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }

    class Factory(
        private val sessionManager: AgentSessionManager,
        private val historyRepository: HistoryRepository,
        private val preferences: AppPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AgentViewModel(sessionManager, historyRepository, preferences) as T
        }
    }
}
