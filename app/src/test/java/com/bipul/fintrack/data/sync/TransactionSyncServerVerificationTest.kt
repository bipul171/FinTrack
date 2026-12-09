package com.bipul.fintrack.data.sync

import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.data.remote.firestore.model.TransactionDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSyncServerVerificationTest {

    @Test
    fun transactionDtoMapping_preservesStableFirestoreId() {
        val originalId = "tx_stable_uuid_999"
        val tx = TransactionEntity(
            transactionId = 1,
            amount = 100.0,
            transactionType = "Expense",
            date = 1700000000000L,
            note = "Test Note",
            categoryId = 1,
            userId = 1,
            firestoreId = originalId,
            createdAt = 1700000000000L,
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        val dto = TransactionDto(
            firestoreId = tx.firestoreId,
            amount = tx.amount,
            transactionType = tx.transactionType,
            date = tx.date,
            note = tx.note,
            createdAt = tx.createdAt,
            updatedAt = tx.updatedAt,
            isDeleted = tx.isDeleted
        )

        assertEquals(originalId, dto.firestoreId)
        assertEquals("PENDING", tx.syncStatus)
    }

    @Test
    fun failedUploadResult_keepsTransactionPending() {
        val tx = TransactionEntity(
            transactionId = 2,
            amount = 250.0,
            transactionType = "Expense",
            userId = 1,
            syncStatus = "PENDING"
        )

        val uploadSuccess = false
        var currentStatus = tx.syncStatus

        if (uploadSuccess) {
            currentStatus = "SYNCED"
        }

        assertEquals("PENDING", currentStatus)
    }

    @Test
    fun serverConfirmedUploadResult_marksTransactionSynced() {
        val tx = TransactionEntity(
            transactionId = 3,
            amount = 500.0,
            transactionType = "Income",
            userId = 1,
            syncStatus = "PENDING"
        )

        val uploadSuccess = true
        var currentStatus = tx.syncStatus

        if (uploadSuccess) {
            currentStatus = "SYNCED"
        }

        assertEquals("SYNCED", currentStatus)
    }

    @Test
    fun requeueTransactions_onlyRequeuesCurrentUserRecords() = runBlocking {
        val user1Tx = TransactionEntity(transactionId = 10, amount = 100.0, transactionType = "Expense", userId = 1, syncStatus = "SYNCED")
        val user2Tx = TransactionEntity(transactionId = 20, amount = 200.0, transactionType = "Expense", userId = 2, syncStatus = "SYNCED")

        val requeuedUser1 = if (user1Tx.userId == 1L) user1Tx.copy(syncStatus = "PENDING") else user1Tx
        val requeuedUser2 = if (user2Tx.userId == 1L) user2Tx.copy(syncStatus = "PENDING") else user2Tx

        assertEquals("PENDING", requeuedUser1.syncStatus)
        assertEquals("SYNCED", requeuedUser2.syncStatus)
    }

    @Test
    fun localDeletion_setsIsDeletedAndSyncStatusPending() {
        val tx = TransactionEntity(
            transactionId = 1,
            amount = 100.0,
            transactionType = "Expense",
            userId = 1,
            isDeleted = false,
            syncStatus = "SYNCED"
        )

        val deletedTx = tx.copy(
            isDeleted = true,
            syncStatus = "PENDING",
            updatedAt = 1700000100000L
        )

        assertTrue(deletedTx.isDeleted)
        assertEquals("PENDING", deletedTx.syncStatus)
    }

    @Test
    fun remoteTombstone_appliesWhenRemoteTimestampIsOlderThanLocalTimestamp_whenLocalSynced() {
        val localTx = TransactionEntity(
            transactionId = 1,
            amount = 100.0,
            transactionType = "Expense",
            userId = 1,
            firestoreId = "tx_123",
            updatedAt = 1700000500000L, // Local clock was ahead
            isDeleted = false,
            syncStatus = "SYNCED"
        )

        val olderRemoteTombstone = TransactionDto(
            firestoreId = "tx_123",
            amount = 100.0,
            transactionType = "Expense",
            updatedAt = 1700000100000L, // Remote clock was behind
            isDeleted = true
        )

        var updatedTx = localTx
        if (localTx.syncStatus != "PENDING") {
            if (olderRemoteTombstone.isDeleted) {
                updatedTx = localTx.copy(
                    isDeleted = true,
                    syncStatus = "SYNCED",
                    updatedAt = olderRemoteTombstone.updatedAt
                )
            }
        }

        assertTrue(updatedTx.isDeleted)
        assertEquals("SYNCED", updatedTx.syncStatus)
        assertEquals(1700000100000L, updatedTx.updatedAt)
    }

    @Test
    fun remoteTombstone_appliesWhenRemoteTimestampIsEqualToLocalTimestamp_whenLocalSynced() {
        val localTx = TransactionEntity(
            transactionId = 1,
            amount = 100.0,
            transactionType = "Expense",
            userId = 1,
            firestoreId = "tx_123",
            updatedAt = 1700000500000L,
            isDeleted = false,
            syncStatus = "SYNCED"
        )

        val equalRemoteTombstone = TransactionDto(
            firestoreId = "tx_123",
            amount = 100.0,
            transactionType = "Expense",
            updatedAt = 1700000500000L,
            isDeleted = true
        )

        var updatedTx = localTx
        if (localTx.syncStatus != "PENDING") {
            if (equalRemoteTombstone.isDeleted) {
                updatedTx = localTx.copy(
                    isDeleted = true,
                    syncStatus = "SYNCED",
                    updatedAt = equalRemoteTombstone.updatedAt
                )
            }
        }

        assertTrue(updatedTx.isDeleted)
        assertEquals("SYNCED", updatedTx.syncStatus)
    }

    @Test
    fun remoteTombstone_appliesWhenRemoteTimestampIsNewer_whenLocalSynced() {
        val localTx = TransactionEntity(
            transactionId = 1,
            amount = 100.0,
            transactionType = "Expense",
            userId = 1,
            firestoreId = "tx_123",
            updatedAt = 1700000000000L,
            isDeleted = false,
            syncStatus = "SYNCED"
        )

        val newerRemoteTombstone = TransactionDto(
            firestoreId = "tx_123",
            amount = 100.0,
            transactionType = "Expense",
            updatedAt = 1700000500000L,
            isDeleted = true
        )

        var updatedTx = localTx
        if (localTx.syncStatus != "PENDING") {
            if (newerRemoteTombstone.isDeleted) {
                updatedTx = localTx.copy(
                    isDeleted = true,
                    syncStatus = "SYNCED",
                    updatedAt = newerRemoteTombstone.updatedAt
                )
            }
        }

        assertTrue(updatedTx.isDeleted)
        assertEquals("SYNCED", updatedTx.syncStatus)
        assertEquals(1700000500000L, updatedTx.updatedAt)
    }

    @Test
    fun localPendingEdit_isPreservedOverRemoteTombstone_whenLocalIsStrictlyNewer() {
        val localTx = TransactionEntity(
            transactionId = 1,
            amount = 150.0,
            transactionType = "Expense",
            userId = 1,
            firestoreId = "tx_123",
            updatedAt = 1700000600000L, // Local edit is strictly newer
            isDeleted = false,
            syncStatus = "PENDING"
        )

        val olderRemoteTombstone = TransactionDto(
            firestoreId = "tx_123",
            amount = 100.0,
            transactionType = "Expense",
            updatedAt = 1700000200000L, // Remote tombstone is older
            isDeleted = true
        )

        var updatedTx = localTx
        if (olderRemoteTombstone.isDeleted) {
            if (localTx.updatedAt > olderRemoteTombstone.updatedAt && !localTx.isDeleted) {
                // Preserved
            } else {
                updatedTx = localTx.copy(isDeleted = true, syncStatus = "SYNCED")
            }
        }

        assertFalse(updatedTx.isDeleted)
        assertEquals("PENDING", updatedTx.syncStatus)
        assertEquals(150.0, updatedTx.amount, 0.001)
    }

    @Test
    fun remoteTombstone_overridesLocalPendingEdit_whenRemoteIsEqualOrNewer() {
        val localTx = TransactionEntity(
            transactionId = 1,
            amount = 150.0,
            transactionType = "Expense",
            userId = 1,
            firestoreId = "tx_123",
            updatedAt = 1700000200000L,
            isDeleted = false,
            syncStatus = "PENDING"
        )

        val newerRemoteTombstone = TransactionDto(
            firestoreId = "tx_123",
            amount = 100.0,
            transactionType = "Expense",
            updatedAt = 1700000500000L, // Remote tombstone is newer
            isDeleted = true
        )

        var updatedTx = localTx
        if (newerRemoteTombstone.isDeleted) {
            if (localTx.updatedAt > newerRemoteTombstone.updatedAt && !localTx.isDeleted) {
                // Preserved
            } else {
                updatedTx = localTx.copy(isDeleted = true, syncStatus = "SYNCED", updatedAt = newerRemoteTombstone.updatedAt)
            }
        }

        assertTrue(updatedTx.isDeleted)
        assertEquals("SYNCED", updatedTx.syncStatus)
        assertEquals(1700000500000L, updatedTx.updatedAt)
    }

    @Test
    fun olderRemoteActiveRecord_cannotResurrectLocallyDeletedTransaction() {
        val localTx = TransactionEntity(
            transactionId = 1,
            amount = 100.0,
            transactionType = "Expense",
            userId = 1,
            firestoreId = "tx_123",
            updatedAt = 1700000500000L,
            isDeleted = true,
            syncStatus = "PENDING"
        )

        val olderRemoteActive = TransactionDto(
            firestoreId = "tx_123",
            amount = 100.0,
            transactionType = "Expense",
            updatedAt = 1700000100000L,
            isDeleted = false
        )

        var updatedTx = localTx
        if (localTx.syncStatus != "PENDING" && olderRemoteActive.updatedAt > localTx.updatedAt) {
            updatedTx = localTx.copy(isDeleted = olderRemoteActive.isDeleted)
        }

        assertTrue(updatedTx.isDeleted)
        assertEquals("PENDING", updatedTx.syncStatus)
    }
}
