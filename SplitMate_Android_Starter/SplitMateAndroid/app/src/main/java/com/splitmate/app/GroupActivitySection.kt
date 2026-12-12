package com.splitmate.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ActivityTimelineEntry(
    val id: String,
    val timestamp: Long,
    val category: String,
    val headline: String,
    val summary: String,
    val amount: String? = null,
    val details: List<String> = emptyList()
)

@Composable
fun GroupActivitySection(
    memberEvents: List<MemberEvent>,
    expenseEvents: List<ExpenseEvent>,
    customActivityEvents: List<CustomActivityEvent>,
    settlements: List<Settlement>,
    members: List<Friend>
) {
    val layout = LocalPanguExperience.current.layoutStyle
    val dateTimeFormat = remember { SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val memberNames = remember(members) { members.associate { it.uid to it.name }.filterValues { it.isNotBlank() } }
    fun displayMember(key: Any?): String {
        val raw = key?.toString().orEmpty()
        return memberNames[raw] ?: members.firstOrNull { it.name == raw }?.name ?: raw.ifBlank { "Unknown member" }
    }
    fun formatShares(value: Any?): String {
        val shares = value as? Map<*, *> ?: return value?.toString() ?: "—"
        return shares.entries.joinToString(", ") { (memberId, share) ->
            "${displayMember(memberId)}: ₹${"%.2f".format((share as? Number)?.toDouble() ?: 0.0)}"
        }.ifBlank { "—" }
    }
    val entries = remember(memberEvents, expenseEvents, customActivityEvents, settlements, members) {
        buildList {
            memberEvents.forEach { event ->
                val headline = when (event.action) {
                    "removed" -> "${event.targetName} was removed"
                    "left" -> "${event.targetName} left the group"
                    else -> "${event.targetName} rejoined the group"
                }
                add(ActivityTimelineEntry(
                    id = "member-${event.id}",
                    timestamp = event.createdAt,
                    category = "Members",
                    headline = headline,
                    summary = "By ${event.actorName}",
                    details = listOfNotNull(event.reason.takeIf { it.isNotBlank() }?.let { "Reason: $it" })
                ))
            }
            expenseEvents.forEach { event ->
                val actionText = when (event.action) {
                    "added" -> "added an expense"
                    "edited" -> "updated an expense"
                    else -> "deleted an expense"
                }
                val snapshot = if (event.action == "added") event.after else event.before
                val details = mutableListOf<String>()
                if (event.action != "edited" && snapshot.isNotEmpty()) {
                    val payer = snapshot["paidByName"] ?: snapshot["paidBy"] ?: "—"
                    val expenseDate = (snapshot["createdAt"] as? Number)?.toLong()
                    details += "Paid by: $payer"
                    details += "Expense date: ${expenseDate?.let { dateFormat.format(Date(it)) } ?: "—"}"
                    val shares = snapshot["shares"] as? Map<*, *>
                    shares?.forEach { (member, share) ->
                        details += "Share • ${displayMember(member)}: ₹${"%.2f".format((share as? Number)?.toDouble() ?: 0.0)}"
                    }
                }
                if (event.action == "edited" && event.before.isNotEmpty()) {
                    val changedFields = listOf(
                        Triple("Description", event.before["title"], event.after["title"]),
                        Triple("Amount", event.before["amount"], event.after["amount"]),
                        Triple("Payer", event.before["paidByName"], event.after["paidByName"]),
                        Triple("Category", event.before["category"], event.after["category"]),
                        Triple("Date", event.before["createdAt"], event.after["createdAt"]),
                        Triple("Member shares", event.before["shares"], event.after["shares"])
                    ).filter { (_, before, after) -> before.toString() != after.toString() }
                    changedFields.forEach { (label, before, after) ->
                        val oldValue = when (label) {
                            "Amount" -> "₹${"%.2f".format((before as? Number)?.toDouble() ?: 0.0)}"
                            "Date" -> (before as? Number)?.toLong()?.let { dateFormat.format(Date(it)) } ?: "—"
                            "Member shares" -> formatShares(before)
                            else -> before?.toString() ?: "—"
                        }
                        val newValue = when (label) {
                            "Amount" -> "₹${"%.2f".format((after as? Number)?.toDouble() ?: 0.0)}"
                            "Date" -> (after as? Number)?.toLong()?.let { dateFormat.format(Date(it)) } ?: "—"
                            "Member shares" -> formatShares(after)
                            else -> after?.toString() ?: "—"
                        }
                        details += "$label: $oldValue → $newValue"
                    }
                }
                add(ActivityTimelineEntry(
                    id = "expense-${event.id}",
                    timestamp = event.createdAt,
                    category = "Expenses",
                    headline = "${event.actorName} $actionText",
                    summary = "${event.expenseTitle} • ${event.category}",
                    amount = "₹${"%.2f".format(event.amount)}",
                    details = details
                ))
            }
            settlements.forEach { settlement ->
                add(ActivityTimelineEntry(
                    id = "settlement-${settlement.id}",
                    timestamp = settlement.createdAt,
                    category = "Settlements",
                    headline = "${settlement.fromName} paid ${settlement.toName}",
                    summary = if (settlement.status == "pending") "Settlement pending confirmation" else "Settlement recorded",
                    amount = "₹${"%.2f".format(settlement.amount)}",
                    details = listOfNotNull(
                        settlement.status.takeIf { it.isNotBlank() }?.let { "Status: ${it.replaceFirstChar { c -> c.uppercase() }}" }
                    )
                ))
            }
            customActivityEvents.forEach { event ->
                add(ActivityTimelineEntry(
                    id = "note-${event.id}",
                    timestamp = event.createdAt,
                    category = "Updates",
                    headline = event.note,
                    summary = "Posted by ${event.actorName}"
                ))
            }
        }.sortedByDescending { it.timestamp }
    }

    val filters = listOf("All", "Expenses", "Members", "Settlements", "Updates")
    var selectedFilter by remember { mutableStateOf("All") }
    val visibleEntries = if (selectedFilter == "All") entries else entries.filter { it.category == selectedFilter }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Group activity", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                if (entries.isEmpty()) "Updates and changes shared with this group will appear here."
                else "${entries.size} ${if (entries.size == 1) "update" else "updates"} • newest first",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { filter ->
                val count = if (filter == "All") entries.size else entries.count { it.category == filter }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text("$filter  $count") }
                )
            }
        }

        if (visibleEntries.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(if (entries.isEmpty()) "Nothing here yet" else "No $selectedFilter activity", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (entries.isEmpty()) "Add an expense, record a settlement or post a group update to get started."
                        else "Try another filter to see more group updates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            visibleEntries.forEachIndexed { index, entry ->
                var expanded by remember(entry.id) { mutableStateOf(false) }
                val accent = when (entry.category) {
                    "Expenses" -> MaterialTheme.colorScheme.primary
                    "Members" -> MaterialTheme.colorScheme.secondary
                    "Settlements" -> Color(0xFF15966A)
                    else -> MaterialTheme.colorScheme.tertiary
                }
                val detailContent: @Composable () -> Unit = {
                    if (entry.details.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            entry.details.forEach { detail ->
                                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                val detailToggle: @Composable () -> Unit = {
                    if (entry.details.isNotEmpty()) {
                        Surface(
                            onClick = { expanded = !expanded },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (expanded) "Hide details" else "View details (${entry.details.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(if (expanded) "−" else "+", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (expanded) detailContent()
                    }
                }
                val timestamp: @Composable () -> Unit = {
                    Text(dateTimeFormat.format(Date(entry.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when (layout) {
                    PanguLayoutStyle.COMPACT_LEDGER -> {
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                Surface(color = accent.copy(alpha = 0.14f), shape = CircleShape, modifier = Modifier.size(9.dp)) { Spacer(Modifier.size(9.dp)) }
                                Text(entry.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent)
                                Spacer(Modifier.weight(1f))
                                entry.amount?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
                            }
                            Text(entry.headline, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            detailToggle()
                            timestamp()
                            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    PanguLayoutStyle.CHAT_FIRST_STREAM -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.94f).align(if (index % 2 == 0) Alignment.Start else Alignment.End),
                            horizontalAlignment = if (index % 2 == 0) Alignment.Start else Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Surface(
                                color = if (index % 2 == 0) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(
                                    topStart = 20.dp, topEnd = 20.dp,
                                    bottomEnd = if (index % 2 == 0) 20.dp else 5.dp,
                                    bottomStart = if (index % 2 == 0) 5.dp else 20.dp
                                )
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(entry.category, style = MaterialTheme.typography.labelMedium, color = accent, modifier = Modifier.weight(1f))
                                        entry.amount?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
                                    }
                                    Text(entry.headline, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(entry.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    detailToggle()
                                }
                            }
                            timestamp()
                        }
                    }
                    PanguLayoutStyle.CHART_DASHBOARD -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(entry.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent, modifier = Modifier.weight(1f))
                                    entry.amount?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface) }
                                }
                                Text(entry.headline, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                detailToggle()
                                timestamp()
                            }
                        }
                    }
                    else -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(if (layout == PanguLayoutStyle.SWIPE_DECK_RADIAL) 28.dp else 22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Surface(color = accent.copy(alpha = 0.13f), shape = CircleShape, modifier = Modifier.size(34.dp)) { Spacer(Modifier.size(34.dp)) }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(entry.category, style = MaterialTheme.typography.labelMedium, color = accent)
                                        Text(entry.headline, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    entry.amount?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
                                }
                                Text(entry.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                detailToggle()
                                timestamp()
                            }
                        }
                    }
                }
            }
        }
    }
}
