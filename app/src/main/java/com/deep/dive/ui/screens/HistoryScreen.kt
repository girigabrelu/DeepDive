package com.deep.dive.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.deep.dive.core.CommandStatus
import com.deep.dive.domain.model.CommandHistoryItem
import com.deep.dive.ui.components.ConfirmClearHistoryDialog
import com.deep.dive.ui.components.ScreenHeader
import com.deep.dive.ui.components.SectionCard
import com.deep.dive.ui.components.StatusPill
import com.deep.dive.ui.theme.SoftMint
import com.deep.dive.ui.theme.SoftMintDim
import com.deep.dive.ui.theme.SoftTeal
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

@Composable
fun HistoryScreen(
    items: List<CommandHistoryItem>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    if (showConfirmDialog) {
        ConfirmClearHistoryDialog(
            onConfirm = {
                showConfirmDialog = false
                onClearHistory()
            },
            onDismiss = { showConfirmDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        ScreenHeader(
            title = "HISTORY",
            subtitle = if (items.isEmpty()) {
                "No recorded commands"
            } else {
                "${items.size} recorded ${if (items.size == 1) "command" else "commands"}"
            },
            trailingContent = if (items.isNotEmpty()) {
                {
                    TextButton(
                        onClick = { showConfirmDialog = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = StatusError)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Clear")
                    }
                }
            } else {
                null
            }
        )

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = SoftTeal.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "No Command History Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Voice commands you speak while DeepDive is active will appear here, newest first.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = items,
                    key = { it.id }
                ) { item ->
                    HistoryItemCard(item = item)
                }
            }
        }
    }
}

@Composable
private fun HistoryItemCard(item: CommandHistoryItem) {
    val (accent, container) = when (item.status) {
        CommandStatus.COMPLETED -> SoftMint to SoftMintDim
        CommandStatus.FAILED -> StatusError to StatusErrorDim
        CommandStatus.CANCELLED -> StatusAmber to StatusAmberDim
    }
    val formattedTime = remember(item.timestamp) {
        SimpleDateFormat("MMM d, yyyy · HH:mm:ss", Locale.getDefault())
            .format(Date(item.timestamp))
    }

    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            StatusPill(
                label = item.status.label,
                accentColor = accent,
                containerColor = container
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "COMMAND",
                style = MaterialTheme.typography.labelSmall,
                color = SoftTeal
            )
            Text(
                text = item.command,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "RESPONSE",
                style = MaterialTheme.typography.labelSmall,
                color = SoftMint
            )
            Text(
                text = item.response,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}
