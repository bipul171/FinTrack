
package com.bipul.fintrack.data.local.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(
    name = "settings"
)

class SettingsDataStore(
    private val context: Context
) {

    companion object {
        private val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val themeMode: Flow<String> =
        context.settingsDataStore.data.map { preferences ->
            preferences[THEME_MODE] ?: "SYSTEM"
        }

    suspend fun saveThemeMode(mode: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[THEME_MODE] = mode
        }
    }
}

