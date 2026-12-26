package com.deep.dive.domain.model

/**
 * Supported AI inference providers.
 */
enum class AIProviderType(val displayName: String) {
    GROQ("Groq"),
    GEMINI("Gemini")
}

/**
 * Supported speech recognition language options.
 */
enum class SpeechLanguage(val tag: String, val displayName: String) {
    ENGLISH_INDIA("en-IN", "English (India)"),
    ENGLISH_US("en-US", "English (US)"),
    TELUGU_INDIA("te-IN", "Telugu (India)")
}

/**
 * Persistent user configuration for voice, AI providers, overlay, and agent behavior.
 * API keys are stored separately inside Android Keystore-backed encrypted storage.
 * [username] is stored locally only and never sent to any external AI provider.
 */
data class UserSettings(
    val username: String = "",
    val activeProvider: AIProviderType = AIProviderType.GROQ,
    val groqModel: String = "openai/gpt-oss-120b",
    val geminiModel: String = "gemini-2.0-flash",
    val speechLanguage: SpeechLanguage = SpeechLanguage.ENGLISH_INDIA,
    val ttsEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val startOnLaunch: Boolean = false,
    val voiceFeedbackEnabled: Boolean = true,
    val floatingOverlayEnabled: Boolean = true
)
