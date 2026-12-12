package com.splitmate.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.splitmate.app.ui.components.FloatingGlassNavBar
import com.splitmate.app.ui.components.PanguNavItem

@Composable
fun PanguBottomNavigation(
    currentPage: Page,
    hasSelectedGroup: Boolean,
    onNavigate: (Page) -> Unit,
    onActivityWithoutGroup: () -> Unit,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.red < 0.2f
) {
    val pack = LocalPanguPack.current
    val items = listOf(
        PanguNavItem(Page.HOME.name, "Home", Icons.Default.Home, Icons.Default.Home),
        PanguNavItem(Page.GROUPS.name, "Groups", Icons.Default.Groups, Icons.Default.Groups),
        PanguNavItem(Page.DETAILS.name, "Activity", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
        PanguNavItem(Page.SETTINGS.name, "Profile", Icons.Default.Person, Icons.Default.Person)
    )
    fun navigate(route: String) {
        when (Page.valueOf(route)) {
            Page.DETAILS -> if (hasSelectedGroup) onNavigate(Page.DETAILS) else onActivityWithoutGroup()
            Page.HOME -> onNavigate(Page.HOME)
            Page.GROUPS -> onNavigate(Page.GROUPS)
            Page.SETTINGS -> onNavigate(Page.SETTINGS)
            else -> onNavigate(Page.HOME)
        }
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (pack.layout) {
            PackLayout.BENTO_GRID -> FloatingGlassNavBar(
                modifier = Modifier.widthIn(max = 560.dp),
                items = items,
                selectedRoute = currentPage.name,
                onItemSelected = ::navigate,
                darkTheme = darkTheme,
                horizontalMargin = 14.dp
            )
            PackLayout.CARDLESS_LEDGER -> NavigationBar(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                tonalElevation = 0.dp
            ) {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentPage.name == item.route,
                        onClick = { navigate(item.route) },
                        icon = { Icon(item.selectedIcon, contentDescription = item.label) },
                        label = { Text(item.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                        alwaysShowLabel = true,
                        colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.background,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
            PackLayout.CHART_FLOW_DASHBOARD -> Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                shape = CutCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
                shadowElevation = 0.dp
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    items.forEach { item ->
                        NavigationBarItem(
                            selected = currentPage.name == item.route,
                            onClick = { navigate(item.route) },
                            icon = { Icon(item.selectedIcon, contentDescription = item.label) },
                            label = { Text(item.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                            alwaysShowLabel = true,
                            colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
            PackLayout.COLLAPSING_HERO_SHEET, PackLayout.CHAT_FIRST_STREAM, PackLayout.SWIPE_DECK_RADIAL -> NavigationBar(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 2.dp
            ) {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentPage.name == item.route,
                        onClick = { navigate(item.route) },
                        icon = { Icon(item.selectedIcon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        alwaysShowLabel = true
                    )
                }
            }
        }
    }
}
