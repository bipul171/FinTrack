package com.bipul.fintrack.data.remote.firestore.model

data class BudgetDto(
    val firestoreId: String = "",
    val categoryFirestoreId: String? = null,
    val categoryName: String = "",
    val amount: Double = 0.0,
    val month: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false
)
