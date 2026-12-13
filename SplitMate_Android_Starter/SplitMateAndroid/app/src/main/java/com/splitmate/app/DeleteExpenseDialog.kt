package com.splitmate.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun DeleteExpenseDialog(
    expense: Expense,
    busy: Boolean,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember(expense.id) { mutableStateOf("") }
    val validReason = reason.trim().length in 10..240
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Delete expense?") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("Delete '${expense.title}' from this group's expense history? This cannot be undone.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(240) },
                    label = { Text("Reason for deletion") },
                    placeholder = { Text("Explain why this expense must be removed") },
                    supportingText = { Text("${reason.trim().length}/240 • At least 10 characters") },
                    minLines = 2,
                    enabled = !busy
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && validReason,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFDC2626),
                    contentColor = Color.White
                ),
                onClick = { onDelete(reason.trim()) }
            ) {
                Text("Delete expense")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
