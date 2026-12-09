package com.bipul.fintrack.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["categoryId"]),
        Index(value = ["firestoreId"], unique = true)
    ]
)
data class TransactionEntity(

    @PrimaryKey(autoGenerate = true)
    val transactionId: Long = 0,

    val amount: Double,

    val transactionType: String,

    val date: Long = System.currentTimeMillis(),

    val note: String = "",

    val categoryId: Long? = null,

    val userId: Long,

    // Cloud Synchronization Fields
    val firestoreId: String = UUID.randomUUID().toString(),

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis(),

    val isDeleted: Boolean = false,

    val syncStatus: String = "PENDING"
)
