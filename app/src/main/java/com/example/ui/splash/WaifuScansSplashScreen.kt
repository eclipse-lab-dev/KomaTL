package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fluid ~1.15s Rem Glow splash overlay matching Waifu Heaven:
 * - Expanding radial ice-blue + pink ribbon aura
 * - Spring bounce (0.55f -> 1.0f) + subtle 3D Y-axis settle
 * - Glowing rounded border with diagonal shimmer sweep over R.drawable.komatl_logo
 * - Slide-up two-tone "Waifu " + "Scans" wordmark + gradient rule + subtitle
 * - Smooth zoom-fade exit straight into the app
 */
@Composable
fun WaifuScansSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density

    val auraProgress = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.55f) }
    val logoRotationY = remember { Animatable(-24f) }
    val logoAlpha = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(-0.6f) }
    val textProgress = remember { Animatable(0f) }
    val lineProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            auraProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = LinearEasing)
            )
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            logoRotationY.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 560,
                    easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
                )
            )
        }

        launch {
            delay(160)
            shimmerProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(190)
            textProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(300)
            lineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }

        delay(870)
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val overlayAlpha = (1f - exitProgress.value).coerceIn(0f, 1f)
    val overlayScale = 1f + (exitProgress.value * 0.12f)
    val logoShape = RoundedCornerShape(30.dp)
    val innerShape = RoundedCornerShape(28.dp)
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha
                scaleX = overlayScale
                scaleY = overlayScale
            }
            .background(colorScheme.background)
            .testTag("waifu_scans_splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(380.dp)
                .graphicsLayer {
                    val s = 0.45f + (auraProgress.value * 0.72f)
                    scaleX = s
                    scaleY = s
                    alpha = (auraProgress.value * 0.92f).coerceIn(0f, 1f)
                }
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = 0.34f),
                            colorScheme.secondary.copy(alpha = 0.20f),
                            colorScheme.primary.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        rotationY = logoRotationY.value
                        alpha = logoAlpha.value
                        cameraDistance = 14f * density
                    }
                    .clip(logoShape)
                    .background(colorScheme.background)
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colorScheme.primary.copy(alpha = 0.95f),
                                colorScheme.secondary.copy(alpha = 0.90f),
                                colorScheme.primary.copy(alpha = 0.65f),
                                colorScheme.secondary.copy(alpha = 0.85f)
                            )
                        ),
                        shape = logoShape
                    )
                    .padding(3.dp)
                    .clip(innerShape)
                    .drawWithContent {
                        drawContent()
                        val sweep = shimmerProgress.value
                        val startX = size.width * sweep - size.width * 0.45f
                        val endX = startX + size.width * 0.65f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.30f),
                                    colorScheme.primary.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                start = Offset(startX, 0f),
                                end = Offset(endX, size.height)
                            )
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.komatl_logo),
                    contentDescription = "Waifu Scans Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(innerShape)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = colorScheme.onBackground, fontWeight = FontWeight.ExtraBold)) {
                        append("Waifu ")
                    }
                    withStyle(SpanStyle(color = colorScheme.primary, fontWeight = FontWeight.ExtraBold)) {
                        append("Scans")
                    }
                },
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = textProgress.value
                        translationY = (1f - textProgress.value) * 28f
                    }
                    .testTag("splash_wordmark")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .width(172.dp)
                    .height(2.5.dp)
                    .graphicsLayer {
                        scaleX = lineProgress.value.coerceAtLeast(0.01f)
                        alpha = lineProgress.value
                    }
                    .clip(RoundedCornerShape(50))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colorScheme.primary,
                                colorScheme.secondary,
                                colorScheme.primary,
                                Color.Transparent
                            )
                        )
                    )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "MANGA · LIGHT NOVEL · TRANSLATOR",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.9.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = lineProgress.value
                        translationY = (1f - lineProgress.value) * 14f
                    }
                    .testTag("splash_subtitle")
            )
        }
    }
}
