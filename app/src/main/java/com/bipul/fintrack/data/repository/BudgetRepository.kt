package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class BudgetRepository @Inject constructor(
    private val budgetDao: BudgetDao
) {

    fun getAllBudgets(userId: Long): Flow<List<BudgetEntity>> {
        return budgetDao.getAllBudgets(userId)
    }

    fun getBudgetsByMonth(
        month: String,
        userId: Long
    ): Flow<List<BudgetEntity>> {
        return budgetDao.getBudgetsByMonth(month, userId)
    }

    fun getBudgetsByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<List<BudgetEntity>> {
        return budgetDao.getBudgetsByCategory(categoryId, userId)
    }

    suspend fun existsBudget(
        categoryId: Long,
        month: String,
        userId: Long
    ): Boolean {
        return budgetDao.existsBudget(
            categoryId = categoryId,
            month = month,
            userId = userId
        )
    }

    suspend fun insertBudget(budget: BudgetEntity) {
        budgetDao.insertBudget(budget)
    }

    suspend fun deleteBudget(
        budgetId: Long,
        userId: Long
    ) {
        budgetDao.deleteBudget(
            budgetId = budgetId,
            userId = userId
        )
    }

    suspend fun updateBudget(
        budget: BudgetEntity,
        userId: Long
    ) {
        budgetDao.updateBudget(
            budgetId = budget.budgetId,
            userId = userId,
            categoryId = budget.categoryId,
            amount = budget.amount,
            month = budget.month
        )
    }
}