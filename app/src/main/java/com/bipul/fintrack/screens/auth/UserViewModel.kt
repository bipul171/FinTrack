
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

    // Register User
    fun registerUser(
        fullName: String,
        username: String,
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (password.length < 8) {
                    onResult(false, "Password must be at least 8 characters")
                    return@launch
                }

                if (password.any { it.isWhitespace() }) {
                    onResult(false, "Password cannot contain spaces")
                    return@launch
                }
                if (password.isBlank()) {
                    onResult(false, "Please enter a password")
                    return@launch
                }
                if (email.isBlank()) {
                    onResult(false, "Please enter your email")
                    return@launch
                }

                if (fullName.isBlank()) {
                    onResult(false, "Please enter your full name")
                    return@launch
                }
                if (username.isBlank()) {
                    onResult(false, "Please enter a username")
                    return@launch
                }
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
                    passwordHash = PasswordHasher.hash(password)
                )

                repository.insertUser(user)

                onResult(true, "Account created successfully")

            } catch (e: Exception) {
                onResult(false, "Registration failed")
            }
        }
    }

    // Login User
    fun loginUser(
        emailOrUsername: String,
        password: String,
        rememberMe: Boolean,
        onResult: (UserEntity?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val identifier = emailOrUsername.trim()

                val user = if (identifier.contains("@")) {
                    repository.getUserByEmail(identifier)
                } else {
                    repository.getUserByUsername(identifier)
                }

                if (user == null) {
                    onResult(null)
                    return@launch
                }

                if (!PasswordHasher.verify(password, user.passwordHash)) {
                    onResult(null)
                    return@launch
                }

                // Upgrade old SHA-256 hash after successful login
                if (PasswordHasher.needsUpgrade(user.passwordHash)) {
                    repository.updatePassword(
                        userId = user.userId,
                        passwordHash = PasswordHasher.hash(password)
                    )
                }

                sessionManager.setUserId(user.userId)
                sessionManager.setRememberMe(rememberMe)

                onResult(user)

            } catch (e: Exception) {
                onResult(null)
            }
        }
    }

    // Get Current User
    fun getCurrentUser(
        onResult: (UserEntity?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val userId = sessionManager.getUserId()

                if (userId <= 0L) {
                    onResult(null)
                    return@launch
                }

                val user = repository.getUserById(userId)
                onResult(user)

            } catch (e: Exception) {
                onResult(null)
            }
        }
    }

    // Verify username and email
    fun verifyAccount(
        username: String,
        email: String,
        onResult: (UserEntity?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val user = repository.findUserByUsernameAndEmail(
                    username = username,
                    email = email
                )

                onResult(user)

            } catch (e: Exception) {
                onResult(null)
            }
        }
    }

    // Update Profile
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

                if (userId <= 0L) {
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

    // Change Password
    fun changePassword(
        currentPassword: String,
        newPassword: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val userId = sessionManager.getUserId()

                if (userId <= 0L) {
                    onResult(false, "User session not found")
                    return@launch
                }

                if (newPassword.length < 8) {
                    onResult(false, "New password must be at least 8 characters")
                    return@launch
                }

                if (newPassword.any { it.isWhitespace() }) {
                    onResult(false, "Password cannot contain spaces")
                    return@launch
                }

                if (currentPassword == newPassword) {
                    onResult(false, "New password must be different from current password")
                    return@launch
                }

                val user = repository.getUserById(userId)

                if (user == null) {
                    onResult(false, "User not found")
                    return@launch
                }

                if (!PasswordHasher.verify(
                        currentPassword,
                        user.passwordHash
                    )
                ) {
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

    // Reset Password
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
