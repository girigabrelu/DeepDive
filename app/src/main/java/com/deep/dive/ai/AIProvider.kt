package com.deep.dive.ai

import com.deep.dive.domain.model.AIProviderType

/**
 * Result of an AI inference or connection test call.
 */
sealed interface AIResult {
    data class Success(
        val rawText: String,
        val httpStatus: Int = 200
    ) : AIResult

    data class Error(
        val message: String,
        val kind: ErrorKind = ErrorKind.UNKNOWN,
        val httpStatus: Int? = null
    ) : AIResult

    enum class ErrorKind {
        AUTH,
        QUOTA,
        NETWORK,
        CONFIG,
        INVALID_MODEL,
        PARSE,
        SERVER,
        UNKNOWN
    }
}

/**
 * Unified contract implemented by Groq and Gemini backends.
 */
interface AIProvider {
    val type: AIProviderType

    suspend fun generate(
        systemPrompt: String,
        userPrompt: String,
        apiKey: String,
        model: String
    ): AIResult

    suspend fun testConnection(
        apiKey: String,
        model: String
    ): AIResult
}
