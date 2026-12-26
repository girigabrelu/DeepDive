package com.deep.dive.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deep.dive.agent.AgentSessionSnapshot
import com.deep.dive.ai.ProviderConnectionState
import com.deep.dive.ai.ProviderStatusSnapshot
import com.deep.dive.core.AppPreferences
import com.deep.dive.core.PermissionStatusSnapshot
import com.deep.dive.domain.model.AIProviderType
import com.deep.dive.domain.model.SpeechLanguage
import com.deep.dive.domain.model.UserSettings
import com.deep.dive.settings.ProviderFormState
import com.deep.dive.ui.components.ConfirmClearHistoryDialog
import com.deep.dive.ui.components.ScreenHeader
import com.deep.dive.ui.components.SectionCard
import com.deep.dive.ui.components.StatusPill
import com.deep.dive.ui.theme.DeepNavyBg
import com.deep.dive.ui.theme.NavyBorder
import com.deep.dive.ui.theme.NavyBorderStrong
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
import com.deep.dive.ui.theme.TextMuted
import com.deep.dive.ui.theme.TextPrimary
import com.deep.dive.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Organized Settings screen with sections:
 * 1. AI Providers
 * 2. Setup Guide
 * 3. Privacy Policy
 * 4. Permissions
 * 5. Voice Preferences
 * 6. Agent Preferences
 * 7. Display Name
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    sessionState: AgentSessionSnapshot,
    permissions: PermissionStatusSnapshot,
    providerStatuses: Map<AIProviderType, ProviderStatusSnapshot>,
    formState: ProviderFormState,
    onActiveProviderChange: (AIProviderType) -> Unit,
    onUsernameInputChange: (String) -> Unit,
    onSaveUsername: () -> Unit,
    onGroqKeyInputChange: (String) -> Unit,
    onGeminiKeyInputChange: (String) -> Unit,
    onGroqModelInputChange: (String) -> Unit,
    onGeminiModelInputChange: (String) -> Unit,
    onSaveApiKey: (AIProviderType) -> Unit,
    onDeleteApiKey: (AIProviderType) -> Unit,
    onTestConnection: (AIProviderType) -> Unit,
    onOpenSetupGuide: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onSpeechLanguageChange: (SpeechLanguage) -> Unit,
    onTtsEnabledChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onVoiceFeedbackChange: (Boolean) -> Unit,
    onFloatingOverlayChange: (Boolean) -> Unit,
    onStartAgent: () -> Unit,
    onRestartListening: () -> Unit,
    onTurnOffAgent: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var showClearDialog by remember { mutableStateOf(false) }

    val groqStatus = providerStatuses[AIProviderType.GROQ]
        ?: ProviderStatusSnapshot(provider = AIProviderType.GROQ)
    val geminiStatus = providerStatuses[AIProviderType.GEMINI]
        ?: ProviderStatusSnapshot(provider = AIProviderType.GEMINI)

    if (showClearDialog) {
        ConfirmClearHistoryDialog(
            onConfirm = {
                showClearDialog = false
                onClearHistory()
            },
            onDismiss = { showClearDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeader(
            title = "SETTINGS",
            subtitle = "AI Providers, Guides & Preferences"
        )

        // 1. AI PROVIDERS
        SectionCard {
            Text(
                text = "AI PROVIDERS",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            Text(
                text = "ACTIVE AI PROVIDER",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AIProviderType.entries.forEach { provider ->
                    val selected = settings.activeProvider == provider
                    FilterChip(
                        selected = selected,
                        onClick = { onActiveProviderChange(provider) },
                        label = { Text(provider.displayName, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SoftTealDim,
                            selectedLabelColor = SoftMint,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NavyBorder,
                            selectedBorderColor = SoftTeal.copy(alpha = 0.5f)
                        )
                    )
                }
            }

            Text(
                text = "API keys are encrypted with Android Keystore and never logged. Client-side key storage is not equivalent to a dedicated backend proxy.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )

            HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 4.dp))

            ProviderConfigBlock(
                title = "Groq",
                status = groqStatus,
                keyInput = formState.groqKeyInput,
                onKeyInputChange = onGroqKeyInputChange,
                modelInput = formState.groqModelInput,
                onModelInputChange = onGroqModelInputChange,
                onSaveKey = { onSaveApiKey(AIProviderType.GROQ) },
                onDeleteKey = { onDeleteApiKey(AIProviderType.GROQ) },
                onTest = { onTestConnection(AIProviderType.GROQ) }
            )

            HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 6.dp))

            ProviderConfigBlock(
                title = "Gemini",
                status = geminiStatus,
                keyInput = formState.geminiKeyInput,
                onKeyInputChange = onGeminiKeyInputChange,
                modelInput = formState.geminiModelInput,
                onModelInputChange = onGeminiModelInputChange,
                onSaveKey = { onSaveApiKey(AIProviderType.GEMINI) },
                onDeleteKey = { onDeleteApiKey(AIProviderType.GEMINI) },
                onTest = { onTestConnection(AIProviderType.GEMINI) }
            )
        }

        // 2. SETUP GUIDE
        SectionCard {
            Text(
                text = "SETUP GUIDE",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            Text(
                text = "Step-by-step instructions for getting your own Groq or Google Gemini API key.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            OutlinedButton(
                onClick = onOpenSetupGuide,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("Open Setup Guide", maxLines = 1, softWrap = false)
            }
        }

        // 3. PRIVACY POLICY
        SectionCard {
            Text(
                text = "PRIVACY POLICY",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            Text(
                text = "Review how DeepDive handles your display name, AI requests, API keys, voice input, Accessibility access, and local storage.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            OutlinedButton(
                onClick = onOpenPrivacyPolicy,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("View Privacy Policy", maxLines = 1, softWrap = false)
            }
        }

        // 4. PERMISSIONS
        SectionCard {
            Text(
                text = "PERMISSIONS",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            PermissionRow(
                label = "Microphone",
                enabled = permissions.microphoneGranted,
                enabledText = "Enabled",
                disabledText = "Disabled",
                actionLabel = "Grant",
                onAction = onRequestMicPermission
            )
            HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 2.dp))
            val accessibilityStatusText = when {
                permissions.accessibilityEnabled && permissions.accessibilityConnected -> "Enabled · Connected"
                permissions.accessibilityEnabled -> "Enabled · Disconnected"
                else -> "Disabled"
            }
            PermissionRow(
                label = "Accessibility",
                enabled = permissions.accessibilityEnabled && permissions.accessibilityConnected,
                enabledText = accessibilityStatusText,
                disabledText = accessibilityStatusText,
                actionLabel = "Set Up",
                onAction = onOpenAccessibilitySettings
            )
            HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 2.dp))
            PermissionRow(
                label = "Floating overlay",
                enabled = permissions.overlayGranted,
                enabledText = "Enabled",
                disabledText = "Disabled",
                actionLabel = "Allow",
                onAction = onOpenOverlaySettings
            )
            HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Foreground agent", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                StatusPill(
                    label = if (permissions.foregroundAgentActive) "Active" else "Inactive",
                    accentColor = if (permissions.foregroundAgentActive) SoftMint else TextMuted,
                    containerColor = if (permissions.foregroundAgentActive) SoftMintDim else NavyCardElevated
                )
            }
        }

        // 5. VOICE PREFERENCES
        SectionCard {
            Text(
                text = "VOICE PREFERENCES",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            Text(
                text = "Speech Language",
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpeechLanguage.entries.forEach { lang ->
                    val selected = settings.speechLanguage == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onSpeechLanguageChange(lang) },
                        label = {
                            Text(
                                text = lang.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SoftBlueDim,
                            selectedLabelColor = SoftBlue,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NavyBorder,
                            selectedBorderColor = SoftBlue.copy(alpha = 0.5f)
                        )
                    )
                }
            }

            HorizontalDivider(color = NavyBorder, modifier = Modifier.padding(vertical = 4.dp))

            SettingsSwitchRow(
                title = "Voice Feedback",
                subtitle = "Speak DeepDive responses aloud using Text-to-Speech",
                checked = settings.voiceFeedbackEnabled,
                onCheckedChange = {
                    onVoiceFeedbackChange(it)
                    onTtsEnabledChange(it)
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speech Rate", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Text(
                        text = String.format(Locale.getDefault(), "%.2fx", settings.speechRate),
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftTeal
                    )
                }
                Slider(
                    value = settings.speechRate,
                    onValueChange = onSpeechRateChange,
                    valueRange = 0.5f..2.0f,
                    enabled = settings.voiceFeedbackEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = SoftTeal,
                        activeTrackColor = SoftTeal,
                        inactiveTrackColor = NavyBorder
                    )
                )
            }
        }

        // 6. AGENT PREFERENCES
        SectionCard {
            Text(
                text = "AGENT PREFERENCES",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )

            SettingsSwitchRow(
                title = "Floating Card",
                subtitle = "Show compact top agent card over other apps when active",
                checked = settings.floatingOverlayEnabled,
                onCheckedChange = onFloatingOverlayChange
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onStartAgent,
                    enabled = !sessionState.isSessionActive,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftTeal,
                        contentColor = DeepNavyBg,
                        disabledContainerColor = SoftTealDim,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Start", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onTurnOffAgent,
                    enabled = sessionState.isSessionActive,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (sessionState.isSessionActive) StatusError.copy(alpha = 0.55f) else NavyBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = StatusError,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Turn Off", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                }
            }

            OutlinedButton(
                onClick = onRestartListening,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NavyBorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Restart Listening", maxLines = 1, softWrap = false)
            }

            OutlinedButton(
                onClick = { showClearDialog = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Clear Command History", maxLines = 1, softWrap = false)
            }
        }

        // 7. DISPLAY NAME
        SectionCard {
            Text(
                text = "DISPLAY NAME",
                style = MaterialTheme.typography.titleSmall,
                color = SoftTeal
            )
            Text(
                text = "Stored locally on this device for your personalized greeting. Never sent to external services.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            OutlinedTextField(
                value = formState.usernameInput,
                onValueChange = onUsernameInputChange,
                label = { Text("Your Name") },
                singleLine = true,
                supportingText = {
                    Text(
                        text = "${formState.usernameInput.length}/${AppPreferences.MAX_USERNAME_LENGTH}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SoftTeal,
                    unfocusedBorderColor = NavyBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = SoftTeal,
                    unfocusedLabelColor = TextMuted,
                    cursorColor = SoftTeal
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = onSaveUsername,
                enabled = formState.usernameInput.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftTeal,
                    contentColor = DeepNavyBg,
                    disabledContainerColor = NavyCardElevated,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                Text("Save Name", maxLines = 1, softWrap = false)
            }
        }

        Text(
            text = "Developed by Glorzen Dev",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ProviderConfigBlock(
    title: String,
    status: ProviderStatusSnapshot,
    keyInput: String,
    onKeyInputChange: (String) -> Unit,
    modelInput: String,
    onModelInputChange: (String) -> Unit,
    onSaveKey: () -> Unit,
    onDeleteKey: () -> Unit,
    onTest: () -> Unit
) {
    val (pillAccent, pillContainer) = when (status.state) {
        ProviderConnectionState.CONNECTED -> SoftMint to SoftMintDim
        ProviderConnectionState.TESTING -> SoftBlue to SoftBlueDim
        ProviderConnectionState.CONFIGURED -> SoftBlue to SoftBlueDim
        ProviderConnectionState.RATE_LIMITED -> StatusAmber to StatusAmberDim
        ProviderConnectionState.NETWORK_ERROR,
        ProviderConnectionState.ERROR -> StatusError to StatusErrorDim
        ProviderConnectionState.NOT_CONFIGURED -> TextMuted to NavyCardElevated
    }

    val lastSuccessLabel = remember(status.lastSuccessTimeMs) {
        status.lastSuccessTimeMs?.let { ts ->
            val formatted = SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(ts))
            "Last verified: $formatted"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            StatusPill(
                label = status.state.label,
                accentColor = pillAccent,
                containerColor = pillContainer
            )
        }

        Text(
            text = "Saved key: ${status.maskedKey}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )

        OutlinedTextField(
            value = keyInput,
            onValueChange = onKeyInputChange,
            label = { Text("$title API Key") },
            placeholder = { Text(if (status.hasSavedKey) "Enter new key to replace" else "Paste API key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SoftTeal,
                unfocusedBorderColor = NavyBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = SoftTeal,
                unfocusedLabelColor = TextMuted,
                cursorColor = SoftTeal
            ),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = modelInput,
            onValueChange = onModelInputChange,
            label = { Text("$title Model ID") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SoftBlue,
                unfocusedBorderColor = NavyBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = SoftBlue,
                unfocusedLabelColor = TextMuted,
                cursorColor = SoftBlue
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSaveKey,
                enabled = keyInput.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftTeal,
                    contentColor = DeepNavyBg,
                    disabledContainerColor = NavyCardElevated,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
            ) {
                Text("Save Key", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = onTest,
                enabled = !status.isTesting,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = SoftBlue,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
            ) {
                Text(
                    text = if (status.isTesting) "Testing..." else "Test Connection",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (status.hasSavedKey) {
            OutlinedButton(
                onClick = onDeleteKey,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Delete $title Key", maxLines = 1, softWrap = false)
            }
        }

        if (lastSuccessLabel != null) {
            Text(text = lastSuccessLabel, style = MaterialTheme.typography.labelSmall, color = SoftMint)
        }

        val statusLine = status.lastError ?: status.lastTestResult
        if (!statusLine.isNullOrBlank()) {
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                color = when (status.state) {
                    ProviderConnectionState.CONNECTED -> SoftMint
                    ProviderConnectionState.RATE_LIMITED -> StatusAmber
                    ProviderConnectionState.ERROR,
                    ProviderConnectionState.NETWORK_ERROR -> StatusError
                    else -> TextMuted
                }
            )
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    enabled: Boolean,
    enabledText: String,
    disabledText: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(
                text = if (enabled) enabledText else disabledText,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) SoftMint else StatusError
            )
        }
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (enabled) NavyBorder else SoftTeal.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = if (enabled) TextSecondary else SoftTeal
            )
        ) {
            Text(
                text = if (enabled) "Manage" else actionLabel,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepNavyBg,
                checkedTrackColor = SoftTeal,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = DeepNavyBg,
                uncheckedBorderColor = NavyBorder
            )
        )
    }
}
