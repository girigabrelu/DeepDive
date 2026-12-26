package com.deep.dive.automation

/**
 * Validates parsed [ActionPlan] objects before any Android action is executed.
 */
class ActionPlanValidator {

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    fun validate(plan: ActionPlan): ValidationResult {
        if (plan.actions.size > MAX_ACTIONS_PER_PLAN) {
            return ValidationResult.Invalid(
                "Plan has ${plan.actions.size} actions, exceeding the limit of $MAX_ACTIONS_PER_PLAN."
            )
        }

        for ((index, action) in plan.actions.withIndex()) {
            when (action.type) {
                ActionType.OPEN_APP -> {
                    if (action.appName.isNullOrBlank()) {
                        return ValidationResult.Invalid("Step ${index + 1}: OPEN_APP requires appName.")
                    }
                }
                ActionType.CLICK_TEXT -> {
                    if (action.text.isNullOrBlank()) {
                        return ValidationResult.Invalid("Step ${index + 1}: CLICK_TEXT requires text.")
                    }
                }
                ActionType.CLICK_VIEW_ID -> {
                    if (action.viewId.isNullOrBlank()) {
                        return ValidationResult.Invalid("Step ${index + 1}: CLICK_VIEW_ID requires viewId.")
                    }
                }
                ActionType.TYPE_TEXT -> {
                    if (action.text == null) {
                        return ValidationResult.Invalid("Step ${index + 1}: TYPE_TEXT requires text.")
                    }
                }
                ActionType.SCROLL -> {
                    val dir = action.direction ?: "DOWN"
                    if (dir !in setOf("UP", "DOWN")) {
                        return ValidationResult.Invalid("Step ${index + 1}: SCROLL direction must be UP or DOWN.")
                    }
                }
                ActionType.SWIPE -> {
                    val dir = action.direction ?: "LEFT"
                    if (dir !in setOf("LEFT", "RIGHT", "UP", "DOWN")) {
                        return ValidationResult.Invalid(
                            "Step ${index + 1}: SWIPE direction must be LEFT, RIGHT, UP, or DOWN."
                        )
                    }
                }
                ActionType.WAIT -> {
                    if (action.durationMs !in 100L..5_000L) {
                        return ValidationResult.Invalid("Step ${index + 1}: WAIT must be between 100ms and 5000ms.")
                    }
                }
                ActionType.PRESS_BACK,
                ActionType.PRESS_HOME,
                ActionType.READ_SCREEN,
                ActionType.PRESS_ENTER -> Unit
            }
        }

        return ValidationResult.Valid
    }

    companion object {
        const val MAX_ACTIONS_PER_PLAN = 8
    }
}
