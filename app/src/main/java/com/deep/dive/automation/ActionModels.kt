package com.deep.dive.automation

/**
 * Strictly allowlisted action types that DEEP-DIVE V1 can execute.
 * Arbitrary code, shell commands, and scripts are never allowed.
 */
enum class ActionType {
    OPEN_APP,
    CLICK_TEXT,
    CLICK_VIEW_ID,
    TYPE_TEXT,
    SCROLL,
    SWIPE,
    PRESS_BACK,
    PRESS_HOME,
    WAIT,
    READ_SCREEN,
    PRESS_ENTER
}

enum class ConfirmationType {
    NONE,
    SEND_MESSAGE,
    DELETE
}

/**
 * A single normalized action step produced by the AI planner.
 */
data class PlannedAction(
    val type: ActionType,
    val appName: String? = null,
    val text: String? = null,
    val viewId: String? = null,
    val target: String? = null,
    val direction: String? = null,
    val durationMs: Long = 800L
) {
    fun describe(): String = when (type) {
        ActionType.OPEN_APP -> "Opening ${appName ?: "app"}"
        ActionType.CLICK_TEXT -> "Tapping \"${text ?: ""}\""
        ActionType.CLICK_VIEW_ID -> "Tapping control ${viewId ?: ""}"
        ActionType.TYPE_TEXT -> "Typing \"${text ?: ""}\""
        ActionType.SCROLL -> "Scrolling ${direction ?: "DOWN"}"
        ActionType.SWIPE -> "Swiping ${direction ?: "LEFT"}"
        ActionType.PRESS_BACK -> "Pressing Back"
        ActionType.PRESS_HOME -> "Going to Home screen"
        ActionType.WAIT -> "Waiting ${durationMs}ms"
        ActionType.READ_SCREEN -> "Reading screen content"
        ActionType.PRESS_ENTER -> "Submitting input"
    }
}

/**
 * Parsed, validated action plan for a single voice command.
 */
data class ActionPlan(
    val summary: String,
    val actions: List<PlannedAction>,
    val requiresConfirmation: Boolean = false,
    val confirmationType: ConfirmationType = ConfirmationType.NONE,
    val confirmationTarget: String = ""
)

sealed interface ActionPlanParseResult {
    data class Valid(val plan: ActionPlan) : ActionPlanParseResult
    data class Invalid(val reason: String) : ActionPlanParseResult
}
