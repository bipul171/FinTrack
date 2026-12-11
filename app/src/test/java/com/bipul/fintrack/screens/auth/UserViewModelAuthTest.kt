package com.bipul.fintrack.screens.auth

import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.entity.UserEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.FakeFirebaseAuthRepository
import com.bipul.fintrack.data.repository.UserRepository
import com.bipul.fintrack.util.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito

class FakeUserDao : UserDao {
    val users = mutableListOf<UserEntity>()

    override suspend fun insertUser(user: UserEntity): Long {
        val id = (users.size + 1).toLong()
        val created = user.copy(userId = id)
        users.add(created)
        return id
    }

    override suspend fun updateUser(user: UserEntity): Int {
        val idx = users.indexOfFirst { it.userId == user.userId }
        if (idx >= 0) {
            users[idx] = user
            return 1
        }
        return 0
    }

    override suspend fun getUserByUsername(username: String): UserEntity? {
        return users.find { it.username.equals(username, ignoreCase = true) }
    }

    override suspend fun getUserByEmail(email: String): UserEntity? {
        return users.find { it.email.equals(email, ignoreCase = true) }
    }

    override suspend fun usernameExists(username: String): Boolean {
        return users.any { it.username.equals(username, ignoreCase = true) }
    }

    override suspend fun emailExists(email: String): Boolean {
        return users.any { it.email.equals(email, ignoreCase = true) }
    }

    override suspend fun getUserById(userId: Long): UserEntity? {
        return users.find { it.userId == userId }
    }

    override fun observeUserById(userId: Long): kotlinx.coroutines.flow.Flow<UserEntity?> {
        return kotlinx.coroutines.flow.flowOf(users.find { it.userId == userId })
    }

    override suspend fun findUserByUsernameAndEmail(username: String, email: String): UserEntity? {
        return users.find { it.username.equals(username, ignoreCase = true) && it.email.equals(email, ignoreCase = true) }
    }

    override suspend fun updatePassword(userId: Long, passwordHash: String) {
        val idx = users.indexOfFirst { it.userId == userId }
        if (idx >= 0) {
            users[idx] = users[idx].copy(passwordHash = passwordHash)
        }
    }

    override suspend fun getUserByFirebaseUid(firebaseUid: String): UserEntity? {
        return users.find { it.firebaseUid == firebaseUid }
    }

    override suspend fun updateFirebaseUid(userId: Long, firebaseUid: String): Int {
        val idx = users.indexOfFirst { it.userId == userId }
        if (idx >= 0) {
            users[idx] = users[idx].copy(firebaseUid = firebaseUid)
            return 1
        }
        return 0
    }

    override suspend fun updateProfilePhoto(userId: Long, path: String?, updatedAt: Long): Int {
        val idx = users.indexOfFirst { it.userId == userId }
        if (idx >= 0) {
            users[idx] = users[idx].copy(profileImagePath = path, updatedAt = updatedAt)
            return 1
        }
        return 0
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class UserViewModelAuthTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var fakeUserDao: FakeUserDao
    private lateinit var userRepository: UserRepository
    private lateinit var sessionManager: SessionManager
    private lateinit var fakeFirebaseAuthRepository: FakeFirebaseAuthRepository
    private lateinit var viewModel: UserViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        fakeUserDao = FakeUserDao()
        userRepository = UserRepository(fakeUserDao)
        sessionManager = Mockito.mock(SessionManager::class.java)
        fakeFirebaseAuthRepository = FakeFirebaseAuthRepository()
        val mockFirestoreSyncService = Mockito.mock(com.bipul.fintrack.data.remote.firestore.FirestoreSyncService::class.java)
        val mockContext = Mockito.mock(android.content.Context::class.java)
        val mockAppContext = Mockito.mock(android.content.Context::class.java)
        Mockito.`when`(mockContext.applicationContext).thenReturn(mockAppContext)

        viewModel = UserViewModel(userRepository, sessionManager, mockFirestoreSyncService, fakeFirebaseAuthRepository, mockContext)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun awaitViewModel() {
        testDispatcher.scheduler.advanceUntilIdle()
        var timeout = 0
        while (!viewModel.isLoading.value && timeout < 20) {
            Thread.sleep(10)
            timeout++
            testDispatcher.scheduler.advanceUntilIdle()
        }
        timeout = 0
        while (viewModel.isLoading.value && timeout < 100) {
            Thread.sleep(50)
            timeout++
            testDispatcher.scheduler.advanceUntilIdle()
        }
        Thread.sleep(100)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun registerUser_shortPassword_returnsError() = runTest {
        var successResult = false
        var messageResult = ""

        viewModel.registerUser(
            fullName = "John Doe",
            username = "johndoe",
            email = "john@example.com",
            password = "123"
        ) { success, message ->
            successResult = success
            messageResult = message
        }

        awaitViewModel()

        assertFalse(successResult)
        assertEquals("Password must be at least 8 characters", messageResult)
    }

    @Test
    fun registerUser_validInput_createsFirebaseAndRoomAccount() = runTest {
        var successResult = false
        var messageResult = ""

        viewModel.registerUser(
            fullName = "Jane Doe",
            username = "janedoe",
            email = "jane@example.com",
            password = "Password123"
        ) { success, message ->
            successResult = success
            messageResult = message
        }

        awaitViewModel()

        assertTrue(successResult)
        assertTrue(messageResult.contains("Account created"))
        assertEquals(1, fakeUserDao.users.size)
        assertEquals("fake-firebase-uid-123", fakeUserDao.users[0].firebaseUid)
    }

    @Test
    fun loginUser_unverifiedEmail_returnsEmailVerificationPrompt() = runTest {
        fakeFirebaseAuthRepository.isEmailVerifiedState = false

        var loggedInUser: UserEntity? = null
        var responseMsg = ""

        viewModel.loginUser(
            emailOrUsername = "jane@example.com",
            password = "Password123",
            rememberMe = true
        ) { user, msg ->
            loggedInUser = user
            responseMsg = msg
        }

        awaitViewModel()

        assertNull(loggedInUser)
        assertTrue(responseMsg.contains("verify your email address"))
    }

    @Test
    fun loginUser_accountLinking_requiresPasswordVerification() = runTest {
        val initialPasswordHash = runBlocking { PasswordHasher.hash("CorrectLocalPassword123") }
        fakeUserDao.users.add(
            UserEntity(
                userId = 10,
                fullName = "Offline User",
                username = "offlineuser",
                email = "existing@example.com",
                passwordHash = initialPasswordHash,
                firebaseUid = null
            )
        )

        fakeFirebaseAuthRepository.isEmailVerifiedState = true

        var loggedInUser: UserEntity? = null
        var responseMsg = ""

        viewModel.loginUser(
            emailOrUsername = "existing@example.com",
            password = "WrongPassword123",
            rememberMe = true
        ) { user, msg ->
            loggedInUser = user
            responseMsg = msg
        }

        awaitViewModel()

        assertNull(loggedInUser)
        assertTrue(responseMsg.contains("password does not match"))
        assertNull(fakeUserDao.users[0].firebaseUid)
    }

    @Test
    fun loginUser_offlineUser_canLoginWithoutFirebase() = runTest {
        val initialPasswordHash = runBlocking { PasswordHasher.hash("LocalPassword123") }
        fakeUserDao.users.add(
            UserEntity(
                userId = 5,
                fullName = "Pure Offline User",
                username = "pureoffline",
                email = "pure@example.com",
                passwordHash = initialPasswordHash,
                firebaseUid = null
            )
        )

        var loggedInUser: UserEntity? = null
        var responseMsg = ""

        viewModel.loginUser(
            emailOrUsername = "pureoffline",
            password = "LocalPassword123",
            rememberMe = true
        ) { user, msg ->
            loggedInUser = user
            responseMsg = msg
        }

        awaitViewModel()

        assertNotNull(loggedInUser)
        assertEquals(5L, loggedInUser?.userId)
    }

    @Test
    fun loginUser_newDeviceUsernameInput_returnsEmailRequiredMessage() = runTest {
        var loggedInUser: UserEntity? = null
        var responseMsg = ""

        viewModel.loginUser(
            emailOrUsername = "john_username",
            password = "Password123",
            rememberMe = true
        ) { user, msg ->
            loggedInUser = user
            responseMsg = msg
        }

        awaitViewModel()

        assertNull(loggedInUser)
        assertTrue(responseMsg.contains("email address instead of your username"))
    }

    @Test
    fun loginUser_newDeviceEmailInput_createsLocalRoomUser() = runTest {
        fakeFirebaseAuthRepository.isEmailVerifiedState = true

        var loggedInUser: UserEntity? = null
        var responseMsg = ""

        viewModel.loginUser(
            emailOrUsername = "newdevice@example.com",
            password = "Password123",
            rememberMe = true
        ) { user, msg ->
            loggedInUser = user
            responseMsg = msg
        }

        awaitViewModel()

        assertNotNull(loggedInUser)
        assertEquals("Login successful", responseMsg)
        assertEquals(1, fakeUserDao.users.size)
        assertEquals("newdevice@example.com", fakeUserDao.users[0].email)
        assertEquals("fake-firebase-uid-123", fakeUserDao.users[0].firebaseUid)
    }

    @Test
    fun loginUser_repeatedLogin_doesNotCreateDuplicateLocalUsers() = runTest {
        fakeFirebaseAuthRepository.isEmailVerifiedState = true

        viewModel.loginUser(
            emailOrUsername = "repeat@example.com",
            password = "Password123",
            rememberMe = true
        ) { _, _ -> }

        awaitViewModel()

        assertEquals(1, fakeUserDao.users.size)

        // Second login on same device
        viewModel.loginUser(
            emailOrUsername = "repeat@example.com",
            password = "Password123",
            rememberMe = true
        ) { _, _ -> }

        awaitViewModel()

        assertEquals(1, fakeUserDao.users.size)
    }

    @Test
    fun sendPasswordResetEmail_validEmail_succeeds() = runTest {
        var successResult = false
        var responseMsg = ""

        viewModel.sendPasswordResetEmail("user@example.com") { success, msg ->
            successResult = success
            responseMsg = msg
        }

        awaitViewModel()

        assertTrue(successResult)
        assertTrue(responseMsg.contains("reset link has been sent"))
    }

    @Test
    fun sendPasswordResetEmail_invalidEmail_returnsError() = runTest {
        var successResult = false
        var responseMsg = ""

        viewModel.sendPasswordResetEmail("invalidemail") { success, msg ->
            successResult = success
            responseMsg = msg
        }

        awaitViewModel()

        assertFalse(successResult)
        assertEquals("Please enter a valid email address", responseMsg)
    }

    @Test
    fun loginUser_afterFirebasePasswordReset_synchronizesLocalPasswordHash() = runTest {
        val oldHash = runBlocking { PasswordHasher.hash("OldPassword123") }
        fakeUserDao.users.add(
            UserEntity(
                userId = 1,
                fullName = "Reset User",
                username = "resetuser",
                email = "reset@example.com",
                passwordHash = oldHash,
                firebaseUid = "fake-firebase-uid-123"
            )
        )

        fakeFirebaseAuthRepository.isEmailVerifiedState = true

        var loggedInUser: UserEntity? = null

        // Login online with NEW password
        viewModel.loginUser(
            emailOrUsername = "reset@example.com",
            password = "NewPassword123",
            rememberMe = true
        ) { user, _ ->
            loggedInUser = user
        }

        awaitViewModel()

        assertNotNull(loggedInUser)
        assertTrue(runBlocking { PasswordHasher.verify("NewPassword123", loggedInUser!!.passwordHash) })
        assertTrue(runBlocking { PasswordHasher.verify("NewPassword123", fakeUserDao.users[0].passwordHash) })
    }

    @Test
    fun logout_callsSignOutAndClearsSession() {
        val mockContext = Mockito.mock(android.content.Context::class.java)
        val mockAppContext = Mockito.mock(android.content.Context::class.java)
        Mockito.`when`(mockContext.applicationContext).thenReturn(mockAppContext)

        fakeFirebaseAuthRepository.currentUid = "fake-uid-123"
        fakeFirebaseAuthRepository.currentEmail = "test@example.com"
        assertNotNull(fakeFirebaseAuthRepository.currentFirebaseUser)

        viewModel.logout(mockContext)

        Mockito.verify(sessionManager).clearSession()
        assertNull(fakeFirebaseAuthRepository.currentFirebaseUser)
    }
}
