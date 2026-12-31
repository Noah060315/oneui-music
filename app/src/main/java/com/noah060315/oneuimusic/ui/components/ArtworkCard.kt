package com.noah060315.oneuimusic.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Collections

/**
 * Resolution-aware Coil request builder and bounded prefetch queue shared across Home, Discover,
 * Queue, Mini-Player, and Now Playing.
 */
object ArtworkCache {
    private const val MAX_ENQUEUED_KEYS = 512
    private val enqueuedKeys = Collections.synchronizedSet(LinkedHashSet<String>())
    private val prefetchExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("ArtworkCache", "Unhandled artwork prefetch exception", throwable)
    }
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + prefetchExceptionHandler)

    fun cacheKey(url: String, tier: ArtworkTier = ArtworkTier.LARGE): String =
        ArtworkUrlOptimizer.cacheKey(url, tier)

    fun buildRequest(
        context: Context,
        url: String,
        tier: ArtworkTier = ArtworkTier.MEDIUM,
        placeholderMemoryCacheKey: String? = null,
    ): ImageRequest {
        val optimized = ArtworkUrlOptimizer.optimize(url, tier) ?: url
        val key = ArtworkUrlOptimizer.cacheKey(url, tier)
        return ImageRequest.Builder(context)
            .data(optimized)
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .apply {
                if (!placeholderMemoryCacheKey.isNullOrBlank()) {
                    placeholderMemoryCacheKey(MemoryCache.Key(placeholderMemoryCacheKey))
                }
            }
            .build()
    }

    fun prefetch(
        context: Context,
        urls: Collection<String>,
        tier: ArtworkTier = ArtworkTier.MEDIUM,
        maxCount: Int = 48,
    ) {
        if (urls.isEmpty() || maxCount <= 0) return
        val appContext = context.applicationContext
        val loader = runCatching { SingletonImageLoader.get(appContext) }.getOrNull() ?: return
        var scheduled = 0
        for (raw in urls) {
            if (scheduled >= maxCount) break
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val key = ArtworkUrlOptimizer.cacheKey(trimmed, tier)
            if (markEnqueued(key)) {
                runCatching {
                    loader.enqueue(buildRequest(appContext, trimmed, tier = tier))
                }.getOrNull()
                scheduled++
            }
        }
    }

    /**
     * Enqueues the next 4 and previous 1 queue tracks at both SMALL (180px queue) and
     * LARGE (544px Now Playing) tiers so horizontal cover swiping displays art instantaneously.
     */
    fun prefetchQueueNeighbors(
        context: Context,
        queue: List<Track>,
        currentIndex: Int,
    ) {
        if (queue.isEmpty()) return
        val appContext = context.applicationContext
        val safeIndex = currentIndex.coerceIn(0, queue.lastIndex)
        val urls = buildList {
            for (offset in listOf(0, 1, -1, 2, 3, 4)) {
                val idx = safeIndex + offset
                if (idx in queue.indices) {
                    queue[idx].thumbnailUrl?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }.distinct()
        if (urls.isEmpty()) return
        prefetchScope.launch {
            prefetch(appContext, urls, tier = ArtworkTier.SMALL, maxCount = urls.size)
            prefetch(appContext, urls, tier = ArtworkTier.LARGE, maxCount = urls.size)
        }
    }

    private fun markEnqueued(key: String): Boolean = synchronized(enqueuedKeys) {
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
}

/**
 * Rounded artwork container rendering ONLY loaded cover art or a solid blank black (`#000000`)
 * box when missing, loading, or failed — zero gradients, initials, or fallback text.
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
    tier: ArtworkTier = ArtworkUrlOptimizer.tierForDp(size?.value),
    placeholderMemoryCacheKey: String? = null,
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .then(if (size != null) Modifier.size(size) else Modifier)
            .clip(shape)
            .background(Color.Black),
    ) {
        if (!imageUrl.isNullOrBlank()) {
            val request = remember(context, imageUrl, tier, placeholderMemoryCacheKey) {
                ArtworkCache.buildRequest(
                    context = context,
                    url = imageUrl,
                    tier = tier,
                    placeholderMemoryCacheKey = placeholderMemoryCacheKey,
                )
            }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
