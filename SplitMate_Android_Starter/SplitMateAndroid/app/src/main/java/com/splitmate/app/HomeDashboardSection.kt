package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitmate.app.ui.components.GlassCard
import kotlin.math.abs
import java.util.Calendar

@Composable
fun HomeDashboardSection(
    displayName: String,
    groups: List<Group>,
    selectedGroup: Group?,
    currentUid: String,
    expenses: List<Expense>,
    balances: Map<String, Double>,
    currentMemberName: (String, String) -> String,
    onViewGroups: () -> Unit,
    onCreateGroup: () -> Unit,
    onOpenSelectedGroup: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenGroup: (Group) -> Unit
) {
    val layout = LocalPanguExperience.current.layoutStyle
    val pack = LocalPanguPack.current
    val sectionGap = when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 14.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 18.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 22.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 8.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 20.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 12.dp
    }
    val heroRadius = when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 24.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 16.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 32.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 6.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 30.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 18.dp
    }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = if (hour < 12) "morning" else if (hour < 17) "afternoon" else "evening"
    val totalSpend = expenses.sumOf { it.amount }
    val yourShareSpend = expenses.sumOf { it.shares[currentUid] ?: 0.0 }
    val yourBalance = balances[currentUid] ?: 0.0
    val deckState = rememberLazyListState()
    val deckFling = rememberSnapFlingBehavior(lazyListState = deckState)

    Column(verticalArrangement = Arrangement.spacedBy(sectionGap), modifier = Modifier.fillMaxWidth()) {
        Text(
            "Good $greeting, ${displayName.trim().ifBlank { "there" }}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            when (layout) { PanguLayoutStyle.BENTO_GRID -> "Everything shared, at a glance."; PanguLayoutStyle.CHART_DASHBOARD -> "Your shared money, measured."; PanguLayoutStyle.COLLAPSING_HERO_SHEET -> "A clearer view of what you share."; PanguLayoutStyle.COMPACT_LEDGER -> "Your shared ledger."; PanguLayoutStyle.SWIPE_DECK_RADIAL -> "Your groups. Your flow."; PanguLayoutStyle.CHAT_FIRST_STREAM -> "Shared money, in conversation." },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )

        val overviewContent: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (selectedGroup != null) {
                    Text(
                        "GROUP BALANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        selectedGroup.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "₹${"%.2f".format(abs(yourBalance))}",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        when {
                            yourBalance < -0.01 -> "You need to pay this group"
                            yourBalance > 0.01 -> "This group owes you"
                            else -> "You are all settled up"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("YOU OWE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                                Text("₹${"%.2f".format(abs(yourBalance.coerceAtMost(0.0)))}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("YOU ARE OWED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                                Text("₹${"%.2f".format(yourBalance.coerceAtLeast(0.0))}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Group spending", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${"%.2f".format(totalSpend)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Your share", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${"%.2f".format(yourShareSpend)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        "PANGU OVERVIEW",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${groups.size} active ${if (groups.size == 1) "group" else "groups"}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Create or open a group to see its balance, shared spending and settlement status.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        when (layout) {
            PanguLayoutStyle.COMPACT_LEDGER -> Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                overviewContent()
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            }
            PanguLayoutStyle.COLLAPSING_HERO_SHEET -> Column(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(pack.surfaces.backgroundBrush, RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                        .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 24.dp)
                ) { overviewContent() }
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).offset(y = (-8).dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 7.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .25f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("SHARED GROUPS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(groups.size.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("TOTAL SPEND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("₹${"%.0f".format(totalSpend)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            PanguLayoutStyle.CHART_DASHBOARD -> Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) { overviewContent() }
            else -> GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(heroRadius),
                contentPadding = PaddingValues(20.dp),
                tintColor = Color(0xFF3978D8)
            ) { overviewContent() }
        }

        // Compact icon-led shortcuts keep key destinations visible without changing navigation.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedButton(
                onClick = onViewGroups,
                modifier = Modifier.weight(1f).height(76.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text("Groups", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Button(
                onClick = onCreateGroup,
                modifier = Modifier.weight(1f).height(76.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text("New group", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onOpenReports,
                modifier = Modifier.weight(1f).height(76.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text("Reports", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onOpenFaq,
                modifier = Modifier.weight(1f).height(76.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text("Help", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }

        val netPosition = balances[currentUid] ?: 0.0
        if (layout == PanguLayoutStyle.BENTO_GRID) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanguExperienceMetric("Groups", groups.size.toString(), Modifier.weight(1f))
                PanguExperienceMetric("Group spend", "₹${"%.0f".format(totalSpend)}", Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
            }
            PanguExperienceMetric(
                if (netPosition < -0.01) "You owe" else "You are owed",
                "₹${"%.0f".format(abs(netPosition))}",
                Modifier.fillMaxWidth(),
                if (netPosition < -0.01) Color(0xFFDC5656) else Color(0xFF087F5B)
            )
        } else if (layout == PanguLayoutStyle.CHAT_FIRST_STREAM) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (netPosition < -0.01) "You owe" else "You are owed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("₹${"%.2f".format(abs(netPosition))}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PanguExperienceMetric("Groups", groups.size.toString(), Modifier.weight(1f))
                PanguExperienceMetric("Group spend", "₹${"%.0f".format(totalSpend)}", Modifier.weight(1.25f), MaterialTheme.colorScheme.tertiary)
                PanguExperienceMetric(
                    if (netPosition < -0.01) "You owe" else "You are owed",
                    "₹${"%.0f".format(abs(netPosition))}",
                    Modifier.weight(1.15f),
                    if (netPosition < -0.01) Color(0xFFDC5656) else Color(0xFF087F5B)
                )
            }
        }

        if (layout == PanguLayoutStyle.CHART_DASHBOARD) {
            val ringProgress = (abs(yourBalance) / (totalSpend.coerceAtLeast(1.0))).toFloat().coerceIn(0.04f, 1f)
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { ringProgress }, modifier = Modifier.size(112.dp), strokeWidth = 9.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("₹${"%.0f".format(abs(yourBalance))}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("NET", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Balance health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (yourBalance < -0.01) "Amount to settle" else if (yourBalance > 0.01) "Amount to receive" else "All settled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Based on recorded shared expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val debtPlan = selectedGroup?.let { DebtSimplifier.suggestions(it.members, balances) }.orEmpty()
            if (debtPlan.isNotEmpty()) {
                Text("Who pays whom", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                debtPlan.forEach { debt ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${debt.from.name}  →  ${debt.to.name}", style = MaterialTheme.typography.bodyMedium)
                        Text("₹${"%.2f".format(debt.amount)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (layout == PanguLayoutStyle.CHART_DASHBOARD && expenses.isNotEmpty()) {
            val categoryTotals = expenses.groupBy { it.category }.mapValues { entry -> entry.value.sumOf { it.amount } }
                .toList().sortedByDescending { it.second }.take(4)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(16.dp),
                tintColor = MaterialTheme.colorScheme.tertiary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Spending analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface)
                    categoryTotals.forEach { (category, amount) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                Text("₹${"%.0f".format(amount)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            LinearProgressIndicator(
                                progress = { if (totalSpend > 0.0) (amount / totalSpend).toFloat() else 0f },
                                modifier = Modifier.fillMaxWidth().height(7.dp),
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (selectedGroup != null) {
            Text("At a glance", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(heroRadius),
                contentPadding = PaddingValues(18.dp),
                tintColor = Color(0xFF8B6AD9)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(selectedGroup.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text("${selectedGroup.members.size} members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                    Text("₹${"%.2f".format(totalSpend)}", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text("Total group spending", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Your share", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${"%.2f".format(yourShareSpend)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("You owe", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "₹${"%.2f".format(abs(yourBalance.coerceAtMost(0.0)))}",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFDC5656),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("You are owed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "₹${"%.2f".format(yourBalance.coerceAtLeast(0.0))}",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFF087F5B),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenSelectedGroup, modifier = Modifier.weight(1f)) { Text("Open group") }
                        OutlinedButton(onClick = onOpenReports, modifier = Modifier.weight(1f)) { Text("Reports") }
                    }
                }
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(20.dp),
                tintColor = Color(0xFF0F9B8E)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    Text("Start with a group", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text("Create a group for a trip, home, event or shared plan—or join one with an invite.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onViewGroups, modifier = Modifier.fillMaxWidth()) { Text("Create or join a group") }
                }
            }
        }

        if (groups.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent groups", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                TextButton(onClick = onViewGroups) { Text("See all") }
            }
            if (layout == PanguLayoutStyle.SWIPE_DECK_RADIAL || layout == PanguLayoutStyle.CHAT_FIRST_STREAM) {
                Text(
                    "SWIPE TO EXPLORE  •  ${groups.size} GROUPS",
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
                    items(groups.take(3), key = { it.id }) { group ->
                        RecentGroupDeckCard(group, heroRadius, onOpenGroup, Modifier.width(292.dp))
                    }
                }
                PanguSwipeDeckIndicator(
                    count = groups.take(3).size,
                    selectedIndex = deckState.firstVisibleItemIndex.coerceIn(0, (groups.take(3).size - 1).coerceAtLeast(0))
                )
            } else {
                groups.take(3).forEach { group ->
                    RecentGroupDeckCard(group, heroRadius, onOpenGroup, Modifier.fillMaxWidth())
                }
            }
        }

        if (expenses.isNotEmpty()) {
            Text("Latest activity", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            expenses.sortedByDescending { it.createdAt }.take(3).forEach { expense ->
                val activityRow: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        CategoryIcon(expense.category, 42.dp)
                        Column(Modifier.weight(1f)) {
                            Text(expense.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("${expense.category} • Paid by ${currentMemberName(expense.paidBy, expense.paidByName)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("₹${"%.2f".format(expense.amount)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    }
                }
                if (layout == PanguLayoutStyle.COMPACT_LEDGER) {
                    Column { activityRow(); HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant) }
                } else if (layout == PanguLayoutStyle.CHAT_FIRST_STREAM) {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), RoundedCornerShape(18.dp)).padding(horizontal = 12.dp)) { activityRow() }
                } else {
                    GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(heroRadius), contentPadding = PaddingValues(horizontal = 13.dp), tintColor = Color(0xFF159B8E)) { activityRow() }
                }
            }
        }
    }
}

@Composable
private fun RecentGroupDeckCard(
    group: Group,
    radius: androidx.compose.ui.unit.Dp,
    onOpenGroup: (Group) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(radius),
        contentPadding = PaddingValues(14.dp),
        tintColor = Color(0xFF4D83CF),
        onClick = { onOpenGroup(group) }
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(46.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(group.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text("${group.members.size} members", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ArrowForward, contentDescription = "Open group", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
