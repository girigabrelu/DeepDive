package com.deep.dive.core

/**
 * High-level lifecycle state of the DEEP-DIVE voice agent session.
 */
enum class AgentState(val label: String) {
    OFF("OFF"),
    STARTING("STARTING"),
    LISTENING("LISTENING"),
    PROCESSING("PROCESSING"),
    EXECUTING("EXECUTING"),
    SPEAKING("SPEAKING"),
    ERROR("ERROR")
}

/**
 * Persisted outcome status for a command history entry.
 */
enum class CommandStatus(val label: String) {
    COMPLETED("COMPLETED"),
    FAILED("FAILED"),
    CANCELLED("CANCELLED")
}
