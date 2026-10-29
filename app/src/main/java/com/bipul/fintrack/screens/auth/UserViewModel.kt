package com.bipul.fintrack.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.entity.UserEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.UserRepository
import com.bipul.fintrack.util.security.PasswordHasher
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class UserViewModel @Inject constructor(
    private val repository: UserRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    fun registerUser(
        fullName: String,
        username: String,
        email: String,
        passwordHash: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            if (repository.usernameExists(username)) {
                onResult(false, "Username already exists")
                return@launch
            }

            if (repository.emailExists(email)) {
                onResult(false, "Email already exists")
                return@launch
            }

            val user = UserEntity(
                fullName = fullName,
                username = username,
                email = email,
                passwordHash = passwordHash
            )

            repository.insertUser(user)

            onResult(true, "Account created successfully")
        }
    }

    fun loginUser(
        emailOrUsername: String,
        passwordHash: String,
        rememberMe: Boolean,
        onResult: (UserEntity?) -> Unit
    ) {
        viewModelScope.launch {

            val user = if (emailOrUsername.contains("@")) {

                repository.loginByEmail(
                    email = emailOrUsername,
                    passwordHash = passwordHash
                )

            } else {

                repository.loginByUsername(
                    username = emailOrUsername,
                    passwordHash = passwordHash
                )
            }

            if (user != null) {
                // Save logged-in user's ID
                sessionManager.setUserId(user.userId)

                // Save Remember Me preference
                sessionManager.setRememberMe(rememberMe)
            }

            onResult(user)
        }
    }

    // Get currently logged-in user
    fun getCurrentUser(
        onResult: (UserEntity?) -> Unit
    ) {
        viewModelScope.launch {
            val userId = sessionManager.getUserId()

            if (userId == -1L) {
                onResult(null)
                return@launch
            }

            val user = repository.getUserById(userId)

            onResult(user)
        }
    }

    // Verify username and email
    fun verifyAccount(
        username: String,
        email: String,
        onResult: (UserEntity?) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.findUserByUsernameAndEmail(
                username = username,
                email = email
            )

            onResult(user)
        }
    }

    //Update profile
    fun updateProfile(
        fullName: String,
        username: String,
        callback: (Boolean, String) -> Unit
    ) {
        val cleanName = fullName.trim()
        val cleanUsername = username.trim()

        if (cleanName.isBlank()) {
            callback(false, "Please enter your full name")
            return
        }

        if (cleanUsername.isBlank()) {
            callback(false, "Please enter a username")
            return
        }

        viewModelScope.launch {
            try {
                val userId = sessionManager.getUserId()

                if (userId == null) {
                    callback(false, "User session not found")
                    return@launch
                }

                val user = repository.getUserById(userId)

                if (user == null) {
                    callback(false, "User not found")
                    return@launch
                }

                val updatedUser = user.copy(
                    fullName = cleanName,
                    username = cleanUsername
                )

                val rowsUpdated = repository.updateUser(updatedUser)

                if (rowsUpdated > 0) {
                    callback(true, "Profile updated successfully")
                } else {
                    callback(false, "Profile could not be updated")
                }

            } catch (e: Exception) {
                callback(
                    false,
                    e.localizedMessage ?: "Something went wrong"
                )
            }
        }
    }

    // Change password
    fun changePassword(
        currentPasswordHash: String,
        newPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val userId = sessionManager.getUserId()

                if (userId == -1L) {
                    onResult(false, "User session not found")
                    return@launch
                }

                val user = repository.getUserById(userId)

                if (user == null) {
                    onResult(false, "User not found")
                    return@launch
                }

                if (user.passwordHash != currentPasswordHash) {
                    onResult(false, "Current password is incorrect")
                    return@launch
                }

                repository.updatePassword(
                    userId = userId,
                    passwordHash = PasswordHasher.hash(newPassword)
                )

                onResult(true, "Password changed successfully")

            } catch (e: Exception) {
                onResult(false, "Failed to change password")
            }
        }
    }

    // Reset password

    fun resetPassword(
        userId: Long,
        newPassword: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val user = repository.getUserById(userId)

                if (user == null) {
                    onResult(false)
                    return@launch
                }

                repository.updatePassword(
                    userId = userId,
                    passwordHash = PasswordHasher.hash(newPassword)
                )

                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }
}
