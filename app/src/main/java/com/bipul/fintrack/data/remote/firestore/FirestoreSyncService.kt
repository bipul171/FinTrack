package com.bipul.fintrack.data.remote.firestore

import com.bipul.fintrack.data.remote.firestore.model.BudgetDto
import com.bipul.fintrack.data.remote.firestore.model.CategoryDto
import com.bipul.fintrack.data.remote.firestore.model.RecurringBillDto
import com.bipul.fintrack.data.remote.firestore.model.TransactionDto
import com.bipul.fintrack.data.remote.firestore.model.UserProfileDto
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

fun DocumentSnapshot.toTransactionDto(): TransactionDto? {
    if (!exists()) return null
    val isDel = (getBoolean("deleted") == true) || (getBoolean("isDeleted") == true)
    return TransactionDto(
        firestoreId = getString("firestoreId") ?: id,
        amount = (get("amount") as? Number)?.toDouble() ?: 0.0,
        transactionType = getString("transactionType") ?: "",
        date = (get("date") as? Number)?.toLong() ?: 0L,
        note = getString("note") ?: "",
        categoryFirestoreId = getString("categoryFirestoreId"),
        categoryName = getString("categoryName"),
        categoryType = getString("categoryType"),
        createdAt = (get("createdAt") as? Number)?.toLong() ?: 0L,
        updatedAt = (get("updatedAt") as? Number)?.toLong() ?: 0L,
        isDeleted = isDel
    )
}

fun DocumentSnapshot.toBudgetDto(): BudgetDto? {
    if (!exists()) return null
    val isDel = (getBoolean("deleted") == true) || (getBoolean("isDeleted") == true)
    return BudgetDto(
        firestoreId = getString("firestoreId") ?: id,
        categoryFirestoreId = getString("categoryFirestoreId"),
        categoryName = getString("categoryName") ?: "General",
        amount = (get("amount") as? Number)?.toDouble() ?: 0.0,
        month = getString("month") ?: "",
        createdAt = (get("createdAt") as? Number)?.toLong() ?: 0L,
        updatedAt = (get("updatedAt") as? Number)?.toLong() ?: 0L,
        isDeleted = isDel
    )
}

fun DocumentSnapshot.toCategoryDto(): CategoryDto? {
    if (!exists()) return null
    val isSys = (getBoolean("isSystem") == true) || (getBoolean("system") == true) || (getBoolean("isSystem") == null && getBoolean("system") == null)
    val isDel = when {
        getBoolean("isDeleted") != null -> getBoolean("isDeleted") == true
        else -> getBoolean("deleted") == true
    }
    return CategoryDto(
        firestoreId = getString("firestoreId") ?: id,
        name = getString("name") ?: "",
        type = getString("type") ?: "",
        isSystem = isSys,
        updatedAt = (get("updatedAt") as? Number)?.toLong() ?: 0L,
        isDeleted = isDel
    )
}

fun DocumentSnapshot.toRecurringBillDto(): RecurringBillDto? {
    if (!exists()) return null
    val isDel = (getBoolean("deleted") == true) || (getBoolean("isDeleted") == true)
    return RecurringBillDto(
        firestoreId = getString("firestoreId") ?: id,
        title = getString("title") ?: "",
        amount = (get("amount") as? Number)?.toDouble() ?: 0.0,
        categoryName = getString("categoryName") ?: "General",
        dueDayOfMonth = (get("dueDayOfMonth") as? Number)?.toInt() ?: 1,
        note = getString("note") ?: "",
        isActive = getBoolean("isActive") ?: true,
        lastPaidMonth = getString("lastPaidMonth"),
        createdAt = (get("createdAt") as? Number)?.toLong() ?: 0L,
        updatedAt = (get("updatedAt") as? Number)?.toLong() ?: 0L,
        isDeleted = isDel
    )
}

@Singleton
class FirestoreSyncService @Inject constructor(
    private val firestore: FirebaseFirestore
) {

    // User Profile Sync
    suspend fun uploadProfile(userId: String, profile: UserProfileDto): Result<Unit> {
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("profile")
                .document("data")

            docRef.set(profile, SetOptions.merge()).await()

            val serverSnap = docRef.get(Source.SERVER).await()
            if (serverSnap.exists()) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Profile server verification failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadProfile(userId: String): Result<UserProfileDto?> {
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("profile")
                .document("data")
                .get()
                .await()
            Result.success(snapshot.toObject(UserProfileDto::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Transactions Sync
    suspend fun uploadTransaction(userId: String, transaction: TransactionDto): Result<Unit> {
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("transactions")
                .document(transaction.firestoreId)

            val dataMap = hashMapOf(
                "firestoreId" to transaction.firestoreId,
                "amount" to transaction.amount,
                "transactionType" to transaction.transactionType,
                "date" to transaction.date,
                "note" to transaction.note,
                "categoryFirestoreId" to transaction.categoryFirestoreId,
                "categoryName" to transaction.categoryName,
                "categoryType" to transaction.categoryType,
                "createdAt" to transaction.createdAt,
                "updatedAt" to transaction.updatedAt,
                "deleted" to transaction.isDeleted,
                "isDeleted" to transaction.isDeleted
            )

            docRef.set(dataMap, SetOptions.merge()).await()

            val serverSnap = docRef.get(Source.SERVER).await()
            if (serverSnap.exists()) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Transaction server verification failed: Document does not exist on Cloud Firestore"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadTransactions(userId: String, sinceTime: Long = 0L): Result<List<TransactionDto>> {
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("transactions")
                .whereGreaterThanOrEqualTo("updatedAt", sinceTime)
                .get()
                .await()

            val dtos = snapshot.documents.mapNotNull { it.toTransactionDto() }
            Result.success(dtos)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Budgets Sync
    suspend fun uploadBudget(userId: String, budget: BudgetDto): Result<Unit> {
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("budgets")
                .document(budget.firestoreId)

            val dataMap = hashMapOf(
                "firestoreId" to budget.firestoreId,
                "categoryFirestoreId" to budget.categoryFirestoreId,
                "categoryName" to budget.categoryName,
                "amount" to budget.amount,
                "month" to budget.month,
                "createdAt" to budget.createdAt,
                "updatedAt" to budget.updatedAt,
                "deleted" to budget.isDeleted,
                "isDeleted" to budget.isDeleted
            )

            docRef.set(dataMap, SetOptions.merge()).await()

            val serverSnap = docRef.get(Source.SERVER).await()
            if (serverSnap.exists()) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Budget server verification failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadBudgets(userId: String, sinceTime: Long = 0L): Result<List<BudgetDto>> {
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("budgets")
                .whereGreaterThanOrEqualTo("updatedAt", sinceTime)
                .get()
                .await()

            val dtos = snapshot.documents.mapNotNull { it.toBudgetDto() }
            Result.success(dtos)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Categories Sync
    suspend fun uploadCategory(userId: String, category: CategoryDto): Result<Unit> {
        val docId = category.firestoreId ?: return Result.failure(IllegalArgumentException("Category firestoreId is null"))
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("categories")
                .document(docId)

            val dataMap = hashMapOf(
                "firestoreId" to category.firestoreId,
                "name" to category.name,
                "type" to category.type,
                "isSystem" to category.isSystem,
                "updatedAt" to category.updatedAt,
                "isDeleted" to category.isDeleted
            )

            docRef.set(dataMap, SetOptions.merge()).await()

            val serverSnap = docRef.get(Source.SERVER).await()
            if (serverSnap.exists()) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Category server verification failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadCategories(userId: String): Result<List<CategoryDto>> {
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("categories")
                .get()
                .await()

            val dtos = snapshot.documents.mapNotNull { it.toCategoryDto() }
            Result.success(dtos)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Recurring Bills Sync
    suspend fun uploadRecurringBill(userId: String, bill: RecurringBillDto): Result<Unit> {
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("recurring_bills")
                .document(bill.firestoreId)

            val dataMap = hashMapOf(
                "firestoreId" to bill.firestoreId,
                "title" to bill.title,
                "amount" to bill.amount,
                "categoryName" to bill.categoryName,
                "dueDayOfMonth" to bill.dueDayOfMonth,
                "note" to bill.note,
                "isActive" to bill.isActive,
                "lastPaidMonth" to bill.lastPaidMonth,
                "createdAt" to bill.createdAt,
                "updatedAt" to bill.updatedAt,
                "deleted" to bill.isDeleted,
                "isDeleted" to bill.isDeleted
            )

            docRef.set(dataMap, SetOptions.merge()).await()

            val serverSnap = docRef.get(Source.SERVER).await()
            if (serverSnap.exists()) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Recurring bill server verification failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadRecurringBills(userId: String, sinceTime: Long = 0L): Result<List<RecurringBillDto>> {
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("recurring_bills")
                .whereGreaterThanOrEqualTo("updatedAt", sinceTime)
                .get()
                .await()

            val dtos = snapshot.documents.mapNotNull { it.toRecurringBillDto() }
            Result.success(dtos)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
