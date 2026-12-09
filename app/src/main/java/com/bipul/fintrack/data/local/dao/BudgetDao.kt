package com.bipul.fintrack.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bipul.fintrack.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity)

    @Query("""
        UPDATE budgets
        SET categoryId = :categoryId,
            amount = :amount,
            month = :month,
            syncStatus = 'PENDING',
            updatedAt = :updateTime
        WHERE budgetId = :budgetId
        AND userId = :userId
    """)
    suspend fun updateBudget(
        budgetId: Long,
        userId: Long,
        categoryId: Long,
        amount: Double,
        month: String,
        updateTime: Long = System.currentTimeMillis()
    )

    @Query("""
        UPDATE budgets
        SET is80PercentAlertSent = :sent,
            updatedAt = :updateTime
        WHERE budgetId = :budgetId
    """)
    suspend fun update80PercentAlertSent(
        budgetId: Long,
        sent: Boolean,
        updateTime: Long = System.currentTimeMillis()
    )

    @Query("""
        UPDATE budgets
        SET is100PercentAlertSent = :sent,
            updatedAt = :updateTime
        WHERE budgetId = :budgetId
    """)
    suspend fun update100PercentAlertSent(
        budgetId: Long,
        sent: Boolean,
        updateTime: Long = System.currentTimeMillis()
    )

    @Query("""
        DELETE FROM budgets
        WHERE budgetId = :budgetId
        AND userId = :userId
    """)
    suspend fun deleteBudget(
        budgetId: Long,
        userId: Long
    )

    @Query("""
        SELECT * FROM budgets
        WHERE userId = :userId
        AND isDeleted = 0
        ORDER BY budgetId DESC
    """)
    fun getAllBudgets(userId: Long): Flow<List<BudgetEntity>>

    @Query("""
        SELECT * FROM budgets
        WHERE month = :month
        AND userId = :userId
        AND isDeleted = 0
        ORDER BY budgetId DESC
    """)
    fun getBudgetsByMonth(
        month: String,
        userId: Long
    ): Flow<List<BudgetEntity>>

    @Query("""
        SELECT * FROM budgets
        WHERE categoryId = :categoryId
        AND userId = :userId
        AND isDeleted = 0
    """)
    fun getBudgetsByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<List<BudgetEntity>>

    @Query("""
        SELECT EXISTS(
            SELECT 1
            FROM budgets
            WHERE categoryId = :categoryId
            AND month = :month
            AND userId = :userId
            AND isDeleted = 0
        )
    """)
    suspend fun existsBudget(
        categoryId: Long,
        month: String,
        userId: Long
    ): Boolean

    @Query("""
        SELECT * FROM budgets
        WHERE categoryId = :categoryId
        AND month = :month
        AND userId = :userId
        AND isDeleted = 0
        LIMIT 1
    """)
    suspend fun getBudgetByCategoryAndMonth(
        categoryId: Long,
        month: String,
        userId: Long
    ): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE userId = :userId AND isDeleted = 0 ORDER BY budgetId DESC")
    suspend fun getAllBudgetsOnce(userId: Long): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE userId = :userId")
    suspend fun clearUserBudgets(userId: Long)

    // Cloud Synchronization Queries
    @Query("""
        SELECT * FROM budgets
        WHERE userId = :userId
        AND (syncStatus = 'PENDING' OR firestoreId = '' OR firestoreId IS NULL)
    """)
    suspend fun getPendingBudgets(userId: Long): List<BudgetEntity>

    @Query("UPDATE budgets SET syncStatus = 'SYNCED', firestoreId = :firestoreId, updatedAt = :syncTime WHERE budgetId = :budgetId")
    suspend fun markBudgetSynced(budgetId: Long, firestoreId: String, syncTime: Long)

    @Query("UPDATE budgets SET isDeleted = 1, syncStatus = 'PENDING', updatedAt = :updateTime WHERE budgetId = :budgetId AND userId = :userId")
    suspend fun softDeleteBudget(budgetId: Long, userId: Long, updateTime: Long)

    @Query("SELECT * FROM budgets WHERE firestoreId = :firestoreId LIMIT 1")
    suspend fun getBudgetByFirestoreId(firestoreId: String): BudgetEntity?

    @Query("UPDATE budgets SET firestoreId = :firestoreId WHERE budgetId = :budgetId AND (firestoreId = '' OR firestoreId IS NULL)")
    suspend fun updateFirestoreIdIfBlank(budgetId: Long, firestoreId: String): Int
}
