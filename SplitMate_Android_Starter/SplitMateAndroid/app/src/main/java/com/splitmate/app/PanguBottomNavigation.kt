package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PanguBottomNavigation(
    currentPage: Page,
    hasSelectedGroup: Boolean,
    onNavigate: (Page) -> Unit,
    onActivityWithoutGroup: () -> Unit
) {
    val glassShape = RoundedCornerShape(28.dp)
    NavigationBar(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .shadow(16.dp, glassShape, ambientColor = Color(0x220B6E4F), spotColor = Color(0x220B6E4F))
            .clip(glassShape)
            .background(
                Brush.verticalGradient(listOf(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.64f)
                )),
                glassShape
            )
            .border(1.dp, Brush.verticalGradient(listOf(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            )), glassShape),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = currentPage == Page.HOME,
            onClick = { onNavigate(Page.HOME) },
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home", fontWeight = if (currentPage == Page.HOME) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            )
        )
        NavigationBarItem(
            selected = currentPage == Page.GROUPS,
            onClick = { onNavigate(Page.GROUPS) },
            icon = { Icon(Icons.Default.Groups, contentDescription = "Groups") },
            label = { Text("Groups", fontWeight = if (currentPage == Page.GROUPS) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant, indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
        )
        NavigationBarItem(
            selected = currentPage == Page.DETAILS,
            onClick = {
                if (hasSelectedGroup) onNavigate(Page.DETAILS) else onActivityWithoutGroup()
            },
            icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Activity") },
            label = { Text("Activity", fontWeight = if (currentPage == Page.DETAILS) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2563EB))
        )
        NavigationBarItem(
            selected = currentPage == Page.SETTINGS,
            onClick = { onNavigate(Page.SETTINGS) },
            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
            label = { Text("Profile", fontWeight = if (currentPage == Page.SETTINGS) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2563EB))
        )
    }
}
