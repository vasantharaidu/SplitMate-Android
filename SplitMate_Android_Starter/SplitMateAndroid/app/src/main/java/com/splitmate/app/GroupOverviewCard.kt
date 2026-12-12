package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GroupOverviewCard(
    group: Group,
    expenses: List<Expense>,
    settlements: List<Settlement>,
    balances: Map<String, Double>
) {
    val colors = MaterialTheme.colorScheme
    val layout = LocalPanguExperience.current.layoutStyle
    val shape = RoundedCornerShape(when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 26.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 16.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 30.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 6.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 32.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 24.dp
    })
    val inset = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 12.dp else 18.dp
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primaryContainer.copy(alpha = 0.72f),
                            colors.secondaryContainer.copy(alpha = 0.54f),
                            colors.tertiaryContainer.copy(alpha = 0.42f)
                        )
                    )
                )
                .padding(inset),
            verticalArrangement = Arrangement.spacedBy(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 8.dp else 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Text("GROUP OVERVIEW", style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("₹${"%.2f".format(expenses.sumOf { it.amount })}", style = MaterialTheme.typography.headlineLarge, color = colors.onSurface, fontWeight = FontWeight.Bold)
                Text("Total recorded expenses", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surface.copy(alpha = 0.78f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = colors.tertiary, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("To be settled by group", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        Text("₹${"%.2f".format(balances.values.filter { it < -0.01 }.sumOf { abs(it) })}", style = MaterialTheme.typography.titleLarge, color = colors.onSurface, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewMetric(
                    modifier = Modifier.weight(1f),
                    value = group.members.size.toString(),
                    label = "Members",
                    background = colors.primaryContainer,
                    foreground = colors.onPrimaryContainer
                )
                OverviewMetric(
                    modifier = Modifier.weight(1f),
                    value = expenses.size.toString(),
                    label = "Expenses",
                    background = colors.secondaryContainer,
                    foreground = colors.onSecondaryContainer
                )
                OverviewMetric(
                    modifier = Modifier.weight(1f),
                    value = settlements.size.toString(),
                    label = "Payments",
                    background = colors.tertiaryContainer,
                    foreground = colors.onTertiaryContainer
                )
            }
            val pendingConfirmations = settlements.count { it.status == "pending" }
            Text(
                if (pendingConfirmations == 0) "No payments waiting for confirmation"
                else "$pendingConfirmations payment${if (pendingConfirmations == 1) "" else "s"} waiting for confirmation",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OverviewMetric(
    modifier: Modifier,
    value: String,
    label: String,
    background: Color,
    foreground: Color
) {
    Surface(modifier = modifier, color = background, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = foreground, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = foreground)
        }
    }
}
