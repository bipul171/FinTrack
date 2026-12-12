package com.bipul.fintrack.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.bipul.fintrack.data.local.preferences.BiometricPreferences
import com.bipul.fintrack.data.local.preferences.SettingsDataStore
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.sync.SyncWorker
import com.bipul.fintrack.navigation.AppRoutes
import com.bipul.fintrack.screens.auth.UserViewModel
import com.bipul.fintrack.screens.transaction.TransactionViewModel
import com.bipul.fintrack.util.export.ExportHelper
import com.bipul.fintrack.util.security.BiometricHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavHostController,
    userViewModel: UserViewModel = hiltViewModel()
) {
    val firebaseAuthRepository = userViewModel.firebaseAuthRepository
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    val backupViewModel: BackupRestoreViewModel = hiltViewModel()
    val transactionViewModel: TransactionViewModel = hiltViewModel()
    val isBackupLoading by backupViewModel.isLoading.collectAsState()
    val statusMessage by backupViewModel.statusMessage.collectAsState()
    val restoreSummary by backupViewModel.restoreSummary.collectAsState()

    val biometricPreferences = remember(context) { BiometricPreferences(context) }
    val sessionManager = remember(context) { SessionManager(context) }
    val currentUserId = sessionManager.getUserId()
    val scope = rememberCoroutineScope()

    val biometricEnabled by remember(currentUserId) {
        biometricPreferences.isBiometricEnabled(currentUserId)
    }.collectAsState(initial = false)

    var biometricMessage by remember { mutableStateOf<String?>(null) }
    val settingsDataStore = remember(context) { SettingsDataStore(context) }
    val themeMode by settingsDataStore.themeMode.collectAsState(initial = "SYSTEM")
    val notificationsEnabled by settingsDataStore.notificationsEnabled.collectAsState(initial = true)

    var showThemeDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var showImportPasswordDialog by remember { mutableStateOf(false) }
    var showConfirmRestoreDialog by remember { mutableStateOf(false) }

    // Android 13+ runtime notification permission launcher
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        scope.launch {
            if (isGranted) {
                settingsDataStore.saveNotificationsEnabled(true)
                Toast.makeText(context, "Budget & expense notifications enabled", Toast.LENGTH_SHORT).show()
            } else {
                settingsDataStore.saveNotificationsEnabled(false)
                Toast.makeText(context, "Notification permission denied. Enable it from app settings.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingExportUri = uri
            backupPassword = ""
            showExportPasswordDialog = true
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            backupPassword = ""
            showImportPasswordDialog = true
        }
    }

    val darkModeEnabled = themeMode == "DARK"
    val colors = MaterialTheme.colorScheme

    val triggerSyncAction = { actionName: String, onValidUid: (String) -> Unit ->
        val activeUid = firebaseAuthRepository.currentFirebaseUid
        if (!activeUid.isNullOrBlank()) {
            onValidUid(activeUid)
        } else {
            Toast.makeText(context, "Please sign in online to perform $actionName.", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        containerColor = colors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Preferences Section
            Text(text = "Preferences", style = MaterialTheme.typography.titleMedium, color = colors.primary)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column {
                    SettingsSwitchRow(
                        icon = Icons.Default.Notifications,
                        title = "Notifications",
                        subtitle = "Receive budget alerts and expense reminders",
                        checked = notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val hasPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED

                                    if (hasPermission) {
                                        scope.launch { settingsDataStore.saveNotificationsEnabled(true) }
                                        Toast.makeText(context, "Notifications enabled", Toast.LENGTH_SHORT).show()
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    scope.launch { settingsDataStore.saveNotificationsEnabled(true) }
                                    Toast.makeText(context, "Notifications enabled", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                scope.launch { settingsDataStore.saveNotificationsEnabled(false) }
                                Toast.makeText(context, "Notifications turned off", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsSwitchRow(
                        icon = Icons.Default.DarkMode,
                        title = "Dark Mode",
                        subtitle = "Enable or disable dark appearance",
                        checked = darkModeEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                settingsDataStore.saveThemeMode(if (enabled) "DARK" else "SYSTEM")
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsNavigationRow(
                        icon = Icons.Default.Category,
                        title = "Category Management",
                        subtitle = "View, add, edit, and organize custom categories",
                        onClick = {
                            navController.navigate(AppRoutes.Categories.route)
                        }
                    )
                }
            }

            // Data & Backup Section
            Text(text = "Data & Backup", style = MaterialTheme.typography.titleMedium, color = colors.primary)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                Column {
                    SettingsNavigationRow(
                        icon = Icons.Default.Sync,
                        title = "Sync Now",
                        subtitle = "Trigger background cloud synchronization with Firestore",
                        onClick = {
                            triggerSyncAction("Cloud Sync") { uid ->
                                SyncWorker.scheduleSync(context, uid)
                                Toast.makeText(context, "Sync scheduled successfully", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsNavigationRow(
                        icon = Icons.Default.Sync,
                        title = "Re-sync Local Transactions",
                        subtitle = "Re-queue transactions for Cloud Firestore server verification",
                        onClick = {
                            val activeUserId = sessionManager.getUserId()
                            if (activeUserId > 0L) {
                                triggerSyncAction("Re-sync") { uid ->
                                    transactionViewModel.requeueTransactionsForSync { _ ->
                                        SyncWorker.scheduleSync(context, uid)
                                    }
                                    Toast.makeText(context, "Transactions re-queued for sync", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsNavigationRow(
                        icon = Icons.Default.FileDownload,
                        title = "Export Transactions (CSV)",
                        subtitle = "Generate and share CSV spreadsheet of all transactions",
                        onClick = {
                            if (isExporting) return@SettingsNavigationRow
                            isExporting = true
                            scope.launch(Dispatchers.IO) {
                                val items = transactionViewModel.getAllTransactionsForExport()
                                withContext(Dispatchers.Main) {
                                    isExporting = false
                                    ExportHelper.generateAndShareCsv(context, items)
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsNavigationRow(
                        icon = Icons.Default.PictureAsPdf,
                        title = "Export Financial Report (PDF)",
                        subtitle = "Generate and share PDF financial statement report",
                        onClick = {
                            if (isExporting) return@SettingsNavigationRow
                            isExporting = true
                            scope.launch(Dispatchers.IO) {
                                val items = transactionViewModel.getAllTransactionsForExport()
                                val currentUser = userViewModel.currentUser.value
                                val userName = currentUser?.fullName ?: "FinTrack User"
                                withContext(Dispatchers.Main) {
                                    isExporting = false
                                    ExportHelper.generateAndSharePdf(context, items, userName)
                                }
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsNavigationRow(
                        icon = Icons.Default.CloudUpload,
                        title = "Create Encrypted Backup",
                        subtitle = "Export AES-256 encrypted local financial records",
                        onClick = {
                            createBackupLauncher.launch("fintrack_backup_${System.currentTimeMillis()}.enc")
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )
                    SettingsNavigationRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Restore Backup from File",
                        subtitle = "Decrypt and restore financial records from file",
                        onClick = {
                            openBackupLauncher.launch(arrayOf("*/*", "application/octet-stream"))
                        }
                    )
                }
            }

            // Security Section
            Text(text = "Security", style = MaterialTheme.typography.titleMedium, color = colors.primary)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                SettingsSwitchRow(
                    icon = Icons.Default.Security,
                    title = "Biometric Authentication",
                    subtitle = "Fingerprint or face unlock",
                    checked = biometricEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            scope.launch {
                                biometricPreferences.setBiometricEnabled(currentUserId, false)
                            }
                        } else {
                            if (activity == null) {
                                biometricMessage = "Biometric authentication is unavailable."
                            } else {
                                val result = BiometricHelper.canAuthenticate(activity)
                                if (result == BiometricManager.BIOMETRIC_SUCCESS) {
                                    BiometricHelper.authenticate(
                                        activity = activity,
                                        onSuccess = {
                                            scope.launch {
                                                biometricPreferences.setBiometricEnabled(currentUserId, true)
                                            }
                                        },
                                        onError = { message -> biometricMessage = message },
                                        onFailed = { biometricMessage = "Biometric verification failed." }
                                    )
                                } else {
                                    biometricMessage = when (result) {
                                        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "This device does not support biometric authentication."
                                        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware is currently unavailable."
                                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Please enroll a fingerprint or face in device settings."
                                        else -> "Biometric authentication is not available."
                                    }
                                }
                            }
                        }
                    }
                )
            }

            // Appearance Section
            Text(text = "Appearance", style = MaterialTheme.typography.titleMedium, color = colors.primary)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surface)
            ) {
                SettingsNavigationRow(
                    icon = Icons.Default.Palette,
                    title = "Theme",
                    subtitle = when (themeMode) {
                        "LIGHT" -> "Light Mode"
                        "DARK" -> "Dark Mode"
                        else -> "System Default"
                    },
                    onClick = { showThemeDialog = true }
                )
            }
        }
    }

    if (showExportPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showExportPasswordDialog = false },
            title = { Text("Backup Password") },
            text = {
                Column {
                    Text("Set a strong password to encrypt your backup file. You will need this password to restore your records.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text("Backup Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingExportUri
                        if (uri != null && backupPassword.isNotBlank()) {
                            showExportPasswordDialog = false
                            backupViewModel.exportBackup(context, uri, backupPassword) { _, _ -> }
                        }
                    },
                    enabled = backupPassword.isNotBlank() && !isBackupLoading
                ) {
                    if (isBackupLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Text("Export")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportPasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showImportPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showImportPasswordDialog = false },
            title = { Text("Decrypt Backup") },
            text = {
                Column {
                    Text("Enter the password used when creating this backup file:")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text("Backup Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingImportUri
                        if (uri != null && backupPassword.isNotBlank()) {
                            showImportPasswordDialog = false
                            backupViewModel.inspectBackup(context, uri, backupPassword) { success, _ ->
                                if (success) showConfirmRestoreDialog = true
                            }
                        }
                    },
                    enabled = backupPassword.isNotBlank() && !isBackupLoading
                ) {
                    if (isBackupLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Text("Decrypt & Inspect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportPasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showConfirmRestoreDialog && restoreSummary != null) {
        val summary = restoreSummary!!
        AlertDialog(
            onDismissRequest = {
                showConfirmRestoreDialog = false
                backupViewModel.clearRestoreSummary()
            },
            title = { Text("Confirm Restore") },
            text = {
                Column {
                    Text("Backup Verified!", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("User: ${summary.userMetadata.fullName} (${summary.userMetadata.email})")
                    Text("Transactions: ${summary.transactionsCount}")
                    Text("Budgets: ${summary.budgetsCount}")
                    Text("Categories: ${summary.categoriesCount}")
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "WARNING: Restoring will replace your existing local transactions and budgets with records from this backup.",
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingImportUri
                        if (uri != null && backupPassword.isNotBlank()) {
                            showConfirmRestoreDialog = false
                            backupViewModel.restoreBackup(context, uri, backupPassword) { _, _ -> }
                        }
                    },
                    enabled = !isBackupLoading
                ) {
                    if (isBackupLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Text("Restore Now", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showConfirmRestoreDialog = false
                        backupViewModel.clearRestoreSummary()
                    }
                ) { Text("Cancel") }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose Theme") },
            text = {
                Column {
                    ThemeOption("System Default", themeMode == "SYSTEM") {
                        scope.launch { settingsDataStore.saveThemeMode("SYSTEM") }
                        showThemeDialog = false
                    }
                    ThemeOption("Light Mode", themeMode == "LIGHT") {
                        scope.launch { settingsDataStore.saveThemeMode("LIGHT") }
                        showThemeDialog = false
                    }
                    ThemeOption("Dark Mode", themeMode == "DARK") {
                        scope.launch { settingsDataStore.saveThemeMode("DARK") }
                        showThemeDialog = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    if (isExporting) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Exporting Records") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text("Generating export file, please wait...")
                }
            },
            confirmButton = {}
        )
    }

    if (statusMessage != null) {
        AlertDialog(
            onDismissRequest = { backupViewModel.clearStatusMessage() },
            title = { Text("Backup & Restore") },
            text = { Text(statusMessage.orEmpty()) },
            confirmButton = {
                TextButton(onClick = { backupViewModel.clearStatusMessage() }) { Text("OK") }
            }
        )
    }

    if (biometricMessage != null) {
        AlertDialog(
            onDismissRequest = { biometricMessage = null },
            title = { Text("Biometric Authentication") },
            text = { Text(biometricMessage.orEmpty()) },
            confirmButton = {
                TextButton(onClick = { biometricMessage = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun ThemeOption(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
    }
}