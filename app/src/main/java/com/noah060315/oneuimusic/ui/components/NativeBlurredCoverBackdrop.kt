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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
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
 *   pre-baked `256×256` seamless organic satin-etched frosted-glass texture masked in one pass via
 *   `ComposeShader(DST_IN)` — zero offscreen `saveLayer` copies for smooth Galaxy A52+ performance.
 * - When `useSamsungBlur = false` (Home spotlight cards inside `HorizontalPager`), keeps the fast
 *   pure-Compose `AsyncImage` + `RenderEffect` blur path sharing the same pre-baked organic texture.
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
                    fluidSpeed = blurConfig.fluidSpeed,
                    fluidReach = blurConfig.fluidReach,
                    clampedFluid = clampedFluid,
                    darkModeOverlay = darkModeOverlay,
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
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = FrostedGlassTextureCache.unmaskedBrush,
                    alpha = ((if (darkModeOverlay) 0.92f else 0.70f) * frostedTextureStrength).coerceIn(0f, 1f),
                )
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
    fluidSpeed: Float,
    fluidReach: Float,
    clampedFluid: Float,
    darkModeOverlay: Boolean,
    modifier: Modifier = Modifier,
) {
    val densityScale = (LocalDensity.current.density * 0.42f).coerceIn(0.65f, 1.85f)
    val animateGlint = glassGlint > 0.01f && clampedFluid > 0.01f
    val glintPhase = if (animateGlint) {
        val infiniteTransition = rememberInfiniteTransition(label = "glassGlint")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "glintPhase",
        )
        phase
    } else {
        0f
    }

    val reach = fluidReach.coerceIn(0.20f, 1f)
    val maskStart = (1f - reach - 0.14f).coerceIn(0f, 0.85f)
    val maskFull = (1f - reach * 0.62f).coerceIn(maskStart + 0.05f, 1f)
    val applyMask = clampedFluid > 0.01f

    val brushHolder = remember { FrostedBrushHolder() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val hRounded = h.roundToInt()
        val activeBrush = brushHolder.getOrBuild(
            scale = densityScale,
            applyVerticalMask = applyMask && hRounded > 1,
            heightPx = hRounded,
            maskStart = maskStart,
            maskFull = maskFull,
        )

        if (effectiveGrain > 0.01f) {
            drawRect(
                brush = activeBrush,
                alpha = ((if (darkModeOverlay) 0.96f else 0.70f) * effectiveGrain).coerceIn(0f, 1f),
            )
        }
        if (animateGlint) {
            val glintX = w * (0.50f + 0.25f * sin(glintPhase * fluidSpeed.coerceAtLeast(0.15f) + 0.8f))
            val glintAlpha = (0.20f * glassGlint * clampedFluid).coerceIn(0f, 0.30f)
            clipRect(left = 0f, top = h * maskStart, right = w, bottom = h) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = glintAlpha),
                            Color.Transparent,
                        ),
                        start = Offset(glintX - w * 0.35f, h * 0.32f),
                        end = Offset(glintX + w * 0.35f, h * 0.96f),
                    ),
                )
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

private class FrostedBrushHolder {
    private var lastScale: Float = Float.NaN
    private var lastApplyMask: Boolean = false
    private var lastHeightPx: Int = -1
    private var lastMaskStart: Float = Float.NaN
    private var lastMaskFull: Float = Float.NaN
    private var cachedBrush: ShaderBrush? = null

    fun getOrBuild(
        scale: Float,
        applyVerticalMask: Boolean,
        heightPx: Int,
        maskStart: Float,
        maskFull: Float,
    ): ShaderBrush {
        val current = cachedBrush
        if (current != null &&
            lastScale == scale &&
            lastApplyMask == applyVerticalMask &&
            lastHeightPx == heightPx &&
            lastMaskStart == maskStart &&
            lastMaskFull == maskFull
        ) {
            return current
        }
        val built = FrostedGlassTextureCache.buildBrush(
            scale = scale,
            applyVerticalMask = applyVerticalMask,
            heightPx = heightPx.toFloat(),
            maskStart = maskStart,
            maskFull = maskFull,
        )
        lastScale = scale
        lastApplyMask = applyVerticalMask
        lastHeightPx = heightPx
        lastMaskStart = maskStart
        lastMaskFull = maskFull
        cachedBrush = built
        return built
    }
}

private object FrostedGlassTextureCache {
    private const val TILE_SIZE = 256

    private val frostBitmap: Bitmap by lazy {
        val cloud16 = makePeriodicGrid(16, 0x13579BDF)
        val cloud32 = makePeriodicGrid(32, 0x2468ACE1)
        val rawNoise = FloatArray(TILE_SIZE * TILE_SIZE)
        var state = 0x9E3779B9.toInt()
        for (i in rawNoise.indices) {
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            rawNoise[i] = (state and 0xFF) / 255f
        }

        val pixels = IntArray(TILE_SIZE * TILE_SIZE)
        for (y in 0 until TILE_SIZE) {
            val fy = y.toFloat() / TILE_SIZE
            val ym = (y - 1 + TILE_SIZE) % TILE_SIZE
            val yp = (y + 1) % TILE_SIZE
            val rowOff = y * TILE_SIZE
            val rowUp = ym * TILE_SIZE
            val rowDn = yp * TILE_SIZE

            for (x in 0 until TILE_SIZE) {
                val fx = x.toFloat() / TILE_SIZE
                val xm = (x - 1 + TILE_SIZE) % TILE_SIZE
                val xp = (x + 1) % TILE_SIZE

                // Smooth organic periodic frost clouds
                val cloud = 0.62f * samplePeriodic(cloud16, 16, fx, fy) +
                    0.38f * samplePeriodic(cloud32, 32, fx + 0.19f, fy + 0.37f)

                // Subtle horizontal satin anisotropy + 3x3 high-pass blue-noise crystalline grain
                val cur = rawNoise[rowOff + x]
                val right = rawNoise[rowOff + xp]
                val aniso = 0.78f * cur + 0.22f * right
                val neighbors = (
                    rawNoise[rowUp + x] + rawNoise[rowDn + x] +
                        rawNoise[rowOff + xm] + rawNoise[rowOff + xp]
                    ) * 0.25f
                val highPass = (aniso - neighbors).coerceIn(-0.6f, 0.6f)

                // Translucent satin frost haze + delicate crystalline silica highlights (no dark pebble crevices)
                val baseSatin = 0.018f + cloud * 0.044f
                val grainDelta = highPass * 0.075f
                val sparkle = if (cur > 0.90f && highPass > 0.18f) (cur - 0.90f) * 0.95f else 0f
                val alphaFloat = (baseSatin + grainDelta + sparkle).coerceIn(0f, 0.20f)
                val alpha = (alphaFloat * 255f).roundToInt().coerceIn(0, 255)
                pixels[rowOff + x] = (alpha shl 24) or 0x00FFFFFF
            }
        }

        Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
        }
    }

    val unmaskedBrush: ShaderBrush by lazy {
        buildBrush(scale = 1.0f, applyVerticalMask = false, heightPx = 0f, maskStart = 0f, maskFull = 0f)
    }

    fun buildBrush(
        scale: Float,
        applyVerticalMask: Boolean,
        heightPx: Float,
        maskStart: Float,
        maskFull: Float,
    ): ShaderBrush {
        val tileShader = BitmapShader(
            frostBitmap,
            Shader.TileMode.REPEAT,
            Shader.TileMode.REPEAT,
        )
        val matrix = Matrix()
        val s = scale.coerceIn(0.5f, 2.5f)
        matrix.setScale(s, s)
        tileShader.setLocalMatrix(matrix)

        if (!applyVerticalMask || heightPx <= 1f) {
            return ShaderBrush(tileShader)
        }

        val maskShader = LinearGradient(
            0f,
            0f,
            0f,
            heightPx,
            intArrayOf(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
                AndroidColor.BLACK,
                AndroidColor.BLACK,
            ),
            floatArrayOf(0f, maskStart, maskFull, 1f),
            Shader.TileMode.CLAMP,
        )
        return ShaderBrush(ComposeShader(tileShader, maskShader, PorterDuff.Mode.DST_IN))
    }

    private fun makePeriodicGrid(dim: Int, seed: Int): FloatArray {
        val out = FloatArray(dim * dim)
        var state = seed
        for (i in out.indices) {
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            out[i] = (state and 0xFFFF) / 65535f
        }
        return out
    }

    private fun samplePeriodic(grid: FloatArray, dim: Int, fx: Float, fy: Float): Float {
        val wx = (fx % 1f + 1f) % 1f
        val wy = (fy % 1f + 1f) % 1f
        val gx = wx * dim
        val gy = wy * dim
        val x0 = gx.toInt() % dim
        val y0 = gy.toInt() % dim
        val x1 = (x0 + 1) % dim
        val y1 = (y0 + 1) % dim
        val tx = gx - gx.toInt()
        val ty = gy - gy.toInt()
        val ux = tx * tx * (3f - 2f * tx)
        val uy = ty * ty * (3f - 2f * ty)
        val a = grid[y0 * dim + x0]
        val b = grid[y0 * dim + x1]
        val c = grid[y1 * dim + x0]
        val d = grid[y1 * dim + x1]
        val ab = a + (b - a) * ux
        val cd = c + (d - c) * ux
        return ab + (cd - ab) * uy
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
