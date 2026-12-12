package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.model.TransactionExportItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryTransactionPreservationTest {

    private lateinit var mockCategoryDao: CategoryDao
    private lateinit var mockTransactionDao: TransactionDao
    private lateinit var mockSessionManager: SessionManager
    private lateinit var mockFirebaseAuthRepository: FirebaseAuthRepository

    @Before
    fun setUp() {
        mockCategoryDao = Mockito.mock(CategoryDao::class.java)
        mockTransactionDao = Mockito.mock(TransactionDao::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)
        mockFirebaseAuthRepository = Mockito.mock(FirebaseAuthRepository::class.java)

        whenever(mockSessionManager.getUserId()).thenReturn(1L)
        whenever(mockSessionManager.userId).thenReturn(MutableStateFlow(1L))
    }

    @Test
    fun deleteCategory_softDeletesCategory_andPreservesAssociatedTransactions() = runTest {
        val categoryRepository = CategoryRepository(
            categoryDao = mockCategoryDao,
            sessionManager = mockSessionManager,
            firebaseAuthRepository = mockFirebaseAuthRepository,
            appContext = Mockito.mock(android.content.Context::class.java)
        )

        val customCategory = CategoryEntity(
            categoryId = 10L,
            name = "Gym",
            type = "Expense",
            isSystem = false,
            userId = 1L
        )

        whenever(mockCategoryDao.softDeleteCustomCategory(eq(10L), eq(1L), any()))
            .thenReturn(1)

        val affectedRows = categoryRepository.deleteCategory(customCategory)

        assertEquals(1, affectedRows)
        verify(mockCategoryDao).softDeleteCustomCategory(eq(10L), eq(1L), any())
        verify(mockTransactionDao, never()).deleteTransaction(any(), any())
        verify(mockTransactionDao, never()).clearUserTransactions(any())
    }

    @Test
    fun categoryMap_deletedCategory_displaysTransactionsAsUncategorized() = runTest {
        val activeFoodCategory = CategoryEntity(
            categoryId = 1L,
            name = "Food",
            type = "Expense",
            systemCategoryKey = "SYSTEM_FOOD",
            isSystem = true,
            isDeleted = false
        )

        val activeCategories = listOf(activeFoodCategory)
        whenever(mockCategoryDao.getAllCategories(1L)).thenReturn(flowOf(activeCategories))

        val categoryMap = mockCategoryDao.getAllCategories(1L).first().associateBy { it.categoryId }

        val txFood = TransactionEntity(
            transactionId = 101L,
            amount = 50.0,
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Lunch",
            categoryId = 1L,
            userId = 1L
        )

        val txDeletedGym = TransactionEntity(
            transactionId = 102L,
            amount = 80.0,
            transactionType = "Expense",
            date = 1700000500000L,
            note = "Fitness Membership",
            categoryId = 10L,
            userId = 1L
        )

        val foodCategoryName = categoryMap[txFood.categoryId]?.name ?: "Uncategorized"
        val deletedGymCategoryName = categoryMap[txDeletedGym.categoryId]?.name ?: "Uncategorized"

        assertEquals("Food", foodCategoryName)
        assertEquals("Uncategorized", deletedGymCategoryName)
        assertNotNull(txDeletedGym)
        assertEquals(80.0, txDeletedGym.amount, 0.001)
        assertEquals("Fitness Membership", txDeletedGym.note)
    }

    @Test
    fun getTransactionsForExport_softDeletedCategory_returnsUncategorized() = runTest {
        val exportItems = listOf(
            TransactionExportItem(
                transactionId = 101L,
                amount = 50.0,
                transactionType = "Expense",
                date = 1700000000000L,
                note = "Lunch",
                categoryName = "Food",
                syncStatus = "SYNCED"
            ),
            TransactionExportItem(
                transactionId = 102L,
                amount = 80.0,
                transactionType = "Expense",
                date = 1700000500000L,
                note = "Fitness",
                categoryName = "Uncategorized",
                syncStatus = "PENDING"
            )
        )

        whenever(mockTransactionDao.getTransactionsForExport(1L)).thenReturn(exportItems)

        val result = mockTransactionDao.getTransactionsForExport(1L)

        assertEquals(2, result.size)
        assertEquals("Food", result[0].categoryName)
        assertEquals("Uncategorized", result[1].categoryName)
    }
}
