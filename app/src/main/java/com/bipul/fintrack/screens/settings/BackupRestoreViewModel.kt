package com.bipul.fintrack.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.BackupRepository
import com.bipul.fintrack.util.backup.BackupPayloadSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BackupRestoreViewModel @Inject constructor(
    private val backupRepository: BackupRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _restoreSummary = MutableStateFlow<BackupPayloadSummary?>(null)
    val restoreSummary: StateFlow<BackupPayloadSummary?> = _restoreSummary.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearRestoreSummary() {
        _restoreSummary.value = null
    }

    fun exportBackup(
        context: Context,
        uri: Uri,
        password: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val userId = sessionManager.getUserId()
                if (userId <= 0L) {
                    val msg = "No active user session found"
                    _statusMessage.value = msg
                    onComplete(false, msg)
                    return@launch
                }

                val result = backupRepository.exportBackup(
                    context = context,
                    uri = uri,
                    userId = userId,
                    password = password.toCharArray()
                )

                if (result.isSuccess) {
                    val msg = "Backup encrypted and exported successfully!"
                    _statusMessage.value = msg
                    onComplete(true, msg)
                } else {
                    val msg = result.exceptionOrNull()?.localizedMessage ?: "Failed to export backup"
                    _statusMessage.value = msg
                    onComplete(false, msg)
                }
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Export error"
                _statusMessage.value = msg
                onComplete(false, msg)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun inspectBackup(
        context: Context,
        uri: Uri,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = backupRepository.inspectBackupFile(
                    context = context,
                    uri = uri,
                    password = password.toCharArray()
                )

                if (result.isSuccess) {
                    val summary = result.getOrThrow()
                    _restoreSummary.value = summary
                    onResult(true, "Backup file verified")
                } else {
                    val msg = result.exceptionOrNull()?.localizedMessage ?: "Invalid backup file or incorrect password"
                    _statusMessage.value = msg
                    onResult(false, msg)
                }
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Inspection error"
                _statusMessage.value = msg
                onResult(false, msg)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun restoreBackup(
        context: Context,
        uri: Uri,
        password: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val userId = sessionManager.getUserId()
                if (userId <= 0L) {
                    val msg = "No active user session found"
                    _statusMessage.value = msg
                    onComplete(false, msg)
                    return@launch
                }

                val result = backupRepository.restoreBackup(
                    context = context,
                    uri = uri,
                    userId = userId,
                    password = password.toCharArray()
                )

                if (result.isSuccess) {
                    val msg = "Financial records restored successfully!"
                    _statusMessage.value = msg
                    _restoreSummary.value = null
                    onComplete(true, msg)
                } else {
                    val msg = result.exceptionOrNull()?.localizedMessage ?: "Failed to restore backup"
                    _statusMessage.value = msg
                    onComplete(false, msg)
                }
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Restore error"
                _statusMessage.value = msg
                onComplete(false, msg)
            } finally {
                _isLoading.value = false
            }
        }
    }
}
