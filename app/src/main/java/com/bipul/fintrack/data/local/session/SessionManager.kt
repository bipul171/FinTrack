package com.bipul.fintrack.data.local.session

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SessionManager(context: Context) {

    private val preferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(
            "fintrack_session",
            Context.MODE_PRIVATE
        )

    // Current logged-in user ID
    private val _userId = MutableStateFlow(
        preferences.getLong(KEY_USER_ID, DEFAULT_USER_ID)
    )

    @get:JvmName("getUserIdStateFlow")
    val userId: StateFlow<Long> = _userId.asStateFlow()

    // Listen for session changes from other SessionManager instances
    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->

            if (key == KEY_USER_ID) {
                _userId.value = prefs.getLong(
                    KEY_USER_ID,
                    DEFAULT_USER_ID
                )
            }
        }

    init {
        preferences.registerOnSharedPreferenceChangeListener(
            preferenceListener
        )
    }

    // Remember Me
    fun setRememberMe(enabled: Boolean) {
        preferences.edit()
            .putBoolean(KEY_REMEMBER_ME, enabled)
            .apply()
    }

    fun isRememberMeEnabled(): Boolean {
        return preferences.getBoolean(KEY_REMEMBER_ME, false)
    }

    // Set current user
    fun setUserId(userId: Long) {

        val validUserId = if (userId > 0L) {
            userId
        } else {
            DEFAULT_USER_ID
        }

        _userId.value = validUserId

        preferences.edit()
            .putLong(KEY_USER_ID, validUserId)
            .apply()
    }

    // Get current user ID (backward compatible)
    fun getUserId(): Long {
        return _userId.value
    }

    // Observe current user ID
    fun observeUserId(): StateFlow<Long> {
        return userId
    }

    // Clear complete session on logout
    fun clearSession() {

        _userId.value = DEFAULT_USER_ID

        preferences.edit()
            .clear()
            .apply()
    }

    companion object {
        private const val KEY_USER_ID = "user_id"
        private const val KEY_REMEMBER_ME = "remember_me"
        private const val DEFAULT_USER_ID = -1L
    }
}