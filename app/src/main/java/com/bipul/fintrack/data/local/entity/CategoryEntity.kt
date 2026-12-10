package com.bipul.fintrack.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["systemCategoryKey"], unique = true)
    ]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val categoryId: Long = 0,
    val name: String,
    val type: String,

    // Stable System Category Identifier
    val systemCategoryKey: String? = null,

    // Cloud Synchronization & Custom Category Fields
    val firestoreId: String? = null,
    val isSystem: Boolean = true,
    val userId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
