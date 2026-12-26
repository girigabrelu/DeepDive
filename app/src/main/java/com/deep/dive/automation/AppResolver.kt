package com.deep.dive.automation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Resolves human-readable app names (e.g. "WhatsApp", "YouTube", "Chrome") to
 * actual installed Android package names using [PackageManager].
 */
class AppResolver(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    data class ResolvedApp(
        val label: String,
        val packageName: String
    )

    fun resolveApp(requestedName: String): ResolvedApp? {
        val query = requestedName.trim().lowercase()
        if (query.isEmpty()) return null

        val aliases = mapOf(
            "settings" to listOf("settings", "device settings"),
            "phone" to listOf("phone", "dialer", "contacts"),
            "messages" to listOf("messages", "messaging", "sms"),
            "camera" to listOf("camera"),
            "chrome" to listOf("chrome", "google chrome", "browser"),
            "youtube" to listOf("youtube"),
            "whatsapp" to listOf("whatsapp", "whats app"),
            "gmail" to listOf("gmail", "mail"),
            "maps" to listOf("maps", "google maps"),
            "play store" to listOf("play store", "google play", "google play store")
        )

        val candidates = getLaunchableApps()

        // 1. Exact label match
        candidates.firstOrNull { it.label.lowercase() == query }?.let { return it }

        // 2. Known alias match
        val aliasGroup = aliases.entries.firstOrNull { (key, values) ->
            key == query || query in values
        }?.value
        if (aliasGroup != null) {
            candidates.firstOrNull { app ->
                val labelLower = app.label.lowercase()
                aliasGroup.any { alias -> labelLower == alias || labelLower.contains(alias) }
            }?.let { return it }
        }

        // 3. Substring label match (prefer shortest match to avoid picking unrelated plugins)
        candidates
            .filter { it.label.lowercase().contains(query) }
            .minByOrNull { it.label.length }
            ?.let { return it }

        // 4. Direct package-name match if query looks like one
        if (query.contains('.')) {
            candidates.firstOrNull { it.packageName.lowercase() == query }?.let { return it }
        }

        return null
    }

    fun launchApp(resolved: ResolvedApp): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(resolved.packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getLaunchableApps(): List<ResolvedApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        return resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
            if (label.isEmpty()) null else ResolvedApp(label = label, packageName = pkg)
        }
    }
}
