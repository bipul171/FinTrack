package com.bipul.fintrack.screens.home

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.bipul.fintrack.navigation.AppBottomBar
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.navigation.AppRoutes
import com.bipul.fintrack.screens.category.CategoryViewModel
import com.bipul.fintrack.screens.transaction.TransactionViewModel
import com.bipul.fintrack.ui.theme.expenseColor
import com.bipul.fintrack.ui.theme.expenseContainer
import com.bipul.fintrack.ui.theme.incomeColor
import com.bipul.fintrack.ui.theme.incomeContainer
import java.util.Calendar

@Composable
fun HomeScreen(
    navController: NavHostController,
    viewModel: TransactionViewModel = hiltViewModel(),
    homeViewModel: HomeViewModel = hiltViewModel()
) {
    val userName by homeViewModel.userName.collectAsState(initial = "User")

    var showIncomeDialog by remember { mutableStateOf(false) }
    var showExpenseDialog by remember { mutableStateOf(false) }

    val allTransactions by viewModel.transactions.collectAsState(initial = emptyList())
    val financialSummary by viewModel.financialSummary.collectAsState()

    val categoryViewModel: CategoryViewModel = hiltViewModel()
    val categories by categoryViewModel.categories.collectAsState(initial = emptyList())

    val totalBalance = financialSummary.lifetimeIncome - financialSummary.lifetimeExpense
    val monthlyIncome = financialSummary.monthlyIncome
    val monthlyExpense = financialSummary.monthlyExpense

    val context = LocalContext.current

    Scaffold(
        bottomBar = {
            AppBottomBar(
                navController = navController,
                currentRoute = AppRoutes.Home.route
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // 1. Header: Greeting with user name and notification icon on the right
            item {
                HomeHeader(
                    userName = userName,
                    onNotificationClick = {
                        navController.navigate(AppRoutes.Settings.route)
                    }
                )
            }

            // 2. Total Balance: Display existing lifetime total balance
            item {
                TotalBalanceCard(balance = totalBalance)
            }

            // 3. Income & Expense: Side-by-side current month income & expense
            item {
                IncomeExpenseSection(
                    income = monthlyIncome,
                    expense = monthlyExpense
                )
            }

            // 4. Quick Actions: Only Income and Expense
            item {
                QuickActionsSection(
                    onIncomeClick = { showIncomeDialog = true },
                    onExpenseClick = { showExpenseDialog = true }
                )
            }

            // 5. Financial Tools: 2x2 Grid (Fixed Bills, Analytics, Categorized, Reports & Exports)
            item {
                FinancialToolsSection(navController = navController)
            }

            // 6. Recent Transactions: Display only the latest 2-3 transactions
            item {
                RecentTransactionsSection(
                    transactions = allTransactions,
                    categoryMap = categories.associateBy { it.categoryId },
                    onViewAllClick = {
                        navController.navigate(AppRoutes.Transaction.route)
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Quick Income Dialog
    if (showIncomeDialog) {
        AmountDialog(
            title = "Add Income",
            confirmText = "Add Income",
            onDismiss = { showIncomeDialog = false },
            onConfirm = { amount ->
                viewModel.addTransaction(
                    amount = amount,
                    transactionType = "Income",
                    note = "Quick Income"
                )
                showIncomeDialog = false
                Toast.makeText(context, "Income added successfully", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Quick Expense Dialog
    if (showExpenseDialog) {
        ExpenseDialog(
            categories = categories,
            onDismiss = { showExpenseDialog = false },
            onConfirm = { amount, categoryId ->
                viewModel.addTransaction(
                    amount = amount,
                    transactionType = "Expense",
                    note = "Quick Expense",
                    categoryId = categoryId
                )
                showExpenseDialog = false
                Toast.makeText(context, "Expense added successfully", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun HomeHeader(
    userName: String,
    onNotificationClick: () -> Unit
) {
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (currentHour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Good night"
    }

    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = greeting,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant
            )
            Text(
                text = userName,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
        }

        IconButton(
            onClick = onNotificationClick,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = "Notifications & Settings",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun TotalBalanceCard(
    balance: Double
) {
    val colors = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 26.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Total Balance",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onPrimaryContainer.copy(alpha = 0.85f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "৳ ${"%.2f".format(balance)}",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimaryContainer
            )
        }
    }
}

@Composable
fun IncomeExpenseSection(
    income: Double,
    expense: Double
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.incomeContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Income",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.incomeColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "৳ ${"%.2f".format(income)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.incomeColor
                )
            }
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.expenseContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Expense",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.expenseColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "৳ ${"%.2f".format(expense)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.expenseColor
                )
            }
        }
    }
}

@Composable
fun QuickActionsSection(
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Quick Actions",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onIncomeClick,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = colors.incomeContainer,
                    contentColor = colors.incomeColor
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Income",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Income", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onExpenseClick,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = colors.expenseContainer,
                    contentColor = colors.expenseColor
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Add Expense",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Expense", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun FinancialToolsSection(
    navController: NavHostController
) {
    val colors = MaterialTheme.colorScheme

    val tools = listOf(
        FinancialToolItem(
            title = "Fixed Bills",
            subtitle = "Recurring checklist",
            icon = Icons.Default.ReceiptLong,
            route = AppRoutes.RecurringBills.route
        ),
        FinancialToolItem(
            title = "Analytics",
            subtitle = "Spending insights",
            icon = Icons.Default.PieChart,
            route = AppRoutes.Analytics.route
        ),
        FinancialToolItem(
            title = "Categorized",
            subtitle = "Manage categories",
            icon = Icons.Default.Category,
            route = AppRoutes.Categories.route
        ),
        FinancialToolItem(
            title = "Reports & Exports",
            subtitle = "CSV, PDF & Backup",
            icon = Icons.Default.FileDownload,
            route = AppRoutes.Settings.route
        )
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Financial Tools",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinancialToolCard(
                    modifier = Modifier.weight(1f),
                    item = tools[0],
                    onClick = { navController.navigate(tools[0].route) }
                )
                FinancialToolCard(
                    modifier = Modifier.weight(1f),
                    item = tools[1],
                    onClick = { navController.navigate(tools[1].route) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FinancialToolCard(
                    modifier = Modifier.weight(1f),
                    item = tools[2],
                    onClick = { navController.navigate(tools[2].route) }
                )
                FinancialToolCard(
                    modifier = Modifier.weight(1f),
                    item = tools[3],
                    onClick = { navController.navigate(tools[3].route) }
                )
            }
        }
    }
}

private data class FinancialToolItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String
)

@Composable
private fun FinancialToolCard(
    modifier: Modifier = Modifier,
    item: FinancialToolItem,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = item.subtitle,
                fontSize = 11.sp,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RecentTransactionsSection(
    transactions: List<TransactionEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    onViewAllClick: () -> Unit
) {
    val recentTransactions = remember(transactions) {
        transactions
            .sortedByDescending { it.date }
            .take(3)
    }

    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Transactions",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            if (recentTransactions.isNotEmpty()) {
                Text(
                    text = "View All",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onViewAllClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = colors.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            if (recentTransactions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = colors.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No recent transactions",
                        fontSize = 14.sp,
                        color = colors.onSurfaceVariant
                    )
                }
            } else {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    recentTransactions.forEachIndexed { index, transaction ->
                        TransactionItem(
                            transaction = transaction,
                            category = transaction.categoryId?.let { categoryMap[it] }
                        )

                        if (index < recentTransactions.size - 1) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = colors.outline.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionItem(
    transaction: TransactionEntity,
    category: CategoryEntity?
) {
    val isIncome = transaction.transactionType.equals("Income", ignoreCase = true)
    val colors = MaterialTheme.colorScheme

    val accentColor = if (isIncome) colors.incomeColor else colors.expenseColor
    val iconBackground = if (isIncome) colors.incomeContainer else colors.expenseContainer
    val icon = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(color = iconBackground, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.note.ifBlank { transaction.transactionType },
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = category?.name ?: "Uncategorized",
                fontSize = 12.sp,
                color = colors.onSurfaceVariant
            )
        }

        Text(
            text = "${if (isIncome) "+" else "-"} ৳ ${"%.2f".format(transaction.amount)}",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
    }
}

@Composable
fun AmountDialog(
    title: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(text = "Amount") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount != null && amount > 0) {
                        onConfirm(amount)
                    }
                }
            ) {
                Text(text = confirmText)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Double, Long) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var categoryExpanded by remember { mutableStateOf(false) }

    val expenseCategories = categories.filter {
        it.type.equals("Expense", ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Add Expense") },
        text = {
            Column {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(text = "Amount") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(text = "Category") },
                        placeholder = { Text(text = "Select category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )

                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        expenseCategories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(text = category.name) },
                                onClick = {
                                    selectedCategory = category.name
                                    selectedCategoryId = category.categoryId
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount != null && amount > 0 && selectedCategoryId != null) {
                        onConfirm(amount, selectedCategoryId!!)
                    }
                }
            ) {
                Text(text = "Add Expense")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    )
}
