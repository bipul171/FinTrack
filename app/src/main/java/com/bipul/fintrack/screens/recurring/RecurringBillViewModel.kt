package com.bipul.fintrack.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.RecurringBillEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.RecurringBillRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class RecurringBillsSummary(
    val totalAmount: Double = 0.0,
    val paidCount: Int = 0,
    val unpaidCount: Int = 0,
    val paidAmount: Double = 0.0,
    val unpaidAmount: Double = 0.0,
    val currentMonthKey: String = YearMonth.now().toString()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecurringBillViewModel @Inject constructor(
    private val repository: RecurringBillRepository,
    private val categoryDao: CategoryDao,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val currentUserId: Long
        get() = sessionManager.getUserId()

    val currentMonthKey: String
        get() = YearMonth.now().toString()

    val recurringBills: StateFlow<List<RecurringBillEntity>> =
        sessionManager.userId.flatMapLatest { userId ->
            if (userId <= 0L) {
                flowOf(emptyList())
            } else {
                repository.getAllRecurringBills(userId)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val summary: StateFlow<RecurringBillsSummary> =
        recurringBills.map { list ->
            val monthKey = currentMonthKey
            val activeList = list.filter { it.isActive && !it.isDeleted }
            val total = activeList.sumOf { it.amount }
            val paidBills = activeList.filter { it.lastPaidMonth == monthKey }
            val unpaidBills = activeList.filter { it.lastPaidMonth != monthKey }

            RecurringBillsSummary(
                totalAmount = total,
                paidCount = paidBills.size,
                unpaidCount = unpaidBills.size,
                paidAmount = paidBills.sumOf { it.amount },
                unpaidAmount = unpaidBills.sumOf { it.amount },
                currentMonthKey = monthKey
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RecurringBillsSummary()
        )

    val expenseCategories: Flow<List<CategoryEntity>> =
        sessionManager.userId.flatMapLatest { userId ->
            if (userId > 0L) {
                categoryDao.getCategoriesByType("Expense", userId)
            } else {
                categoryDao.getSystemCategoriesByType("Expense")
            }
        }

    fun addRecurringBill(
        title: String,
        amount: Double,
        categoryName: String,
        dueDayOfMonth: Int,
        note: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val userId = currentUserId
                if (userId <= 0L) {
                    onResult(false, "User session not found")
                    return@launch
                }
                if (title.isBlank()) {
                    onResult(false, "Please enter a bill title")
                    return@launch
                }
                if (amount <= 0.0) {
                    onResult(false, "Please enter a valid amount")
                    return@launch
                }

                val bill = RecurringBillEntity(
                    userId = userId,
                    title = title.trim(),
                    amount = amount,
                    categoryName = categoryName.ifBlank { "General" },
                    dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
                    note = note.trim()
                )

                repository.insertRecurringBill(bill)
                onResult(true, "Recurring bill added successfully")
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to add bill")
            }
        }
    }

    fun updateRecurringBill(
        bill: RecurringBillEntity,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (bill.title.isBlank() || bill.amount <= 0.0) {
                    onResult(false, "Please enter valid bill details")
                    return@launch
                }
                repository.updateRecurringBill(bill)
                onResult(true, "Recurring bill updated")
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to update bill")
            }
        }
    }

    fun deleteRecurringBill(bill: RecurringBillEntity) {
        viewModelScope.launch {
            try {
                repository.deleteRecurringBill(bill)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun onToggleBillPaid(
        bill: RecurringBillEntity,
        isChecked: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.toggleBillPaidForCurrentMonth(
                    bill = bill,
                    isChecked = isChecked,
                    currentMonthKey = currentMonthKey
                )
                onComplete(true)
            } catch (e: Exception) {
                e.printStackTrace()
                onComplete(false)
            }
        }
    }
}
