package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun SpendingCategoriesSection(
    group: Group,
    expenses: List<Expense>,
    categories: List<String>,
    categoryToAdd: String,
    busy: Boolean,
    onCategoryToAddChange: (String) -> Unit,
    onAddCategory: () -> Unit
) {
    Text("Spending categories", style = MaterialTheme.typography.headlineSmall)
    val totals = expenses.groupBy { it.category }
        .mapValues { entry -> entry.value.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }
    val max = (totals.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    totals.forEach { (name, value) ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryIcon(name, 38.dp)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(
                    "₹${"%.2f".format(value)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF667085)
                )
            }
        }
        LinearProgressIndicator(
            progress = { (value / max).toFloat() },
            modifier = Modifier.fillMaxWidth(),
            color = when (name.lowercase()) {
                "food & drinks" -> Color(0xFFE45F78)
                "groceries" -> Color(0xFF2563EB)
                "travel", "transport" -> Color(0xFF0B8F70)
                "shopping" -> Color(0xFF7C3AED)
                else -> Color(0xFFD97706)
            }
        )
    }

    OutlinedTextField(
        value = categoryToAdd,
        onValueChange = onCategoryToAddChange,
        label = { Text("New category") },
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        enabled = categoryToAdd.isNotBlank() &&
            categoryToAdd.trim() !in categories && !busy,
        onClick = onAddCategory
    ) {
        Text("Add category")
    }
    categories.forEach { Text("• $it") }
}
