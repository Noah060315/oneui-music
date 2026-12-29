package com.noah060315.oneuimusic.ui.components

import android.graphics.Bitmap
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Hardware-accelerated album cover blur powered by Android's native `RenderEffect.createBlurEffect`
 * on API 31+ (`Build.VERSION_CODES.S`), with a soft tinted gradient fallback on API 26–30.
 *
 * Optionally layers a continuously drifting bottom-half fluid color glow (`fluidBottomProgress`)
 * and a tileable fine stippled frosted-glass texture (`showFrostedTexture`) across the entire surface.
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
    fluidBottomProgress: Float = 0f,
    showFrostedTexture: Boolean = true,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    val blurPx = with(LocalDensity.current) { blurRadius.toPx().coerceAtLeast(1f) }
    val seedColors = coverBackdropColors(title)
    val clampedFluid = fluidBottomProgress.coerceIn(0f, 1f)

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
                val request = remember(context, url) {
                    ArtworkCache.buildRequest(context, url)
                }
                val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.graphicsLayer {
                        renderEffect = AndroidRenderEffect
                            .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                            .asComposeRenderEffect()
                        // Slight overscale hides clamped transparent edge pixels after strong blur.
                        scaleX = 1.24f * saturationScale.coerceIn(1f, 1.3f).let { 1f + (it - 1f) * 0.2f }
                        scaleY = 1.24f * saturationScale.coerceIn(1f, 1.3f).let { 1f + (it - 1f) * 0.2f }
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
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier),
                )
            }
        }

        // Layered contrast scrim: uniform in mini-player pill, darker top behind artwork in Now Playing
        val baseTopAlpha = (scrimAlpha * (1f - (bottomScrimExtra / 0.24f).coerceIn(0f, 1f) * 0.35f)) + topScrimExtra
        val darkModeOverlay = colors.isDark || clampedFluid > 0.35f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (darkModeOverlay) {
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

        // Drifting bottom-half fluid color glow for Now Playing (teal/cyan -> slate -> warm peach/amber)
        if (clampedFluid > 0.01f) {
            FluidBottomHalfGlow(
                progress = clampedFluid,
                blurPx = (blurPx * 0.72f).coerceAtLeast(18f),
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Fine stippled frosted-glass grain texture on top of blur & fluid colors
        if (showFrostedTexture) {
            val grainAlpha = if (darkModeOverlay) 0.90f else 0.70f
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = FrostedGlassTextureCache.brush,
                    alpha = grainAlpha,
                )
            }
        }
    }
}

@Composable
private fun FluidBottomHalfGlow(
    progress: Float,
    blurPx: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "fluidGlassTransition")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fluidGlassPhase",
    )

    val fluidBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.graphicsLayer {
            alpha = progress
            renderEffect = AndroidRenderEffect
                .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
            clip = true
        }
    } else {
        Modifier.graphicsLayer {
            alpha = progress
        }
    }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(fluidBlurModifier),
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val maxDim = max(w, h)

            // Soft horizontal wash anchoring the bottom half palette
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.44f to Color.Transparent,
                    0.56f to Color(0xFF1F3038).copy(alpha = 0.50f),
                    0.78f to Color(0xFF4A6472).copy(alpha = 0.72f),
                    1.00f to Color(0xFFDCC8B6).copy(alpha = 0.62f),
                ),
            )

            // 1. Deep cyan/teal anchor (left-lower drifting diagonally)
            val c1 = Offset(
                x = w * (0.14f + 0.16f * sin(phase)),
                y = h * (0.68f + 0.08f * cos(phase)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF43A4B6).copy(alpha = 0.92f),
                        Color(0xFF72CBD6).copy(alpha = 0.58f),
                        Color.Transparent,
                    ),
                    center = c1,
                    radius = maxDim * 0.54f,
                ),
                center = c1,
                radius = maxDim * 0.54f,
            )

            // 2. Luminous misty sea-glass highlight (sweeping bottom-left to center)
            val c2 = Offset(
                x = w * (0.28f + 0.22f * cos(phase + 1.2f)),
                y = h * (0.90f - 0.09f * sin(phase + 0.8f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF72CBD6).copy(alpha = 0.86f),
                        Color(0xFFDCC8B6).copy(alpha = 0.36f),
                        Color.Transparent,
                    ),
                    center = c2,
                    radius = maxDim * 0.50f,
                ),
                center = c2,
                radius = maxDim * 0.50f,
            )

            // 3. Muted cool slate bridge (center breathing vertically)
            val c3 = Offset(
                x = w * (0.50f + 0.18f * sin(phase + 2.4f)),
                y = h * (0.62f + 0.07f * sin(phase * 2f + 0.5f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4A6472).copy(alpha = 0.82f),
                        Color(0xFF7E96A4).copy(alpha = 0.50f),
                        Color.Transparent,
                    ),
                    center = c3,
                    radius = maxDim * 0.46f,
                ),
                center = c3,
                radius = maxDim * 0.46f,
            )

            // 4. Warm peach glow (right-mid drifting across toward bottom-right)
            val c4 = Offset(
                x = w * (0.86f - 0.18f * cos(phase + 0.7f)),
                y = h * (0.70f + 0.10f * sin(phase + 1.9f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE3A176).copy(alpha = 0.92f),
                        Color(0xFFD68C60).copy(alpha = 0.54f),
                        Color.Transparent,
                    ),
                    center = c4,
                    radius = maxDim * 0.54f,
                ),
                center = c4,
                radius = maxDim * 0.54f,
            )

            // 5. Warm amber-sand base glow (bottom-right drifting smoothly with counter-harmonic)
            val c5 = Offset(
                x = w * (0.76f + 0.16f * sin(phase + 3.6f)),
                y = h * (0.92f - 0.06f * cos(phase * 2f + 1.1f)),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFD68C60).copy(alpha = 0.88f),
                        Color(0xFFDCC8B6).copy(alpha = 0.42f),
                        Color.Transparent,
                    ),
                    center = c5,
                    radius = maxDim * 0.48f,
                ),
                center = c5,
                radius = maxDim * 0.48f,
            )
        }

        // Crisp dark fade over the top half so fluid glow stays strictly in the bottom half
        // beneath artwork & track title, with a gentle readability veil at the very bottom.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.78f * progress),
                        0.36f to Color.Black.copy(alpha = 0.92f * progress),
                        0.48f to Color.Black.copy(alpha = 0.62f * progress),
                        0.62f to Color.Black.copy(alpha = 0.0f),
                        1.00f to Color.Black.copy(alpha = 0.14f * progress),
                    ),
                ),
        )
    }
}

private object FrostedGlassTextureCache {
    private const val TILE_SIZE = 128

    val brush: ShaderBrush by lazy {
        val pixels = IntArray(TILE_SIZE * TILE_SIZE)
        var state = 0x9E3779B9.toInt()
        for (i in pixels.indices) {
            // Deterministic xorshift32 PRNG for crisp, tileable matte glass micro-stipple
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            val sample = state and 0xFF
            val micro = (state ushr 8) and 0xFF
            pixels[i] = when {
                // Fine sparkling bright beads mimicking frosted glass refraction
                sample > 236 -> {
                    val a = 24 + (micro % 16)
                    (a shl 24) or 0x00FFFFFF
                }
                sample > 142 -> {
                    val a = 8 + (micro % 14)
                    (a shl 24) or 0x00FFFFFF
                }
                sample < 110 -> {
                    val a = 6 + (micro % 14)
                    (a shl 24) or 0x00000000
                }
                else -> 0x00000000
            }
        }
        val bitmap = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
        ShaderBrush(
            ImageShader(
                image = bitmap.asImageBitmap(),
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated,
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
