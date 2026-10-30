
package com.bipul.fintrack.screens.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.entity.TransactionEntity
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class TransactionViewModel @Inject constructor(
    private val repository: TransactionRepository
) : ViewModel() {

    // ==========================================
    // ALL TRANSACTIONS
    // ==========================================

    val transactions: Flow<List<TransactionEntity>> =
        repository.getAllTransactions()

    // ==========================================
    // CURRENT MONTH TRANSACTIONS
    // ==========================================

    val currentMonthTransactions: Flow<List<TransactionEntity>> =
        repository.getTransactionsBetween(
            startDate = getStartOfCurrentMonth(),
            endDate = getStartOfNextMonth()
        )

    // ==========================================
    // SEARCH STATE
    // ==========================================

    private val _searchQuery = MutableStateFlow("")

    val searchQuery: StateFlow<String> =
        _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // ==========================================
    // TRANSACTION TYPE FILTER
    // ==========================================

    private val _transactionType = MutableStateFlow("All")

    val transactionType: StateFlow<String> =
        _transactionType.asStateFlow()

    fun updateTransactionType(type: String) {
        _transactionType.value = type
    }

    // ==========================================
    // CATEGORY FILTER
    // ==========================================

    private val _categoryId = MutableStateFlow<Long?>(null)

    val categoryId: StateFlow<Long?> =
        _categoryId.asStateFlow()

    fun updateCategoryFilter(id: Long?) {
        _categoryId.value = id
    }

    // ==========================================
    // DATE RANGE FILTER
    // ==========================================

    private val _startDate = MutableStateFlow<Long?>(null)

    val startDate: StateFlow<Long?> =
        _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Long?>(null)

    val endDate: StateFlow<Long?> =
        _endDate.asStateFlow()

    fun updateDateFilter(
        start: Long?,
        end: Long?
    ) {
        _startDate.value = start
        _endDate.value = end
    }

    // ==========================================
    // FILTER PARAMETERS
    // ==========================================

    private data class FilterParams(
        val searchQuery: String,
        val type: String,
        val categoryId: Long?,
        val startDate: Long?,
        val endDate: Long?
    )

    // ==========================================
    // FILTERED TRANSACTIONS
    // ==========================================

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredTransactions: StateFlow<List<TransactionEntity>> =
        combine(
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

        }.flatMapLatest { filters ->

            repository.filterTransactions(
                searchQuery = filters.searchQuery,
                type = filters.type,
                categoryId = filters.categoryId,
                startDate = filters.startDate,
                endDate = filters.endDate
            )

        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // ==========================================
    // RESET FILTERS
    // ==========================================

    fun resetFilters() {
        _searchQuery.value = ""
        _transactionType.value = "All"
        _categoryId.value = null
        _startDate.value = null
        _endDate.value = null
    }

    // ==========================================
    // ADD TRANSACTION
    // ==========================================

    fun addTransaction(
        amount: Double,
        transactionType: String,
        note: String = "",
        categoryId: Long? = null,
        userId: Long? = null
    ) {
        viewModelScope.launch {

            val transaction = TransactionEntity(
                amount = amount,
                transactionType = transactionType,
                note = note,
                categoryId = categoryId,
                userId = userId
            )

            repository.insertTransaction(transaction)
        }
    }

    // ==========================================
    // UPDATE TRANSACTION
    // ==========================================

    fun updateTransaction(
        transaction: TransactionEntity
    ) {
        viewModelScope.launch {
            repository.updateTransaction(transaction)
        }
    }

    // ==========================================
    // DELETE TRANSACTION
    // ==========================================

    fun deleteTransaction(
        transaction: TransactionEntity
    ) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
        }
    }

    // ==========================================
    // CURRENT MONTH DATE HELPERS
    // ==========================================

    private fun getStartOfCurrentMonth(): Long {

        val startOfMonth = LocalDate
            .now()
            .withDayOfMonth(1)

        return startOfMonth
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    private fun getStartOfNextMonth(): Long {

        val startOfNextMonth = LocalDate
            .now()
            .withDayOfMonth(1)
            .plusMonths(1)

        return startOfNextMonth
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}
