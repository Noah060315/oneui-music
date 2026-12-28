package com.noah060315.oneuimusic.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Hardware-accelerated album cover blur powered by Android's native `RenderEffect.createBlurEffect`
 * on API 31+ (`Build.VERSION_CODES.S`), with a soft tinted gradient fallback on API 26–30.
 */
@Composable
fun NativeBlurredCoverBackdrop(
    imageUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 44.dp,
    scrimAlpha: Float = 0.56f,
    bottomScrimExtra: Float = 0.24f,
    topScrimExtra: Float = 0f,
    saturationScale: Float = 1.25f,
    crossfadeMs: Int = 420,
) {
    val colors = OneUiTheme.colors
    val blurPx = with(LocalDensity.current) { blurRadius.toPx().coerceAtLeast(1f) }
    val seedColors = coverBackdropColors(title)

    Box(modifier = modifier) {
        // Fallback atmospheric base behind artwork (and primary surface on API < 31 or missing art)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                seedColors.first.copy(alpha = 0.72f),
                                seedColors.second.copy(alpha = 0.58f),
                                Color(0xFF0A0A0F),
                            )
                        } else {
                            listOf(
                                seedColors.first.copy(alpha = 0.28f),
                                colors.surface,
                                colors.background,
                            )
                        },
                    ),
                ),
        )

        Crossfade(
            targetState = imageUrl,
            animationSpec = tween(durationMillis = crossfadeMs),
            label = "nativeBlurCoverCrossfade",
            modifier = Modifier.fillMaxSize(),
        ) { url ->
            if (!url.isNullOrBlank()) {
                val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.graphicsLayer {
                        renderEffect = AndroidRenderEffect
                            .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                            .asComposeRenderEffect()
                        // Slight overscale hides clamped transparent edge pixels after strong blur.
                        scaleX = 1.22f * saturationScale.coerceIn(1f, 1.3f).let { 1f + (it - 1f) * 0.2f }
                        scaleY = 1.22f * saturationScale.coerceIn(1f, 1.3f).let { 1f + (it - 1f) * 0.2f }
                        clip = true
                    }
                } else {
                    Modifier.graphicsLayer {
                        alpha = if (colors.isDark) 0.42f else 0.22f
                        scaleX = 1.35f
                        scaleY = 1.35f
                    }
                }

                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier),
                )
            }
        }

        // Layered contrast scrim: uniform in mini-player pill, darker top & warm glowing lower half in Now Playing
        val baseTopAlpha = (scrimAlpha * (1f - (bottomScrimExtra / 0.24f).coerceIn(0f, 1f) * 0.35f)) + topScrimExtra
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color.Black.copy(alpha = baseTopAlpha.coerceIn(0f, 0.92f)),
                                Color.Black.copy(alpha = scrimAlpha.coerceIn(0f, 0.92f)),
                                Color(0xFF06060A).copy(alpha = (scrimAlpha + bottomScrimExtra).coerceIn(0f, 0.92f)),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = (baseTopAlpha * 0.95f).coerceIn(0f, 0.95f)),
                                Color.White.copy(alpha = (scrimAlpha + bottomScrimExtra * 0.5f).coerceIn(0f, 0.95f)),
                                colors.background.copy(alpha = (0.72f + bottomScrimExtra).coerceIn(0f, 0.95f)),
                            )
                        },
                    ),
                ),
        )
    }
}

private fun coverBackdropColors(seed: String): Pair<Color, Color> {
    val pairs = listOf(
        Color(0xFF5A255E) to Color(0xFF1F1230),
        Color(0xFF2D3A7A) to Color(0xFF11182F),
        Color(0xFF1E5B5B) to Color(0xFF0D2328),
        Color(0xFF6B2848) to Color(0xFF23101D),
        Color(0xFF473170) to Color(0xFF171226),
        Color(0xFF6D3922) to Color(0xFF24130D),
    )
    return pairs[kotlin.math.abs(seed.hashCode()) % pairs.size]
}
