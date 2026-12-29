package com.noah060315.oneuimusic.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import java.net.URI
import java.util.Collections

/**
 * Pure helper generating stable Coil cache keys and bounded artwork prefetching for Home/Discover.
 */
object ArtworkCache {
    private val googleArtHosts = setOf(
        "lh3.googleusercontent.com",
        "yt3.ggpht.com",
        "yt3.googleusercontent.com",
    )
    private const val MAX_ENQUEUED_KEYS = 512
    private val enqueuedKeys = Collections.synchronizedSet(LinkedHashSet<String>())

    fun cacheKey(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase()
            if (host != null && host in googleArtHosts) {
                val scheme = uri.scheme?.lowercase() ?: "https"
                "$scheme://$host${uri.rawPath.orEmpty()}"
            } else {
                trimmed
            }
        }.getOrDefault(trimmed)
    }

    fun buildRequest(context: Context, url: String): ImageRequest {
        val key = cacheKey(url)
        return ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    fun prefetch(context: Context, urls: Collection<String>, maxCount: Int = 48) {
        if (urls.isEmpty() || maxCount <= 0) return
        val loader = runCatching { SingletonImageLoader.get(context.applicationContext) }.getOrNull() ?: return
        var scheduled = 0
        for (raw in urls) {
            if (scheduled >= maxCount) break
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val key = cacheKey(trimmed)
            val added = synchronized(enqueuedKeys) {
                if (key in enqueuedKeys) {
                    false
                } else {
                    if (enqueuedKeys.size >= MAX_ENQUEUED_KEYS) {
                        val iter = enqueuedKeys.iterator()
                        if (iter.hasNext()) {
                            iter.next()
                            iter.remove()
                        }
                    }
                    enqueuedKeys.add(key)
                }
            }
            if (added) {
                runCatching {
                    loader.enqueue(buildRequest(context.applicationContext, trimmed))
                }
                scheduled++
            }
        }
    }
}

/**
 * Rounded artwork container matching Samsung Music One UI cards (`18.dp` carousel cards,
 * `14.dp` row thumbnails, `12.dp` mini-player art) with subtle `0.5.dp` rim stroke and
 * stylized gradient fallback art when remote artwork is loading or unavailable.
 */
@Composable
fun ArtworkCard(
    imageUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    shape: Shape = OneUiShapes.AlbumCard,
    badgeLabel: String? = null,
    accentStart: Long? = null,
    accentEnd: Long? = null,
    labelSize: TextUnit = 13.sp,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    val startColor = accentStart?.let { Color(it) } ?: fallbackStartColor(title)
    val endColor = accentEnd?.let { Color(it) } ?: fallbackEndColor(title)

    Box(
        modifier = modifier
            .then(if (size != null) Modifier.size(size) else Modifier)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(startColor, endColor),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            )
            .border(0.6.dp, colors.artRimStroke, shape),
        contentAlignment = Alignment.Center,
    ) {
        // Stylized ambient glow orbs behind fallback artwork text
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = startColor.copy(alpha = 0.55f),
                radius = this.size.minDimension * 0.52f,
                center = Offset(this.size.width * 0.72f, this.size.height * 0.3f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = this.size.minDimension * 0.32f,
                center = Offset(this.size.width * 0.28f, this.size.height * 0.75f),
            )
        }

        val fallbackText = badgeLabel?.takeIf { it.isNotBlank() } ?: title.take(14)
        val isBrightBg = (startColor.red * 0.299f + startColor.green * 0.587f + startColor.blue * 0.114f) > 0.65f
        Text(
            text = fallbackText,
            color = if (isBrightBg) Color(0xFF141812) else Color.White.copy(alpha = 0.92f),
            fontSize = labelSize,
            fontWeight = FontWeight.Bold,
            lineHeight = (labelSize.value + 2f).sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(8.dp),
        )

        if (!imageUrl.isNullOrBlank()) {
            val request = remember(context, imageUrl) { ArtworkCache.buildRequest(context, imageUrl) }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun fallbackStartColor(seed: String): Color {
    val palette = listOf(
        Color(0xFF4F3DA8),
        Color(0xFF2858B8),
        Color(0xFF1F7A70),
        Color(0xFFA84762),
        Color(0xFF6B4C9A),
        Color(0xFFD65A31),
    )
    return palette[kotlin.math.abs(seed.hashCode()) % palette.size]
}

private fun fallbackEndColor(seed: String): Color {
    val palette = listOf(
        Color(0xFF161329),
        Color(0xFF101F38),
        Color(0xFF0E292B),
        Color(0xFF2A1421),
        Color(0xFF1D152C),
        Color(0xFF2A1812),
    )
    return palette[kotlin.math.abs(seed.hashCode()) % palette.size]
}
