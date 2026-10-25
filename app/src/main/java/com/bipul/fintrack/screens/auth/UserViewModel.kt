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

    // Change password
    fun changePassword(
        userId: Long,
        newPassword: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val passwordHash = PasswordHasher.hash(newPassword)

            repository.updatePassword(
                userId = userId,
                passwordHash = passwordHash
            )

            onResult(true)
        }
    }
}
