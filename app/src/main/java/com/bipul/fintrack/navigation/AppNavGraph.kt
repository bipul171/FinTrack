package com.bipul.fintrack.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.bipul.fintrack.data.local.preferences.BiometricPreferences
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.screens.analytics.AnalyticsScreen
import com.bipul.fintrack.screens.auth.BiometricLockScreen
import com.bipul.fintrack.screens.auth.ForgotPasswordScreen
import com.bipul.fintrack.screens.auth.SignInScreen
import com.bipul.fintrack.screens.auth.SignUpScreen
import com.bipul.fintrack.screens.budget.AddBudgetScreen
import com.bipul.fintrack.screens.budget.BudgetScreen
import com.bipul.fintrack.screens.home.HomeScreen
import com.bipul.fintrack.screens.profile.ChangePasswordScreen
import com.bipul.fintrack.screens.profile.EditProfileScreen
import com.bipul.fintrack.screens.profile.ProfileScreen
import com.bipul.fintrack.screens.recurring.RecurringBillsScreen
import com.bipul.fintrack.screens.settings.SettingsScreen
import com.bipul.fintrack.screens.splash.SplashScreen
import com.bipul.fintrack.screens.transaction.AddTransactionScreen
import com.bipul.fintrack.screens.transaction.TransactionScreen
import com.bipul.fintrack.screens.welcome.WelcomeScreenOne
import com.bipul.fintrack.screens.welcome.WelcomeScreenThree
import com.bipul.fintrack.screens.welcome.WelcomeScreenTwo

@Composable
fun WelcomeNavGraph(
    navController: NavHostController,
    sessionManager: SessionManager,
    biometricPreferences: BiometricPreferences,
    activity: FragmentActivity
) {
    val currentUserId = sessionManager.getUserId()

    val biometricEnabled by remember(currentUserId) {
        biometricPreferences.isBiometricEnabled(currentUserId)
    }.collectAsState(initial = false)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomBarRoutes = remember {
        setOf(
            AppRoutes.Home.route,
            AppRoutes.Transaction.route,
            AppRoutes.Budget.route,
            AppRoutes.Profile.route
        )
    }

    val showBottomBar = currentRoute in bottomBarRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                AppBottomBar(
                    navController = navController,
                    currentRoute = currentRoute
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppRoutes.SplashScreen.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppRoutes.SplashScreen.route) {
                SplashScreen {
                    val destination = if (sessionManager.isRememberMeEnabled()) {
                        if (biometricEnabled) {
                            AppRoutes.BiometricLock.route
                        } else {
                            AppRoutes.Home.route
                        }
                    } else {
                        AppRoutes.WelcomeOne.route
                    }

                    navController.navigate(destination) {
                        popUpTo(AppRoutes.SplashScreen.route) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            }

            composable(AppRoutes.BiometricLock.route) {
                BiometricLockScreen(
                    activity = activity,
                    onAuthenticated = {
                        navController.navigate(AppRoutes.Home.route) {
                            popUpTo(AppRoutes.BiometricLock.route) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    },
                    onAuthenticationError = {
                        // Keep the user on the lock screen.
                    }
                )
            }

            composable(AppRoutes.WelcomeOne.route) {
                WelcomeScreenOne(navController)
            }

            composable(AppRoutes.WelcomeTwo.route) {
                WelcomeScreenTwo(navController)
            }

            composable(AppRoutes.WelcomeThree.route) {
                WelcomeScreenThree(navController)
            }

            composable(AppRoutes.SignUp.route) {
                SignUpScreen(navController)
            }

            composable(AppRoutes.SignIn.route) {
                SignInScreen(navController)
            }

            composable(AppRoutes.Home.route) {
                HomeScreen(navController)
            }

            composable(AppRoutes.Profile.route) {
                ProfileScreen(
                    navController = navController,
                    sessionManager = sessionManager
                )
            }

            composable(AppRoutes.Transaction.route) {
                TransactionScreen(navController)
            }

            composable(AppRoutes.Analytics.route) {
                AnalyticsScreen(navController = navController)
            }

            composable(AppRoutes.Budget.route) {
                BudgetScreen(navController = navController)
            }

            composable(AppRoutes.ChangePassword.route) {
                ChangePasswordScreen(navController = navController)
            }

            composable(AppRoutes.AddBudget.route) {
                AddBudgetScreen(navController = navController)
            }

            composable(AppRoutes.ForgotPassword.route) {
                ForgotPasswordScreen(
                    onBackClick = {
                        navController.popBackStack()
                    },
                    onPasswordChanged = {
                        navController.navigate(AppRoutes.SignIn.route) {
                            popUpTo(AppRoutes.ForgotPassword.route) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(
                route = AppRoutes.AddTransaction.route,
                arguments = listOf(
                    navArgument("type") {
                        type = NavType.StringType
                        defaultValue = "Expense"
                    }
                )
            ) { backStackEntry ->
                val initialType = backStackEntry.arguments?.getString("type") ?: "Expense"
                AddTransactionScreen(
                    navHostController = navController,
                    initialType = initialType
                )
            }

            composable(AppRoutes.EditProfile.route) {
                EditProfileScreen(
                    navController = navController
                )
            }

            composable(AppRoutes.Settings.route) {
                SettingsScreen(
                    navController = navController
                )
            }

            composable(AppRoutes.RecurringBills.route) {
                RecurringBillsScreen(
                    navController = navController
                )
            }

            composable(AppRoutes.Categories.route) {
                com.bipul.fintrack.screens.category.CategoryScreen(
                    navController = navController
                )
            }
        }
    }
}
