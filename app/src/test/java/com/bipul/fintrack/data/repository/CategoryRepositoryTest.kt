package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.session.SessionManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryRepositoryTest {

    private lateinit var mockCategoryDao: CategoryDao
    private lateinit var mockSessionManager: SessionManager
    private lateinit var repository: CategoryRepository
    private val userIdFlow = MutableStateFlow(1L)

    @Before
    fun setUp() {
        mockCategoryDao = Mockito.mock(CategoryDao::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)

        whenever(mockSessionManager.userId).thenReturn(userIdFlow)
        whenever(mockSessionManager.getUserId()).thenReturn(1L)

        repository = CategoryRepository(mockCategoryDao, mockSessionManager)
    }

    @Test
    fun getAllCategories_authenticatedUser_delegatesUserScopedQuery() = runTest {
        val user1Categories = listOf(
            CategoryEntity(categoryId = 1, name = "Food", type = "Expense", systemCategoryKey = "SYSTEM_FOOD"),
            CategoryEntity(categoryId = 10, name = "User 1 Custom", type = "Expense", isSystem = false, userId = 1L)
        )
        whenever(mockCategoryDao.getAllCategories(1L)).thenReturn(flowOf(user1Categories))

        val result = repository.getAllCategories().first()

        assertEquals(2, result.size)
        assertEquals("User 1 Custom", result[1].name)
        verify(mockCategoryDao).getAllCategories(1L)
    }

    @Test
    fun getAllCategories_loggedOutUser_delegatesSystemCategoriesOnly() = runTest {
        userIdFlow.value = -1L
        whenever(mockSessionManager.getUserId()).thenReturn(-1L)

        val systemCategories = listOf(
            CategoryEntity(categoryId = 1, name = "Food", type = "Expense", systemCategoryKey = "SYSTEM_FOOD")
        )
        whenever(mockCategoryDao.getSystemCategoriesOnly()).thenReturn(flowOf(systemCategories))

        val result = repository.getAllCategories().first()

        assertEquals(1, result.size)
        assertEquals("SYSTEM_FOOD", result[0].systemCategoryKey)
        verify(mockCategoryDao).getSystemCategoriesOnly()
        verify(mockCategoryDao, never()).getAllCategories(Mockito.anyLong())
    }

    @Test
    fun getCategoriesByType_authenticatedUser_delegatesUserScopedQuery() = runTest {
        val categories = listOf(
            CategoryEntity(categoryId = 1, name = "Food", type = "Expense", systemCategoryKey = "SYSTEM_FOOD")
        )
        whenever(mockCategoryDao.getCategoriesByType("Expense", 1L)).thenReturn(flowOf(categories))

        val result = repository.getCategoriesByType("Expense").first()

        assertEquals(1, result.size)
        verify(mockCategoryDao).getCategoriesByType("Expense", 1L)
    }

    @Test
    fun getCategoriesByType_loggedOutUser_delegatesSystemCategoriesByType() = runTest {
        userIdFlow.value = -1L
        whenever(mockSessionManager.getUserId()).thenReturn(-1L)

        val systemCategories = listOf(
            CategoryEntity(categoryId = 1, name = "Food", type = "Expense", systemCategoryKey = "SYSTEM_FOOD")
        )
        whenever(mockCategoryDao.getSystemCategoriesByType("Expense")).thenReturn(flowOf(systemCategories))

        val result = repository.getCategoriesByType("Expense").first()

        assertEquals(1, result.size)
        verify(mockCategoryDao).getSystemCategoriesByType("Expense")
    }

    @Test
    fun insertCategory_authenticatedUser_overridesCustomFieldsAndAssignsActiveUserId() = runTest {
        val untrustedInput = CategoryEntity(
            name = "Gym",
            type = "Expense",
            isSystem = true, // Attempted tamper
            userId = 99L,   // Attempted tamper
            systemCategoryKey = "SYSTEM_FOOD" // Attempted tamper
        )

        whenever(mockCategoryDao.insertCategory(any())).thenReturn(100L)

        val insertedId = repository.insertCategory(untrustedInput)

        assertEquals(100L, insertedId)
        val captor = argumentCaptor<CategoryEntity>()
        verify(mockCategoryDao).insertCategory(captor.capture())

        val captured = captor.firstValue
        assertEquals("Gym", captured.name)
        assertFalse(captured.isSystem)
        assertEquals(1L, captured.userId) // Forced activeUserId
        assertNull(captured.systemCategoryKey) // Forced null
    }

    @Test(expected = SecurityException::class)
    fun insertCategory_loggedOutUser_throwsSecurityException() = runTest {
        whenever(mockSessionManager.getUserId()).thenReturn(-1L)

        repository.insertCategory(CategoryEntity(name = "Gym", type = "Expense"))
    }

    @Test(expected = SecurityException::class)
    fun updateCategory_systemCategory_throwsSecurityException() = runTest {
        val systemCategory = CategoryEntity(
            categoryId = 1,
            name = "Food",
            type = "Expense",
            systemCategoryKey = "SYSTEM_FOOD"
        )

        repository.updateCategory(systemCategory)
    }

    @Test(expected = SecurityException::class)
    fun updateCategory_loggedOutUser_throwsSecurityException() = runTest {
        whenever(mockSessionManager.getUserId()).thenReturn(-1L)

        val customCategory = CategoryEntity(
            categoryId = 10,
            name = "Gym",
            type = "Expense",
            isSystem = false,
            userId = 1L
        )

        repository.updateCategory(customCategory)
    }

    @Test(expected = SecurityException::class)
    fun deleteCategory_systemCategory_throwsSecurityException() = runTest {
        val systemCategory = CategoryEntity(
            categoryId = 1,
            name = "Food",
            type = "Expense",
            systemCategoryKey = "SYSTEM_FOOD"
        )

        repository.deleteCategory(systemCategory)
    }

    @Test(expected = SecurityException::class)
    fun deleteCategory_isSystemCategoryWithoutKey_throwsSecurityExceptionAndPreventsDaoCall() = runTest {
        val systemCategory = CategoryEntity(
            categoryId = 1,
            name = "Food",
            type = "Expense",
            isSystem = true,
            systemCategoryKey = null
        )

        try {
            repository.deleteCategory(systemCategory)
        } finally {
            verify(mockCategoryDao, never()).softDeleteCustomCategory(any(), any(), any())
        }
    }

    @Test(expected = SecurityException::class)
    fun deleteCategory_loggedOutUser_throwsSecurityException() = runTest {
        whenever(mockSessionManager.getUserId()).thenReturn(-1L)

        val customCategory = CategoryEntity(
            categoryId = 10,
            name = "Gym",
            type = "Expense",
            isSystem = false,
            userId = 1L
        )

        repository.deleteCategory(customCategory)
    }

    @Test
    fun deleteCategory_authenticatedUser_delegatesOwnerScopedDeletion() = runTest {
        val customCategory = CategoryEntity(
            categoryId = 10,
            name = "Gym",
            type = "Expense",
            isSystem = false,
            userId = 1L
        )

        whenever(mockCategoryDao.softDeleteCustomCategory(Mockito.eq(10L), Mockito.eq(1L), Mockito.anyLong())).thenReturn(1)

        val deletedRows = repository.deleteCategory(customCategory)

        assertEquals(1, deletedRows)
        verify(mockCategoryDao).softDeleteCustomCategory(Mockito.eq(10L), Mockito.eq(1L), Mockito.anyLong())
    }
}
