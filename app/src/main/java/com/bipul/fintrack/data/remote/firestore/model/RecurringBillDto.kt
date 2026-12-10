package com.bipul.fintrack.data.remote.firestore.model

data class RecurringBillDto(
    val firestoreId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val categoryName: String = "",
    val dueDayOfMonth: Int = 1,
    val note: String = "",
    val isActive: Boolean = true,
    val lastPaidMonth: String? = null,
    val lastTransactionId: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false
)
