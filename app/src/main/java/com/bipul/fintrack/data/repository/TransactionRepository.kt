package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val sessionManager: SessionManager
) {

    private fun isValidUser(userId: Long): Boolean {
        return userId > 0L && userId == sessionManager.getUserId()
    }

    // RE-QUEUE TRANSACTIONS FOR RECOVERY SYNC
    suspend fun requeueTransactionsForSync(userId: Long): Int {
        val activeUserId = sessionManager.getUserId()
        if (userId <= 0L || userId != activeUserId) {
            throw SecurityException("Unauthorized transaction recovery sync")
        }
        return transactionDao.requeueUserTransactionsForSync(activeUserId)
    }

    // INSERT TRANSACTION
    suspend fun insertTransaction(transaction: TransactionEntity) {
        validateTransaction(transaction)
        val activeUserId = sessionManager.getUserId()

        if (activeUserId <= 0L || transaction.userId != activeUserId) {
            throw SecurityException("Invalid transaction owner")
        }

        transactionDao.insertTransaction(transaction)
    }

    // UPDATE TRANSACTION
    suspend fun updateTransaction(
        transaction: TransactionEntity,
        userId: Long
    ) {
        validateTransaction(transaction)
        if (!isValidUser(userId) || transaction.userId != userId) {
            throw SecurityException("Unauthorized transaction update")
        }

        transactionDao.updateTransaction(
            transactionId = transaction.transactionId,
            userId = userId,
            amount = transaction.amount,
            transactionType = transaction.transactionType,
            date = transaction.date,
            note = transaction.note,
            categoryId = transaction.categoryId
        )
    }

    // DELETE TRANSACTION (SOFT DELETE TOMBSTONE)
    suspend fun deleteTransaction(
        transaction: TransactionEntity,
        userId: Long
    ) {
        if (!isValidUser(userId) || transaction.userId != userId) {
            throw SecurityException("Unauthorized transaction deletion")
        }

        transactionDao.softDeleteTransaction(
            transactionId = transaction.transactionId,
            userId = userId,
            updateTime = System.currentTimeMillis()
        )
    }

    // GET ALL TRANSACTIONS
    fun getAllTransactions(
        userId: Long
    ): Flow<List<TransactionEntity>> {

        return if (isValidUser(userId)) {
            transactionDao.getAllTransactions(userId)
        } else {
            flowOf(emptyList())
        }
    }

    // GET EXPENSE BY CATEGORY
    fun getExpenseByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<Double> {

        return if (isValidUser(userId)) {
            transactionDao.getExpenseByCategory(
                categoryId,
                userId
            )
        } else {
            flowOf(0.0)
        }
    }

    // GET TRANSACTIONS BETWEEN DATES
    fun getTransactionsBetween(
        startDate: Long,
        endDate: Long,
        userId: Long
    ): Flow<List<TransactionEntity>> {

        return if (isValidUser(userId)) {
            transactionDao.getTransactionsBetween(
                startDate = startDate,
                endDate = endDate,
                userId = userId
            )
        } else {
            flowOf(emptyList())
        }
    }

    suspend fun getCategoryExpenseSumBetween(
        categoryId: Long,
        startDate: Long,
        endDate: Long,
        userId: Long
    ): Double {
        return if (isValidUser(userId)) {
            transactionDao.getCategoryExpenseSumBetween(
                categoryId = categoryId,
                startDate = startDate,
                endDate = endDate,
                userId = userId
            )
        } else {
            0.0
        }
    }

    // SEARCH AND FILTER
    fun filterTransactions(
        searchQuery: String,
        type: String,
        categoryId: Long?,
        startDate: Long?,
        endDate: Long?,
        userId: Long
    ): Flow<List<TransactionEntity>> {

        return if (isValidUser(userId)) {
            transactionDao.filterTransactions(
                searchQuery = searchQuery,
                type = type,
                categoryId = categoryId,
                startDate = startDate,
                endDate = endDate,
                userId = userId
            )
        } else {
            flowOf(emptyList())
        }
    }

    suspend fun getTransactionsForExport(userId: Long): List<com.bipul.fintrack.data.model.TransactionExportItem> {
        return if (isValidUser(userId)) {
            transactionDao.getTransactionsForExport(userId)
        } else {
            emptyList()
        }
    }

    private fun validateTransaction(transaction: TransactionEntity) {
        require(transaction.amount.isFinite() && transaction.amount > 0.0) {
            "Transaction amount must be greater than zero"
        }

        require(
            transaction.transactionType.equals("Income", true) ||
                    transaction.transactionType.equals("Expense", true)
        ) {
            "Invalid transaction type"
        }
    }
}