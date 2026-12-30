package com.noah060315.oneuimusic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

data class AdaptivePalette(
    val primaryDeep: Color,
    val secondaryDeep: Color,
    val primaryDeepArgb: Int,
    val secondaryDeepArgb: Int,
) {
    companion object {
        val BLANK_BLACK = AdaptivePalette(
            primaryDeep = Color(0xFF000000),
            secondaryDeep = Color(0xFF121212),
            primaryDeepArgb = 0xFF000000.toInt(),
            secondaryDeepArgb = 0xFF121212.toInt(),
        )
        val OBSIDIAN = AdaptivePalette(
            primaryDeep = Color(0xFF141418),
            secondaryDeep = Color(0xFF0A0A0D),
            primaryDeepArgb = 0xFF141418.toInt(),
            secondaryDeepArgb = 0xFF0A0A0D.toInt(),
        )
    }
}

/**
 * Pure JVM-testable HSL normalizer producing deep vibrant dark-mode stops from any RGB color.
 * - Monochrome (original saturation < 0.12f) -> neutral obsidian (#141418 / #0A0A0D).
 * - Chromatic -> saturation clamped to 0.58..0.90, primary lightness 0.17..0.27,
 *   secondary lightness 0.08..0.14.
 */
fun normalizeAdaptivePaletteArgb(rgb: Int): Pair<Int, Int> {
    val hsl = rgbToHslJvm(rgb)
    val origS = hsl[1]
    if (origS < 0.12f) {
        return 0xFF141418.toInt() to 0xFF0A0A0D.toInt()
    }
    val hue = hsl[0]
    val clampedS = origS.coerceIn(0.58f, 0.90f)
    val primaryL = hsl[2].coerceIn(0.17f, 0.27f)
    val secondaryL = (hsl[2] * 0.55f).coerceIn(0.08f, 0.14f)
    val primaryArgb = hslToRgbJvm(hue, clampedS, primaryL)
    val secondaryArgb = hslToRgbJvm(hue, clampedS, secondaryL)
    return primaryArgb to secondaryArgb
}

internal fun rgbToHslJvm(argb: Int): FloatArray {
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    val l = (maxC + minC) * 0.5f

    if (delta <= 1e-6f) {
        return floatArrayOf(0f, 0f, l)
    }

    val s = if (l > 0.5f) {
        delta / (2f - maxC - minC)
    } else {
        delta / (maxC + minC)
    }.coerceIn(0f, 1f)

    val h = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }

    return floatArrayOf(h, s, l)
}

internal fun hslToRgbJvm(h: Float, s: Float, l: Float): Int {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val light = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * light - 1f)) * sat
    val x = c * (1f - abs(((hue / 60f) % 2f) - 1f))
    val m = light - c * 0.5f
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val ri = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val gi = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val bi = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
}

object ArtworkPaletteExtractor {
    private val cache = LruCache<String, AdaptivePalette>(128)

    fun cached(artworkUrl: String?): AdaptivePalette? {
        val key = ArtworkUrlOptimizer.cacheKey(artworkUrl, ArtworkTier.SMALL)
        if (key.isEmpty()) return null
        return synchronized(cache) { cache.get(key) }
    }

    fun extractFromBitmap(bitmap: Bitmap?): AdaptivePalette {
        if (bitmap == null || bitmap.isRecycled) return AdaptivePalette.BLANK_BLACK
        return runCatching {
            val software = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            } ?: return AdaptivePalette.BLANK_BLACK

            val scaled = if (software.width != 64 || software.height != 64) {
                Bitmap.createScaledBitmap(software, 64, 64, true)
            } else {
                software
            }
            val palette = Palette.from(scaled)
                .maximumColorCount(16)
                .clearFilters()
                .generate()
            if (scaled !== software && scaled !== bitmap) {
                scaled.recycle()
            }
            if (software !== bitmap) {
                software.recycle()
            }

            val chosenRgb = palette.darkVibrantSwatch?.rgb
                ?: palette.vibrantSwatch?.rgb
                ?: palette.swatches.maxByOrNull { swatch ->
                    val sat = swatch.hsl.getOrElse(1) { 0f }
                    swatch.population * (0.25f + sat * sat)
                }?.rgb
                ?: return AdaptivePalette.BLANK_BLACK

            val (primaryArgb, secondaryArgb) = normalizeAdaptivePaletteArgb(chosenRgb)
            AdaptivePalette(
                primaryDeep = Color(primaryArgb),
                secondaryDeep = Color(secondaryArgb),
                primaryDeepArgb = primaryArgb,
                secondaryDeepArgb = secondaryArgb,
            )
        }.getOrDefault(AdaptivePalette.BLANK_BLACK)
    }

    suspend fun extract(context: Context, artworkUrl: String?): AdaptivePalette {
        if (artworkUrl.isNullOrBlank()) return AdaptivePalette.BLANK_BLACK
        val key = ArtworkUrlOptimizer.cacheKey(artworkUrl, ArtworkTier.SMALL)
        if (key.isEmpty()) return AdaptivePalette.BLANK_BLACK
        synchronized(cache) { cache.get(key) }?.let { return it }

        val extracted = withContext(Dispatchers.Default) {
            runCatching {
                val loader = SingletonImageLoader.get(context.applicationContext)
                val request = ArtworkCache.buildRequest(
                    context = context.applicationContext,
                    url = artworkUrl,
                    tier = ArtworkTier.SMALL,
                )
                    .newBuilder()
                    .allowHardware(false)
                    .size(64)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching AdaptivePalette.BLANK_BLACK
                val raw = (result.image as? BitmapImage)?.bitmap ?: return@runCatching AdaptivePalette.BLANK_BLACK
                extractFromBitmap(raw)
            }.getOrDefault(AdaptivePalette.BLANK_BLACK)
        }
        synchronized(cache) { cache.put(key, extracted) }
        return extracted
    }
}

@Composable
fun rememberAdaptivePalette(
    artworkUrl: String?,
    animDurationMs: Int = 450,
): AdaptivePalette {
    val context = LocalContext.current
    val key = remember(artworkUrl) { ArtworkUrlOptimizer.cacheKey(artworkUrl, ArtworkTier.SMALL) }
    var target by remember {
        mutableStateOf(
            if (key.isEmpty()) {
                AdaptivePalette.BLANK_BLACK
            } else {
                ArtworkPaletteExtractor.cached(artworkUrl) ?: AdaptivePalette.BLANK_BLACK
            },
        )
    }

    LaunchedEffect(artworkUrl, key) {
        if (artworkUrl.isNullOrBlank() || key.isEmpty()) {
            target = AdaptivePalette.BLANK_BLACK
            return@LaunchedEffect
        }
        ArtworkPaletteExtractor.cached(artworkUrl)?.let {
            target = it
            return@LaunchedEffect
        }
        target = ArtworkPaletteExtractor.extract(context, artworkUrl)
    }

    val spec = tween<Color>(durationMillis = animDurationMs, easing = OneUiMotion.StandardEasing)
    val primary by animateColorAsState(target.primaryDeep, spec, label = "adaptivePrimaryDeep")
    val secondary by animateColorAsState(target.secondaryDeep, spec, label = "adaptiveSecondaryDeep")
    return AdaptivePalette(
        primaryDeep = primary,
        secondaryDeep = secondary,
        primaryDeepArgb = target.primaryDeepArgb,
        secondaryDeepArgb = target.secondaryDeepArgb,
    )
}
