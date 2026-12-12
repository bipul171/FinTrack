package com.bipul.fintrack.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.RecurringBillDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.RecurringBillEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.remote.firestore.FirestoreSyncService
import com.bipul.fintrack.data.remote.firestore.model.BudgetDto
import com.bipul.fintrack.data.remote.firestore.model.CategoryDto
import com.bipul.fintrack.data.remote.firestore.model.RecurringBillDto
import com.bipul.fintrack.data.remote.firestore.model.TransactionDto
import com.bipul.fintrack.data.remote.firestore.model.UserProfileDto
import com.bipul.fintrack.data.repository.FirebaseAuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Hilt-injected CoroutineWorker performing robust background sync between Room Database and Cloud Firestore.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firestoreSyncService: FirestoreSyncService,
    private val firebaseAuthRepository: FirebaseAuthRepository,
    private val sessionManager: SessionManager,
    private val userDao: UserDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val recurringBillDao: RecurringBillDao
) : CoroutineWorker(appContext, workerParams) {

    internal var syncDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO

    override suspend fun doWork(): Result = withContext(syncDispatcher) {
        Log.d("SyncWorker", "==================================================")
        Log.d("SyncWorker", "[START] SyncWorker doWork initiated")

        val firebaseUser = firebaseAuthRepository.currentFirebaseUser
        if (firebaseUser == null) {
            Log.e("SyncWorker", "[EXIT] Early Exit: firebaseUser is NULL. User not authenticated with Firebase Auth.")
            return@withContext Result.success()
        }

        val firebaseUid = firebaseUser.uid
        val localUserId = sessionManager.getUserId()

        Log.d("SyncWorker", "[AUTH] Active Firebase UID: $firebaseUid | Local Session UserId: $localUserId")

        if (localUserId <= 0L) {
            Log.e("SyncWorker", "[EXIT] Early Exit: localUserId is <= 0 ($localUserId). Session is invalid.")
            return@withContext Result.success()
        }

        var user = userDao.getUserById(localUserId)
        if (user == null) {
            Log.e("SyncWorker", "[EXIT] Early Exit: User record not found in Room DB for localUserId: $localUserId")
            return@withContext Result.success()
        }

        // Auto-link firebaseUid in Room if not set yet
        if (user.firebaseUid.isNullOrBlank()) {
            Log.d("SyncWorker", "[LINK] Local user has blank firebaseUid. Associating with $firebaseUid...")
            userDao.updateFirebaseUid(localUserId, firebaseUid)
            user = user.copy(firebaseUid = firebaseUid)
        } else if (user.firebaseUid != firebaseUid) {
            Log.e("SyncWorker", "[EXIT] Early Exit: Firebase UID mismatch! Room UID: '${user.firebaseUid}' vs Firebase UID: '$firebaseUid'")
            return@withContext Result.success()
        }

        Log.d("SyncWorker", "[PASSED] Initial guards passed for User '${user.username}' (id: $localUserId, uid: $firebaseUid)")

        try {
            // STEP 1: USER PROFILE RECONCILIATION
            Log.d("SyncWorker", "[STEP 1] Reconciling User Profile...")
            val remoteProfileResult = firestoreSyncService.downloadProfile(firebaseUid)
            if (remoteProfileResult.isSuccess) {
                val remoteProfile = remoteProfileResult.getOrNull()
                if (remoteProfile != null) {
                    if (remoteProfile.updatedAt > user.updatedAt || user.updatedAt == 0L) {
                        Log.d("SyncWorker", "[STEP 1] Remote profile is newer (${remoteProfile.updatedAt} > ${user.updatedAt}). Updating Room...")
                        val updatedUser = user.copy(
                            fullName = remoteProfile.fullName.ifBlank { user.fullName },
                            username = remoteProfile.username.ifBlank { user.username },
                            profileImagePath = remoteProfile.profileImagePath ?: user.profileImagePath,
                            updatedAt = remoteProfile.updatedAt
                        )
                        userDao.updateUser(updatedUser)
                    } else if (user.updatedAt > remoteProfile.updatedAt) {
                        Log.d("SyncWorker", "[STEP 1] Local profile is newer (${user.updatedAt} > ${remoteProfile.updatedAt}). Uploading to Firestore...")
                        val profileDto = UserProfileDto(
                            firebaseUid = firebaseUid,
                            fullName = user.fullName,
                            username = user.username,
                            email = user.email,
                            profileImagePath = user.profileImagePath,
                            updatedAt = user.updatedAt
                        )
                        firestoreSyncService.uploadProfile(firebaseUid, profileDto)
                    }
                } else {
                    Log.d("SyncWorker", "[STEP 1] No remote profile found on Firestore. Uploading local profile...")
                    val profileDto = UserProfileDto(
                        firebaseUid = firebaseUid,
                        fullName = user.fullName,
                        username = user.username,
                        email = user.email,
                        profileImagePath = user.profileImagePath,
                        updatedAt = user.updatedAt
                    )
                    firestoreSyncService.uploadProfile(firebaseUid, profileDto)
                }
            } else {
                Log.w("SyncWorker", "[STEP 1] Failed to download profile: ${remoteProfileResult.exceptionOrNull()?.localizedMessage}")
            }

            // STEP 2: CUSTOM CATEGORIES DOWNLOAD & UPLOAD
            Log.d("SyncWorker", "[STEP 2] Downloading Custom Categories...")
            val remoteCategoriesResult = firestoreSyncService.downloadCategories(firebaseUid)
            if (remoteCategoriesResult.isSuccess) {
                val remoteCatList = remoteCategoriesResult.getOrDefault(emptyList())
                Log.d("SyncWorker", "[STEP 2] Downloaded ${remoteCatList.size} categories from Firestore")
                for (remoteCat in remoteCatList) {
                    val remoteFirestoreId = remoteCat.firestoreId?.takeIf { it.isNotBlank() }
                    if (remoteFirestoreId == null) {
                        Log.w("SyncWorker", "[STEP 2] Skipping remote category '${remoteCat.name}' due to missing or blank firestoreId")
                        continue
                    }

                    val localCat = resolveCategory(remoteFirestoreId, remoteCat.name, remoteCat.type, localUserId)
                    if (localCat == null) {
                        Log.d("SyncWorker", "[STEP 2] Inserting remote category '${remoteCat.name}' (isDeleted=${remoteCat.isDeleted}) into Room...")
                        val newCustomCategory = CategoryEntity(
                            name = remoteCat.name,
                            type = remoteCat.type,
                            firestoreId = remoteFirestoreId,
                            isSystem = false,
                            userId = localUserId,
                            systemCategoryKey = null,
                            updatedAt = remoteCat.updatedAt,
                            isDeleted = remoteCat.isDeleted,
                            syncStatus = "SYNCED"
                        )
                        categoryDao.insertCategory(newCustomCategory)
                    } else if (remoteCat.isDeleted) {
                        if (localCat.updatedAt < remoteCat.updatedAt) {
                            val affectedRows = categoryDao.applyRemoteCategoryTombstone(
                                categoryId = localCat.categoryId,
                                userId = localUserId,
                                remoteFirestoreId = remoteFirestoreId,
                                remoteUpdatedAt = remoteCat.updatedAt
                            )
                            if (affectedRows > 0) {
                                Log.d("SyncWorker", "[STEP 2] Atomically applied remote category deletion for '${remoteCat.name}'")
                            } else {
                                Log.w("SyncWorker", "[STEP 2] Soft-delete skipped for local category '${remoteCat.name}' (newer local edit or system category)")
                            }
                        }
                    } else if (localCat.isDeleted) {
                        if (remoteCat.updatedAt > localCat.updatedAt) {
                            val affectedRows = categoryDao.applyRemoteActiveCategoryUpdate(
                                categoryId = localCat.categoryId,
                                userId = localUserId,
                                name = remoteCat.name,
                                type = remoteCat.type,
                                remoteFirestoreId = remoteFirestoreId,
                                remoteUpdatedAt = remoteCat.updatedAt
                            )
                            if (affectedRows > 0) {
                                Log.d("SyncWorker", "[STEP 2] Resurrected local category '${remoteCat.name}' from newer remote active record")
                            } else {
                                Log.w("SyncWorker", "[STEP 2] Resurrect skipped for category '${remoteCat.name}' (newer local edit or conflict)")
                            }
                        } else {
                            Log.d("SyncWorker", "[STEP 2] Ignored stale remote active record for deleted category '${localCat.name}'")
                        }
                    } else if (localCat.syncStatus != "PENDING") {
                        if (remoteCat.updatedAt > localCat.updatedAt) {
                            val affectedRows = categoryDao.applyRemoteActiveCategoryUpdate(
                                categoryId = localCat.categoryId,
                                userId = localUserId,
                                name = remoteCat.name,
                                type = remoteCat.type,
                                remoteFirestoreId = remoteFirestoreId,
                                remoteUpdatedAt = remoteCat.updatedAt
                            )
                            if (affectedRows > 0) {
                                Log.d("SyncWorker", "[STEP 2] Updated local category '${remoteCat.name}' from newer remote active record")
                            }
                        }
                    }
                }
            }

            // Upload Pending Local Custom Categories (including soft-deleted tombstones)
            val pendingCategories = categoryDao.getPendingCategories(localUserId)
            Log.d("SyncWorker", "[STEP 2] Found ${pendingCategories.size} pending local custom categories for upload")

            for (cat in pendingCategories) {
                if (cat.systemCategoryKey != null || cat.isSystem || (cat.userId != null && cat.userId != localUserId)) continue

                var firestoreId = cat.firestoreId?.takeIf { it.isNotBlank() }
                if (firestoreId == null) {
                    val newGeneratedId = UUID.randomUUID().toString()
                    val updatedRows = categoryDao.updateFirestoreIdIfBlank(cat.categoryId, newGeneratedId)
                    if (updatedRows > 0) {
                        firestoreId = newGeneratedId
                    } else {
                        val reReadCat = categoryDao.getCategoryById(cat.categoryId, localUserId)
                        firestoreId = reReadCat?.firestoreId?.takeIf { it.isNotBlank() }
                    }
                }

                if (firestoreId == null) {
                    Log.w("SyncWorker", "[STEP 2] Could not confirm persisted firestoreId for category '${cat.name}'; skipping upload")
                    continue
                }

                val catDto = CategoryDto(
                    firestoreId = firestoreId,
                    name = cat.name,
                    type = cat.type,
                    isSystem = false,
                    updatedAt = cat.updatedAt,
                    isDeleted = cat.isDeleted
                )
                val uploadRes = firestoreSyncService.uploadCategory(firebaseUid, catDto)
                if (uploadRes.isSuccess) {
                    val updatedRows = categoryDao.markCategorySynced(cat.categoryId, firestoreId, cat.updatedAt)
                    if (updatedRows > 0) {
                        Log.d("SyncWorker", "[STEP 2] Successfully uploaded category '${cat.name}' (isDeleted=${cat.isDeleted})")
                    } else {
                        Log.d("SyncWorker", "[STEP 2] Category '${cat.name}' was edited during upload; keeping PENDING with stable firestoreId '$firestoreId'")
                    }
                } else {
                    Log.w("SyncWorker", "[STEP 2] Failed to upload category '${cat.name}': ${uploadRes.exceptionOrNull()?.localizedMessage}")
                }
            }

            // STEP 3: BUDGETS DOWNLOAD
            Log.d("SyncWorker", "[STEP 3] Downloading Budgets from Firestore...")
            val remoteBdgResult = firestoreSyncService.downloadBudgets(firebaseUid)
            if (remoteBdgResult.isSuccess) {
                val remoteBdgList = remoteBdgResult.getOrDefault(emptyList())
                Log.d("SyncWorker", "[STEP 3] Downloaded ${remoteBdgList.size} budgets from Firestore")
                for (remoteDto in remoteBdgList) {
                    val localBdg = budgetDao.getBudgetByFirestoreId(remoteDto.firestoreId)
                    if (localBdg == null) {
                        if (!remoteDto.isDeleted) {
                            val resolvedCategory = resolveCategory(remoteDto.categoryFirestoreId, remoteDto.categoryName, "Expense", localUserId)
                            val newBdg = BudgetEntity(
                                categoryId = resolvedCategory?.categoryId ?: 1L,
                                amount = remoteDto.amount,
                                month = remoteDto.month,
                                userId = localUserId,
                                firestoreId = remoteDto.firestoreId,
                                createdAt = remoteDto.createdAt,
                                updatedAt = remoteDto.updatedAt,
                                isDeleted = remoteDto.isDeleted,
                                syncStatus = "SYNCED"
                            )
                            budgetDao.insertBudget(newBdg)
                            Log.d("SyncWorker", "[STEP 3] Inserted new remote budget for month '${remoteDto.month}' (amount: ${remoteDto.amount})")
                        }
                    } else if (remoteDto.isDeleted) {
                        if (localBdg.updatedAt <= remoteDto.updatedAt) {
                            budgetDao.softDeleteBudget(localBdg.budgetId, localUserId, remoteDto.updatedAt)
                            budgetDao.markBudgetSynced(localBdg.budgetId, localBdg.firestoreId, remoteDto.updatedAt)
                        }
                    } else if (localBdg.syncStatus != "PENDING") {
                        if (remoteDto.updatedAt > localBdg.updatedAt) {
                            val resolvedCategory = resolveCategory(remoteDto.categoryFirestoreId, remoteDto.categoryName, "Expense", localUserId)
                            budgetDao.updateBudget(
                                budgetId = localBdg.budgetId,
                                userId = localUserId,
                                categoryId = resolvedCategory?.categoryId ?: localBdg.categoryId,
                                amount = remoteDto.amount,
                                month = remoteDto.month
                            )
                            budgetDao.markBudgetSynced(localBdg.budgetId, localBdg.firestoreId, remoteDto.updatedAt)
                        }
                    }
                }
            }

            // STEP 4: TRANSACTIONS DOWNLOAD
            Log.d("SyncWorker", "[STEP 4] Downloading Transactions from Firestore...")
            val remoteTxResult = firestoreSyncService.downloadTransactions(firebaseUid)
            if (remoteTxResult.isSuccess) {
                val remoteTxList = remoteTxResult.getOrDefault(emptyList())
                Log.d("SyncWorker", "[STEP 4] Downloaded ${remoteTxList.size} transactions from Firestore")
                for (remoteDto in remoteTxList) {
                    val localTx = transactionDao.getTransactionByFirestoreId(remoteDto.firestoreId)
                    if (localTx == null) {
                        if (!remoteDto.isDeleted) {
                            val resolvedCategory = resolveCategory(remoteDto.categoryFirestoreId, remoteDto.categoryName, remoteDto.categoryType ?: remoteDto.transactionType, localUserId)
                            val newTx = TransactionEntity(
                                amount = remoteDto.amount,
                                transactionType = remoteDto.transactionType,
                                date = remoteDto.date,
                                note = remoteDto.note,
                                categoryId = resolvedCategory?.categoryId,
                                userId = localUserId,
                                firestoreId = remoteDto.firestoreId,
                                createdAt = remoteDto.createdAt,
                                updatedAt = remoteDto.updatedAt,
                                isDeleted = remoteDto.isDeleted,
                                syncStatus = "SYNCED"
                            )
                            transactionDao.insertTransaction(newTx)
                            Log.d("SyncWorker", "[STEP 4] Inserted new remote transaction: note='${remoteDto.note}', amount=${remoteDto.amount}")
                        }
                    } else if (remoteDto.isDeleted) {
                        if (localTx.updatedAt <= remoteDto.updatedAt) {
                            transactionDao.softDeleteTransaction(localTx.transactionId, localUserId, remoteDto.updatedAt)
                            transactionDao.markTransactionSynced(localTx.transactionId, localTx.firestoreId, remoteDto.updatedAt)
                        }
                    } else if (localTx.syncStatus != "PENDING") {
                        if (remoteDto.updatedAt > localTx.updatedAt) {
                            val resolvedCategory = resolveCategory(remoteDto.categoryFirestoreId, remoteDto.categoryName, remoteDto.categoryType ?: remoteDto.transactionType, localUserId)
                            transactionDao.updateTransaction(
                                transactionId = localTx.transactionId,
                                userId = localUserId,
                                amount = remoteDto.amount,
                                transactionType = remoteDto.transactionType,
                                date = remoteDto.date,
                                note = remoteDto.note,
                                categoryId = resolvedCategory?.categoryId
                            )
                            transactionDao.markTransactionSynced(localTx.transactionId, localTx.firestoreId, remoteDto.updatedAt)
                        }
                    }
                }
            }

            // STEP 5: UPLOAD PENDING LOCAL TRANSACTIONS
            val pendingTx = transactionDao.getPendingTransactions(localUserId)
            Log.d("SyncWorker", "[STEP 5] Found ${pendingTx.size} pending local transactions to upload")

            val categoriesMap = categoryDao.getAllCategoriesOnce(localUserId).associateBy { it.categoryId }

            for (tx in pendingTx) {
                var validFirestoreId = tx.firestoreId
                if (validFirestoreId.isBlank()) {
                    val generatedId = "tx_${tx.transactionId}_${UUID.randomUUID()}"
                    val updated = transactionDao.updateFirestoreIdIfBlank(tx.transactionId, generatedId)
                    if (updated > 0) {
                        validFirestoreId = generatedId
                    } else {
                        val refreshed = transactionDao.getTransactionByFirestoreId(generatedId)
                        validFirestoreId = refreshed?.firestoreId ?: generatedId
                    }
                }

                val category = tx.categoryId?.let { categoriesMap[it] }
                val txDto = TransactionDto(
                    firestoreId = validFirestoreId,
                    amount = tx.amount,
                    transactionType = tx.transactionType,
                    date = tx.date,
                    note = tx.note,
                    categoryFirestoreId = category?.firestoreId,
                    categoryName = category?.name,
                    categoryType = category?.type,
                    createdAt = tx.createdAt,
                    updatedAt = tx.updatedAt,
                    isDeleted = tx.isDeleted
                )

                Log.d("SyncWorker", "[STEP 5] Uploading transaction txId=${tx.transactionId}, firestoreId='$validFirestoreId', amount=${tx.amount}")
                val uploadResult = firestoreSyncService.uploadTransaction(firebaseUid, txDto)
                if (uploadResult.isSuccess) {
                    transactionDao.markTransactionSynced(tx.transactionId, validFirestoreId, tx.updatedAt)
                    Log.d("SyncWorker", "[STEP 5] Successfully uploaded transaction txId=${tx.transactionId}")
                } else {
                    Log.e("SyncWorker", "[STEP 5] Failed to upload transaction txId=${tx.transactionId}: ${uploadResult.exceptionOrNull()?.localizedMessage}")
                }
            }

            // STEP 6: UPLOAD PENDING LOCAL BUDGETS
            val pendingBudgets = budgetDao.getPendingBudgets(localUserId)
            Log.d("SyncWorker", "[STEP 6] Found ${pendingBudgets.size} pending local budgets to upload")

            for (bdg in pendingBudgets) {
                var validBdgFirestoreId = bdg.firestoreId
                if (validBdgFirestoreId.isBlank()) {
                    val generatedId = "bdg_${bdg.budgetId}_${UUID.randomUUID()}"
                    val updated = budgetDao.updateFirestoreIdIfBlank(bdg.budgetId, generatedId)
                    if (updated > 0) {
                        validBdgFirestoreId = generatedId
                    }
                }

                val category = categoriesMap[bdg.categoryId]
                val bdgDto = BudgetDto(
                    firestoreId = validBdgFirestoreId,
                    categoryFirestoreId = category?.firestoreId,
                    categoryName = category?.name ?: "General",
                    amount = bdg.amount,
                    month = bdg.month,
                    createdAt = bdg.createdAt,
                    updatedAt = bdg.updatedAt,
                    isDeleted = bdg.isDeleted
                )
                val uploadResult = firestoreSyncService.uploadBudget(firebaseUid, bdgDto)
                if (uploadResult.isSuccess) {
                    budgetDao.markBudgetSynced(bdg.budgetId, validBdgFirestoreId, bdg.updatedAt)
                    Log.d("SyncWorker", "[STEP 6] Successfully uploaded budget budgetId=${bdg.budgetId}")
                } else {
                    Log.e("SyncWorker", "[STEP 6] Failed to upload budget budgetId=${bdg.budgetId}: ${uploadResult.exceptionOrNull()?.localizedMessage}")
                }
            }

            // STEP 7: RECURRING BILLS DOWNLOAD & UPLOAD
            Log.d("SyncWorker", "[STEP 7] Syncing Recurring Bills with Firestore...")
            val remoteBillResult = firestoreSyncService.downloadRecurringBills(firebaseUid)
            if (remoteBillResult.isSuccess) {
                val remoteBillList = remoteBillResult.getOrDefault(emptyList())
                for (remoteDto in remoteBillList) {
                    val localBill = recurringBillDao.getRecurringBillByFirestoreId(remoteDto.firestoreId)
                    if (localBill == null) {
                        if (!remoteDto.isDeleted) {
                            val newBill = RecurringBillEntity(
                                userId = localUserId,
                                title = remoteDto.title,
                                amount = remoteDto.amount,
                                categoryName = remoteDto.categoryName,
                                dueDayOfMonth = remoteDto.dueDayOfMonth,
                                note = remoteDto.note,
                                isActive = remoteDto.isActive,
                                lastPaidMonth = remoteDto.lastPaidMonth,
                                firestoreId = remoteDto.firestoreId,
                                createdAt = remoteDto.createdAt,
                                updatedAt = remoteDto.updatedAt,
                                isDeleted = remoteDto.isDeleted,
                                syncStatus = "SYNCED"
                            )
                            recurringBillDao.insertRecurringBill(newBill)
                        }
                    } else if (remoteDto.isDeleted) {
                        if (localBill.updatedAt <= remoteDto.updatedAt) {
                            recurringBillDao.softDeleteBill(localBill.id, localUserId, remoteDto.updatedAt)
                            recurringBillDao.markBillSynced(localBill.id, localBill.firestoreId, remoteDto.updatedAt)
                        }
                    } else if (localBill.syncStatus != "PENDING") {
                        if (remoteDto.updatedAt > localBill.updatedAt) {
                            recurringBillDao.updateRecurringBill(
                                id = localBill.id,
                                userId = localUserId,
                                title = remoteDto.title,
                                amount = remoteDto.amount,
                                categoryName = remoteDto.categoryName,
                                dueDayOfMonth = remoteDto.dueDayOfMonth,
                                note = remoteDto.note,
                                isActive = remoteDto.isActive,
                                updateTime = remoteDto.updatedAt
                            )
                            recurringBillDao.markBillSynced(localBill.id, localBill.firestoreId, remoteDto.updatedAt)
                        }
                    }
                }
            }

            val pendingBills = recurringBillDao.getPendingSyncBills(localUserId)
            for (bill in pendingBills) {
                var validBillFirestoreId = bill.firestoreId
                if (validBillFirestoreId.isBlank()) {
                    val generatedId = "bill_${bill.id}_${UUID.randomUUID()}"
                    val updated = recurringBillDao.updateFirestoreIdIfBlank(bill.id, generatedId)
                    if (updated > 0) {
                        validBillFirestoreId = generatedId
                    }
                }

                val billDto = RecurringBillDto(
                    firestoreId = validBillFirestoreId,
                    title = bill.title,
                    amount = bill.amount,
                    categoryName = bill.categoryName,
                    dueDayOfMonth = bill.dueDayOfMonth,
                    note = bill.note,
                    isActive = bill.isActive,
                    lastPaidMonth = bill.lastPaidMonth,
                    createdAt = bill.createdAt,
                    updatedAt = bill.updatedAt,
                    isDeleted = bill.isDeleted
                )
                val uploadResult = firestoreSyncService.uploadRecurringBill(firebaseUid, billDto)
                if (uploadResult.isSuccess) {
                    recurringBillDao.markBillSynced(bill.id, validBillFirestoreId, bill.updatedAt)
                }
            }

            Log.d("SyncWorker", "[COMPLETE] Synchronization finished successfully.")
            Log.d("SyncWorker", "==================================================")
            Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "[ERROR] Exception during SyncWorker execution: ${e.localizedMessage}", e)
            Log.d("SyncWorker", "==================================================")
            Result.retry()
        }
    }

    private suspend fun resolveCategory(
        categoryFirestoreId: String?,
        categoryName: String?,
        categoryType: String,
        localUserId: Long
    ): CategoryEntity? {
        val validRemoteFirestoreId = categoryFirestoreId?.takeIf { it.isNotBlank() }
        if (validRemoteFirestoreId != null) {
            val found = categoryDao.getCategoryByFirestoreId(validRemoteFirestoreId, localUserId)
            if (found != null) return found
        }
        if (!categoryName.isNullOrBlank() && validRemoteFirestoreId != null) {
            val matches = categoryDao.getCustomCategoriesByNameAndType(
                name = categoryName,
                type = categoryType,
                userId = localUserId,
                remoteFirestoreId = validRemoteFirestoreId
            )
            if (matches.size == 1) {
                return matches.first()
            } else if (matches.size > 1) {
                Log.w("SyncWorker", "[RESOLVE] Ambiguous custom category fallback for name '$categoryName' (found ${matches.size} matches); returning null")
                return null
            }
        }
        return null
    }

    companion object {
        fun scheduleSync(context: Context, firebaseUid: String) {
            Log.d("SyncWorker", "Scheduling unique background sync work for firebaseUid: $firebaseUid")
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    15,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "fintrack_sync_$firebaseUid",
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                syncRequest
            )
        }
    }
}
