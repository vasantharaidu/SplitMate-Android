package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun AdminCenterSection(adminEmail: String, onOpenUserView: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<AdminCleanupGroup>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf<AdminCleanupGroup?>(null) }
    var fullSystem by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<AdminCleanupPreview?>(null) }
    var showFinalConfirmation by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var auditHistory by remember { mutableStateOf<List<AdminCleanupAudit>>(emptyList()) }

    LaunchedEffect(Unit) {
        try {
            val cleanup = AdminDataCleanup(db)
            groups = cleanup.loadGroups()
            auditHistory = cleanup.loadRecentAudits()
        } catch (e: Exception) { error = "Could not load admin data: ${e.localizedMessage ?: "permission denied"}" }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Pangu Admin Center", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("System administration is separate from your everyday expense workspace.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Verified administrator: $adminEmail", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        AdminWorkspaceCard("Data integrity", "Review suspected duplicate expenses, settlement requests, repeated confirmations and identity conflicts.", "Review workflow remains separate from data cleanup")
        AdminWorkspaceCard("User and identity management", "Firebase Authentication accounts are not deleted by Pangu data cleanup.", "Authentication accounts and passwords are preserved")
        AdminWorkspaceCard("Audit history", "Cleanup removes the selected records and their embedded group audit history. No financial record is silently corrected.", "Cleanup reason is required before deletion")
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Protected data cleanup", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Choose one group or all Pangu Firestore data. Full cleanup preserves Firebase Authentication login accounts and passwords. The separate immutable Admin Audit Log is never included in cleanup.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { fullSystem = false; preview = null; confirmation = "" }, enabled = !busy) { Text("One group") }
                    OutlinedButton(onClick = { fullSystem = true; selectedGroup = null; preview = null; confirmation = "" }, enabled = !busy) { Text("Entire Pangu system") }
                }
                if (!fullSystem) {
                    Text("Select group", fontWeight = FontWeight.SemiBold)
                    if (groups.isEmpty()) Text("No groups found, or group list could not be loaded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(groups, key = { it.id }) { group ->
                            OutlinedButton(onClick = { selectedGroup = group; preview = null; confirmation = "" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                Text((if (selectedGroup?.id == group.id) "✓ " else "") + group.name + " · " + group.id.take(8))
                            }
                        }
                    }
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it; preview = null }, enabled = !busy, modifier = Modifier.fillMaxWidth(), label = { Text("Reason for cleanup") }, minLines = 2)
                Button(
                    onClick = {
                        scope.launch {
                            busy = true; error = ""; progress = "Counting records…"
                            try {
                                val target = if (fullSystem) null else (selectedGroup?.id ?: throw IllegalStateException("Select a group first"))
                                preview = AdminDataCleanup(db).preview(target)
                                progress = "Preview ready. Counts are a pre-deletion snapshot; records can change before confirmation."
                            } catch (e: Exception) { error = "Preview failed: ${e.localizedMessage}"; progress = "" }
                            finally { busy = false }
                        }
                    },
                    enabled = !busy && reason.trim().length >= 5 && (fullSystem || selectedGroup != null),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Preview records") }
                preview?.let { p ->
                    Text("Records found: ${p.total}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(p.lines.joinToString("\n"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Irreversible: matching Firestore documents will be deleted. Firebase Authentication accounts and passwords remain.", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { confirmation = ""; showFinalConfirmation = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Continue to final confirmation") }
                }
                if (progress.isNotBlank()) Text(progress, color = MaterialTheme.colorScheme.primary)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Separate Admin Audit Log", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("This protected log is outside the wipe scope and records the administrator, reason, scope, time and number of deleted documents.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (auditHistory.isEmpty()) Text("No cleanup operations recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                auditHistory.forEach { entry ->
                    Text("${entry.scope.uppercase()} · ${entry.deleted} documents · ${entry.createdAt}", fontWeight = FontWeight.SemiBold)
                    Text("By ${entry.actorEmail} — ${entry.reason}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        AdminWorkspaceCard("System health", "A failed batch is reported as incomplete. You can retry; already deleted documents are skipped.", "Progress and failure state enabled")
        Button(onClick = onOpenUserView, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("Return to User View") }
    }

    if (showFinalConfirmation) {
        val expected = if (fullSystem) "DELETE ALL PANGU DATA" else "DELETE GROUP ${selectedGroup?.name.orEmpty()}"
        AlertDialog(
            onDismissRequest = { if (!busy) showFinalConfirmation = false },
            title = { Text("Final irreversible confirmation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Reason: ${reason.trim()}")
                    Text("Type exactly: $expected")
                    OutlinedTextField(value = confirmation, onValueChange = { confirmation = it }, label = { Text("Confirmation phrase") }, modifier = Modifier.fillMaxWidth())
                    Text("Firebase Authentication accounts and passwords will remain. Firestore profiles, groups, invites and associated group records in scope will be deleted.", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(enabled = !busy && confirmation == expected, onClick = {
                    scope.launch {
                        busy = true; error = ""; progress = "Starting cleanup…"
                        try {
                            val result = AdminDataCleanup(db).execute(
                                groupId = if (fullSystem) null else selectedGroup?.id,
                                reason = reason.trim(),
                                onProgress = { progress = it }
                            )
                            progress = "Cleanup complete. Deleted ${result.deleted} Firestore documents. Firebase Authentication accounts were preserved."
                            preview = null
                            auditHistory = AdminDataCleanup(db).loadRecentAudits()
                            if (fullSystem) groups = emptyList() else groups = groups.filterNot { it.id == selectedGroup?.id }
                            selectedGroup = null
                            reason = ""
                            showFinalConfirmation = false
                        } catch (e: Exception) {
                            error = "Cleanup incomplete. Some documents may already be deleted. Fix the issue and retry; completed deletions are not recreated. Details: ${e.localizedMessage}"
                        } finally { busy = false }
                    }
                }) { Text(if (busy) "Deleting…" else "Delete permanently") }
            },
            dismissButton = { OutlinedButton(onClick = { if (!busy) showFinalConfirmation = false }, enabled = !busy) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminWorkspaceCard(title: String, description: String, status: String) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}
