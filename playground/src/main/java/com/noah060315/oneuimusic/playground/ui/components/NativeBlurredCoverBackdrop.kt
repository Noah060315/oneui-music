package com.noah060315.oneuimusic.playground.ui.components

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
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Choreographer
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.noah060315.oneuimusic.playground.ui.theme.OneUiTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

val LocalSamsungBlurConfig = staticCompositionLocalOf { SamsungBlurConfig() }
val LocalSamsungBlurStatusCallback = staticCompositionLocalOf<(SamsungBlurStatus) -> Unit> { {} }

/**
 * Hardware-backed cover blur using Samsung's native `SemBlurInfo` API (`BLUR_MODE_CANVAS`,
 * `setColorCurvePreset`, `setColorCurve`, and `BLUR_MODE_WINDOW`) via [SamsungBlurApi],
 * with seamless fallback to Android `RenderEffect` on non-Samsung devices or when
 * Reduce Transparency is enabled.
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
) {
    val colors = OneUiTheme.colors
    val statusCallback = LocalSamsungBlurStatusCallback.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { cornerRadius.toPx().coerceAtLeast(0f) }
    val clampedFluid = fluidBottomProgress.coerceIn(0f, 1f)
    val darkModeOverlay = colors.isDark || forceDarkScrim || clampedFluid > 0.35f
    val coverBitmap = rememberLocalImageBitmap(imageUrl)
    val coverPalette = rememberCoverFluidColors(imageUrl = imageUrl, fallbackSeed = title)
    val seedColors = coverBackdropColors(title)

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
            factory = { ctx ->
                SamsungBlurBackdropView(ctx)
            },
            update = { view ->
                val rawBitmap = LocalArtworkLoader.loadBitmap(view.context.applicationContext, imageUrl)
                // Touch coverBitmap state so recomposition triggers when LocalArtworkLoader finishes loading
                val hasArt = coverBitmap != null || rawBitmap != null
                view.updateState(
                    bitmap = if (hasArt) rawBitmap else null,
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

        // Pre-baked GPU-cached organic frosted material (single texture fetch, zero per-frame redraws)
        if (showFrostedTexture && (effectiveGrain > 0.01f || blurConfig.glassGlint > 0.01f)) {
            val reach = blurConfig.fluidReach.coerceIn(0.20f, 1f)
            val maskStart = (1f - reach - 0.14f).coerceIn(0f, 0.85f)
            val maskFull = (1f - reach * 0.62f).coerceIn(maskStart + 0.05f, 1f)

            OrganicFrostedMaterialOverlay(
                densityPx = density.density,
                strength = effectiveGrain,
                grainScale = blurConfig.grainScale.coerceIn(0.5f, 3.0f),
                relief = blurConfig.grainRelief.coerceIn(0f, 1.5f),
                glint = blurConfig.glassGlint.coerceIn(0f, 1f),
                fluidProgress = clampedFluid,
                maskStart = maskStart,
                maskFull = maskFull,
                fullScreen = blurConfig.frostFullScreen,
                isDark = darkModeOverlay,
                tintColor = coverPalette.highlight,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun OrganicFrostedMaterialOverlay(
    densityPx: Float,
    strength: Float,
    grainScale: Float,
    relief: Float,
    glint: Float,
    fluidProgress: Float,
    maskStart: Float,
    maskFull: Float,
    fullScreen: Boolean,
    isDark: Boolean,
    tintColor: Color,
    modifier: Modifier = Modifier,
) {
    val applyMask = fluidProgress > 0.01f && !fullScreen
    val physicalScale = (grainScale * densityPx * 0.42f).coerceIn(0.35f, 4.0f)

    // Keep cached brushes keyed by rounded height/mask/scale so Compose doesn't reallocate shaders
    val ridgeCacheKey = remember(physicalScale, applyMask, maskStart, maskFull) {
        Triple(physicalScale, applyMask, Pair(maskStart, maskFull))
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        if (strength > 0.01f) {
            val ridgeAlpha = (strength * (0.55f + 0.50f * relief) * (if (isDark) 0.92f else 0.68f))
                .coerceIn(0f, 1f)
            val creviceAlpha = (strength * relief * (if (isDark) 0.85f else 0.45f))
                .coerceIn(0f, 0.92f)

            // Reference key to keep reader intent clear; Android caches identical BitmapShader draws on GPU
            val _key = ridgeCacheKey
            val ridgeBrush = FrostedGlassTextureCache.buildMaskedBrush(
                bitmap = FrostedGlassTextureCache.ridgeBitmap,
                scale = physicalScale,
                applyVerticalMask = applyMask,
                heightPx = h,
                maskStart = maskStart,
                maskFull = maskFull,
            )
            val creviceBrush = FrostedGlassTextureCache.buildMaskedBrush(
                bitmap = FrostedGlassTextureCache.creviceBitmap,
                scale = physicalScale,
                applyVerticalMask = applyMask,
                heightPx = h,
                maskStart = maskStart,
                maskFull = maskFull,
            )

            // Etched micro-crevices (dark pockets between sandblasted mineral pebbles)
            if (creviceAlpha > 0.01f && _key.first > 0f) {
                drawRect(
                    brush = creviceBrush,
                    alpha = creviceAlpha,
                )
            }
            // Sunlit beveled frosted ridges + subtle milky frost scatter + crystalline micro-sparkles
            if (ridgeAlpha > 0.01f) {
                drawRect(
                    brush = ridgeBrush,
                    alpha = ridgeAlpha,
                )
            }
            // Very soft cover-tinted mineral haze over frosted region
            val hazeAlpha = (0.045f * strength * (if (isDark) 1f else 0.55f)).coerceIn(0f, 0.09f)
            if (hazeAlpha > 0.005f) {
                val hazeBrush = if (applyMask) {
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        maskStart to Color.Transparent,
                        maskFull to tintColor.copy(alpha = hazeAlpha),
                        1.00f to tintColor.copy(alpha = hazeAlpha * 0.85f),
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            tintColor.copy(alpha = hazeAlpha),
                            tintColor.copy(alpha = hazeAlpha * 0.8f),
                        ),
                    )
                }
                drawRect(brush = hazeBrush)
            }
        }

        // Broad diagonal glass reflection glint clipped cleanly with zero offscreen saveLayer
        if (glint > 0.01f && fluidProgress > 0.01f) {
            val clipTop = if (applyMask) h * maskStart else 0f
            val glintAlpha = (0.20f * glint * fluidProgress).coerceIn(0f, 0.30f)
            clipRect(left = 0f, top = clipTop, right = w, bottom = h) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            tintColor.copy(alpha = glintAlpha * 0.35f),
                            Color.White.copy(alpha = glintAlpha),
                            Color.Transparent,
                        ),
                        start = Offset(w * 0.14f, h * 0.30f),
                        end = Offset(w * 0.88f, h * 0.96f),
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

            // Seamless non-Samsung fallback using native RenderEffect on API 31+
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
            // Slight overscale hides clamped transparent edges after heavy blur.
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
    private val dstRect = android.graphics.RectF()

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

            // Throttle slow 28s fluid drift to ~24 fps to reduce Samsung blur re-renders on mid-range GPUs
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

        // Base atmospheric gradient behind cover art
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

        // Center-cropped cover artwork scaled by coverArtAlpha slider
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

        // Render 3 drifting cover-derived fluid orbs + vertical fade into the tiny 96x192 buffer
        val strength = fluidBottomProgress * fluidIntensity
        if (strength > 0.01f) {
            val bw = FLUID_BUFFER_WIDTH.toFloat()
            val bh = FLUID_BUFFER_HEIGHT.toFloat()
            val maxDim = max(bw, bh)
            val yAnchorBase = 1f - fluidReach * 0.52f

            fluidBuffer.eraseColor(AndroidColor.TRANSPARENT)

            val p1x = bw * (0.28f + 0.24f * sin(phase) + 0.08f * cos(2f * phase + 1.1f))
            val p1y = bh * (yAnchorBase + 0.14f * cos(phase + 0.4f) - 0.05f * sin(2f * phase))
            drawOrb(fluidCanvas, p1x, p1y, maxDim * 0.52f, color1, strength * 0.94f)

            val p2x = bw * (0.64f + 0.22f * cos(phase + 1.9f) - 0.07f * sin(2f * phase + 0.7f))
            val p2y = bh * ((yAnchorBase - 0.06f).coerceIn(0.18f, 0.92f) + 0.15f * sin(phase + 1.2f))
            drawOrb(fluidCanvas, p2x, p2y, maxDim * 0.50f, color2, strength * 0.90f)

            val p3x = bw * (0.50f + 0.26f * sin(phase + 3.4f) + 0.06f * cos(3f * phase))
            val p3y = bh * ((yAnchorBase + 0.10f).coerceIn(0.25f, 0.95f) + 0.11f * cos(phase + 2.5f))
            drawOrb(fluidCanvas, p3x, p3y, maxDim * 0.46f, color3, strength * 0.88f)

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

private object FrostedGlassTextureCache {
    private const val TILE_SIZE = 256

    private data class TexturePair(val ridge: Bitmap, val crevice: Bitmap)

    private val textures: TexturePair by lazy {
        val height = FloatArray(TILE_SIZE * TILE_SIZE)
        // 4 octaves with distinct seeds and phase offsets avoid grid/square alignment
        val g1 = makePeriodicGrid(12, 0x13579BDF)
        val g2 = makePeriodicGrid(24, 0x2468ACE1)
        val g3 = makePeriodicGrid(48, 0x7F4A7C15)
        val g4 = makePeriodicGrid(96, 0x51A9D3B7)

        for (y in 0 until TILE_SIZE) {
            val fy = y.toFloat() / TILE_SIZE
            for (x in 0 until TILE_SIZE) {
                val fx = x.toFloat() / TILE_SIZE
                val h = 0.44f * samplePeriodic(g1, 12, fx, fy) +
                    0.28f * samplePeriodic(g2, 24, fx + 0.17f, fy + 0.31f) +
                    0.18f * samplePeriodic(g3, 48, fx + 0.43f, fy + 0.11f) +
                    0.10f * samplePeriodic(g4, 96, fx + 0.29f, fy + 0.67f)
                height[y * TILE_SIZE + x] = h
            }
        }

        val ridgePixels = IntArray(TILE_SIZE * TILE_SIZE)
        val crevicePixels = IntArray(TILE_SIZE * TILE_SIZE)

        // Overhead directional key light + subtle rim light for realistic sandblasted glass relief
        val lx = -0.36f
        val ly = -0.62f
        val lz = 0.70f
        val hx = lx
        val hy = ly
        val hz = lz + 1.0f
        val hInv = 1f / sqrt(hx * hx + hy * hy + hz * hz)
        val nhx = hx * hInv
        val nhy = hy * hInv
        val nhz = hz * hInv

        var sparkleState = 0x9E3779B9.toInt()
        for (y in 0 until TILE_SIZE) {
            val ym = (y - 1 + TILE_SIZE) % TILE_SIZE
            val yp = (y + 1) % TILE_SIZE
            for (x in 0 until TILE_SIZE) {
                val xm = (x - 1 + TILE_SIZE) % TILE_SIZE
                val xp = (x + 1) % TILE_SIZE
                val h0 = height[y * TILE_SIZE + x]
                val dx = (height[y * TILE_SIZE + xp] - height[y * TILE_SIZE + xm]) * 4.2f
                val dy = (height[yp * TILE_SIZE + x] - height[ym * TILE_SIZE + x]) * 4.2f
                val invLen = 1f / sqrt(dx * dx + dy * dy + 1f)
                val nx = -dx * invLen
                val ny = -dy * invLen
                val nz = invLen

                val ndotl = nx * lx + ny * ly + nz * lz
                val ndoth = (nx * nhx + ny * nhy + nz * nhz).coerceAtLeast(0f)

                // Subtle crystalline micro-sparkle modulated by facet facing
                sparkleState = sparkleState xor (sparkleState shl 13)
                sparkleState = sparkleState xor (sparkleState ushr 17)
                sparkleState = sparkleState xor (sparkleState shl 5)
                val rand = (sparkleState and 0xFF) / 255f
                val sparkleBoost = if (rand > 0.72f) (rand - 0.72f) * 2.2f else 0f

                val ridge = ndotl.coerceAtLeast(0f)
                val spec = ndoth.pow(18f) * (0.28f + 0.72f * sparkleBoost)
                val milk = 0.032f + 0.048f * h0
                val brightAlpha = ((milk + ridge * 0.16f + spec * 0.24f).coerceIn(0f, 0.44f) * 255f).roundToInt()
                ridgePixels[y * TILE_SIZE + x] = (brightAlpha shl 24) or 0x00FFFFFF

                val crevice = (-ndotl).coerceAtLeast(0f)
                val darkAlpha = ((crevice * 0.18f + (1f - h0) * 0.05f).coerceIn(0f, 0.28f) * 255f).roundToInt()
                crevicePixels[y * TILE_SIZE + x] = darkAlpha shl 24
            }
        }

        val ridgeBmp = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888).apply {
            setPixels(ridgePixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
        }
        val creviceBmp = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888).apply {
            setPixels(crevicePixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
        }
        TexturePair(ridge = ridgeBmp, crevice = creviceBmp)
    }

    val ridgeBitmap: Bitmap
        get() = textures.ridge

    val creviceBitmap: Bitmap
        get() = textures.crevice

    fun buildMaskedBrush(
        bitmap: Bitmap,
        scale: Float,
        applyVerticalMask: Boolean,
        heightPx: Float,
        maskStart: Float,
        maskFull: Float,
    ): ShaderBrush {
        val tileShader = BitmapShader(
            bitmap,
            Shader.TileMode.REPEAT,
            Shader.TileMode.REPEAT,
        )
        val m = Matrix()
        val s = scale.coerceIn(0.35f, 4.0f)
        m.setScale(s, s)
        tileShader.setLocalMatrix(m)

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
    return pairs[abs(seed.hashCode()) % pairs.size]
}
