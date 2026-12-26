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
import java.net.URLEncoder

/**
 * Official Google Gemini generateContent REST API provider.
 * Uses the `x-goog-api-key` header so the API key is never placed in URLs.
 */
class GeminiAIProvider : AIProvider {

    override val type: AIProviderType = AIProviderType.GEMINI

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
                "Gemini API key is missing. Add it in Settings → AI Provider.",
                AIResult.ErrorKind.CONFIG
            )
        }
        if (cleanModel.isEmpty()) {
            return@withContext AIResult.Error(
                "Gemini model ID is empty. Configure a supported model in Settings.",
                AIResult.ErrorKind.CONFIG
            )
        }

        val payload = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.2)
                    .put("maxOutputTokens", 1024)
                    .put("responseMimeType", "application/json")
            )

        executeRequest(cleanKey, cleanModel, payload)
    }

    override suspend fun testConnection(
        apiKey: String,
        model: String
    ): AIResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim()
        if (cleanKey.isEmpty()) {
            return@withContext AIResult.Error(
                "Enter a Gemini API key before testing.",
                AIResult.ErrorKind.CONFIG
            )
        }
        if (cleanModel.isEmpty()) {
            return@withContext AIResult.Error(
                "Enter a Gemini model ID before testing.",
                AIResult.ErrorKind.CONFIG
            )
        }

        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", "Reply with OK.")))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.0)
                    .put("maxOutputTokens", 64)
            )

        executeRequest(cleanKey, cleanModel, payload)
    }

    private fun executeRequest(apiKey: String, model: String, payload: JSONObject): AIResult {
        var connection: HttpURLConnection? = null
        return try {
            val encodedModel = URLEncoder.encode(model, "UTF-8")
            val url = URL("$BASE_URL/$encodedModel:generateContent")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            connection.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                parseGeminiResponse(responseText, code)
            } else {
                mapHttpError(code, responseText)
            }
        } catch (_: SocketTimeoutException) {
            AIResult.Error(
                "Gemini request timed out. Check your internet connection.",
                AIResult.ErrorKind.NETWORK
            )
        } catch (e: IOException) {
            AIResult.Error(
                "Network error contacting Gemini: ${e.message ?: "Unable to connect"}",
                AIResult.ErrorKind.NETWORK
            )
        } catch (e: Exception) {
            AIResult.Error(
                "Gemini error: ${e.message ?: "Unexpected failure"}",
                AIResult.ErrorKind.UNKNOWN
            )
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val TIMEOUT_MS = 25_000

        fun parseGeminiResponse(responseText: String, httpCode: Int): AIResult {
            if (responseText.isBlank()) {
                return AIResult.Error(
                    "Gemini returned HTTP $httpCode with an empty response body.",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            }

            val json = try {
                JSONObject(responseText)
            } catch (e: JSONException) {
                return AIResult.Error(
                    "Could not parse Gemini JSON response (HTTP $httpCode): ${e.message ?: "Invalid JSON"}",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            }

            val candidates = json.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                return AIResult.Error(
                    "Gemini returned HTTP $httpCode with no candidates.",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            }

            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        if (part.has("text") && !part.isNull("text")) {
                            append(part.optString("text", ""))
                        }
                    }
                }
            }.trim()

            return if (text.isEmpty()) {
                val finishReason = candidates.optJSONObject(0)?.optString("finishReason", "unknown")
                AIResult.Error(
                    "Gemini returned empty content (HTTP $httpCode, finishReason=$finishReason).",
                    AIResult.ErrorKind.PARSE,
                    httpStatus = httpCode
                )
            } else {
                AIResult.Success(text, httpStatus = httpCode)
            }
        }

        private fun mapHttpError(code: Int, body: String): AIResult.Error {
            val apiMessage = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message")
            }.getOrNull()?.takeIf { it.isNotBlank() && it != "null" }

            return when (code) {
                401, 403 -> AIResult.Error(
                    apiMessage ?: "Gemini authentication failed (HTTP $code). Verify your API key.",
                    AIResult.ErrorKind.AUTH,
                    httpStatus = code
                )
                429 -> AIResult.Error(
                    apiMessage ?: "Gemini quota or rate limit exceeded (HTTP 429). Try again later.",
                    AIResult.ErrorKind.QUOTA,
                    httpStatus = code
                )
                404 -> AIResult.Error(
                    apiMessage ?: "Gemini model not found (HTTP 404). Verify the model ID.",
                    AIResult.ErrorKind.INVALID_MODEL,
                    httpStatus = code
                )
                in 500..599 -> AIResult.Error(
                    apiMessage ?: "Gemini service error (HTTP $code).",
                    AIResult.ErrorKind.SERVER,
                    httpStatus = code
                )
                else -> AIResult.Error(
                    apiMessage ?: "Gemini request failed (HTTP $code).",
                    AIResult.ErrorKind.UNKNOWN,
                    httpStatus = code
                )
            }
        }
    }
}
