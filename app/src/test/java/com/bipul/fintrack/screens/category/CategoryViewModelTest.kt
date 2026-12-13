package com.bipul.fintrack.screens.category

import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.CategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var mockRepository: CategoryRepository
    private lateinit var mockBudgetDao: BudgetDao
    private lateinit var mockTransactionDao: TransactionDao
    private lateinit var mockSessionManager: SessionManager
    private lateinit var mockDatabase: FinTrackDatabase
    private lateinit var viewModel: CategoryViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        mockRepository = org.mockito.kotlin.mock()
        mockBudgetDao = org.mockito.kotlin.mock()
        mockTransactionDao = org.mockito.kotlin.mock()
        mockSessionManager = org.mockito.kotlin.mock()
        mockDatabase = org.mockito.kotlin.mock()

        whenever(mockSessionManager.getUserId()).thenReturn(1L)
        whenever(mockRepository.getAllCategories()).thenReturn(flowOf(emptyList()))

        viewModel = TestCategoryViewModel(
            repository = mockRepository,
            budgetDao = mockBudgetDao,
            transactionDao = mockTransactionDao,
            sessionManager = mockSessionManager,
            database = mockDatabase
        )
    }

    private class TestCategoryViewModel(
        repository: CategoryRepository,
        budgetDao: BudgetDao,
        transactionDao: TransactionDao,
        sessionManager: SessionManager,
        database: FinTrackDatabase
    ) : CategoryViewModel(repository, budgetDao, transactionDao, sessionManager, database) {
        override suspend fun <R> runInTransaction(block: suspend () -> R): R {
            return block()
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun addCategory_exactDuplicateName_returnsErrorAndPreventsInsert() = runTest {
        val existing = listOf(
            CategoryEntity(categoryId = 10, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        )
        Mockito.doReturn(existing).`when`(mockRepository).getAllCategoriesOnce()

        var resultSuccess = true
        var resultMessage = ""

        viewModel.addCategory("Gym", "Expense") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertFalse(resultSuccess)
        assertTrue(resultMessage.contains("already exists"))
        verify(mockRepository, never()).insertCategory(any())
    }

    @Test
    fun addCategory_differentCaseDuplicateName_returnsErrorAndPreventsInsert() = runTest {
        val existing = listOf(
            CategoryEntity(categoryId = 10, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        )
        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(existing)

        var resultSuccess = true
        var resultMessage = ""

        viewModel.addCategory("gym", "Expense") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertFalse(resultSuccess)
        assertTrue(resultMessage.contains("already exists"))
        verify(mockRepository, never()).insertCategory(any())
    }

    @Test
    fun addCategory_whitespaceTrimmedDuplicate_returnsErrorAndPreventsInsert() = runTest {
        val existing = listOf(
            CategoryEntity(categoryId = 10, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        )
        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(existing)

        var resultSuccess = true
        var resultMessage = ""

        viewModel.addCategory("  gym  ", "Expense") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertFalse(resultSuccess)
        assertTrue(resultMessage.contains("already exists"))
        verify(mockRepository, never()).insertCategory(any())
    }

    @Test
    fun addCategory_sameNameDifferentType_succeeds() = runTest {
        val existing = listOf(
            CategoryEntity(categoryId = 10, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        )
        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(existing)
        whenever(mockRepository.insertCategory(any())).thenReturn(20L)

        var resultSuccess = false
        var resultMessage = ""

        viewModel.addCategory("Gym", "Income") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertTrue(resultSuccess)
        assertEquals("Category added successfully", resultMessage)
        verify(mockRepository).insertCategory(any())
    }

    @Test
    fun addCategory_differentUserSameCategoryName_succeeds() = runTest {
        val existing = listOf(
            CategoryEntity(categoryId = 10, name = "Gym", type = "Expense", isSystem = false, userId = 2L)
        )
        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(existing)
        whenever(mockRepository.insertCategory(any())).thenReturn(30L)

        var resultSuccess = false
        var resultMessage = ""

        viewModel.addCategory("Gym", "Expense") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertTrue(resultSuccess)
        assertEquals("Category added successfully", resultMessage)
        verify(mockRepository).insertCategory(any())
    }

    @Test
    fun updateCategory_validCustomCategory_preservesOriginalType() = runTest {
        val category = CategoryEntity(categoryId = 10L, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(listOf(category))
        whenever(mockRepository.updateCategory(any())).thenReturn(1)

        var resultSuccess = false
        var resultMessage = ""

        viewModel.updateCategory(category, "Fitness") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertTrue(resultSuccess)
        assertEquals("Category updated successfully", resultMessage)
        val captor = org.mockito.kotlin.argumentCaptor<CategoryEntity>()
        verify(mockRepository).updateCategory(captor.capture())
        assertEquals("Fitness", captor.firstValue.name)
        assertEquals("Expense", captor.firstValue.type)
    }

    @Test
    fun updateCategory_duplicateName_returnsErrorAndPreventsUpdate() = runTest {
        val category1 = CategoryEntity(categoryId = 10L, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        val category2 = CategoryEntity(categoryId = 11L, name = "Sports", type = "Expense", isSystem = false, userId = 1L)

        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(listOf(category1, category2))

        var resultSuccess = true
        var resultMessage = ""

        viewModel.updateCategory(category1, "Sports") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertFalse(resultSuccess)
        assertTrue(resultMessage.contains("already exists"))
        verify(mockRepository, never()).updateCategory(any())
    }

    @Test
    fun updateCategory_systemCategory_returnsErrorAndPreventsUpdate() = runTest {
        val systemCategory = CategoryEntity(categoryId = 1L, name = "Food", type = "Expense", isSystem = true, systemCategoryKey = "SYSTEM_FOOD")

        var resultSuccess = true
        var resultMessage = ""

        viewModel.updateCategory(systemCategory, "Food & Dining") { success, msg ->
            resultSuccess = success
            resultMessage = msg
        }

        assertFalse(resultSuccess)
        assertTrue(resultMessage.contains("System categories cannot be edited"))
        verify(mockRepository, never()).updateCategory(any())
    }

    @Test
    fun deleteCategory_blockedByActiveTransactions_invokesOnBlockedByTransactions() = runTest {
        val customCat = CategoryEntity(categoryId = 10L, name = "Gym", type = "Expense", isSystem = false, userId = 1L)

        whenever(mockTransactionDao.hasActiveTransactionsForCategory(10L, 1L)).thenReturn(true)

        var blockedByTxInvoked = false
        var successInvoked = false

        viewModel.deleteCategory(
            category = customCat,
            onBlockedByTransactions = { blockedByTxInvoked = true },
            onSuccess = { successInvoked = true }
        )

        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(blockedByTxInvoked)
        assertFalse(successInvoked)
        verify(mockRepository, never()).deleteCategory(any())
    }

    @Test
    fun deleteCategory_blockedByActiveBudget_invokesOnBlockedByBudget() = runTest {
        val customCat = CategoryEntity(categoryId = 10L, name = "Gym", type = "Expense", isSystem = false, userId = 1L)
        val activeBudget = BudgetEntity(
            budgetId = 100L,
            categoryId = 10L,
            amount = 200.0,
            month = "December 2026",
            userId = 1L,
            isDeleted = false
        )

        whenever(mockTransactionDao.hasActiveTransactionsForCategory(10L, 1L)).thenReturn(false)
        whenever(mockBudgetDao.getAllBudgetsOnce(1L)).thenReturn(listOf(activeBudget))

        var blockedInvoked = false
        var successInvoked = false

        viewModel.deleteCategory(
            category = customCat,
            onBlockedByBudget = { blockedInvoked = true },
            onSuccess = { successInvoked = true }
        )

        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(blockedInvoked)
        assertFalse(successInvoked)
        verify(mockRepository, never()).deleteCategory(any())
    }

    @Test
    fun deleteCategory_noActiveBudgetOrTransactions_invokesOnSuccess() = runTest {
        val customCat = CategoryEntity(categoryId = 10L, name = "Gym", type = "Expense", isSystem = false, userId = 1L)

        whenever(mockTransactionDao.hasActiveTransactionsForCategory(10L, 1L)).thenReturn(false)
        whenever(mockBudgetDao.getAllBudgetsOnce(1L)).thenReturn(emptyList())
        whenever(mockRepository.deleteCategory(any())).thenReturn(1)

        var blockedInvoked = false
        var successInvoked = false

        viewModel.deleteCategory(
            category = customCat,
            onBlockedByBudget = { blockedInvoked = true },
            onSuccess = { successInvoked = true }
        )

        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(blockedInvoked)
        assertTrue(successInvoked)
        verify(mockRepository).deleteCategory(customCat)
    }

    @Test
    fun deleteCategory_transactionFailure_invokesOnErrorWithoutRetryingOrSuccess() = runTest {
        val customCat = CategoryEntity(categoryId = 10L, name = "Gym", type = "Expense", isSystem = false, userId = 1L)

        whenever(mockTransactionDao.hasActiveTransactionsForCategory(10L, 1L)).thenReturn(false)
        whenever(mockBudgetDao.getAllBudgetsOnce(1L)).thenThrow(RuntimeException("Database disk I/O error"))

        var errorMsg: String? = null
        var successInvoked = false

        viewModel.deleteCategory(
            category = customCat,
            onError = { msg -> errorMsg = msg },
            onSuccess = { successInvoked = true }
        )

        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(successInvoked)
        assertEquals("Database disk I/O error", errorMsg)
        verify(mockRepository, never()).deleteCategory(any())
    }
}
