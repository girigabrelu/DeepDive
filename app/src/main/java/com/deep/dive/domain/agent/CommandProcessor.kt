package com.deep.dive.domain.agent

import com.deep.dive.core.CommandStatus
import com.deep.dive.domain.model.CommandResult

/**
 * Contract for turning recognized user commands into agent responses.
 *
 * V1.0 uses [FoundationCommandProcessor], which honestly acknowledges receipt without
 * simulating AI. Future versions (V1.1+ AI providers, V1.2 Groq/Gemini, V1.3 local Qwen3)
 * can implement this interface directly without rewriting session management or UI.
 */
interface CommandProcessor {
    suspend fun process(command: String): CommandResult
}

/**
 * V1.0 command processor that confirms receipt of recognized voice input without
 * pretending to invoke an AI model.
 */
class FoundationCommandProcessor : CommandProcessor {
    override suspend fun process(command: String): CommandResult {
        val cleaned = command.trim()
        if (cleaned.isEmpty()) {
            return CommandResult(
                responseText = "No speech text was recognized.",
                status = CommandStatus.FAILED
            )
        }
        return CommandResult(
            responseText = "Command received: \"$cleaned\". AI processing is not enabled in DEEP-DIVE V1.0.",
            status = CommandStatus.COMPLETED
        )
    }
}
