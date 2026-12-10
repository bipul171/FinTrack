package com.bipul.fintrack.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.util.backup.BackupEncryptor
import com.bipul.fintrack.util.backup.BackupPayload
import com.bipul.fintrack.util.backup.BackupPayloadSummary
import com.bipul.fintrack.util.backup.UserMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    private val database: FinTrackDatabase,
    private val userDao: UserDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val sessionManager: SessionManager
) {

    suspend fun createBackupPayload(userId: Long): BackupPayload = withContext(Dispatchers.IO) {
        val activeUserId = sessionManager.getUserId()
        if (userId <= 0L || userId != activeUserId) {
            throw SecurityException("Active user session mismatch or missing session")
        }

        val user = userDao.getUserById(activeUserId) ?: throw IllegalStateException("User not found")
        val metadata = UserMetadata(fullName = user.fullName, username = user.username, email = user.email)

        // Query user-scoped categories (canonical system defaults + active user's custom categories)
        val allLocalCategories = categoryDao.getAllCategoriesOnce(activeUserId)
        val categories = allLocalCategories.filter { cat ->
            (cat.systemCategoryKey != null && cat.systemCategoryKey in CategoryEntity.CANONICAL_SYSTEM_KEYS) ||
                    (cat.systemCategoryKey == null && !cat.isSystem && cat.userId == activeUserId)
        }

        val transactions = transactionDao.getAllTransactionsOnce(activeUserId)
        val budgets = budgetDao.getAllBudgetsOnce(activeUserId)

        BackupPayload(
            backupVersion = 1,
            appVersion = "1.0",
            createdAtMillis = System.currentTimeMillis(),
            userMetadata = metadata,
            categories = categories,
            transactions = transactions,
            budgets = budgets
        )
    }

    suspend fun exportBackup(
        context: Context,
        uri: Uri,
        userId: Long,
        password: CharArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val payload = createBackupPayload(userId)
            val jsonString = serializePayload(payload)
            val encryptedBytes = BackupEncryptor.encrypt(jsonString, password)

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(encryptedBytes)
                outputStream.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open destination file"))

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun inspectBackupFile(
        context: Context,
        uri: Uri,
        password: CharArray
    ): Result<BackupPayloadSummary> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.readBytes()
            } ?: return@withContext Result.failure(IllegalStateException("Could not read backup file"))

            val decryptedJson = BackupEncryptor.decrypt(bytes, password)
            val payload = deserializePayload(decryptedJson)

            val summary = BackupPayloadSummary(
                backupVersion = payload.backupVersion,
                createdAtMillis = payload.createdAtMillis,
                userMetadata = payload.userMetadata,
                categoriesCount = payload.categories.size,
                transactionsCount = payload.transactions.size,
                budgetsCount = payload.budgets.size
            )

            Result.success(summary)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreBackup(
        context: Context,
        uri: Uri,
        userId: Long,
        password: CharArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val activeUserId = sessionManager.getUserId()
            if (userId <= 0L || userId != activeUserId) {
                return@withContext Result.failure(SecurityException("Active user session mismatch or missing session"))
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.readBytes()
            } ?: return@withContext Result.failure(IllegalStateException("Could not read backup file"))

            val decryptedJson = BackupEncryptor.decrypt(bytes, password)
            val payload = deserializePayload(decryptedJson)

            // Safe Atomic Database Staging Restore using Room Transaction
            database.withTransaction {
                // Clear existing user transactions & budgets for active restoring user
                transactionDao.clearUserTransactions(activeUserId)
                budgetDao.clearUserBudgets(activeUserId)

                // Map old categoryId in backup payload -> restored/existing local categoryId
                val categoryIdMap = mutableMapOf<Long, Long>()

                if (payload.categories.isNotEmpty()) {
                    val userScopedLocalCategories = categoryDao.getAllCategoriesOnce(activeUserId)
                        .filter { it.systemCategoryKey == null && !it.isSystem && it.userId == activeUserId }

                    for (payloadCat in payload.categories) {
                        val oldId = payloadCat.categoryId
                        val systemKey = payloadCat.systemCategoryKey

                        if (!systemKey.isNullOrBlank()) {
                            val canonicalMeta = CategoryEntity.CANONICAL_SYSTEM_CATEGORIES[systemKey]
                            if (canonicalMeta != null) {
                                // 1. Canonical System Category: Resolve against local canonical system category
                                val existingSystemCat = categoryDao.getCategoryBySystemKey(systemKey)
                                if (existingSystemCat != null) {
                                    categoryIdMap[oldId] = existingSystemCat.categoryId
                                } else {
                                    // Seed missing canonical system category using AUTHORITATIVE metadata
                                    val newSystemCat = CategoryEntity(
                                        name = canonicalMeta.first,
                                        type = canonicalMeta.second,
                                        isSystem = true,
                                        userId = null,
                                        systemCategoryKey = systemKey
                                    )
                                    val insertedId = categoryDao.insertCategoryIgnore(newSystemCat)
                                    val finalId = if (insertedId > 0L) insertedId else categoryDao.getCategoryBySystemKey(systemKey)?.categoryId ?: 0L
                                    if (finalId <= 0L) {
                                        throw IllegalStateException("Failed to resolve or insert canonical system category '$systemKey'")
                                    }
                                    categoryIdMap[oldId] = finalId
                                }
                            } else {
                                throw IllegalArgumentException("Unrecognized systemCategoryKey '$systemKey' in backup payload")
                            }
                        } else {
                            // 2. Custom Category: Match ONLY against existing custom categories owned by activeUserId
                            val existingCustomCat = userScopedLocalCategories.firstOrNull {
                                it.name.equals(payloadCat.name, ignoreCase = true) &&
                                        it.type.equals(payloadCat.type, ignoreCase = true)
                            }
                            if (existingCustomCat != null) {
                                categoryIdMap[oldId] = existingCustomCat.categoryId
                            } else {
                                val reboundCustomCat = CategoryEntity(
                                    name = payloadCat.name,
                                    type = payloadCat.type,
                                    isSystem = false,
                                    userId = activeUserId,
                                    systemCategoryKey = null
                                )
                                val insertedId = categoryDao.insertCategory(reboundCustomCat)
                                if (insertedId <= 0L) {
                                    throw IllegalStateException("Failed to insert custom category '${payloadCat.name}'")
                                }
                                categoryIdMap[oldId] = insertedId
                            }
                        }
                    }
                }

                // Restore user transactions rebound to activeUserId and resolved categoryId
                if (payload.transactions.isNotEmpty()) {
                    val reboundTransactions = payload.transactions.map { tx ->
                        val mappedCatId = tx.categoryId?.let { catId ->
                            categoryIdMap[catId] ?: throw IllegalStateException("Transaction references missing category ID $catId in backup payload")
                        }
                        tx.copy(
                            transactionId = 0L, // Auto-generate new primary key
                            userId = activeUserId,
                            categoryId = mappedCatId
                        )
                    }
                    transactionDao.insertTransactions(reboundTransactions)
                }

                // Restore user budgets rebound to activeUserId and resolved categoryId
                if (payload.budgets.isNotEmpty()) {
                    val reboundBudgets = payload.budgets.map { bdg ->
                        val mappedCatId = categoryIdMap[bdg.categoryId]
                            ?: throw IllegalStateException("Budget references missing category ID ${bdg.categoryId} in backup payload")
                        bdg.copy(
                            budgetId = 0L, // Auto-generate new primary key
                            userId = activeUserId,
                            categoryId = mappedCatId
                        )
                    }
                    budgetDao.insertBudgets(reboundBudgets)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun serializePayload(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("backupVersion", payload.backupVersion)
        root.put("appVersion", payload.appVersion)
        root.put("createdAtMillis", payload.createdAtMillis)

        val meta = JSONObject()
        meta.put("fullName", payload.userMetadata.fullName)
        meta.put("username", payload.userMetadata.username)
        meta.put("email", payload.userMetadata.email)
        root.put("userMetadata", meta)

        val catArray = JSONArray()
        payload.categories.forEach { cat ->
            val obj = JSONObject()
            obj.put("categoryId", cat.categoryId)
            obj.put("name", cat.name)
            obj.put("type", cat.type)
            if (!cat.systemCategoryKey.isNullOrBlank()) {
                obj.put("systemCategoryKey", cat.systemCategoryKey)
            }
            catArray.put(obj)
        }
        root.put("categories", catArray)

        val txArray = JSONArray()
        payload.transactions.forEach { tx ->
            val obj = JSONObject()
            obj.put("transactionId", tx.transactionId)
            obj.put("amount", tx.amount)
            obj.put("transactionType", tx.transactionType)
            obj.put("date", tx.date)
            obj.put("note", tx.note)
            if (tx.categoryId != null) obj.put("categoryId", tx.categoryId)
            obj.put("userId", tx.userId)
            txArray.put(obj)
        }
        root.put("transactions", txArray)

        val bdgArray = JSONArray()
        payload.budgets.forEach { bdg ->
            val obj = JSONObject()
            obj.put("budgetId", bdg.budgetId)
            obj.put("categoryId", bdg.categoryId)
            obj.put("amount", bdg.amount)
            obj.put("month", bdg.month)
            obj.put("userId", bdg.userId)
            bdgArray.put(obj)
        }
        root.put("budgets", bdgArray)

        return root.toString()
    }

    fun deserializePayload(jsonString: String): BackupPayload {
        val root = JSONObject(jsonString)
        val backupVersion = root.optInt("backupVersion", 1)
        if (backupVersion > 1) {
            throw IllegalArgumentException("Unsupported backup payload version ($backupVersion). Please update FinTrack.")
        }
        val appVersion = root.optString("appVersion", "1.0")
        val createdAtMillis = root.optLong("createdAtMillis", 0L)

        val metaObj = root.getJSONObject("userMetadata")
        val metadata = UserMetadata(
            fullName = metaObj.optString("fullName", ""),
            username = metaObj.optString("username", ""),
            email = metaObj.optString("email", "")
        )

        val categories = mutableListOf<CategoryEntity>()
        val catArray = root.optJSONArray("categories")
        if (catArray != null) {
            for (i in 0 until catArray.length()) {
                val obj = catArray.getJSONObject(i)
                val sysKey = if (obj.has("systemCategoryKey") && !obj.isNull("systemCategoryKey")) obj.getString("systemCategoryKey") else null
                categories.add(
                    CategoryEntity(
                        categoryId = obj.getLong("categoryId"),
                        name = obj.getString("name"),
                        type = obj.getString("type"),
                        systemCategoryKey = sysKey
                    )
                )
            }
        }

        val transactions = mutableListOf<TransactionEntity>()
        val txArray = root.optJSONArray("transactions")
        if (txArray != null) {
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                val catId = if (obj.has("categoryId") && !obj.isNull("categoryId")) obj.getLong("categoryId") else null
                transactions.add(
                    TransactionEntity(
                        transactionId = obj.optLong("transactionId", 0L),
                        amount = obj.getDouble("amount"),
                        transactionType = obj.getString("transactionType"),
                        date = obj.getLong("date"),
                        note = obj.optString("note", ""),
                        categoryId = catId,
                        userId = obj.getLong("userId")
                    )
                )
            }
        }

        val budgets = mutableListOf<BudgetEntity>()
        val bdgArray = root.optJSONArray("budgets")
        if (bdgArray != null) {
            for (i in 0 until bdgArray.length()) {
                val obj = bdgArray.getJSONObject(i)
                budgets.add(
                    BudgetEntity(
                        budgetId = obj.optLong("budgetId", 0L),
                        categoryId = obj.getLong("categoryId"),
                        amount = obj.getDouble("amount"),
                        month = obj.getString("month"),
                        userId = obj.getLong("userId")
                    )
                )
            }
        }

        return BackupPayload(
            backupVersion = backupVersion,
            appVersion = appVersion,
            createdAtMillis = createdAtMillis,
            userMetadata = metadata,
            categories = categories,
            transactions = transactions,
            budgets = budgets
        )
    }
}
