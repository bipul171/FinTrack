package com.bipul.fintrack.screens.category

import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.CategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private lateinit var mockSessionManager: SessionManager
    private lateinit var mockDatabase: FinTrackDatabase
    private lateinit var viewModel: CategoryViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        mockRepository = Mockito.mock(CategoryRepository::class.java)
        mockBudgetDao = Mockito.mock(BudgetDao::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)
        mockDatabase = Mockito.mock(FinTrackDatabase::class.java)

        whenever(mockSessionManager.getUserId()).thenReturn(1L)

        viewModel = CategoryViewModel(
            repository = mockRepository,
            budgetDao = mockBudgetDao,
            sessionManager = mockSessionManager,
            database = mockDatabase
        )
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
        whenever(mockRepository.getAllCategoriesOnce()).thenReturn(existing)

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
        // Active user is 1L, existing category belongs to User 2L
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
}
