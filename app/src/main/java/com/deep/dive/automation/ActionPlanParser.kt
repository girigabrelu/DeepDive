package com.deep.dive.automation

import org.json.JSONArray
import org.json.JSONObject

/**
 * Parses AI text responses into structured [ActionPlan] objects.
 * Supports either raw JSON or JSON enclosed in markdown code fences.
 */
class ActionPlanParser {

    fun parse(rawOutput: String): ActionPlanParseResult {
        val jsonText = extractJsonObject(rawOutput)
            ?: return ActionPlanParseResult.Invalid("AI response did not contain valid JSON.")

        return try {
            val root = JSONObject(jsonText)

            // Support single-action shorthand like {"type":"OPEN_APP","appName":"WhatsApp"}
            if (!root.has("actions") && root.has("type")) {
                val single = parseAction(root)
                    ?: return ActionPlanParseResult.Invalid("Unsupported action type in response.")
                return ActionPlanParseResult.Valid(
                    ActionPlan(
                        summary = single.describe(),
                        actions = listOf(single)
                    )
                )
            }

            val summary = root.optString("summary", "").trim()
            val requiresConfirmation = root.optBoolean("requiresConfirmation", false)
            val confirmationType = root.optString("confirmationType", "NONE")
                .trim()
                .uppercase()
                .let { raw -> runCatching { ConfirmationType.valueOf(raw) }.getOrDefault(ConfirmationType.NONE) }
            val confirmationTarget = root.optString("confirmationTarget", "").trim()

            val actionsArray = root.optJSONArray("actions") ?: JSONArray()
            val parsedActions = mutableListOf<PlannedAction>()

            for (i in 0 until actionsArray.length()) {
                val item = actionsArray.optJSONObject(i)
                    ?: return ActionPlanParseResult.Invalid("Action item at index $i is not a JSON object.")
                val action = parseAction(item)
                    ?: return ActionPlanParseResult.Invalid(
                        "Unsupported or malformed action at index $i."
                    )
                parsedActions += action
            }

            ActionPlanParseResult.Valid(
                ActionPlan(
                    summary = summary.ifBlank {
                        if (parsedActions.isEmpty()) "Done." else parsedActions.first().describe()
                    },
                    actions = parsedActions,
                    requiresConfirmation = requiresConfirmation || confirmationType != ConfirmationType.NONE,
                    confirmationType = confirmationType,
                    confirmationTarget = confirmationTarget
                )
            )
        } catch (e: Exception) {
            ActionPlanParseResult.Invalid("Failed to parse AI JSON plan: ${e.message ?: "Invalid syntax"}")
        }
    }

    private fun parseAction(obj: JSONObject): PlannedAction? {
        val rawType = obj.optString("type", "").trim().uppercase()
        val type = runCatching { ActionType.valueOf(rawType) }.getOrNull() ?: return null

        return PlannedAction(
            type = type,
            appName = obj.optStringOrNull("appName"),
            text = obj.optStringOrNull("text"),
            viewId = obj.optStringOrNull("viewId"),
            target = obj.optStringOrNull("target"),
            direction = obj.optStringOrNull("direction")?.uppercase(),
            durationMs = obj.optLong("durationMs", 800L).coerceIn(100L, 5_000L)
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() }
    }

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val fenced = Regex("```(?:json)?\\s*(\\{[\\s\\S]*\\})\\s*```", RegexOption.IGNORE_CASE)
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
        if (fenced != null) return fenced.trim()

        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return null
    }
}
