package com.vita.healthtracker.data.prefs

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsPreferencesTimeValidationTest {

    @Test
    fun `accepts arbitrary valid HH_mm times and rejects invalid strings`() {
        assertEquals(LocalTime.of(7, 35), SettingsPreferences.parseValidatedTime("07:35"))
        assertEquals(LocalTime.of(23, 59), SettingsPreferences.parseValidatedTime("23:59"))
        assertEquals(LocalTime.of(0, 0), SettingsPreferences.parseValidatedTime("00:00"))
        assertEquals(LocalTime.of(6, 5), SettingsPreferences.parseValidatedTime("6:05"))

        assertNull(SettingsPreferences.parseValidatedTime("24:00"))
        assertNull(SettingsPreferences.parseValidatedTime("12:60"))
        assertNull(SettingsPreferences.parseValidatedTime("-1:10"))
        assertNull(SettingsPreferences.parseValidatedTime("not-a-time"))
        assertNull(SettingsPreferences.parseValidatedTime("12:5"))

        assertEquals("07:05", SettingsPreferences.formatTime(LocalTime.of(7, 5)))
    }
}
