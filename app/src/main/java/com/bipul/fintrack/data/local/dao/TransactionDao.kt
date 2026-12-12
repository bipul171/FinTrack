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

    @Insert
    suspend fun insertTransactionAndGetId(
        transaction: TransactionEntity
    ): Long

    // UPDATE TRANSACTION - USER SPECIFIC
    @Query("""
        UPDATE transactions
        SET amount = :amount,
            transactionType = :transactionType,
            date = :date,
            note = :note,
            categoryId = :categoryId,
            syncStatus = 'PENDING',
            updatedAt = :updateTime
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
        categoryId: Long?,
        updateTime: Long = System.currentTimeMillis()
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

    // GET ALL TRANSACTIONS - USER SPECIFIC (EXCLUDES DELETED)
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND isDeleted = 0
        ORDER BY date DESC
    """)
    fun getAllTransactions(
        userId: Long
    ): Flow<List<TransactionEntity>>

    // GET EXPENSE BY CATEGORY - USER SPECIFIC (EXCLUDES DELETED)
    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM transactions
        WHERE categoryId = :categoryId
        AND transactionType = 'Expense'
        AND userId = :userId
        AND isDeleted = 0
    """)
    fun getExpenseByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<Double>

    @Query("""
        SELECT COALESCE(SUM(amount), 0)
        FROM transactions
        WHERE categoryId = :categoryId
        AND transactionType = 'Expense'
        AND userId = :userId
        AND isDeleted = 0
        AND date >= :startDate
        AND date < :endDate
    """)
    suspend fun getCategoryExpenseSumBetween(
        categoryId: Long,
        startDate: Long,
        endDate: Long,
        userId: Long
    ): Double

    // GET TRANSACTIONS BETWEEN DATES - USER SPECIFIC (EXCLUDES DELETED)
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND isDeleted = 0
        AND date >= :startDate
        AND date < :endDate
        ORDER BY date DESC
    """)
    fun getTransactionsBetween(
        startDate: Long,
        endDate: Long,
        userId: Long
    ): Flow<List<TransactionEntity>>

    // SEARCH AND FILTER - USER SPECIFIC (EXCLUDES DELETED)
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND isDeleted = 0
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

    @Query("SELECT * FROM transactions WHERE userId = :userId AND isDeleted = 0 ORDER BY date DESC")
    suspend fun getAllTransactionsOnce(userId: Long): List<TransactionEntity>

    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM transactions
            WHERE categoryId = :categoryId
              AND userId = :userId
              AND isDeleted = 0
        )
    """)
    suspend fun hasActiveTransactionsForCategory(categoryId: Long, userId: Long): Boolean

    @Query("""
        SELECT 
            t.transactionId AS transactionId,
            t.amount AS amount,
            t.transactionType AS transactionType,
            t.date AS date,
            t.note AS note,
            COALESCE(c.name, 'Uncategorized') AS categoryName,
            t.syncStatus AS syncStatus
        FROM transactions t
        LEFT JOIN categories c ON t.categoryId = c.categoryId
        WHERE t.userId = :userId AND t.isDeleted = 0
        ORDER BY t.date DESC
    """)
    suspend fun getTransactionsForExport(userId: Long): List<com.bipul.fintrack.data.model.TransactionExportItem>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE userId = :userId")
    suspend fun clearUserTransactions(userId: Long)

    // Cloud Synchronization Queries
    @Query("""
        SELECT * FROM transactions
        WHERE userId = :userId
        AND (syncStatus = 'PENDING' OR firestoreId = '' OR firestoreId IS NULL)
    """)
    suspend fun getPendingTransactions(userId: Long): List<TransactionEntity>

    @Query("UPDATE transactions SET syncStatus = 'SYNCED', firestoreId = :firestoreId, updatedAt = :syncTime WHERE transactionId = :transactionId")
    suspend fun markTransactionSynced(transactionId: Long, firestoreId: String, syncTime: Long)

    @Query("UPDATE transactions SET isDeleted = 1, syncStatus = 'PENDING', updatedAt = :updateTime WHERE transactionId = :transactionId AND userId = :userId")
    suspend fun softDeleteTransaction(transactionId: Long, userId: Long, updateTime: Long)

    @Query("SELECT * FROM transactions WHERE firestoreId = :firestoreId LIMIT 1")
    suspend fun getTransactionByFirestoreId(firestoreId: String): TransactionEntity?

    @Query("UPDATE transactions SET firestoreId = :firestoreId WHERE transactionId = :transactionId AND (firestoreId = '' OR firestoreId IS NULL)")
    suspend fun updateFirestoreIdIfBlank(transactionId: Long, firestoreId: String): Int

    @Query("UPDATE transactions SET syncStatus = 'PENDING' WHERE userId = :userId AND isDeleted = 0")
    suspend fun requeueUserTransactionsForSync(userId: Long): Int

    @Query("SELECT * FROM transactions")
    suspend fun debugGetAllTransactionsUnfiltered(): List<TransactionEntity>
}
