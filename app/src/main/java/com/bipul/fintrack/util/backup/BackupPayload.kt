package com.bipul.fintrack.util.backup

import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity

data class UserMetadata(
    val fullName: String,
    val username: String,
    val email: String
)

data class BackupPayload(
    val backupVersion: Int = 1,
    val appVersion: String = "1.0",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val userMetadata: UserMetadata,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>
)

data class BackupPayloadSummary(
    val backupVersion: Int,
    val createdAtMillis: Long,
    val userMetadata: UserMetadata,
    val categoriesCount: Int,
    val transactionsCount: Int,
    val budgetsCount: Int
)
