package com.splitmate.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Shared screen-level building blocks. They read the active experience locally so feature
 * screens can adopt a layout without threading theme arguments through business callbacks.
 */
@Composable
fun PanguExperiencePanel(
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    val experience = LocalPanguExperience.current
    val style = experience.layoutStyle
    val tokens = experience.tokens
    val radius = when (style) {
        PanguLayoutStyle.BENTO_GRID -> 24.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 18.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 28.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 8.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 30.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 22.dp
    }
    val inset = when (style) {
        PanguLayoutStyle.COMPACT_LEDGER -> 10.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 16.dp
        else -> 18.dp
    }
    val container = when (style) {
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> tokens.cardColor.copy(alpha = .88f)
        PanguLayoutStyle.COMPACT_LEDGER -> MaterialTheme.colorScheme.surface.copy(alpha = .24f)
        PanguLayoutStyle.CHART_DASHBOARD -> MaterialTheme.colorScheme.surface.copy(alpha = .94f)
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> tokens.cardColor.copy(alpha = .78f)
        PanguLayoutStyle.CHAT_FIRST_STREAM -> tokens.cardColor.copy(alpha = .56f)
        PanguLayoutStyle.BENTO_GRID -> tokens.cardColor.copy(alpha = .92f)
    }
    Surface(
        modifier = modifier
            .then(
                if (style == PanguLayoutStyle.COMPACT_LEDGER) Modifier
                    .border(BorderStroke(0.dp, Color.Transparent), RoundedCornerShape(radius))
                else Modifier
            ),
        shape = RoundedCornerShape(radius),
        color = container,
        border = when (style) {
            PanguLayoutStyle.COMPACT_LEDGER -> null
            PanguLayoutStyle.CHART_DASHBOARD -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
            PanguLayoutStyle.SWIPE_DECK_RADIAL -> BorderStroke(1.dp, accent.copy(alpha = .32f))
            PanguLayoutStyle.CHAT_FIRST_STREAM -> BorderStroke(1.dp, accent.copy(alpha = .24f))
            else -> BorderStroke(tokens.borderWidth.dp, tokens.borderBrush)
        },
        shadowElevation = when (style) {
            PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 8.dp
            PanguLayoutStyle.SWIPE_DECK_RADIAL -> 5.dp
            PanguLayoutStyle.CHAT_FIRST_STREAM -> 2.dp
            else -> 0.dp
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(inset),
            verticalArrangement = Arrangement.spacedBy(if (style == PanguLayoutStyle.COMPACT_LEDGER) 7.dp else 12.dp),
            content = content
        )
    }
}

@Composable
fun PanguExperienceHeading(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val experience = LocalPanguExperience.current
    val compact = experience.layoutStyle == PanguLayoutStyle.COMPACT_LEDGER
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 4.dp)) {
        Text(
            title,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PanguExperienceMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val style = LocalPanguExperience.current.layoutStyle
    val shape = when (style) {
        PanguLayoutStyle.COMPACT_LEDGER -> 4.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 10.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 18.dp
        else -> 14.dp
    }
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = if (style == PanguLayoutStyle.COLLAPSING_HERO_SHEET) .16f else .10f),
        shape = RoundedCornerShape(shape)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        }
    }
}
