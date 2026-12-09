
package com.bipul.fintrack.screens.transaction

import androidx.compose.foundation.background
import com.bipul.fintrack.ui.theme.incomeColor
import com.bipul.fintrack.ui.theme.incomeContainer
import com.bipul.fintrack.ui.theme.expenseColor
import com.bipul.fintrack.ui.theme.expenseContainer
import com.bipul.fintrack.ui.theme.isDark
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import com.bipul.fintrack.navigation.AppBottomBar
import com.bipul.fintrack.navigation.AppRoutes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.bipul.fintrack.data.local.entity.CategoryEntity
import com.bipul.fintrack.data.local.entity.TransactionEntity
import com.bipul.fintrack.screens.category.CategoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionScreen(
    navHostController: NavHostController,
    viewModel: TransactionViewModel = hiltViewModel()
) {
    val isDark = isSystemInDarkTheme()

    val transactions by viewModel.filteredTransactions.collectAsState()

    val currentMonthTransactions by viewModel.currentMonthTransactions.collectAsState(
        initial = emptyList()
    )

    val categoryViewModel: CategoryViewModel = hiltViewModel()

    val categories by categoryViewModel.categories.collectAsState(
        initial = emptyList()
    )

    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedType by viewModel.transactionType.collectAsState()
    val selectedCategoryId by viewModel.categoryId.collectAsState()

    var transactionToDelete by remember {
        mutableStateOf<TransactionEntity?>(null)
    }

    val categoryMap = categories.associateBy {
        it.categoryId
    }

    Scaffold(
        bottomBar = {
            AppBottomBar(
                navController = navHostController,
                currentRoute = AppRoutes.Transaction.route
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

        item {
            Spacer(Modifier.height(8.dp))
            TransactionHeader()
        }

        item {
            Button(
                onClick = {
                    navHostController.navigate(
                        AppRoutes.AddTransaction.route
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(17.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Transaction"
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Add Transaction",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            TransactionSummaryCard(
                transactions = currentMonthTransactions
            )
        }

        item {
            TransactionFilterSection(
                searchQuery = searchQuery,
                selectedType = selectedType,
                selectedCategoryId = selectedCategoryId,
                categories = categories,
                onSearchChange = viewModel::updateSearchQuery,
                onTypeChange = viewModel::updateTransactionType,
                onCategoryChange = viewModel::updateCategoryFilter,
                onDateFilter = viewModel::updateDateFilter,
                onReset = viewModel::resetFilters
            )
        }

        item {
            TransactionList(
                transactions = transactions,
                categoryMap = categoryMap,
                onDelete = { transaction ->
                    transactionToDelete = transaction
                },
                isDark = isDark
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
        }
    }
}

    transactionToDelete?.let { transaction ->

        AlertDialog(
            onDismissRequest = {
                transactionToDelete = null
            },
            title = {
                Text("Delete Transaction?")
            },
            text = {
                Text(
                    "Are you sure you want to delete this transaction?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(transaction)
                        transactionToDelete = null
                    }
                ) {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        transactionToDelete = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFilterSection(
    searchQuery: String,
    selectedType: String,
    selectedCategoryId: Long?,
    categories: List<CategoryEntity>,
    onSearchChange: (String) -> Unit,
    onTypeChange: (String) -> Unit,
    onCategoryChange: (Long?) -> Unit,
    onDateFilter: (Long?, Long?) -> Unit,
    onReset: () -> Unit
) {
    var categoryMenuExpanded by remember {
        mutableStateOf(false)
    }

    var showDatePicker by remember {
        mutableStateOf(false)
    }

    val titleColor = MaterialTheme.colorScheme.onBackground

    val dateRangeState = rememberDateRangePickerState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text = "Search & Filters",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = titleColor
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Search by transaction note...")
            },
            singleLine = true
        )

        Text(
            text = "Transaction Type",
            fontWeight = FontWeight.SemiBold,
            color = titleColor
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Income", "Expense").forEach { type ->

                FilterChip(
                    selected = selectedType == type,
                    onClick = {
                        onTypeChange(type)
                    },
                    label = {
                        Text(type)
                    }
                )
            }
        }

        Text(
            text = "Category",
            fontWeight = FontWeight.SemiBold,
            color = titleColor
        )

        Box {
            OutlinedButton(
                onClick = {
                    categoryMenuExpanded = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                val selectedCategory = categories.find {
                    it.categoryId == selectedCategoryId
                }

                Text(
                    selectedCategory?.name ?: "All Categories"
                )
            }

            DropdownMenu(
                expanded = categoryMenuExpanded,
                onDismissRequest = {
                    categoryMenuExpanded = false
                }
            ) {
                DropdownMenuItem(
                    text = {
                        Text("All Categories")
                    },
                    onClick = {
                        onCategoryChange(null)
                        categoryMenuExpanded = false
                    }
                )

                categories.forEach { category ->
                    DropdownMenuItem(
                        text = {
                            Text(category.name)
                        },
                        onClick = {
                            onCategoryChange(category.categoryId)
                            categoryMenuExpanded = false
                        }
                    )
                }
            }
        }

        OutlinedButton(
            onClick = {
                showDatePicker = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Select Date Range")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onReset) {
                Text("Reset All Filters")
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start =
                            dateRangeState.selectedStartDateMillis

                        val end =
                            dateRangeState.selectedEndDateMillis

                        onDateFilter(
                            start,
                            end?.plus(86_400_000L)
                        )

                        showDatePicker = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDatePicker = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = dateRangeState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp),
                title = {
                    Text("Select transaction date range")
                }
            )
        }
    }
}

@Composable
fun TransactionHeader() {
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(top = 20.dp)
    ) {
        Text(
            text = "Transactions",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = "Track your income and expenses",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TransactionSummaryCard(
    transactions: List<TransactionEntity>
) {
    val totalIncome = transactions
        .filter {
            it.transactionType.equals("Income", ignoreCase = true)
        }
        .sumOf { it.amount }

    val totalExpense = transactions
        .filter {
            it.transactionType.equals("Expense", ignoreCase = true)
        }
        .sumOf { it.amount }

    val balance = totalIncome - totalExpense

    val incomeColor = MaterialTheme.colorScheme.incomeColor
    val expenseColor = MaterialTheme.colorScheme.expenseColor

    val balanceColor = if (balance >= 0) {
        incomeColor
    } else {
        expenseColor
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = "This Month",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryItem(
                    modifier = Modifier.weight(1f),
                    title = "Income",
                    amount = totalIncome,
                    color = incomeColor
                )

                SummaryItem(
                    modifier = Modifier.weight(1f),
                    title = "Expense",
                    amount = totalExpense,
                    color = expenseColor
                )
            }

            Spacer(Modifier.height(18.dp))

            HorizontalDivider()

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Balance",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "৳ %.2f".format(balance),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = balanceColor
                )
            }
        }
    }
}

@Composable
fun SummaryItem(
    modifier: Modifier,
    title: String,
    amount: Double,
    color: Color
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = color
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = "৳ %.2f".format(amount),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
fun TransactionList(
    transactions: List<TransactionEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    onDelete: (TransactionEntity) -> Unit,
    isDark: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Recent Transactions",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(12.dp))

        if (transactions.isEmpty()) {
            Text(
                text = "No transactions found",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            transactions.forEach { transaction ->

                TransactionCard(
                    transaction = transaction,
                    category = transaction.categoryId?.let {
                        categoryMap[it]
                    },
                    onDelete = {
                        onDelete(transaction)
                    },
                    isDark = isDark
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun TransactionCard(
    transaction: TransactionEntity,
    category: CategoryEntity?,
    onDelete: () -> Unit,
    isDark: Boolean
) {
    val isIncome = transaction.transactionType.equals(
        "Income",
        ignoreCase = true
    )

    val accentColor = if (isIncome) MaterialTheme.colorScheme.incomeColor else MaterialTheme.colorScheme.expenseColor
    val iconBackground = if (isIncome) MaterialTheme.colorScheme.incomeContainer else MaterialTheme.colorScheme.expenseContainer

    val icon = if (isIncome) {
        Icons.Default.ArrowDownward
    } else {
        Icons.Default.ArrowUpward
    }

    val dateText = remember(transaction.date) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(transaction.date))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(
                            color = iconBackground,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = transaction.note.ifBlank {
                            transaction.transactionType
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        text = category?.name ?: "Uncategorized",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${if (isIncome) "+" else "-"} ৳ ${
                        "%.2f".format(transaction.amount)
                    }",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = dateText,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isDark) {
                            Color(0xFFFCA5A5)
                        } else {
                            Color(0xFFDC2626)
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(Modifier.width(6.dp))

                    Text(
                        text = "Delete",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyTransactionState() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "No transactions yet",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "Add your first transaction to get started.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
