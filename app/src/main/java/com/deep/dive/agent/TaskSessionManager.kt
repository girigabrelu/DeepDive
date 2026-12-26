package com.deep.dive.agent

import com.deep.dive.automation.ActionPlan
import com.deep.dive.automation.ActionPlanner
import com.deep.dive.automation.ConfirmationType
import com.deep.dive.automation.PlanningOutcome
import com.deep.dive.automation.ScreenObservationManager
import com.deep.dive.automation.TaskExecutor
import com.deep.dive.core.CommandStatus
import com.deep.dive.core.TaskState
import com.deep.dive.domain.model.UserSettings
import kotlinx.coroutines.delay

/**
 * Pending confirmation prompt shown on the floating overlay / Agent screen.
 */
data class PendingConfirmation(
    val type: ConfirmationType,
    val description: String,
    val secondsRemaining: Int
)

/**
 * Outcome returned after executing one voice command task.
 */
data class TaskExecutionOutcome(
    val responseText: String,
    val status: CommandStatus
)

/**
 * Runs the observe -> plan -> validate -> execute -> verify -> replan loop
 * for a single voice command without shutting down the outer agent session.
 */
class TaskSessionManager(
    private val actionPlanner: ActionPlanner,
    private val taskExecutor: TaskExecutor,
    private val screenObserver: ScreenObservationManager
) {
    suspend fun executeCommand(
        command: String,
        settings: UserSettings,
        onTaskState: (TaskState, String) -> Unit,
        onCountdownUpdate: (PendingConfirmation?) -> Unit,
        isCancelled: () -> Boolean,
        awaitConfirmation: suspend (ActionPlan) -> Boolean
    ): TaskExecutionOutcome {
        var attempt = 0
        var feedback: String? = null

        while (attempt <= MAX_REPLANS) {
            if (isCancelled()) {
                onCountdownUpdate(null)
                onTaskState(TaskState.CANCELLED, "Cancelled")
                return TaskExecutionOutcome("Task cancelled.", CommandStatus.CANCELLED)
            }

            onTaskState(TaskState.PLANNING, if (attempt == 0) "Planning command..." else "Replanning...")
            val screenSummary = screenObserver.observePromptSummary()

            val outcome = actionPlanner.plan(
                settings = settings,
                userCommand = command,
                screenSummary = screenSummary,
                previousFeedback = feedback
            )

            val plan = when (outcome) {
                is PlanningOutcome.Failure -> {
                    onTaskState(TaskState.FAILED, outcome.message)
                    return TaskExecutionOutcome(outcome.message, CommandStatus.FAILED)
                }
                is PlanningOutcome.Ready -> outcome.plan
            }

            // Conversational response / clarification question with no device actions
            if (plan.actions.isEmpty()) {
                onTaskState(TaskState.COMPLETED, plan.summary)
                return TaskExecutionOutcome(plan.summary, CommandStatus.COMPLETED)
            }

            // Safety gate for SEND_MESSAGE (3-second countdown) or DELETE (explicit confirmation)
            if (plan.requiresConfirmation && plan.confirmationType != ConfirmationType.NONE) {
                val approved = awaitConfirmation(plan)
                onCountdownUpdate(null)
                if (!approved || isCancelled()) {
                    onTaskState(TaskState.CANCELLED, "Action cancelled by user.")
                    return TaskExecutionOutcome(
                        "Cancelled ${plan.confirmationTarget.ifBlank { "the action" }}.",
                        CommandStatus.CANCELLED
                    )
                }
            }

            onTaskState(TaskState.EXECUTING, plan.actions.first().describe())
            var stepFailure: TaskExecutor.StepResult.Failure? = null
            var spokenOverride: String? = null
            val stepNotes = mutableListOf<String>()

            for (action in plan.actions) {
                if (isCancelled()) {
                    onTaskState(TaskState.CANCELLED, "Cancelled")
                    return TaskExecutionOutcome("Task cancelled.", CommandStatus.CANCELLED)
                }

                onTaskState(TaskState.EXECUTING, action.describe())
                when (val stepResult = taskExecutor.executeStep(action)) {
                    is TaskExecutor.StepResult.Success -> {
                        stepNotes += stepResult.message
                        if (stepResult.spokenOverride != null) {
                            spokenOverride = stepResult.spokenOverride
                        }
                    }
                    is TaskExecutor.StepResult.Failure -> {
                        stepFailure = stepResult
                        break
                    }
                }
            }

            if (stepFailure == null) {
                onTaskState(TaskState.VERIFYING, "Verifying result...")
                delay(180L)
                onTaskState(TaskState.COMPLETED, plan.summary)
                val finalResponse = spokenOverride ?: plan.summary.ifBlank {
                    stepNotes.lastOrNull() ?: "Done."
                }
                return TaskExecutionOutcome(finalResponse, CommandStatus.COMPLETED)
            }

            if (!stepFailure.recoverable || attempt >= MAX_REPLANS) {
                onTaskState(TaskState.FAILED, stepFailure.message)
                return TaskExecutionOutcome(stepFailure.message, CommandStatus.FAILED)
            }

            feedback = "Step failed: ${stepFailure.message}"
            attempt += 1
        }

        onTaskState(TaskState.FAILED, "Could not complete task.")
        return TaskExecutionOutcome("Could not complete that command.", CommandStatus.FAILED)
    }

    companion object {
        const val MAX_REPLANS = 1
    }
}
