package com.skypulse.flighttracker.ui.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Flighty-inspired Pure Obsidian Matte Black Palette (preserved Dark Mode tokens)
val OledBlack = Color(0xFF000000)
val SpaceNavy = Color(0xFF0B0B0D)
val CardGlassDark = Color(0xFF121214)
val CardGlassElevated = Color(0xFF1C1C1F)
val CardBorderSubtle = Color(0xFF28282D)

// Calm, High-Legibility Aviation Signal Accents (Dark Mode)
val EmeraldPulse = Color(0xFF64D29A)   // Lighter green: on-time / flown progress
val EmeraldDim = Color(0xFF13261D)
val CyanRadar = Color(0xFF66B2FF)      // Lighter blue: active route / arrival / interactive accent
val CyanDim = Color(0xFF132438)
val AmberDelay = Color(0xFFE0B84D)     // Muted amber: boarding & caution
val AmberDim = Color(0xFF2B230E)
val VioletApproach = Color(0xFFA78BFA)
val RoseAlert = Color(0xFFE56A61)      // Muted rose: delayed / cancelled / destructive

// Neutral Monochrome Typography Hierarchy
val TextPrimary = Color(0xFFECECF1)
val TextSecondary = Color(0xFF8E8E93)
val TextMuted = Color(0xFF636366)

// Apple iOS 26 Semi-Transparent Liquid Glass Pill Surfaces (Dark Mode)
val GlassPillFill = Color(0xA816161A)        // ~66% opacity: map & colors glow softly through
val GlassPillFillTop = Color(0x9C26262C)     // subtle top specular sheen
val GlassPillFillBottom = Color(0xB4121215)  // deeper bottom glass body
val GlassPillBorder = Color(0x46FFFFFF)      // bright top rim highlight
val GlassPillBorderBottom = Color(0x18FFFFFF)
val GlassPillActiveLens = Color(0x2EFFFFFF)  // frosted active selection lens
val GlassPillLensBorder = Color(0x3CFFFFFF)

/**
 * Semantic theme palette switched dynamically between Obsidian Dark Mode and clean soft Light Mode
 * via [LocalSkyPulseColors].
 */
@Immutable
data class SkyPulseColors(
    val isDark: Boolean,
    val isRedDot: Boolean = false,
    val canvas: Color,
    val sheetBackground: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val progressTrack: Color,
    val sheetHandle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val emerald: Color,
    val emeraldDim: Color,
    val cyan: Color,
    val cyanDim: Color,
    val amber: Color,
    val amberDim: Color,
    val onAmber: Color,
    val violet: Color,
    val rose: Color,
    val glassPillFillTop: Color,
    val glassPillFillBottom: Color,
    val glassPillSpecularTop: Color,
    val glassPillBorderTop: Color,
    val glassPillBorderBottom: Color,
    val glassPillActiveLens: Color,
    val glassPillLensBorder: Color,
    val passportGradient: List<Color>,
    val scrim: Color
)

val DarkSkyPulseColors = SkyPulseColors(
    isDark = true,
    canvas = OledBlack,
    sheetBackground = SpaceNavy,
    cardSurface = CardGlassDark,
    cardElevated = CardGlassElevated,
    cardBorder = CardBorderSubtle,
    progressTrack = Color(0xFF232327),
    sheetHandle = Color(0xFF48484E),
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted,
    inverseSurface = Color(0xFFFFFFFF),
    inverseOnSurface = Color(0xFF000000),
    emerald = EmeraldPulse,
    emeraldDim = EmeraldDim,
    cyan = CyanRadar,
    cyanDim = CyanDim,
    amber = AmberDelay,
    amberDim = AmberDim,
    onAmber = Color(0xFF0A0A0C),
    violet = VioletApproach,
    rose = RoseAlert,
    glassPillFillTop = GlassPillFillTop,
    glassPillFillBottom = GlassPillFillBottom,
    glassPillSpecularTop = Color(0x38FFFFFF),
    glassPillBorderTop = GlassPillBorder,
    glassPillBorderBottom = GlassPillBorderBottom,
    glassPillActiveLens = GlassPillActiveLens,
    glassPillLensBorder = GlassPillLensBorder,
    passportGradient = listOf(Color(0xFF18181B), Color(0xFF121214), Color(0xFF0E1612)),
    scrim = Color(0x94000000)
)

val LightSkyPulseColors = SkyPulseColors(
    isDark = false,
    canvas = Color(0xFFF6F7F9),
    sheetBackground = Color(0xFFF6F7F9),
    cardSurface = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFF0F2F5),
    cardBorder = Color(0x14000000), // #000000 @ 8%
    progressTrack = Color(0xFFE3E6EC),
    sheetHandle = Color(0xFFC5C9D2),
    textPrimary = Color(0xFF0A0A0C),
    textSecondary = Color(0xFF5A5F6A),
    textMuted = Color(0xFF7B818E),
    inverseSurface = Color(0xFF0A0A0C),
    inverseOnSurface = Color(0xFFFFFFFF),
    emerald = Color(0xFF16A34A),
    emeraldDim = Color(0xFFE5F6EC),
    cyan = Color(0xFF0070E0),
    cyanDim = Color(0xFFE6F1FE),
    amber = Color(0xFFF5B700),
    amberDim = Color(0xFFFEF4D1),
    onAmber = Color(0xFF0A0A0C),
    violet = Color(0xFF8B35CC),
    rose = Color(0xFFDC2626),
    glassPillFillTop = Color(0xD6FFFFFF),    // #FFFFFF @ 84%
    glassPillFillBottom = Color(0xC2F2F4F7), // #F2F4F7 @ 76%
    glassPillSpecularTop = Color(0xF2FFFFFF), // #FFFFFF @ 95% crisp top specular edge
    glassPillBorderTop = Color(0x1A000000),   // #000000 @ 10%
    glassPillBorderBottom = Color(0x1A000000),
    glassPillActiveLens = Color(0x140A0A0C),
    glassPillLensBorder = Color(0x1F000000),
    passportGradient = listOf(Color(0xFFFFFFFF), Color(0xFFF7F9FC), Color(0xFFEEF7F2)),
    scrim = Color(0x5C000000)
)

/** Opt-in extra-contrast dark palette (used only when AppSettings.extraContrast == true). */
val DarkExtraContrastSkyPulseColors = DarkSkyPulseColors.copy(
    cardSurface = Color(0xFF15161B),
    cardElevated = Color(0xFF22242C),
    cardBorder = Color(0xFF323540), // Balanced slate border without glaring white rim
    textSecondary = Color(0xFFB4B9C4),
    textMuted = Color(0xFF8E95A3)
)

/** Opt-in extra-contrast light palette (used only when AppSettings.extraContrast == true). */
val LightExtraContrastSkyPulseColors = LightSkyPulseColors.copy(
    cardBorder = Color(0x24000000), // #000000 @ 14%
    textSecondary = Color(0xFF424854),
    textMuted = Color(0xFF5B6270)
)

/**
 * REDdOt theme — pure OLED black, crisp monochrome hairlines, and signature crimson (#D71921).
 */
val RedDotSkyPulseColors = SkyPulseColors(
    isDark = true,
    isRedDot = true,
    canvas = Color(0xFF000000),
    sheetBackground = Color(0xFF080808),
    cardSurface = Color(0xFF0E0E0E),
    cardElevated = Color(0xFF171717),
    cardBorder = Color(0xFF2B2B2B),
    progressTrack = Color(0xFF222222),
    sheetHandle = Color(0xFF444444),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA8A8A8),
    textMuted = Color(0xFF6E6E6E),
    inverseSurface = Color(0xFFFFFFFF),
    inverseOnSurface = Color(0xFF000000),
    emerald = Color(0xFFFFFFFF),
    emeraldDim = Color(0xFF1E1E1E),
    cyan = Color(0xFFD71921),
    cyanDim = Color(0x29D71921),
    amber = Color(0xFFD4D4D4),
    amberDim = Color(0xFF1F1F1F),
    onAmber = Color(0xFF000000),
    violet = Color(0xFFE0E0E0),
    rose = Color(0xFFD71921),
    glassPillFillTop = Color(0xD9101010),
    glassPillFillBottom = Color(0xE6050505),
    glassPillSpecularTop = Color(0x22FFFFFF),
    glassPillBorderTop = Color(0x38FFFFFF),
    glassPillBorderBottom = Color(0x18FFFFFF),
    glassPillActiveLens = Color(0x2AD71921),
    glassPillLensBorder = Color(0x66D71921),
    passportGradient = listOf(Color(0xFF121212), Color(0xFF0B0B0B), Color(0xFF160809)),
    scrim = Color(0xA8000000)
)

/** Opt-in extra-contrast REDdOt palette (used when ThemeMode.RED_DOT && extraContrast == true). */
val RedDotExtraContrastSkyPulseColors = RedDotSkyPulseColors.copy(
    cardSurface = Color(0xFF121212),
    cardElevated = Color(0xFF1E1E1E),
    cardBorder = Color(0xFF3A3A3A),
    textSecondary = Color(0xFFCCCCCC),
    textMuted = Color(0xFF949494)
)
