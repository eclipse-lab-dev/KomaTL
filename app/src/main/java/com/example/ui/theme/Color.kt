package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.AppThemePreset

@Immutable
data class KomaThemePalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val navSurface: Color,
    val border: Color,
    val borderSubtle: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val isAmoled: Boolean = false,
    val isLight: Boolean = false
)

// 1. Rem Mist (Default — Rem Hair Ice-Blue + Pearl White Mixed + Ambient Translucent Frosted Glass)
val RemMistPalette = KomaThemePalette(
    background = Color(0xFFECF4FF),
    surface = Color(0xBFFFFFFF),
    surfaceVariant = Color(0xCCF2F8FF),
    surfaceElevated = Color(0xE6FFFFFF),
    navSurface = Color(0x78FFFFFF),
    border = Color(0x809CC9FF),
    borderSubtle = Color(0x4D9CC9FF),
    primary = Color(0xFF5DA9FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0x335DA9FF),
    onPrimaryContainer = Color(0xFF0E3E78),
    secondary = Color(0xFFEC8CB4),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0x33EC8CB4),
    onSecondaryContainer = Color(0xFF6B2142),
    textPrimary = Color(0xFF0E1D34),
    textMuted = Color(0xFF4D6484),
    isAmoled = false,
    isLight = true
)

// 2. AMOLED Ghost (Pure Black Monochrome OLED)
val AmoledGhostPalette = KomaThemePalette(
    background = Color(0xFF000000),
    surface = Color(0xCC0F0F11),
    surfaceVariant = Color(0xD618181B),
    surfaceElevated = Color(0xE61F1F23),
    navSurface = Color(0x8C0A0A0C),
    border = Color(0x52FFFFFF),
    borderSubtle = Color(0x24FFFFFF),
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0x29FFFFFF),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFFD4D4D8),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0x24D4D4D8),
    onSecondaryContainer = Color(0xFFE4E4E7),
    textPrimary = Color(0xFFFAFAFA),
    textMuted = Color(0xFF8E8E93),
    isAmoled = true,
    isLight = false
)

fun paletteFor(preset: AppThemePreset): KomaThemePalette = when (preset) {
    AppThemePreset.REM_MIST -> RemMistPalette
    AppThemePreset.AMOLED_GHOST -> AmoledGhostPalette
}

val LocalKomaThemeColors = compositionLocalOf { RemMistPalette }
val LocalAppThemePreset = compositionLocalOf { AppThemePreset.REM_MIST }

// Dynamic theme-aware tokens so every screen smoothly follows the active animated palette
val AbyssalBackground: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.background

val GlassSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.surface

val GlassSurfaceElevated: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.surfaceVariant

val GlassSurfaceHighest: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.surfaceElevated

val GlassNavSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.navSurface

val GlassBorderBright: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.border

val GlassBorderSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.border

val GlassBorderSubtle: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.borderSubtle

val AuroraTeal: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.primary

val AuroraSky: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.secondary

val AuroraRose: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalKomaThemeColors.current.primary

// Semantic Status Accents (theme-aware so pills stay crisp on both Rem Glow dark and Rem Mist frosted light)
val EmeraldSuccess: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalKomaThemeColors.current.isLight) Color(0xFF15803D) else Color(0xFF22C55E)

val EmeraldContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalKomaThemeColors.current.isLight) Color(0xFFDCFCE7) else Color(0xFF0E2920)

val AmberWarning: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalKomaThemeColors.current.isLight) Color(0xFFB45309) else Color(0xFFF59E0B)

val AmberContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalKomaThemeColors.current.isLight) Color(0xFFFEF3C7) else Color(0xFF2B200B)

val CoralError: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalKomaThemeColors.current.isLight) Color(0xFFE11D48) else Color(0xFFFF4D6D)

val CoralErrorContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalKomaThemeColors.current.isLight) Color(0xFFFFE4EA) else Color(0xFF31121A)
