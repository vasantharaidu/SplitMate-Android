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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
    onAddFromContacts: () -> Unit,
    onRemoveMember: (Friend) -> Unit,
    onRejoinMember: (Friend) -> Unit
) {
    Text("${group.members.size} members • ${expenseCount} expenses")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("Invite code", style = MaterialTheme.typography.labelMedium)
            Text(group.inviteCode, style = MaterialTheme.typography.bodySmall)
            if (group.inviteCode.length != 64) {
                Button(enabled = !busy, onClick = onUpgradeInvite, modifier = Modifier.fillMaxWidth()) {
                    Text("Upgrade invite security")
                }
            }
            Text(
                "Invite someone to join this group. They can use the secure token below from Home → Join a group.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Button(
                enabled = group.inviteCode.length == 64 && !busy,
                onClick = onShareInvite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add member • Share invite")
            }
            OutlinedButton(
                enabled = group.inviteCode.length == 64 && !busy,
                onClick = onAddFromContacts,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add from mobile contacts") }
            Text(
                "Choose a contact with a phone number. Pangu opens your SMS app with the group invitation ready to send.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
    Text("Members", style = MaterialTheme.typography.titleLarge)
    Text(
        "Every active member can manage membership in this group.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary
    )
    group.members.forEach { member ->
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
