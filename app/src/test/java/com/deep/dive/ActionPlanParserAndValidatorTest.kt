package com.deep.dive

import com.deep.dive.automation.ActionPlan
import com.deep.dive.automation.ActionPlanParseResult
import com.deep.dive.automation.ActionPlanParser
import com.deep.dive.automation.ActionPlanValidator
import com.deep.dive.automation.ActionType
import com.deep.dive.automation.ConfirmationType
import com.deep.dive.automation.PlannedAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionPlanParserAndValidatorTest {

    private val parser = ActionPlanParser()
    private val validator = ActionPlanValidator()

    @Test
    fun parsesSingleActionShorthandOpenApp() {
        val raw = """{"type":"OPEN_APP","appName":"WhatsApp"}"""
        val result = parser.parse(raw)
        assertTrue(result is ActionPlanParseResult.Valid)
        val plan = (result as ActionPlanParseResult.Valid).plan
        assertEquals(1, plan.actions.size)
        assertEquals(ActionType.OPEN_APP, plan.actions.first().type)
        assertEquals("WhatsApp", plan.actions.first().appName)
        assertTrue(validator.validate(plan) is ActionPlanValidator.ValidationResult.Valid)
    }

    @Test
    fun parsesMarkdownFencedSendMessageWithConfirmation() {
        val raw = """
            ```json
            {
              "summary": "Sending hi to Ravi on WhatsApp",
              "requiresConfirmation": true,
              "confirmationType": "SEND_MESSAGE",
              "confirmationTarget": "hi to Ravi",
              "actions": [
                {"type": "OPEN_APP", "appName": "WhatsApp"},
                {"type": "CLICK_TEXT", "text": "Ravi"},
                {"type": "TYPE_TEXT", "text": "hi"}
              ]
            }
            ```
        """.trimIndent()
        val result = parser.parse(raw)
        assertTrue(result is ActionPlanParseResult.Valid)
        val plan = (result as ActionPlanParseResult.Valid).plan
        assertTrue(plan.requiresConfirmation)
        assertEquals(ConfirmationType.SEND_MESSAGE, plan.confirmationType)
        assertEquals(3, plan.actions.size)
        assertTrue(validator.validate(plan) is ActionPlanValidator.ValidationResult.Valid)
    }

    @Test
    fun rejectsUnsupportedShellAction() {
        val raw = """{"summary":"hack","actions":[{"type":"RUN_SHELL","text":"rm -rf /"}]}"""
        val result = parser.parse(raw)
        assertTrue(result is ActionPlanParseResult.Invalid)
    }

    @Test
    fun rejectsMalformedJsonGracefully() {
        val result = parser.parse("Sorry, I cannot do that.")
        assertTrue(result is ActionPlanParseResult.Invalid)
    }

    @Test
    fun validatorRejectsOpenAppWithoutAppName() {
        val plan = ActionPlan(
            summary = "open",
            actions = listOf(PlannedAction(type = ActionType.OPEN_APP, appName = null))
        )
        assertTrue(validator.validate(plan) is ActionPlanValidator.ValidationResult.Invalid)
    }

    @Test
    fun validatorRejectsInvalidScrollDirection() {
        val plan = ActionPlan(
            summary = "scroll",
            actions = listOf(PlannedAction(type = ActionType.SCROLL, direction = "DIAGONAL"))
        )
        assertTrue(validator.validate(plan) is ActionPlanValidator.ValidationResult.Invalid)
    }
}
