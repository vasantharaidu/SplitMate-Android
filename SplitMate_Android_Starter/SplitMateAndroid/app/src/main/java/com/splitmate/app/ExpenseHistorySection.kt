package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExpenseHistorySection(
    group: Group,
    expenses: List<Expense>,
    busy: Boolean,
    currentMemberName: (String, String) -> String,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (Expense) -> Unit
) {
    val layout = LocalPanguExperience.current.layoutStyle
    val expenseRadius = when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 22.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 14.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 26.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 4.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 28.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 22.dp
    }
    val expenseInset = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 9.dp else 14.dp
    var searchQuery by remember(group.id) { mutableStateOf("") }
    var selectedCategory by remember(group.id) { mutableStateOf("All") }
    val categories = remember(expenses) { listOf("All") + expenses.map { it.category }.distinct().sorted() }
    val matchingExpenses = remember(expenses, searchQuery, selectedCategory) {
        expenses.filter { expense ->
            val queryMatches = searchQuery.isBlank() ||
                expense.title.contains(searchQuery.trim(), ignoreCase = true) ||
                expense.category.contains(searchQuery.trim(), ignoreCase = true) ||
                currentMemberName(expense.paidBy, expense.paidByName).contains(searchQuery.trim(), ignoreCase = true)
            queryMatches && (selectedCategory == "All" || expense.category == selectedCategory)
        }.sortedByDescending { it.createdAt }
    }
    val dayFormat = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault())
    val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    val grouped = matchingExpenses.groupBy { dayFormat.format(Date(it.createdAt)) }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Expense history", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 8.dp else 22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 0.dp else 1.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("TOTAL IN VIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        Text(
                            "₹${"%.2f".format(matchingExpenses.sumOf { it.amount })}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (searchQuery.isBlank() && selectedCategory == "All") "${expenses.size} recorded transactions"
                            else "${matchingExpenses.size} of ${expenses.size} transactions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                        )
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
                        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(matchingExpenses.size.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text("ITEMS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search expenses") },
                placeholder = { Text("Description, category or payer") }
            )
            if (categories.size > 1) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { item ->
                        FilterChip(
                            selected = selectedCategory == item,
                            onClick = { selectedCategory = item },
                            label = { Text(item) }
                        )
                    }
                }
            }
            if (expenses.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No expenses yet", style = MaterialTheme.typography.titleMedium)
                        Text("New group expenses will appear here, grouped by date.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (expenses.isNotEmpty() && matchingExpenses.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        "No matching expenses. Try another search or category.",
                        modifier = Modifier.padding(18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            grouped.forEach { (day, dayExpenses) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(day, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("₹${"%.2f".format(dayExpenses.sumOf { it.amount })}", style = MaterialTheme.typography.labelLarge)
                }
                dayExpenses.forEach { expense ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(expenseRadius),
                        colors = CardDefaults.cardColors(
                            containerColor = when (layout) {
                                PanguLayoutStyle.COMPACT_LEDGER -> Color.Transparent
                                PanguLayoutStyle.CHAT_FIRST_STREAM -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                else -> MaterialTheme.colorScheme.surface
                            }
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 0.dp else 1.dp
                        )
                    ) {
                        Column(Modifier.padding(expenseInset), verticalArrangement = Arrangement.spacedBy(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 6.dp else 11.dp)) {
                            PanguLedgerRow(
                                title = expense.title.ifBlank { "Untitled expense" },
                                metadata = "${expense.category} • Paid by ${currentMemberName(expense.paidBy, expense.paidByName)} • ${timeFormat.format(Date(expense.createdAt))}",
                                amount = "₹${"%.2f".format(expense.amount)}",
                                status = "Recorded",
                                leading = { CategoryIcon(expense.category, 24.dp) },
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            Text(if (layout == PanguLayoutStyle.COMPACT_LEDGER) "SHARES" else "SPLIT BREAKDOWN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            expense.shares.entries.sortedByDescending { it.value }.forEach { (memberId, value) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        group.members.firstOrNull { it.uid == memberId }?.name ?: "Former member",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text("₹${"%.2f".format(value)}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(enabled = !busy, onClick = { onEditExpense(expense) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit expense", modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Edit")
                                }
                                TextButton(enabled = !busy, onClick = { onDeleteExpense(expense) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Delete", color = Color(0xFFDC2626))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
