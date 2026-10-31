package com.bipul.fintrack.screens.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.model.CategoryExpense
import com.bipul.fintrack.data.repository.BudgetRepository
import com.bipul.fintrack.data.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val repository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val currentUserId: Long
        get() = sessionManager.getUserId()

    private val monthFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    // Selected month
    private val _selectedMonth = MutableStateFlow(getCurrentMonth())

    val selectedMonth: StateFlow<String> =
        _selectedMonth.asStateFlow()

    fun selectMonth(month: String) {
        _selectedMonth.value = month
    }

    // Budgets for selected month
    val budgets: StateFlow<List<BudgetEntity>> =
        selectedMonth
            .flatMapLatest { month ->
                val userId = currentUserId

                if (userId <= 0L) {
                    kotlinx.coroutines.flow.flowOf(emptyList())
                } else {
                    repository.getBudgetsByMonth(
                        month = month,
                        userId = userId
                    )
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    // Expenses for selected month
    val categoryExpenses: StateFlow<Map<Long, Double>> =
        selectedMonth
            .flatMapLatest { month ->

                val yearMonth = YearMonth.parse(
                    month,
                    monthFormatter
                )

                val startDate = yearMonth
                    .atDay(1)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()

                val endDate = yearMonth
                    .plusMonths(1)
                    .atDay(1)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()

                transactionRepository.getTransactionsBetween(
                    startDate = startDate,
                    endDate = endDate,
                    userId = currentUserId
                )
            }
            .map { transactions ->
                transactions
                    .filter {
                        it.transactionType == "Expense" &&
                                it.categoryId != null
                    }
                    .groupBy {
                        it.categoryId!!
                    }
                    .mapValues { entry ->
                        entry.value.sumOf {
                            it.amount
                        }
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyMap()
            )

    // Add budget
    fun addBudget(
        categoryId: Long,
        amount: Double,
        month: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val userId = currentUserId

                if (userId <= 0L || amount <= 0.0) {
                    onResult(false)
                    return@launch
                }

                val exists = repository.existsBudget(
                    categoryId = categoryId,
                    month = month,
                    userId = userId
                )

                if (exists) {
                    onResult(false)
                    return@launch
                }

                val budget = BudgetEntity(
                    categoryId = categoryId,
                    amount = amount,
                    month = month,
                    userId = userId
                )

                repository.insertBudget(budget)

                onResult(true)

            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    // Delete budget
    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            val userId = currentUserId

            if (userId <= 0L || budget.userId != userId) {
                return@launch
            }

            repository.deleteBudget(
                budgetId = budget.budgetId,
                userId = userId
            )
        }
    }

    // Update budget
    fun updateBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            val userId = currentUserId

            if (userId <= 0L || budget.userId != userId) {
                return@launch
            }

            repository.updateBudget(
                budget = budget,
                userId = userId
            )
        }
    }

    // Convert category expense map into CategoryExpense list
    fun getCategoryExpenses(
        categoryNames: Map<Long, String>
    ): Flow<List<CategoryExpense>> {

        return categoryExpenses.map { expenses ->
            expenses.map { (categoryId, amount) ->
                CategoryExpense(
                    categoryId = categoryId,
                    categoryName = categoryNames[categoryId]
                        ?: "Unknown Category",
                    amount = amount
                )
            }
        }
    }

    private fun getCurrentMonth(): String {
        return LocalDate.now().format(monthFormatter)
    }
}