package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChartsReportsSection(
    group: Group,
    expenses: List<Expense>,
    onExportReports: () -> Unit
) {
    val layout = LocalPanguExperience.current.layoutStyle
    val reportRadius = when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 24.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 12.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 28.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 4.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 30.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 22.dp
    }
    val reportInset = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 10.dp else 16.dp
    val reportPanelColor = when (layout) {
        PanguLayoutStyle.COMPACT_LEDGER -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
        PanguLayoutStyle.CHAT_FIRST_STREAM -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        else -> MaterialTheme.colorScheme.surface
    }
    val reportPanelElevation = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 0.dp else 2.dp
    val categoryTotals = expenses.groupBy { it.category }
        .mapValues { entry -> entry.value.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }
    val grandTotal = expenses.sumOf { it.amount }
    val chartColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
    )

    Text(if (layout == PanguLayoutStyle.COMPACT_LEDGER) "Report ledger" else if (layout == PanguLayoutStyle.CHART_DASHBOARD) "Analytics dashboard" else "Charts & reports", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
    val averageExpense = if (expenses.isNotEmpty()) grandTotal / expenses.size else 0.0
    val largestExpense = expenses.maxByOrNull { it.amount }
    val leadingCategory = categoryTotals.firstOrNull()

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(reportRadius)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("TOTAL GROUP SPENDING", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("₹${"%.2f".format(grandTotal)}", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("${expenses.size} expenses • ${group.members.size} active members", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(reportRadius),
        colors = CardDefaults.cardColors(containerColor = reportPanelColor), elevation = CardDefaults.cardElevation(defaultElevation = reportPanelElevation)
    ) {
        Column(Modifier.padding(reportInset), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("At a glance", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("AVERAGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹${"%.0f".format(averageExpense)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("TOP CATEGORY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(leadingCategory?.first ?: "—", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("LARGEST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(largestExpense?.let { "₹${"%.0f".format(it.amount)}" } ?: "—",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Text(
                largestExpense?.let { "Largest entry: ${it.title}" } ?: "Add an expense to build your group insights.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(reportRadius), colors = CardDefaults.cardColors(containerColor = reportPanelColor), elevation = CardDefaults.cardElevation(defaultElevation = reportPanelElevation)) {
        Column(Modifier.padding(reportInset), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Category breakdown", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (categoryTotals.isEmpty()) Text("Add an expense to see category insights.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            categoryTotals.forEachIndexed { index, (name, value) ->
                val color = chartColors[index % chartColors.size]
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(Modifier.size(10.dp), color = color, shape = RoundedCornerShape(50)) {}
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("₹${"%.2f".format(value)}", style = MaterialTheme.typography.labelLarge)
                    }
                    LinearProgressIndicator(
                        progress = { if (grandTotal > 0) (value / grandTotal).toFloat() else 0f },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = color,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        "${if (grandTotal > 0) "%.1f".format(value * 100 / grandTotal) else "0.0"}% of spending",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = reportPanelColor), elevation = CardDefaults.cardElevation(defaultElevation = reportPanelElevation)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Member spending", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            val memberValues = group.members.map { member ->
                member to expenses.sumOf { it.shares[member.uid] ?: 0.0 }
            }
            val memberMax = (memberValues.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
            memberValues.forEachIndexed { index, (member, value) ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(member.name, style = MaterialTheme.typography.bodyMedium)
                        Text("₹${"%.2f".format(value)}", style = MaterialTheme.typography.labelLarge)
                    }
                    LinearProgressIndicator(
                        progress = { (value / memberMax).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp),
                        color = chartColors[(index + 1) % chartColors.size],
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = reportPanelColor), elevation = CardDefaults.cardElevation(defaultElevation = reportPanelElevation)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Monthly totals", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            val monthly: List<Pair<String, List<Expense>>> = expenses.groupBy {
                SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(it.createdAt))
            }.toList().sortedBy { pair: Pair<String, List<Expense>> ->
                pair.second.firstOrNull()?.createdAt ?: 0L
            }
            if (monthly.isEmpty()) Text("No monthly spending recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            monthly.forEachIndexed { index, (month, items) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(month)
                    Text("₹${"%.2f".format(items.sumOf { it.amount })}", style = MaterialTheme.typography.labelLarge)
                }
                if (index != monthly.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }

    OutlinedButton(onClick = onExportReports, modifier = Modifier.fillMaxWidth()) {
        Text("Export Excel / PDF reports")
    }
}
