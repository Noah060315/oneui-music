package com.noah060315.oneuimusic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Choreographer
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

val LocalSamsungBlurConfig = staticCompositionLocalOf { SamsungBlurConfig() }
val LocalSamsungBlurStatusCallback = staticCompositionLocalOf<(SamsungBlurStatus) -> Unit> { {} }

/**
 * Hardware-accelerated album cover blur backdrop.
 *
 * - When `useSamsungBlur = true` (Now Playing, Mini Player, and Settings Live Preview), uses the
 *   balanced Samsung `SemBlurInfo` pipeline (`AndroidView` with a pre-allocated `32×64` Gaussian
 *   color-diffusion field throttled to ~24 fps + `RenderEffect` fallback on non-Samsung devices) and a single
 *   pre-baked `256×256 ARGB_8888` isotropic band-pass organic micro-grain texture (bright frosted
 *   crystals + subtle dark etched pits, zero low-frequency clouds or directional streaks) blended
 *   directly over the moving glow via `SRC_OVER` + `ComposeShader(DST_IN)` — zero offscreen
 *   `saveLayer` copies, zero continuous glint redraws, and region-clipped fillrate.
 * - When `useSamsungBlur = false` (Home spotlight cards inside `HorizontalPager`), keeps the fast
 *   pure-Compose `AsyncImage` + `RenderEffect` blur path sharing the same organic grain tile.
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
    fluidGlowProgress: Float = fluidBottomProgress,
    fluidExpandProgress: Float = fluidBottomProgress,
    showFrostedTexture: Boolean = true,
    frostedTextureStrength: Float = 0.85f,
    forceDarkScrim: Boolean = false,
    blurConfig: SamsungBlurConfig = LocalSamsungBlurConfig.current,
    cornerRadius: Dp = 0.dp,
    useSamsungBlur: Boolean = false,
) {
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val clampedFluid = fluidBottomProgress.coerceIn(0f, 1f)
    val clampedGlow = fluidGlowProgress.coerceIn(0f, 1f)
    val clampedExpand = fluidExpandProgress.coerceIn(0f, 1f)
    val darkModeOverlay = colors.isDark || forceDarkScrim || clampedFluid > 0.35f
    val adaptivePalette = rememberAdaptivePalette(
        artworkUrl = imageUrl,
        animDurationMs = 450,
    )
    val seedColors = if (imageUrl.isNullOrBlank()) {
        Color(0xFF000000) to Color(0xFF121212)
    } else {
        adaptivePalette.primaryDeep to adaptivePalette.secondaryDeep
    }

    if (useSamsungBlur) {
        val statusCallback = LocalSamsungBlurStatusCallback.current
        val cornerRadiusPx = with(density) { cornerRadius.toPx().coerceAtLeast(0f) }
        val coverBitmap = rememberSoftwareCoverBitmap(imageUrl)
        val coverPalette = rememberCoverFluidColors(imageUrl = imageUrl, fallbackSeed = title)

        val tintBaseColor = if (darkModeOverlay) {
            Color(0xFF0A0A10)
        } else {
            colors.surface
        }
        val tintColorInt = tintBaseColor.copy(alpha = blurConfig.tintAlpha.coerceIn(0f, 0.90f)).toArgb()
        val effectiveGrain = (blurConfig.frostedGrain * frostedTextureStrength).coerceIn(0f, 1.5f)
        val lightState = remember { CrystalLightState() }
        val crystalShadowsActive = showFrostedTexture &&
            blurConfig.frostedTexturePreset == FrostedTexturePreset.HIGH &&
            blurConfig.crystalGrainShadow > 0.01f &&
            effectiveGrain > 0.01f

        Box(modifier = modifier) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> SamsungBlurBackdropView(ctx) },
                update = { view ->
                    view.updateState(
                        bitmap = coverBitmap,
                        seedFirst = seedColors.first.toArgb(),
                        seedSecond = seedColors.second.toArgb(),
                        palette = coverPalette,
                        config = blurConfig,
                        fluidGlowProgress = clampedGlow,
                        fluidExpandProgress = clampedExpand,
                        tintColorInt = tintColorInt,
                        cornerRadiusPx = cornerRadiusPx,
                        lightState = if (crystalShadowsActive) lightState else null,
                        onStatus = statusCallback,
                    )
                },
            )

            // Contrast scrim driven directly by Top/Bottom Dark Scrim sliders on Now Playing
            val effectiveTopScrim = if (clampedFluid > 0.05f) {
                (blurConfig.topScrimAlpha * clampedFluid + (scrimAlpha + topScrimExtra) * (1f - clampedFluid))
                    .coerceIn(0f, 0.95f)
            } else {
                (scrimAlpha * 0.65f + topScrimExtra).coerceIn(0f, 0.95f)
            }
            val effectiveBottomScrim = if (clampedFluid > 0.05f) {
                (blurConfig.bottomScrimAlpha * clampedFluid + (scrimAlpha + bottomScrimExtra) * (1f - clampedFluid))
                    .coerceIn(0f, 0.92f)
            } else {
                (scrimAlpha * 0.55f + bottomScrimExtra * 0.5f).coerceIn(0f, 0.92f)
            }
            val scrimColor = if (darkModeOverlay) Color.Black else Color.White

            if (blurConfig.mode != SamsungBlurMode.WINDOW || effectiveTopScrim > 0.01f || effectiveBottomScrim > 0.01f) {
                val windowScale = if (blurConfig.mode == SamsungBlurMode.WINDOW) 0.55f else 1f
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.00f to scrimColor.copy(alpha = (effectiveTopScrim * windowScale).coerceIn(0f, 0.95f)),
                                0.48f to scrimColor.copy(alpha = ((effectiveTopScrim * 0.55f + effectiveBottomScrim * 0.45f) * windowScale).coerceIn(0f, 0.94f)),
                                1.00f to scrimColor.copy(alpha = (effectiveBottomScrim * windowScale).coerceIn(0f, 0.92f)),
                            ),
                        ),
                )
            }

            if (showFrostedTexture && (effectiveGrain > 0.01f || (blurConfig.frostedTexturePreset.enableSheen && blurConfig.glassGlint > 0.01f))) {
                FrostedGlassOverlay(
                    texturePreset = blurConfig.frostedTexturePreset,
                    effectiveGrain = effectiveGrain,
                    grainSize = blurConfig.frostedGrainSize.coerceIn(0.50f, 3.00f),
                    glassGlint = blurConfig.glassGlint.coerceIn(0f, 1f),
                    crystalGrainShadow = blurConfig.crystalGrainShadow.coerceIn(0f, 1.5f),
                    lightState = if (crystalShadowsActive) lightState else null,
                    fluidReach = blurConfig.fluidReach,
                    clampedFluid = clampedFluid,
                    darkModeOverlay = darkModeOverlay,
                    tintColor = coverPalette.highlight,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }

    // Fast pure-Compose path for Home spotlight cards inside HorizontalPager
    val context = LocalContext.current
    val blurPx = with(density) { blurRadius.toPx().coerceAtLeast(1f) }
    val baseTopAlpha = (scrimAlpha * (1f - (bottomScrimExtra / 0.24f).coerceIn(0f, 1f) * 0.35f)) + topScrimExtra

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = if (darkModeOverlay) {
                            listOf(
                                adaptivePalette.primaryDeep,
                                adaptivePalette.secondaryDeep,
                                Color(0xFF000000),
                            )
                        } else {
                            listOf(
                                adaptivePalette.primaryDeep.copy(alpha = 0.24f),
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
                        scaleX = 1.24f * saturationScale.coerceIn(1f, 1.3f).let { 1f + (it - 1f) * 0.2f }
                        scaleY = 1.24f * saturationScale.coerceIn(1f, 1.3f).let { 1f + (it - 1f) * 0.2f }
                        clip = true
                    }
                } else {
                    Modifier.graphicsLayer {
                        alpha = if (darkModeOverlay) 0.42f else 0.22f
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (darkModeOverlay) {
                            listOf(
                                Color.Black.copy(alpha = (baseTopAlpha + clampedFluid * 0.22f).coerceIn(0f, 0.94f)),
                                Color.Black.copy(alpha = (scrimAlpha + clampedFluid * 0.32f).coerceIn(0f, 0.94f)),
                                Color(0xFF050508).copy(alpha = (scrimAlpha + bottomScrimExtra + clampedFluid * 0.36f).coerceIn(0f, 0.94f)),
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

        if (showFrostedTexture) {
            val densityScale = (density.density / 2.625f).coerceIn(0.85f, 1.35f)
            val holder = remember { FrostedPaintHolder() }
            val texturePreset = blurConfig.frostedTexturePreset
            val grainSize = blurConfig.frostedGrainSize.coerceIn(0.50f, 3.00f)
            val shadowStrength = blurConfig.crystalGrainShadow.coerceIn(0f, 1.5f)
            val alphaFloat = ((if (darkModeOverlay) 0.94f else 0.72f) * frostedTextureStrength).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f) return@Canvas
                drawIntoCanvas { canvas ->
                    holder.drawUnmasked(
                        nativeCanvas = canvas.nativeCanvas,
                        width = w,
                        height = h,
                        scale = densityScale,
                        grainSize = grainSize,
                        alpha = alphaFloat,
                        preset = texturePreset,
                        shadowStrength = shadowStrength,
                        lightX = 0.50f,
                        lightY = 0.12f,
                        darkModeOverlay = darkModeOverlay,
                    )
                }
            }
        }
    }
}

private object CoverSoftwareBitmapCache {
    private const val MAX_ENTRIES = 8
    private val map = Collections.synchronizedMap(
        object : LinkedHashMap<String, Bitmap>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
                size > MAX_ENTRIES
        },
    )

    fun get(key: String): Bitmap? = map[key]?.takeIf { !it.isRecycled }

    fun put(key: String, bitmap: Bitmap) {
        map[key] = bitmap
    }
}

@Composable
private fun rememberSoftwareCoverBitmap(imageUrl: String?): Bitmap? {
    val context = LocalContext.current
    val cacheKey = remember(imageUrl) { imageUrl?.let(ArtworkCache::cacheKey).orEmpty() }
    var bitmap by remember(cacheKey) {
        mutableStateOf(if (cacheKey.isNotEmpty()) CoverSoftwareBitmapCache.get(cacheKey) else null)
    }

    LaunchedEffect(imageUrl, cacheKey) {
        if (imageUrl.isNullOrBlank() || cacheKey.isEmpty()) {
            bitmap = null
            return@LaunchedEffect
        }
        CoverSoftwareBitmapCache.get(cacheKey)?.let { cached ->
            bitmap = cached
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context.applicationContext)
                val request = ArtworkCache.buildRequest(context.applicationContext, imageUrl)
                    .newBuilder()
                    .allowHardware(false)
                    .size(384)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val raw = (result.image as? BitmapImage)?.bitmap ?: return@runCatching null
                if (raw.config == Bitmap.Config.HARDWARE) {
                    raw.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    raw
                }
            }.getOrNull()
        }
        if (loaded != null && !loaded.isRecycled) {
            CoverSoftwareBitmapCache.put(cacheKey, loaded)
            bitmap = loaded
        }
    }

    return bitmap
}

/**
 * Draw-phase-only normalized ambient light coordinate bridge shared between `FluidCoverCanvasView`
 * and `FrostedGlassOverlay` so Crystal grain shadows track the live bright light source without
 * triggering Compose recomposition or layout passes.
 */
private class CrystalLightState {
    @Volatile
    var x: Float = 0.50f
    @Volatile
    var y: Float = 0.24f
    private val versionState = mutableIntStateOf(0)
    val version: Int get() = versionState.intValue

    fun update(newX: Float, newY: Float) {
        val cx = newX.coerceIn(0f, 1f)
        val cy = newY.coerceIn(0f, 1f)
        if (abs(cx - x) > 0.015f || abs(cy - y) > 0.015f) {
            x = cx
            y = cy
            versionState.intValue = versionState.intValue + 1
        }
    }
}

@Composable
private fun FrostedGlassOverlay(
    texturePreset: FrostedTexturePreset,
    effectiveGrain: Float,
    grainSize: Float,
    glassGlint: Float,
    crystalGrainShadow: Float,
    lightState: CrystalLightState?,
    fluidReach: Float,
    clampedFluid: Float,
    darkModeOverlay: Boolean,
    tintColor: Color,
    modifier: Modifier = Modifier,
) {
    val densityScale = (LocalDensity.current.density / 2.625f).coerceIn(0.85f, 1.35f)
    val reach = fluidReach.coerceIn(0.20f, 1f)
    val maskStart = (1f - reach - 0.14f).coerceIn(0f, 0.85f)
    val maskFull = (1f - reach * 0.62f).coerceIn(maskStart + 0.05f, 1f)
    val applyMask = clampedFluid > 0.01f
    val sheenTintArgb = remember(tintColor, darkModeOverlay) {
        val blend = if (darkModeOverlay) 0.30f else 0.12f
        lerp(Color.White, tintColor, blend).toArgb()
    }
    val paintHolder = remember { FrostedPaintHolder() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Read strictly in draw phase so light movement never recomposes Compose tree
        @Suppress("UNUSED_VARIABLE")
        val lightTick = lightState?.version ?: 0
        val lightX = lightState?.x ?: 0.50f
        val lightY = lightState?.y ?: if (applyMask) 0.24f else 0.04f

        drawIntoCanvas { canvas ->
            val nativeCanvas = canvas.nativeCanvas
            if (applyMask) {
                val topY = h * maskStart
                if (effectiveGrain > 0.01f) {
                    val baseAlpha = ((if (darkModeOverlay) 0.96f else 0.72f) * effectiveGrain).coerceIn(0f, 1f)
                    paintHolder.drawMasked(
                        nativeCanvas = nativeCanvas,
                        width = w,
                        height = h,
                        topY = topY,
                        fadeEndY = h * maskFull,
                        scale = densityScale,
                        grainSize = grainSize,
                        alpha = baseAlpha,
                        preset = texturePreset,
                        shadowStrength = crystalGrainShadow,
                        lightX = lightX,
                        lightY = lightY,
                        darkModeOverlay = darkModeOverlay,
                    )
                }
                if (texturePreset.enableSheen && glassGlint > 0.01f) {
                    val sheenAlpha = (0.085f * glassGlint * clampedFluid * texturePreset.sheenMultiplier)
                        .coerceIn(0f, 0.16f)
                    paintHolder.drawAmbientSheen(
                        nativeCanvas = nativeCanvas,
                        width = w,
                        height = h,
                        topY = topY,
                        tintRgb = sheenTintArgb,
                        alpha = sheenAlpha,
                    )
                }
            } else {
                // Mini Player & unmasked capsule fast path: single organic grain pass + whisper sheen
                if (effectiveGrain > 0.01f) {
                    val baseAlpha = ((if (darkModeOverlay) 0.94f else 0.72f) * effectiveGrain).coerceIn(0f, 1f)
                    paintHolder.drawUnmasked(
                        nativeCanvas = nativeCanvas,
                        width = w,
                        height = h,
                        scale = densityScale,
                        grainSize = grainSize,
                        alpha = baseAlpha,
                        preset = texturePreset,
                        shadowStrength = crystalGrainShadow,
                        lightX = lightX,
                        lightY = lightY,
                        darkModeOverlay = darkModeOverlay,
                    )
                }
                if (texturePreset.enableSheen && glassGlint > 0.01f) {
                    val sheenAlpha = (0.06f * glassGlint * texturePreset.sheenMultiplier)
                        .coerceIn(0f, 0.11f)
                    paintHolder.drawCapsuleSheen(
                        nativeCanvas = nativeCanvas,
                        width = w,
                        height = h,
                        tintRgb = sheenTintArgb,
                        alpha = sheenAlpha,
                    )
                }
            }
        }
    }
}

private data class AppliedBlurKey(
    val mode: SamsungBlurMode,
    val blurRadius: Int,
    val preset: SamsungBlurPreset,
    val useCustomCurve: Boolean,
    val curveSaturation: Int,
    val curveLevel: Int,
    val curveMinY: Int,
    val curveMaxY: Int,
    val tintColorInt: Int,
    val cornerRadiusPx: Int,
)

private class SamsungBlurBackdropView(context: Context) : FrameLayout(context) {
    private val coverCanvasView = FluidCoverCanvasView(context)
    private val blurSurfaceView = View(context)
    private val blurBgDrawable = GradientDrawable()

    private var appliedKey: AppliedBlurKey? = null
    private var lastReportedStatus: SamsungBlurStatus? = null
    private var currentCornerRadiusPx: Float = 0f
    private var pendingStatusCallback: ((SamsungBlurStatus) -> Unit)? = null
    private var lastFallbackRadiusPx: Float = -1f

    init {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, currentCornerRadiusPx)
            }
        }
        clipToOutline = true

        blurSurfaceView.background = blurBgDrawable
        blurSurfaceView.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, currentCornerRadiusPx)
            }
        }
        blurSurfaceView.clipToOutline = true

        addView(coverCanvasView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(blurSurfaceView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun updateState(
        bitmap: Bitmap?,
        seedFirst: Int,
        seedSecond: Int,
        palette: CoverFluidPalette,
        config: SamsungBlurConfig,
        fluidGlowProgress: Float,
        fluidExpandProgress: Float,
        tintColorInt: Int,
        cornerRadiusPx: Float,
        lightState: CrystalLightState?,
        onStatus: (SamsungBlurStatus) -> Unit,
    ) {
        pendingStatusCallback = onStatus

        val roundedCornerChanged = abs(cornerRadiusPx - currentCornerRadiusPx) > 0.5f
        if (roundedCornerChanged) {
            currentCornerRadiusPx = cornerRadiusPx
            invalidateOutline()
            blurSurfaceView.invalidateOutline()
        }

        val isWindowMode = config.mode == SamsungBlurMode.WINDOW
        coverCanvasView.alpha = if (isWindowMode) {
            (0.18f * config.coverArtAlpha).coerceIn(0f, 0.35f)
        } else {
            1f
        }
        coverCanvasView.updateContent(
            bitmap = bitmap,
            seedFirst = seedFirst,
            seedSecond = seedSecond,
            palette = palette,
            coverArtAlpha = config.coverArtAlpha,
            fluidIntensity = config.fluidIntensity,
            fluidReach = config.fluidReach,
            fluidSpeed = config.fluidSpeed,
            fluidBlend = config.fluidBlend,
            fluidGlowProgress = fluidGlowProgress,
            fluidExpandProgress = fluidExpandProgress,
            lightState = lightState,
        )

        val newKey = AppliedBlurKey(
            mode = config.mode,
            blurRadius = config.blurRadius,
            preset = config.preset,
            useCustomCurve = config.useCustomCurve,
            curveSaturation = (config.curveSaturation * 100f).roundToInt(),
            curveLevel = config.curveLevel.roundToInt(),
            curveMinY = config.curveMinY.roundToInt(),
            curveMaxY = config.curveMaxY.roundToInt(),
            tintColorInt = tintColorInt,
            cornerRadiusPx = cornerRadiusPx.roundToInt(),
        )

        if (newKey != appliedKey) {
            appliedKey = newKey
            blurBgDrawable.setColor(tintColorInt)
            blurBgDrawable.cornerRadius = cornerRadiusPx

            val status = SamsungBlurApi.applyBlur(
                view = blurSurfaceView,
                config = config,
                tintColorInt = tintColorInt,
                cornerRadiusPx = cornerRadiusPx,
            )

            if (!status.isApplied && !isWindowMode) {
                SamsungBlurApi.clearBlur(blurSurfaceView)
                applyFallbackRenderEffect(config)
            } else {
                clearFallbackRenderEffect()
            }

            if (status != lastReportedStatus) {
                lastReportedStatus = status
                post {
                    pendingStatusCallback?.invoke(status)
                }
            }
        }
    }

    private fun applyFallbackRenderEffect(config: SamsungBlurConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val targetRadius = when (config.mode) {
            SamsungBlurMode.PRESET -> when (config.preset) {
                SamsungBlurPreset.LOW_DARK, SamsungBlurPreset.LOW_LIGHT -> 32f
                SamsungBlurPreset.MED_DARK, SamsungBlurPreset.MED_LIGHT -> 56f
                SamsungBlurPreset.HIGH_DARK, SamsungBlurPreset.HIGH_LIGHT -> 86f
            }
            SamsungBlurMode.CANVAS -> (config.blurRadius * 0.45f).coerceIn(0f, 180f)
            SamsungBlurMode.WINDOW -> 0f
        }
        if (abs(targetRadius - lastFallbackRadiusPx) < 0.5f) return
        lastFallbackRadiusPx = targetRadius
        if (targetRadius <= 0.5f) {
            coverCanvasView.setRenderEffect(null)
            coverCanvasView.scaleX = 1f
            coverCanvasView.scaleY = 1f
        } else {
            coverCanvasView.setRenderEffect(
                AndroidRenderEffect.createBlurEffect(targetRadius, targetRadius, Shader.TileMode.CLAMP),
            )
            coverCanvasView.scaleX = 1.24f
            coverCanvasView.scaleY = 1.24f
        }
    }

    private fun clearFallbackRenderEffect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (lastFallbackRadiusPx == 0f) return
        lastFallbackRadiusPx = 0f
        coverCanvasView.setRenderEffect(null)
        coverCanvasView.scaleX = 1f
        coverCanvasView.scaleY = 1f
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        SamsungBlurApi.clearBlur(blurSurfaceView)
        coverCanvasView.stopAnimation()
    }
}

private class FluidCoverCanvasView(context: Context) : View(context) {
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val dstRect = RectF()

    // Compact 32x64 (8 KB) separable Gaussian color-diffusion field: C-infinity smooth, zero
    // popping, zero draw-order swaps, and silky bilinear upscale through hardware blur.
    private val fluidBuffer: Bitmap = Bitmap.createBitmap(
        FIELD_WIDTH,
        FIELD_HEIGHT,
        Bitmap.Config.ARGB_8888,
    )
    private val fieldPixels = IntArray(FIELD_WIDTH * FIELD_HEIGHT)
    private val wx = Array(2) { FloatArray(FIELD_WIDTH) }
    private val wy = Array(2) { FloatArray(FIELD_HEIGHT) }
    private val vertMask = FloatArray(FIELD_HEIGHT)
    private val emitterX = FloatArray(2)
    private val emitterY = FloatArray(2)
    private val fluidBlitPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    private var coverBitmap: Bitmap? = null
    private var hasInitializedColors: Boolean = false

    // Smoothly interpolated RGB floats (0..255) for liquid crossfades across track changes
    private val curR = floatArrayOf(18f, 18f)
    private val curG = floatArrayOf(18f, 18f)
    private val curB = floatArrayOf(22f, 22f)
    private val tgtR = floatArrayOf(18f, 18f)
    private val tgtG = floatArrayOf(18f, 18f)
    private val tgtB = floatArrayOf(22f, 22f)

    private val curSeedR = floatArrayOf(31f, 10f)
    private val curSeedG = floatArrayOf(18f, 10f)
    private val curSeedB = floatArrayOf(48f, 15f)
    private val tgtSeedR = floatArrayOf(31f, 10f)
    private val tgtSeedG = floatArrayOf(18f, 10f)
    private val tgtSeedB = floatArrayOf(48f, 15f)

    private var lastBaseSeed1: Int = 0
    private var lastBaseSeed2: Int = 0
    private var lastBaseHeight: Int = -1
    private var cachedBaseGradient: LinearGradient? = null

    private var coverArtAlpha: Float = 0.78f
    private var fluidIntensity: Float = 0.88f
    private var fluidReach: Float = 0.62f
    private var fluidSpeed: Float = 1.0f
    private var fluidBlend: Float = 0.50f
    private var fluidGlowProgress: Float = 0f
    private var fluidExpandProgress: Float = 0f
    private var lightState: CrystalLightState? = null

    private var elapsedSec: Double = 0.0
    private var lastFrameNanos: Long = 0L
    private var lastDrawNanos: Long = 0L
    private var isAnimating: Boolean = false
    private var colorTransitionActive: Boolean = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isAnimating) return
            if (lastFrameNanos != 0L) {
                val dtSec = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).coerceIn(0.0, 0.1)
                elapsedSec += dtSec * fluidSpeed.toDouble()
                stepColorInterpolation(dtSec)
            }
            lastFrameNanos = frameTimeNanos

            if (lastDrawNanos == 0L || frameTimeNanos - lastDrawNanos >= MIN_FRAME_INTERVAL_NANOS) {
                lastDrawNanos = frameTimeNanos
                invalidate()
            }

            if (shouldKeepAnimating()) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                stopAnimation()
            }
        }
    }

    fun updateContent(
        bitmap: Bitmap?,
        seedFirst: Int,
        seedSecond: Int,
        palette: CoverFluidPalette,
        coverArtAlpha: Float,
        fluidIntensity: Float,
        fluidReach: Float,
        fluidSpeed: Float,
        fluidBlend: Float,
        fluidGlowProgress: Float,
        fluidExpandProgress: Float,
        lightState: CrystalLightState?,
    ) {
        this.coverBitmap = bitmap
        this.lightState = lightState
        setTargetColor(0, palette.primary.toArgb())
        setTargetColor(1, palette.secondary.toArgb())
        setTargetSeed(0, seedFirst)
        setTargetSeed(1, seedSecond)

        if (!hasInitializedColors) {
            hasInitializedColors = true
            for (i in 0..1) {
                curR[i] = tgtR[i]
                curG[i] = tgtG[i]
                curB[i] = tgtB[i]
            }
            for (i in 0..1) {
                curSeedR[i] = tgtSeedR[i]
                curSeedG[i] = tgtSeedG[i]
                curSeedB[i] = tgtSeedB[i]
            }
            colorTransitionActive = false
        } else {
            colorTransitionActive = hasPendingColorDelta()
        }

        this.coverArtAlpha = coverArtAlpha.coerceIn(0f, 1f)
        this.fluidIntensity = fluidIntensity.coerceIn(0f, 1f)
        this.fluidReach = fluidReach.coerceIn(0.20f, 1f)
        this.fluidSpeed = fluidSpeed.coerceIn(0f, 3f)
        this.fluidBlend = fluidBlend.coerceIn(0f, 1f)
        this.fluidGlowProgress = fluidGlowProgress.coerceIn(0f, 1f)
        this.fluidExpandProgress = fluidExpandProgress.coerceIn(0f, 1f)

        syncAnimationState()
        invalidate()
    }

    private fun setTargetColor(idx: Int, argb: Int) {
        tgtR[idx] = ((argb ushr 16) and 0xFF).toFloat()
        tgtG[idx] = ((argb ushr 8) and 0xFF).toFloat()
        tgtB[idx] = (argb and 0xFF).toFloat()
    }

    private fun setTargetSeed(idx: Int, argb: Int) {
        tgtSeedR[idx] = ((argb ushr 16) and 0xFF).toFloat()
        tgtSeedG[idx] = ((argb ushr 8) and 0xFF).toFloat()
        tgtSeedB[idx] = (argb and 0xFF).toFloat()
    }

    private fun hasPendingColorDelta(): Boolean {
        for (i in 0..1) {
            if (abs(tgtR[i] - curR[i]) > 0.4f ||
                abs(tgtG[i] - curG[i]) > 0.4f ||
                abs(tgtB[i] - curB[i]) > 0.4f
            ) {
                return true
            }
        }
        for (i in 0..1) {
            if (abs(tgtSeedR[i] - curSeedR[i]) > 0.4f ||
                abs(tgtSeedG[i] - curSeedG[i]) > 0.4f ||
                abs(tgtSeedB[i] - curSeedB[i]) > 0.4f
            ) {
                return true
            }
        }
        return false
    }

    private fun stepColorInterpolation(dtSec: Double) {
        if (!colorTransitionActive) return
        val factor = (1.0 - exp(-dtSec * 4.2)).toFloat().coerceIn(0f, 1f)
        for (i in 0..1) {
            curR[i] += (tgtR[i] - curR[i]) * factor
            curG[i] += (tgtG[i] - curG[i]) * factor
            curB[i] += (tgtB[i] - curB[i]) * factor
        }
        for (i in 0..1) {
            curSeedR[i] += (tgtSeedR[i] - curSeedR[i]) * factor
            curSeedG[i] += (tgtSeedG[i] - curSeedG[i]) * factor
            curSeedB[i] += (tgtSeedB[i] - curSeedB[i]) * factor
        }
        if (!hasPendingColorDelta()) {
            for (i in 0..1) {
                curR[i] = tgtR[i]
                curG[i] = tgtG[i]
                curB[i] = tgtB[i]
            }
            for (i in 0..1) {
                curSeedR[i] = tgtSeedR[i]
                curSeedG[i] = tgtSeedG[i]
                curSeedB[i] = tgtSeedB[i]
            }
            colorTransitionActive = false
        }
    }

    private fun shouldKeepAnimating(): Boolean {
        if (!isAttachedToWindow) return false
        val glowMoving = fluidGlowProgress > 0.01f && fluidIntensity > 0.01f && fluidSpeed > 0.01f
        return glowMoving || colorTransitionActive
    }

    private fun syncAnimationState() {
        val shouldAnimate = shouldKeepAnimating()
        if (shouldAnimate && !isAnimating) {
            isAnimating = true
            lastFrameNanos = 0L
            lastDrawNanos = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else if (!shouldAnimate && isAnimating) {
            stopAnimation()
        }
    }

    fun stopAnimation() {
        if (!isAnimating) return
        isAnimating = false
        lastFrameNanos = 0L
        lastDrawNanos = 0L
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimationState()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: AndroidCanvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        val seed1 = packRgb(curSeedR[0], curSeedG[0], curSeedB[0])
        val seed2 = packRgb(curSeedR[1], curSeedG[1], curSeedB[1])
        val hInt = h.roundToInt()
        val bgGradient = if (cachedBaseGradient != null &&
            lastBaseSeed1 == seed1 &&
            lastBaseSeed2 == seed2 &&
            lastBaseHeight == hInt
        ) {
            cachedBaseGradient!!
        } else {
            LinearGradient(
                0f,
                0f,
                0f,
                h,
                intArrayOf(seed1, seed2, 0xFF060609.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            ).also {
                lastBaseSeed1 = seed1
                lastBaseSeed2 = seed2
                lastBaseHeight = hInt
                cachedBaseGradient = it
            }
        }
        basePaint.shader = bgGradient
        canvas.drawRect(0f, 0f, w, h, basePaint)

        val bmp = coverBitmap
        if (bmp != null && !bmp.isRecycled && coverArtAlpha > 0.01f) {
            val scale = max(w / bmp.width.toFloat(), h / bmp.height.toFloat())
            val dx = (w - bmp.width * scale) * 0.5f
            val dy = (h - bmp.height * scale) * 0.5f
            matrix.reset()
            matrix.setScale(scale, scale)
            matrix.postTranslate(dx, dy)
            bitmapPaint.alpha = (coverArtAlpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawBitmap(bmp, matrix, bitmapPaint)
        }

        val strength = fluidGlowProgress * fluidIntensity
        if (strength > 0.01f) {
            renderGaussianFluidField(strength)
            dstRect.set(0f, 0f, w, h)
            fluidBlitPaint.alpha = 255
            canvas.drawBitmap(fluidBuffer, null, dstRect, fluidBlitPaint)
        } else {
            // Fall back to top album cover light / capsule sheen light when fluid glow is off
            lightState?.update(0.50f, if (fluidExpandProgress > 0.5f) 0.22f else 0.04f)
        }
    }

    private fun renderGaussianFluidField(strength: Float) {
        val t = (elapsedSec * 0.24).toFloat()
        val expand = fluidExpandProgress

        // Morphs seamlessly between full-height pill glow (Mini Player, expand=0)
        // and full edge-to-edge bottom-half flow (Now Playing, expand=1).
        val regionTop = ((1f - fluidReach * 0.86f).coerceIn(0.08f, 0.80f)) * expand
        val regionHeight = (1f - regionTop).coerceAtLeast(0.32f)
        val yMid = regionTop + regionHeight * 0.52f
        val yAmp = regionHeight * 0.44f
        val xAmp = 0.44f

        // Exact 180-degree mirror-opposed weaving motion: the two pools drift smoothly
        // between opposite edges and corners with exact 50/50 balance and healthy separation.
        val morph = 0.55f * sin(t * 0.31f)
        val theta0 = t * 0.78f
        val dx = xAmp * sin(theta0 + morph)
        val dy = yAmp * cos(theta0 - 0.5f * morph)
        emitterX[0] = 0.50f + dx
        emitterY[0] = yMid + dy
        emitterX[1] = 0.50f - dx
        emitterY[1] = yMid - dy

        // Publish luminance-weighted dominant ambient light position for Crystal grain shadows
        lightState?.let { ls ->
            val lum0 = 0.299f * curR[0] + 0.587f * curG[0] + 0.114f * curB[0] + 32f
            val lum1 = 0.299f * curR[1] + 0.587f * curG[1] + 0.114f * curB[1] + 32f
            val lumSum = (lum0 + lum1).coerceAtLeast(1f)
            val fluidLightX = (emitterX[0] * lum0 + emitterX[1] * lum1) / lumSum
            val fluidLightY = (emitterY[0] * lum0 + emitterY[1] * lum1) / lumSum
            val coverLightY = if (expand > 0.5f) 0.24f else 0.04f
            val coverWeight = (1f - strength * 0.72f).coerceIn(0.18f, 1f)
            ls.update(
                newX = fluidLightX * (1f - coverWeight) + 0.50f * coverWeight,
                newY = fluidLightY * (1f - coverWeight) + coverLightY * coverWeight,
            )
        }

        val b = fluidBlend.coerceIn(0f, 1f)
        val sigmaX = 0.31f + 0.19f * b
        val sigmaY = ((0.27f + 0.19f * b) * regionHeight).coerceAtLeast(0.18f + 0.08f * b)
        val invTwoSx2 = 1f / (2f * sigmaX * sigmaX)
        val invTwoSy2 = 1f / (2f * sigmaY * sigmaY)

        // Blend band smoothly expands from crisp separated pools (0%) to soft full blend (100%)
        val bandHalf = 0.08f + 0.42f * b
        val bandStart = 0.50f - bandHalf
        val bandSpan = (bandHalf * 2f).coerceAtLeast(0.01f)
        val sepWeight = (1f - b * 2f).coerceIn(0f, 1f)
        val fullFillWeight = ((b - 0.5f) * 2f).coerceIn(0f, 1f)

        // Precompute separable 1D Gaussian weights so inner loop has zero exp() calls
        val invWm1 = 1f / (FIELD_WIDTH - 1)
        val invHm1 = 1f / (FIELD_HEIGHT - 1)
        for (k in 0..1) {
            val ex = emitterX[k]
            val ey = emitterY[k]
            val wRow = wx[k]
            val hRow = wy[k]
            for (x in 0 until FIELD_WIDTH) {
                val dxCell = x * invWm1 - ex
                wRow[x] = exp(-dxCell * dxCell * invTwoSx2)
            }
            for (y in 0 until FIELD_HEIGHT) {
                val dyCell = y * invHm1 - ey
                hRow[y] = exp(-dyCell * dyCell * invTwoSy2)
            }
        }

        val maskStart = ((1f - fluidReach - 0.06f).coerceIn(0f, 0.82f)) * expand
        val maskFull = ((1f - fluidReach * 0.44f).coerceIn(maskStart + 0.08f, 1f)) * expand
        val maskSpan = (maskFull - maskStart).coerceAtLeast(0.001f)
        for (y in 0 until FIELD_HEIGHT) {
            val v = y * invHm1
            val m = if (expand <= 0.002f) {
                1f
            } else {
                val raw = ((v - maskStart) / maskSpan).coerceIn(0f, 1f)
                raw * raw * (3f - 2f * raw)
            }
            vertMask[y] = m * strength
        }

        val wx0 = wx[0]
        val wx1 = wx[1]
        val wy0 = wy[0]
        val wy1 = wy[1]
        val r0 = curR[0]
        val g0 = curG[0]
        val b0 = curB[0]
        val r1 = curR[1]
        val g1 = curG[1]
        val b1 = curB[1]

        for (y in 0 until FIELD_HEIGHT) {
            val rowOff = y * FIELD_WIDTH
            val aFloat = vertMask[y]
            if (aFloat <= 0.002f) {
                for (x in 0 until FIELD_WIDTH) {
                    fieldPixels[rowOff + x] = 0
                }
                continue
            }
            val h0 = wy0[y]
            val h1 = wy1[y]
            for (x in 0 until FIELD_WIDTH) {
                val g0Cell = wx0[x] * h0
                val g1Cell = wx1[x] * h1
                val p0 = g0Cell * g0Cell * (3f - 2f * g0Cell)
                val p1 = g1Cell * g1Cell * (3f - 2f * g1Cell)
                val ratio = p0 / (p0 + p1 + 1e-4f)
                val tMix = ((ratio - bandStart) / bandSpan).coerceIn(0f, 1f)
                val mix = tMix * tMix * (3f - 2f * tMix)
                val invMix = 1f - mix

                val maxP = if (p0 > p1) p0 else p1
                val screenP = p0 + p1 - p0 * p1
                val sepAlpha = maxP * (1f - 0.28f * (4f * mix * invMix))
                val midToFullAlpha = screenP + (1f - screenP) * (0.72f * fullFillWeight)
                val poolAlpha = sepAlpha * sepWeight + midToFullAlpha * (1f - sepWeight)
                if (poolAlpha <= 0.003f) {
                    fieldPixels[rowOff + x] = 0
                    continue
                }
                val aByte = (aFloat * poolAlpha * 255f).roundToInt().coerceIn(0, 255) shl 24
                val r = (mix * r0 + invMix * r1).roundToInt().coerceIn(0, 255)
                val g = (mix * g0 + invMix * g1).roundToInt().coerceIn(0, 255)
                val bCol = (mix * b0 + invMix * b1).roundToInt().coerceIn(0, 255)
                fieldPixels[rowOff + x] = aByte or (r shl 16) or (g shl 8) or bCol
            }
        }

        fluidBuffer.setPixels(fieldPixels, 0, FIELD_WIDTH, 0, 0, FIELD_WIDTH, FIELD_HEIGHT)
    }

    private fun packRgb(r: Float, g: Float, b: Float): Int {
        val ri = r.roundToInt().coerceIn(0, 255)
        val gi = g.roundToInt().coerceIn(0, 255)
        val bi = b.roundToInt().coerceIn(0, 255)
        return 0xFF000000.toInt() or (ri shl 16) or (gi shl 8) or bi
    }

    private companion object {
        const val FIELD_WIDTH = 32
        const val FIELD_HEIGHT = 64
        const val MIN_FRAME_INTERVAL_NANOS = 41_666_667L // ~24 fps
    }
}

/**
 * Reusable zero-allocation native `Paint` + `BitmapShader` holder backed by the cached
 * per-tier organic micro-grain tiles (`Lite` 128px, `Efficient` 256px, `Crystal` 512px).
 * Standard `SRC_OVER` bright+dark balancing lets the moving glow shine directly through with
 * zero `saveLayer` or `OVERLAY` readback.
 */
private class FrostedPaintHolder {
    private val frostPaint = Paint()
    private val shadowPaint = Paint()
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tileMatrix = Matrix()
    private val shadowTileMatrix = Matrix()
    private var currentPreset: FrostedTexturePreset? = null
    private var tileShader: BitmapShader? = null
    private var shadowTileShader: BitmapShader? = null

    private var lastScale: Float = Float.NaN
    private var lastTopBucket: Int = -1
    private var lastFadeBucket: Int = -1
    private var lastMaskHeightBucket: Int = -1
    private var cachedMaskedShader: ComposeShader? = null
    private var cachedVerticalFadeMask: LinearGradient? = null

    private var lastShadowDxBucket: Int = Int.MIN_VALUE
    private var lastShadowDyBucket: Int = Int.MIN_VALUE
    private var lastShadowScale: Float = Float.NaN
    private var lastShadowTopBucket: Int = -1
    private var lastShadowFadeBucket: Int = -1
    private var lastShadowHeightBucket: Int = -1
    private var cachedShadowMaskedShader: ComposeShader? = null

    private var lastGlintWidthBucket: Int = -1
    private var lastGlintHeightBucket: Int = -1
    private var lastGlintTopBucket: Int = -1
    private var lastGlintAlphaBucket: Int = -1
    private var lastGlintTintRgb: Int = 0
    private var cachedGlintShader: RadialGradient? = null

    private var lastSheenHeightBucket: Int = -1
    private var lastSheenAlphaBucket: Int = -1
    private var lastSheenTintRgb: Int = 0
    private var cachedSheenShader: LinearGradient? = null

    private fun ensurePresetAndScale(
        preset: FrostedTexturePreset,
        baseScale: Float,
        grainSize: Float,
    ): Pair<BitmapShader, Boolean> {
        var shader = tileShader
        var scaleChanged = false
        if (currentPreset != preset || shader == null) {
            currentPreset = preset
            frostPaint.isFilterBitmap = preset.useFilterAndDither
            frostPaint.isDither = preset.useFilterAndDither
            shadowPaint.isFilterBitmap = preset.useFilterAndDither
            shadowPaint.isDither = preset.useFilterAndDither
            shader = BitmapShader(
                FrostedGlassTextureCache.bitmapFor(preset),
                Shader.TileMode.REPEAT,
                Shader.TileMode.REPEAT,
            )
            tileShader = shader
            shadowTileShader = if (preset == FrostedTexturePreset.HIGH) {
                BitmapShader(
                    FrostedGlassTextureCache.crystalShadowBitmap(),
                    Shader.TileMode.REPEAT,
                    Shader.TileMode.REPEAT,
                )
            } else {
                null
            }
            cachedMaskedShader = null
            cachedShadowMaskedShader = null
            lastScale = Float.NaN
            lastShadowScale = Float.NaN
            lastShadowDxBucket = Int.MIN_VALUE
            lastShadowDyBucket = Int.MIN_VALUE
            scaleChanged = true
        }
        val clampedGrainSize = grainSize.coerceIn(0.50f, 3.00f)
        val clamped = (baseScale * preset.tileScaleMultiplier * clampedGrainSize).coerceIn(0.35f, 5.5f)
        if (lastScale != clamped) {
            lastScale = clamped
            tileMatrix.setScale(clamped, clamped)
            shader.setLocalMatrix(tileMatrix)
            scaleChanged = true
        }
        return shader to scaleChanged
    }

    private fun computeShadowOffset(
        lightX: Float,
        lightY: Float,
        regionCenterY: Float,
        baseScale: Float,
        grainSize: Float,
        shadowStrength: Float,
        outPair: FloatArray,
    ) {
        var dirX = 0.50f - lightX
        var dirY = regionCenterY - lightY
        val len = hypot(dirX.toDouble(), dirY.toDouble()).toFloat()
        if (len < 0.04f) {
            dirX = 0f
            dirY = 1f
        } else {
            dirX /= len
            dirY /= len
        }
        val sizeFactor = 0.65f + 0.35f * grainSize.coerceIn(0.50f, 3.00f)
        val shiftDist = (0.55f + 1.50f * shadowStrength.coerceIn(0f, 1.5f)) * baseScale * sizeFactor
        outPair[0] = dirX * shiftDist
        outPair[1] = dirY * shiftDist
    }

    private val shadowOffsetScratch = FloatArray(2)

    fun drawUnmasked(
        nativeCanvas: AndroidCanvas,
        width: Float,
        height: Float,
        scale: Float,
        grainSize: Float = 1.0f,
        alpha: Float,
        preset: FrostedTexturePreset = FrostedTexturePreset.EFFICIENT,
        shadowStrength: Float = 0.65f,
        lightX: Float = 0.50f,
        lightY: Float = 0.04f,
        darkModeOverlay: Boolean = true,
    ) {
        val (activeShader, _) = ensurePresetAndScale(preset, scale, grainSize)
        val clampedShadow = shadowStrength.coerceIn(0f, 1.5f)
        val sShader = shadowTileShader
        if (preset == FrostedTexturePreset.HIGH && sShader != null && clampedShadow > 0.01f && alpha > 0.01f) {
            computeShadowOffset(lightX, lightY, 0.50f, scale, grainSize, clampedShadow, shadowOffsetScratch)
            val clampedScale = (scale * preset.tileScaleMultiplier * grainSize.coerceIn(0.50f, 3.00f))
                .coerceIn(0.35f, 5.5f)
            shadowTileMatrix.setScale(clampedScale, clampedScale)
            shadowTileMatrix.postTranslate(shadowOffsetScratch[0], shadowOffsetScratch[1])
            sShader.setLocalMatrix(shadowTileMatrix)
            val shadowAlpha = (alpha * (if (darkModeOverlay) 0.96f else 0.72f) * clampedShadow).coerceIn(0f, 1f)
            shadowPaint.shader = sShader
            shadowPaint.color = 0xFFFFFFFF.toInt()
            shadowPaint.alpha = (shadowAlpha * 255f).roundToInt().coerceIn(0, 255)
            nativeCanvas.drawRect(0f, 0f, width, height, shadowPaint)
        }
        frostPaint.shader = activeShader
        frostPaint.color = 0xFFFFFFFF.toInt()
        frostPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        nativeCanvas.drawRect(0f, 0f, width, height, frostPaint)
    }

    fun drawMasked(
        nativeCanvas: AndroidCanvas,
        width: Float,
        height: Float,
        topY: Float,
        fadeEndY: Float,
        scale: Float,
        grainSize: Float = 1.0f,
        alpha: Float,
        preset: FrostedTexturePreset = FrostedTexturePreset.EFFICIENT,
        shadowStrength: Float = 0.65f,
        lightX: Float = 0.50f,
        lightY: Float = 0.24f,
        darkModeOverlay: Boolean = true,
    ) {
        val (activeShader, scaleChanged) = ensurePresetAndScale(preset, scale, grainSize)
        val clampedTop = topY.coerceIn(0f, height - 1f)
        val clampedFade = fadeEndY.coerceIn(clampedTop + 1f, height)
        val topBucket = (clampedTop / 16f).roundToInt()
        val fadeBucket = (clampedFade / 16f).roundToInt()
        val hBucket = (height / 24f).roundToInt()

        val maskChanged = cachedVerticalFadeMask == null ||
            lastTopBucket != topBucket ||
            lastFadeBucket != fadeBucket ||
            lastMaskHeightBucket != hBucket

        val verticalFadeMask = if (!maskChanged) {
            cachedVerticalFadeMask!!
        } else {
            LinearGradient(
                0f,
                clampedTop,
                0f,
                clampedFade,
                intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.BLACK),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            ).also {
                cachedVerticalFadeMask = it
                lastTopBucket = topBucket
                lastFadeBucket = fadeBucket
                lastMaskHeightBucket = hBucket
            }
        }

        // Crystal cast-shadow pass drawn beneath highlights, offset away from live light position
        val clampedShadow = shadowStrength.coerceIn(0f, 1.5f)
        val sShader = shadowTileShader
        if (preset == FrostedTexturePreset.HIGH && sShader != null && clampedShadow > 0.01f && alpha > 0.01f) {
            val regionCenterY = ((clampedTop / height) + 1f) * 0.5f
            computeShadowOffset(lightX, lightY, regionCenterY, scale, grainSize, clampedShadow, shadowOffsetScratch)
            val dx = shadowOffsetScratch[0]
            val dy = shadowOffsetScratch[1]
            val dxBucket = (dx * 2f).roundToInt()
            val dyBucket = (dy * 2f).roundToInt()
            val clampedScale = (scale * preset.tileScaleMultiplier * grainSize.coerceIn(0.50f, 3.00f))
                .coerceIn(0.35f, 5.5f)

            val shadowShader = if (cachedShadowMaskedShader != null &&
                lastShadowScale == clampedScale &&
                lastShadowDxBucket == dxBucket &&
                lastShadowDyBucket == dyBucket &&
                lastShadowTopBucket == topBucket &&
                lastShadowFadeBucket == fadeBucket &&
                lastShadowHeightBucket == hBucket
            ) {
                cachedShadowMaskedShader!!
            } else {
                shadowTileMatrix.setScale(clampedScale, clampedScale)
                shadowTileMatrix.postTranslate(dxBucket * 0.5f, dyBucket * 0.5f)
                sShader.setLocalMatrix(shadowTileMatrix)
                ComposeShader(sShader, verticalFadeMask, PorterDuff.Mode.DST_IN).also {
                    lastShadowScale = clampedScale
                    lastShadowDxBucket = dxBucket
                    lastShadowDyBucket = dyBucket
                    lastShadowTopBucket = topBucket
                    lastShadowFadeBucket = fadeBucket
                    lastShadowHeightBucket = hBucket
                    cachedShadowMaskedShader = it
                }
            }

            val shadowAlpha = (alpha * (if (darkModeOverlay) 0.96f else 0.72f) * clampedShadow).coerceIn(0f, 1f)
            shadowPaint.shader = shadowShader
            shadowPaint.color = 0xFFFFFFFF.toInt()
            shadowPaint.alpha = (shadowAlpha * 255f).roundToInt().coerceIn(0, 255)
            nativeCanvas.drawRect(0f, clampedTop, width, height, shadowPaint)
        }

        val shader = if (cachedMaskedShader != null && !maskChanged && !scaleChanged) {
            cachedMaskedShader!!
        } else {
            // DST is the organic bright+dark grain tile; SRC smoothly fades it into the moving glow.
            ComposeShader(activeShader, verticalFadeMask, PorterDuff.Mode.DST_IN).also {
                cachedMaskedShader = it
            }
        }

        frostPaint.shader = shader
        frostPaint.color = 0xFFFFFFFF.toInt()
        frostPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        nativeCanvas.drawRect(0f, clampedTop, width, height, frostPaint)
    }

    fun drawAmbientSheen(
        nativeCanvas: AndroidCanvas,
        width: Float,
        height: Float,
        topY: Float,
        tintRgb: Int,
        alpha: Float,
    ) {
        val clampedTop = topY.coerceIn(0f, height - 1f)
        val wBucket = (width / 24f).roundToInt()
        val hBucket = (height / 24f).roundToInt()
        val topBucket = (clampedTop / 16f).roundToInt()
        val alphaInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val alphaBucket = alphaInt / 3
        val rgb = tintRgb and 0x00FFFFFF

        val shader = if (cachedGlintShader != null &&
            lastGlintWidthBucket == wBucket &&
            lastGlintHeightBucket == hBucket &&
            lastGlintTopBucket == topBucket &&
            lastGlintAlphaBucket == alphaBucket &&
            lastGlintTintRgb == rgb
        ) {
            cachedGlintShader!!
        } else {
            val radius = max(width, height - clampedTop) * 0.92f
            val peak = (alphaInt shl 24) or rgb
            val built = RadialGradient(
                width * 0.50f,
                height * 0.92f,
                radius.coerceAtLeast(1f),
                intArrayOf(peak, ((alphaInt / 3) shl 24) or rgb, rgb),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            lastGlintWidthBucket = wBucket
            lastGlintHeightBucket = hBucket
            lastGlintTopBucket = topBucket
            lastGlintAlphaBucket = alphaBucket
            lastGlintTintRgb = rgb
            cachedGlintShader = built
            built
        }

        glintPaint.shader = shader
        glintPaint.alpha = 255
        nativeCanvas.drawRect(0f, clampedTop, width, height, glintPaint)
    }

    fun drawCapsuleSheen(
        nativeCanvas: AndroidCanvas,
        width: Float,
        height: Float,
        tintRgb: Int,
        alpha: Float,
    ) {
        val sheenBottom = height * 0.55f
        val hBucket = (height / 8f).roundToInt()
        val alphaInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val alphaBucket = alphaInt / 2
        val rgb = tintRgb and 0x00FFFFFF

        val shader = if (cachedSheenShader != null &&
            lastSheenHeightBucket == hBucket &&
            lastSheenAlphaBucket == alphaBucket &&
            lastSheenTintRgb == rgb
        ) {
            cachedSheenShader!!
        } else {
            val built = LinearGradient(
                0f,
                0f,
                0f,
                sheenBottom,
                intArrayOf((alphaInt shl 24) or rgb, rgb),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            lastSheenHeightBucket = hBucket
            lastSheenAlphaBucket = alphaBucket
            lastSheenTintRgb = rgb
            cachedSheenShader = built
            built
        }

        glintPaint.shader = shader
        glintPaint.alpha = 255
        nativeCanvas.drawRect(0f, 0f, width, sheenBottom, glintPaint)
    }
}

/**
 * Lazy per-tier seamless, isotropic, band-pass organic glass grain cache:
 * - `LOW` (`Lite`): 128×128 (64 KB), 1-sample uniform noise, no softening, 5×5 local mean.
 * - `EFFICIENT` (`Efficient`): 256×256 (256 KB), 3-sample bell-curve, `[1,2,1]/4` softening, 9×9 mean.
 * - `HIGH` (`Crystal`): 512×512 (1 MB), 4-sample bell-curve, `[1,2,1]/4` softening, 13×13 mean
 *   plus a crisp secondary micro-facet octave for richer optical glass sparkle at zero extra FPS cost.
 */
private object FrostedGlassTextureCache {
    private val cacheLock = Any()
    private val cachedBitmaps = arrayOfNulls<Bitmap>(FrostedTexturePreset.entries.size)
    private var cachedCrystalShadow: Bitmap? = null

    fun bitmapFor(preset: FrostedTexturePreset): Bitmap {
        val ordinal = preset.ordinal
        cachedBitmaps[ordinal]?.takeIf { !it.isRecycled }?.let { return it }
        return synchronized(cacheLock) {
            cachedBitmaps[ordinal]?.takeIf { !it.isRecycled } ?: run {
                if (preset == FrostedTexturePreset.HIGH) {
                    val (lightBmp, shadowBmp) = generateCrystalTiles(preset)
                    cachedBitmaps[ordinal] = lightBmp
                    cachedCrystalShadow = shadowBmp
                    lightBmp
                } else {
                    generateTile(preset).also { cachedBitmaps[ordinal] = it }
                }
            }
        }
    }

    fun crystalShadowBitmap(): Bitmap {
        cachedCrystalShadow?.takeIf { !it.isRecycled }?.let { return it }
        return synchronized(cacheLock) {
            cachedCrystalShadow?.takeIf { !it.isRecycled } ?: run {
                val (lightBmp, shadowBmp) = generateCrystalTiles(FrostedTexturePreset.HIGH)
                cachedBitmaps[FrostedTexturePreset.HIGH.ordinal] = lightBmp
                cachedCrystalShadow = shadowBmp
                shadowBmp
            }
        }
    }

    private fun computeBandPassField(preset: FrostedTexturePreset): Triple<FloatArray, FloatArray, FloatArray?> {
        val tileSize = preset.tileSize
        val meanRadius = preset.meanRadius
        val noiseSamples = preset.noiseSamples
        val total = tileSize * tileSize
        val mask = tileSize - 1
        val bufA = FloatArray(total)
        val bufB = FloatArray(total)

        // Step 1: Zero-mean noise (uniform for Lite, Irwin-Hall bell-curve for Efficient/Crystal)
        var state = 0x9E3779B9.toInt() xor (tileSize * 0x45D9F3B)
        val invSamples = 1f / noiseSamples
        for (i in 0 until total) {
            var sum = 0f
            repeat(noiseSamples) {
                state = state xor (state shl 13)
                state = state xor (state ushr 17)
                state = state xor (state shl 5)
                sum += (state and 0xFFFF) / 65535f
            }
            bufA[i] = sum * invSamples - 0.5f
        }

        // Preserve raw fine noise only for the Crystal dual-octave micro-facet shimmer
        val fineOctave = if (preset.highDetailOctave) bufA.copyOf() else null

        // Step 2: Separable isotropic [0.25, 0.50, 0.25] micro-softening (bufA -> bufB -> bufA)
        repeat(preset.softPasses) {
            for (y in 0 until tileSize) {
                val rowOff = y * tileSize
                for (x in 0 until tileSize) {
                    val xm = (x - 1) and mask
                    val xp = (x + 1) and mask
                    bufB[rowOff + x] = bufA[rowOff + xm] * 0.25f +
                        bufA[rowOff + x] * 0.50f +
                        bufA[rowOff + xp] * 0.25f
                }
            }
            for (y in 0 until tileSize) {
                val rowOff = y * tileSize
                val rowUp = ((y - 1) and mask) * tileSize
                val rowDn = ((y + 1) and mask) * tileSize
                for (x in 0 until tileSize) {
                    bufA[rowOff + x] = bufB[rowUp + x] * 0.25f +
                        bufB[rowOff + x] * 0.50f +
                        bufB[rowDn + x] * 0.25f
                }
            }
        }

        // Step 3: Fast O(N) toroidal separable box local mean (bufA -> bufB -> mean)
        val mean = FloatArray(total)
        val invWin = 1f / (meanRadius * 2 + 1)
        for (y in 0 until tileSize) {
            val rowOff = y * tileSize
            var acc = 0f
            for (k in -meanRadius..meanRadius) {
                acc += bufA[rowOff + (k and mask)]
            }
            bufB[rowOff] = acc * invWin
            for (x in 1 until tileSize) {
                val addIdx = (x + meanRadius) and mask
                val subIdx = (x - meanRadius - 1) and mask
                acc += bufA[rowOff + addIdx] - bufA[rowOff + subIdx]
                bufB[rowOff + x] = acc * invWin
            }
        }
        for (x in 0 until tileSize) {
            var acc = 0f
            for (k in -meanRadius..meanRadius) {
                acc += bufB[((k and mask) * tileSize) + x]
            }
            mean[x] = acc * invWin
            for (y in 1 until tileSize) {
                val addRow = ((y + meanRadius) and mask) * tileSize
                val subRow = ((y - meanRadius - 1) and mask) * tileSize
                acc += bufB[addRow + x] - bufB[subRow + x]
                mean[y * tileSize + x] = acc * invWin
            }
        }

        return Triple(bufA, mean, fineOctave)
    }

    private fun generateTile(preset: FrostedTexturePreset): Bitmap {
        val tileSize = preset.tileSize
        val total = tileSize * tileSize
        val (bufA, mean, fineOctave) = computeBandPassField(preset)

        // Balanced luminous + etched micro-grain (standard SRC_OVER premultiplied on upload)
        val pixels = IntArray(total)
        val detailScale = preset.detailScale
        val lightGain = preset.lightGain
        val lightCap = preset.lightAlphaCap
        val darkGain = preset.darkGain
        val darkCap = preset.darkAlphaCap

        for (i in 0 until total) {
            val baseDetail = (bufA[i] - mean[i]) * detailScale
            val detail = if (fineOctave != null) {
                baseDetail + (fineOctave[i] - bufA[i]) * 0.85f
            } else {
                baseDetail
            }
            if (detail >= 0f) {
                val alpha = (detail * lightGain).coerceIn(0f, lightCap)
                val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
                pixels[i] = (aByte shl 24) or 0x00FFFFFF
            } else {
                val alpha = ((-detail) * darkGain).coerceIn(0f, darkCap)
                val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
                pixels[i] = aByte shl 24
            }
        }

        return Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)
        }
    }

    /**
     * Generates paired Crystal (`512×512`) tiles in a single pass:
     * - Light tile: crisp luminous crystal facets + tiny residual pit depth so `Shadows = 0%` looks clean.
     * - Shadow tile: softly blurred shadow footprint of every raised crystal grain + subtle pit occlusion,
     *   shifted at draw time directly away from the live dominant light position.
     */
    private fun generateCrystalTiles(preset: FrostedTexturePreset): Pair<Bitmap, Bitmap> {
        val tileSize = preset.tileSize
        val mask = tileSize - 1
        val total = tileSize * tileSize
        val (bufA, mean, fineOctave) = computeBandPassField(preset)

        val detailScale = preset.detailScale
        val lightGain = preset.lightGain
        val lightCap = preset.lightAlphaCap
        val lightPixels = IntArray(total)
        val rawPeak = FloatArray(total)

        for (i in 0 until total) {
            val baseDetail = (bufA[i] - mean[i]) * detailScale
            val detail = if (fineOctave != null) {
                baseDetail + (fineOctave[i] - bufA[i]) * 0.85f
            } else {
                baseDetail
            }
            if (baseDetail > 0f) {
                rawPeak[i] = baseDetail
            }
            if (detail >= 0f) {
                val alpha = (detail * lightGain).coerceIn(0f, lightCap)
                val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
                lightPixels[i] = (aByte shl 24) or 0x00FFFFFF
            } else {
                // Keep etched pit barely tinted in highlight tile so Shadows slider fully governs depth
                val alpha = ((-detail) * preset.darkGain * 0.16f).coerceIn(0f, 0.045f)
                val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
                lightPixels[i] = aByte shl 24
            }
        }

        // One separable [0.25, 0.50, 0.25] soften pass on positive grain peaks for feathered cast shadows
        val shadowTmp = FloatArray(total)
        val shadowField = FloatArray(total)
        for (y in 0 until tileSize) {
            val rowOff = y * tileSize
            for (x in 0 until tileSize) {
                val xm = (x - 1) and mask
                val xp = (x + 1) and mask
                shadowTmp[rowOff + x] = rawPeak[rowOff + xm] * 0.25f +
                    rawPeak[rowOff + x] * 0.50f +
                    rawPeak[rowOff + xp] * 0.25f
            }
        }
        for (y in 0 until tileSize) {
            val rowOff = y * tileSize
            val rowUp = ((y - 1) and mask) * tileSize
            val rowDn = ((y + 1) and mask) * tileSize
            for (x in 0 until tileSize) {
                shadowField[rowOff + x] = shadowTmp[rowUp + x] * 0.25f +
                    shadowTmp[rowOff + x] * 0.50f +
                    shadowTmp[rowDn + x] * 0.25f
            }
        }

        val shadowPixels = IntArray(total)
        for (i in 0 until total) {
            val baseDetail = (bufA[i] - mean[i]) * detailScale
            val pit = if (baseDetail < 0f) (-baseDetail) * 0.45f else 0f
            val density = shadowField[i] * 1.15f + pit
            val alpha = (density * 0.56f).coerceIn(0f, 0.36f)
            val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
            shadowPixels[i] = aByte shl 24
        }

        val lightBmp = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888).apply {
            setPixels(lightPixels, 0, tileSize, 0, 0, tileSize, tileSize)
        }
        val shadowBmp = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888).apply {
            setPixels(shadowPixels, 0, tileSize, 0, 0, tileSize, tileSize)
        }
        return lightBmp to shadowBmp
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
    return pairs[(seed.hashCode() and Int.MAX_VALUE) % pairs.size]
}
