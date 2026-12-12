package com.bipul.fintrack.data.sync

import android.content.Context
import android.util.Log
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.RecurringBillDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.UserEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.remote.firestore.FirestoreSyncService
import com.bipul.fintrack.data.remote.firestore.model.CategoryDto
import com.bipul.fintrack.data.remote.firestore.toCategoryDto
import com.bipul.fintrack.data.repository.FirebaseAuthRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CategorySyncTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var mockContext: Context
    private lateinit var mockWorkerParams: WorkerParameters
    private lateinit var mockFirestoreSyncService: FirestoreSyncService
    private lateinit var mockFirebaseAuthRepository: FirebaseAuthRepository
    private lateinit var mockSessionManager: SessionManager
    private lateinit var mockUserDao: UserDao
    private lateinit var mockTransactionDao: TransactionDao
    private lateinit var mockBudgetDao: BudgetDao
    private lateinit var mockCategoryDao: CategoryDao
    private lateinit var mockRecurringBillDao: RecurringBillDao
    private lateinit var mockFirebaseUser: FirebaseUser

    private lateinit var mockLog: MockedStatic<Log>
    private lateinit var syncWorker: SyncWorker

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        mockLog = Mockito.mockStatic(Log::class.java)
        mockLog.`when`<Int> { Log.d(any<String>(), any<String>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.w(any<String>(), any<String>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.e(any<String>(), any<String>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.i(any<String>(), any<String>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.d(any<String>(), any<String>(), any<Throwable>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.w(any<String>(), any<String>(), any<Throwable>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.e(any<String>(), any<String>(), any<Throwable>()) }.thenReturn(0)
        mockLog.`when`<Int> { Log.i(any<String>(), any<String>(), any<Throwable>()) }.thenReturn(0)

        mockContext = Mockito.mock(Context::class.java)
        mockWorkerParams = Mockito.mock(WorkerParameters::class.java)
        mockFirestoreSyncService = Mockito.mock(FirestoreSyncService::class.java)
        mockFirebaseAuthRepository = Mockito.mock(FirebaseAuthRepository::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)
        mockUserDao = Mockito.mock(UserDao::class.java)
        mockTransactionDao = Mockito.mock(TransactionDao::class.java)
        mockBudgetDao = Mockito.mock(BudgetDao::class.java)
        mockCategoryDao = Mockito.mock(CategoryDao::class.java)
        mockRecurringBillDao = Mockito.mock(RecurringBillDao::class.java)
        mockFirebaseUser = Mockito.mock(FirebaseUser::class.java)

        whenever(mockFirebaseAuthRepository.currentFirebaseUser).thenReturn(mockFirebaseUser)
        whenever(mockFirebaseUser.uid).thenReturn("uid-123")
        whenever(mockSessionManager.getUserId()).thenReturn(1L)

        runBlocking {
            whenever(mockUserDao.getUserById(1L)).thenReturn(
                UserEntity(
                    userId = 1L,
                    fullName = "Test User",
                    username = "testuser",
                    email = "test@example.com",
                    passwordHash = "hash",
                    biometricEnabled = false,
                    firebaseUid = "uid-123"
                )
            )
            whenever(mockFirestoreSyncService.downloadProfile("uid-123")).thenReturn(Result.success(null))
            whenever(mockFirestoreSyncService.downloadCategories(any())).thenReturn(Result.success(emptyList()))
            whenever(mockFirestoreSyncService.downloadBudgets(any(), any())).thenReturn(Result.success(emptyList()))
            whenever(mockFirestoreSyncService.downloadTransactions(any(), any())).thenReturn(Result.success(emptyList()))
            whenever(mockFirestoreSyncService.downloadRecurringBills(any(), any())).thenReturn(Result.success(emptyList()))
            whenever(mockFirestoreSyncService.uploadProfile(any(), any())).thenReturn(Result.success(Unit))
            whenever(mockFirestoreSyncService.uploadCategory(any(), any())).thenReturn(Result.success(Unit))
            whenever(mockFirestoreSyncService.uploadBudget(any(), any())).thenReturn(Result.success(Unit))
            whenever(mockFirestoreSyncService.uploadTransaction(any(), any())).thenReturn(Result.success(Unit))
            whenever(mockFirestoreSyncService.uploadRecurringBill(any(), any())).thenReturn(Result.success(Unit))

            whenever(mockTransactionDao.getPendingTransactions(1L)).thenReturn(emptyList())
            whenever(mockBudgetDao.getPendingBudgets(1L)).thenReturn(emptyList())
            whenever(mockRecurringBillDao.getPendingSyncBills(1L)).thenReturn(emptyList())
            whenever(mockCategoryDao.getAllCategoriesOnce(1L)).thenReturn(emptyList())
            whenever(mockCategoryDao.getPendingCategories(1L)).thenReturn(emptyList())
            whenever(mockCategoryDao.getCustomCategoriesByNameAndType(any(), any(), any(), any())).thenReturn(emptyList())
            whenever(mockCategoryDao.getCategoryByFirestoreId(any(), any())).thenReturn(null)
        }

        syncWorker = SyncWorker(
            appContext = mockContext,
            workerParams = mockWorkerParams,
            firestoreSyncService = mockFirestoreSyncService,
            firebaseAuthRepository = mockFirebaseAuthRepository,
            sessionManager = mockSessionManager,
            userDao = mockUserDao,
            transactionDao = mockTransactionDao,
            budgetDao = mockBudgetDao,
            categoryDao = mockCategoryDao,
            recurringBillDao = mockRecurringBillDao
        ).apply {
            syncDispatcher = testDispatcher
        }
    }

    @After
    fun tearDown() {
        mockLog.close()
        Dispatchers.resetMain()
    }

    @Test
    fun syncWorker_doWork_successfulPendingCategoryUpload_transitionsToSynced() = runTest {
        val pendingCat = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            firestoreId = "cat_10_fs",
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        whenever(mockCategoryDao.getPendingCategories(1L)).thenReturn(listOf(pendingCat))
        whenever(mockFirestoreSyncService.uploadCategory(eq("uid-123"), any()))
            .thenReturn(Result.success(Unit))
        whenever(mockCategoryDao.markCategorySynced(10L, "cat_10_fs", 1700000000000L))
            .thenReturn(1)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao).markCategorySynced(10L, "cat_10_fs", 1700000000000L)
    }

    @Test
    fun syncWorker_doWork_failedUpload_retainsPending() = runTest {
        val pendingCat = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            firestoreId = "cat_10_fs",
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        whenever(mockCategoryDao.getPendingCategories(1L)).thenReturn(listOf(pendingCat))
        whenever(mockFirestoreSyncService.uploadCategory(eq("uid-123"), any()))
            .thenReturn(Result.failure(RuntimeException("Network failure")))

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao, never()).markCategorySynced(any(), any(), any())
    }

    @Test
    fun syncWorker_doWork_concurrentFirestoreIdPersistence_usesPersistedId() = runTest {
        val catWithBlankId = CategoryEntity(
            categoryId = 15L,
            name = "Freelance",
            type = "Income",
            firestoreId = null,
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        whenever(mockCategoryDao.getPendingCategories(1L)).thenReturn(listOf(catWithBlankId))
        whenever(mockCategoryDao.updateFirestoreIdIfBlank(eq(15L), any())).thenReturn(0)

        val winningCat = catWithBlankId.copy(firestoreId = "winning_persisted_uuid")
        whenever(mockCategoryDao.getCategoryById(15L, 1L)).thenReturn(winningCat)
        whenever(mockFirestoreSyncService.uploadCategory(eq("uid-123"), any()))
            .thenReturn(Result.success(Unit))
        whenever(mockCategoryDao.markCategorySynced(15L, "winning_persisted_uuid", 1700000000000L))
            .thenReturn(1)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        val captor = argumentCaptor<CategoryDto>()
        verify(mockFirestoreSyncService).uploadCategory(eq("uid-123"), captor.capture())
        assertEquals("winning_persisted_uuid", captor.firstValue.firestoreId)
    }

    @Test
    fun syncWorker_doWork_remoteTombstone_softDeletesLocalCategory() = runTest {
        val remoteTombstoneDto = CategoryDto(
            firestoreId = "cat_10_fs",
            name = "Gym",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000500000L,
            isDeleted = true
        )

        val localCat = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            firestoreId = "cat_10_fs",
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "SYNCED"
        )

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(remoteTombstoneDto)))
        whenever(mockCategoryDao.getCategoryByFirestoreId("cat_10_fs", 1L)).thenReturn(localCat)
        whenever(mockCategoryDao.applyRemoteCategoryTombstone(10L, 1L, "cat_10_fs", 1700000500000L)).thenReturn(1)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao).applyRemoteCategoryTombstone(10L, 1L, "cat_10_fs", 1700000500000L)
    }

    @Test
    fun syncWorker_doWork_remoteTombstone_atomicSoftDeleteFails_handlesConflictSafely() = runTest {
        val remoteTombstoneDto = CategoryDto(
            firestoreId = "cat_10_fs",
            name = "Gym",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000500000L,
            isDeleted = true
        )

        val localCat = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            firestoreId = "cat_10_fs",
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "SYNCED"
        )

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(remoteTombstoneDto)))
        whenever(mockCategoryDao.getCategoryByFirestoreId("cat_10_fs", 1L)).thenReturn(localCat)
        whenever(mockCategoryDao.applyRemoteCategoryTombstone(10L, 1L, "cat_10_fs", 1700000500000L)).thenReturn(0)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao).applyRemoteCategoryTombstone(10L, 1L, "cat_10_fs", 1700000500000L)
    }

    @Test
    fun syncWorker_doWork_ambiguousDuplicateCategoryMatches_logsWarningAndReturnsNull() = runTest {
        val remoteDto = CategoryDto(
            firestoreId = "cat_ambiguous_fs",
            name = "Duplicate Gym",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000500000L,
            isDeleted = false
        )

        val match1 = CategoryEntity(categoryId = 101L, name = "Duplicate Gym", type = "Expense", isSystem = false, userId = 1L)
        val match2 = CategoryEntity(categoryId = 102L, name = "Duplicate Gym", type = "Expense", isSystem = false, userId = 1L)

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(remoteDto)))
        whenever(mockCategoryDao.getCategoryByFirestoreId("cat_ambiguous_fs", 1L)).thenReturn(null)
        // Multiple custom category matches returns list of 2
        whenever(mockCategoryDao.getCustomCategoriesByNameAndType("Duplicate Gym", "Expense", 1L, "cat_ambiguous_fs"))
            .thenReturn(listOf(match1, match2))

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        // Ambiguous matches cause fallback to return null, creating new remote category rather than guessing
        val captor = argumentCaptor<CategoryEntity>()
        verify(mockCategoryDao).insertCategory(captor.capture())
        assertEquals("cat_ambiguous_fs", captor.firstValue.firestoreId)
    }

    @Test
    fun syncWorker_doWork_staleRemoteActiveRecord_doesNotResurrectNewerLocalDeletion() = runTest {
        val staleRemoteActiveDto = CategoryDto(
            firestoreId = "cat_10_fs",
            name = "Gym",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000000000L,
            isDeleted = false
        )

        val localDeletedCat = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            firestoreId = "cat_10_fs",
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000500000L,
            isDeleted = true,
            syncStatus = "PENDING"
        )

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(staleRemoteActiveDto)))
        whenever(mockCategoryDao.getCategoryByFirestoreId("cat_10_fs", 1L)).thenReturn(localDeletedCat)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao, never()).insertCategory(any())
    }

    @Test
    fun syncWorker_doWork_missingLocalCategoryRemoteTombstone_insertsTombstoneSynced() = runTest {
        val remoteTombstoneDto = CategoryDto(
            firestoreId = "cat_remote_99",
            name = "Old Category",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000000000L,
            isDeleted = true
        )

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(remoteTombstoneDto)))
        whenever(mockCategoryDao.getCategoryByFirestoreId("cat_remote_99", 1L)).thenReturn(null)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        val captor = argumentCaptor<CategoryEntity>()
        verify(mockCategoryDao).insertCategory(captor.capture())

        val captured = captor.firstValue
        assertTrue(captured.isDeleted)
        assertEquals("SYNCED", captured.syncStatus)
        assertEquals("cat_remote_99", captured.firestoreId)
    }

    @Test
    fun syncWorker_doWork_blankRemoteFirestoreId_skipsSafely() = runTest {
        val invalidRemoteDto = CategoryDto(
            firestoreId = "",
            name = "Corrupted Category",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000000000L,
            isDeleted = true
        )

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(invalidRemoteDto)))

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao, never()).insertCategory(any())
        verify(mockCategoryDao, never()).applyRemoteCategoryTombstone(any(), any(), any(), any())
    }

    @Test
    fun resolveCategory_differentNonblankFirestoreId_cannotMatchThroughFallback() = runTest {
        val remoteDto = CategoryDto(
            firestoreId = "cat_remote_new_99",
            name = "Gym",
            type = "Expense",
            isSystem = false,
            updatedAt = 1700000500000L,
            isDeleted = false
        )

        whenever(mockFirestoreSyncService.downloadCategories("uid-123"))
            .thenReturn(Result.success(listOf(remoteDto)))
        whenever(mockCategoryDao.getCategoryByFirestoreId("cat_remote_new_99", 1L)).thenReturn(null)
        whenever(mockCategoryDao.getCustomCategoriesByNameAndType("Gym", "Expense", 1L, "cat_remote_new_99"))
            .thenReturn(emptyList())

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        val captor = argumentCaptor<CategoryEntity>()
        verify(mockCategoryDao).insertCategory(captor.capture())
        assertEquals("cat_remote_new_99", captor.firstValue.firestoreId)
    }

    @Test
    fun syncWorker_doWork_localEditDuringUpload_remainsPending() = runTest {
        val pendingCat = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            firestoreId = "cat_10_fs",
            isSystem = false,
            userId = 1L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        whenever(mockCategoryDao.getPendingCategories(1L)).thenReturn(listOf(pendingCat))
        whenever(mockFirestoreSyncService.uploadCategory(eq("uid-123"), any()))
            .thenReturn(Result.success(Unit))
        whenever(mockCategoryDao.markCategorySynced(10L, "cat_10_fs", 1700000000000L))
            .thenReturn(0)

        val result = syncWorker.doWork()

        assertEquals(ListenableWorker.Result.success(), result)
        verify(mockCategoryDao).markCategorySynced(10L, "cat_10_fs", 1700000000000L)
    }

    @Test
    fun toCategoryDto_isDeletedMissingAndDeletedTrue_parsesAsDeleted() {
        val snapshot = Mockito.mock(DocumentSnapshot::class.java)
        whenever(snapshot.exists()).thenReturn(true)
        whenever(snapshot.id).thenReturn("cat_doc_1")
        whenever(snapshot.getString("firestoreId")).thenReturn("cat_doc_1")
        whenever(snapshot.getString("name")).thenReturn("Gym")
        whenever(snapshot.getString("type")).thenReturn("Expense")
        whenever(snapshot.getBoolean("isSystem")).thenReturn(false)
        whenever(snapshot.getBoolean("isDeleted")).thenReturn(null)
        whenever(snapshot.getBoolean("deleted")).thenReturn(true)

        val dto = snapshot.toCategoryDto()

        assertNotNull(dto)
        assertTrue(dto!!.isDeleted)
    }

    @Test
    fun toCategoryDto_isDeletedFalseAndDeletedTrue_authoritativeIsDeletedWins() {
        val snapshot = Mockito.mock(DocumentSnapshot::class.java)
        whenever(snapshot.exists()).thenReturn(true)
        whenever(snapshot.id).thenReturn("cat_doc_1")
        whenever(snapshot.getString("name")).thenReturn("Gym")
        whenever(snapshot.getString("type")).thenReturn("Expense")
        whenever(snapshot.getBoolean("isSystem")).thenReturn(false)
        whenever(snapshot.getBoolean("isDeleted")).thenReturn(false)
        whenever(snapshot.getBoolean("deleted")).thenReturn(true)

        val dto = snapshot.toCategoryDto()

        assertNotNull(dto)
        assertFalse(dto!!.isDeleted)
    }

    @Test
    fun toCategoryDto_isDeletedTrueAndDeletedFalse_authoritativeIsDeletedWins() {
        val snapshot = Mockito.mock(DocumentSnapshot::class.java)
        whenever(snapshot.exists()).thenReturn(true)
        whenever(snapshot.id).thenReturn("cat_doc_1")
        whenever(snapshot.getString("name")).thenReturn("Gym")
        whenever(snapshot.getString("type")).thenReturn("Expense")
        whenever(snapshot.getBoolean("isSystem")).thenReturn(false)
        whenever(snapshot.getBoolean("isDeleted")).thenReturn(true)
        whenever(snapshot.getBoolean("deleted")).thenReturn(false)

        val dto = snapshot.toCategoryDto()

        assertNotNull(dto)
        assertTrue(dto!!.isDeleted)
    }
}
