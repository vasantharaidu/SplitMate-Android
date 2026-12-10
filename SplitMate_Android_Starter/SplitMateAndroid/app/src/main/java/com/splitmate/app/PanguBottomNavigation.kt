package com.splitmate.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import com.splitmate.app.ui.components.FloatingGlassNavBar
import com.splitmate.app.ui.components.PanguNavItem

/**
 * Glass-styled adapter. Page routing and the no-group Activity behaviour
 * remain owned by the existing app navigation state.
 */
@Composable
fun PanguBottomNavigation(
    currentPage: Page,
    hasSelectedGroup: Boolean,
    onNavigate: (Page) -> Unit,
    onActivityWithoutGroup: () -> Unit,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.red < 0.2f
) {
    val items = listOf(
        PanguNavItem(Page.HOME.name, "Home", Icons.Default.Home, Icons.Default.Home),
        PanguNavItem(Page.GROUPS.name, "Groups", Icons.Default.Groups, Icons.Default.Groups),
        PanguNavItem(Page.DETAILS.name, "Activity", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
        PanguNavItem(Page.SETTINGS.name, "Profile", Icons.Default.Person, Icons.Default.Person)
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    FloatingGlassNavBar(
        modifier = Modifier.widthIn(max = 560.dp),
        items = items,
        selectedRoute = currentPage.name,
        onItemSelected = { route ->
            when (Page.valueOf(route)) {
                Page.DETAILS -> if (hasSelectedGroup) onNavigate(Page.DETAILS) else onActivityWithoutGroup()
                Page.HOME -> onNavigate(Page.HOME)
                Page.GROUPS -> onNavigate(Page.GROUPS)
                Page.SETTINGS -> onNavigate(Page.SETTINGS)
                else -> onNavigate(Page.HOME)
            }
        },
        darkTheme = darkTheme,
        modifier = androidx.compose.ui.Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 12.dp).wrapContentWidth(),
        horizontalMargin = 14.dp
    )
    }
}
