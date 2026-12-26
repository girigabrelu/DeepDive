package com.deep.dive.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.deep.dive.ui.components.SectionCard
import com.deep.dive.ui.theme.SoftBlue
import com.deep.dive.ui.theme.SoftTeal
import com.deep.dive.ui.theme.StatusError
import com.deep.dive.ui.theme.StatusErrorDim
import com.deep.dive.ui.theme.TextPrimary
import com.deep.dive.ui.theme.TextSecondary

/**
 * Clean step-by-step AI provider setup guide for Groq and Google Gemini.
 */
@Composable
fun SetupGuideScreen(
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    text = "Setup Guide",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Configure your own Groq or Gemini API key",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftTeal
                )
            }
        }

        // Groq Setup Guide Card
        GuideCard(
            title = "Groq Setup Guide",
            steps = listOf(
                "Visit https://console.groq.com/",
                "Create or sign in to a Groq account.",
                "Open the API Keys section.",
                "Generate a new API key.",
                "Copy the key.",
                "Open DeepDive Settings.",
                "Select Groq.",
                "Paste the API key.",
                "Enter or select a supported model ID.",
                "Press Save Key.",
                "Press Test Connection.",
                "Verify the connection status."
            ),
            warning = "Never share your API key with other people. API availability, model access, usage limits and free-tier quotas are controlled by Groq and may change.",
            buttonLabel = "Open Groq Console",
            onOpen = { onOpenUrl("https://console.groq.com/") }
        )

        // Gemini Setup Guide Card
        GuideCard(
            title = "Gemini Setup Guide",
            steps = listOf(
                "Visit https://aistudio.google.com/",
                "Sign in with a Google account.",
                "Open the API key creation section.",
                "Generate a Gemini API key.",
                "Copy the key.",
                "Open DeepDive Settings.",
                "Select Gemini.",
                "Paste the API key.",
                "Enter or select a currently supported Gemini model ID.",
                "Press Save Key.",
                "Press Test Connection.",
                "Verify the connection status."
            ),
            warning = "Gemini API availability, model access, free-tier limits and quotas depend on Google's current policies and account eligibility.",
            buttonLabel = "Open Google AI Studio",
            onOpen = { onOpenUrl("https://aistudio.google.com/") }
        )

        Text(
            text = "Never share your API keys with anyone or with DeepDive support. Free-tier availability and quotas may change at any time.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun GuideCard(
    title: String,
    steps: List<String>,
    warning: String,
    buttonLabel: String,
    onOpen: () -> Unit
) {
    SectionCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = SoftTeal
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.forEachIndexed { index, step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${index + 1}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftBlue
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        SectionCard(
            containerColor = StatusErrorDim.copy(alpha = 0.4f),
            borderColor = StatusError.copy(alpha = 0.35f)
        ) {
            Text(
                text = warning,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }

        OutlinedButton(
            onClick = onOpen,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SoftBlue.copy(alpha = 0.45f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftBlue),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = buttonLabel, maxLines = 1, softWrap = false)
        }
    }
}
