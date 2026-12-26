package com.deep.dive.core

import java.util.Calendar

/**
 * Computes time-of-day greetings according to the device's local clock:
 * - 05:00 to 11:59 -> Good morning
 * - 12:00 to 16:59 -> Good afternoon
 * - 17:00 to 04:59 -> Good evening
 */
object GreetingHelper {

    fun greetingPrefixForHour(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    fun formatGreeting(username: String, hourOfDay: Int = currentLocalHour()): String {
        val prefix = greetingPrefixForHour(hourOfDay)
        val cleanName = username.trim()
        return if (cleanName.isEmpty()) prefix else "$prefix, $cleanName"
    }

    fun currentLocalHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
}
