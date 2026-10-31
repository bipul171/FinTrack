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
            month = :month
        WHERE budgetId = :budgetId
        AND userId = :userId
    """)
    suspend fun updateBudget(
        budgetId: Long,
        userId: Long,
        categoryId: Long,
        amount: Double,
        month: String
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
        ORDER BY budgetId DESC
    """)
    fun getAllBudgets(userId: Long): Flow<List<BudgetEntity>>

    @Query("""
        SELECT * FROM budgets
        WHERE month = :month
        AND userId = :userId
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
        )
    """)
    suspend fun existsBudget(
        categoryId: Long,
        month: String,
        userId: Long
    ): Boolean
}