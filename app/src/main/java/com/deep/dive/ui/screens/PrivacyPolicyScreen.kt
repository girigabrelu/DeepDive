package com.deep.dive.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.deep.dive.ui.components.SectionCard
import com.deep.dive.ui.theme.SoftTeal
import com.deep.dive.ui.theme.TextMuted
import com.deep.dive.ui.theme.TextPrimary
import com.deep.dive.ui.theme.TextSecondary

/**
 * Transparent Privacy Policy matching DeepDive's actual implementation.
 */
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                    text = "Last Updated: December 26, 2026",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        PolicySection(
            title = "1. Information We Collect",
            body = "DeepDive does not require user registration and does not ask for your email address, phone number, date of birth, government identification, or account passwords.\n\nThe display name entered during first-time setup is stored locally on your device. When you use third-party AI providers or speech services, the information needed to fulfill your request is processed by those services."
        )

        PolicySection(
            title = "2. AI Providers and Third-Party Processing",
            body = "DeepDive allows you to configure your own AI provider credentials, such as Groq or Google Gemini.\n\nWhen you select an external AI provider and submit a command:\n• The command text may be sent to the selected provider for processing.\n• Relevant screen text or accessibility observations may be sent when needed for the requested task.\n• The selected provider processes the request under its own privacy policy and terms.\n• DeepDive does not control the provider's independent data-retention or processing practices."
        )

        PolicySection(
            title = "3. API Keys",
            body = "API keys are supplied directly by you and stored using Android Keystore-backed AES-GCM encrypted storage. Keys are not hardcoded, are never logged, are not displayed in full in the UI, and are only sent to authenticate requests to your configured provider.\n\nClient-side encrypted key storage does not provide the same protection as a dedicated backend proxy."
        )

        PolicySection(
            title = "4. Microphone and Voice",
            body = "DeepDive uses microphone access solely for voice commands while the agent is active. Speech recognition uses Android's installed speech recognition service, which may process audio using an online service depending on your device configuration and selected language."
        )

        PolicySection(
            title = "5. Accessibility Permission",
            body = "Accessibility access is used only to support user-requested interactions with other apps. Depending on the requested task, DeepDive may inspect visible screen content and interact with supported UI elements.\n\nRelevant screen observations may be sent to your selected AI provider when needed for action planning."
        )

        PolicySection(
            title = "6. Local Storage",
            body = "• Your display name is stored locally in app preferences (DataStore).\n• Settings and preferences are stored locally in DataStore.\n• API keys are stored locally using Android Keystore-backed encrypted storage.\n• Command history (commands, responses, timestamps, and statuses) is stored locally in an on-device Room database and can be cleared from History or Settings."
        )

        PolicySection(
            title = "7. Data Sharing",
            body = "DeepDive does not operate its own user-data collection or advertising analytics system.\n\nInformation required for an AI request is shared with the provider you select. Android system services (such as speech recognition and text-to-speech) may process information according to their own policies."
        )

        PolicySection(
            title = "8. User Control",
            body = "You can:\n• Change your display name in Settings.\n• Update or delete your configured API keys.\n• Switch between configured AI providers.\n• Clear saved command history.\n• Disable microphone permission in Android Settings.\n• Disable Accessibility permission in Android Settings.\n• Clear app data in Android Settings to remove all locally stored information."
        )

        PolicySection(
            title = "9. Contact and Developer",
            body = "DeepDive\nDeveloped by Glorzen Dev\n\nLast Updated: December 26, 2026"
        )

        Spacer(modifier = Modifier.height(8.dp))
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
