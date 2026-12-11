package com.splitmate.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun RemoveMemberDialog(
    member: Friend,
    busy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Remove ${member.name}?") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("Any active group member can re-add them later. Their expenses, settlements and membership history will be retained.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 240) reason = it },
                    label = { Text("Reason for removal (required)") },
                    supportingText = { Text("${reason.length}/240") },
                    enabled = !busy,
                    singleLine = false
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && reason.isNotBlank(),
                onClick = { onConfirm(reason.trim()) }
            ) {
                Text("Remove member", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
