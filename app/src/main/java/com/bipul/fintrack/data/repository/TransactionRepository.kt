
package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val transactionDao: TransactionDao
) {

    // INSERT TRANSACTION
    suspend fun insertTransaction(
        transaction: TransactionEntity
    ) = transactionDao.insertTransaction(transaction)

    // UPDATE TRANSACTION - USER SPECIFIC
    suspend fun updateTransaction(
        transaction: TransactionEntity,
        userId: Long
    ) {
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

    // DELETE TRANSACTION - USER SPECIFIC
    suspend fun deleteTransaction(
        transaction: TransactionEntity,
        userId: Long
    ) {
        transactionDao.deleteTransaction(
            transactionId = transaction.transactionId,
            userId = userId
        )
    }

    // GET ALL TRANSACTIONS
    fun getAllTransactions(
        userId: Long
    ): Flow<List<TransactionEntity>> =
        transactionDao.getAllTransactions(userId)

    // GET EXPENSE BY CATEGORY
    fun getExpenseByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<Double> =
        transactionDao.getExpenseByCategory(
            categoryId,
            userId
        )

    // GET TRANSACTIONS BETWEEN DATES
    fun getTransactionsBetween(
        startDate: Long,
        endDate: Long,
        userId: Long
    ): Flow<List<TransactionEntity>> =
        transactionDao.getTransactionsBetween(
            startDate = startDate,
            endDate = endDate,
            userId = userId
        )

    // SEARCH AND FILTER
    fun filterTransactions(
        searchQuery: String,
        type: String,
        categoryId: Long?,
        startDate: Long?,
        endDate: Long?,
        userId: Long
    ): Flow<List<TransactionEntity>> =
        transactionDao.filterTransactions(
            searchQuery = searchQuery,
            type = type,
            categoryId = categoryId,
            startDate = startDate,
            endDate = endDate,
            userId = userId
        )
}
