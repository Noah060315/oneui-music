package com.noah060315.oneuimusic.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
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
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import kotlin.math.abs
import kotlin.math.min

/**
 * Three luminous colors extracted from the currently playing song's cover artwork
 * for the Now Playing free-flowing fluid frosted-glass background.
 */
data class CoverFluidPalette(
    val primary: Color,
    val secondary: Color,
    val highlight: Color,
)

private object CoverFluidPaletteCache {
    private const val MAX_ENTRIES = 64
    private val map = Collections.synchronizedMap(
        object : LinkedHashMap<String, CoverFluidPalette>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CoverFluidPalette>?): Boolean =
                size > MAX_ENTRIES
        },
    )

    fun get(key: String): CoverFluidPalette? = map[key]

    fun put(key: String, palette: CoverFluidPalette) {
        map[key] = palette
    }
}

/**
 * Pure JVM-testable extractor selecting 3 distinct cover-derived colors using 24-bucket HSV
 * quantization weighted toward rich chromatic accents, with neutral/silver handling for B&W covers.
 */
fun extractThreeCoverColors(pixels: IntArray, fallbackSeed: String): CoverFluidPalette {
    if (pixels.isEmpty()) return fallbackCoverFluidPalette(fallbackSeed)

    val bucketCount = 24
    val bucketWidth = 360f / bucketCount
    val weightSum = FloatArray(bucketCount)
    val hueSinSum = FloatArray(bucketCount)
    val hueCosSum = FloatArray(bucketCount)
    val satSum = FloatArray(bucketCount)
    val valSum = FloatArray(bucketCount)

    var neutralCount = 0
    var neutralValueSum = 0f
    var neutralSatSum = 0f
    var totalOpaque = 0

    for (pixel in pixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 128) continue
        totalOpaque++

        val r = ((pixel ushr 16) and 0xFF) / 255f
        val g = ((pixel ushr 8) and 0xFF) / 255f
        val b = (pixel and 0xFF) / 255f

        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val delta = maxC - minC
        val v = maxC
        val sat = if (maxC <= 0f) 0f else delta / maxC

        if (sat < 0.14f || v < 0.10f || v > 0.96f) {
            if (v in 0.16f..0.94f) {
                neutralCount++
                neutralValueSum += v
                neutralSatSum += sat
            }
            continue
        }

        val hue = when {
            delta <= 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val idx = (hue / bucketWidth).toInt().coerceIn(0, bucketCount - 1)
        val weight = 0.35f + sat * 1.4f + (1f - abs(v - 0.58f)) * 0.5f
        val rad = Math.toRadians(hue.toDouble())

        weightSum[idx] += weight
        hueSinSum[idx] += (kotlin.math.sin(rad) * weight).toFloat()
        hueCosSum[idx] += (kotlin.math.cos(rad) * weight).toFloat()
        satSum[idx] += sat * weight
        valSum[idx] += v * weight
    }

    if (totalOpaque == 0) return fallbackCoverFluidPalette(fallbackSeed)

    data class BucketColor(val hue: Float, val sat: Float, val value: Float, val weight: Float)

    val ranked = (0 until bucketCount)
        .filter { weightSum[it] > 0f }
        .map { idx ->
            val w = weightSum[idx]
            val meanRad = kotlin.math.atan2(hueSinSum[idx].toDouble(), hueCosSum[idx].toDouble())
            val meanHue = Math.toDegrees(meanRad).toFloat().let { if (it < 0f) it + 360f else it }
            BucketColor(
                hue = meanHue,
                sat = (satSum[idx] / w).coerceIn(0f, 1f),
                value = (valSum[idx] / w).coerceIn(0f, 1f),
                weight = w,
            )
        }
        .sortedByDescending { it.weight }

    if (ranked.isEmpty()) {
        val avgV = if (neutralCount > 0) (neutralValueSum / neutralCount) else 0.56f
        val base = hsvToColor(215f, 0.08f, avgV.coerceIn(0.32f, 0.62f))
        val mid = hsvToColor(30f, 0.06f, (avgV + 0.14f).coerceIn(0.46f, 0.72f))
        val hi = hsvToColor(210f, 0.05f, (avgV + 0.28f).coerceIn(0.68f, 0.88f))
        return CoverFluidPalette(primary = base, secondary = mid, highlight = hi)
    }

    fun circularHueDist(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return min(diff, 360f - diff)
    }

    val primaryBucket = ranked.first()
    val primary = hsvToColor(
        hue = primaryBucket.hue,
        sat = primaryBucket.sat.coerceIn(0.42f, 0.86f),
        value = primaryBucket.value.coerceIn(0.50f, 0.82f),
    )

    val secondaryBucket = ranked.firstOrNull { circularHueDist(it.hue, primaryBucket.hue) >= 36f }
    val hasStrongNeutral = neutralCount >= totalOpaque * 0.18f
    val secondary = when {
        secondaryBucket != null -> hsvToColor(
            hue = secondaryBucket.hue,
            sat = secondaryBucket.sat.coerceIn(0.36f, 0.82f),
            value = secondaryBucket.value.coerceIn(0.48f, 0.80f),
        )
        hasStrongNeutral -> {
            val avgNeutralV = (neutralValueSum / neutralCount).coerceIn(0.44f, 0.70f)
            val avgNeutralS = (neutralSatSum / neutralCount).coerceIn(0.06f, 0.18f)
            hsvToColor(
                hue = (primaryBucket.hue + 18f) % 360f,
                sat = avgNeutralS,
                value = avgNeutralV,
            )
        }
        else -> hsvToColor(
            hue = (primaryBucket.hue + 26f) % 360f,
            sat = (primaryBucket.sat * 0.84f).coerceIn(0.34f, 0.78f),
            value = (primaryBucket.value * 0.86f).coerceIn(0.42f, 0.74f),
        )
    }

    val secondHue = secondaryBucket?.hue ?: ((primaryBucket.hue + 26f) % 360f)
    val highlightBucket = ranked.firstOrNull {
        circularHueDist(it.hue, primaryBucket.hue) >= 30f &&
            circularHueDist(it.hue, secondHue) >= 30f
    }
    val highlight = if (highlightBucket != null) {
        hsvToColor(
            hue = highlightBucket.hue,
            sat = highlightBucket.sat.coerceIn(0.28f, 0.68f),
            value = highlightBucket.value.coerceIn(0.68f, 0.90f),
        )
    } else {
        hsvToColor(
            hue = (primaryBucket.hue + if (hasStrongNeutral) 352f else 32f) % 360f,
            sat = (primaryBucket.sat * 0.52f).coerceIn(0.18f, 0.58f),
            value = 0.84f,
        )
    }

    return CoverFluidPalette(primary = primary, secondary = secondary, highlight = highlight)
}

private fun hsvToColor(hue: Float, sat: Float, value: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = sat.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

fun fallbackCoverFluidPalette(seed: String): CoverFluidPalette {
    val palettes = listOf(
        CoverFluidPalette(Color(0xFF43A4B6), Color(0xFF4A6472), Color(0xFFE3A176)),
        CoverFluidPalette(Color(0xFF8B4B7D), Color(0xFF3E3368), Color(0xFFD89CB4)),
        CoverFluidPalette(Color(0xFF3E6BA8), Color(0xFF284166), Color(0xFF9AC2E6)),
        CoverFluidPalette(Color(0xFFB8524A), Color(0xFF5D3A45), Color(0xFFE8B196)),
        CoverFluidPalette(Color(0xFF398C78), Color(0xFF264950), Color(0xFF99D6C4)),
        CoverFluidPalette(Color(0xFFA8703E), Color(0xFF59443A), Color(0xFFE6C8A5)),
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

@Composable
fun rememberCoverFluidColors(
    imageUrl: String?,
    fallbackSeed: String,
): CoverFluidPalette {
    val context = LocalContext.current
    val cacheKey = remember(imageUrl) { imageUrl?.let(ArtworkCache::cacheKey).orEmpty() }
    var targetPalette by remember(cacheKey, fallbackSeed) {
        mutableStateOf(
            if (cacheKey.isNotEmpty()) {
                CoverFluidPaletteCache.get(cacheKey) ?: fallbackCoverFluidPalette(fallbackSeed)
            } else {
                fallbackCoverFluidPalette(fallbackSeed)
            },
        )
    }

    LaunchedEffect(imageUrl, cacheKey, fallbackSeed) {
        if (imageUrl.isNullOrBlank() || cacheKey.isEmpty()) return@LaunchedEffect
        CoverFluidPaletteCache.get(cacheKey)?.let { cached ->
            targetPalette = cached
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.Default) {
            runCatching {
                val loader = SingletonImageLoader.get(context.applicationContext)
                val request = ArtworkCache.buildRequest(context.applicationContext, imageUrl)
                    .newBuilder()
                    .allowHardware(false)
                    .size(48)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val rawBitmap = (result.image as? BitmapImage)?.bitmap ?: return@runCatching null
                val softwareBitmap = if (rawBitmap.config == Bitmap.Config.HARDWARE) {
                    rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    rawBitmap
                } ?: return@runCatching null
                val w = softwareBitmap.width.coerceAtLeast(1)
                val h = softwareBitmap.height.coerceAtLeast(1)
                val pixels = IntArray(w * h)
                softwareBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                extractThreeCoverColors(pixels, fallbackSeed)
            }.getOrNull()
        }
        if (extracted != null) {
            CoverFluidPaletteCache.put(cacheKey, extracted)
            targetPalette = extracted
        }
    }

    val animSpec = tween<Color>(durationMillis = 900, easing = OneUiMotion.SineInOut80)
    val c1 by animateColorAsState(targetPalette.primary, animSpec, label = "coverFluidC1")
    val c2 by animateColorAsState(targetPalette.secondary, animSpec, label = "coverFluidC2")
    val c3 by animateColorAsState(targetPalette.highlight, animSpec, label = "coverFluidC3")

    return CoverFluidPalette(primary = c1, secondary = c2, highlight = c3)
}
