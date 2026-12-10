package com.bipul.fintrack.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Room Entity representing a recurring or fixed bill (e.g. Rent, Subscriptions, Utilities).
 */
@Entity(
    tableName = "recurring_bills",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["firestoreId"], unique = true)
    ]
)
data class RecurringBillEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val userId: Long,

    val title: String,

    val amount: Double,

    val categoryName: String,

    val dueDayOfMonth: Int = 1,

    val note: String = "",

    val isActive: Boolean = true,

    val lastPaidMonth: String? = null, // Format: "YYYY-MM" (e.g., "2026-12")

    val lastTransactionId: Long? = null,

    // Cloud Synchronization Fields
    val firestoreId: String = UUID.randomUUID().toString(),

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis(),

    val isDeleted: Boolean = false,

    val syncStatus: String = "PENDING"
)
