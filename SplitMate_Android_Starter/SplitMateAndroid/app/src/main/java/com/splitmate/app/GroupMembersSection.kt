package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun GroupMembersSection(
    group: Group,
    currentUid: String,
    expenseCount: Int,
    balances: Map<String, Double>,
    formerMembers: List<Friend>,
    busy: Boolean,
    onUpgradeInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onCopyInvite: () -> Unit,
    onAddFromContacts: () -> Unit,
    onRemoveMember: (Friend) -> Unit,
    onRejoinMember: (Friend) -> Unit,
    onPayViaUpi: (SettlementSuggestion) -> Unit = {},
    onWhatsAppNudge: (SettlementSuggestion, PanguPersona) -> Unit = { _, _ -> }
) {
    Text("${group.members.size} members • $expenseCount expenses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Grow your group", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Invite friends to track shared expenses and settle balances together.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("SECURE INVITE CODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(group.inviteCode, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
            if (group.inviteCode.length != 64) Button(enabled = !busy, onClick = onUpgradeInvite, modifier = Modifier.fillMaxWidth()) { Text("Upgrade invite security") }
            Button(enabled = group.inviteCode.length == 64 && !busy, onClick = onShareInvite, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Share, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Share group invitation")
            }
            OutlinedButton(enabled = group.inviteCode.length == 64 && !busy, onClick = onCopyInvite, modifier = Modifier.fillMaxWidth()) { Text("Copy invite details") }
            OutlinedButton(enabled = group.inviteCode.length == 64 && !busy, onClick = onAddFromContacts, modifier = Modifier.fillMaxWidth()) { Text("Invite from contacts by SMS") }
            Text("Friends can join using the invitation link or secure code.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text("Members", style = MaterialTheme.typography.titleLarge)
    val memberSettlementSuggestions = DebtSimplifier.suggestions(group.members + formerMembers, balances)
    val themeSettings by PanguThemeSettingsStore.settings(androidx.compose.ui.platform.LocalContext.current).collectAsState(initial = PanguThemeSettings())
    Text(
        "Every active member can manage membership in this group.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary
    )
    group.members.forEach { member ->
        val actionSuggestion = memberSettlementSuggestions.firstOrNull { suggestion ->
            (suggestion.from.uid == currentUid && suggestion.to.uid == member.uid) ||
                (suggestion.to.uid == currentUid && suggestion.from.uid == member.uid)
        }
        Card(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(member.name, style = MaterialTheme.typography.titleMedium)
                    Text(if (member.uid == group.ownerUid) "Original creator" else "Active member")
                    val balance = balances[member.uid] ?: 0.0
                    Text(
                        if (balance > .01) "Gets back ₹${"%.2f".format(balance)}"
                        else if (balance < -.01) "Owes ₹${"%.2f".format(abs(balance))}"
                        else "Settled"
                    )
                    if (actionSuggestion != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (actionSuggestion.from.uid == currentUid) {
                                OutlinedButton(enabled = !busy, onClick = { onPayViaUpi(actionSuggestion) }) {
                                    Text("Pay via UPI")
                                }
                            } else {
                                androidx.compose.runtime.CompositionLocalProvider(LocalPanguPersona provides themeSettings.persona) {
                                    OutlinedButton(enabled = !busy, onClick = {
                                        onWhatsAppNudge(actionSuggestion, LocalPanguPersona.current)
                                    }) { Text("WhatsApp Nudge") }
                                }
                            }
                        }
                    }
                }
                if (member.uid != currentUid) {
                    TextButton(enabled = !busy, onClick = { onRemoveMember(member) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (formerMembers.isNotEmpty()) {
        Text("Removed members", style = MaterialTheme.typography.titleLarge)
        formerMembers.forEach { former ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(former.name, style = MaterialTheme.typography.titleMedium)
                        Text("Removed • historical transactions retained", style = MaterialTheme.typography.bodySmall)
                        val balance = balances[former.uid] ?: 0.0
                        Text(
                            if (balance > .01) "Historical balance: gets back ₹${"%.2f".format(balance)}"
                            else if (balance < -.01) "Historical balance: owes ₹${"%.2f".format(abs(balance))}"
                            else "Historical balance: settled",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(enabled = !busy, onClick = { onRejoinMember(former) }) { Text("Re-add") }
                }
            }
        }
    }
}
