package com.deep.dive.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.deep.dive.agent.AgentSessionSnapshot
import com.deep.dive.core.AgentState
import com.deep.dive.core.PermissionStatusSnapshot
import com.deep.dive.core.TaskState
import com.deep.dive.domain.model.AIProviderType
import com.deep.dive.domain.model.UserSettings
import com.deep.dive.ui.components.MicrophoneControl
import com.deep.dive.ui.components.ScreenHeader
import com.deep.dive.ui.components.SectionCard
import com.deep.dive.ui.components.StatusPill
import com.deep.dive.ui.theme.DeepNavyBg
import com.deep.dive.ui.theme.MutedLavender
import com.deep.dive.ui.theme.MutedLavenderDim
import com.deep.dive.ui.theme.NavyBorder
import com.deep.dive.ui.theme.NavyBorderStrong
import com.deep.dive.ui.theme.NavyCard
import com.deep.dive.ui.theme.SoftBlue
import com.deep.dive.ui.theme.SoftBlueDim
import com.deep.dive.ui.theme.SoftMint
import com.deep.dive.ui.theme.SoftMintDim
import com.deep.dive.ui.theme.SoftTeal
import com.deep.dive.ui.theme.SoftTealDim
import com.deep.dive.ui.theme.StatusAmber
import com.deep.dive.ui.theme.StatusAmberDim
import com.deep.dive.ui.theme.StatusError
import com.deep.dive.ui.theme.StatusErrorDim
import com.deep.dive.ui.theme.StatusOff
import com.deep.dive.ui.theme.TextMuted
import com.deep.dive.ui.theme.TextPrimary
import com.deep.dive.ui.theme.TextSecondary

@Composable
fun AgentScreen(
    state: AgentSessionSnapshot,
    settings: UserSettings,
    permissions: PermissionStatusSnapshot,
    localHour: Int,
    onStartAgent: () -> Unit,
    onRestartListening: () -> Unit,
    onTurnOffAgent: () -> Unit,
    onStopSpeaking: () -> Unit,
    onConfirmAction: () -> Unit,
    onCancelConfirmation: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val greeting = com.deep.dive.core.GreetingHelper.formatGreeting(settings.username, localHour)

    val activeModel = when (settings.activeProvider) {
        AIProviderType.GROQ -> settings.groqModel
        AIProviderType.GEMINI -> settings.geminiModel
    }

    if (state.pendingDeleteConfirmation && state.pendingConfirmation != null) {
        AlertDialog(
            onDismissRequest = onCancelConfirmation,
            containerColor = NavyCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Confirm Destructive Action") },
            text = { Text(state.pendingConfirmation.description) },
            confirmButton = {
                TextButton(
                    onClick = onConfirmAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelConfirmation,
                    colors = ButtonDefaults.textButtonColors(contentColor = SoftTeal)
                ) { Text("Cancel") }
            }
        )
    }

    val (agentAccent, agentContainer, agentDescription) = when (state.agentState) {
        AgentState.OFF -> Triple(StatusOff, NavyCard, "Agent is idle. Tap Start Agent or the mic button to begin.")
        AgentState.STARTING -> Triple(SoftBlue, SoftBlueDim, "Initializing voice agent session...")
        AgentState.LISTENING -> Triple(SoftTeal, SoftTealDim, "Listening for your voice command.")
        AgentState.PROCESSING -> Triple(MutedLavender, MutedLavenderDim, "Understanding your command with ${settings.activeProvider.displayName}...")
        AgentState.EXECUTING -> Triple(SoftMint, SoftMintDim, state.currentTask.ifBlank { "Executing Android action..." })
        AgentState.SPEAKING -> Triple(SoftMint, SoftMintDim, "Speaking response. Recognition is paused to avoid echo.")
        AgentState.ERROR -> Triple(StatusError, StatusErrorDim, "A session error occurred. Review details below.")
    }

    val (taskAccent, taskContainer) = when (state.taskState) {
        TaskState.IDLE -> StatusOff to NavyCard
        TaskState.PLANNING -> MutedLavender to MutedLavenderDim
        TaskState.EXECUTING -> SoftBlue to SoftBlueDim
        TaskState.VERIFYING -> SoftTeal to SoftTealDim
        TaskState.COMPLETED -> SoftMint to SoftMintDim
        TaskState.FAILED -> StatusError to StatusErrorDim
        TaskState.CANCELLED -> StatusAmber to StatusAmberDim
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Personalized header: DeepDive / Autonomous Agent / greeting + animated mascot logo beside it
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "DeepDive",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = "Autonomous Agent",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftTeal,
                    maxLines = 1
                )
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            com.deep.dive.ui.components.Mascot(
                modifier = Modifier.width(64.dp)
            )
        }

        // Active AI Provider indicator
        StatusPill(
            label = "${settings.activeProvider.displayName} · $activeModel",
            accentColor = SoftBlue,
            containerColor = SoftBlueDim
        )

        // Agent Status Card
        SectionCard(
            borderColor = if (state.agentState == AgentState.OFF) NavyBorder else agentAccent.copy(alpha = 0.28f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AGENT STATUS",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                StatusPill(
                    label = state.agentState.label,
                    accentColor = agentAccent,
                    containerColor = agentContainer
                )
            }

            Text(
                text = agentDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            if (state.currentTask.isNotBlank() && state.agentState == AgentState.EXECUTING) {
                Text(
                    text = "Current task: ${state.currentTask}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftMint
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Task State",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                StatusPill(
                    label = state.taskState.label,
                    accentColor = taskAccent,
                    containerColor = taskContainer
                )
            }
        }

        // Countdown confirmation banner for SEND_MESSAGE
        val pending = state.pendingConfirmation
        AnimatedVisibility(visible = pending != null && !state.pendingDeleteConfirmation) {
            if (pending != null) {
                SectionCard(
                    containerColor = StatusAmberDim.copy(alpha = 0.4f),
                    borderColor = StatusAmber.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "${pending.description} (${pending.secondsRemaining}s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusAmber
                    )
                    Button(
                        onClick = onCancelConfirmation,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusAmber,
                            contentColor = DeepNavyBg
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        // Microphone permission rationale card when not granted
        AnimatedVisibility(visible = !permissions.microphoneGranted) {
            SectionCard(
                containerColor = StatusAmberDim.copy(alpha = 0.3f),
                borderColor = StatusAmber.copy(alpha = 0.45f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = StatusAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Microphone Access Needed",
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusAmber
                    )
                }
                Text(
                    text = "DeepDive needs microphone permission to listen while the agent is active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Button(
                    onClick = onRequestMicPermission,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusAmber,
                        contentColor = DeepNavyBg
                    )
                ) {
                    Text("Grant Microphone Permission")
                }
            }
        }

        // Accessibility onboarding card when disabled
        AnimatedVisibility(visible = !permissions.accessibilityEnabled) {
            SectionCard(
                containerColor = SoftBlueDim.copy(alpha = 0.45f),
                borderColor = SoftBlue.copy(alpha = 0.45f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessibilityNew,
                        contentDescription = null,
                        tint = SoftBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Enable Accessibility Service",
                        style = MaterialTheme.typography.titleMedium,
                        color = SoftBlue
                    )
                }
                Text(
                    text = "Accessibility allows DeepDive to observe supported app interfaces and perform taps, text entry, scrolling, and navigation when you ask. You enable it manually in Android Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftBlue)
                ) {
                    Text("Open Accessibility Settings")
                }
            }
        }

        // Error message banner
        AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
            SectionCard(
                containerColor = StatusErrorDim.copy(alpha = 0.4f),
                borderColor = StatusError.copy(alpha = 0.5f)
            ) {
                Text(
                    text = "SESSION NOTICE",
                    style = MaterialTheme.typography.titleSmall,
                    color = StatusError
                )
                Text(
                    text = state.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                if (permissions.microphoneGranted) {
                    TextButton(
                        onClick = onRestartListening,
                        colors = ButtonDefaults.textButtonColors(contentColor = SoftTeal),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Retry Listening")
                    }
                }
            }
        }

        // Main circular microphone control
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MicrophoneControl(
                agentState = state.agentState,
                onClick = {
                    when (state.agentState) {
                        AgentState.OFF -> onStartAgent()
                        AgentState.ERROR -> onRestartListening()
                        AgentState.SPEAKING -> onStopSpeaking()
                        AgentState.STARTING,
                        AgentState.LISTENING,
                        AgentState.PROCESSING,
                        AgentState.EXECUTING -> onTurnOffAgent()
                    }
                }
            )
            Text(
                text = when (state.agentState) {
                    AgentState.OFF -> "Tap to Start"
                    AgentState.STARTING -> "Starting..."
                    AgentState.LISTENING -> "Listening..."
                    AgentState.PROCESSING -> "Processing..."
                    AgentState.EXECUTING -> "Executing..."
                    AgentState.SPEAKING -> "Tap to Stop Speech"
                    AgentState.ERROR -> "Tap to Retry"
                },
                style = MaterialTheme.typography.labelMedium,
                color = agentAccent
            )
        }

        // Main control buttons
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartAgent,
                    enabled = !state.isSessionActive,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftTeal,
                        contentColor = DeepNavyBg,
                        disabledContainerColor = SoftTealDim.copy(alpha = 0.4f),
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Start Agent",
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onTurnOffAgent,
                    enabled = state.isSessionActive || state.agentState != AgentState.OFF,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.isSessionActive || state.agentState != AgentState.OFF) {
                            StatusError.copy(alpha = 0.6f)
                        } else {
                            NavyBorder
                        }
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = StatusError,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Turn Off",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            OutlinedButton(
                onClick = onRestartListening,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyBorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftMint),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Restart Listening")
            }
        }

        // Latest User Voice Command Card
        SectionCard {
            Text(
                text = "LATEST VOICE COMMAND",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            val displayedCommand = when {
                state.partialTranscript.isNotBlank() -> state.partialTranscript
                state.lastCommand.isNotBlank() -> state.lastCommand
                else -> "No voice command captured yet."
            }
            val commandColor = when {
                state.partialTranscript.isNotBlank() -> SoftMint
                state.lastCommand.isNotBlank() -> TextPrimary
                else -> TextMuted
            }
            Text(
                text = displayedCommand,
                style = MaterialTheme.typography.bodyLarge,
                color = commandColor
            )
            if (state.partialTranscript.isNotBlank()) {
                Text(
                    text = "Live partial transcript...",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftTeal
                )
            }
        }

        // Latest DEEP-DIVE Response Card
        SectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LATEST RESPONSE",
                    style = MaterialTheme.typography.titleSmall,
                    color = SoftMint
                )
                if (state.agentState == AgentState.SPEAKING) {
                    TextButton(
                        onClick = onStopSpeaking,
                        colors = ButtonDefaults.textButtonColors(contentColor = StatusAmber)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Stop Speech")
                    }
                }
            }
            Text(
                text = state.lastResponse.ifBlank { "Responses will appear here after you speak a command." },
                style = MaterialTheme.typography.bodyLarge,
                color = if (state.lastResponse.isNotBlank()) TextPrimary else TextMuted
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
