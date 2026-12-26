package com.deep.dive.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.deep.dive.agent.AgentSessionManager
import com.deep.dive.ai.AIProviderManager
import com.deep.dive.ai.ProviderStatusSnapshot
import com.deep.dive.core.AppPreferences
import com.deep.dive.domain.model.AIProviderType
import com.deep.dive.domain.model.SpeechLanguage
import com.deep.dive.domain.model.UserSettings
import com.deep.dive.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Stable form state owned by [SettingsViewModel] so inputs never disappear across
 * recompositions, tab navigation, provider switching, Save, Test, or async responses.
 */
data class ProviderFormState(
    val usernameInput: String = "",
    val groqKeyInput: String = "",
    val groqModelInput: String = "openai/gpt-oss-120b",
    val geminiKeyInput: String = "",
    val geminiModelInput: String = "gemini-2.0-flash"
)

/**
 * ViewModel backing the Settings screen: AI providers, encrypted keys, voice, agent, permissions,
 * and local-only display name.
 */
class SettingsViewModel(
    private val preferences: AppPreferences,
    private val historyRepository: HistoryRepository,
    private val sessionManager: AgentSessionManager,
    private val aiProviderManager: AIProviderManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettings()
        )

    private val _isHydrated = MutableStateFlow(false)
    val isHydrated: StateFlow<Boolean> = _isHydrated.asStateFlow()

    /** Shared single source of truth observed by both Settings and the agent. */
    val providerStatuses: StateFlow<Map<AIProviderType, ProviderStatusSnapshot>> =
        aiProviderManager.providerStatuses

    private val _formState = MutableStateFlow(ProviderFormState())
    val formState: StateFlow<ProviderFormState> = _formState.asStateFlow()

    init {
        // Hydrate persisted values once so async DataStore emissions never clobber user typing
        viewModelScope.launch {
            val saved = preferences.settingsFlow.first()
            _formState.update { current ->
                current.copy(
                    usernameInput = saved.username,
                    groqModelInput = saved.groqModel,
                    geminiModelInput = saved.geminiModel
                )
            }
            _isHydrated.value = true
        }
    }

    fun updateUsernameInput(value: String) {
        if (value.length <= AppPreferences.MAX_USERNAME_LENGTH) {
            _formState.update { it.copy(usernameInput = value) }
        }
    }

    fun saveUsername(name: String) {
        val cleaned = name.trim().take(AppPreferences.MAX_USERNAME_LENGTH)
        if (cleaned.isEmpty()) return
        _formState.update { it.copy(usernameInput = cleaned) }
        viewModelScope.launch { preferences.setUsername(cleaned) }
    }

    fun updateGroqKeyInput(value: String) {
        _formState.update { it.copy(groqKeyInput = value) }
    }

    fun updateGeminiKeyInput(value: String) {
        _formState.update { it.copy(geminiKeyInput = value) }
    }

    fun updateGroqModelInput(value: String) {
        _formState.update { it.copy(groqModelInput = value) }
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { preferences.setGroqModel(trimmed) }
        }
    }

    fun updateGeminiModelInput(value: String) {
        _formState.update { it.copy(geminiModelInput = value) }
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { preferences.setGeminiModel(trimmed) }
        }
    }

    fun setActiveProvider(provider: AIProviderType) {
        viewModelScope.launch { preferences.setActiveProvider(provider) }
    }

    fun saveApiKey(provider: AIProviderType) {
        val raw = when (provider) {
            AIProviderType.GROQ -> _formState.value.groqKeyInput
            AIProviderType.GEMINI -> _formState.value.geminiKeyInput
        }
        // Never overwrite an existing saved key with an empty field
        if (raw.isBlank()) return
        aiProviderManager.onApiKeySaved(provider, raw)
    }

    fun deleteApiKey(provider: AIProviderType) {
        aiProviderManager.onApiKeyDeleted(provider)
        _formState.update { current ->
            when (provider) {
                AIProviderType.GROQ -> current.copy(groqKeyInput = "")
                AIProviderType.GEMINI -> current.copy(geminiKeyInput = "")
            }
        }
    }

    fun testConnection(provider: AIProviderType) {
        val form = _formState.value
        val model = when (provider) {
            AIProviderType.GROQ -> form.groqModelInput.trim()
            AIProviderType.GEMINI -> form.geminiModelInput.trim()
        }
        val keyOverride = when (provider) {
            AIProviderType.GROQ -> form.groqKeyInput.trim().takeIf { it.isNotEmpty() }
            AIProviderType.GEMINI -> form.geminiKeyInput.trim().takeIf { it.isNotEmpty() }
        }

        // Persist model ID before testing so it survives restarts
        if (model.isNotEmpty()) {
            viewModelScope.launch {
                when (provider) {
                    AIProviderType.GROQ -> preferences.setGroqModel(model)
                    AIProviderType.GEMINI -> preferences.setGeminiModel(model)
                }
            }
        }

        viewModelScope.launch {
            aiProviderManager.testConnection(
                type = provider,
                model = model,
                apiKeyOverride = keyOverride
            )
        }
    }

    fun setSpeechLanguage(language: SpeechLanguage) {
        viewModelScope.launch { preferences.setSpeechLanguage(language) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setTtsEnabled(enabled) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferences.setSpeechRate(rate) }
    }

    fun setSpeechVolume(volume: Float) {
        viewModelScope.launch { preferences.setSpeechVolume(volume) }
    }

    fun setStartOnLaunch(enabled: Boolean) {
        viewModelScope.launch { preferences.setStartOnLaunch(enabled) }
    }

    fun setVoiceFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setVoiceFeedbackEnabled(enabled) }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setFloatingOverlayEnabled(enabled) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyRepository.clearAll() }
    }

    fun refreshSpeechStatus() {
        sessionManager.refreshRecognitionAvailability()
    }

    class Factory(
        private val preferences: AppPreferences,
        private val historyRepository: HistoryRepository,
        private val sessionManager: AgentSessionManager,
        private val aiProviderManager: AIProviderManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                preferences = preferences,
                historyRepository = historyRepository,
                sessionManager = sessionManager,
                aiProviderManager = aiProviderManager
            ) as T
        }
    }
}
