package com.bipul.fintrack.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Room Entity representing a monthly category budget limit.
 */
@Entity(
    tableName = "budgets",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["categoryId"]),
        Index(value = ["firestoreId"], unique = true)
    ]
)
data class BudgetEntity(

    @PrimaryKey(autoGenerate = true)
    val budgetId: Long = 0,

    val categoryId: Long,

    val amount: Double,

    val month: String,

    val userId: Long,

    // Budget Notification Tracking Flags
    val is80PercentAlertSent: Boolean = false,

    val is100PercentAlertSent: Boolean = false,

    // Cloud Synchronization Fields
    val firestoreId: String = UUID.randomUUID().toString(),

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis(),

    val isDeleted: Boolean = false,

    val syncStatus: String = "PENDING"
)
