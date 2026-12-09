package com.bipul.fintrack.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val categoryId: Long = 0,
    val name: String,
    val type: String,

    // Cloud Synchronization & Custom Category Fields
    val firestoreId: String? = null,
    val isSystem: Boolean = true,
    val userId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
