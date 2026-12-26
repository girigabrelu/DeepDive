package com.deep.dive.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.deep.dive.accessibility.DeepDiveAccessibilityService

/**
 * Snapshot of all permissions required by DeepDive.
 * Separates [accessibilityEnabled] (system setting) from [accessibilityConnected] (live service binding).
 */
data class PermissionStatusSnapshot(
    val microphoneGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationGranted: Boolean = true,
    val foregroundAgentActive: Boolean = false
)

object PermissionHelper {

    fun snapshot(context: Context, foregroundAgentActive: Boolean): PermissionStatusSnapshot {
        val mic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val accessibilityEnabled = DeepDiveAccessibilityService.isEnabledInSettings(context)
        val accessibilityConnected = DeepDiveAccessibilityService.isConnected.value &&
            DeepDiveAccessibilityService.activeInstance != null
        val overlay = Settings.canDrawOverlays(context)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return PermissionStatusSnapshot(
            microphoneGranted = mic,
            accessibilityEnabled = accessibilityEnabled,
            accessibilityConnected = accessibilityConnected,
            overlayGranted = overlay,
            notificationGranted = notifications,
            foregroundAgentActive = foregroundAgentActive
        )
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openExternalUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
