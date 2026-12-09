package com.splitmate.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettleUpSection(
    group: Group,
    balances: Map<String, Double>,
    settlements: List<Settlement>,
    busy: Boolean,
    currentMemberName: (String, String) -> String,
    onRecordSettlement: (SettlementSuggestion) -> Unit
) {
    Text("Balances", style = MaterialTheme.typography.titleLarge)
    group.members.forEach { member ->
        val balance = balances[member.uid] ?: 0.0
        Text("${member.name}: ${if (balance >= 0) "gets back" else "owes"} ₹${"%.2f".format(kotlin.math.abs(balance))}")
    }

    Text("Settle up", style = MaterialTheme.typography.titleLarge)
    val suggestions = DebtSimplifier.suggestions(group.members, balances)
    if (suggestions.isEmpty()) Text("All balances are settled.")
    suggestions.forEach { suggestion ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("${suggestion.from.name} pays ${suggestion.to.name} • ₹${"%.2f".format(suggestion.amount)}")
                Button(enabled = !busy, onClick = { onRecordSettlement(suggestion) }) {
                    Text("Record payment")
                }
            }
        }
    }

    Text("Settlement history (${settlements.size})", style = MaterialTheme.typography.titleLarge)
    settlements.sortedByDescending { it.createdAt }.forEach { settlement ->
        Text("${currentMemberName(settlement.fromUid, settlement.fromName)} paid ${currentMemberName(settlement.toUid, settlement.toName)} ₹${"%.2f".format(settlement.amount)}")
    }
}
