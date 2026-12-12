package com.splitmate.app

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Typography

enum class PanguLayoutStyle { BENTO_GRID, CHART_DASHBOARD, COLLAPSING_HERO_SHEET, COMPACT_LEDGER, SWIPE_DECK_RADIAL, CHAT_FIRST_STREAM }
enum class PanguMotionSpec { FLUID_SPRING, CRISP_EDITORIAL_SNAP, KINETIC_SWIPE_FLOW, PULSE_TELEMETRY }
enum class PanguNavChrome { FLOATING_GLASS_PILL, SOLID_DOCKED_BAR, HAIRLINE_MINIMAL_TABS, CYBER_HUD_DOCK }

data class PanguDesignTokens(
    val backgroundBrush: Brush,
    val cardColor: Color,
    val borderWidth: Float,
    val borderBrush: Brush,
    val cornerRadiusDp: Float,
    val hardShadow: Boolean,
    val accent: Color,
    val onBackground: Color
)

data class PanguExperience(
    val layoutStyle: PanguLayoutStyle,
    val motionSpec: PanguMotionSpec,
    val navChrome: PanguNavChrome,
    val tokens: PanguDesignTokens,
    val typography: Typography,
    val persona: PanguPersona,
    val interactionMode: PanguMotionMode = PanguMotionMode.SMOOTH_MINIMAL,
    val animationIntensity: PanguAnimationIntensity = PanguAnimationIntensity.EXPRESSIVE,
    val hapticsEnabled: Boolean = true,
    val copyLanguage: PanguCopyLanguage = PanguCopyLanguage.MULTILINGUAL,
    val contextualSuggestions: Boolean = true
)

fun panguFontFamilyForSkin(skin: PanguSkin): FontFamily = when (skin) {
    PanguSkin.SWISS_EDITORIAL, PanguSkin.EDITORIAL_LEDGER,
    PanguSkin.PREMIUM_LUXURY_OBSIDIAN -> FontFamily.Serif
    PanguSkin.CYBERPUNK_NEON_TECH, PanguSkin.NEO_BANK_DARK,
    PanguSkin.NEON_PULSE -> FontFamily.Monospace
    PanguSkin.PLAYFUL_NEO_BRUTALIST, PanguSkin.SOFT_PASTEL_ELEVATED,
    PanguSkin.FRIENDLY_CANVAS -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

fun panguTypographyForSkin(skin: PanguSkin): Typography {
    val font = panguFontFamilyForSkin(skin)
    val base = Typography()
    fun androidx.compose.ui.text.TextStyle.withSkinFont() = copy(fontFamily = font, fontFeatureSettings = "tnum")
    return Typography(
        displayLarge = base.displayLarge.withSkinFont(), displayMedium = base.displayMedium.withSkinFont(),
        displaySmall = base.displaySmall.withSkinFont(), headlineLarge = base.headlineLarge.withSkinFont(),
        headlineMedium = base.headlineMedium.withSkinFont(), headlineSmall = base.headlineSmall.withSkinFont(),
        titleLarge = base.titleLarge.withSkinFont(), titleMedium = base.titleMedium.withSkinFont(),
        titleSmall = base.titleSmall.withSkinFont(), bodyLarge = base.bodyLarge.withSkinFont(),
        bodyMedium = base.bodyMedium.withSkinFont(), bodySmall = base.bodySmall.withSkinFont(),
        labelLarge = base.labelLarge.withSkinFont(), labelMedium = base.labelMedium.withSkinFont(),
        labelSmall = base.labelSmall.withSkinFont()
    )
}

val LocalPanguExperience = staticCompositionLocalOf {
    PanguExperience(
        layoutStyle = PanguLayoutStyle.BENTO_GRID,
        motionSpec = PanguMotionSpec.FLUID_SPRING,
        navChrome = PanguNavChrome.FLOATING_GLASS_PILL,
        tokens = PanguDesignTokens(
            Brush.verticalGradient(listOf(Color(0xFF0B1120), Color(0xFF102B35))),
            Color(0xFF202D40), 1f, Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x3322D3EE))),
            20f, false, Color(0xFF22D3EE), Color.White
        ),
        typography = panguTypographyForSkin(PanguSkin.CLEAN_LIGHT_BENTO),
        persona = PanguPersona.FRIENDLY_COMPANION
    )
}

/** Resolves every experience dimension from persisted Theme Studio choices. */
fun panguExperienceFor(settings: PanguThemeSettings): PanguExperience {
    val skin = settings.skin
    val light = skin in setOf(
        PanguSkin.CLEAN_LIGHT_BENTO, PanguSkin.SWISS_EDITORIAL,
        PanguSkin.SOFT_PASTEL_ELEVATED, PanguSkin.PLAYFUL_NEO_BRUTALIST,
        PanguSkin.ORGANIC_SAGE_MINIMAL, PanguSkin.EDITORIAL_LEDGER,
        PanguSkin.FRIENDLY_CANVAS
    )
    val palette = when (skin) {
        PanguSkin.CLEAN_LIGHT_BENTO -> listOf(Color(0xFFF8FAFC), Color.White, Color(0xFF269B78), Color(0xFFE8EDF1))
        PanguSkin.NEO_BANK_DARK -> listOf(Color(0xFF0F1419), Color(0xFF182026), Color(0xFF10B981), Color(0xFF29343D))
        PanguSkin.VIBRANT_GRADIENT_HERO -> listOf(Color(0xFF1E1B4B), Color(0xFF25245A), Color(0xFF0D9488), Color(0xFF6257C9))
        PanguSkin.SWISS_EDITORIAL -> listOf(Color(0xFFF3F2EE), Color(0xFFFAF9F6), Color(0xFF171717), Color(0xFF171717))
        PanguSkin.SOFT_PASTEL_ELEVATED -> listOf(Color(0xFFF5EFE6), Color(0xFFF9F4EC), Color(0xFF3D5A80), Color(0xFFE7DCCE))
        PanguSkin.PLAYFUL_NEO_BRUTALIST -> listOf(Color(0xFFFDF8E7), Color.White, Color(0xFFFACC15), Color(0xFF111827))
        PanguSkin.CYBERPUNK_NEON_TECH -> listOf(Color(0xFF060B14), Color(0xFF111D2B), Color(0xFF00F5D4), Color(0xFF00F5D4))
        PanguSkin.ORGANIC_SAGE_MINIMAL -> listOf(Color(0xFFEDF1EC), Color(0xFFFAFBF9), Color(0xFF4A6B53), Color(0xFFDCE5DA))
        PanguSkin.PREMIUM_LUXURY_OBSIDIAN -> listOf(Color(0xFF09090B), Color(0xFF121215), Color(0xFFD4AF37), Color(0xFF5D4B25))
        PanguSkin.DYNAMIC_SWIPE_GESTURAL -> listOf(Color(0xFF0D1326), Color(0xFF192544), Color(0xFF35D9F5), Color(0xFF4F70D8))
        PanguSkin.AURORA_GLASS -> listOf(Color(0xFF101827), Color(0xCC26364A), Color(0xFF8BE9E1), Color(0xFF463B78))
        PanguSkin.EDITORIAL_LEDGER -> listOf(Color(0xFFF1EEE7), Color(0xFFFAF8F2), Color(0xFF294C45), Color(0xFFD6D0C5))
        PanguSkin.NEON_PULSE -> listOf(Color(0xFF090B18), Color(0xFF171A2D), Color(0xFFFF4FD8), Color(0xFF51406D))
        PanguSkin.FRIENDLY_CANVAS -> listOf(Color(0xFFFFF5EC), Color(0xFFFFFCF8), Color(0xFF6B7FA6), Color(0xFFEEDFD3))
        else -> listOf(Color(0xFF0B1120), Color(0xFF202D40), Color(0xFF22D3EE), Color(0x66FFFFFF))
    }
    val skinTypography = panguTypographyForSkin(skin)
    val skinColors = panguMaterialColorScheme(skin)
    val pack = PanguThemePacks.byId(settings.selectedSkinId.ifBlank { settings.packId })
    val layout = when (pack.layout) {
        PackLayout.BENTO_GRID -> PanguLayoutStyle.BENTO_GRID
        PackLayout.CARDLESS_LEDGER -> PanguLayoutStyle.COMPACT_LEDGER
        PackLayout.CHART_FLOW_DASHBOARD -> PanguLayoutStyle.CHART_DASHBOARD
        PackLayout.COLLAPSING_HERO_SHEET -> PanguLayoutStyle.COLLAPSING_HERO_SHEET
        PackLayout.SWIPE_DECK_RADIAL -> PanguLayoutStyle.SWIPE_DECK_RADIAL
        PackLayout.CHAT_FIRST_STREAM -> PanguLayoutStyle.CHAT_FIRST_STREAM
    }
    val motion = when (pack.motionSpec) {
        PackMotionSpec.FLUID_SPRING -> PanguMotionSpec.FLUID_SPRING
        PackMotionSpec.CRISP_EDITORIAL_SNAP -> PanguMotionSpec.CRISP_EDITORIAL_SNAP
        PackMotionSpec.KINETIC_SWIPE_FLOW -> PanguMotionSpec.KINETIC_SWIPE_FLOW
        PackMotionSpec.PULSE_TELEMETRY -> PanguMotionSpec.PULSE_TELEMETRY
    }
    val selectedMotion = when (settings.motionMode) {
        PanguMotionMode.SMOOTH_MINIMAL, PanguMotionMode.LIQUID_MOTION -> PanguMotionSpec.FLUID_SPRING
        PanguMotionMode.DYNAMIC_GESTURE -> PanguMotionSpec.KINETIC_SWIPE_FLOW
        PanguMotionMode.PULSE_MOTION -> PanguMotionSpec.PULSE_TELEMETRY
        PanguMotionMode.INSTANT_RESPONSE -> PanguMotionSpec.CRISP_EDITORIAL_SNAP
    }
    val nav = when (skin) {
        PanguSkin.CYBERPUNK_NEON_TECH, PanguSkin.NEON_PULSE -> PanguNavChrome.CYBER_HUD_DOCK
        PanguSkin.SWISS_EDITORIAL, PanguSkin.ORGANIC_SAGE_MINIMAL, PanguSkin.EDITORIAL_LEDGER -> PanguNavChrome.HAIRLINE_MINIMAL_TABS
        PanguSkin.CLEAN_LIGHT_BENTO, PanguSkin.FRIENDLY_CANVAS -> PanguNavChrome.SOLID_DOCKED_BAR
        else -> PanguNavChrome.FLOATING_GLASS_PILL
    }
    val persona = settings.persona
    val skinPack = pack.copy(
        typography = skinTypography,
        surfaces = pack.surfaces.copy(
            background = skinColors.background,
            surface = skinColors.surface,
            elevatedSurface = skinColors.surfaceVariant,
            accent = skinColors.primary,
            onBackground = skinColors.onBackground,
            border = skinColors.outline,
            backgroundBrush = Brush.linearGradient(listOf(
                skinColors.background, skinColors.primary.copy(alpha = 0.18f), skinColors.background
            ))
        )
    )
    return PanguExperience(
        layout, motion, nav,
        PanguDesignTokens(
            skinPack.surfaces.backgroundBrush,
            skinPack.surfaces.surface,
            skinPack.surfaces.borderWidthDp,
            Brush.linearGradient(listOf(skinPack.surfaces.border, skinPack.surfaces.accent)),
            skinPack.surfaces.cornerRadiusDp,
            skinPack.surfaces.shadowElevationDp > 0f,
            skinPack.surfaces.accent,
            skinPack.surfaces.onBackground
        ),
        skinPack.typography,
        persona,
        settings.motionMode,
        settings.animationIntensity,
        settings.hapticsEnabled,
        settings.copyLanguage,
        settings.contextualSuggestions
    )
}


/** Selected skin owns colours and type; selected pack continues to own layout and action style. */
fun panguThemePackFor(settings: PanguThemeSettings): PanguThemePack {
    val pack = PanguThemePacks.byId(settings.selectedSkinId.ifBlank { settings.packId })
    val colors = panguMaterialColorScheme(settings.skin)
    return pack.copy(
        typography = panguTypographyForSkin(settings.skin),
        surfaces = pack.surfaces.copy(
            background = colors.background,
            surface = colors.surface,
            elevatedSurface = colors.surfaceVariant,
            accent = colors.primary,
            onBackground = colors.onBackground,
            border = colors.outline,
            backgroundBrush = Brush.linearGradient(listOf(
                colors.background, colors.primary.copy(alpha = 0.18f), colors.background
            ))
        )
    )
}
