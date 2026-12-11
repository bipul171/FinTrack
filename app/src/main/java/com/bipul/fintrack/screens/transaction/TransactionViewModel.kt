package com.bipul.fintrack.screens.transaction

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.preferences.SettingsDataStore
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.FirebaseAuthRepository
import com.bipul.fintrack.data.repository.TransactionRepository
import com.bipul.fintrack.data.sync.SyncWorker
import com.bipul.fintrack.util.notification.NotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val sessionManager: SessionManager,
    private val settingsDataStore: SettingsDataStore,
    private val firebaseAuthRepository: FirebaseAuthRepository,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private fun triggerSync() {
        firebaseAuthRepository.currentFirebaseUid?.let { uid ->
            if (uid.isNotBlank()) {
                SyncWorker.scheduleSync(appContext, uid)
            }
        }
    }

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
        userId: Long? = null,
        date: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val activeUserId = currentUserId
            if (activeUserId <= 0L) return@launch

            // Reject a mismatched user ID supplied by the UI.
            if (userId != null && userId != activeUserId) return@launch

            val transaction = TransactionEntity(
                amount = amount,
                transactionType = transactionType,
                date = date,
                note = note,
                categoryId = categoryId,
                userId = activeUserId
            )
            repository.insertTransaction(transaction)
            triggerSync()

            if (transactionType.equals("Expense", ignoreCase = true) && categoryId != null) {
                checkAndTriggerBudgetAlert(activeUserId, categoryId)
            }
        }
    }

    private suspend fun checkAndTriggerBudgetAlert(userId: Long, categoryId: Long) {
        try {
            // Check if user has enabled notifications in SettingsDataStore
            val notificationsEnabled = settingsDataStore.notificationsEnabled.first()
            if (!notificationsEnabled) return

            val currentMonthStr = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
            val budget = budgetDao.getBudgetByCategoryAndMonth(categoryId, currentMonthStr, userId) ?: return

            if (budget.amount <= 0.0) return

            val startOfMonth = getStartOfCurrentMonth()
            val startOfNextMonth = getStartOfNextMonth()

            val currentCategoryExpense = repository.getCategoryExpenseSumBetween(
                categoryId = categoryId,
                startDate = startOfMonth,
                endDate = startOfNextMonth,
                userId = userId
            )

            val ratio = currentCategoryExpense / budget.amount

            if (ratio >= 1.0) {
                if (!budget.is100PercentAlertSent) {
                    val category = categoryDao.getCategoryById(categoryId, userId)
                    val categoryName = category?.name ?: "Category"
                    NotificationHelper.showBudgetAlert(
                        context = appContext,
                        categoryName = categoryName,
                        spentAmount = currentCategoryExpense,
                        budgetAmount = budget.amount,
                        is100Percent = true
                    )
                    budgetDao.update100PercentAlertSent(budget.budgetId, true)
                    if (!budget.is80PercentAlertSent) {
                        budgetDao.update80PercentAlertSent(budget.budgetId, true)
                    }
                }
            } else if (ratio >= 0.80) {
                if (!budget.is80PercentAlertSent) {
                    val category = categoryDao.getCategoryById(categoryId, userId)
                    val categoryName = category?.name ?: "Category"
                    NotificationHelper.showBudgetAlert(
                        context = appContext,
                        categoryName = categoryName,
                        spentAmount = currentCategoryExpense,
                        budgetAmount = budget.amount,
                        is100Percent = false
                    )
                    budgetDao.update80PercentAlertSent(budget.budgetId, true)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // EXPORT ALL TRANSACTIONS
    suspend fun getAllTransactionsForExport(): List<com.bipul.fintrack.data.model.TransactionExportItem> {
        val activeUserId = currentUserId
        if (activeUserId <= 0L) return emptyList()
        return repository.getTransactionsForExport(activeUserId)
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
            triggerSync()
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
            triggerSync()
        }
    }

    // RE-QUEUE TRANSACTIONS FOR RECOVERY SYNC
    fun requeueTransactionsForSync(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val activeUserId = currentUserId
            if (activeUserId <= 0L) {
                onComplete(0)
                return@launch
            }
            val count = repository.requeueTransactionsForSync(activeUserId)
            onComplete(count)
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
