package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen ambient frosted backdrop using drifting Rem hair ice-blue & soft pink ribbon orbs
 * blended smoothly over midnight navy (Rem Glow) or frosted pearl-white (Rem Mist).
 */
@Composable
fun AuroraGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalKomaThemeColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "ThemeAmbientDrift")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ThemeOrbDrift"
    )

    val bgBrush = when {
        palette.isLight -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE3F0FF),
                Color(0xFFF6FAFF),
                Color(0xFFFFFFFF),
                Color(0xFFECF4FF)
            )
        )
        palette.isAmoled -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF000000),
                Color(0xFF000000)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF070C18),
                palette.background,
                Color(0xFF060A13)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .drawBehind {
                if (palette.isAmoled) {
                    val silverAlpha = 0.055f
                    val topOrbCenter = Offset(
                        x = size.width * (0.80f - 0.08f * drift),
                        y = size.height * (0.08f + 0.04f * drift)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = silverAlpha),
                                Color.Transparent
                            ),
                            center = topOrbCenter,
                            radius = size.width * 0.72f
                        ),
                        radius = size.width * 0.72f,
                        center = topOrbCenter
                    )
                    return@drawBehind
                }

                val primaryAlpha = if (palette.isLight) 0.42f else 0.18f
                val secondaryAlpha = if (palette.isLight) 0.28f else 0.11f
                val thirdAlpha = if (palette.isLight) 0.24f else 0.08f

                val topOrbCenter = Offset(
                    x = size.width * (0.82f - 0.10f * drift),
                    y = size.height * (0.09f + 0.05f * drift)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8CC8FF).copy(alpha = primaryAlpha),
                            palette.primary.copy(alpha = primaryAlpha * 0.38f),
                            Color.Transparent
                        ),
                        center = topOrbCenter,
                        radius = size.width * 0.88f
                    ),
                    radius = size.width * 0.88f,
                    center = topOrbCenter
                )

                val midOrbCenter = Offset(
                    x = size.width * (0.14f + 0.08f * drift),
                    y = size.height * (0.48f - 0.05f * drift)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.secondary.copy(alpha = secondaryAlpha),
                            palette.secondary.copy(alpha = secondaryAlpha * 0.25f),
                            Color.Transparent
                        ),
                        center = midOrbCenter,
                        radius = size.width * 0.78f
                    ),
                    radius = size.width * 0.78f,
                    center = midOrbCenter
                )

                val botOrbCenter = Offset(
                    x = size.width * (0.76f - 0.06f * drift),
                    y = size.height * (0.88f - 0.04f * drift)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF9ED1FF).copy(alpha = thirdAlpha),
                            Color.Transparent
                        ),
                        center = botOrbCenter,
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = botOrbCenter
                )
            },
        content = content
    )
}

/**
 * Translucent ambient frosted glass card with luminous top sheen and crisp ice-blue / silver rim.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    accentBorderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalKomaThemeColors.current
    val borderBrush = when {
        accentBorderColor != null -> Brush.linearGradient(
            colors = listOf(
                accentBorderColor.copy(alpha = 0.85f),
                accentBorderColor.copy(alpha = 0.35f)
            )
        )
        palette.isLight -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF6B8CB5).copy(alpha = 0.56f),
                Color(0xFF5DA9FF).copy(alpha = 0.48f),
                Color(0xFF6B8CB5).copy(alpha = 0.52f)
            )
        )
        palette.isAmoled -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.20f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF8CC8FF).copy(alpha = 0.34f),
                palette.borderSubtle,
                Color(0xFFF4A7C6).copy(alpha = 0.16f)
            )
        )
    }

    val sheenBrush = if (palette.isLight) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.55f),
                Color(0xFF8CC8FF).copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.Transparent
            )
        )
    }

    val shadowModifier = if (palette.isLight) {
        Modifier.shadow(
            elevation = 4.dp,
            shape = shape,
            ambientColor = Color(0x33102A4C),
            spotColor = Color(0x2B102A4C)
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(shadowModifier)
            .clip(shape)
            .background(containerColor)
            .background(sheenBrush)
            .border(BorderStroke(borderWidth, borderBrush), shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun glassBorderBrush(accentColor: Color? = null): Brush {
    val palette = LocalKomaThemeColors.current
    return if (accentColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.82f),
                accentColor.copy(alpha = 0.34f)
            )
        )
    } else if (palette.isLight) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFF8CC8FF).copy(alpha = 0.52f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                palette.border,
                palette.borderSubtle
            )
        )
    }
}
