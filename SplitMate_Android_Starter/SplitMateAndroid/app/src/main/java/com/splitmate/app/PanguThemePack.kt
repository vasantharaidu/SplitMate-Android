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
            "\nPay exactly $money to ${payeeName.ifBlank { "your group member" }} using this UPI link:\n$exactAmountUri"
        }.getOrElse { "\nUPI ID: $vpa (enter the exact amount $money)." }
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
        PanguThemePack("liquid_glass", "Liquid Glass", "Frosted glass · Geometric Sans · Bento Grid", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, geometric, PanguPackFont.GEOMETRIC_SANS, packSurfaces(Color(0xFF0B1120), Color(0xCC202D40), Color(0xFF26384D), Color(0xFF22D3EE), Color.White, Color(0x667CEBFA), 22f, 12f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("clean_light_bento", "Clean Light Bento", "Crisp white · Geometric Sans · Bento Grid", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, geometric, PanguPackFont.GEOMETRIC_SANS, packSurfaces(Color(0xFFF8FAFC), Color.White, Color(0xFFF1F5F9), Color(0xFF2563EB), Color(0xFF18212B), Color(0xFFD8E0EA), 18f, 3f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("neo_bank_dark", "Neo Bank Dark", "Deep navy · Cyan and amber · Analytics", PackLayout.CHART_FLOW_DASHBOARD, PackActionStyle.STANDARD_PILLS, geometric, PanguPackFont.GEOMETRIC_SANS, packSurfaces(Color(0xFF0B1120), Color(0xFF121D30), Color(0xFF192A40), Color(0xFF22D3EE), Color.White, Color(0xFF33465E), 20f, 5f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("vibrant_gradient", "Vibrant Gradient", "Violet · Rose · Amber · Rounded Playful", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, playful, PanguPackFont.ROUNDED_PLAYFUL, packSurfaces(Color(0xFF241B45), Color(0xFFFDF7FF), Color(0xFFFFE6F0), Color(0xFF9B5DE5), Color(0xFF241B35), Color(0x66D98BCB), 24f, 8f)) { n,a,u,p -> nudge(n,a,u,p,"playful") },
        PanguThemePack("swiss_editorial", "Swiss Editorial", "Warm paper · Editorial Serif · Compact Ledger", PackLayout.CARDLESS_LEDGER, PackActionStyle.INLINE_TEXT_LINKS, editorial, PanguPackFont.EDITORIAL_SERIF, packSurfaces(Color(0xFFFAF8F5), Color(0xFFFFFEFC), Color(0xFFF0EDE7), Color(0xFF242424), Color(0xFF20211F), Color(0xFF242424), 4f, 0f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("soft_pastel", "Soft Pastel", "Lavender · Cream · Rounded Playful", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, playful, PanguPackFont.ROUNDED_PLAYFUL, packSurfaces(Color(0xFFF3EFFB), Color(0xFFFFFCF4), Color(0xFFE9E1FA), Color(0xFF8172C8), Color(0xFF393447), Color(0xFFE1D9EF), 26f, 4f)) { n,a,u,p -> nudge(n,a,u,p,"playful") },
        PanguThemePack("playful_neo_brutalist", "Neo Brutalist", "Cream · Hard black edges · Compact Ledger", PackLayout.CARDLESS_LEDGER, PackActionStyle.SLIDERS_AND_KEYPAD, condensed, PanguPackFont.CONDENSED_UPPERCASE, packSurfaces(Color(0xFFFFFBEB), Color(0xFFFFFEF7), Color(0xFFFFE8A3), Color(0xFF171717), Color(0xFF171717), Color(0xFF171717), 8f, 0f, 2.5f)) { n,a,u,p -> nudge(n,a,u,p,"playful") },
        PanguThemePack("cyberpunk_hud", "Cyberpunk Neon", "Pitch dark · Teal and magenta · Terminal", PackLayout.CHART_FLOW_DASHBOARD, PackActionStyle.SLIDERS_AND_KEYPAD, terminal, PanguPackFont.MONOSPACE_TERMINAL, packSurfaces(Color(0xFF090A10), Color(0xFF111722), Color(0xFF1A2030), Color(0xFF00F5D4), Color(0xFFF7F7FF), Color(0xFF00D7C0), 12f, 0f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("organic_sage", "Organic Sage", "Sage · Linen · Editorial Serif", PackLayout.BENTO_GRID, PackActionStyle.STANDARD_PILLS, editorial, PanguPackFont.EDITORIAL_SERIF, packSurfaces(Color(0xFFE9EFE8), Color(0xFFFAFBF7), Color(0xFFE0E9DD), Color(0xFF4A6B53), Color(0xFF26352A), Color(0xFFD0DCCF), 22f, 3f)) { n,a,u,p -> nudge(n,a,u,p) },
        PanguThemePack("luxury_obsidian", "Luxury Obsidian", "Deep black · Metallic gold · Editorial Serif", PackLayout.COLLAPSING_HERO_SHEET, PackActionStyle.INLINE_TEXT_LINKS, editorial, PanguPackFont.EDITORIAL_SERIF, packSurfaces(Color(0xFF070708), Color(0xFF111113), Color(0xFF1B1A17), Color(0xFFD4AF37), Color(0xFFF5EEDC), Color(0xFF6E5A2C), 18f, 6f)) { n,a,u,p -> nudge(n,a,u,p,"diplomat") }
    )

    val default: PanguThemePack get() = all.first()
    fun byId(id: String?): PanguThemePack = all.firstOrNull { it.id == id } ?: when (id) { "dynamic_gestural", "ai_diplomat_chat" -> all.first(); "cyberpunk_hud" -> all[7]; else -> default }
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
