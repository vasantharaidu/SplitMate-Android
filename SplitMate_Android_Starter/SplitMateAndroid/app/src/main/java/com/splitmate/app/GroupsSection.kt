package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var searchQuery by remember { mutableStateOf("") }
    val visibleGroups = remember(groups, searchQuery) {
        if (searchQuery.isBlank()) groups
        else groups.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val layout = LocalPanguExperience.current.layoutStyle
    val deckState = rememberLazyListState()
    val deckFling = rememberSnapFlingBehavior(lazyListState = deckState)
    val groupRadius = when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 24.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 14.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 28.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 6.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 30.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 22.dp
    }
    val groupInset = if (layout == PanguLayoutStyle.COMPACT_LEDGER) 11.dp else 16.dp
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Your groups", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
            Text(
                "${groups.size} ${if (groups.size == 1) "group" else "groups"}",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
    Text(when (layout) { PanguLayoutStyle.BENTO_GRID -> "Your shared spaces, arranged at a glance."; PanguLayoutStyle.CHART_DASHBOARD -> "Track the activity and scale of every shared space."; PanguLayoutStyle.COLLAPSING_HERO_SHEET -> "Everything your group is sharing, together."; PanguLayoutStyle.COMPACT_LEDGER -> "A concise register of your shared spaces."; PanguLayoutStyle.SWIPE_DECK_RADIAL -> "Explore each shared space and jump back in."; PanguLayoutStyle.CHAT_FIRST_STREAM -> "Your groups, threaded like a conversation." }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        label = { Text("Find a group") },
        placeholder = { Text("Search by group name") }
    )
    if (groups.isNotEmpty()) {
        Text(
            "${visibleGroups.size} of ${groups.size} groups",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (loading) CircularProgressIndicator()
    else if (groups.isEmpty()) {
        val emptyContent: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Text("No groups yet", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text("Create a group or join one using a secure invitation token.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (layout == PanguLayoutStyle.COMPACT_LEDGER) {
            Column(Modifier.fillMaxWidth()) { emptyContent(); HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline) }
        } else if (layout == PanguLayoutStyle.CHAT_FIRST_STREAM) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .48f)) { emptyContent() }
        } else {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(groupRadius), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .86f))) { emptyContent() }
        }
    }
    if (!loading && groups.isNotEmpty() && visibleGroups.isEmpty()) {
        val message = "No groups match ‘$searchQuery’. Try a different name."
        if (layout == PanguLayoutStyle.COMPACT_LEDGER) {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            }
        } else {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)) {
                Text(message, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (layout == PanguLayoutStyle.SWIPE_DECK_RADIAL) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "SWIPE TO EXPLORE  •  ${visibleGroups.size} GROUPS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            LazyRow(
                state = deckState,
                flingBehavior = deckFling,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(visibleGroups, key = { it.id }) { item ->
                    GroupLayoutCard(item, groupRadius, groupInset, onOpenGroup, Modifier.width(292.dp))
                }
            }
            PanguSwipeDeckIndicator(
                count = visibleGroups.size,
                selectedIndex = deckState.firstVisibleItemIndex.coerceIn(0, (visibleGroups.size - 1).coerceAtLeast(0))
            )
        }
    } else {
        visibleGroups.forEach { item ->
            GroupLayoutCard(item, groupRadius, groupInset, onOpenGroup, Modifier.fillMaxWidth())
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

@Composable
private fun GroupLayoutCard(
    item: Group,
    radius: androidx.compose.ui.unit.Dp,
    inset: androidx.compose.ui.unit.Dp,
    onOpenGroup: (Group) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalPanguExperience.current.layoutStyle
    val row = @Composable {
        PanguLedgerRow(
            title = item.name,
            metadata = "${item.members.size} members • Shared group",
            amount = null,
            status = "Active group",
            leading = {
                Text(
                    item.name.trim().firstOrNull()?.uppercase() ?: "P",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            onClick = { onOpenGroup(item) }
        )
    }
    when (layout) {
        PanguLayoutStyle.COMPACT_LEDGER -> Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            row()
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
        PanguLayoutStyle.CHAT_FIRST_STREAM -> Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .48f)
        ) { row() }
        PanguLayoutStyle.CHART_DASHBOARD -> Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) { row() }
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = LocalPanguExperience.current.tokens.cardColor.copy(alpha = .92f),
            shadowElevation = 3.dp
        ) { row() }
        else -> Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(radius),
            colors = CardDefaults.cardColors(containerColor = LocalPanguExperience.current.tokens.cardColor.copy(alpha = .88f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) { row() }
    }
}
