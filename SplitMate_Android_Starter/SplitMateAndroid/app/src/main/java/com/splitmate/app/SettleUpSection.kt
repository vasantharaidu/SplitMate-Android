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
    val suggestions = DebtSimplifier.suggestions(group.members, balances)

    Text("Balance summary", style = MaterialTheme.typography.titleLarge)
    if (suggestions.isEmpty()) {
        Text("All balances are settled.")
    } else {
        suggestions.forEach { suggestion ->
            val amount = "₹${"%.2f".format(suggestion.amount)}"
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("${suggestion.to.name}: Get from ${suggestion.from.name} $amount")
                Text("${suggestion.from.name}: owes to ${suggestion.to.name} $amount")
            }
        }
    }

    Text("Settle up", style = MaterialTheme.typography.titleLarge)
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
