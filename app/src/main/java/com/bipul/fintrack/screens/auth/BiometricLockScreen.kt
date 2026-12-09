
package com.bipul.fintrack.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.bipul.fintrack.util.security.BiometricHelper

@Composable
fun BiometricLockScreen(
    activity: FragmentActivity,
    onAuthenticated: () -> Unit,
    onAuthenticationError: (String) -> Unit
) {
    var authenticationStarted by remember {
        mutableStateOf(false)
    }

    fun startAuthentication() {
        if (authenticationStarted) return

        authenticationStarted = true

        BiometricHelper.authenticate(
            activity = activity,
            onSuccess = {
                onAuthenticated()
            },
            onError = { message ->
                authenticationStarted = false
                onAuthenticationError(message)
            },
            onFailed = {
                // User can retry authentication.
            }
        )
    }

    LaunchedEffect(Unit) {
        startAuthentication()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = "Biometric Authentication",
                modifier = Modifier.size(90.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "FinTrack Locked",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Verify your identity to continue",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = {
                    startAuthentication()
                },
                enabled = !authenticationStarted
            ) {
                Text(
                    text = "Unlock with Biometrics"
                )
            }
        }
    }
}
