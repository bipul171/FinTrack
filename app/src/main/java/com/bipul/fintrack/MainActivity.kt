
package com.bipul.fintrack

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.rememberNavController
import com.bipul.fintrack.data.local.preferences.BiometricPreferences
import com.bipul.fintrack.data.local.preferences.SettingsDataStore
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.navigation.WelcomeNavGraph
import com.bipul.fintrack.ui.theme.FinTrackTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val settingsDataStore = SettingsDataStore(this)
        val sessionManager = SessionManager(this)
        val biometricPreferences = BiometricPreferences(this)

        setContent {
            val themeMode by settingsDataStore.themeMode.collectAsState(
                initial = "SYSTEM"
            )

            val systemDarkTheme = isSystemInDarkTheme()

            val darkTheme = when (themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> systemDarkTheme
            }

            FinTrackTheme(darkTheme = darkTheme) {
                val navController = rememberNavController()

                WelcomeNavGraph(
                    navController = navController,
                    sessionManager = sessionManager,
                    biometricPreferences = biometricPreferences,
                    activity = this@MainActivity
                )
            }
        }
    }
}
