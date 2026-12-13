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
import androidx.compose.ui.text.font.FontWeight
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
    val semanticStatus: String? = null,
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
                    category = if (event.action == "deleted") "Deleted" else "Expenses",
                    headline = "${event.actorName} $actionText",
                    summary = "${event.expenseTitle} • ${event.category}",
                    amount = "₹${"%.2f".format(event.amount)}",
                    details = details + listOf(
                        "Expense ID: ${event.expenseId.ifBlank { "Not recorded" }}",
                        "Activity ID: ${event.id}",
                        "Action by: ${event.actorName} (${event.actorUid.ifBlank { "UID not recorded" }})"
                    ) + listOfNotNull(
                        if (event.action == "deleted") "Deletion reason: ${event.reason.ifBlank { "Reason not recorded (legacy deletion)" }}" else null
                    )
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
                    semanticStatus = when (settlement.status.lowercase()) {
                        "pending" -> "Awaiting confirmation"
                        "confirmed", "settled", "completed" -> "Settled"
                        else -> "Recorded"
                    },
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

    val filters = listOf("All", "Expenses", "Deleted", "Members", "Settlements", "Updates")
    var selectedFilter by remember { mutableStateOf("All") }
    val visibleEntries = if (selectedFilter == "All") entries else entries.filter { it.category == selectedFilter }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "YOUR GROUP, IN MOTION",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (entries.isEmpty()) "Your shared story starts here"
                    else "Every update, all in one place",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Updates" to entries.size,
                        "Expenses" to entries.count { it.category == "Expenses" },
                        "Deleted" to entries.count { it.category == "Deleted" },
                        "Settlements" to entries.count { it.category == "Settlements" }
                    ).forEach { (label, count) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    count.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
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
                    "Deleted" -> Color(0xFFDC5555)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                onClick = { expanded = !expanded },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        if (expanded) "Hide details" else "View details (${entry.details.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(if (expanded) "−" else "+", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        if (expanded) detailContent()
                    }
                }
                val timestamp: @Composable () -> Unit = {
                    Text(dateTimeFormat.format(Date(entry.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val semanticStatus = entry.semanticStatus ?: entry.category
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 8.dp else 18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (layout == PanguLayoutStyle.COMPACT_LEDGER) Color.Transparent
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 0.dp else 0.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PanguLedgerRow(
                            title = entry.headline,
                            metadata = "${entry.category} • ${entry.summary} • ${dateTimeFormat.format(Date(entry.timestamp))}",
                            amount = entry.amount,
                            status = semanticStatus,
                            leading = {
                                Text(
                                    entry.category.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                        if (entry.details.isNotEmpty()) {
                            androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = 12.dp)) {
                                detailToggle()
                            }
                        }
                    }
                }
            }
        }
    }
}
