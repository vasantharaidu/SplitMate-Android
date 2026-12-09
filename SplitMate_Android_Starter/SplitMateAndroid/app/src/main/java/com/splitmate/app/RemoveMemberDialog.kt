package com.splitmate.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
fun RemoveMemberDialog(
    member: Friend,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Remove ${member.name}?") },
        text = {
            Text("Any active group member can re-add them later. Their expenses, settlements and membership history will be retained.")
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = onConfirm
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
