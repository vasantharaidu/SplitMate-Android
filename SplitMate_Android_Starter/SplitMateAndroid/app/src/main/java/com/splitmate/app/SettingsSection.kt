package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width

@Composable
fun SettingsSection(
    displayName: String,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    busy: Boolean,
    isAnonymous: Boolean,
    accountLabel: String,
    onDisplayNameChange: (String) -> Unit,
    onSaveSettings: () -> Unit,
    onSecureAccount: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onContactSupport: () -> Unit,
    installedVersion: String,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    updateStatus: String,
    latestVersion: String,
    updateAvailable: Boolean,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit
) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        OutlinedTextField(
            value = displayName,
            onValueChange = onDisplayNameChange,
            label = { Text("Username / display name") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onSaveSettings,
            enabled = displayName.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Updating…" else "Save settings")
        }
        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Text("Choose how Pangu follows your phone display.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("System", "Light", "Dark").forEach { mode ->
                androidx.compose.material3.FilterChip(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    label = { Text(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text("Font size and display scaling follow your phone's accessibility settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Currency: Indian Rupee (₹)")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Application updates", style = MaterialTheme.typography.titleMedium)
        Text("Installed version: $installedVersion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = if (updateAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = onCheckUpdates, enabled = !updateChecking, modifier = Modifier.fillMaxWidth()) {
            if (updateChecking) {
                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
            }
            Text(if (updateChecking) "Checking…" else "Check for application updates")
        }
        if (updateAvailable) {
            Button(onClick = onDownloadUpdate, enabled = !updateDownloading, modifier = Modifier.fillMaxWidth()) {
                if (updateDownloading) {
                    androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                }
                Text(if (updateDownloading) "Downloading update…" else "Download and install update ($latestVersion)")
            }
        }
        Text("Data is stored in Firebase Cloud Firestore. Exit only closes the app.")
        if (isAnonymous) {
            OutlinedButton(onClick = onSecureAccount, modifier = Modifier.fillMaxWidth()) {
                Text("Secure this account with email or mobile")
            }
            Text("Linking keeps this account's UID and existing group access.", style = MaterialTheme.typography.bodySmall)
        } else {
            Text("Account: $accountLabel")
        }
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text("Sign out")
        }
        OutlinedButton(
            onClick = { showDeleteConfirmation = true },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
        Text(
            "Account deletion is permanent. Leave all groups and settle outstanding balances first. Shared expense and settlement history is retained for the other members.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            "Signing out does not delete your groups, expenses, or settlements.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Help & Support", style = MaterialTheme.typography.titleMedium)
        Text("Need help with Pangu? Contact our support team.")
        Text("vasantharaidu@gmail.com", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = onContactSupport, modifier = Modifier.fillMaxWidth()) {
            Text("Contact Support")
        }
    }
    }
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteConfirmation = false },
            title = { Text("Permanently delete account?") },
            text = { Text("This deletes your Pangu sign-in account and local profile settings. You must first leave every group and settle outstanding balances. Shared expenses, settlements, and historical group activity remain available to the other members. This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { showDeleteConfirmation = false; onDeleteAccount() }
                ) { Text("Delete permanently", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }, enabled = !busy) { Text("Cancel") }
            }
        )
    }
}
