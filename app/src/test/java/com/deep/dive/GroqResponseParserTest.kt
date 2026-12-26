package com.deep.dive

import com.deep.dive.ai.AIResult
import com.deep.dive.ai.GroqAIProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroqResponseParserTest {

    @Test
    fun parsesStandardPlainTextContent() {
        val body = """
            {"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"OK"}}]}
        """.trimIndent()
        val result = GroqAIProvider.parseChatCompletionResponse(body, 200, isConnectionTest = true)
        assertTrue(result is AIResult.Success)
        assertEquals("OK", (result as AIResult.Success).rawText)
    }

    @Test
    fun parsesStructuredArrayContent() {
        val body = """
            {"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":[{"type":"text","text":"Hello "},{"type":"text","text":"DEEP-DIVE"}]}}]}
        """.trimIndent()
        val result = GroqAIProvider.parseChatCompletionResponse(body, 200, isConnectionTest = false)
        assertTrue(result is AIResult.Success)
        assertEquals("Hello DEEP-DIVE", (result as AIResult.Success).rawText)
    }

    @Test
    fun reasoningModelTruncatedConnectionTestSucceedsInsteadOfEmptyError() {
        val body = """
            {"choices":[{"finish_reason":"length","message":{"role":"assistant","content":"","reasoning":"The user wants me to reply with OK"}}]}
        """.trimIndent()
        val result = GroqAIProvider.parseChatCompletionResponse(body, 200, isConnectionTest = true)
        assertTrue(result is AIResult.Success)
    }

    @Test
    fun reasoningModelTruncatedGenerateReturnsParseErrorNotAuthError() {
        val body = """
            {"choices":[{"finish_reason":"length","message":{"role":"assistant","content":null,"reasoning":"Thinking..."}}]}
        """.trimIndent()
        val result = GroqAIProvider.parseChatCompletionResponse(body, 200, isConnectionTest = false)
        assertTrue(result is AIResult.Error)
        assertEquals(AIResult.ErrorKind.PARSE, (result as AIResult.Error).kind)
    }

    @Test
    fun emptyChoicesReturnsParseErrorNotAuthError() {
        val result = GroqAIProvider.parseChatCompletionResponse("""{"choices":[]}""", 200, isConnectionTest = true)
        assertTrue(result is AIResult.Error)
        assertEquals(AIResult.ErrorKind.PARSE, (result as AIResult.Error).kind)
    }

    @Test
    fun invalidJsonReturnsParseErrorNotAuthError() {
        val result = GroqAIProvider.parseChatCompletionResponse("not-json", 200, isConnectionTest = true)
        assertTrue(result is AIResult.Error)
        assertEquals(AIResult.ErrorKind.PARSE, (result as AIResult.Error).kind)
    }

    @Test
    fun mapsHttpErrorsAccurately() {
        assertEquals(AIResult.ErrorKind.AUTH, GroqAIProvider.mapHttpError(401, "{}").kind)
        assertEquals(AIResult.ErrorKind.QUOTA, GroqAIProvider.mapHttpError(429, "{}").kind)
        assertEquals(AIResult.ErrorKind.INVALID_MODEL, GroqAIProvider.mapHttpError(404, "{}").kind)
        assertEquals(
            AIResult.ErrorKind.INVALID_MODEL,
            GroqAIProvider.mapHttpError(400, """{"error":{"message":"model does not exist"}}""").kind
        )
    }
}
