package com.bipul.fintrack.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

sealed class BottomNavDestination(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : BottomNavDestination(AppRoutes.Home.route, "Home", Icons.Default.Home)
    object Transaction : BottomNavDestination(AppRoutes.Transaction.route, "Transaction", Icons.Default.ReceiptLong)
    object Analytics : BottomNavDestination(AppRoutes.Analytics.route, "Analytics", Icons.Default.PieChart)
    object Budget : BottomNavDestination(AppRoutes.Budget.route, "Budget", Icons.Default.AccountBalanceWallet)
}

@Composable
fun AppBottomBar(
    navController: NavHostController,
    currentRoute: String?
) {
    val items = listOf(
        BottomNavDestination.Home,
        BottomNavDestination.Transaction,
        BottomNavDestination.Analytics,
        BottomNavDestination.Budget
    )

    NavigationBar {
        items.forEach { item ->
            val isSelected = currentRoute == item.route

            NavigationBarItem(
                selected = isSelected,
                onClick = {
                    if (!isSelected) {
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title
                    )
                },
                label = {
                    Text(text = item.title)
                }
            )
        }
    }
}