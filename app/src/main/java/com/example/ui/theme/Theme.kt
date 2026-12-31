package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppThemePreset

private const val THEME_ANIM_MS = 340

val KomaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KomaTLTheme(
    themePreset: AppThemePreset = AppThemePreset.REM_MIST,
    content: @Composable () -> Unit
) {
    val target = paletteFor(themePreset)
    val animSpec = tween<Color>(durationMillis = THEME_ANIM_MS)

    val background by animateColorAsState(target.background, animSpec, label = "ThemeBackground")
    val surface by animateColorAsState(target.surface, animSpec, label = "ThemeSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, animSpec, label = "ThemeSurfaceVariant")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "ThemeSurfaceElevated")
    val navSurface by animateColorAsState(target.navSurface, animSpec, label = "ThemeNavSurface")
    val border by animateColorAsState(target.border, animSpec, label = "ThemeBorder")
    val borderSubtle by animateColorAsState(target.borderSubtle, animSpec, label = "ThemeBorderSubtle")
    val primary by animateColorAsState(target.primary, animSpec, label = "ThemePrimary")
    val onPrimary by animateColorAsState(target.onPrimary, animSpec, label = "ThemeOnPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, animSpec, label = "ThemePrimaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, animSpec, label = "ThemeOnPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, animSpec, label = "ThemeSecondary")
    val onSecondary by animateColorAsState(target.onSecondary, animSpec, label = "ThemeOnSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, animSpec, label = "ThemeSecondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, animSpec, label = "ThemeOnSecondaryContainer")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "ThemeTextPrimary")
    val textMuted by animateColorAsState(target.textMuted, animSpec, label = "ThemeTextMuted")

    val animatedPalette = KomaThemePalette(
        background = background,
        surface = surface,
        surfaceVariant = surfaceVariant,
        surfaceElevated = surfaceElevated,
        navSurface = navSurface,
        border = border,
        borderSubtle = borderSubtle,
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        textPrimary = textPrimary,
        textMuted = textMuted,
        isAmoled = target.isAmoled,
        isLight = target.isLight
    )

    val colorScheme = if (target.isLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = secondary,
            onTertiary = onSecondary,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = onSecondaryContainer,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = textMuted,
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceVariant,
            surfaceContainerHighest = surfaceElevated,
            outline = border,
            outlineVariant = borderSubtle,
            error = CoralError,
            onError = Color.White,
            errorContainer = Color(0xFFFFE4EA),
            onErrorContainer = Color(0xFF7D1027)
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = secondary,
            onTertiary = onSecondary,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = onSecondaryContainer,
            background = background,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = textMuted,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceVariant,
            surfaceContainerHighest = surfaceElevated,
            outline = border,
            outlineVariant = borderSubtle,
            error = CoralError,
            onError = Color.White,
            errorContainer = CoralErrorContainer,
            onErrorContainer = Color(0xFFFFD1D9)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = target.isLight
            controller.isAppearanceLightNavigationBars = target.isLight
        }
    }

    CompositionLocalProvider(
        LocalKomaThemeColors provides animatedPalette,
        LocalAppThemePreset provides themePreset
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KomaTypography,
            shapes = KomaShapes,
            content = content
        )
    }
}
