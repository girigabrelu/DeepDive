package com.deep.dive

import com.deep.dive.core.GreetingHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingHelperTest {

    @Test
    fun morningGreetingRange5To11() {
        assertEquals("Good morning, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 5))
        assertEquals("Good morning, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 11))
    }

    @Test
    fun afternoonGreetingRange12To16() {
        assertEquals("Good afternoon, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 12))
        assertEquals("Good afternoon, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 16))
    }

    @Test
    fun eveningGreetingRange17To4() {
        assertEquals("Good evening, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 17))
        assertEquals("Good evening, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 0))
        assertEquals("Good evening, Giri", GreetingHelper.formatGreeting("Giri", hourOfDay = 4))
    }

    @Test
    fun missingUsernameFallsBackCleanly() {
        assertEquals("Good morning", GreetingHelper.formatGreeting("   ", hourOfDay = 9))
    }
}
