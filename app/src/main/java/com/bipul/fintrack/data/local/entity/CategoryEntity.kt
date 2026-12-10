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
) {
    companion object {
        val CANONICAL_SYSTEM_CATEGORIES = mapOf(
            "SYSTEM_FOOD" to Pair("Food", "Expense"),
            "SYSTEM_TRANSPORT" to Pair("Transport", "Expense"),
            "SYSTEM_ENTERTAINMENT" to Pair("Entertainment", "Expense"),
            "SYSTEM_SHOPPING" to Pair("Shopping", "Expense"),
            "SYSTEM_BILLS" to Pair("Bills", "Expense"),
            "SYSTEM_OTHERS" to Pair("Others", "Expense")
        )

        val CANONICAL_SYSTEM_KEYS = CANONICAL_SYSTEM_CATEGORIES.keys
    }
}
