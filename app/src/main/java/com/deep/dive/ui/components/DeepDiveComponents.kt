package com.deep.dive.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deep.dive.core.AgentState
import com.deep.dive.ui.theme.DeepNavyBg
import com.deep.dive.ui.theme.MutedLavender
import com.deep.dive.ui.theme.MutedLavenderDim
import com.deep.dive.ui.theme.NavyBorder
import com.deep.dive.ui.theme.NavyCard
import com.deep.dive.ui.theme.NavyCardElevated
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
import com.deep.dive.ui.theme.TextPrimary
import com.deep.dive.ui.theme.TextSecondary

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = NavyCard,
    borderColor: Color = NavyBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(0.75.dp, borderColor.copy(alpha = 0.65f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(0.75.dp, accentColor.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor
        )
    }
}

@Composable
fun MicrophoneControl(
    agentState: AgentState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )

    val (accentColor, bgColor, icon, description) = when (agentState) {
        AgentState.OFF -> MicStyle(
            accent = StatusOff,
            background = NavyCardElevated,
            icon = Icons.Rounded.MicOff,
            description = "Start DeepDive voice agent"
        )
        AgentState.STARTING -> MicStyle(
            accent = SoftBlue,
            background = SoftBlueDim,
            icon = Icons.Rounded.Sync,
            description = "Starting voice agent"
        )
        AgentState.LISTENING -> MicStyle(
            accent = SoftTeal,
            background = SoftTealDim,
            icon = Icons.Rounded.Mic,
            description = "Listening for voice command. Tap to turn off."
        )
        AgentState.PROCESSING -> MicStyle(
            accent = MutedLavender,
            background = MutedLavenderDim,
            icon = Icons.Rounded.GraphicEq,
            description = "Processing voice command"
        )
        AgentState.EXECUTING -> MicStyle(
            accent = SoftMint,
            background = SoftMintDim,
            icon = Icons.Rounded.Sync,
            description = "Executing Android action"
        )
        AgentState.SPEAKING -> MicStyle(
            accent = SoftMint,
            background = SoftMintDim,
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            description = "Speaking response. Tap to stop speaking."
        )
        AgentState.ERROR -> MicStyle(
            accent = StatusError,
            background = StatusErrorDim,
            icon = Icons.Rounded.PriorityHigh,
            description = "Agent error. Tap to retry listening."
        )
    }

    val isPulsing = agentState == AgentState.LISTENING || agentState == AgentState.SPEAKING
    val isSpinning = agentState == AgentState.STARTING ||
        agentState == AgentState.PROCESSING ||
        agentState == AgentState.EXECUTING

    Box(
        modifier = modifier
            .size(164.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        // Subtle outer breathing ring while listening or speaking
        if (isPulsing) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.18f),
                        shape = CircleShape
                    )
            )
        }

        // Subtle rotating arc while starting or processing
        if (isSpinning) {
            Canvas(modifier = Modifier.size(146.dp)) {
                drawArc(
                    color = accentColor.copy(alpha = 0.14f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawArc(
                    color = accentColor.copy(alpha = 0.7f),
                    startAngle = sweepAngle,
                    sweepAngle = 80f,
                    useCenter = false,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Primary circular microphone button
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = if (agentState == AgentState.OFF) 0.3f else 0.5f),
                    shape = CircleShape
                )
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (agentState == AgentState.OFF) TextSecondary else accentColor,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

private data class MicStyle(
    val accent: Color,
    val background: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val description: String
)

@Composable
fun ConfirmClearHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "Clear Command History?",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Text(
                text = "This will permanently remove all saved voice commands and responses from this device.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
            ) {
                Text("Clear All")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = SoftTeal)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DeepNavyBg)
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SoftTeal
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}
