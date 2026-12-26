package com.deep.dive.automation

import com.deep.dive.ai.AIProviderManager
import com.deep.dive.ai.AIResult
import com.deep.dive.ai.PromptBuilder
import com.deep.dive.domain.model.UserSettings

sealed interface PlanningOutcome {
    data class Ready(val plan: ActionPlan) : PlanningOutcome
    data class Failure(val message: String) : PlanningOutcome
}

/**
 * Common action planner used for both Groq and Gemini backends.
 */
class ActionPlanner(
    private val aiProviderManager: AIProviderManager,
    private val parser: ActionPlanParser = ActionPlanParser(),
    private val validator: ActionPlanValidator = ActionPlanValidator()
) {
    suspend fun plan(
        settings: UserSettings,
        userCommand: String,
        screenSummary: String,
        previousFeedback: String? = null
    ): PlanningOutcome {
        val systemPrompt = PromptBuilder.buildSystemPrompt()
        val userPrompt = PromptBuilder.buildUserPrompt(
            userCommand = userCommand,
            screenSummary = screenSummary,
            previousFeedback = previousFeedback
        )

        return when (val aiResult = aiProviderManager.generate(settings, systemPrompt, userPrompt)) {
            is AIResult.Error -> PlanningOutcome.Failure(aiResult.message)
            is AIResult.Success -> {
                when (val parsed = parser.parse(aiResult.rawText)) {
                    is ActionPlanParseResult.Invalid -> PlanningOutcome.Failure(parsed.reason)
                    is ActionPlanParseResult.Valid -> {
                        when (val validation = validator.validate(parsed.plan)) {
                            is ActionPlanValidator.ValidationResult.Invalid ->
                                PlanningOutcome.Failure(validation.reason)
                            ActionPlanValidator.ValidationResult.Valid ->
                                PlanningOutcome.Ready(parsed.plan)
                        }
                    }
                }
            }
        }
    }
}
