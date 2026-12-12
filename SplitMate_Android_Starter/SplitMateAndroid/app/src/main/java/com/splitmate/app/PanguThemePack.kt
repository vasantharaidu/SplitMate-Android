package com.splitmate.app

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.luminance

enum class PackLayout { BENTO_GRID, CARDLESS_LEDGER, CHART_FLOW_DASHBOARD, COLLAPSING_HERO_SHEET, CHAT_FIRST_STREAM }
enum class PackActionStyle { STANDARD_PILLS, SWIPE_AND_RADIAL_DIAL, INLINE_TEXT_LINKS, SLIDERS_AND_KEYPAD, ONE_TAP_CHAT_NUDGE }
enum class PanguPackFont { GEOMETRIC_SANS, EDITORIAL_SERIF, CONDENSED_UPPERCASE, MONOSPACE_TERMINAL, ROUNDED_PLAYFUL }

data class PanguPackSurfaces(
    val background: Color, val surface: Color, val elevatedSurface: Color, val accent: Color,
    val onBackground: Color, val border: Color, val borderWidthDp: Float, val cornerRadiusDp: Float,
    val shadowElevationDp: Float, val backgroundBrush: Brush
)

data class PanguThemePack(
    val id: String, val name: String, val tagline: String, val layout: PackLayout,
    val actionStyle: PackActionStyle, val typography: Typography, val font: PanguPackFont,
    val surfaces: PanguPackSurfaces,
    val formatNudge: (memberName: String, amount: Double, upiId: String, payeeName: String) -> String
)

private fun packTypography(font: FontFamily, condensed: Boolean = false): Typography {
    val base = Typography()
    fun TextStyle.packed() = copy(
        fontFamily = font,
        fontFeatureSettings = "tnum",
        letterSpacing = if (condensed) (-0.25).sp else letterSpacing
    )
    return Typography(
        displayLarge = base.displayLarge.packed(), displayMedium = base.displayMedium.packed(),
        displaySmall = base.displaySmall.packed(), headlineLarge = base.headlineLarge.packed(),
        headlineMedium = base.headlineMedium.packed(), headlineSmall = base.headlineSmall.packed(),
        titleLarge = base.titleLarge.packed(), titleMedium = base.titleMedium.packed(),
        titleSmall = base.titleSmall.packed(), bodyLarge = base.bodyLarge.packed(),
        bodyMedium = base.bodyMedium.packed(), bodySmall = base.bodySmall.packed(),
        labelLarge = base.labelLarge.packed(), labelMedium = base.labelMedium.packed(),
        labelSmall = base.labelSmall.packed()
    )
}

private fun nudge(name: String, amount: Double, upi: String, payeeName: String, tone: String = "friendly"): String {
    val money = "₹" + String.format(java.util.Locale("en", "IN"), "%,.2f", amount)
    val member = name.trim().ifBlank { "there" }
    val amountPaise = kotlin.math.round(amount * 100.0).toLong()
    val payment = upi.trim().takeIf { it.isNotBlank() }?.let { vpa ->
        runCatching {
            val exactAmountUri = UpiQrCode.paymentUri(vpa, payeeName, amountPaise)
            "\\nPay exactly $money to ${payeeName.ifBlank { "your group member" }} using this UPI link:\\n$exactAmountUri"
        }.getOrElse { "\\nUPI ID: $vpa (enter the exact amount $money)." }
    }.orEmpty()
    return when (tone) {
        "diplomat" -> "Hello $member, a friendly reminder that $money is pending for our shared expense. Please settle it whenever convenient.$payment Thank you."
        "playful" -> "Hey $member! Our shared tab says $money is still pending. Let's close the loop when you get a moment!$payment"
        else -> "Hi $member, $money is pending for our shared expense. Please settle when convenient.$payment"
    }
}

private fun packSurfaces(
    background: Color, surface: Color, elevated: Color, accent: Color, foreground: Color,
    border: Color, radius: Float, shadow: Float, borderWidth: Float = 1f
) = PanguPackSurfaces(background, surface, elevated, accent, foreground, border, borderWidth, radius, shadow,
    Brush.linearGradient(listOf(background, accent.copy(alpha = 0.22f), background)))

object PanguThemePacks {
    private val geometric = packTypography(FontFamily.SansSerif)
    private val editorial = packTypography(FontFamily.Serif)
    private val condensed = packTypography(FontFamily.SansSerif, condensed = true)
    private val terminal = packTypography(FontFamily.Monospace)
    private val playful = packTypography(FontFamily.Cursive)

    val all = listOf(
        PanguThemePack("liquid_glass", "Liquid Glass", "Frosted depth with fluid balance cards", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, geometric, PanguPackFont.GEOMETRIC_SANS, packSurfaces(Color(0xFF0B1120), Color(0xCC202D40), Color(0xFF26384D), Color(0xFF22D3EE), Color.White, Color(0x667CEBFA), 24f, 12f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("clean_light_bento", "Clean Light Bento", "Bright, calm and highly scannable", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, condensed, PanguPackFont.CONDENSED_UPPERCASE, packSurfaces(Color(0xFFF5F8F7), Color.White, Color(0xFFEAF2EF), Color(0xFF167D62), Color(0xFF17231F), Color(0xFFD9E4DF), 20f, 3f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("swiss_editorial", "Swiss Editorial", "Paper-like ledger with typographic precision", PackLayout.CARDLESS_LEDGER, PackActionStyle.INLINE_TEXT_LINKS, editorial, PanguPackFont.EDITORIAL_SERIF, packSurfaces(Color(0xFFF1EFE9), Color(0xFFF1EFE9), Color(0xFFE8E4DA), Color(0xFF1E2924), Color(0xFF20211F), Color(0xFFB9B5AA), 4f, 0f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("dynamic_gestural", "Dynamic Gestural", "Motion-led cards and tactile actions", PackLayout.CHAT_FIRST_STREAM, PackActionStyle.SWIPE_AND_RADIAL_DIAL, geometric, PanguPackFont.GEOMETRIC_SANS, packSurfaces(Color(0xFF10162A), Color(0xFF1B2946), Color(0xFF24395C), Color(0xFF54D9F2), Color(0xFFF5FAFF), Color(0xFF45618E), 28f, 8f)) { n,a,u,p -> nudge(n,a,u,p,"playful") },
        PanguThemePack("cyberpunk_hud", "Cyberpunk HUD", "Terminal precision with live telemetry", PackLayout.CHART_FLOW_DASHBOARD, PackActionStyle.SLIDERS_AND_KEYPAD, terminal, PanguPackFont.MONOSPACE_TERMINAL, packSurfaces(Color(0xFF050A12), Color(0xFF0E1B29), Color(0xFF142638), Color(0xFF00F5D4), Color(0xFFE9FFFF), Color(0xFF00BFA8), 10f, 0f, 1.5f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("playful_neo_brutalist", "Playful Neo-Brutalist", "Bold blocks, friendly type and direct controls", PackLayout.BENTO_GRID, PackActionStyle.SLIDERS_AND_KEYPAD, playful, PanguPackFont.ROUNDED_PLAYFUL, packSurfaces(Color(0xFFFFF8E8), Color.White, Color(0xFFFFE7A3), Color(0xFF202020), Color(0xFF171717), Color(0xFF171717), 12f, 0f, 2f)) { n,a,u,p -> nudge(n,a,u,p,"playful") },
        PanguThemePack("luxury_obsidian", "Luxury Obsidian", "Quiet premium surfaces with gold accents", PackLayout.COLLAPSING_HERO_SHEET, PackActionStyle.INLINE_TEXT_LINKS, editorial, PanguPackFont.EDITORIAL_SERIF, packSurfaces(Color(0xFF09090B), Color(0xFF141417), Color(0xFF1D1B18), Color(0xFFD4AF37), Color(0xFFF5EEDC), Color(0xFF6E5A2C), 18f, 6f)) { n,a,u,p -> nudge(n,a,u,p,"diplomat") },
        PanguThemePack("ai_diplomat_chat", "AI Diplomat Chat", "Conversation-first settlements with considerate nudges", PackLayout.CHAT_FIRST_STREAM, PackActionStyle.ONE_TAP_CHAT_NUDGE, geometric, PanguPackFont.GEOMETRIC_SANS, packSurfaces(Color(0xFF101C25), Color(0xFF192B36), Color(0xFF203B47), Color(0xFF7ED6C1), Color(0xFFF0FAF7), Color(0xFF426B6B), 24f, 7f)) { n,a,u,p -> nudge(n,a,u,p,"diplomat") }
    )

    val default: PanguThemePack get() = all.first()
    fun byId(id: String?): PanguThemePack = all.firstOrNull { it.id == id } ?: default
}

fun panguPackColorScheme(pack: PanguThemePack) = with(pack.surfaces) {
    val light = background.luminance() > 0.45f
    if (light) lightColorScheme(
        primary = accent, onPrimary = if (accent.luminance() > 0.45f) Color(0xFF101010) else Color.White,
        secondary = accent, tertiary = Color(0xFF269B78), background = background, surface = surface,
        surfaceVariant = elevatedSurface, onBackground = onBackground, onSurface = onBackground,
        onSurfaceVariant = onBackground.copy(alpha = 0.72f), outline = border
    ) else darkColorScheme(
        primary = accent, onPrimary = background, secondary = accent, tertiary = Color(0xFF63D7A6),
        background = background, surface = surface, surfaceVariant = elevatedSurface,
        onBackground = onBackground, onSurface = onBackground,
        onSurfaceVariant = onBackground.copy(alpha = 0.72f), outline = border
    )
}

val LocalPanguPack = staticCompositionLocalOf { PanguThemePacks.default }
