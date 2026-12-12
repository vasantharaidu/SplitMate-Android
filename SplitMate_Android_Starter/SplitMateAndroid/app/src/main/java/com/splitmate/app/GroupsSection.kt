package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun GroupsSection(
    groups: List<Group>,
    loading: Boolean,
    isSubmitting: Boolean,
    busy: Boolean,
    joinCode: String,
    canJoin: Boolean,
    onCreateGroup: () -> Unit,
    onOpenGroup: (Group) -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinGroup: () -> Unit
) {
    val layout = LocalPanguExperience.current.layoutStyle
    val groupRadius = when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 24.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 14.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 28.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 6.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 30.dp
    }
    val groupInset = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 11.dp else 16.dp
    Text("Your groups", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    Text("when (layout) { PanguLayoutStyle.BENTO_GRID -> "Your shared spaces, arranged at a glance."; PanguLayoutStyle.CHART_DASHBOARD -> "Track the activity and scale of every shared space."; PanguLayoutStyle.COLLAPSING_HERO_SHEET -> "Everything your group is sharing, together."; PanguLayoutStyle.COMPACT_LEDGER -> "A concise register of your shared spaces."; PanguLayoutStyle.SWIPE_DECK_RADIAL -> "Explore each shared space and jump back in." }", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(
        onClick = onCreateGroup,
        enabled = !loading && !isSubmitting,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Create new group")
    }
    if (loading) CircularProgressIndicator()
    else if (groups.isEmpty()) {
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(32.dp))
                Text("No groups yet", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text("Create a group or join one using a secure invitation token.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    groups.forEach { item ->
        Card(
            onClick = { onOpenGroup(item) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(groupRadius),
            colors = CardDefaults.cardColors(containerColor = LocalPanguExperience.current.tokens.cardColor.copy(alpha = 0.88f)),
            elevation = CardDefaults.cardElevation(defaultElevation = if (layout == PanguLayoutStyle.COLLAPSING_HERO_SHEET) 5.dp else 0.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(groupInset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 38.dp else 50.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 8.dp else 16.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Groups, contentDescription = null, tint = Color(0xFF087F5B), modifier = Modifier.size(25.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("${item.members.size} active members • Secure invite ready", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.ArrowForward, contentDescription = "Open", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Text("Join a group", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    Text("Paste the 64-character token from your Pangu invitation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(
        value = joinCode,
        onValueChange = onJoinCodeChange,
        label = { Text("Secure invite token") },
        supportingText = { Text("${joinCode.length}/64 characters") },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true
    )
    Button(
        enabled = !busy && !loading && canJoin,
        onClick = onJoinGroup,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) { Text("Join group") }
}
