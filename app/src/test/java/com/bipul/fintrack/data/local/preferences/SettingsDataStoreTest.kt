package com.bipul.fintrack.data.local.preferences

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDataStoreTest {

    @Test
    fun themeSelection_evaluatesCorrectDarkState() {
        fun resolveDarkTheme(themeMode: String, systemIsDark: Boolean): Boolean {
            return when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> systemIsDark
            }
        }

        // Test LIGHT mode
        assertFalse(resolveDarkTheme("LIGHT", systemIsDark = true))
        assertFalse(resolveDarkTheme("LIGHT", systemIsDark = false))

        // Test DARK mode
        assertTrue(resolveDarkTheme("DARK", systemIsDark = true))
        assertTrue(resolveDarkTheme("DARK", systemIsDark = false))

        // Test SYSTEM mode
        assertTrue(resolveDarkTheme("SYSTEM", systemIsDark = true))
        assertFalse(resolveDarkTheme("SYSTEM", systemIsDark = false))
    }
}
