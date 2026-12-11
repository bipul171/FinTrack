package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionRepositoryTest {

    private lateinit var mockTransactionDao: TransactionDao
    private lateinit var mockSessionManager: SessionManager
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        mockTransactionDao = Mockito.mock(TransactionDao::class.java)
        mockSessionManager = Mockito.mock(SessionManager::class.java)

        whenever(mockSessionManager.getUserId()).thenReturn(10L)

        repository = TransactionRepository(mockTransactionDao, mockSessionManager)
    }

    @Test
    fun updateTransaction_validTransactionAndMatchingUser_callsDaoUpdate() = runTest {
        val existingTx = TransactionEntity(
            transactionId = 100L,
            amount = 150.0,
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Groceries",
            categoryId = 5L,
            userId = 10L
        )

        repository.updateTransaction(existingTx, userId = 10L)

        verify(mockTransactionDao).updateTransaction(
            transactionId = eq(100L),
            userId = eq(10L),
            amount = eq(150.0),
            transactionType = eq("Expense"),
            date = eq(1700000000000L),
            note = eq("Groceries"),
            categoryId = eq(5L),
            updateTime = any()
        )
    }

    @Test(expected = SecurityException::class)
    fun updateTransaction_userMismatch_throwsSecurityException() = runTest {
        val existingTx = TransactionEntity(
            transactionId = 100L,
            amount = 150.0,
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Groceries",
            categoryId = 5L,
            userId = 99L // Mismatched owner
        )

        repository.updateTransaction(existingTx, userId = 10L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun updateTransaction_negativeAmount_throwsIllegalArgumentException() = runTest {
        val invalidTx = TransactionEntity(
            transactionId = 100L,
            amount = -50.0, // Invalid negative amount
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Invalid",
            categoryId = 5L,
            userId = 10L
        )

        repository.updateTransaction(invalidTx, userId = 10L)
    }

    @Test
    fun deleteTransaction_validTransactionAndMatchingUser_callsDaoSoftDelete() = runTest {
        val existingTx = TransactionEntity(
            transactionId = 100L,
            amount = 150.0,
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Groceries",
            categoryId = 5L,
            userId = 10L
        )

        repository.deleteTransaction(existingTx, userId = 10L)

        verify(mockTransactionDao).softDeleteTransaction(
            transactionId = eq(100L),
            userId = eq(10L),
            updateTime = any()
        )
    }
}
