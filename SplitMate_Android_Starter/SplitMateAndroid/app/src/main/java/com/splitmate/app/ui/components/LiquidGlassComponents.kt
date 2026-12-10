package com.splitmate.app.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ambient mesh background; glow positions scale with the available window size. */
@Composable
fun GlassMeshBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = MaterialTheme.colorScheme.background.red < 0.2f,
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
 * Layered translucent glass surface with a bright specular rim and soft inner sheen.
 * Compose's standard blur modifier is intentionally not used: it blurs this layer,
 * not the content behind it. This treatment remains consistent on older Android versions.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    darkTheme: Boolean = MaterialTheme.colorScheme.background.red < 0.2f,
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
        Box(Modifier.matchParentSize().background(fill))
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (darkTheme) .13f else .38f),
                        Color.Transparent,
                        Color.Transparent,
                        Color.Black.copy(alpha = if (darkTheme) .08f else .025f)
                    )
                )
            )
        )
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
    darkTheme: Boolean = MaterialTheme.colorScheme.background.red < 0.2f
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
            .background(fill).border(1.dp, Color.White.copy(alpha = if (darkTheme) .48f else .90f), shape)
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
    darkTheme: Boolean = MaterialTheme.colorScheme.background.red < 0.2f,
    horizontalMargin: Dp = 16.dp
) {
    val shape = RoundedCornerShape(30.dp)
    val background = if (darkTheme) {
        Brush.linearGradient(listOf(Color(0xFF26354B).copy(alpha = .94f), Color(0xFF111B2D).copy(alpha = .96f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = .97f), Color(0xFFEAF1FC).copy(alpha = .91f)))
    }
    val rim = Brush.linearGradient(
        if (darkTheme) listOf(Color.White.copy(alpha = .58f), Color(0xFF9BB8E8).copy(alpha = .16f), Color.White.copy(alpha = .30f))
        else listOf(Color.White, Color(0xFFB9CBE7).copy(alpha = .62f), Color.White.copy(alpha = .90f))
    )
    Box(
        modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = horizontalMargin, vertical = 10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth()
                .shadow(22.dp, shape, ambientColor = Color.Black.copy(alpha = .14f), spotColor = Color.Black.copy(alpha = .26f))
                .clip(shape)
                .background(background)
                .border(1.dp, rim, shape)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                GlassNavTab(item, item.route == selectedRoute, darkTheme) { onItemSelected(item.route) }
            }
        }
        // A narrow top-edge reflection gives the floating surface a glass-like highlight.
        Box(
            Modifier.align(Alignment.TopCenter).padding(horizontal = 30.dp)
                .fillMaxWidth().height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (darkTheme) .62f else .95f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun RowScope.GlassNavTab(item: PanguNavItem, selected: Boolean, darkTheme: Boolean, onClick: () -> Unit) {
    val selectedFill = if (darkTheme) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = .27f), Color(0xFF9BC5FF).copy(alpha = .14f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = .98f), Color(0xFFDCE9FF).copy(alpha = .78f)))
    }
    val selectedColor by animateColorAsState(
        targetValue = if (selected) {
            if (darkTheme) Color.White else Color(0xFF10213D)
        } else {
            if (darkTheme) Color(0xFFE0E9F7).copy(alpha = .86f) else Color(0xFF33445F)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassNavContentColor"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) .96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glassNavPress"
    )
    Column(
        Modifier.weight(1f).scale(pressScale).clip(RoundedCornerShape(24.dp))
            .then(if (selected) Modifier.background(selectedFill).border(
                1.dp,
                Color.White.copy(alpha = if (darkTheme) .44f else .95f),
                RoundedCornerShape(24.dp)
            ) else Modifier)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 2.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = null,
            tint = selectedColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.label,
            color = selectedColor,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
