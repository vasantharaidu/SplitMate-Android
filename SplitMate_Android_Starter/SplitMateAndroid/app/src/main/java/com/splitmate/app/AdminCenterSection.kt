package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AdminCenterSection(
    adminEmail: String,
    onOpenUserView: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Pangu Admin Center", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("System administration is separate from your everyday expense workspace.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Authorised account: $adminEmail", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        AdminWorkspaceCard(
            title = "Data integrity",
            description = "Review suspected duplicate expenses, settlement requests, repeated confirmations and identity conflicts.",
            status = "Review workflow is the next implementation stage"
        )
        AdminWorkspaceCard(
            title = "User and identity management",
            description = "Inspect permanent account UIDs and verified email/mobile identity links. Display-name changes must never create another person.",
            status = "Identity tools are not enabled yet"
        )
        AdminWorkspaceCard(
            title = "Audit history",
            description = "Trace who created, edited, deleted, reminded, confirmed or administratively reviewed each record.",
            status = "Audit tools are being connected"
        )
        AdminWorkspaceCard(
            title = "Data management",
            description = "Preview and clean a selected group, or perform a protected system-wide Pangu data cleanup.",
            status = "Destructive actions remain disabled until safeguards are implemented"
        )
        AdminWorkspaceCard(
            title = "System health",
            description = "Check data consistency, failed operations, reminder delivery and report-generation status.",
            status = "Monitoring tools are not enabled yet"
        )
        Button(onClick = onOpenUserView, modifier = Modifier.fillMaxWidth()) {
            Text("Return to User View")
        }
    }
}

@Composable
private fun AdminWorkspaceCard(title: String, description: String, status: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}
