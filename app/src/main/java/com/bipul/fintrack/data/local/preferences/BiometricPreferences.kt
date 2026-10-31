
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

    fun isBiometricEnabled(userId: Long): Flow<Boolean> {
        val biometricKey = booleanPreferencesKey(
            "biometric_enabled_$userId"
        )

        return context.biometricDataStore.data.map { preferences ->
            preferences[biometricKey] ?: false
        }
    }

    suspend fun setBiometricEnabled(
        userId: Long,
        enabled: Boolean
    ) {
        val biometricKey = booleanPreferencesKey(
            "biometric_enabled_$userId"
        )

        context.biometricDataStore.edit { preferences ->
            preferences[biometricKey] = enabled
        }
    }
}
