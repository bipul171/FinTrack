package com.bipul.fintrack.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.bipul.fintrack.navigation.AppBottomBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.bipul.fintrack.data.local.entity.UserEntity
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.navigation.AppRoutes
import com.bipul.fintrack.screens.auth.UserViewModel
import java.io.File

@Composable
fun ProfileScreen(
    navController: NavHostController,
    sessionManager: SessionManager,
    viewModel: UserViewModel = hiltViewModel()
) {
    val context = LocalContext.current

    var currentUser by remember {
        mutableStateOf<UserEntity?>(null)
    }

    var showLogoutDialog by remember {
        mutableStateOf(false)
    }

    var showHelpDialog by remember {
        mutableStateOf(false)
    }

    var showAboutDialog by remember {
        mutableStateOf(false)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updateProfilePhoto(context, uri) { success, _ ->
                if (success) {
                    viewModel.getCurrentUser { user ->
                        currentUser = user
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.getCurrentUser { user ->
            currentUser = user
        }
    }

    val profileUpdatedFlow = remember(navController) {
        navController.currentBackStackEntry
            ?.savedStateHandle
            ?.getStateFlow("profile_updated", false)
    }

    LaunchedEffect(profileUpdatedFlow) {
        profileUpdatedFlow?.collect { updated ->
            if (updated) {
                viewModel.getCurrentUser { user ->
                    currentUser = user
                }

                navController.currentBackStackEntry
                    ?.savedStateHandle
                    ?.set("profile_updated", false)
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val logoutColor = Color(0xFFDC5454)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Text(
            text = "My Profile",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Manage your account and preferences",
            fontSize = 14.sp,
            color = colors.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Profile header
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = colors.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        val imagePath = currentUser?.profileImagePath
                        val imageModel: Any? = remember(imagePath) {
                            if (imagePath.isNullOrBlank()) {
                                null
                            } else {
                                val file = File(imagePath)
                                if (file.exists()) {
                                    file
                                } else {
                                    imagePath
                                }
                            }
                        }
                        if (imageModel != null) {
                            AsyncImage(
                                model = imageModel,
                                contentDescription = "Profile avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            val initials = remember(currentUser?.fullName) {
                                currentUser?.fullName
                                    ?.trim()
                                    ?.split("\\s+".toRegex())
                                    ?.mapNotNull { it.firstOrNull()?.toString() }
                                    ?.take(2)
                                    ?.joinToString("")
                                    ?.uppercase()
                            }
                            if (!initials.isNullOrBlank()) {
                                Text(
                                    text = initials,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "Profile avatar",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                        }
                    }

                    // Camera badge overlay
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(colors.secondaryContainer)
                            .border(2.dp, colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Change profile photo",
                            tint = colors.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = currentUser?.fullName ?: "User",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )

                    Spacer(modifier = Modifier.size(6.dp))

                    Text(
                        text = currentUser?.email ?: "",
                        fontSize = 13.sp,
                        color = colors.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = colors.surface.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "@${currentUser?.username ?: "username"}",
                        modifier = Modifier.padding(
                            horizontal = 16.dp,
                            vertical = 7.dp
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "ACCOUNT",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = colors.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        ProfileOption(
            icon = Icons.Default.Edit,
            title = "Edit Profile",
            subtitle = "Update your personal information",
            iconColor = colors.primary,
            onClick = {
                navController.navigate(AppRoutes.EditProfile.route)
            }
        )

        ProfileOption(
            icon = Icons.Default.Lock,
            title = "Change Password",
            subtitle = "Keep your account secure",
            iconColor = colors.tertiary,
            onClick = {
                navController.navigate(AppRoutes.ChangePassword.route)
            }
        )

        ProfileOption(
            icon = Icons.Default.HelpOutline,
            title = "Help & Support",
            subtitle = "FAQs and app information",
            iconColor = colors.primary,
            onClick = {
                showHelpDialog = true
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "PREFERENCES",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = colors.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        ProfileOption(
            icon = Icons.Default.Category,
            title = "Categories",
            subtitle = "Manage custom income & expense categories",
            iconColor = colors.primary,
            onClick = {
                navController.navigate(AppRoutes.Categories.route)
            }
        )

        ProfileOption(
            icon = Icons.Default.Settings,
            title = "Settings",
            subtitle = "Preferences and security",
            iconColor = colors.primary,
            onClick = {
                navController.navigate(AppRoutes.Settings.route)
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        ProfileOption(
            icon = Icons.Default.Logout,
            title = "Logout",
            subtitle = "Sign out from your account",
            iconColor = logoutColor,
            isLogout = true,
            onClick = {
                showLogoutDialog = true
            }
        )

        // Help & Support dialog
        if (showHelpDialog) {
            AlertDialog(
                onDismissRequest = {
                    showHelpDialog = false
                },
                icon = {
                    Icon(
                        imageVector = Icons.Default.HelpOutline,
                        contentDescription = null,
                        tint = colors.primary
                    )
                },
                title = {
                    Text(
                        text = "Help & Support",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Frequently Asked Questions",
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary
                        )

                        Text(
                            text = "How can I update my profile?\n" +
                                    "Open Edit Profile from your Profile screen."
                        )

                        Text(
                            text = "How can I change my password?\n" +
                                    "Open Change Password and enter your current " +
                                    "password and new password."
                        )

                        Text(
                            text = "Where can I manage preferences?\n" +
                                    "Open Settings to access available preferences."
                        )

                        Text(
                            text = "Need more information? Open About FinTrack " +
                                    "below to learn about the app."
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showHelpDialog = false
                            showAboutDialog = true
                        }
                    ) {
                        Text("About FinTrack")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showHelpDialog = false
                        }
                    ) {
                        Text("Close")
                    }
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = colors.surface
            )
        }

        // About FinTrack dialog
        if (showAboutDialog) {
            AlertDialog(
                onDismissRequest = {
                    showAboutDialog = false
                },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = colors.primary
                    )
                },
                title = {
                    Text(
                        text = "About FinTrack",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "FinTrack is a personal finance management " +
                                "app designed to help you manage your income, " +
                                "expenses and budget in one place."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showAboutDialog = false
                        }
                    ) {
                        Text("Close")
                    }
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = colors.surface
            )
        }

        // Logout confirmation dialog
        if (showLogoutDialog) {
            AlertDialog(
                onDismissRequest = {
                    showLogoutDialog = false
                },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Logout,
                        contentDescription = null,
                        tint = logoutColor
                    )
                },
                title = {
                    Text(
                        text = "Logout?",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Are you sure you want to logout from your account?"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showLogoutDialog = false
                            viewModel.logout(context)

                            navController.navigate(
                                AppRoutes.SignIn.route
                            ) {
                                popUpTo(navController.graph.id) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                        }
                    ) {
                        Text(
                            text = "Logout",
                            color = logoutColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showLogoutDialog = false
                        }
                    ) {
                        Text("Cancel")
                    }
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = colors.surface
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "FinTrack • Manage your money better",
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            fontSize = 12.sp,
            color = colors.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun ProfileOption(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconColor: Color,
    isLogout: Boolean = false,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(iconColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(23.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLogout) {
                        iconColor
                    } else {
                        colors.onSurface
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            }

            Icon(
                imageVector = Icons.Default.ArrowForwardIos,
                contentDescription = "Open $title",
                tint = if (isLogout) {
                    iconColor
                } else {
                    colors.onSurfaceVariant
                },
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
