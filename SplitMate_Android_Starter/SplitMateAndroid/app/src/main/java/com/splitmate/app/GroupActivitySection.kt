package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun GroupActivitySection(
    memberEvents: List<MemberEvent>,
    expenseEvents: List<ExpenseEvent>,
    customActivityEvents: List<CustomActivityEvent>,
    settlements: List<Settlement>
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Text("Membership activity", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    if (memberEvents.isEmpty()) {
        Text("No membership changes yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    memberEvents.forEach { event ->
        Card(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f))) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    when (event.action) {
                        "removed" -> "${event.targetName} was removed"
                        "left" -> "${event.targetName} left the group"
                        else -> "${event.targetName} rejoined"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text("By ${event.actorName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (event.reason.isNotBlank()) {
                    Text("Reason: ${event.reason}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(event.createdAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    Text("Expense activity", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    if (expenseEvents.isEmpty()) {
        Text("No expense activity yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    expenseEvents.forEach { event ->
        Card(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    when (event.action) {
                        "added" -> "${event.actorName} added an expense"
                        "edited" -> "${event.actorName} updated an expense"
                        else -> "${event.actorName} deleted an expense"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${event.expenseTitle} • ₹${"%.2f".format(event.amount)} • ${event.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (event.action != "edited") {
                    val snapshot = if (event.action == "added") event.after else event.before
                    if (snapshot.isNotEmpty()) {
                        val payer = snapshot["paidByName"] ?: snapshot["paidBy"] ?: "—"
                        val expenseDate = (snapshot["createdAt"] as? Number)?.toLong()
                        val dateText = expenseDate?.let {
                            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(it))
                        } ?: "—"
                        Text("Payer: $payer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Expense date: $dateText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val shares = snapshot["shares"] as? Map<*, *>
                        shares?.forEach { (member, share) ->
                            Text("Share • $member: ₹${"%.2f".format((share as? Number)?.toDouble() ?: 0.0)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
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
                        val oldValue = if (label == "Amount") "₹${"%.2f".format((before as? Number)?.toDouble() ?: 0.0)}"
                            else if (label == "Date") SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date((before as? Number)?.toLong() ?: 0L))
                            else before?.toString() ?: "—"
                        val newValue = if (label == "Amount") "₹${"%.2f".format((after as? Number)?.toDouble() ?: 0.0)}"
                            else if (label == "Date") SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date((after as? Number)?.toLong() ?: 0L))
                            else after?.toString() ?: "—"
                        Text("$label: $oldValue → $newValue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(event.createdAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Text("Settlement activity", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    if (settlements.isEmpty()) {
        Text("No settlements recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    settlements.sortedByDescending { it.createdAt }.forEach { settlement ->
        Card(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f), RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.20f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${settlement.fromName} paid ${settlement.toName}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("₹${"%.2f".format(settlement.amount)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(settlement.createdAt)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Text("Group notes & updates", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    if (customActivityEvents.isEmpty()) {
        Text("No custom activity yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    customActivityEvents.forEach { event ->
        Card(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f), RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.20f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(event.note, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Added by ${event.actorName} • ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(event.createdAt))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    }
}
