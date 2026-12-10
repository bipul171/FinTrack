package com.bipul.fintrack.data.repository

import android.content.Context
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.RecurringBillDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.RecurringBillEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class RecurringBillRepositoryTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var mockDatabase: FinTrackDatabase
    private lateinit var mockRecurringBillDao: RecurringBillDao
    private lateinit var mockTransactionDao: TransactionDao
    private lateinit var mockCategoryDao: CategoryDao
    private lateinit var mockSessionManager: SessionManager
    private lateinit var mockFirebaseAuthRepository: FirebaseAuthRepository
    private lateinit var mockContext: Context
    private lateinit var repository: RecurringBillRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        mockDatabase = Mockito.mock(FinTrackDatabase::class.java)
        mockRecurringBillDao = Mockito.mock(RecurringBillDao::class.java)
        mockTransactionDao = Mockito.mock(TransactionDao::class.java)
        mockCategoryDao = Mockito.mock(CategoryDao::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)
        mockFirebaseAuthRepository = Mockito.mock(FirebaseAuthRepository::class.java)
        mockContext = Mockito.mock(Context::class.java)
        val mockAppContext = Mockito.mock(Context::class.java)
        doReturn(mockAppContext).whenever(mockContext).applicationContext

        doReturn(1L).whenever(mockSessionManager).getUserId()

        repository = RecurringBillRepository(
            database = mockDatabase,
            recurringBillDao = mockRecurringBillDao,
            transactionDao = mockTransactionDao,
            categoryDao = mockCategoryDao,
            sessionManager = mockSessionManager,
            firebaseAuthRepository = mockFirebaseAuthRepository,
            appContext = mockContext
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun executeToggleLogic_check_insertsTransactionAndUpdatesStatus() = runTest {
        val bill = RecurringBillEntity(
            id = 10,
            userId = 1L,
            title = "Rent",
            amount = 1200.0,
            categoryName = "Housing",
            lastPaidMonth = null,
            lastTransactionId = null
        )

        whenever(mockCategoryDao.getCategoryByNameAndType("Housing", "Expense", 1L))
            .thenReturn(CategoryEntity(categoryId = 5, name = "Housing", type = "Expense"))
        whenever(mockTransactionDao.insertTransactionAndGetId(any()))
            .thenReturn(99L)

        repository.executeToggleLogic(bill, isChecked = true, currentMonthKey = "2026-12", activeUserId = 1L)

        val txCaptor = argumentCaptor<TransactionEntity>()
        verify(mockTransactionDao).insertTransactionAndGetId(txCaptor.capture())
        assertEquals(1200.0, txCaptor.firstValue.amount, 0.001)
        assertEquals("Expense", txCaptor.firstValue.transactionType)
        assertEquals(5L, txCaptor.firstValue.categoryId)

        verify(mockRecurringBillDao).updatePaymentStatus(
            eq(10L),
            eq("2026-12"),
            eq(99L),
            anyLong()
        )
    }

    @Test
    fun executeToggleLogic_alreadyPaidSameMonth_doesNotDuplicate() = runTest {
        val bill = RecurringBillEntity(
            id = 10,
            userId = 1L,
            title = "Rent",
            amount = 1200.0,
            categoryName = "Housing",
            lastPaidMonth = "2026-12",
            lastTransactionId = 99L
        )

        repository.executeToggleLogic(bill, isChecked = true, currentMonthKey = "2026-12", activeUserId = 1L)

        verify(mockTransactionDao, never()).insertTransactionAndGetId(any())
        verify(mockRecurringBillDao, never()).updatePaymentStatus(anyLong(), Mockito.any(), Mockito.any(), anyLong())
    }

    @Test
    fun executeToggleLogic_uncheck_softDeletesTransactionAndResetsStatus() = runTest {
        val bill = RecurringBillEntity(
            id = 10,
            userId = 1L,
            title = "Rent",
            amount = 1200.0,
            categoryName = "Housing",
            lastPaidMonth = "2026-12",
            lastTransactionId = 99L
        )

        repository.executeToggleLogic(bill, isChecked = false, currentMonthKey = "2026-12", activeUserId = 1L)

        verify(mockTransactionDao).softDeleteTransaction(eq(99L), eq(1L), anyLong())
        verify(mockRecurringBillDao).updatePaymentStatus(
            eq(10L),
            Mockito.isNull(),
            Mockito.isNull(),
            anyLong()
        )
    }
}
