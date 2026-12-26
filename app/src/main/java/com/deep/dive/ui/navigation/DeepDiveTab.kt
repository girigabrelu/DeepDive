package com.deep.dive.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class DeepDiveTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    AGENT(route = "agent", label = "Agent", icon = Icons.Rounded.Mic),
    HISTORY(route = "history", label = "History", icon = Icons.Rounded.History),
    SETTINGS(route = "settings", label = "Settings", icon = Icons.Rounded.Settings)
}
