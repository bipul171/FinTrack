package com.bipul.fintrack.data.repository

import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.session.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class BudgetRepository(
    private val budgetDao: BudgetDao,
    private val sessionManager: SessionManager
) {

    private fun isValidUser(userId: Long): Boolean {
        return userId > 0L && userId == sessionManager.getUserId()
    }

    // GET ALL BUDGETS
    fun getAllBudgets(userId: Long): Flow<List<BudgetEntity>> {
        return if (isValidUser(userId)) {
            budgetDao.getAllBudgets(userId)
        } else {
            flowOf(emptyList())
        }
    }

    // GET BUDGETS BY MONTH
    fun getBudgetsByMonth(
        month: String,
        userId: Long
    ): Flow<List<BudgetEntity>> {
        return if (isValidUser(userId)) {
            budgetDao.getBudgetsByMonth(month, userId)
        } else {
            flowOf(emptyList())
        }
    }

    // GET BUDGETS BY CATEGORY
    fun getBudgetsByCategory(
        categoryId: Long,
        userId: Long
    ): Flow<List<BudgetEntity>> {
        return if (isValidUser(userId)) {
            budgetDao.getBudgetsByCategory(categoryId, userId)
        } else {
            flowOf(emptyList())
        }
    }

    // CHECK EXISTING BUDGET
    suspend fun existsBudget(
        categoryId: Long,
        month: String,
        userId: Long
    ): Boolean {

        if (!isValidUser(userId)) {
            return false
        }

        return budgetDao.existsBudget(
            categoryId = categoryId,
            month = month,
            userId = userId
        )
    }

    // INSERT BUDGET
    suspend fun insertBudget(budget: BudgetEntity) {
        val activeUserId = sessionManager.getUserId()

        if (activeUserId <= 0L || budget.userId != activeUserId) {
            throw SecurityException("Invalid budget owner")
        }

        budgetDao.insertBudget(budget)
    }

    // DELETE BUDGET (SOFT DELETE TOMBSTONE)
    suspend fun deleteBudget(
        budgetId: Long,
        userId: Long
    ) {
        if (!isValidUser(userId)) {
            throw SecurityException("Unauthorized budget deletion")
        }

        budgetDao.softDeleteBudget(
            budgetId = budgetId,
            userId = userId,
            updateTime = System.currentTimeMillis()
        )
    }

    // UPDATE BUDGET
    suspend fun updateBudget(
        budget: BudgetEntity,
        userId: Long
    ) {
        if (!isValidUser(userId) || budget.userId != userId) {
            throw SecurityException("Unauthorized budget update")
        }

        budgetDao.updateBudget(
            budgetId = budget.budgetId,
            userId = userId,
            categoryId = budget.categoryId,
            amount = budget.amount,
            month = budget.month
        )
    }
}