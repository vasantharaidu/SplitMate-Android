package com.splitmate.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.panguThemeDataStore by preferencesDataStore(name = "pangu_theme_settings")

enum class PanguSkin(val displayName: String, val description: String) {
    LIQUID_GLASS("Liquid Glass", "Frosted glass · deep obsidian"),
    CLEAN_LIGHT_BENTO("Clean Light Bento", "Alabaster · crisp white"),
    NEO_BANK_DARK("Neo Bank Dark", "Matte charcoal · emerald"),
    VIBRANT_GRADIENT_HERO("Vibrant Gradient", "Indigo · teal hero"),
    SWISS_EDITORIAL("Swiss Editorial", "Stone · monochrome"),
    SOFT_PASTEL_ELEVATED("Soft Pastel", "Warm sand · sage"),
    PLAYFUL_NEO_BRUTALIST("Neo Brutalist", "Cream · bold color"),
    CYBERPUNK_NEON_TECH("Cyberpunk Neon", "HUD · cyan and magenta"),
    ORGANIC_SAGE_MINIMAL("Organic Sage", "Earthy · calm minimal"),
    PREMIUM_LUXURY_OBSIDIAN("Luxury Obsidian", "Black · champagne gold"),
    DYNAMIC_SWIPE_GESTURAL("Dynamic Swipe", "Midnight · motion glow"),
    AURORA_GLASS("Aurora Glass", "Iridescent glass · soft depth"),
    EDITORIAL_LEDGER("Editorial Ledger", "Warm paper · precise type"),
    NEON_PULSE("Neon Pulse", "Electric accents · dark canvas"),
    FRIENDLY_CANVAS("Friendly Canvas", "Warm pastel · approachable"),
    WARM_CLAY("Warm Clay", "Terracotta · linen · grounded warmth")
}

enum class PanguMotionMode(val displayName: String) {
    SMOOTH_MINIMAL("Smooth Minimal"),
    LIQUID_MOTION("Liquid Motion"),
    DYNAMIC_GESTURE("Dynamic Gesture"),
    PULSE_MOTION("Pulse Motion"),
    INSTANT_RESPONSE("Instant Response")
}

enum class PanguAnimationIntensity(val displayName: String) {
    SUBTLE("Subtle"), BALANCED("Balanced"), EXPRESSIVE("Expressive")
}

enum class PanguCopyLanguage(val displayName: String) {
    ENGLISH("English"), TAMIL("Tamil"), TANGLISH("Tanglish"), MULTILINGUAL("English + Tamil + Tanglish")
}

enum class PanguLayoutMode(val displayName: String, val description: String) {
    BENTO_GRID("Bento Grid", "Flexible cards and grouped highlights"),
    CHART_DASHBOARD("Analytics Dashboard", "Charts and visual balance trends"),
    HERO_SHEET("Hero Dashboard", "Large balance header with supporting sheets"),
    COMPACT_LEDGER("Compact Ledger", "Dense, readable transaction rows"),
    SWIPE_DECK("Swipe Deck", "Gesture-led cards and quick actions")
}

enum class PanguPersona(val displayName: String) {
    FRIENDLY_COMPANION("Friendly Companion"),
    PROFESSIONAL_ADVISOR("Professional Advisor"),
    PLAYFUL_FRIEND("Playful Friend"),
    SMART_ANALYST("Smart Analyst"),
    CALM_MINIMALIST("Calm Minimalist"),
    PREMIUM_CONCIERGE("Premium Concierge")
}

data class PanguThemeSettings(
    val skin: PanguSkin = PanguSkin.LIQUID_GLASS,
    val motionMode: PanguMotionMode = PanguMotionMode.SMOOTH_MINIMAL,
    val persona: PanguPersona = PanguPersona.FRIENDLY_COMPANION,
    val layoutMode: PanguLayoutMode = PanguLayoutMode.BENTO_GRID,
    val animationIntensity: PanguAnimationIntensity = PanguAnimationIntensity.EXPRESSIVE,
    val hapticsEnabled: Boolean = true,
    val copyLanguage: PanguCopyLanguage = PanguCopyLanguage.MULTILINGUAL,
    val contextualSuggestions: Boolean = true,
    val packId: String = PanguThemePacks.default.id
)

object PanguThemeSettingsStore {
    private val skinKey = stringPreferencesKey("visual_skin")
    private val motionKey = stringPreferencesKey("motion_mode")
    private val personaKey = stringPreferencesKey("copy_persona")
    private val layoutKey = stringPreferencesKey("layout_mode")
    private val intensityKey = stringPreferencesKey("animation_intensity")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")
    private val languageKey = stringPreferencesKey("copy_language")
    private val suggestionsKey = booleanPreferencesKey("contextual_suggestions")
    private val packIdKey = stringPreferencesKey("theme_pack_id")

    fun settings(context: Context): Flow<PanguThemeSettings> =
        context.panguThemeDataStore.data.map { preferences ->
            PanguThemeSettings(
                skin = preferences[skinKey]?.let { value ->
                    PanguSkin.entries.firstOrNull { it.name == value }
                } ?: PanguSkin.LIQUID_GLASS,
                motionMode = preferences[motionKey]?.let { value ->
                    PanguMotionMode.entries.firstOrNull { it.name == value } ?: when (value) {
                        "GESTURAL_SWIPE" -> PanguMotionMode.DYNAMIC_GESTURE
                        "TRAJECTORY_FLOW" -> PanguMotionMode.PULSE_MOTION
                        else -> PanguMotionMode.SMOOTH_MINIMAL
                    }
                } ?: PanguMotionMode.SMOOTH_MINIMAL,
                persona = preferences[personaKey]?.let { value ->
                    PanguPersona.entries.firstOrNull { it.name == value } ?: when (value) {
                        "AI_DIPLOMAT" -> PanguPersona.PROFESSIONAL_ADVISOR
                        "SPACE_BOUNTY" -> PanguPersona.PLAYFUL_FRIEND
                        "ZERO_CLICK_AUTOPILOT" -> PanguPersona.SMART_ANALYST
                        "FRIENDSHIP_SHIELD" -> PanguPersona.CALM_MINIMALIST
                        else -> PanguPersona.FRIENDLY_COMPANION
                    }
                } ?: PanguPersona.FRIENDLY_COMPANION,
                layoutMode = preferences[layoutKey]?.let { value ->
                    PanguLayoutMode.entries.firstOrNull { it.name == value }
                } ?: PanguLayoutMode.BENTO_GRID,
                animationIntensity = preferences[intensityKey]?.let { value ->
                    PanguAnimationIntensity.entries.firstOrNull { it.name == value }
                } ?: PanguAnimationIntensity.EXPRESSIVE,
                hapticsEnabled = preferences[hapticsKey] ?: true,
                copyLanguage = preferences[languageKey]?.let { value ->
                    PanguCopyLanguage.entries.firstOrNull { it.name == value }
                } ?: PanguCopyLanguage.MULTILINGUAL,
                contextualSuggestions = preferences[suggestionsKey] ?: true,
                packId = PanguThemePacks.byId(preferences[packIdKey]).id
            )
        }

    suspend fun saveSkin(context: Context, skin: PanguSkin) {
        context.panguThemeDataStore.edit { it[skinKey] = skin.name }
    }

    suspend fun saveMotionMode(context: Context, mode: PanguMotionMode) {
        context.panguThemeDataStore.edit { it[motionKey] = mode.name }
    }

    suspend fun savePersona(context: Context, persona: PanguPersona) {
        context.panguThemeDataStore.edit { it[personaKey] = persona.name }
    }

    suspend fun saveLayoutMode(context: Context, mode: PanguLayoutMode) {
        context.panguThemeDataStore.edit { it[layoutKey] = mode.name }
    }

    suspend fun saveExperienceSettings(context: Context, settings: PanguThemeSettings) {
        context.panguThemeDataStore.edit { preferences ->
            preferences[skinKey] = settings.skin.name
            preferences[motionKey] = settings.motionMode.name
            preferences[personaKey] = settings.persona.name
            preferences[layoutKey] = settings.layoutMode.name
            preferences[intensityKey] = settings.animationIntensity.name
            preferences[hapticsKey] = settings.hapticsEnabled
            preferences[languageKey] = settings.copyLanguage.name
            preferences[suggestionsKey] = settings.contextualSuggestions
            preferences[packIdKey] = PanguThemePacks.byId(settings.packId).id
        }
    }
}

private data class StudioPalette(
    val background: Color,
    val card: Color,
    val accent: Color,
    val owed: Color,
    val owe: Color,
    val border: Color,
    val text: Color,
    val radius: Int,
    val gradientEnd: Color = background
)

private fun studioPalette(skin: PanguSkin): StudioPalette = when (skin) {
    PanguSkin.LIQUID_GLASS -> StudioPalette(Color(0xFF0B1120), Color(0xFF202D40), Color(0xFF22D3EE), Color(0xFF34D399), Color(0xFFFF7F7F), Color(0x66FFFFFF), Color.White, 18, Color(0xFF0D9488))
    PanguSkin.CLEAN_LIGHT_BENTO -> StudioPalette(Color(0xFFF8FAFC), Color.White, Color(0xFF269B78), Color(0xFF239B78), Color(0xFFE87979), Color(0xFFE8EDF1), Color(0xFF18212B), 16)
    PanguSkin.NEO_BANK_DARK -> StudioPalette(Color(0xFF0B1120), Color(0xFF121D30), Color(0xFF22D3EE), Color(0xFFF59E0B), Color(0xFFFFC857), Color(0xFF33465E), Color.White, 20)
    PanguSkin.VIBRANT_GRADIENT_HERO -> StudioPalette(Color(0xFF241B45), Color(0xFFFDF7FF), Color(0xFF9B5DE5), Color(0xFF38A889), Color(0xFFE8799B), Color(0x66D98BCB), Color(0xFF241B35), 24, Color(0xFFB76E9D))
    PanguSkin.SWISS_EDITORIAL -> StudioPalette(Color(0xFFFAF8F5), Color(0xFFFFFEFC), Color(0xFF242424), Color(0xFF34765B), Color(0xFFC86D51), Color(0xFF242424), Color(0xFF20211F), 4)
    PanguSkin.SOFT_PASTEL_ELEVATED -> StudioPalette(Color(0xFFF3EFFB), Color(0xFFFFFCF4), Color(0xFF8172C8), Color(0xFF4C9B82), Color(0xFFE07A8A), Color(0xFFE1D9EF), Color(0xFF393447), 26)
    PanguSkin.PLAYFUL_NEO_BRUTALIST -> StudioPalette(Color(0xFFFFFBEB), Color(0xFFFFFEF7), Color(0xFF171717), Color(0xFF27845D), Color(0xFFD34D4D), Color(0xFF171717), Color(0xFF171717), 8)
    PanguSkin.CYBERPUNK_NEON_TECH -> StudioPalette(Color(0xFF090A10), Color(0xFF111722), Color(0xFF00F5D4), Color(0xFF56E6B4), Color(0xFFFF2A85), Color(0xFF00D7C0), Color(0xFFF7F7FF), 12, Color(0xFF351B50))
    PanguSkin.ORGANIC_SAGE_MINIMAL -> StudioPalette(Color(0xFFE9EFE8), Color(0xFFFAFBF7), Color(0xFF4A6B53), Color(0xFF4A6B53), Color(0xFFC86D51), Color(0xFFD0DCCF), Color(0xFF26352A), 22)
    PanguSkin.PREMIUM_LUXURY_OBSIDIAN -> StudioPalette(Color(0xFF070708), Color(0xFF111113), Color(0xFFD4AF37), Color(0xFF75B99A), Color(0xFFD58B7C), Color(0xFF6E5A2C), Color(0xFFF5EEDC), 18)
    PanguSkin.DYNAMIC_SWIPE_GESTURAL -> StudioPalette(Color(0xFF0D1326), Color(0xFF192544), Color(0xFF35D9F5), Color(0xFF4ADEB0), Color(0xFFFF7A9E), Color(0xFF4F70D8), Color.White, 20, Color(0xFF7549D8))
    PanguSkin.AURORA_GLASS -> StudioPalette(Color(0xFF101827), Color(0xCC26364A), Color(0xFF8BE9E1), Color(0xFF72E0B0), Color(0xFFFF8FA3), Color(0x668BE9E1), Color(0xFFF4FBFF), 24, Color(0xFF463B78))
    PanguSkin.EDITORIAL_LEDGER -> StudioPalette(Color(0xFFF1EEE7), Color(0xFFFAF8F2), Color(0xFF294C45), Color(0xFF39745A), Color(0xFFB85C48), Color(0xFFD6D0C5), Color(0xFF242722), 5)
    PanguSkin.NEON_PULSE -> StudioPalette(Color(0xFF090B18), Color(0xFF171A2D), Color(0xFFFF4FD8), Color(0xFF45E6A5), Color(0xFFFF6B7A), Color(0xFF51406D), Color(0xFFF7F4FF), 16, Color(0xFF182F5A))
    PanguSkin.FRIENDLY_CANVAS -> StudioPalette(Color(0xFFFFF5EC), Color(0xFFFFFCF8), Color(0xFF6B7FA6), Color(0xFF329B79), Color(0xFFD97870), Color(0xFFEEDFD3), Color(0xFF393B46), 22)
    PanguSkin.WARM_CLAY -> StudioPalette(Color(0xFFF3E6D8), Color(0xFFFFF9F1), Color(0xFF9B5C43), Color(0xFF527A68), Color(0xFFC45B52), Color(0xFFD9BCA5), Color(0xFF392A24), 22)
}

fun panguMaterialColorScheme(skin: PanguSkin): ColorScheme {
    val palette = studioPalette(skin)
    val lightSurface = skin in setOf(
        PanguSkin.CLEAN_LIGHT_BENTO,
        PanguSkin.SWISS_EDITORIAL,
        PanguSkin.SOFT_PASTEL_ELEVATED,
        PanguSkin.PLAYFUL_NEO_BRUTALIST,
        PanguSkin.ORGANIC_SAGE_MINIMAL,
        PanguSkin.EDITORIAL_LEDGER,
        PanguSkin.FRIENDLY_CANVAS,
        PanguSkin.WARM_CLAY
    )
    return if (lightSurface) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = if (skin == PanguSkin.PLAYFUL_NEO_BRUTALIST) Color(0xFF111827) else Color.White,
            secondary = palette.owed,
            tertiary = palette.owe,
            background = palette.background,
            surface = palette.card,
            onBackground = palette.text,
            onSurface = palette.text,
            surfaceVariant = palette.background,
            onSurfaceVariant = palette.text.copy(alpha = 0.72f),
            outline = palette.border,
            error = Color(0xFFDC4545)
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.background,
            secondary = palette.owed,
            tertiary = palette.owe,
            background = palette.background,
            surface = palette.card,
            onBackground = palette.text,
            onSurface = palette.text,
            surfaceVariant = palette.card,
            onSurfaceVariant = palette.text.copy(alpha = 0.72f),
            outline = palette.border,
            error = Color(0xFFFF7777)
        )
    }
}

@Composable
fun ThemeStudioScreen(
    modifier: Modifier = Modifier,
    onSettingsChanged: (PanguThemeSettings) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by PanguThemeSettingsStore.settings(context)
        .collectAsState(initial = PanguThemeSettings())
    var draft by androidx.compose.runtime.remember(settings) {
        androidx.compose.runtime.mutableStateOf(settings)
    }
    var activeSection by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("Appearance")
    }
    var previewScreen by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("Home")
    }
    val sections = listOf("Appearance", "Interaction", "AI Persona", "Intelligence")
    val hasChanges = draft != settings

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Theme Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Shape the complete Pangu experience. Explore freely, preview changes, then apply when ready.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sections.forEach { section ->
                androidx.compose.material3.FilterChip(
                    selected = activeSection == section,
                    onClick = { activeSection = section },
                    label = { Text(section) }
                )
            }
        }

        when (activeSection) {
            "Appearance" -> {
                StudioSectionTitle("Complete theme presets", "Choose one identity for colours, typography, surfaces and layout")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PanguThemePacks.all.forEach { pack ->
                        val selectedPack = draft.packId == pack.id
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                draft = draft.copy(
                                    packId = pack.id,
                                    skin = when (pack.id) {
                                        "clean_light_bento" -> PanguSkin.CLEAN_LIGHT_BENTO
                                        "neo_bank_dark" -> PanguSkin.NEO_BANK_DARK
                                        "vibrant_gradient" -> PanguSkin.VIBRANT_GRADIENT_HERO
                                        "swiss_editorial" -> PanguSkin.SWISS_EDITORIAL
                                        "soft_pastel" -> PanguSkin.SOFT_PASTEL_ELEVATED
                                        "playful_neo_brutalist" -> PanguSkin.PLAYFUL_NEO_BRUTALIST
                                        "cyberpunk_hud", "cyberpunk_neon" -> PanguSkin.CYBERPUNK_NEON_TECH
                                        "organic_sage" -> PanguSkin.ORGANIC_SAGE_MINIMAL
                                        "luxury_obsidian" -> PanguSkin.PREMIUM_LUXURY_OBSIDIAN
                                        "dynamic_gestural" -> PanguSkin.DYNAMIC_SWIPE_GESTURAL
                                        "aurora_glass" -> PanguSkin.AURORA_GLASS
                                        "editorial_ledger" -> PanguSkin.EDITORIAL_LEDGER
                                        "neon_pulse" -> PanguSkin.NEON_PULSE
                                        "friendly_canvas" -> PanguSkin.FRIENDLY_CANVAS
                                        "warm_clay" -> PanguSkin.WARM_CLAY
                                        else -> PanguSkin.LIQUID_GLASS
                                    },
                                    layoutMode = when (pack.layout) {
                                        PackLayout.BENTO_GRID -> PanguLayoutMode.BENTO_GRID
                                        PackLayout.CARDLESS_LEDGER -> PanguLayoutMode.COMPACT_LEDGER
                                        PackLayout.CHART_FLOW_DASHBOARD -> PanguLayoutMode.CHART_DASHBOARD
                                        PackLayout.COLLAPSING_HERO_SHEET -> PanguLayoutMode.HERO_SHEET
                                        PackLayout.SWIPE_DECK_RADIAL -> PanguLayoutMode.SWIPE_DECK
                                        PackLayout.CHAT_FIRST_STREAM -> PanguLayoutMode.SWIPE_DECK
                                    }
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selectedPack) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                if (selectedPack) 2.dp else 1.dp,
                                if (selectedPack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            )
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(pack.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    if (selectedPack) Text(
                                        if (settings.packId == pack.id) "APPLIED" else "SELECTED · NOT APPLIED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(pack.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${pack.layout.name.replace('_', ' ')}  ·  ${pack.font.name.replace('_', ' ')}  ·  ${pack.actionStyle.name.replace('_', ' ')}",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                ThemePackVisualPreview(pack = pack)
                                if (selectedPack) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                PanguThemeSettingsStore.saveExperienceSettings(context, draft)
                                                onSettingsChanged(draft)
                                            }
                                        },
                                        enabled = hasChanges,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (hasChanges) "Apply this theme" else "Applied")
                                    }
                                }
                            }
                        }
                    }
                }

            }
            "Interaction" -> {
                StudioSectionTitle("Interaction & motion", "Set movement, feedback and accessibility behaviour")
                Text("Interaction mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                PanguMotionMode.entries.forEach { mode ->
                    androidx.compose.material3.FilterChip(
                        selected = draft.motionMode == mode,
                        onClick = { draft = draft.copy(motionMode = mode) },
                        label = { Text(mode.displayName) }
                    )
                }
                Text("Animation intensity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PanguAnimationIntensity.entries.forEach { intensity ->
                        androidx.compose.material3.FilterChip(
                            selected = draft.animationIntensity == intensity,
                            onClick = { draft = draft.copy(animationIntensity = intensity) },
                            label = { Text(intensity.displayName) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Haptic feedback", fontWeight = FontWeight.SemiBold)
                        Text("Use gentle vibration for supported actions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(
                        checked = draft.hapticsEnabled,
                        onCheckedChange = { draft = draft.copy(hapticsEnabled = it) }
                    )
                }
                Text("Pangu also respects Android's system reduced-motion setting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            "AI Persona" -> {
                StudioSectionTitle("AI copy persona", "Local, free copy templates. No paid AI service is used.")
                PanguPersona.entries.forEach { persona ->
                    androidx.compose.material3.FilterChip(
                        selected = draft.persona == persona,
                        onClick = { draft = draft.copy(persona = persona) },
                        label = { Text(persona.displayName) }
                    )
                }
                Text("Copy language", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                PanguCopyLanguage.entries.forEach { language ->
                    androidx.compose.material3.FilterChip(
                        selected = draft.copyLanguage == language,
                        onClick = { draft = draft.copy(copyLanguage = language) },
                        label = { Text(language.displayName) }
                    )
                }
                ReminderPreviewBubble(persona = draft.persona, palette = studioPalette(draft.skin))
            }
            "Intelligence" -> {
                StudioSectionTitle("Helpful suggestions", "Control optional contextual prompts across Pangu")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Contextual suggestions", fontWeight = FontWeight.SemiBold)
                        Text("Show relevant next-step hints using information already in this group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Switch(
                        checked = draft.contextualSuggestions,
                        onCheckedChange = { draft = draft.copy(contextualSuggestions = it) }
                    )
                }
                Text(
                    "Suggestions are generated from local app rules and existing group data. They do not initiate payments or send messages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioSectionTitle("Live preview", "Sample data only · nothing is sent or changed in your groups")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Home", "Groups", "Expenses").forEach { screen ->
                    androidx.compose.material3.FilterChip(
                        selected = previewScreen == screen,
                        onClick = { previewScreen = screen },
                        label = { Text(screen) }
                    )
                }
            }
            ThemeStudioLivePreview(
                skin = draft.skin,
                layout = draft.layoutMode,
                screen = previewScreen
            )
        }

        if (activeSection != "Appearance") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { draft = PanguThemeSettings() },
                    modifier = Modifier.weight(1f)
                ) { Text("Reset") }
                androidx.compose.material3.Button(
                    onClick = {
                        scope.launch {
                            PanguThemeSettingsStore.saveExperienceSettings(context, draft)
                            onSettingsChanged(draft)
                        }
                    },
                    enabled = hasChanges,
                    modifier = Modifier.weight(1f)
                ) { Text(if (hasChanges) "Apply changes" else "Applied") }
            }
            if (hasChanges) {
                Text(
                    "Your current experience stays active until you apply these settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            androidx.compose.material3.OutlinedButton(
                onClick = { draft = settings },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Discard theme selection") }
        }
    }
}

@Composable
private fun ThemePackVisualPreview(pack: PanguThemePack) {
    val surfaces = pack.surfaces
    val radius = surfaces.cornerRadiusDp.dp
    val foreground = surfaces.onBackground
    val softText = foreground.copy(alpha = 0.68f)
    val lineColor = surfaces.border.copy(alpha = 0.75f)

    MaterialTheme(
        colorScheme = panguPackColorScheme(pack),
        typography = pack.typography
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape((surfaces.cornerRadiusDp / 1.5f).dp))
                .background(surfaces.backgroundBrush)
                .border(surfaces.borderWidthDp.dp, lineColor, RoundedCornerShape((surfaces.cornerRadiusDp / 1.5f).dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PANGU", color = foreground, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("OVERVIEW", color = softText, style = MaterialTheme.typography.labelSmall)
            }
            when (pack.layout) {
                PackLayout.BENTO_GRID -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreviewTile("YOU ARE OWED", "₹2,400", surfaces.surface, surfaces.accent, foreground, Modifier.weight(1f), radius)
                        ThemePreviewTile("YOU OWE", "₹850", surfaces.elevatedSurface, surfaces.accent, foreground, Modifier.weight(1f), radius)
                    }
                }
                PackLayout.CARDLESS_LEDGER -> {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        ThemePreviewLedgerRow("Dinner · Food", "₹850", foreground, surfaces.accent)
                        HorizontalDivider(color = lineColor)
                        ThemePreviewLedgerRow("Cab ride · Travel", "₹420", foreground, surfaces.accent)
                    }
                }
                PackLayout.CHART_FLOW_DASHBOARD -> {
                    ThemePreviewTile("GROUP SPEND", "₹4,850", surfaces.surface, surfaces.accent, foreground, Modifier.fillMaxWidth(), radius)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        listOf(0.48f, 0.82f, 0.62f, 1f, 0.7f).forEachIndexed { index, height ->
                            Box(
                                Modifier.weight(1f).height((24f * height).dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (index == 3) surfaces.accent else surfaces.accent.copy(alpha = 0.38f))
                            )
                        }
                    }
                }
                PackLayout.COLLAPSING_HERO_SHEET -> {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(radius))
                            .background(surfaces.surface).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("TOTAL BALANCE", color = softText, style = MaterialTheme.typography.labelSmall)
                        Text("₹4,850.00", color = foreground, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Across 3 groups", color = softText, style = MaterialTheme.typography.labelSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreviewTile("OWED", "₹2,400", surfaces.elevatedSurface, surfaces.accent, foreground, Modifier.weight(1f), radius)
                        ThemePreviewTile("OWE", "₹850", surfaces.elevatedSurface, surfaces.accent, foreground, Modifier.weight(1f), radius)
                    }
                }
                PackLayout.SWIPE_DECK_RADIAL -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape)
                                .background(surfaces.accent.copy(alpha = 0.18f))
                                .border(1.dp, surfaces.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("↗", color = surfaces.accent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("QUICK SETTLE", color = softText, style = MaterialTheme.typography.labelSmall)
                            Text("Swipe to review", color = foreground, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("₹850", color = surfaces.accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                PackLayout.CHAT_FIRST_STREAM -> {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(12.dp))
                                .background(surfaces.surface).padding(8.dp)
                        ) { Text("Dinner added to the group", color = foreground, style = MaterialTheme.typography.bodySmall) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Box(
                                Modifier.fillMaxWidth(0.72f).clip(RoundedCornerShape(12.dp))
                                    .background(surfaces.elevatedSurface).padding(8.dp)
                            ) { Text("Your share is ₹425", color = foreground, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
            Text(
                "${pack.layout.name.replace('_', ' ')}  ·  ${pack.font.name.replace('_', ' ')}",
                color = softText,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun ThemePreviewTile(
    title: String,
    value: String,
    background: Color,
    accent: Color,
    foreground: Color,
    modifier: Modifier,
    radius: androidx.compose.ui.unit.Dp
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape((radius.value / 1.7f).dp))
            .background(background).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title, color = foreground.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ThemePreviewLedgerRow(title: String, amount: String, foreground: Color, accent: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = foreground, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(amount, color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ThemeStudioLivePreview(
    skin: PanguSkin,
    layout: PanguLayoutMode,
    screen: String
) {
    val palette = studioPalette(skin)
    MaterialTheme(colorScheme = panguMaterialColorScheme(skin), typography = panguTypographyForSkin(skin)) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape((palette.radius + 8).dp))
            .background(Brush.verticalGradient(listOf(palette.gradientEnd, palette.background)))
            .border(1.dp, palette.border, RoundedCornerShape((palette.radius + 8).dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pangu", color = palette.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                when (screen) { "Groups" -> "YOUR GROUPS"; "Expenses" -> "EXPENSE HISTORY"; else -> "OVERVIEW" },
                color = palette.text.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall
            )
        }
        when (screen) {
            "Groups" -> {
                listOf("Weekend in Ooty" to "4 members · ₹8,450", "Flat expenses" to "3 members · ₹3,200")
                    .forEach { (name, detail) ->
                        StudioPreviewTile(name, detail, palette)
                    }
            }
            "Expenses" -> {
                listOf("Dinner · Food" to "₹850", "Cab ride · Travel" to "₹420", "Groceries · Home" to "₹1,260")
                    .forEach { (name, amount) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape((palette.radius / 2).dp))
                                .background(palette.card).padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(name, color = palette.text, fontWeight = FontWeight.Medium)
                                Text("Today · You paid", color = palette.text.copy(alpha = .65f),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            Text(amount, color = palette.accent, fontWeight = FontWeight.Bold)
                        }
                    }
            }
            else -> {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape((palette.radius / 2).dp))
                        .background(palette.card).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("TOTAL BALANCE", color = palette.text.copy(alpha = .65f),
                        style = MaterialTheme.typography.labelSmall)
                    Text("₹4,850.00", color = palette.text,
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Across 3 groups", color = palette.text.copy(alpha = .65f),
                        style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioPreviewTile("You are owed", "₹2,400", palette, Modifier.weight(1f))
                    StudioPreviewTile("You owe", "₹850", palette, Modifier.weight(1f))
                }
            }
        }
        Text(
            when (layout) {
                PanguLayoutMode.BENTO_GRID -> "Bento layout · grouped cards"
                PanguLayoutMode.CHART_DASHBOARD -> "Analytics layout · visual summaries"
                PanguLayoutMode.HERO_SHEET -> "Hero layout · prominent balance"
                PanguLayoutMode.COMPACT_LEDGER -> "Ledger layout · compact rows"
                PanguLayoutMode.SWIPE_DECK -> "Swipe deck · focused action cards"
            },
            color = palette.text.copy(alpha = .72f),
            style = MaterialTheme.typography.labelSmall
        )
    }
    }
}

@Composable
private fun StudioPreviewTile(
    title: String,
    value: String,
    palette: StudioPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape((palette.radius / 2).dp))
            .background(palette.card).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = palette.text.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall)
        Text(value, color = palette.text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LayoutStructurePreview(mode: PanguLayoutMode) {
    val surface = MaterialTheme.colorScheme.surface
    val soft = MaterialTheme.colorScheme.surfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val text = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("LAYOUT PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(mode.displayName, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
        }
        when (mode) {
            PanguLayoutMode.BENTO_GRID -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreviewBlock("Total balance", "₹4,850", Modifier.weight(1.4f), accent, soft, text, 76)
                    PreviewBlock("Groups", "3 active", Modifier.weight(1f), accent, soft, text, 76)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreviewBlock("You owe", "₹850", Modifier.weight(1f), accent, soft, text, 48)
                    PreviewBlock("Owed to you", "₹2,400", Modifier.weight(1f), accent, soft, text, 48)
                }
            }
            PanguLayoutMode.CHART_DASHBOARD -> {
                PreviewBlock("Spending overview", "₹12,450 this month", Modifier.fillMaxWidth(), accent, soft, text, 54)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    listOf(25, 42, 32, 58, 46, 70, 52).forEachIndexed { index, height ->
                        Box(Modifier.weight(1f).height(height.dp).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(if (index == 5) accent else accent.copy(alpha = .28f)))
                    }
                }
                Text("MON      TUE      WED      THU      FRI      SAT      SUN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PanguLayoutMode.HERO_SHEET -> {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(accent, accent.copy(alpha = .55f)))).padding(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("YOUR TOTAL BALANCE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .8f))
                        Text("₹4,850.00", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Across 3 groups", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = .85f))
                    }
                }
                PreviewBlock("Recent activity", "Dinner · Shared with 4 members", Modifier.fillMaxWidth(), accent, soft, text, 48)
            }
            PanguLayoutMode.COMPACT_LEDGER -> {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    repeat(3) { index ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(accent.copy(alpha = .14f)))
                            Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(listOf("Groceries", "Dinner", "Cab fare")[index], style = MaterialTheme.typography.bodyMedium, color = text, fontWeight = FontWeight.Medium)
                                Text(listOf("Today · You paid", "Yesterday · Shared", "12 Dec · Group trip")[index], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(listOf("₹1,250", "₹840", "₹320")[index], style = MaterialTheme.typography.bodyMedium, color = text, fontWeight = FontWeight.SemiBold)
                        }
                        if (index < 2) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            PanguLayoutMode.SWIPE_DECK -> {
                val pagerState = rememberPagerState(pageCount = { 3 })
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    HorizontalPager(
                        state = pagerState,
                        pageSpacing = 10.dp,
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val cards = listOf(
                            "UP NEXT" to ("Trip expenses" to "4 members · ₹8,450"),
                            "YOUR BALANCE" to ("Owed to you" to "₹2,400"),
                            "QUICK ACTION" to ("Settle up" to "Review pending payments")
                        )
                        val card = cards[page]
                        PreviewBlock(
                            card.first,
                            card.second.first + "\n" + card.second.second,
                            Modifier.fillMaxWidth(), accent, soft, text, 104
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(3) { index ->
                            Box(
                                Modifier.padding(horizontal = 3.dp)
                                    .size(width = if (pagerState.currentPage == index) 18.dp else 6.dp, height = 6.dp)
                                    .clip(CircleShape)
                                    .background(if (pagerState.currentPage == index) accent else accent.copy(alpha = .28f))
                            )
                        }
                    }
                    Text("Swipe to preview each focused card", Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PreviewBlock(
    heading: String,
    value: String,
    modifier: Modifier,
    accent: Color,
    surface: Color,
    contentColor: Color,
    height: Int
) {
    Column(
        modifier = modifier.height(height.dp).clip(RoundedCornerShape(13.dp))
            .background(surface).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(heading.uppercase(), style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = .65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleMedium, color = contentColor, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.width(34.dp).height(3.dp).clip(CircleShape).background(accent))
    }
}

@Composable
private fun StudioSectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SkinPreviewCard(
    skin: PanguSkin,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = studioPalette(skin)
    Column(
        modifier = Modifier
            .width(174.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(226.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(palette.gradientEnd, palette.background)))
                .padding(9.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pangu", color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(palette.accent))
                }
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape((palette.radius / 2).dp))
                        .background(palette.card)
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("TOTAL BALANCE", color = palette.text.copy(alpha = .65f), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    Text("₹4,850.00", color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = panguFontFamilyForSkin(skin))
                    Text("Across 3 groups", color = palette.text.copy(alpha = .65f), fontSize = 8.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniBalanceTile("OWED", "₹2,400", palette.owed, palette, skin)
                    MiniBalanceTile("YOU OWE", "₹850", palette.owe, palette, skin)
                }
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape((palette.radius / 2).dp))
                        .background(palette.card)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("RECENT ACTIVITY", color = palette.text.copy(alpha = .65f), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    repeat(2) { index ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(17.dp).clip(CircleShape).background(palette.accent.copy(alpha = .2f)))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (index == 0) "Dinner" else "Groceries", color = palette.text, fontSize = 8.sp, maxLines = 1)
                                Text("Today", color = palette.text.copy(alpha = .6f), fontSize = 6.sp)
                            }
                            Text(if (index == 0) "₹650" else "₹420", color = palette.text, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = panguFontFamilyForSkin(skin))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(8.dp))
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("View group", color = if (skin == PanguSkin.PLAYFUL_NEO_BRUTALIST || skin == PanguSkin.CLEAN_LIGHT_BENTO || skin == PanguSkin.SWISS_EDITORIAL || skin == PanguSkin.SOFT_PASTEL_ELEVATED || skin == PanguSkin.ORGANIC_SAGE_MINIMAL) Color(0xFF101820) else palette.background, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Aa", color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = panguFontFamilyForSkin(skin))
            Text(
                when (skin) {
                    PanguSkin.SWISS_EDITORIAL, PanguSkin.EDITORIAL_LEDGER, PanguSkin.PREMIUM_LUXURY_OBSIDIAN -> "EDITORIAL SERIF"
                    PanguSkin.CYBERPUNK_NEON_TECH, PanguSkin.NEO_BANK_DARK, PanguSkin.NEON_PULSE -> "MONO"
                    PanguSkin.PLAYFUL_NEO_BRUTALIST, PanguSkin.SOFT_PASTEL_ELEVATED, PanguSkin.FRIENDLY_CANVAS -> "ROUNDED"
                    else -> "SANS"
                },
                color = palette.text.copy(alpha = 0.72f), fontSize = 8.sp, fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(palette.background, palette.card, palette.accent, palette.owed, palette.owe).forEach { swatch ->
                    Box(Modifier.size(12.dp).clip(CircleShape).background(swatch)
                        .border(0.6.dp, palette.border.copy(alpha = 0.8f), CircleShape))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(skin.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(skin.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selected) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
private fun MiniBalanceTile(
    title: String,
    amount: String,
    amountColor: Color,
    palette: StudioPalette,
    skin: PanguSkin
) {
    Column(
        modifier = Modifier.width(78.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(palette.card)
            .padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title, color = palette.text.copy(alpha = .6f), fontSize = 6.sp, fontWeight = FontWeight.Bold)
        Text(amount, color = amountColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = panguFontFamilyForSkin(skin), maxLines = 1)
    }
}

@Composable
private fun <T> StudioSegmentedSelector(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier.weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelected(item) }
                    .padding(horizontal = 5.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(item),
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReminderPreviewBubble(persona: PanguPersona, palette: StudioPalette) {
    val message = when (persona) {
        PanguPersona.FRIENDLY_COMPANION -> "A friendly reminder: ₹450 is pending whenever you're ready."
        PanguPersona.PROFESSIONAL_ADVISOR -> "Your outstanding group balance is ₹450."
        PanguPersona.PLAYFUL_FRIEND -> "One little ₹450 settlement to wrap things up!"
        PanguPersona.SMART_ANALYST -> "₹450 remains outstanding. Review the settlement details."
        PanguPersona.CALM_MINIMALIST -> "₹450 pending."
        PanguPersona.PREMIUM_CONCIERGE -> "A settlement of ₹450 awaits your attention."
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE MESSAGE PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("₹450", style = MaterialTheme.typography.labelLarge, color = palette.accent, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Row(horizontalArrangement = Arrangement.Start) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.92f)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border.copy(alpha = .65f), RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp))
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Pangu · UPI reminder", color = palette.accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(message, color = palette.text, style = MaterialTheme.typography.bodyMedium)
                    Text("Preview only · not sent", color = palette.text.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic)
                }
            }
        }
    }
}
