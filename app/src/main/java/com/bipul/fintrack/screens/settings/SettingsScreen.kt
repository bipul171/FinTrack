package com.bipul.fintrack.screens.settings

import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavHostController
import com.bipul.fintrack.data.local.preferences.BiometricPreferences
import com.bipul.fintrack.data.local.preferences.SettingsDataStore
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.util.security.BiometricHelper
import kotlinx.coroutines.launch



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavHostController
) {

    val context = LocalContext.current
    val activity = context as? FragmentActivity

    val biometricPreferences = remember(context) {
        BiometricPreferences(context)
    }

    val sessionManager = remember(context) {
        SessionManager(context)
    }

    val currentUserId = sessionManager.getUserId()

    val scope = rememberCoroutineScope()

    val biometricEnabled by remember(currentUserId) {
        biometricPreferences.isBiometricEnabled(currentUserId)
    }.collectAsState(initial = false)

    var biometricMessage by remember {
        mutableStateOf<String?>(null)
    }
    val settingsDataStore = remember(context) {
        SettingsDataStore(context)
    }

    val themeMode by settingsDataStore.themeMode.collectAsState(
        initial = "SYSTEM"
    )


    var showThemeDialog by remember {
        mutableStateOf(false)
    }

    val darkModeEnabled = themeMode == "DARK"

    val colors = MaterialTheme.colorScheme

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Settings")
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            navController.popBackStack()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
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

            // Preferences

            Text(
                text = "Preferences",
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = colors.surface
                )
            ) {
                Column {

                    SettingsInfoRow(
                        icon = Icons.Default.Notifications,
                        title = "Notifications",
                        subtitle = "Notification preferences will be available in a future update."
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
                                settingsDataStore.saveThemeMode(
                                    if (enabled) "DARK" else "SYSTEM"
                                )
                            }
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colors.outline.copy(alpha = 0.25f)
                    )

                    SettingsInfoRow(
                        icon = Icons.Default.Vibration,
                        title = "Vibration",
                        subtitle = "Vibration preferences will be available in a future update."
                    )
                }
            }

            // Security

            Text(
                text = "Security",
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = colors.surface
                )
            ) {
                SettingsSwitchRow(
                    icon = Icons.Default.Security,
                    title = "Biometric Authentication",
                    subtitle = "Fingerprint or face unlock",
                    checked = biometricEnabled,
                    onCheckedChange = { enabled ->

                        if (!enabled) {
                            scope.launch {
                                biometricPreferences.setBiometricEnabled(
                                    userId = currentUserId,
                                    enabled = false
                                )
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
                                                biometricPreferences.setBiometricEnabled(
                                                    userId = currentUserId,
                                                    enabled = true
                                                )
                                            }
                                        },
                                        onError = { message ->
                                            biometricMessage = message
                                        },
                                        onFailed = {
                                            biometricMessage = "Biometric verification failed."
                                        }
                                    )

                                } else {
                                    biometricMessage = when (result) {
                                        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                                            "This device does not support biometric authentication."

                                        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                                            "Biometric hardware is currently unavailable."

                                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                                            "Please enroll a fingerprint or face in device settings."

                                        else ->
                                            "Biometric authentication is not available."
                                    }
                                }
                            }
                        }
                    }
                )
            }

            // Appearance

            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = colors.surface
                )
            ) {
                SettingsNavigationRow(
                    icon = Icons.Default.Palette,
                    title = "Theme",
                    subtitle = when (themeMode) {
                        "LIGHT" -> "Light Mode"
                        "DARK" -> "Dark Mode"
                        else -> "System Default"
                    },
                    onClick = {
                        showThemeDialog = true
                    }
                )
            }
        }
    }

    // Theme Selection Dialog

    if (showThemeDialog) {

        AlertDialog(
            onDismissRequest = {
                showThemeDialog = false
            },
            title = {
                Text("Choose Theme")
            },
            text = {

                Column {

                    ThemeOption(
                        title = "System Default",
                        selected = themeMode == "SYSTEM",
                        onClick = {
                            scope.launch {
                                settingsDataStore.saveThemeMode("SYSTEM")
                            }
                            showThemeDialog = false
                        }
                    )

                    ThemeOption(
                        title = "Light Mode",
                        selected = themeMode == "LIGHT",
                        onClick = {
                            scope.launch {
                                settingsDataStore.saveThemeMode("LIGHT")
                            }
                            showThemeDialog = false
                        }
                    )

                    ThemeOption(
                        title = "Dark Mode",
                        selected = themeMode == "DARK",
                        onClick = {
                            scope.launch {
                                settingsDataStore.saveThemeMode("DARK")
                            }
                            showThemeDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showThemeDialog = false
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }

    // Biometric Message Dialog

    if (biometricMessage != null) {
        AlertDialog(
            onDismissRequest = {
                biometricMessage = null
            },
            title = {
                Text("Biometric Authentication")
            },
            text = {
                Text(biometricMessage.orEmpty())
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        biometricMessage = null
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun ThemeOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        RadioButton(
            selected = selected,
            onClick = onClick
        )

        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp)
        )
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

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp)
        )

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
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
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp)
        )

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Open $title",
            tint = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp)
        )

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurface
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        Text(
            text = "Soon",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary
        )
    }
}
