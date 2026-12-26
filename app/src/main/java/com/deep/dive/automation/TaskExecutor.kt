package com.deep.dive.automation

import com.deep.dive.accessibility.DeepDiveAccessibilityService
import kotlinx.coroutines.delay

/**
 * Executes validated [ActionPlan] steps via Android PackageManager and
 * [DeepDiveAccessibilityService], verifying screen changes after each step.
 */
class TaskExecutor(
    private val appResolver: AppResolver,
    private val screenObserver: ScreenObservationManager
) {
    sealed interface StepResult {
        data class Success(val message: String, val spokenOverride: String? = null) : StepResult
        data class Failure(val message: String, val recoverable: Boolean = true) : StepResult
    }

    suspend fun executeStep(action: PlannedAction): StepResult {
        return when (action.type) {
            ActionType.OPEN_APP -> {
                val appName = action.appName ?: return StepResult.Failure("No app name provided.", false)
                val resolved = appResolver.resolveApp(appName)
                    ?: return StepResult.Failure("App \"$appName\" is not installed on this device.", false)
                val launched = appResolver.launchApp(resolved)
                if (!launched) {
                    return StepResult.Failure("Android could not launch ${resolved.label}.", false)
                }
                delay(900L)
                StepResult.Success("Opened ${resolved.label}.")
            }

            ActionType.READ_SCREEN -> {
                val observation = screenObserver.observe()
                    ?: return StepResult.Failure(
                        "Enable DEEP-DIVE Accessibility Service to read screen content.",
                        false
                    )
                val summary = observation.toSpokenSummary()
                StepResult.Success(summary, spokenOverride = summary)
            }

            ActionType.WAIT -> {
                delay(action.durationMs)
                StepResult.Success("Waited ${action.durationMs}ms.")
            }

            ActionType.PRESS_BACK -> {
                val service = requireService() ?: return missingServiceFailure()
                val before = screenObserver.observe()?.fingerprint()
                val ok = service.performBack()
                delay(450L)
                if (!ok) return StepResult.Failure("Back action was rejected by the current screen.")
                val after = screenObserver.observe()?.fingerprint()
                val note = if (before != null && before == after) {
                    "Pressed Back (screen did not visibly change)."
                } else {
                    "Navigated Back."
                }
                StepResult.Success(note)
            }

            ActionType.PRESS_HOME -> {
                val service = requireService() ?: return missingServiceFailure()
                val ok = service.performHome()
                delay(450L)
                if (ok) StepResult.Success("Returned to Home screen.")
                else StepResult.Failure("Could not return to Home screen.")
            }

            ActionType.CLICK_TEXT -> {
                val service = requireService() ?: return missingServiceFailure()
                val text = action.text ?: return StepResult.Failure("Missing click target text.", false)
                val before = screenObserver.observe()?.fingerprint()
                val ok = service.clickByText(text)
                if (!ok) {
                    return StepResult.Failure("Could not find a clickable control matching \"$text\".")
                }
                delay(550L)
                val after = screenObserver.observe()?.fingerprint()
                val verified = before == null || after != before
                StepResult.Success(
                    if (verified) "Tapped \"$text\"." else "Tapped \"$text\" (waiting for UI update)."
                )
            }

            ActionType.CLICK_VIEW_ID -> {
                val service = requireService() ?: return missingServiceFailure()
                val id = action.viewId ?: return StepResult.Failure("Missing view ID.", false)
                val ok = service.clickByViewId(id)
                delay(500L)
                if (ok) StepResult.Success("Tapped requested control.")
                else StepResult.Failure("Control \"$id\" was not found on the current screen.")
            }

            ActionType.TYPE_TEXT -> {
                val service = requireService() ?: return missingServiceFailure()
                val text = action.text ?: return StepResult.Failure("Missing text to enter.", false)
                val ok = service.typeText(text, action.target)
                delay(350L)
                if (ok) StepResult.Success("Entered text.")
                else StepResult.Failure("No editable text field was found on this screen.")
            }

            ActionType.PRESS_ENTER -> {
                val service = requireService() ?: return missingServiceFailure()
                val ok = service.pressEnter()
                delay(450L)
                if (ok) StepResult.Success("Submitted input.")
                else StepResult.Failure("Could not trigger Enter on the focused input field.")
            }

            ActionType.SCROLL -> {
                val service = requireService() ?: return missingServiceFailure()
                val dir = action.direction ?: "DOWN"
                val before = screenObserver.observe()?.fingerprint()
                val ok = service.scroll(dir)
                delay(450L)
                val after = screenObserver.observe()?.fingerprint()
                if (!ok) {
                    StepResult.Failure("No scrollable container found on the current screen.")
                } else if (before != null && before == after) {
                    StepResult.Success("Scrolled $dir (reached end or screen unchanged).")
                } else {
                    StepResult.Success("Scrolled $dir.")
                }
            }

            ActionType.SWIPE -> {
                val service = requireService() ?: return missingServiceFailure()
                val dir = action.direction ?: "LEFT"
                val ok = service.swipe(dir)
                delay(450L)
                if (ok) StepResult.Success("Swiped $dir.")
                else StepResult.Failure("Swipe gesture could not be completed.")
            }
        }
    }

    private fun requireService(): DeepDiveAccessibilityService? =
        DeepDiveAccessibilityService.activeInstance

    private fun missingServiceFailure(): StepResult.Failure = StepResult.Failure(
        "Accessibility service is disabled. Enable DEEP-DIVE in Accessibility Settings.",
        recoverable = false
    )
}
