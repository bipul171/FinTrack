
package com.bipul.fintrack.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.bipul.fintrack.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    // INSERT TRANSACTION
    @Insert
    suspend fun insertTransaction(
        transaction: TransactionEntity
    )

    // UPDATE TRANSACTION - USER SPECIFIC
    @Query("""
        UPDATE transactions
        SET amount = :amount,
            transactionType = :transactionType,
            date = :date,
            note = :note,
            categoryId = :categoryId
        WHERE transactionId = :transactionId
        AND userId = :userId
    """)
    suspend fun updateTransaction(
        transactionId: Long,
        userId: Long,
        amount: Double,
        transactionType: String,
        date: Long,
        note: String,
        categoryId: Long?
    )

    // DELETE TRANSACTION - USER SPECIFIC
    @Query("""
        DELETE FROM transactions
        WHERE transactionId = :transactionId
        AND userId = :userId
    """)
    suspend fun deleteTransaction(
        transactionId: Long,
        userId: Long
    )

    // GET ALL TRANSACTIONS - USER SPECIFIC
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        ORDER BY date DESC
    """)
    fun getAllTransactions(
        userId: Long
    ): Flow<List<TransactionEntity>>

    // GET EXPENSE BY CATEGORY - USER SPECIFIC
    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM transactions
        WHERE categoryId = :categoryId
        AND transactionType = 'Expense'
        AND userId = :userId
    """)
    fun getExpenseByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<Double>

    // GET TRANSACTIONS BETWEEN DATES - USER SPECIFIC
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND date >= :startDate
        AND date < :endDate
        ORDER BY date DESC
    """)
    fun getTransactionsBetween(
        startDate: Long,
        endDate: Long,
        userId: Long
    ): Flow<List<TransactionEntity>>

    // SEARCH AND FILTER - USER SPECIFIC
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND (:searchQuery = '' OR note LIKE '%' || :searchQuery || '%')
        AND (:type = 'All' OR transactionType = :type)
        AND (:categoryId IS NULL OR categoryId = :categoryId)
        AND (:startDate IS NULL OR date >= :startDate)
        AND (:endDate IS NULL OR date < :endDate)
        ORDER BY date DESC
    """)
    fun filterTransactions(
        searchQuery: String,
        type: String,
        categoryId: Long?,
        startDate: Long?,
        endDate: Long?,
        userId: Long
    ): Flow<List<TransactionEntity>>
}
