package com.deep.dive.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deep.dive.ui.components.SectionCard
import com.deep.dive.ui.theme.SoftBlue
import com.deep.dive.ui.theme.SoftBlueDim
import com.deep.dive.ui.theme.SoftTeal
import com.deep.dive.ui.theme.TextMuted
import com.deep.dive.ui.theme.TextPrimary
import com.deep.dive.ui.theme.TextSecondary

/**
 * Transparent Privacy Policy matching DeepDive's actual V1.0.3 implementation.
 * Uses LazyColumn for smooth offline scrolling.
 */
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = TextPrimary
                    )
                }
                Column {
                    Text(
                        text = "Privacy Policy — DeepDive",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Version 1.0.3 · Last Updated: December 26, 2026",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        item(key = "dev_notice") {
            SectionCard(
                containerColor = SoftBlueDim.copy(alpha = 0.5f),
                borderColor = SoftBlue.copy(alpha = 0.35f)
            ) {
                Text(
                    text = "ACTIVE DEVELOPMENT NOTICE",
                    style = MaterialTheme.typography.titleSmall,
                    color = SoftBlue
                )
                Text(
                    text = "DeepDive is currently under active development. We continuously work to improve reliability, security, and user experience. If you encounter an issue or unexpected behavior, please report it through the Report a Problem option. Your feedback helps us improve DeepDive.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        }

        item(key = "sec_1") {
            PolicySection(
                title = "1. No Tracking or Account Required",
                body = "DeepDive does not operate its own user-data collection or advertising analytics system. It does not require registration or ask for your email address, phone number, date of birth, government ID, or account passwords."
            )
        }

        item(key = "sec_2") {
            PolicySection(
                title = "2. What Stays On-Device",
                body = "• Your display name is stored locally in DataStore and used only for personalized greetings.\n• Your app settings and model preferences are stored locally in DataStore.\n• API keys are stored locally using Android Keystore-backed AES-GCM encryption.\n• Command history (commands, responses, timestamps, and result statuses) is stored locally in an on-device Room database."
            )
        }

        item(key = "sec_3") {
            PolicySection(
                title = "3. What May Be Sent Externally",
                body = "Because DeepDive connects to cloud AI providers you configure (such as Groq or Google Gemini), not all information stays on-device.\n\nWhen you submit a command:\n• Your command text and relevant prompts are sent to your selected AI provider.\n• Relevant visible screen text or accessibility observations may be included when needed to plan the requested action.\n• Those providers process requests under their own privacy policies and terms. DeepDive does not control their data-retention or processing practices."
            )
        }

        item(key = "sec_4") {
            PolicySection(
                title = "4. API Keys",
                body = "API keys are supplied by you, encrypted on-device with Android Keystore, never hardcoded, never logged, and never sent to unrelated services. Client-side encrypted storage does not provide the same protection as a dedicated backend proxy."
            )
        }

        item(key = "sec_5") {
            PolicySection(
                title = "5. Microphone and Speech Recognition",
                body = "Microphone access is used only for voice commands while the agent is active. Voice input is processed using Android's configured speech-recognition service, which may transmit audio online depending on your device settings and selected language."
            )
        }

        item(key = "sec_6") {
            PolicySection(
                title = "6. Accessibility Permission",
                body = "When enabled by you, Accessibility access is used only to observe visible UI elements and perform user-requested interactions with other apps. Relevant screen observations may be sent to your chosen AI provider when needed for task planning."
            )
        }

        item(key = "sec_7") {
            PolicySection(
                title = "7. Managing & Deleting Your Data",
                body = "You can delete saved API keys directly from Settings → AI Providers, clear local command history from History or Settings → Agent Preferences, change your display name in Settings → Display Name, revoke permissions in Android Settings, or clear app data in Android Settings to remove all locally stored information."
            )
        }

        item(key = "sec_8") {
            PolicySection(
                title = "8. Developer",
                body = "DeepDive · Autonomous Voice Agent\nDeveloped by Glorzen Dev\n\nLast Updated: December 26, 2026"
            )
        }

        item(key = "footer") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Developed by Glorzen Dev",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    body: String
) {
    SectionCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = SoftTeal
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}
