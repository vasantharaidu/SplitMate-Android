package com.splitmate.app.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ambient mesh background; glow positions scale with the available window size. */
@Composable
fun GlassMeshBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    Box(modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val base = if (darkTheme) listOf(Color(0xFF0A0F1D), Color(0xFF131B2E), Color(0xFF0B1322))
                else listOf(Color(0xFFEAF2FF), Color(0xFFF3EEFF), Color(0xFFE6F7F5))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(base)))
            val top = if (darkTheme) Color(0xFF3B4CCA).copy(alpha = .32f) else Color(0xFF8AB4F8).copy(alpha = .40f)
            val middle = if (darkTheme) Color(0xFF00BFA5).copy(alpha = .22f) else Color(0xFF7CE8D8).copy(alpha = .34f)
            val bottom = if (darkTheme) Color(0xFF8E24AA).copy(alpha = .20f) else Color(0xFFD7AEFB).copy(alpha = .30f)
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(top, Color.Transparent), Offset(widthPx * .25f, heightPx * .20f), widthPx * .78f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(middle, Color.Transparent), Offset(widthPx * .82f, heightPx * .58f), widthPx * .88f)))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(bottom, Color.Transparent), Offset(widthPx * .25f, heightPx * .92f), widthPx * .72f)))
        }
        content()
    }
}

/**
 * Translucent glass surface. The optional blur affects this surface's own layer;
 * it is not a true backdrop blur of sibling content behind the card.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    darkTheme: Boolean = isSystemInDarkTheme(),
    tintColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (onClick != null && pressed) .98f else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "glassCardScale")
    val fill = when {
        tintColor != null -> Brush.linearGradient(listOf(tintColor.copy(alpha = if (darkTheme) .26f else .20f), tintColor.copy(alpha = .10f)))
        darkTheme -> Brush.linearGradient(listOf(Color.White.copy(alpha = .15f), Color.White.copy(alpha = .07f)))
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = .82f), Color.White.copy(alpha = .64f)))
    }
    val rim = Brush.linearGradient(if (darkTheme) listOf(Color.White.copy(alpha = .42f), Color.White.copy(alpha = .10f), Color.White.copy(alpha = .20f)) else listOf(Color.White.copy(alpha = .95f), Color.White.copy(alpha = .38f), Color.White.copy(alpha = .72f)))
    Box(
        modifier.scale(scale).shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = .16f), spotColor = Color.Black.copy(alpha = .22f))
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick) else Modifier)
    ) {
        Box(Modifier.matchParentSize().background(fill).then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(12.dp) else Modifier))
        Box(Modifier.fillMaxWidth().border(1.dp, rim, shape).padding(contentPadding), content = content)
    }
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color? = null,
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "glassPillScale")
    val shape = CircleShape
    val fill = when {
        accentColor != null -> Brush.horizontalGradient(listOf(accentColor.copy(alpha = .88f), accentColor.copy(alpha = .68f)))
        darkTheme -> Brush.linearGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .10f)))
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = .90f), Color.White.copy(alpha = .72f)))
    }
    val foreground = if (accentColor != null || darkTheme) Color.White else Color(0xFF0F172A)
    Row(
        modifier.scale(scale).shadow(8.dp, shape, spotColor = Color.Black.copy(alpha = .18f)).clip(shape)
            .background(fill).border(1.dp, Color.White.copy(alpha = if (darkTheme) .42f else .82f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun GlassBalanceBadge(text: String, isPositive: Boolean, modifier: Modifier = Modifier) {
    val base = if (isPositive) Color(0xFF10B981) else Color(0xFFF59E0B)
    val foreground = if (isPositive) Color(0xFF047857) else Color(0xFFB45309)
    Box(modifier.clip(CircleShape).background(base.copy(alpha = .14f)).border(1.dp, base.copy(alpha = .42f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, color = if (MaterialTheme.colorScheme.background.red < .2f) base.copy(alpha = .95f) else foreground, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"))
    }
}

data class PanguNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun FloatingGlassNavBar(
    items: List<PanguNavItem>,
    selectedRoute: String,
    onItemSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    horizontalMargin: Dp = 16.dp
) {
    val shape = CircleShape
    val background = if (darkTheme) Brush.linearGradient(listOf(Color(0xFF1E293B).copy(alpha = .88f), Color(0xFF0F172A).copy(alpha = .92f)))
        else Brush.linearGradient(listOf(Color.White.copy(alpha = .92f), Color.White.copy(alpha = .78f)))
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = horizontalMargin, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(16.dp, shape, spotColor = Color.Black.copy(alpha = .22f)).clip(shape)
                .background(background).border(1.dp, Color.White.copy(alpha = if (darkTheme) .30f else .82f), shape).padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                GlassNavTab(item, item.route == selectedRoute, darkTheme) { onItemSelected(item.route) }
            }
        }
    }
}

@Composable
private fun RowScope.GlassNavTab(item: PanguNavItem, selected: Boolean, darkTheme: Boolean, onClick: () -> Unit) {
    val selectedBackground = if (darkTheme) Color.White.copy(alpha = .18f) else Color(0xFF0F172A).copy(alpha = .09f)
    val tint = when {
        selected && darkTheme -> Color.White
        selected -> Color(0xFF0F172A)
        darkTheme -> Color.White.copy(alpha = .62f)
        else -> Color(0xFF475569)
    }
    Column(
        Modifier.weight(1f).clip(CircleShape).background(if (selected) selectedBackground else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, Color.White.copy(alpha = if (darkTheme) .30f else .72f), CircleShape) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(item.label, color = tint, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
