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
import android.graphics.PorterDuffXfermode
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

val LocalSamsungBlurConfig = staticCompositionLocalOf { SamsungBlurConfig() }
val LocalSamsungBlurStatusCallback = staticCompositionLocalOf<(SamsungBlurStatus) -> Unit> { {} }

/**
 * Hardware-accelerated album cover blur backdrop.
 *
 * - When `useSamsungBlur = true` (Now Playing, Mini Player, and Settings Live Preview), uses the
 *   balanced Samsung `SemBlurInfo` pipeline (`AndroidView` with a pre-allocated `96×192` fluid orb
 *   buffer throttled to ~24 fps + `RenderEffect` fallback on non-Samsung devices) and a single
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
                        fluidBottomProgress = clampedFluid,
                        tintColorInt = tintColorInt,
                        cornerRadiusPx = cornerRadiusPx,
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

            if (showFrostedTexture && (effectiveGrain > 0.01f || blurConfig.glassGlint > 0.01f)) {
                FrostedGlassOverlay(
                    effectiveGrain = effectiveGrain,
                    glassGlint = blurConfig.glassGlint.coerceIn(0f, 1f),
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
                        alpha = alphaFloat,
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

@Composable
private fun FrostedGlassOverlay(
    effectiveGrain: Float,
    glassGlint: Float,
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
                        alpha = baseAlpha,
                    )
                }
                if (glassGlint > 0.01f) {
                    val sheenAlpha = (0.085f * glassGlint * clampedFluid).coerceIn(0f, 0.14f)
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
                        alpha = baseAlpha,
                    )
                }
                if (glassGlint > 0.01f) {
                    val sheenAlpha = (0.06f * glassGlint).coerceIn(0f, 0.09f)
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
        fluidBottomProgress: Float,
        tintColorInt: Int,
        cornerRadiusPx: Float,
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
            fluidBottomProgress = fluidBottomProgress,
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
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val matrix = Matrix()
    private val dstRect = RectF()

    // Tiny pre-allocated offscreen buffer (72 KB) avoids full-screen saveLayer + DST_IN fillrate
    private val fluidBuffer: Bitmap = Bitmap.createBitmap(
        FLUID_BUFFER_WIDTH,
        FLUID_BUFFER_HEIGHT,
        Bitmap.Config.ARGB_8888,
    )
    private val fluidCanvas = AndroidCanvas(fluidBuffer)
    private val fluidBlitPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private var coverBitmap: Bitmap? = null
    private var seedFirst: Int = 0xFF1F1230.toInt()
    private var seedSecond: Int = 0xFF0A0A0F.toInt()
    private var color1: Int = 0xFF43A4B6.toInt()
    private var color2: Int = 0xFF4A6472.toInt()
    private var color3: Int = 0xFFE3A176.toInt()
    private var coverArtAlpha: Float = 0.78f
    private var fluidIntensity: Float = 0.88f
    private var fluidReach: Float = 0.62f
    private var fluidSpeed: Float = 1.0f
    private var fluidBottomProgress: Float = 0f

    private var phase: Float = 0f
    private var lastFrameNanos: Long = 0L
    private var lastDrawNanos: Long = 0L
    private var isAnimating: Boolean = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isAnimating) return
            if (lastFrameNanos != 0L) {
                val dtSec = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.1f)
                phase = (phase + dtSec * ((2.0 * PI).toFloat() / 28f) * fluidSpeed) % (2.0 * PI).toFloat()
            }
            lastFrameNanos = frameTimeNanos

            if (lastDrawNanos == 0L || frameTimeNanos - lastDrawNanos >= MIN_FRAME_INTERVAL_NANOS) {
                lastDrawNanos = frameTimeNanos
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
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
        fluidBottomProgress: Float,
    ) {
        this.coverBitmap = bitmap
        this.seedFirst = seedFirst
        this.seedSecond = seedSecond
        this.color1 = palette.primary.toArgb()
        this.color2 = palette.secondary.toArgb()
        this.color3 = palette.highlight.toArgb()
        this.coverArtAlpha = coverArtAlpha.coerceIn(0f, 1f)
        this.fluidIntensity = fluidIntensity.coerceIn(0f, 1f)
        this.fluidReach = fluidReach.coerceIn(0.20f, 1f)
        this.fluidSpeed = fluidSpeed.coerceIn(0f, 3f)
        this.fluidBottomProgress = fluidBottomProgress.coerceIn(0f, 1f)

        syncAnimationState()
        invalidate()
    }

    private fun syncAnimationState() {
        val shouldAnimate = isAttachedToWindow &&
            fluidBottomProgress > 0.01f &&
            fluidIntensity > 0.01f &&
            fluidSpeed > 0.01f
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

        basePaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(seedFirst, seedSecond, 0xFF060609.toInt()),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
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

        val strength = fluidBottomProgress * fluidIntensity
        if (strength > 0.01f) {
            val bw = FLUID_BUFFER_WIDTH.toFloat()
            val bh = FLUID_BUFFER_HEIGHT.toFloat()
            val maxDim = max(bw, bh)
            val yAnchorBase = 1f - fluidReach * 0.50f
            val centerX = bw * 0.50f
            val centerY = bh * yAnchorBase
            val orbitRx = bw * 0.28f
            val orbitRy = bh * 0.14f

            fluidBuffer.eraseColor(AndroidColor.TRANSPARENT)

            // Smoothly rotating 3-orb constellation with cycling color prominence (color switching)
            val angle1 = phase
            val angle2 = phase + (2.0 * PI / 3.0).toFloat()
            val angle3 = phase + (4.0 * PI / 3.0).toFloat()

            val w1 = 0.62f + 0.36f * (0.5f + 0.5f * sin(phase * 1.15f))
            val w2 = 0.62f + 0.36f * (0.5f + 0.5f * sin(phase * 1.15f + 2.094f))
            val w3 = 0.62f + 0.36f * (0.5f + 0.5f * sin(phase * 1.15f + 4.188f))

            val p1x = centerX + orbitRx * cos(angle1) + bw * 0.05f * sin(phase * 2f)
            val p1y = centerY + orbitRy * sin(angle1)
            drawOrb(fluidCanvas, p1x, p1y, maxDim * 0.52f, color1, strength * w1)

            val p2x = centerX + orbitRx * cos(angle2) - bw * 0.05f * cos(phase * 2f)
            val p2y = centerY + orbitRy * sin(angle2)
            drawOrb(fluidCanvas, p2x, p2y, maxDim * 0.50f, color2, strength * w2)

            val p3x = centerX + orbitRx * cos(angle3)
            val p3y = centerY + orbitRy * sin(angle3) + bh * 0.04f * cos(phase * 2f)
            drawOrb(fluidCanvas, p3x, p3y, maxDim * 0.48f, color3, strength * w3)

            val maskStart = (1f - fluidReach - 0.18f).coerceIn(0f, 0.82f)
            val maskFull = (1f - fluidReach * 0.52f).coerceIn(maskStart + 0.06f, 1f)
            maskPaint.shader = LinearGradient(
                0f,
                0f,
                0f,
                bh,
                intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT, AndroidColor.BLACK, AndroidColor.BLACK),
                floatArrayOf(0f, maskStart, maskFull, 1f),
                Shader.TileMode.CLAMP,
            )
            fluidCanvas.drawRect(0f, 0f, bw, bh, maskPaint)

            dstRect.set(0f, 0f, w, h)
            canvas.drawBitmap(fluidBuffer, null, dstRect, fluidBlitPaint)
        }
    }

    private fun drawOrb(canvas: AndroidCanvas, cx: Float, cy: Float, radius: Float, rgbColor: Int, alpha: Float) {
        val core = withAlpha(rgbColor, alpha.coerceIn(0f, 1f))
        val mid = withAlpha(rgbColor, (alpha * 0.48f).coerceIn(0f, 1f))
        val edge = rgbColor and 0x00FFFFFF
        orbPaint.shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(core, mid, edge),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, orbPaint)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    private companion object {
        const val FLUID_BUFFER_WIDTH = 96
        const val FLUID_BUFFER_HEIGHT = 192
        const val MIN_FRAME_INTERVAL_NANOS = 41_666_667L // ~24 fps
    }
}

/**
 * Reusable zero-allocation native `Paint` + `BitmapShader` holder backed by the single shared
 * `256×256 ARGB_8888` organic micro-grain tile. Standard `SRC_OVER` bright+dark balancing
 * lets the moving glow shine directly through with zero `saveLayer` or `OVERLAY` readback.
 */
private class FrostedPaintHolder {
    private val frostPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tileMatrix = Matrix()
    private val tileShader = BitmapShader(
        FrostedGlassTextureCache.frostBitmap,
        Shader.TileMode.REPEAT,
        Shader.TileMode.REPEAT,
    )

    private var lastScale: Float = Float.NaN
    private var lastTopBucket: Int = -1
    private var lastFadeBucket: Int = -1
    private var lastMaskHeightBucket: Int = -1
    private var cachedMaskedShader: ComposeShader? = null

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

    private fun ensureTileScale(scale: Float) {
        val clamped = scale.coerceIn(0.75f, 1.5f)
        if (lastScale != clamped) {
            lastScale = clamped
            tileMatrix.setScale(clamped, clamped)
            tileShader.setLocalMatrix(tileMatrix)
        }
    }

    fun drawUnmasked(
        nativeCanvas: AndroidCanvas,
        width: Float,
        height: Float,
        scale: Float,
        alpha: Float,
    ) {
        ensureTileScale(scale)
        frostPaint.shader = tileShader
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
        alpha: Float,
    ) {
        ensureTileScale(scale)
        val clampedTop = topY.coerceIn(0f, height - 1f)
        val clampedFade = fadeEndY.coerceIn(clampedTop + 1f, height)
        val topBucket = (clampedTop / 16f).roundToInt()
        val fadeBucket = (clampedFade / 16f).roundToInt()
        val hBucket = (height / 24f).roundToInt()

        val shader = if (cachedMaskedShader != null &&
            lastTopBucket == topBucket &&
            lastFadeBucket == fadeBucket &&
            lastMaskHeightBucket == hBucket
        ) {
            cachedMaskedShader!!
        } else {
            // DST is the organic bright+dark grain tile; SRC smoothly fades it into the moving glow.
            val verticalFadeMask = LinearGradient(
                0f,
                clampedTop,
                0f,
                clampedFade,
                intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.BLACK),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            val built = ComposeShader(tileShader, verticalFadeMask, PorterDuff.Mode.DST_IN)
            lastTopBucket = topBucket
            lastFadeBucket = fadeBucket
            lastMaskHeightBucket = hBucket
            cachedMaskedShader = built
            built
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
 * Single shared `256×256 ARGB_8888` (256 KB) seamless, isotropic, band-pass organic glass grain.
 *
 * Unlike repeating cloud blobs or directional brushed noise, this generator:
 * 1. Draws zero-mean bell-curve (Irwin-Hall 3-sample) noise for organic film/mineral density.
 * 2. Applies an isotropic separable `[1, 2, 1]/4` micro-softening pass so grains read as rounded
 *    sandblasted glass facets instead of harsh square static.
 * 3. Subtracts an `O(N)` toroidal separable `9×9` local mean so low-frequency blotches and
 *    tiling seams are mathematically eliminated.
 * 4. Maps positive residuals to faint luminous white crystals and negative residuals to faint
 *    etched dark micro-pits so the moving glow shines vibrantly right through real surface depth.
 */
private object FrostedGlassTextureCache {
    private const val TILE_SIZE = 256
    private const val MEAN_RADIUS = 4 // 9x9 toroidal box mean

    val frostBitmap: Bitmap by lazy {
        val total = TILE_SIZE * TILE_SIZE
        val mask = TILE_SIZE - 1
        val bufA = FloatArray(total)
        val bufB = FloatArray(total)

        // Step 1: Zero-mean organic bell-curve noise (3 independent uniform samples)
        var state = 0x9E3779B9.toInt()
        for (i in 0 until total) {
            var sum = 0f
            repeat(3) {
                state = state xor (state shl 13)
                state = state xor (state ushr 17)
                state = state xor (state shl 5)
                sum += (state and 0xFFFF) / 65535f
            }
            bufA[i] = sum / 3f - 0.5f
        }

        // Step 2: Separable isotropic [0.25, 0.50, 0.25] micro-softening (bufA -> bufB -> bufA)
        for (y in 0 until TILE_SIZE) {
            val rowOff = y * TILE_SIZE
            for (x in 0 until TILE_SIZE) {
                val xm = (x - 1) and mask
                val xp = (x + 1) and mask
                bufB[rowOff + x] = bufA[rowOff + xm] * 0.25f +
                    bufA[rowOff + x] * 0.50f +
                    bufA[rowOff + xp] * 0.25f
            }
        }
        for (y in 0 until TILE_SIZE) {
            val rowOff = y * TILE_SIZE
            val rowUp = ((y - 1) and mask) * TILE_SIZE
            val rowDn = ((y + 1) and mask) * TILE_SIZE
            for (x in 0 until TILE_SIZE) {
                bufA[rowOff + x] = bufB[rowUp + x] * 0.25f +
                    bufB[rowOff + x] * 0.50f +
                    bufB[rowDn + x] * 0.25f
            }
        }

        // Step 3: Fast O(N) toroidal separable 9x9 local mean (bufA -> bufB -> mean)
        val mean = FloatArray(total)
        val invWin = 1f / (MEAN_RADIUS * 2 + 1)
        for (y in 0 until TILE_SIZE) {
            val rowOff = y * TILE_SIZE
            var acc = 0f
            for (k in -MEAN_RADIUS..MEAN_RADIUS) {
                acc += bufA[rowOff + (k and mask)]
            }
            bufB[rowOff] = acc * invWin
            for (x in 1 until TILE_SIZE) {
                val addIdx = (x + MEAN_RADIUS) and mask
                val subIdx = (x - MEAN_RADIUS - 1) and mask
                acc += bufA[rowOff + addIdx] - bufA[rowOff + subIdx]
                bufB[rowOff + x] = acc * invWin
            }
        }
        for (x in 0 until TILE_SIZE) {
            var acc = 0f
            for (k in -MEAN_RADIUS..MEAN_RADIUS) {
                acc += bufB[((k and mask) * TILE_SIZE) + x]
            }
            mean[x] = acc * invWin
            for (y in 1 until TILE_SIZE) {
                val addRow = ((y + MEAN_RADIUS) and mask) * TILE_SIZE
                val subRow = ((y - MEAN_RADIUS - 1) and mask) * TILE_SIZE
                acc += bufB[addRow + x] - bufB[subRow + x]
                mean[y * TILE_SIZE + x] = acc * invWin
            }
        }

        // Step 4: Balanced luminous + etched micro-grain (standard SRC_OVER premultiplied on upload)
        val pixels = IntArray(total)
        for (i in 0 until total) {
            val detail = (bufA[i] - mean[i]) * 2.4f
            if (detail >= 0f) {
                val alpha = (detail * 0.44f).coerceIn(0f, 0.22f)
                val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
                pixels[i] = (aByte shl 24) or 0x00FFFFFF
            } else {
                val alpha = ((-detail) * 0.34f).coerceIn(0f, 0.16f)
                val aByte = (alpha * 255f).roundToInt().coerceIn(0, 255)
                pixels[i] = aByte shl 24
            }
        }

        Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
        }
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
