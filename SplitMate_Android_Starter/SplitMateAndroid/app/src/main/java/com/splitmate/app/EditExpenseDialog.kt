package com.splitmate.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.spacedBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun EditExpenseDialog(
    expense: Expense,
    title: String,
    amount: String,
    category: String,
    shares: Map<String, String>,
    busy: Boolean,
    canSave: Boolean,
    payerDisplayName: String,
    memberDisplayName: (String) -> String,
    onTitleChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onShareChange: (String, String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Edit expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(androidx.compose.ui.unit.dp(10))) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Description") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = onAmountChange,
                    label = { Text("Amount (₹)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = onCategoryChange,
                    label = { Text("Category") },
                    singleLine = true
                )
                Text(
                    "Payer: $payerDisplayName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("Split details (₹)", style = MaterialTheme.typography.labelLarge)
                expense.shares.forEach { (memberUid, _) ->
                    OutlinedTextField(
                        value = shares[memberUid] ?: "",
                        onValueChange = { value ->
                            onShareChange(memberUid, value.filter { ch -> ch.isDigit() || ch == '.' })
                        },
                        label = { Text(memberDisplayName(memberUid)) },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && canSave, onClick = onSave) {
                Text("Save changes")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        }
    )
}
