package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

@Composable
fun GroupDetailHeader(
    group: Group,
    onShareSummary: () -> Unit,
    onLeaveGroup: () -> Unit,
    leaveEnabled: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val layout = LocalPanguExperience.current.layoutStyle
    val shape = RoundedCornerShape(when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 24.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 16.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 28.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 8.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 28.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 22.dp
    })
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primaryContainer.copy(alpha = 0.82f),
                            colors.secondaryContainer.copy(alpha = 0.56f)
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "YOUR SHARED SPACE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                group.name,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = colors.primary, modifier = Modifier.size(17.dp))
                Text(
                    "${group.members.size} active members  •  Shared expenses and settlements",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onShareSummary, modifier = Modifier.weight(1.35f)) {
                    Text("Share summary", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onLeaveGroup,
                    enabled = leaveEnabled,
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                ) {
                    Text("Leave group", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun GroupOverviewCard(
    group: Group,
    expenses: List<Expense>,
    settlements: List<Settlement>,
    balances: Map<String, Double>,
    members: List<Friend> = group.members,
    currentUid: String = "",
    onOpenSettleUp: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val layout = LocalPanguExperience.current.layoutStyle
    val shape = RoundedCornerShape(when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 22.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 16.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 24.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 6.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 24.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 20.dp
    })
    val totalPaise = expenses.sumOf { round(it.amount * 100.0).toLong() }
    val yourSharePaise = expenses.sumOf { round((it.shares[currentUid] ?: 0.0) * 100.0).toLong() }
    val netPaise = round((balances[currentUid] ?: 0.0) * 100.0).toLong()
    val suggestions = DebtSimplifier.suggestions(members, balances)
    val pendingCount = settlements.count { it.status == "pending" }
    val dateFormat = SimpleDateFormat("d MMM", Locale.getDefault())

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                Modifier.background(
                    Brush.linearGradient(
                        listOf(
                            colors.primaryContainer.copy(alpha = 0.58f),
                            colors.secondaryContainer.copy(alpha = 0.38f)
                        )
                    )
                ).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    Text("GROUP SUMMARY", style = MaterialTheme.typography.labelMedium, color = colors.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("${group.members.size} members", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "TOTAL GROUP SPEND",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "₹${formatPaise(totalPaise)}",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryMetric(Modifier.weight(1f), "₹${formatPaise(yourSharePaise)}", "Your Share")
                    SummaryMetric(
                        Modifier.weight(1f),
                        "₹${formatPaise(abs(netPaise))}",
                        if (netPaise > 0L) "You are owed" else if (netPaise < 0L) "You owe" else "Net balance",
                        if (netPaise < 0L) colors.error else colors.primary
                    )
                }
                if (pendingCount > 0) {
                    Text(
                        "$pendingCount payment request${if (pendingCount == 1) "" else "s"} awaiting confirmation",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        Text("SETTLEMENTS", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
        if (suggestions.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                color = colors.surfaceVariant.copy(alpha = 0.48f)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Groups, contentDescription = null, tint = colors.tertiary)
                    Text("No outstanding pairwise balances.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                }
            }
        } else {
            suggestions.take(4).forEach { suggestion ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = colors.surface.copy(alpha = 0.88f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Payments, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (suggestion.from.uid == currentUid) "Pay ${suggestion.to.name}" else "${suggestion.from.name} pays",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (suggestion.from.uid == currentUid) "Your outstanding share" else "Pairwise group settlement",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Text(
                                "₹${String.format(Locale.US, "%.2f", suggestion.amount)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenSettleUp, modifier = Modifier.weight(1f)) { Text("Remind") }
                            Button(onClick = onOpenSettleUp, modifier = Modifier.weight(1f)) { Text("Settle") }
                        }
                    }
                }
            }
            if (suggestions.size > 4) {
                TextButtonLike(onClick = onOpenSettleUp, text = "View all ${suggestions.size} settlements")
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("RECENT EXPENSES", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${expenses.size} total", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        if (expenses.isEmpty()) {
            Text("No expenses recorded yet.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        } else {
            expenses.sortedByDescending { it.createdAt }.take(8).forEach { expense ->
                PanguLedgerRow(
                    title = expense.title.ifBlank { "Untitled expense" },
                    metadata = "${expense.paidByName.ifBlank { "Member" }} • ${dateFormat.format(Date(expense.createdAt))}",
                    amount = "₹${String.format(Locale.US, "%.2f", expense.amount)}",
                    status = "Recorded",
                    leading = {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = colors.primary, modifier = Modifier.size(21.dp))
                    }
                )
                androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    modifier: Modifier,
    value: String,
    label: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = valueColor, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun TextButtonLike(onClick: () -> Unit, text: String) {
    androidx.compose.material3.TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(text) }
}

private fun formatPaise(paise: Long): String = String.format(Locale.US, "%,.2f", paise / 100.0)
