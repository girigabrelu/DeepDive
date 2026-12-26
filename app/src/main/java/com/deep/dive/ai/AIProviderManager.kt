package com.deep.dive.ai

import com.deep.dive.domain.model.AIProviderType
import com.deep.dive.domain.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Single shared source of truth for AI provider routing AND connection status.
 * Both Settings and the autonomous agent observe [providerStatuses], so a successful
 * real agent request automatically clears stale test errors and updates CONNECTED status.
 *
 * Never silently falls back to a different provider on failure.
 */
class AIProviderManager(
    private val keyStore: SecureKeyStore,
    private val groqProvider: AIProvider = GroqAIProvider(),
    private val geminiProvider: AIProvider = GeminiAIProvider()
) {
    private val _providerStatuses = MutableStateFlow(
        mapOf(
            AIProviderType.GROQ to initialSnapshot(AIProviderType.GROQ),
            AIProviderType.GEMINI to initialSnapshot(AIProviderType.GEMINI)
        )
    )
    val providerStatuses: StateFlow<Map<AIProviderType, ProviderStatusSnapshot>> =
        _providerStatuses.asStateFlow()

    private fun initialSnapshot(type: AIProviderType): ProviderStatusSnapshot {
        val masked = keyStore.getMaskedPreview(type)
        val hasKey = masked != "Not configured"
        return ProviderStatusSnapshot(
            provider = type,
            state = if (hasKey) ProviderConnectionState.CONFIGURED else ProviderConnectionState.NOT_CONFIGURED,
            maskedKey = masked
        )
    }

    private fun providerFor(type: AIProviderType): AIProvider = when (type) {
        AIProviderType.GROQ -> groqProvider
        AIProviderType.GEMINI -> geminiProvider
    }

    fun activeModel(settings: UserSettings): String = when (settings.activeProvider) {
        AIProviderType.GROQ -> settings.groqModel
        AIProviderType.GEMINI -> settings.geminiModel
    }

    fun onApiKeySaved(type: AIProviderType, rawKey: String): Boolean {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) return false
        keyStore.saveApiKey(type, cleaned)
        val masked = keyStore.getMaskedPreview(type)
        _providerStatuses.update { current ->
            val prev = current[type] ?: initialSnapshot(type)
            current + (
                type to prev.copy(
                    state = ProviderConnectionState.CONFIGURED,
                    maskedKey = masked,
                    lastError = null,
                    lastTestResult = "Key saved securely. Run Test Connection to verify."
                )
                )
        }
        return true
    }

    fun onApiKeyDeleted(type: AIProviderType) {
        keyStore.deleteApiKey(type)
        _providerStatuses.update { current ->
            current + (
                type to ProviderStatusSnapshot(
                    provider = type,
                    state = ProviderConnectionState.NOT_CONFIGURED,
                    maskedKey = "Not configured",
                    lastSuccessTimeMs = null,
                    lastTestResult = "Key deleted",
                    lastError = null,
                    lastHttpStatus = null
                )
                )
        }
    }

    suspend fun generate(
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String
    ): AIResult {
        val type = settings.activeProvider
        val key = keyStore.getApiKey(type)
        if (key.isNullOrBlank()) {
            val error = AIResult.Error(
                "${type.displayName} API key is not configured. Open Settings → AI Provider to add it.",
                AIResult.ErrorKind.CONFIG
            )
            recordFailure(type, error, isTest = false)
            return error
        }

        val result = providerFor(type).generate(
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            apiKey = key,
            model = activeModel(settings)
        )

        when (result) {
            is AIResult.Success -> recordSuccess(type, result.httpStatus, isTest = false)
            is AIResult.Error -> recordFailure(type, result, isTest = false)
        }
        return result
    }

    suspend fun testConnection(
        type: AIProviderType,
        model: String,
        apiKeyOverride: String? = null
    ): AIResult {
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: keyStore.getApiKey(type)
        if (key.isNullOrBlank()) {
            val error = AIResult.Error(
                "Enter or save a ${type.displayName} API key first.",
                AIResult.ErrorKind.CONFIG
            )
            recordFailure(type, error, isTest = true)
            return error
        }

        _providerStatuses.update { current ->
            val prev = current[type] ?: initialSnapshot(type)
            current + (
                type to prev.copy(
                    state = ProviderConnectionState.TESTING,
                    lastError = null,
                    lastTestResult = "Testing connection..."
                )
                )
        }

        val result = providerFor(type).testConnection(apiKey = key, model = model)
        when (result) {
            is AIResult.Success -> recordSuccess(type, result.httpStatus, isTest = true)
            is AIResult.Error -> recordFailure(type, result, isTest = true)
        }
        return result
    }

    private fun recordSuccess(type: AIProviderType, httpStatus: Int, isTest: Boolean) {
        val now = System.currentTimeMillis()
        val masked = keyStore.getMaskedPreview(type)
        _providerStatuses.update { current ->
            val prev = current[type] ?: initialSnapshot(type)
            current + (
                type to prev.copy(
                    state = ProviderConnectionState.CONNECTED,
                    maskedKey = if (masked != "Not configured") masked else prev.maskedKey,
                    lastSuccessTimeMs = now,
                    lastTestResult = if (isTest) "Test succeeded (HTTP $httpStatus)" else "Last request succeeded (HTTP $httpStatus)",
                    lastError = null,
                    lastHttpStatus = httpStatus
                )
                )
        }
    }

    private fun recordFailure(type: AIProviderType, error: AIResult.Error, isTest: Boolean) {
        val mappedState = when (error.kind) {
            AIResult.ErrorKind.QUOTA -> ProviderConnectionState.RATE_LIMITED
            AIResult.ErrorKind.NETWORK -> ProviderConnectionState.NETWORK_ERROR
            AIResult.ErrorKind.CONFIG -> if (keyStore.hasApiKey(type)) {
                ProviderConnectionState.ERROR
            } else {
                ProviderConnectionState.NOT_CONFIGURED
            }
            else -> ProviderConnectionState.ERROR
        }

        _providerStatuses.update { current ->
            val prev = current[type] ?: initialSnapshot(type)
            current + (
                type to prev.copy(
                    state = mappedState,
                    lastError = error.message,
                    lastTestResult = if (isTest) "Test failed: ${error.message}" else "Last request failed: ${error.message}",
                    lastHttpStatus = error.httpStatus
                )
                )
        }
    }
}
