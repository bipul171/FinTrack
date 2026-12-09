package com.bipul.fintrack.screens.budget

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.bipul.fintrack.navigation.AppBottomBar
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.bipul.fintrack.data.local.entity.BudgetEntity
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.navigation.AppRoutes
import com.bipul.fintrack.screens.category.CategoryViewModel
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale


@Composable
fun BudgetScreen(
    navController: NavHostController
) {

    val budgetViewModel: BudgetViewModel = hiltViewModel()
    val categoryViewModel: CategoryViewModel = hiltViewModel()

    // Selected month is managed by BudgetViewModel.
    val selectedMonth by budgetViewModel.selectedMonth.collectAsState()
    var showCustomMonthDialog by remember { mutableStateOf(false) }

    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    }
    val currentYearMonth = remember { YearMonth.now() }
    val selectedYearMonth = remember(selectedMonth) {
        runCatching { YearMonth.parse(selectedMonth, monthFormatter) }
            .getOrDefault(currentYearMonth)
    }
    var customMonth by remember(selectedMonth) {
        mutableStateOf(selectedYearMonth.monthValue)
    }
    var customYear by remember(selectedMonth) {
        mutableStateOf(selectedYearMonth.year)
    }

    val monthNames = remember {
        (1..12).map { month ->
            YearMonth.of(2000, month).format(
                DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
            )
        }
    }
    val availableYears = remember(currentYearMonth) {
        (2000..currentYearMonth.year).reversed().toList()
    }

    val budgets by budgetViewModel.budgets.collectAsState(
        initial = emptyList()
    )

    val categories by categoryViewModel.categories.collectAsState(
        initial = emptyList()
    )

    var budgetToDelete by remember {
        mutableStateOf<BudgetEntity?>(null)
    }

    var budgetToEdit by remember {
        mutableStateOf<BudgetEntity?>(null)
    }

    val categoryExpenses by budgetViewModel.categoryExpenses
        .collectAsState()

    val categoryMap = categories.associateBy {
        it.categoryId
    }

    val categoryNames = categories.associate {
        it.categoryId to it.name
    }

    val totalBudget = budgets.sumOf {
        it.amount
    }

    val totalSpent = categoryExpenses.values.sum()

    val remaining = totalBudget - totalSpent

    val overallProgress =
        if (totalBudget > 0) {
            (totalSpent / totalBudget)
                .coerceIn(0.0, 1.0)
                .toFloat()
        } else {
            0f
        }

    Scaffold(
        bottomBar = {
            AppBottomBar(
                navController = navController,
                currentRoute = AppRoutes.Budget.route
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    MaterialTheme.colorScheme.background
                )
                .padding(innerPadding)
                .padding(
                    horizontal = 18.dp,
                    vertical = 18.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

        // ==========================================
        // HEADER
        // ==========================================

        item {

            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(top = 8.dp)
            ) {

                Text(
                    text = "Budget",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(
                    modifier = Modifier.height(4.dp)
                )

                Text(
                    text = "Track your spending and stay within your limits.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ==========================================
        // MONTH SELECTOR
        // ==========================================

        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Budget Period",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(10.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    val previous = selectedYearMonth.minusMonths(1)
                                    budgetViewModel.selectMonth(previous.format(monthFormatter))
                                }
                            ) {
                                Text("‹ Previous")
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = selectedMonth,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Selected budget month",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            TextButton(
                                onClick = {
                                    val next = selectedYearMonth.plusMonths(1)
                                    if (!next.isAfter(currentYearMonth)) {
                                        budgetViewModel.selectMonth(next.format(monthFormatter))
                                    }
                                },
                                enabled = selectedYearMonth.isBefore(currentYearMonth)
                            ) {
                                Text("Next ›")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedYearMonth == currentYearMonth,
                                onClick = {
                                    budgetViewModel.selectMonth(
                                        currentYearMonth.format(monthFormatter)
                                    )
                                },
                                label = { Text("This Month") }
                            )

                            FilterChip(
                                selected = selectedYearMonth == currentYearMonth.minusMonths(1),
                                onClick = {
                                    budgetViewModel.selectMonth(
                                        currentYearMonth.minusMonths(1).format(monthFormatter)
                                    )
                                },
                                label = { Text("Last Month") }
                            )

                            FilterChip(
                                selected = false,
                                onClick = {
                                    customMonth = selectedYearMonth.monthValue
                                    customYear = selectedYearMonth.year
                                    showCustomMonthDialog = true
                                },
                                label = { Text("Custom") }
                            )
                        }
                    }
                }
            }
        }

        // ==========================================
        // SUMMARY CARD
        // ==========================================

        item {

            BudgetSummaryCard(
                totalBudget = totalBudget,
                totalSpent = totalSpent,
                remaining = remaining
            )
        }

        // ==========================================
        // OVERVIEW
        // ==========================================

        item {

            BudgetOverviewSection(
                totalBudget = totalBudget,
                totalSpent = totalSpent,
                progress = overallProgress
            )
        }

        // ==========================================
        // BUDGET ALERTS
        // ==========================================

        item {
            BudgetAlertsSection(
                budgets = budgets,
                categoryMap = categoryMap,
                categoryExpenses = categoryExpenses
            )
        }

        // ==========================================
        // SPENDING INSIGHTS
        // ==========================================

        item {
            SpendingInsightsSection(
                budgets = budgets,
                categoryMap = categoryMap,
                categoryExpenses = categoryExpenses,
                totalBudget = totalBudget,
                totalSpent = totalSpent
            )
        }

        // ==========================================
        // CATEGORY BUDGETS
        // ==========================================

        item {

            CategoryBudgetSection(
                budgets = budgets,
                categoryMap = categoryMap,
                categoryExpenses = categoryExpenses,
                onEdit = { budget ->
                    budgetToEdit = budget
                },
                onDelete = { budget ->
                    budgetViewModel.deleteBudget(budget)
                }
            )
        }

        // ==========================================
        // ADD BUDGET
        // ==========================================

        item {

            Button(
                onClick = {
                    navController.navigate(
                        AppRoutes.AddBudget.route
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {

                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Budget",
                    modifier = Modifier.size(21.dp)
                )

                Spacer(
                    modifier = Modifier.size(8.dp)
                )

                Text(
                    text = "Add Budget",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(
                modifier = Modifier.height(8.dp)
            )
        }
    }
    }

    // Custom month and year picker
    if (showCustomMonthDialog) {
        var monthMenuExpanded by remember { mutableStateOf(false) }
        var yearMenuExpanded by remember { mutableStateOf(false) }
        val chosenMonth = YearMonth.of(customYear, customMonth)
        val isFutureMonth = chosenMonth.isAfter(currentYearMonth)

        AlertDialog(
            onDismissRequest = { showCustomMonthDialog = false },
            title = { Text("Choose Budget Month") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { monthMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(monthNames[customMonth - 1])
                        }
                        DropdownMenu(
                            expanded = monthMenuExpanded,
                            onDismissRequest = { monthMenuExpanded = false }
                        ) {
                            monthNames.forEachIndexed { index, name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        customMonth = index + 1
                                        monthMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { yearMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(customYear.toString())
                        }
                        DropdownMenu(
                            expanded = yearMenuExpanded,
                            onDismissRequest = { yearMenuExpanded = false }
                        ) {
                            availableYears.forEach { year ->
                                DropdownMenuItem(
                                    text = { Text(year.toString()) },
                                    onClick = {
                                        customYear = year
                                        yearMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (isFutureMonth) {
                        Text(
                            text = "Future months are not available.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!isFutureMonth) {
                            budgetViewModel.selectMonth(chosenMonth.format(monthFormatter))
                            showCustomMonthDialog = false
                        }
                    },
                    enabled = !isFutureMonth
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomMonthDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Edit budget dialog
    budgetToEdit?.let { budget ->
        var editAmountText by remember {
            mutableStateOf(budget.amount.toString())
        }
        val categoryName = categoryMap[budget.categoryId]?.name ?: "Category"

        AlertDialog(
            onDismissRequest = {
                budgetToEdit = null
            },
            title = {
                Text(text = "Edit Budget for $categoryName")
            },
            text = {
                Column {
                    Text(text = "Enter new budget amount:")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editAmountText,
                        onValueChange = { editAmountText = it },
                        label = { Text("Amount") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newAmount = editAmountText.toDoubleOrNull()
                        if (newAmount != null && newAmount >= 0) {
                            budgetViewModel.updateBudget(budget.copy(amount = newAmount))
                            budgetToEdit = null
                        }
                    }
                ) {
                    Text(text = "Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        budgetToEdit = null
                    }
                ) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}


// ==================================================
// BUDGET SUMMARY CARD
// ==================================================

@Composable
fun BudgetSummaryCard(
    totalBudget: Double,
    totalSpent: Double,
    remaining: Double
) {

    val colorScheme = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = "Monthly Budget",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onPrimaryContainer
                    )

                    Spacer(
                        modifier = Modifier.height(5.dp)
                    )

                    Text(
                        text = "৳ ${"%.2f".format(totalBudget)}",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer
                    )
                }

                Row(
                    modifier = Modifier
                        .size(50.dp)
                        .background(
                            color = colorScheme.primary.copy(
                                alpha = 0.15f
                            ),
                            shape = CircleShape
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = "Budget",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(20.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                SummaryAmount(
                    label = "Spent",
                    amount = "৳ ${"%.2f".format(totalSpent)}",
                    color = colorScheme.error
                )

                SummaryAmount(
                    label = "Remaining",
                    amount = if (remaining < 0) {
                        "-৳ ${"%.2f".format(
                            kotlin.math.abs(remaining)
                        )}"
                    } else {
                        "৳ ${"%.2f".format(remaining)}"
                    },
                    color = if (remaining < 0) {
                        colorScheme.error
                    } else {
                        colorScheme.primary
                    },
                    alignEnd = true
                )
            }
        }
    }
}


// ==================================================
// SUMMARY AMOUNT
// ==================================================

@Composable
private fun SummaryAmount(
    label: String,
    amount: String,
    color: androidx.compose.ui.graphics.Color,
    alignEnd: Boolean = false
) {

    Column(
        horizontalAlignment = if (alignEnd) {
            Alignment.End
        } else {
            Alignment.Start
        }
    ) {

        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )

        Spacer(
            modifier = Modifier.height(4.dp)
        )

        Text(
            text = amount,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}


// ==================================================
// BUDGET OVERVIEW
// ==================================================

@Composable
fun BudgetOverviewSection(
    totalBudget: Double,
    totalSpent: Double,
    progress: Float
) {

    val colorScheme = MaterialTheme.colorScheme

    val percentage =
        if (totalBudget > 0) {
            ((totalSpent / totalBudget) * 100)
                .toInt()
        } else {
            0
        }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {

        Text(
            text = "Budget Overview",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onBackground
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 2.dp
            )
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Icon(
                            imageVector = Icons.Default.TrendingDown,
                            contentDescription = "Spending",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(
                            modifier = Modifier.size(8.dp)
                        )

                        Text(
                            text = "Monthly Spending",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "$percentage% Used",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (percentage >= 100) {
                            colorScheme.error
                        } else {
                            colorScheme.primary
                        }
                    )
                }

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                LinearProgressIndicator(
                    progress = {
                        progress.coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    color = if (percentage >= 100) {
                        colorScheme.error
                    } else {
                        colorScheme.primary
                    },
                    trackColor = colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                Text(
                    text = "৳ ${"%.2f".format(totalSpent)} of ৳ ${"%.2f".format(totalBudget)} spent",
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


// ==================================================
// CATEGORY BUDGET SECTION
// ==================================================

@Composable
fun CategoryBudgetSection(
    budgets: List<BudgetEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    categoryExpenses: Map<Long, Double>,
    onEdit: (BudgetEntity) -> Unit,
    onDelete: (BudgetEntity) -> Unit
) {
    var budgetToDelete by remember {
        mutableStateOf<BudgetEntity?>(null)
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Category Budgets",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (budgets.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = "No budgets",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(38.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "No budgets added yet.",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Create a budget to start tracking your spending.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            budgets.forEach { budget ->
                val categoryName =
                    categoryMap[budget.categoryId]?.name
                        ?: "Unknown Category"

                val spentAmount =
                    categoryExpenses[budget.categoryId] ?: 0.0

                // Keep the actual percentage above 100% when exceeded.
                val progress =
                    if (budget.amount > 0) {
                        (spentAmount / budget.amount).toFloat()
                    } else {
                        0f
                    }

                val exceededAmount =
                    if (spentAmount > budget.amount) {
                        spentAmount - budget.amount
                    } else {
                        0.0
                    }

                BudgetCategoryItem(
                    categoryName = categoryName,
                    spentAmount = "৳ ${"%.2f".format(spentAmount)}",
                    budgetAmount = "৳ ${"%.2f".format(budget.amount)}",
                    progress = progress,
                    exceededAmount = exceededAmount,
                    onEdit = {
                        onEdit(budget)
                    },
                    onDelete = {
                        budgetToDelete = budget
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Delete confirmation dialog
    budgetToDelete?.let { budget ->
        AlertDialog(
            onDismissRequest = {
                budgetToDelete = null
            },
            title = {
                Text(text = "Delete Budget?")
            },
            text = {
                Text(
                    text = "Are you sure you want to delete this budget? " +
                            "This action cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(budget)
                        budgetToDelete = null
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        budgetToDelete = null
                    }
                ) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}


// ==================================================
// CATEGORY BUDGET ITEM
// ==================================================

@Composable
fun BudgetCategoryItem(
    categoryName: String,
    spentAmount: String,
    budgetAmount: String,
    progress: Float,
    exceededAmount: Double,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {

    val colorScheme = MaterialTheme.colorScheme

    val isExceeded =
        exceededAmount > 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(17.dp)
        ) {

            // --------------------------------------
            // CATEGORY + AMOUNT
            // --------------------------------------

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Row(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = if (isExceeded) {
                                    colorScheme.error
                                        .copy(alpha = 0.12f)
                                } else {
                                    colorScheme.primary
                                        .copy(alpha = 0.12f)
                                },
                                shape = CircleShape
                            ),
                        horizontalArrangement =
                            Arrangement.Center,
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {

                        Icon(
                            imageVector =
                                if (isExceeded) {
                                    Icons.Default.Warning
                                } else {
                                    Icons.Default.AccountBalanceWallet
                                },
                            contentDescription =
                                "Category Budget",
                            tint =
                                if (isExceeded) {
                                    colorScheme.error
                                } else {
                                    colorScheme.primary
                                },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(
                        modifier = Modifier.size(10.dp)
                    )

                    Column {

                        Text(
                            text = categoryName,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface
                        )

                        Spacer(
                            modifier = Modifier.height(2.dp)
                        )

                        Text(
                            text = "$spentAmount spent",
                            fontSize = 13.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = budgetAmount,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
            }

            Spacer(
                modifier = Modifier.height(14.dp)
            )

            // --------------------------------------
            // PROGRESS
            // --------------------------------------

            LinearProgressIndicator(
                progress = {
                    progress.coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = if (isExceeded) {
                    colorScheme.error
                } else {
                    colorScheme.primary
                },
                trackColor = colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            val percentage = (progress * 100).toInt()

            Text(
                text = "$percentage% used",
                fontSize = 12.sp,
                color = if (isExceeded) {
                    colorScheme.error
                } else {
                    colorScheme.onSurfaceVariant
                }
            )

            // --------------------------------------
            // EXCEEDED WARNING
            // --------------------------------------

            if (isExceeded) {

                Spacer(
                    modifier = Modifier.height(10.dp)
                )

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector =
                            Icons.Default.Warning,
                        contentDescription =
                            "Budget exceeded",
                        tint =
                            colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(
                        modifier = Modifier.size(6.dp)
                    )

                    Text(
                        text =
                            "Budget exceeded by ৳ ${"%.2f".format(exceededAmount)}",
                        color =
                            colorScheme.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(14.dp)
            )
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Budget",
                    modifier = Modifier.size(18.dp)
                )

                Spacer(modifier = Modifier.width(7.dp))

                Text(
                    text = "Edit Budget",
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // --------------------------------------
            // DELETE BUTTON
            // --------------------------------------

            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colorScheme.error
                )
            ) {

                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Budget",
                    modifier = Modifier.size(18.dp)
                )

                Spacer(
                    modifier = Modifier.size(7.dp)
                )

                Text(
                    text = "Delete Budget",
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// ==================================================
// BUDGET ALERTS
// ==================================================

@Composable
private fun BudgetAlertsSection(
    budgets: List<BudgetEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    categoryExpenses: Map<Long, Double>
) {
    val colorScheme = MaterialTheme.colorScheme
    val alerts = budgets.mapNotNull { budget ->
        if (budget.amount <= 0.0) return@mapNotNull null
        val spent = categoryExpenses[budget.categoryId] ?: 0.0
        val ratio = spent / budget.amount
        if (ratio >= 0.8) {
            Triple(
                categoryMap[budget.categoryId]?.name ?: "Unknown Category",
                ratio,
                (spent - budget.amount).coerceAtLeast(0.0)
            )
        } else null
    }

    if (alerts.isNotEmpty()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Budget Alerts",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            alerts.forEach { (name, ratio, exceeded) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (exceeded > 0)
                            colorScheme.errorContainer else colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Budget alert",
                            tint = if (exceeded > 0) colorScheme.error else colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (exceeded > 0) "$name budget exceeded" else "$name budget almost used",
                                fontWeight = FontWeight.SemiBold,
                                color = if (exceeded > 0) colorScheme.onErrorContainer else colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = if (exceeded > 0)
                                    "Over by ৳ ${"%.2f".format(exceeded)}"
                                else "${(ratio * 100).toInt()}% of this budget used",
                                fontSize = 13.sp,
                                color = if (exceeded > 0) colorScheme.onErrorContainer else colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

// ==================================================
// SPENDING INSIGHTS
// ==================================================

@Composable
private fun SpendingInsightsSection(
    budgets: List<BudgetEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    categoryExpenses: Map<Long, Double>,
    totalBudget: Double,
    totalSpent: Double
) {
    val colorScheme = MaterialTheme.colorScheme
    val topSpending = categoryExpenses.maxByOrNull { it.value }
    val utilization = if (totalBudget > 0.0) totalSpent / totalBudget * 100.0 else 0.0
    val remaining = totalBudget - totalSpent

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Spending Insights",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = when {
                        totalBudget <= 0.0 -> "Add a budget to receive spending insights."
                        utilization >= 100.0 -> "You have used your entire monthly budget."
                        utilization >= 80.0 -> "You are close to your monthly budget limit."
                        else -> "Your spending is currently within your budget."
                    },
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface
                )
                if (totalBudget > 0.0) {
                    Text(
                        text = "Overall budget used: ${"%.1f".format(utilization)}%",
                        fontSize = 13.sp,
                        color = if (utilization >= 100.0) colorScheme.error else colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (remaining >= 0.0)
                            "Remaining amount: ৳ ${"%.2f".format(remaining)}"
                        else "Overspending: ৳ ${"%.2f".format(kotlin.math.abs(remaining))}",
                        fontSize = 13.sp,
                        color = if (remaining < 0.0) colorScheme.error else colorScheme.primary
                    )
                }
                if (topSpending != null) {
                    val topName = categoryMap[topSpending.key]?.name ?: "Unknown Category"
                    Text(
                        text = "Highest spending: $topName (৳ ${"%.2f".format(topSpending.value)})",
                        fontSize = 13.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Budgets tracked: ${budgets.size}",
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
