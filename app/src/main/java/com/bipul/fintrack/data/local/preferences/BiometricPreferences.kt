
package com.bipul.fintrack.data.local.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.biometricDataStore by preferencesDataStore(
    name = "biometric_settings"
)

class BiometricPreferences(
    private val context: Context
) {

    companion object {
        private val BIOMETRIC_ENABLED =
            booleanPreferencesKey("biometric_enabled")
    }

    val isBiometricEnabled: Flow<Boolean> =
        context.biometricDataStore.data.map { preferences ->
            preferences[BIOMETRIC_ENABLED] ?: false
        }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.biometricDataStore.edit { preferences ->
            preferences[BIOMETRIC_ENABLED] = enabled
        }
    }
}
