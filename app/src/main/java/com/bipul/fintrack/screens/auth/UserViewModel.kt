package com.bipul.fintrack.screens.auth

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.bipul.fintrack.data.local.entity.UserEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.remote.firestore.FirestoreSyncService
import com.bipul.fintrack.data.remote.firestore.model.UserProfileDto
import com.bipul.fintrack.data.repository.FirebaseAuthRepository
import com.bipul.fintrack.data.repository.UserRepository
import com.bipul.fintrack.data.sync.SyncWorker
import com.bipul.fintrack.util.image.ImageStorageHelper
import com.bipul.fintrack.util.security.PasswordHasher
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel responsible for user registration, authentication, identity resolution across devices,
 * session management, and profile updates.
 */
@HiltViewModel
class UserViewModel @Inject constructor(
    private val repository: UserRepository,
    private val sessionManager: SessionManager,
    private val firestoreSyncService: FirestoreSyncService,
    val firebaseAuthRepository: FirebaseAuthRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    val currentUser: StateFlow<UserEntity?> = flow {
        val userId = sessionManager.getUserId()
        if (userId > 0L) {
            emit(repository.getUserById(userId))
        } else {
            emit(null)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    /**
     * Schedules immediate background synchronization via WorkManager for the given Firebase UID.
     */
    private fun triggerLoginSync(firebaseUid: String?) {
        if (!firebaseUid.isNullOrBlank()) {
            runCatching { SyncWorker.scheduleSync(appContext, firebaseUid) }
        }
    }

    private suspend fun ensureMinDuration(startTime: Long, minMs: Long = 1500L) {
        val elapsed = System.currentTimeMillis() - startTime
        val remaining = minMs - elapsed
        if (remaining > 0) {
            delay(remaining)
        }
    }

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /**
     * Registers a new user with Firebase Auth, creates initial profile in Cloud Firestore,
     * and inserts a corresponding record into local Room DB.
     */
    fun registerUser(
        fullName: String,
        username: String,
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            val startTime = System.currentTimeMillis()
            try {
                val cleanName = fullName.trim()
                val cleanUsername = username.trim()
                val cleanEmail = email.trim()

                if (password.length < 8) {
                    onResult(false, "Password must be at least 8 characters")
                    _isLoading.value = false
                    return@launch
                }

                if (password.any { it.isWhitespace() }) {
                    onResult(false, "Password cannot contain spaces")
                    _isLoading.value = false
                    return@launch
                }
                if (password.isBlank()) {
                    onResult(false, "Please enter a password")
                    _isLoading.value = false
                    return@launch
                }
                if (cleanEmail.isBlank()) {
                    onResult(false, "Please enter your email")
                    _isLoading.value = false
                    return@launch
                }

                if (cleanName.isBlank()) {
                    onResult(false, "Please enter your full name")
                    _isLoading.value = false
                    return@launch
                }
                if (cleanUsername.isBlank()) {
                    onResult(false, "Please enter a username")
                    _isLoading.value = false
                    return@launch
                }
                if (repository.usernameExists(cleanUsername)) {
                    onResult(false, "Username already exists")
                    _isLoading.value = false
                    return@launch
                }

                if (repository.emailExists(cleanEmail)) {
                    onResult(false, "Email already exists")
                    _isLoading.value = false
                    return@launch
                }

                // 1. Create Firebase user online
                val firebaseResult = firebaseAuthRepository.signUp(cleanEmail, password)
                if (firebaseResult.isFailure) {
                    val errorMsg = firebaseResult.exceptionOrNull()?.localizedMessage ?: "Registration failed"
                    ensureMinDuration(startTime)
                    onResult(false, errorMsg)
                    _isLoading.value = false
                    return@launch
                }

                val firebaseUser = firebaseResult.getOrNull()
                val firebaseUid = firebaseUser?.uid
                val currentTime = System.currentTimeMillis()

                // 2. Upload Initial User Profile to Cloud Firestore immediately
                if (!firebaseUid.isNullOrBlank()) {
                    val initialProfileDto = UserProfileDto(
                        firebaseUid = firebaseUid,
                        fullName = cleanName,
                        username = cleanUsername,
                        email = cleanEmail,
                        profileImagePath = null,
                        updatedAt = currentTime
                    )
                    runCatching {
                        firestoreSyncService.uploadProfile(firebaseUid, initialProfileDto)
                    }
                }

                // 3. Send Email Verification
                firebaseAuthRepository.sendEmailVerification()

                // 4. Insert into Room Local Database
                val user = UserEntity(
                    fullName = cleanName,
                    username = cleanUsername,
                    email = cleanEmail,
                    passwordHash = PasswordHasher.hash(password),
                    firebaseUid = firebaseUid,
                    updatedAt = currentTime
                )

                try {
                    repository.insertUser(user)
                } catch (roomException: Exception) {
                    ensureMinDuration(startTime)
                    onResult(true, "Online account created, but local setup failed. You can sign in once your email is verified.")
                    _isLoading.value = false
                    return@launch
                }

                ensureMinDuration(startTime)
                onResult(true, "Account created! A verification email has been sent to $cleanEmail. Please verify your email before signing in.")

            } catch (e: Exception) {
                ensureMinDuration(startTime)
                onResult(false, e.localizedMessage ?: "Registration failed")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Authenticates user via Firebase Auth, queries Firestore for remote profile data when logging in
     * on a new device, links identity to Room database, and updates active SessionManager.
     */
    fun loginUser(
        emailOrUsername: String,
        password: String,
        rememberMe: Boolean,
        onResult: (UserEntity?, String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            val startTime = System.currentTimeMillis()
            try {
                val identifier = emailOrUsername.trim()
                val isEmailInput = identifier.contains("@")

                // 1. ONLINE EMAIL LOGIN PATH
                if (isEmailInput) {
                    val firebaseResult = firebaseAuthRepository.signIn(identifier, password)
                    if (firebaseResult.isSuccess) {
                        val firebaseUser = firebaseResult.getOrNull()
                        val isVerified = firebaseAuthRepository.isEmailVerified()

                        if (!isVerified) {
                            ensureMinDuration(startTime)
                            onResult(null, "Please verify your email address before signing in. Check your inbox for the verification link.")
                            _isLoading.value = false
                            return@launch
                        }

                        val firebaseUid = firebaseUser?.uid
                        var localUser: UserEntity? = null

                        if (firebaseUid != null) {
                            localUser = repository.getUserByFirebaseUid(firebaseUid)
                        }

                        // Link existing local account by email if firebaseUid was not associated yet
                        if (localUser == null) {
                            val existingByEmail = repository.getUserByEmail(identifier)
                            if (existingByEmail != null) {
                                if (PasswordHasher.verify(password, existingByEmail.passwordHash)) {
                                    if (firebaseUid != null) {
                                        repository.updateFirebaseUid(existingByEmail.userId, firebaseUid)
                                        localUser = existingByEmail.copy(firebaseUid = firebaseUid)
                                    } else {
                                        localUser = existingByEmail
                                    }
                                } else {
                                    ensureMinDuration(startTime)
                                    onResult(null, "An account with this email exists locally, but password does not match.")
                                    _isLoading.value = false
                                    return@launch
                                }
                            }
                        }

                        // NEW DEVICE PATH: Download remote profile from Firestore before creating Room record
                        if (localUser == null && firebaseUid != null) {
                            val baseUsername = identifier.substringBefore("@")
                            var uniqueUsername = baseUsername
                            var suffix = 1
                            while (repository.usernameExists(uniqueUsername)) {
                                uniqueUsername = "${baseUsername}_$suffix"
                                suffix++
                            }

                            val remoteProfileResult = runCatching { firestoreSyncService.downloadProfile(firebaseUid) }.getOrNull()
                            val remoteProfile = remoteProfileResult?.getOrNull()

                            val fullName = remoteProfile?.fullName?.ifBlank { baseUsername } ?: baseUsername
                            val username = remoteProfile?.username?.ifBlank { uniqueUsername } ?: uniqueUsername
                            val profileImagePath = remoteProfile?.profileImagePath
                            val profileUpdatedAt = remoteProfile?.updatedAt ?: 0L

                            val newLocalUser = UserEntity(
                                fullName = fullName,
                                username = username,
                                email = identifier,
                                passwordHash = PasswordHasher.hash(password),
                                firebaseUid = firebaseUid,
                                profileImagePath = profileImagePath,
                                updatedAt = profileUpdatedAt
                            )
                            val insertedId = repository.insertUser(newLocalUser)
                            localUser = newLocalUser.copy(userId = insertedId)
                        }

                        if (localUser != null) {
                            if (!PasswordHasher.verify(password, localUser.passwordHash)) {
                                val newHash = PasswordHasher.hash(password)
                                repository.updatePassword(localUser.userId, newHash)
                                localUser = localUser.copy(passwordHash = newHash)
                            }
                            sessionManager.setUserId(localUser.userId)
                            sessionManager.setRememberMe(rememberMe)

                            // Immediately schedule background sync to pull remote categories, budgets, and transactions
                            triggerLoginSync(firebaseUid)

                            ensureMinDuration(startTime)
                            onResult(localUser, "Login successful")
                            _isLoading.value = false
                            return@launch
                        }
                    } else {
                        val ex = firebaseResult.exceptionOrNull()
                        val errorMsg = when {
                            ex?.message?.contains("password", ignoreCase = true) == true -> "Incorrect password. Please check your password and try again."
                            ex?.message?.contains("user-not-found", ignoreCase = true) == true || ex?.message?.contains("no user record", ignoreCase = true) == true -> "No account found with this email address."
                            ex?.message?.contains("network", ignoreCase = true) == true -> "Network error. Please check your internet connection."
                            else -> ex?.localizedMessage ?: "Authentication failed. Please check your credentials."
                        }
                        ensureMinDuration(startTime)
                        onResult(null, errorMsg)
                        _isLoading.value = false
                        return@launch
                    }
                }

                // 2. LOCAL USERNAME LOGIN PATH
                val user = repository.getUserByUsername(identifier)

                if (user == null) {
                    ensureMinDuration(startTime)
                    onResult(null, "Signing in on a new device? Please enter your registered email address instead of your username.")
                    _isLoading.value = false
                    return@launch
                }

                if (user.firebaseUid != null) {
                    val isOnline = firebaseAuthRepository.currentFirebaseUser != null
                    if (isOnline && !firebaseAuthRepository.isEmailVerified()) {
                        ensureMinDuration(startTime)
                        onResult(null, "Please verify your email address online before logging in.")
                        _isLoading.value = false
                        return@launch
                    }
                }

                if (!PasswordHasher.verify(password, user.passwordHash)) {
                    ensureMinDuration(startTime)
                    onResult(null, "Invalid username or password.")
                    _isLoading.value = false
                    return@launch
                }

                if (PasswordHasher.needsUpgrade(user.passwordHash)) {
                    repository.updatePassword(
                        userId = user.userId,
                        passwordHash = PasswordHasher.hash(password)
                    )
                }

                sessionManager.setUserId(user.userId)
                sessionManager.setRememberMe(rememberMe)
                triggerLoginSync(user.firebaseUid ?: firebaseAuthRepository.currentFirebaseUid)

                ensureMinDuration(startTime)
                onResult(user, "Login successful")

            } catch (e: Exception) {
                ensureMinDuration(startTime)
                onResult(null, e.localizedMessage ?: "Login failed")
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Send Password Reset Email via Firebase Auth
    fun sendPasswordResetEmail(
        email: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || cleanEmail.any { it.isWhitespace() }) {
            onResult(false, "Please enter a valid email address")
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = firebaseAuthRepository.sendPasswordResetEmail(cleanEmail)
                if (result.isSuccess) {
                    onResult(
                        true,
                        "A password reset link has been sent to $cleanEmail. Please check your email inbox to reset your password."
                    )
                } else {
                    val errorMsg = result.exceptionOrNull()?.localizedMessage ?: "Failed to send password reset email"
                    onResult(false, errorMsg)
                }
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to send password reset email")
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Resend Email Verification
    fun resendEmailVerification(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = firebaseAuthRepository.sendEmailVerification()
                if (result.isSuccess) {
                    onResult(true, "Verification email sent successfully.")
                } else {
                    onResult(false, result.exceptionOrNull()?.localizedMessage ?: "Failed to send email")
                }
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Error sending email")
            } finally {
                _isLoading.value = false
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

                val updatedAt = System.currentTimeMillis()
                val updatedUser = user.copy(
                    fullName = cleanName,
                    username = cleanUsername,
                    updatedAt = updatedAt
                )

                val rowsUpdated = repository.updateUser(updatedUser)

                if (rowsUpdated > 0) {
                    val firebaseUid = user.firebaseUid ?: firebaseAuthRepository.currentFirebaseUid
                    if (!firebaseUid.isNullOrBlank()) {
                        // Direct upload + background sync trigger
                        val profileDto = UserProfileDto(
                            firebaseUid = firebaseUid,
                            fullName = cleanName,
                            username = cleanUsername,
                            email = user.email,
                            profileImagePath = user.profileImagePath,
                            updatedAt = updatedAt
                        )
                        runCatching { firestoreSyncService.uploadProfile(firebaseUid, profileDto) }
                        runCatching { SyncWorker.scheduleSync(appContext, firebaseUid) }
                    }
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

    // Update Profile Photo
    fun updateProfilePhoto(
        context: Context,
        uri: Uri,
        callback: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            try {
                val userId = sessionManager.getUserId()
                if (userId <= 0L) {
                    callback(false, "User session not found")
                    return@launch
                }

                val imagePath = ImageStorageHelper.saveProfileImage(context, uri, userId)
                if (imagePath == null) {
                    callback(false, "Failed to process profile photo")
                    return@launch
                }

                val rowsUpdated = repository.updateProfilePhoto(userId, imagePath, System.currentTimeMillis())
                if (rowsUpdated > 0) {
                    val firebaseUid = firebaseAuthRepository.currentFirebaseUid
                    if (!firebaseUid.isNullOrBlank()) {
                        runCatching { SyncWorker.scheduleSync(appContext, firebaseUid) }
                    }
                    callback(true, imagePath)
                } else {
                    callback(false, "Profile photo could not be updated in database")
                }
            } catch (e: Exception) {
                callback(false, e.localizedMessage ?: "Failed to update profile photo")
            }
        }
    }

    // Delete Profile Photo
    fun deleteProfilePhoto(
        callback: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            try {
                val userId = sessionManager.getUserId()
                if (userId <= 0L) {
                    callback(false, "User session not found")
                    return@launch
                }

                val user = repository.getUserById(userId)
                user?.profileImagePath?.let { path ->
                    runCatching {
                        val file = java.io.File(path)
                        if (file.exists()) file.delete()
                    }
                }

                val rowsUpdated = repository.updateProfilePhoto(userId, null, System.currentTimeMillis())
                if (rowsUpdated > 0) {
                    val firebaseUid = firebaseAuthRepository.currentFirebaseUid
                    if (!firebaseUid.isNullOrBlank()) {
                        runCatching { SyncWorker.scheduleSync(appContext, firebaseUid) }
                    }
                    callback(true, "Profile photo removed")
                } else {
                    callback(false, "Failed to remove profile photo")
                }
            } catch (e: Exception) {
                callback(false, e.localizedMessage ?: "Error removing photo")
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

    // Logout User
    fun logout(context: Context) {
        val uid = firebaseAuthRepository.currentFirebaseUid
        if (!uid.isNullOrBlank()) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork("fintrack_sync_$uid")
            }
        }
        firebaseAuthRepository.signOut()
        sessionManager.clearSession()
    }
}