package com.deep.dive.core

/**
 * Execution state of an individual voice command task, kept separate from [AgentState].
 */
enum class TaskState(val label: String) {
    IDLE("IDLE"),
    PLANNING("PLANNING"),
    EXECUTING("EXECUTING"),
    VERIFYING("VERIFYING"),
    COMPLETED("COMPLETED"),
    FAILED("FAILED"),
    CANCELLED("CANCELLED")
}
