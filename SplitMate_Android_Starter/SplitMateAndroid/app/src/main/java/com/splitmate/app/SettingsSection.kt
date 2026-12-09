package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun SettingsSection(
    displayName: String,
    busy: Boolean,
    isAnonymous: Boolean,
    accountLabel: String,
    onDisplayNameChange: (String) -> Unit,
    onSaveSettings: () -> Unit,
    onSecureAccount: () -> Unit,
    onSignOut: () -> Unit,
    onContactSupport: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF101828))
        OutlinedTextField(
            value = displayName,
            onValueChange = onDisplayNameChange,
            label = { Text("Display name") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onSaveSettings,
            enabled = displayName.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Updating…" else "Save settings")
        }
        Text("Currency: Indian Rupee (₹)")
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
        Text(
            "Signing out does not delete your groups, expenses, or settlements.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF667085)
        )
        HorizontalDivider(color = Color(0xFFE4E7EC))
        Text("Help & Support", style = MaterialTheme.typography.titleMedium)
        Text("Need help with Pangu? Contact our support team.")
        Text("vasantharaidu@gmail.com", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = onContactSupport, modifier = Modifier.fillMaxWidth()) {
            Text("Contact Support")
        }
    }
}
