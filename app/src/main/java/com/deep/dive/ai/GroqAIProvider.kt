package com.deep.dive.ai

import com.deep.dive.domain.model.AIProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Official Groq OpenAI-compatible Chat Completions API provider.
 * Endpoint: https://api.groq.com/openai/v1/chat/completions
 */
class GroqAIProvider : AIProvider {

    override val type: AIProviderType = AIProviderType.GROQ

    override suspend fun generate(
        systemPrompt: String,
        userPrompt: String,
        apiKey: String,
        model: String
    ): AIResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AIResult.Error(
                "Groq API key is missing. Add it in Settings → AI Provider.",
                AIResult.ErrorKind.CONFIG
            )
        }
        if (cleanModel.isEmpty()) {
            return@withContext AIResult.Error(
                "Groq model ID is empty. Configure a supported model in Settings.",
                AIResult.ErrorKind.CONFIG
            )
        }

        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userPrompt))

        val body = JSONObject()
            .put("model", cleanModel)
            .put("messages", messages)
            .put("temperature", 0.2)
            .put("max_tokens", GENERATE_MAX_TOKENS)

        executeRequest(cleanKey, body, isConnectionTest = false)
    }

    override suspend fun testConnection(
        apiKey: String,
        model: String
    ): AIResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AIResult.Error(
                "Enter a Groq API key before testing.",
                AIResult.ErrorKind.CONFIG
            )
        }
        if (cleanModel.isEmpty()) {
            return@withContext AIResult.Error(
                "Enter a Groq model ID before testing.",
                AIResult.ErrorKind.CONFIG
            )
        }

        // Reasoning models like openai/gpt-oss-120b need more than 8 tokens so they do not
        // exhaust the budget on internal reasoning and leave message.content empty.
        val body = JSONObject()
            .put("model", cleanModel)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", "Reply with OK.")
                )
            )
            .put("max_tokens", TEST_MAX_TOKENS)
            .put("temperature", 0.0)

        executeRequest(cleanKey, body, isConnectionTest = true)
    }

    private fun executeRequest(
        apiKey: String,
        payload: JSONObject,
        isConnectionTest: Boolean
    ): AIResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }

            connection.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                parseChatCompletionResponse(responseText, code, isConnectionTest)
            } else {
                mapHttpError(code, responseText)
            }
        } catch (_: SocketTimeoutException) {
            AIResult.Error(
                "Groq request timed out. Check your internet connection.",
                AIResult.ErrorKind.NETWORK
            )
        } catch (e: IOException) {
            AIResult.Error(
                "Network error contacting Groq: ${e.message ?: "Unable to connect"}",
                AIResult.ErrorKind.NETWORK
            )
        } catch (e: Exception) {
            AIResult.Error(
                "Groq error: ${e.message ?: "Unexpected failure"}",
                AIResult.ErrorKind.UNKNOWN
            )
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
        private const val TIMEOUT_MS = 25_000
        private const val TEST_MAX_TOKENS = 128
        private const val GENERATE_MAX_TOKENS = 1024

        /**
         * Parses a Groq OpenAI-compatible non-streaming chat completion JSON body.
         * Handles string content, structured array content, JSON null content, and
         * reasoning-model fields (e.g. openai/gpt-oss-120b) without misreporting auth errors.
         */
        fun parseChatCompletionResponse(
            responseText: String,
            httpCode: Int,
            isConnectionTest: Boolean
        ): AIResult {
            if (responseText.isBlank()) {
                return AIResult.Error(
                    "Groq returned HTTP $httpCode with an empty response body.",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            }

            val json = try {
                JSONObject(responseText)
            } catch (e: JSONException) {
                return AIResult.Error(
                    "Could not parse Groq JSON response (HTTP $httpCode): ${e.message ?: "Invalid JSON"}",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            }

            val choices = json.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                return AIResult.Error(
                    "Groq returned HTTP $httpCode with no choices.",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            }

            val firstChoice = choices.optJSONObject(0)
                ?: return AIResult.Error(
                    "Groq returned an invalid choice entry (HTTP $httpCode).",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )

            val finishReason = firstChoice.optString("finish_reason", "").takeIf {
                !firstChoice.isNull("finish_reason") && it.isNotBlank()
            }
            val message = firstChoice.optJSONObject("message")
                ?: return AIResult.Error(
                    "Groq response missing message object (HTTP $httpCode).",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )

            val content = extractContentText(message)
            if (content.isNotEmpty()) {
                return AIResult.Success(content, httpStatus = httpCode)
            }

            // Inspect reasoning fields used by reasoning models such as openai/gpt-oss-120b
            val reasoning = sequenceOf("reasoning", "reasoning_content")
                .mapNotNull { key ->
                    if (message.has(key) && !message.isNull(key)) {
                        message.optString(key).trim().takeIf { it.isNotEmpty() }
                    } else null
                }
                .firstOrNull()

            if (isConnectionTest && (reasoning != null || finishReason == "length" || finishReason == "stop")) {
                return AIResult.Success(
                    reasoning?.take(80) ?: "OK",
                    httpStatus = httpCode
                )
            }

            val detail = when {
                finishReason == "length" && reasoning != null ->
                    "Groq reached the token limit before producing final text (finish_reason=length)."
                finishReason == "length" ->
                    "Groq reached the token limit with no message content (finish_reason=length)."
                message.isNull("content") ->
                    "Groq returned null message content (HTTP $httpCode, finish_reason=${finishReason ?: "unknown"})."
                else ->
                    "Groq returned empty message content (HTTP $httpCode, finish_reason=${finishReason ?: "unknown"})."
            }

            return AIResult.Error(
                message = detail,
                kind = AIResult.ErrorKind.PARSE,
                httpStatus = httpCode
            )
        }

        private fun extractContentText(message: JSONObject): String {
            if (!message.has("content") || message.isNull("content")) return ""
            val rawContent = message.opt("content") ?: return ""
            return when (rawContent) {
                is String -> rawContent.trim()
                is JSONArray -> {
                    buildString {
                        for (i in 0 until rawContent.length()) {
                            val part = rawContent.opt(i)
                            when (part) {
                                is String -> append(part)
                                is JSONObject -> {
                                    val text = if (part.has("text") && !part.isNull("text")) {
                                        part.optString("text", "")
                                    } else ""
                                    if (text.isNotEmpty()) append(text)
                                }
                            }
                        }
                    }.trim()
                }
                else -> ""
            }
        }

        internal fun mapHttpError(code: Int, body: String): AIResult.Error {
            val apiMessage = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull()?.takeIf { it.isNotBlank() && it != "null" }

            return when (code) {
                401, 403 -> AIResult.Error(
                    apiMessage ?: "Groq authentication failed (HTTP $code). Verify your API key.",
                    AIResult.ErrorKind.AUTH,
                    httpStatus = code
                )
                429 -> AIResult.Error(
                    apiMessage ?: "Groq rate limit or quota exceeded (HTTP 429). Try again later.",
                    AIResult.ErrorKind.QUOTA,
                    httpStatus = code
                )
                404 -> AIResult.Error(
                    apiMessage ?: "Groq model not found (HTTP 404). Verify the model ID.",
                    AIResult.ErrorKind.INVALID_MODEL,
                    httpStatus = code
                )
                400 -> {
                    val lower = apiMessage?.lowercase().orEmpty()
                    val kind = if ("model" in lower) AIResult.ErrorKind.INVALID_MODEL else AIResult.ErrorKind.CONFIG
                    AIResult.Error(
                        apiMessage ?: "Groq rejected the request (HTTP 400).",
                        kind,
                        httpStatus = code
                    )
                }
                in 500..599 -> AIResult.Error(
                    apiMessage ?: "Groq service error (HTTP $code).",
                    AIResult.ErrorKind.SERVER,
                    httpStatus = code
                )
                else -> AIResult.Error(
                    apiMessage ?: "Groq request failed (HTTP $code).",
                    AIResult.ErrorKind.UNKNOWN,
                    httpStatus = code
                )
            }
        }
    }
}
