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
 * Pure JVM-testable extractor selecting 3 distinct, vibrant cover-derived colors using 24-bucket
 * HSV quantization weighted toward rich chromatic accents, with crisp silver handling for B&W covers.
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

        if (sat < 0.12f || v < 0.08f || v > 0.99f) {
            if (v in 0.16f..0.94f) {
                neutralCount++
                neutralValueSum += v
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
        val chroma = sat * v
        val weight = (0.15f + sat * sat * 3.8f + chroma * 1.6f) *
            (0.45f + 0.55f * (1f - abs(v - 0.60f)))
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
        val base = hsvToColor(0f, 0.03f, avgV.coerceIn(0.36f, 0.64f))
        val mid = hsvToColor(32f, 0.03f, (avgV + 0.14f).coerceIn(0.48f, 0.76f))
        val hi = hsvToColor(0f, 0.0f, (avgV + 0.28f).coerceIn(0.72f, 0.92f))
        return CoverFluidPalette(primary = base, secondary = mid, highlight = hi)
    }

    fun circularHueDist(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return min(diff, 360f - diff)
    }

    val primaryBucket = ranked.first()
    val primary = hsvToColor(
        hue = primaryBucket.hue,
        sat = (primaryBucket.sat * 1.24f).coerceIn(0.60f, 0.94f),
        value = (primaryBucket.value * 1.14f).coerceIn(0.64f, 0.92f),
    )

    // Require meaningful presence (>= 14% of primary weight) so stray logos or sky slivers
    // cannot inject a mismatching hue (e.g. blue into a red-and-yellow cover).
    val minSecondaryWeight = primaryBucket.weight * 0.14f
    val secondaryBucket = ranked.firstOrNull {
        it.weight >= minSecondaryWeight &&
            circularHueDist(it.hue, primaryBucket.hue) >= 28f
    }
    val secondary = if (secondaryBucket != null) {
        hsvToColor(
            hue = secondaryBucket.hue,
            sat = (secondaryBucket.sat * 1.22f).coerceIn(0.58f, 0.92f),
            value = (secondaryBucket.value * 1.14f).coerceIn(0.64f, 0.92f),
        )
    } else {
        hsvToColor(
            hue = (primaryBucket.hue + 26f) % 360f,
            sat = (primaryBucket.sat * 1.06f).coerceIn(0.56f, 0.90f),
            value = (primaryBucket.value * 1.08f).coerceIn(0.62f, 0.90f),
        )
    }

    // Derive highlight strictly from primary + secondary so no third mismatching hue enters sheens.
    val highlight = Color(
        red = ((primary.red + secondary.red) * 0.5f * 0.78f + 0.22f).coerceIn(0f, 1f),
        green = ((primary.green + secondary.green) * 0.5f * 0.78f + 0.22f).coerceIn(0f, 1f),
        blue = ((primary.blue + secondary.blue) * 0.5f * 0.78f + 0.22f).coerceIn(0f, 1f),
        alpha = 1f,
    )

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
        CoverFluidPalette(Color(0xFF28C3DE), Color(0xFF3E6EF0), Color(0xFFFFB278)),
        CoverFluidPalette(Color(0xFFD64C9E), Color(0xFF6A48D8), Color(0xFFFFA8CC)),
        CoverFluidPalette(Color(0xFF3882FF), Color(0xFF2A4FB8), Color(0xFF7FD0FF)),
        CoverFluidPalette(Color(0xFFE84F4A), Color(0xFF9C3064), Color(0xFFFFB482)),
        CoverFluidPalette(Color(0xFF28C8A0), Color(0xFF256E9E), Color(0xFF92F2D6)),
        CoverFluidPalette(Color(0xFFE89238), Color(0xFFB54E3E), Color(0xFFFFD88A)),
    )
    return palettes[(seed.hashCode() and Int.MAX_VALUE) % palettes.size]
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
            when {
                cacheKey.isNotEmpty() -> CoverFluidPaletteCache.get(cacheKey)
                    ?: CoverFluidPalette(Color(0xFF000000), Color(0xFF121212), Color(0xFF121212))
                else -> CoverFluidPalette(Color(0xFF000000), Color(0xFF121212), Color(0xFF121212))
            },
        )
    }

    LaunchedEffect(imageUrl, cacheKey, fallbackSeed) {
        if (imageUrl.isNullOrBlank() || cacheKey.isEmpty()) {
            targetPalette = CoverFluidPalette(Color(0xFF000000), Color(0xFF121212), Color(0xFF121212))
            return@LaunchedEffect
        }
        CoverFluidPaletteCache.get(cacheKey)?.let { cached ->
            targetPalette = cached
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.Default) {
            runCatching {
                val loader = SingletonImageLoader.get(context.applicationContext)
                val request = ArtworkCache.buildRequest(context.applicationContext, imageUrl, tier = ArtworkTier.SMALL)
                    .newBuilder()
                    .allowHardware(false)
                    .size(48)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val rawBitmap = (result.image as? BitmapImage)?.bitmap ?: return@runCatching null
                if (rawBitmap.isRecycled) return@runCatching null
                val copiedFromHardware = rawBitmap.config == Bitmap.Config.HARDWARE
                val softwareBitmap = if (copiedFromHardware) {
                    rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    rawBitmap
                } ?: return@runCatching null
                var scaledBitmap: Bitmap? = null
                try {
                    val sampleBitmap = if (softwareBitmap.width > 48 || softwareBitmap.height > 48) {
                        val maxDim = maxOf(softwareBitmap.width, softwareBitmap.height).coerceAtLeast(1)
                        val targetW = (softwareBitmap.width * 48 / maxDim).coerceAtLeast(1)
                        val targetH = (softwareBitmap.height * 48 / maxDim).coerceAtLeast(1)
                        Bitmap.createScaledBitmap(softwareBitmap, targetW, targetH, true).also { scaledBitmap = it }
                    } else {
                        softwareBitmap
                    }
                    val w = sampleBitmap.width.coerceAtLeast(1)
                    val h = sampleBitmap.height.coerceAtLeast(1)
                    val pixels = IntArray(w * h)
                    sampleBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    extractThreeCoverColors(pixels, fallbackSeed)
                } finally {
                    scaledBitmap?.let { if (it !== softwareBitmap && !it.isRecycled) it.recycle() }
                    if (copiedFromHardware && !softwareBitmap.isRecycled) {
                        softwareBitmap.recycle()
                    }
                }
            }.getOrNull()
        }
        if (extracted != null) {
            CoverFluidPaletteCache.put(cacheKey, extracted)
            targetPalette = extracted
        }
    }

    val animSpec = tween<Color>(durationMillis = 450, easing = OneUiMotion.StandardEasing)
    val c1 by animateColorAsState(targetPalette.primary, animSpec, label = "coverFluidC1")
    val c2 by animateColorAsState(targetPalette.secondary, animSpec, label = "coverFluidC2")
    val c3 by animateColorAsState(targetPalette.highlight, animSpec, label = "coverFluidC3")

    return CoverFluidPalette(primary = c1, secondary = c2, highlight = c3)
}
