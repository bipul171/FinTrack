package com.bipul.fintrack.data.model

/**
 * Data class representing a transaction row formatted for CSV/PDF export.
 */
data class TransactionExportItem(
    val transactionId: Long,
    val amount: Double,
    val transactionType: String,
    val date: Long,
    val note: String,
    val categoryName: String,
    val syncStatus: String
)
