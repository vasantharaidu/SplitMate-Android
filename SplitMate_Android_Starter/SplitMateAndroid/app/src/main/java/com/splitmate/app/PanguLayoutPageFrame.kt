package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Applies the selected information architecture to every destination rendered by PanguApp.
 * Individual screens retain ownership of their controls and data; this frame changes the
 * page-level grouping, density, and surface treatment consistently across destinations.
 */
@Composable
fun PanguLayoutPageFrame(
    layoutStyle: PanguLayoutStyle,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    when (layoutStyle) {
        PanguLayoutStyle.BENTO_GRID -> Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
        PanguLayoutStyle.CHART_DASHBOARD -> Column(
            modifier = modifier
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.20f))
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content
        )
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> Surface(
            modifier = modifier,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
            color = colors.surface.copy(alpha = 0.78f),
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
        PanguLayoutStyle.COMPACT_LEDGER -> Column(
            modifier = modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> Column(
            modifier = modifier
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.26f))
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            content = content
        )
        PanguLayoutStyle.CHAT_FIRST_STREAM -> Column(
            modifier = modifier
                .background(colors.surface.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}
