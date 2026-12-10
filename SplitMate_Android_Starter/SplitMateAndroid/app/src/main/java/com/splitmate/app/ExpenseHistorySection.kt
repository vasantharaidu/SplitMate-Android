package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Text("Expense history (${expenses.size})", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    expenses.sortedByDescending { it.createdAt }.forEach { expense ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryIcon(expense.category, 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(expense.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("₹${"%.2f".format(expense.amount)} • ${expense.category}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Paid by ${currentMemberName(expense.paidBy, expense.paidByName)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(expense.createdAt)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                expense.shares.forEach { (memberId, value) ->
                    Text(
                        "${group.members.firstOrNull { it.uid == memberId }?.name ?: "Former member"}: ₹${"%.2f".format(value)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(enabled = !busy, onClick = { onEditExpense(expense) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit expense", tint = Color(0xFF2563EB), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Edit", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
                    }
                    TextButton(enabled = !busy, onClick = { onDeleteExpense(expense) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Delete", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    }
}
