package com.bipul.fintrack.data.repository

import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mockito.Mockito

class FakeFirebaseAuthRepository : FirebaseAuthRepository {

    var shouldFailSignUp = false
    var shouldFailSignIn = false
    var isEmailVerifiedState = false

    var currentUid: String? = null
    var currentEmail: String? = null

    private val _authState = MutableStateFlow<FirebaseUser?>(null)

    override val currentFirebaseUser: FirebaseUser?
        get() = if (currentUid != null) createMockUser(currentUid!!, currentEmail ?: "test@example.com") else null

    override val currentFirebaseUid: String?
        get() = currentUid

    override fun observeAuthState(): Flow<FirebaseUser?> = _authState.asStateFlow()

    override suspend fun signUp(email: String, password: String): Result<FirebaseUser> {
        if (shouldFailSignUp) {
            return Result.failure(Exception("Registration failed online"))
        }
        currentUid = "fake-firebase-uid-123"
        currentEmail = email
        val mockUser = createMockUser(currentUid!!, email)
        _authState.value = mockUser
        return Result.success(mockUser)
    }

    override suspend fun signIn(email: String, password: String): Result<FirebaseUser> {
        if (shouldFailSignIn) {
            return Result.failure(Exception("Invalid credentials or network error"))
        }
        currentUid = "fake-firebase-uid-123"
        currentEmail = email
        val mockUser = createMockUser(currentUid!!, email)
        _authState.value = mockUser
        return Result.success(mockUser)
    }

    override suspend fun sendEmailVerification(): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun isEmailVerified(): Boolean {
        return isEmailVerifiedState
    }

    override suspend fun reloadUser(): Result<FirebaseUser> {
        val user = currentFirebaseUser ?: return Result.failure(Exception("No user"))
        return Result.success(user)
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return Result.success(Unit)
    }

    override fun signOut() {
        currentUid = null
        currentEmail = null
        _authState.value = null
    }

    private fun createMockUser(uid: String, email: String): FirebaseUser {
        val mock = Mockito.mock(FirebaseUser::class.java)
        Mockito.`when`(mock.uid).thenReturn(uid)
        Mockito.`when`(mock.email).thenReturn(email)
        Mockito.`when`(mock.isEmailVerified).thenReturn(isEmailVerifiedState)
        return mock
    }
}
