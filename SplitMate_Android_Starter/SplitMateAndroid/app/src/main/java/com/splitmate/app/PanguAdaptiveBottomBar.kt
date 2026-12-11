package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitmate.app.ui.components.PanguNavItem

@Composable
fun PanguAdaptiveBottomBar(
    currentPage: Page,
    items: List<PanguNavItem>,
    onNavigate: (String) -> Unit,
    onAddExpense: () -> Unit,
    darkTheme: Boolean
) {
    val experience = LocalPanguExperience.current
    val tokens = experience.tokens
    when (experience.navChrome) {
        PanguNavChrome.SOLID_DOCKED_BAR -> NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            items.forEach { item ->
                NavigationBarItem(
                    selected = currentPage.name == item.route,
                    onClick = { onNavigate(item.route) },
                    icon = { Icon(if (currentPage.name == item.route) item.selectedIcon else item.unselectedIcon, contentDescription = item.label) },
                    label = { Text(item.label) },
                    colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer)
                )
            }
            NavigationBarItem(selected = false, onClick = onAddExpense, icon = { Icon(Icons.Default.Add, null) }, label = { Text("Add") })
        }
        PanguNavChrome.HAIRLINE_MINIMAL_TABS -> Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color.Black.copy(alpha = .72f), RoundedCornerShape(0.dp))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                Column(Modifier.weight(1f).clickable { onNavigate(item.route) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (currentPage.name == item.route) item.selectedIcon else item.unselectedIcon, item.label, tint = if (currentPage.name == item.route) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    Text(item.label.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Box(Modifier.size(42.dp).background(Color.Transparent).border(1.dp, Color.Black).clickable(onClick = onAddExpense), contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "Add expense") }
        }
        PanguNavChrome.CYBER_HUD_DOCK -> Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                .background(Color(0xFF07111D)).border(1.dp, tokens.accent, RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val label = listOf("COMMAND", "FLEET", "LOGS", "PROFILE").getOrElse(index) { item.label.uppercase() }
                Column(Modifier.weight(1f).clickable { onNavigate(item.route) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (currentPage.name == item.route) item.selectedIcon else item.unselectedIcon, label, tint = if (currentPage.name == item.route) tokens.accent else Color(0xFF8194A8), modifier = Modifier.size(19.dp))
                    Text(label, color = if (currentPage.name == item.route) tokens.accent else Color(0xFF8194A8), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.clickable(onClick = onAddExpense).padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Add, "Split", tint = tokens.accent)
                Text("SPLIT", color = tokens.accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        PanguNavChrome.FLOATING_GLASS_PILL -> Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = .94f))
                .border(1.dp, tokens.borderBrush, RoundedCornerShape(28.dp))
                .padding(horizontal = 7.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = currentPage.name == item.route
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { onNavigate(item.route) }.background(if (selected) tokens.accent.copy(alpha = .15f) else Color.Transparent).padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (selected) item.selectedIcon else item.unselectedIcon, item.label, tint = if (selected) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    Text(item.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(50)).background(tokens.accent).clickable(onClick = onAddExpense), contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "Add expense", tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}
