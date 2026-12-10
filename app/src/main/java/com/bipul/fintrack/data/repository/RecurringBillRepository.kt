package com.bipul.fintrack.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.RecurringBillDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.RecurringBillEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.FirebaseAuthRepository
import com.bipul.fintrack.data.sync.SyncWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for managing fixed/recurring bills and handling payment checkbox auto-transactions.
 */
@Singleton
class RecurringBillRepository @Inject constructor(
    private val database: FinTrackDatabase,
    private val recurringBillDao: RecurringBillDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val sessionManager: SessionManager,
    private val firebaseAuthRepository: FirebaseAuthRepository,
    @ApplicationContext private val appContext: Context
) {

    private fun triggerSync() {
        firebaseAuthRepository.currentFirebaseUid?.let { uid ->
            if (uid.isNotBlank()) {
                runCatching { SyncWorker.scheduleSync(appContext, uid) }
            }
        }
    }

    private fun isValidUser(userId: Long): Boolean {
        return userId > 0L && userId == sessionManager.getUserId()
    }

    fun getAllRecurringBills(userId: Long): Flow<List<RecurringBillEntity>> {
        return if (isValidUser(userId)) {
            recurringBillDao.getAllRecurringBills(userId)
        } else {
            flowOf(emptyList())
        }
    }

    suspend fun insertRecurringBill(bill: RecurringBillEntity): Long = withContext(Dispatchers.IO) {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L || bill.userId != activeUserId) {
            throw SecurityException("Invalid recurring bill owner")
        }
        val id = recurringBillDao.insertRecurringBill(bill)
        triggerSync()
        id
    }

    suspend fun updateRecurringBill(bill: RecurringBillEntity) = withContext(Dispatchers.IO) {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L || bill.userId != activeUserId) {
            throw SecurityException("Unauthorized recurring bill update")
        }
        recurringBillDao.updateRecurringBill(
            id = bill.id,
            userId = activeUserId,
            title = bill.title,
            amount = bill.amount,
            categoryName = bill.categoryName,
            dueDayOfMonth = bill.dueDayOfMonth,
            note = bill.note,
            isActive = bill.isActive
        )
        triggerSync()
    }

    suspend fun deleteRecurringBill(bill: RecurringBillEntity) = withContext(Dispatchers.IO) {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L || bill.userId != activeUserId) {
            throw SecurityException("Unauthorized recurring bill deletion")
        }
        recurringBillDao.softDeleteBill(bill.id, activeUserId)
        triggerSync()
    }

    /**
     * Toggles payment status for the given bill in the specified month.
     * When checked (true): inserts an Expense TransactionEntity and updates bill's lastPaidMonth & lastTransactionId.
     * When unchecked (false): soft-deletes the generated transaction and clears lastPaidMonth & lastTransactionId.
     */
    suspend fun toggleBillPaidForCurrentMonth(
        bill: RecurringBillEntity,
        isChecked: Boolean,
        currentMonthKey: String = YearMonth.now().toString()
    ) = withContext(Dispatchers.IO) {
        val activeUserId = sessionManager.getUserId()
        if (activeUserId <= 0L || bill.userId != activeUserId) {
            throw SecurityException("Unauthorized bill payment toggle")
        }

        performToggleTransaction(bill, isChecked, currentMonthKey, activeUserId)
        triggerSync()
    }

    internal suspend fun performToggleTransaction(
        bill: RecurringBillEntity,
        isChecked: Boolean,
        currentMonthKey: String,
        activeUserId: Long
    ) {
        database.withTransaction {
            executeToggleLogic(bill, isChecked, currentMonthKey, activeUserId)
        }
    }

    internal suspend fun executeToggleLogic(
        bill: RecurringBillEntity,
        isChecked: Boolean,
        currentMonthKey: String,
        activeUserId: Long
    ) {
        if (isChecked) {
            // Guard against duplicate creation for the same month
            if (bill.lastPaidMonth == currentMonthKey) return

            val category = categoryDao.getCategoryByNameAndType(bill.categoryName, "Expense", activeUserId)
            val noteText = bill.note.ifBlank { "Fixed recurring bill ($currentMonthKey)" }

            val transaction = TransactionEntity(
                amount = bill.amount,
                transactionType = "Expense",
                date = System.currentTimeMillis(),
                note = "${bill.title} - $noteText",
                categoryId = category?.categoryId,
                userId = activeUserId
            )

            val insertedTxId = transactionDao.insertTransactionAndGetId(transaction)

            recurringBillDao.updatePaymentStatus(
                id = bill.id,
                lastPaidMonth = currentMonthKey,
                lastTransactionId = insertedTxId
            )
        } else {
            // When unchecked, soft delete the generated transaction if available
            bill.lastTransactionId?.let { txId ->
                transactionDao.softDeleteTransaction(txId, activeUserId, System.currentTimeMillis())
            }

            recurringBillDao.updatePaymentStatus(
                id = bill.id,
                lastPaidMonth = null,
                lastTransactionId = null
            )
        }
    }
}
