package com.bipul.fintrack.navigation

sealed class AppRoutes(val route: String) {

    object SplashScreen : AppRoutes("splash_screen")
    object WelcomeOne : AppRoutes("welcome_one")
    object WelcomeTwo : AppRoutes("welcome_two")
    object WelcomeThree : AppRoutes("welcome_three")

    object SignUp : AppRoutes("sign_up")

    object SignIn : AppRoutes("sign_in")

    object Home : AppRoutes("home")

    object Profile : AppRoutes("profile")

    object EditProfile : AppRoutes("edit_profile")

    object Transaction : AppRoutes(route = "Transaction")

    object Analytics : AppRoutes(route = "Analytics")

    object Budget : AppRoutes(route = "Budget")

    object AddTransaction : AppRoutes(route = "add_transaction?type={type}") {
        fun createRoute(type: String = "Expense"): String {
            val normalizedType = if (type.equals("Income", ignoreCase = true)) "Income" else "Expense"
            return "add_transaction?type=$normalizedType"
        }
    }

    object AddBudget : AppRoutes(route = "add_budget")

    data object ForgotPassword : AppRoutes(route = "forgot_password")

    object Settings : AppRoutes("settings")

    object RecurringBills : AppRoutes("recurring_bills")

    object Categories : AppRoutes("categories")

    object BiometricLock : AppRoutes("biometric_lock")
    object ChangePassword : AppRoutes("change_password")
}
