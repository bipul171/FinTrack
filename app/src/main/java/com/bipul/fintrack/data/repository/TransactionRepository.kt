
package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val transactionDao: TransactionDao
) {

    // ==========================================
    // INSERT TRANSACTION
    // ==========================================

    suspend fun insertTransaction(
        transaction: TransactionEntity
    ) =
        transactionDao.insertTransaction(transaction)

    // ==========================================
    // UPDATE TRANSACTION
    // ==========================================

    suspend fun updateTransaction(
        transaction: TransactionEntity
    ) =
        transactionDao.updateTransaction(transaction)

    // ==========================================
    // DELETE TRANSACTION
    // ==========================================

    suspend fun deleteTransaction(
        transaction: TransactionEntity
    ) =
        transactionDao.deleteTransaction(transaction)

    // ==========================================
    // GET ALL TRANSACTIONS
    // ==========================================

    fun getAllTransactions(): Flow<List<TransactionEntity>> =
        transactionDao.getAllTransactions()

    // ==========================================
    // GET EXPENSE BY CATEGORY
    // ==========================================

    fun getExpenseByCategory(
        categoryId: Long
    ): Flow<Double> =
        transactionDao.getExpenseByCategory(categoryId)

    // ==========================================
    // GET TRANSACTIONS BETWEEN DATES
    // ==========================================

    fun getTransactionsBetween(
        startDate: Long,
        endDate: Long
    ): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsBetween(
            startDate,
            endDate
        )

    // ==========================================
    // SEARCH AND FILTER TRANSACTIONS
    // ==========================================

    fun filterTransactions(
        searchQuery: String,
        type: String,
        categoryId: Long?,
        startDate: Long?,
        endDate: Long?
    ): Flow<List<TransactionEntity>> =
        transactionDao.filterTransactions(
            searchQuery = searchQuery,
            type = type,
            categoryId = categoryId,
            startDate = startDate,
            endDate = endDate
        )
}
