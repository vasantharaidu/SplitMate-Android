package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

@Composable
fun LeaveGroupDialog(
    group: Group?,
    currentUid: String,
    successorUid: String,
    busy: Boolean,
    onSuccessorChange: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val isOwner = group?.ownerUid == currentUid
    val successor = group?.members?.firstOrNull { it.uid == successorUid }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Leave group?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pangu will check your latest expenses and settlements before allowing you to leave. Your historical records will remain in the group.")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 240) reason = it },
                    label = { Text("Reason for leaving (required)") },
                    supportingText = { Text("${reason.length}/240") },
                    enabled = !busy,
                    singleLine = false
                )
                if (isOwner && group != null) {
                    Text("As the group creator, choose an active member to become the new owner.")
                    group.members.filter { it.uid != currentUid }.forEach { member ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = successorUid == member.uid,
                                onClick = { onSuccessorChange(member.uid) }
                            )
                            Text(member.name)
                        }
                    }
                    if (group.members.size <= 1) {
                        Text("Add another member before leaving this group.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && group != null && reason.isNotBlank() && (!isOwner || successor != null),
                onClick = { onConfirm(reason.trim()) }
            ) {
                Text("Confirm leave", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
