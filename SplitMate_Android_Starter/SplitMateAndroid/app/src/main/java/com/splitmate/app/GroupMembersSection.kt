package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val colors = MaterialTheme.colorScheme
    val activeTotal = group.members.size
    val owingCount = group.members.count { (balances[it.uid] ?: 0.0) < -0.01 }
    val owedCount = group.members.count { (balances[it.uid] ?: 0.0) > 0.01 }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer.copy(alpha = 0.52f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(15.dp),
                    color = colors.primary.copy(alpha = 0.13f)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = colors.primary)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Your group, together", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("$activeTotal active members • $expenseCount expenses", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberSummaryMetric(Modifier.weight(1f), activeTotal.toString(), "Members")
                MemberSummaryMetric(Modifier.weight(1f), owingCount.toString(), "Owe")
                MemberSummaryMetric(Modifier.weight(1f), owedCount.toString(), "Are owed")
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = RoundedCornerShape(13.dp), color = colors.secondaryContainer) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.padding(9.dp), tint = colors.onSecondaryContainer)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Bring everyone in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Invite people to share expenses in this group.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surfaceVariant.copy(alpha = 0.62f),
                shape = RoundedCornerShape(15.dp)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("SECURE INVITE CODE", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Text(
                        group.inviteCode.ifBlank { "Invite code not available" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (group.inviteCode.length != 64) {
                Text("Upgrade this group's invite code to enable secure sharing.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Button(enabled = !busy, onClick = onUpgradeInvite, modifier = Modifier.fillMaxWidth()) {
                    Text("Upgrade invite security")
                }
            }
            Button(
                enabled = group.inviteCode.length == 64 && !busy,
                onClick = onShareInvite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share group invitation")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = group.inviteCode.length == 64 && !busy,
                    onClick = onCopyInvite,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    enabled = group.inviteCode.length == 64 && !busy,
                    onClick = onAddFromContacts,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Invite by SMS")
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Members", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Balances and quick actions", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Surface(shape = CircleShape, color = colors.surfaceVariant) {
            Text("$activeTotal", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }

    val memberSettlementSuggestions = DebtSimplifier.suggestions(group.members + formerMembers, balances)
    val themeSettings by PanguThemeSettingsStore.settings(androidx.compose.ui.platform.LocalContext.current).collectAsState(initial = PanguThemeSettings())
    val activePersona = themeSettings.persona

    group.members.forEach { member ->
        val balance = balances[member.uid] ?: 0.0
        val actionSuggestion = memberSettlementSuggestions.firstOrNull { suggestion ->
            (suggestion.from.uid == currentUid && suggestion.to.uid == member.uid) ||
                (suggestion.to.uid == currentUid && suggestion.from.uid == member.uid)
        }
        val balanceLabel = when {
            balance > 0.01 -> "Gets back ₹${"%.2f".format(balance)}"
            balance < -0.01 -> "Owes ₹${"%.2f".format(abs(balance))}"
            else -> "Settled"
        }
        val balanceColor = when {
            balance > 0.01 -> colors.tertiary
            balance < -0.01 -> colors.error
            else -> colors.onSurfaceVariant
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = colors.primaryContainer
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                member.name.trim().firstOrNull()?.uppercase() ?: "?",
                                color = colors.onPrimaryContainer,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (member.uid == group.ownerUid) "Group creator" else if (member.uid == currentUid) "You • active member" else "Active member",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = balanceColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            balanceLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = balanceColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (actionSuggestion != null || member.uid != currentUid) {
                    androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (actionSuggestion != null) {
                            if (actionSuggestion.from.uid == currentUid) {
                                OutlinedButton(enabled = !busy, onClick = { onPayViaUpi(actionSuggestion) }, modifier = Modifier.weight(1f)) {
                                    Text("Pay via UPI")
                                }
                            } else {
                                OutlinedButton(enabled = !busy, onClick = { onWhatsAppNudge(actionSuggestion, activePersona) }, modifier = Modifier.weight(1f)) {
                                    Text("WhatsApp nudge")
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (member.uid != currentUid) {
                            TextButton(enabled = !busy, onClick = { onRemoveMember(member) }) {
                                Icon(Icons.Default.PersonRemove, contentDescription = null, tint = colors.error)
                                Spacer(Modifier.width(4.dp))
                                Text("Remove", color = colors.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (formerMembers.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Former members", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Surface(shape = CircleShape, color = colors.surfaceVariant) {
                Text(formerMembers.size.toString(), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        formerMembers.forEach { former ->
            val balance = balances[former.uid] ?: 0.0
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.38f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(13.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(modifier = Modifier.size(40.dp), shape = CircleShape, color = colors.surfaceVariant) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(former.name.trim().firstOrNull()?.uppercase() ?: "?", fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(former.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                balance > 0.01 -> "Historical balance: gets back ₹${"%.2f".format(balance)}"
                                balance < -0.01 -> "Historical balance: owes ₹${"%.2f".format(abs(balance))}"
                                else -> "Historical balance: settled"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Text("Past transactions are retained", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                    Button(enabled = !busy, onClick = { onRejoinMember(former) }) { Text("Re-add") }
                }
            }
        }
    }
}

@Composable
private fun MemberSummaryMetric(modifier: Modifier, value: String, label: String) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(15.dp)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
