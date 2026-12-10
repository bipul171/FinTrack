package com.bipul.fintrack.screens.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.bipul.fintrack.ui.theme.incomeColor
import com.bipul.fintrack.ui.theme.incomeContainer
import com.bipul.fintrack.ui.theme.expenseColor
import com.bipul.fintrack.ui.theme.expenseContainer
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.navigation.AppRoutes
import com.bipul.fintrack.screens.auth.UserViewModel
import com.bipul.fintrack.screens.category.CategoryViewModel
import com.bipul.fintrack.screens.transaction.TransactionViewModel
import java.io.File
import java.util.Calendar

@Composable
fun HomeScreen(
    navController: NavHostController,
    viewModel: TransactionViewModel = hiltViewModel(),
    homeViewModel: HomeViewModel = hiltViewModel(),
    userViewModel: UserViewModel = hiltViewModel()
) {

    val userName by homeViewModel.userName.collectAsState(
        initial = "User"
    )

    var showIncomeDialog by remember {
        mutableStateOf(false)
    }

    var showExpenseDialog by remember {
        mutableStateOf(false)
    }

    val allTransactions by viewModel.transactions.collectAsState(
        initial = emptyList()
    )

    val financialSummary by viewModel.financialSummary.collectAsState()

    val categoryViewModel: CategoryViewModel = hiltViewModel()

    val categories by categoryViewModel.categories.collectAsState(
        initial = emptyList()
    )

    val currentUser by userViewModel.currentUser.collectAsState(initial = null)

    val totalBalance = financialSummary.lifetimeIncome - financialSummary.lifetimeExpense
    val monthlyIncome = financialSummary.monthlyIncome
    val monthlyExpense = financialSummary.monthlyExpense
    val totalTransactions = financialSummary.monthlyTransactionCount
    val incomeProgress = financialSummary.incomeProgress
    val expenseProgress = financialSummary.expenseProgress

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
                .padding(paddingValues = innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            item {
                HomeHeader(
                    userName = userName,
                    profileImagePath = currentUser?.profileImagePath,
                    onProfileClick = {
                        navController.navigate(AppRoutes.Profile.route)
                    }
                )
            }

            item {
                TotalBalanceCard(
                    balance = totalBalance
                )
            }

            item {
                IncomeExpenseSection(
                    income = monthlyIncome,
                    expense = monthlyExpense
                )
            }

            item {
                QuickActionsSection(
                    onIncomeClick = {
                        showIncomeDialog = true
                    },
                    onExpenseClick = {
                        showExpenseDialog = true
                    }
                )
            }

            item {
                FixedBillsHomeSection(navController = navController)
            }

            item {

                MonthlySummarySection(
                    totalIncome = monthlyIncome,
                    totalExpense = monthlyExpense,
                    totalTransactions = totalTransactions,
                    incomeProgress = incomeProgress,
                    expenseProgress = expenseProgress
                )

                Spacer(
                    modifier = Modifier.height(16.dp)
                )

                RecentTransactionsSection(
                    transactions = allTransactions,
                    categoryMap = categories.associateBy { it.categoryId }
                )
            }
        }
    }

    // Income Dialog
    if (showIncomeDialog) {
        AmountDialog(
            title = "Add Income",
            confirmText = "Add Income",
            onDismiss = {
                showIncomeDialog = false
            },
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

    // Expense Dialog
    if (showExpenseDialog) {
        ExpenseDialog(
            categories = categories,
            onDismiss = {
                showExpenseDialog = false
            },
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
    profileImagePath: String?,
    onProfileClick: () -> Unit
) {
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    val greeting = when (currentHour) {
        in 5..11 -> "Good Morning,"
        in 12..16 -> "Good Afternoon,"
        in 17..20 -> "Good Evening,"
        else -> "Good Night,"
    }

    val greetingColor = MaterialTheme.colorScheme.onSurfaceVariant
    val nameColor = MaterialTheme.colorScheme.onBackground
    val profileBackground = MaterialTheme.colorScheme.primaryContainer
    val profileIconColor = MaterialTheme.colorScheme.onPrimaryContainer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = greeting,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = greetingColor
            )

            Text(
                text = userName,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = nameColor
            )
        }

        // প্রোফাইল পিকচার পাসপোর্ট সাইজের মতো গোল (Circular Crop) দেখানোর জন্য ContentScale.Crop ব্যবহার করা হয়েছে
        IconButton(
            onClick = onProfileClick,
            modifier = Modifier
                .size(48.dp)
                .background(
                    color = profileBackground,
                    shape = CircleShape
                )
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape)
                .clip(CircleShape)
        ) {
            val imageFile = profileImagePath?.let { File(it) }

            if (imageFile != null && imageFile.exists()) {
                AsyncImage(
                    model = imageFile,
                    contentDescription = "Profile Picture",
                    contentScale = ContentScale.Crop, // পাসপোর্ট সাইজের মতো পারফেক্ট গোল ক্রপ
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Default Profile",
                    tint = profileIconColor
                )
            }
        }
    }
}

@Composable
fun AppBottomBar(
    navController: NavHostController,
    currentRoute: String?
) {
    val items = listOf(
        Triple(AppRoutes.Home.route, "Home", Icons.Default.Home),
        Triple(AppRoutes.Transaction.route, "Transaction", Icons.Default.ReceiptLong),
        Triple(AppRoutes.Analytics.route, "Analytics", Icons.Default.PieChart),
        Triple(AppRoutes.Budget.route, "Budget", Icons.Default.AccountBalanceWallet)
    )

    NavigationBar {
        items.forEach { (route, label, icon) ->
            NavigationBarItem(
                selected = currentRoute == route,
                onClick = {
                    if (currentRoute != route) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(imageVector = icon, contentDescription = label)
                },
                label = {
                    Text(text = label)
                }
            )
        }
    }
}

@Composable
fun TotalBalanceCard(
    balance: Double
) {
    val backgroundColor = MaterialTheme.colorScheme.primaryContainer
    val titleColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    val amountColor = MaterialTheme.colorScheme.onPrimaryContainer

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Total Balance",
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "৳ ${"%.2f".format(balance)}",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}

@Composable
fun IncomeExpenseSection(
    income: Double,
    expense: Double
) {
    val incomeBackground = MaterialTheme.colorScheme.incomeContainer
    val incomeColor = MaterialTheme.colorScheme.incomeColor
    val expenseBackground = MaterialTheme.colorScheme.expenseContainer
    val expenseColor = MaterialTheme.colorScheme.expenseColor

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = incomeBackground)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Income",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = incomeColor
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "৳ ${"%.2f".format(income)}",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = incomeColor
                )
            }
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = expenseBackground)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Expense",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = expenseColor
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "৳ ${"%.2f".format(expense)}",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = expenseColor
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
    val incomeBackground = MaterialTheme.colorScheme.incomeContainer
    val incomeContent = MaterialTheme.colorScheme.incomeColor
    val expenseBackground = MaterialTheme.colorScheme.expenseContainer
    val expenseContent = MaterialTheme.colorScheme.expenseColor

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Quick Actions",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onIncomeClick,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = incomeBackground,
                    contentColor = incomeContent
                )
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Income")
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Income", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onExpenseClick,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = expenseBackground,
                    contentColor = expenseContent
                )
            ) {
                Icon(imageVector = Icons.Default.Remove, contentDescription = "Add Expense")
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Expense", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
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

@Composable
fun RecentTransactionsSection(
    transactions: List<TransactionEntity>,
    categoryMap: Map<Long, CategoryEntity>
) {
    val recentTransactions = transactions
        .sortedByDescending { it.date }
        .take(5)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Recent Transactions",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
        ) {
            if (recentTransactions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No transactions yet.",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    recentTransactions.forEach { transaction ->
                        TransactionItem(
                            transaction = transaction,
                            category = transaction.categoryId?.let { categoryMap[it] }
                        )

                        if (transaction != recentTransactions.last()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp)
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
    val accentColor = if (isIncome) MaterialTheme.colorScheme.incomeColor else MaterialTheme.colorScheme.expenseColor
    val iconBackground = if (isIncome) MaterialTheme.colorScheme.incomeContainer else MaterialTheme.colorScheme.expenseContainer
    val icon = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(color = iconBackground, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.note.ifBlank { transaction.transactionType },
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = category?.name ?: "Uncategorized",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
fun MonthlySummarySection(
    totalIncome: Double,
    totalExpense: Double,
    totalTransactions: Int,
    incomeProgress: Float,
    expenseProgress: Float
) {
    val incomeColor = MaterialTheme.colorScheme.incomeColor
    val expenseColor = MaterialTheme.colorScheme.expenseColor
    val progressBackground = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Monthly Summary",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Income",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = incomeColor
                    )
                    Text(
                        text = "৳ ${"%.2f".format(totalIncome)}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = incomeColor
                    )
                }

                LinearProgressIndicator(
                    progress = { incomeProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = incomeColor,
                    trackColor = progressBackground
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Expense",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = expenseColor
                    )
                    Text(
                        text = "৳ ${"%.2f".format(totalExpense)}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = expenseColor
                    )
                }

                LinearProgressIndicator(
                    progress = { expenseProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = expenseColor,
                    trackColor = progressBackground
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transactions",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = totalTransactions.toString(),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun FixedBillsHomeSection(
    navController: NavHostController,
    recurringViewModel: com.bipul.fintrack.screens.recurring.RecurringBillViewModel = hiltViewModel()
) {
    val bills by recurringViewModel.recurringBills.collectAsState(initial = emptyList())
    val summary by recurringViewModel.summary.collectAsState()
    val colors = MaterialTheme.colorScheme

    val activeBills = bills.filter { it.isActive && !it.isDeleted }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Fixed Bills",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            if (activeBills.isNotEmpty()) {
                Text(
                    text = "View All",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { navController.navigate(AppRoutes.RecurringBills.route) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = colors.surfaceVariant.copy(alpha = 0.45f)
            )
        ) {
            if (activeBills.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No fixed bills yet",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { navController.navigate(AppRoutes.RecurringBills.route) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Text(
                            text = "+ Set Up Fixed Bills",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Monthly Checklist (${summary.paidCount}/${summary.paidCount + summary.unpaidCount} Paid)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "৳ ${"%.2f".format(summary.totalAmount)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    activeBills.take(3).forEach { bill ->
                        val isPaid = bill.lastPaidMonth == summary.currentMonthKey
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = isPaid,
                                onCheckedChange = { checked ->
                                    recurringViewModel.onToggleBillPaid(bill, checked)
                                },
                                modifier = Modifier.size(24.dp)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bill.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isPaid) colors.onSurface.copy(alpha = 0.6f) else colors.onSurface,
                                    textDecoration = if (isPaid) androidx.compose.ui.text.style.TextDecoration.LineThrough else androidx.compose.ui.text.style.TextDecoration.None
                                )
                                Text(
                                    text = "Due: Day ${bill.dueDayOfMonth} • ${bill.categoryName}",
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "৳ ${"%.2f".format(bill.amount)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isPaid) colors.primary else colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}