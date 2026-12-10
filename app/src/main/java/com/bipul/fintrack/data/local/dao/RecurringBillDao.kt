package com.bipul.fintrack.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bipul.fintrack.data.local.entity.RecurringBillEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringBillDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringBill(bill: RecurringBillEntity): Long

    @Query("""
        UPDATE recurring_bills
        SET title = :title,
            amount = :amount,
            categoryName = :categoryName,
            dueDayOfMonth = :dueDayOfMonth,
            note = :note,
            isActive = :isActive,
            syncStatus = 'PENDING',
            updatedAt = :updateTime
        WHERE id = :id
        AND userId = :userId
    """)
    suspend fun updateRecurringBill(
        id: Long,
        userId: Long,
        title: String,
        amount: Double,
        categoryName: String,
        dueDayOfMonth: Int,
        note: String,
        isActive: Boolean,
        updateTime: Long = System.currentTimeMillis()
    )

    @Query("""
        UPDATE recurring_bills
        SET lastPaidMonth = :lastPaidMonth,
            lastTransactionId = :lastTransactionId,
            syncStatus = 'PENDING',
            updatedAt = :updateTime
        WHERE id = :id
    """)
    suspend fun updatePaymentStatus(
        id: Long,
        lastPaidMonth: String?,
        lastTransactionId: Long?,
        updateTime: Long = System.currentTimeMillis()
    )

    @Query("""
        UPDATE recurring_bills
        SET isDeleted = 1,
            syncStatus = 'PENDING',
            updatedAt = :updateTime
        WHERE id = :id
        AND userId = :userId
    """)
    suspend fun softDeleteBill(
        id: Long,
        userId: Long,
        updateTime: Long = System.currentTimeMillis()
    )

    @Query("""
        SELECT * FROM recurring_bills
        WHERE userId = :userId
        AND isDeleted = 0
        ORDER BY dueDayOfMonth ASC, id ASC
    """)
    fun getAllRecurringBills(userId: Long): Flow<List<RecurringBillEntity>>

    @Query("""
        SELECT * FROM recurring_bills
        WHERE userId = :userId
        AND isDeleted = 0
        ORDER BY dueDayOfMonth ASC, id ASC
    """)
    suspend fun getAllRecurringBillsOnce(userId: Long): List<RecurringBillEntity>

    @Query("""
        SELECT * FROM recurring_bills
        WHERE id = :id
        AND userId = :userId
        AND isDeleted = 0
        LIMIT 1
    """)
    suspend fun getRecurringBillById(id: Long, userId: Long): RecurringBillEntity?

    @Query("SELECT * FROM recurring_bills WHERE firestoreId = :firestoreId LIMIT 1")
    suspend fun getRecurringBillByFirestoreId(firestoreId: String): RecurringBillEntity?

    @Query("""
        SELECT * FROM recurring_bills
        WHERE userId = :userId
        AND (syncStatus = 'PENDING' OR firestoreId = '' OR firestoreId IS NULL)
    """)
    suspend fun getPendingSyncBills(userId: Long): List<RecurringBillEntity>

    @Query("UPDATE recurring_bills SET syncStatus = 'SYNCED', firestoreId = :firestoreId, updatedAt = :syncTime WHERE id = :id")
    suspend fun markBillSynced(id: Long, firestoreId: String, syncTime: Long)

    @Query("UPDATE recurring_bills SET firestoreId = :firestoreId WHERE id = :id AND (firestoreId = '' OR firestoreId IS NULL)")
    suspend fun updateFirestoreIdIfBlank(id: Long, firestoreId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringBills(bills: List<RecurringBillEntity>)
}
