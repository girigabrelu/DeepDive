package com.deep.dive.automation

import android.content.Context
import com.deep.dive.accessibility.DeepDiveAccessibilityService
import com.deep.dive.accessibility.ScreenObservation

/**
 * Provides fresh screen observations from [DeepDiveAccessibilityService].
 */
class ScreenObservationManager(
    private val context: Context
) {
    fun isAccessibilityReady(): Boolean {
        return DeepDiveAccessibilityService.isEnabledInSettings(context) &&
            DeepDiveAccessibilityService.activeInstance != null
    }

    fun observe(): ScreenObservation? {
        return DeepDiveAccessibilityService.activeInstance?.captureScreenObservation()
    }

    fun observePromptSummary(): String {
        val service = DeepDiveAccessibilityService.activeInstance
        if (service == null) {
            return if (DeepDiveAccessibilityService.isEnabledInSettings(context)) {
                "Accessibility service is enabled but currently reconnecting."
            } else {
                "Accessibility service is not enabled. Only OPEN_APP commands can run without it."
            }
        }
        return service.captureScreenObservation()?.toPromptSummary()
            ?: "No active window content is currently exposed."
    }
}
