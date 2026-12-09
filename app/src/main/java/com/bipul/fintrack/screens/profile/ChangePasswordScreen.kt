
package com.bipul.fintrack.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.bipul.fintrack.navigation.AppRoutes
import com.bipul.fintrack.screens.auth.UserViewModel

@Composable
fun ChangePasswordScreen(
    navController: NavHostController,
    viewModel: UserViewModel = hiltViewModel()
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var showCurrentPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Change Password",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.onBackground
        )

        // Current Password
        OutlinedTextField(
            value = currentPassword,
            onValueChange = {
                currentPassword = it
                message = ""
            },
            label = { Text("Current Password") },
            singleLine = true,
            visualTransformation = if (showCurrentPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        showCurrentPassword = !showCurrentPassword
                    }
                ) {
                    Icon(
                        imageVector = if (showCurrentPassword) {
                            Icons.Default.VisibilityOff
                        } else {
                            Icons.Default.Visibility
                        },
                        contentDescription = "Toggle current password visibility",
                        tint = colors.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // New Password
        OutlinedTextField(
            value = newPassword,
            onValueChange = {
                newPassword = it
                message = ""
            },
            label = { Text("New Password") },
            singleLine = true,
            visualTransformation = if (showNewPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        showNewPassword = !showNewPassword
                    }
                ) {
                    Icon(
                        imageVector = if (showNewPassword) {
                            Icons.Default.VisibilityOff
                        } else {
                            Icons.Default.Visibility
                        },
                        contentDescription = "Toggle new password visibility",
                        tint = colors.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // Confirm Password
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                message = ""
            },
            label = { Text("Confirm New Password") },
            singleLine = true,
            visualTransformation = if (showConfirmPassword) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        showConfirmPassword = !showConfirmPassword
                    }
                ) {
                    Icon(
                        imageVector = if (showConfirmPassword) {
                            Icons.Default.VisibilityOff
                        } else {
                            Icons.Default.Visibility
                        },
                        contentDescription = "Toggle confirm password visibility",
                        tint = colors.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // Error / Success Message
        if (message.isNotBlank()) {
            Text(
                text = message,
                color = if (isError) colors.error else colors.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Update Password
        Button(
            onClick = {
                message = ""

                when {
                    currentPassword.isBlank() ||
                            newPassword.isBlank() ||
                            confirmPassword.isBlank() -> {
                        message = "Please fill in all fields."
                        isError = true
                    }

                    newPassword.length < 8 -> {
                        message = "New password must be at least 8 characters."
                        isError = true
                    }

                    newPassword.contains(" ") -> {
                        message = "Password cannot contain spaces."
                        isError = true
                    }

                    newPassword != confirmPassword -> {
                        message = "New passwords do not match."
                        isError = true
                    }

                    currentPassword == newPassword -> {
                        message = "Choose a different password."
                        isError = true
                    }

                    else -> {
                        isLoading = true

                        viewModel.changePassword(
                            currentPassword = currentPassword,
                            newPassword = newPassword
                        ) { success, resultMessage ->

                            isLoading = false
                            isError = !success
                            message = resultMessage

                            if (success) {
                                navController.navigate(
                                    AppRoutes.Profile.route
                                ) {
                                    popUpTo(
                                        AppRoutes.ChangePassword.route
                                    ) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                }
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isLoading) {
                    "Updating..."
                } else {
                    "Update Password"
                }
            )
        }

        // Cancel
        Button(
            onClick = {
                navController.popBackStack()
            },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Cancel")
        }
    }
}
