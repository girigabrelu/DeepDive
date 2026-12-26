package com.deep.dive.ai

import com.deep.dive.domain.model.AIProviderType

/**
 * Distinct connection states shared between Settings and the autonomous agent.
 */
enum class ProviderConnectionState(val label: String) {
    NOT_CONFIGURED("Not configured"),
    CONFIGURED("Configured"),
    TESTING("Testing"),
    CONNECTED("Connected"),
    ERROR("Error"),
    RATE_LIMITED("Rate limited"),
    NETWORK_ERROR("Network error")
}

/**
 * Single source of truth for one AI provider's connection state and diagnostics.
 */
data class ProviderStatusSnapshot(
    val provider: AIProviderType,
    val state: ProviderConnectionState = ProviderConnectionState.NOT_CONFIGURED,
    val maskedKey: String = "Not configured",
    val lastSuccessTimeMs: Long? = null,
    val lastTestResult: String? = null,
    val lastError: String? = null,
    val lastHttpStatus: Int? = null
) {
    val isTesting: Boolean get() = state == ProviderConnectionState.TESTING
    val hasSavedKey: Boolean get() = maskedKey != "Not configured"
}
