package com.bipul.fintrack.data.remote.firestore.model

data class TransactionDto(
    val firestoreId: String = "",
    val amount: Double = 0.0,
    val transactionType: String = "",
    val date: Long = 0L,
    val note: String = "",
    val categoryFirestoreId: String? = null,
    val categoryName: String? = null,
    val categoryType: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false
)
