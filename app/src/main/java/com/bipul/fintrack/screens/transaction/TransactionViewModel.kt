package com.bipul.fintrack.screens.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Financial totals displayed on the Home dashboard. */
data class FinancialSummary(
    val lifetimeIncome: Double = 0.0,
    val lifetimeExpense: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val monthlyTransactionCount: Int = 0,
    val incomeProgress: Float = 0f,
    val expenseProgress: Float = 0f
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionViewModel @Inject constructor(
    private val repository: TransactionRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val currentUserId: Long
        get() = sessionManager.getUserId()

    // ALL TRANSACTIONS - SESSION AWARE
    val transactions: Flow<List<TransactionEntity>> =
        sessionManager.userId.flatMapLatest { userId ->
            if (userId <= 0L) {
                flowOf(emptyList())
            } else {
                repository.getAllTransactions(userId)
            }
        }

    // CURRENT MONTH TRANSACTIONS - SESSION AWARE
    val currentMonthTransactions: Flow<List<TransactionEntity>> =
        sessionManager.userId.flatMapLatest { userId ->
            if (userId <= 0L) {
                flowOf(emptyList())
            } else {
                repository.getTransactionsBetween(
                    startDate = getStartOfCurrentMonth(),
                    endDate = getStartOfNextMonth(),
                    userId = userId
                )
            }
        }

    // LIFETIME AND CURRENT-MONTH FINANCIAL SUMMARY
    val financialSummary: StateFlow<FinancialSummary> =
        combine(transactions, currentMonthTransactions) { all, monthly ->
            val lifetimeIncome = all
                .filter { it.transactionType.equals("Income", ignoreCase = true) }
                .sumOf { it.amount }

            val lifetimeExpense = all
                .filter { it.transactionType.equals("Expense", ignoreCase = true) }
                .sumOf { it.amount }

            val monthlyIncome = monthly
                .filter { it.transactionType.equals("Income", ignoreCase = true) }
                .sumOf { it.amount }

            val monthlyExpense = monthly
                .filter { it.transactionType.equals("Expense", ignoreCase = true) }
                .sumOf { it.amount }

            val maxAmount = maxOf(monthlyIncome, monthlyExpense, 1.0)

            FinancialSummary(
                lifetimeIncome = lifetimeIncome,
                lifetimeExpense = lifetimeExpense,
                monthlyIncome = monthlyIncome,
                monthlyExpense = monthlyExpense,
                monthlyTransactionCount = monthly.size,
                incomeProgress = (monthlyIncome / maxAmount).toFloat(),
                expenseProgress = (monthlyExpense / maxAmount).toFloat()
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FinancialSummary()
        )

    // SEARCH STATE
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // TRANSACTION TYPE FILTER
    private val _transactionType = MutableStateFlow("All")
    val transactionType: StateFlow<String> = _transactionType.asStateFlow()

    fun updateTransactionType(type: String) {
        _transactionType.value = type
    }

    // CATEGORY FILTER
    private val _categoryId = MutableStateFlow<Long?>(null)
    val categoryId: StateFlow<Long?> = _categoryId.asStateFlow()

    fun updateCategoryFilter(id: Long?) {
        _categoryId.value = id
    }

    // DATE RANGE FILTER
    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate: StateFlow<Long?> = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate: StateFlow<Long?> = _endDate.asStateFlow()

    fun updateDateFilter(start: Long?, end: Long?) {
        _startDate.value = start
        _endDate.value = end
    }

    // FILTER PARAMETERS
    private data class FilterParams(
        val searchQuery: String,
        val type: String,
        val categoryId: Long?,
        val startDate: Long?,
        val endDate: Long?
    )

    // COMBINE FILTER PARAMETERS
    private val filterParams: Flow<FilterParams> = combine(
        _searchQuery,
        _transactionType,
        _categoryId,
        _startDate,
        _endDate
    ) { search, type, category, start, end ->
        FilterParams(
            searchQuery = search.trim(),
            type = type,
            categoryId = category,
            startDate = start,
            endDate = end
        )
    }

    // FILTERED TRANSACTIONS - SESSION AWARE
    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        filterParams,
        sessionManager.userId
    ) { filters, userId ->
        Pair(filters, userId)
    }.flatMapLatest { (filters, userId) ->
        if (userId <= 0L) {
            flowOf(emptyList())
        } else {
            repository.filterTransactions(
                searchQuery = filters.searchQuery,
                type = filters.type,
                categoryId = filters.categoryId,
                startDate = filters.startDate,
                endDate = filters.endDate,
                userId = userId
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    // RESET FILTERS
    fun resetFilters() {
        _searchQuery.value = ""
        _transactionType.value = "All"
        _categoryId.value = null
        _startDate.value = null
        _endDate.value = null
    }

    // ADD TRANSACTION
    fun addTransaction(
        amount: Double,
        transactionType: String,
        note: String = "",
        categoryId: Long? = null,
        userId: Long? = null
    ) {
        viewModelScope.launch {
            val activeUserId = currentUserId
            if (activeUserId <= 0L) return@launch

            // Reject a mismatched user ID supplied by the UI.
            if (userId != null && userId != activeUserId) return@launch

            val transaction = TransactionEntity(
                amount = amount,
                transactionType = transactionType,
                note = note,
                categoryId = categoryId,
                userId = activeUserId
            )
            repository.insertTransaction(transaction)
        }
    }

    // UPDATE TRANSACTION
    fun updateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            val activeUserId = currentUserId
            if (activeUserId <= 0L) return@launch
            if (transaction.userId != activeUserId) return@launch

            repository.updateTransaction(
                transaction = transaction,
                userId = activeUserId
            )
        }
    }

    // DELETE TRANSACTION
    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            val activeUserId = currentUserId
            if (activeUserId <= 0L) return@launch
            if (transaction.userId != activeUserId) return@launch

            repository.deleteTransaction(
                transaction = transaction,
                userId = activeUserId
            )
        }
    }

    // CURRENT MONTH DATE HELPERS
    private fun getStartOfCurrentMonth(): Long {
        val startOfMonth = LocalDate.now().withDayOfMonth(1)
        return startOfMonth
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    private fun getStartOfNextMonth(): Long {
        val startOfNextMonth = LocalDate.now()
            .withDayOfMonth(1)
            .plusMonths(1)
        return startOfNextMonth
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}
