
package com.bipul.fintrack.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Delete
import androidx.room.Update
import androidx.room.Query
import com.bipul.fintrack.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    // ==========================================
    // INSERT TRANSACTION
    // ==========================================

    @Insert
    suspend fun insertTransaction(
        transaction: TransactionEntity
    )

    // ==========================================
    // UPDATE TRANSACTION
    // ==========================================

    @Update
    suspend fun updateTransaction(
        transaction: TransactionEntity
    )

    // ==========================================
    // DELETE TRANSACTION
    // ==========================================

    @Delete
    suspend fun deleteTransaction(
        transaction: TransactionEntity
    )

    // ==========================================
    // GET ALL TRANSACTIONS
    // ==========================================

    @Query("""
        SELECT * FROM transactions
        ORDER BY date DESC
    """)
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    // ==========================================
    // GET EXPENSE BY CATEGORY
    // ==========================================

    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM transactions
        WHERE categoryId = :categoryId
        AND transactionType = 'Expense'
    """)
    fun getExpenseByCategory(
        categoryId: Long
    ): Flow<Double>

    // ==========================================
    // GET TRANSACTIONS BETWEEN DATES
    // ==========================================

    @Query("""
        SELECT * FROM transactions
        WHERE date >= :startDate
        AND date < :endDate
        ORDER BY date DESC
    """)
    fun getTransactionsBetween(
        startDate: Long,
        endDate: Long
    ): Flow<List<TransactionEntity>>

    // ==========================================
    // SEARCH AND FILTER TRANSACTIONS
    // ==========================================

    @Query("""
        SELECT * FROM transactions
        WHERE (:searchQuery = '' OR note LIKE '%' || :searchQuery || '%')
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
        endDate: Long?
    ): Flow<List<TransactionEntity>>
}
