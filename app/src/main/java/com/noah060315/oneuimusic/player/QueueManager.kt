package com.noah060315.oneuimusic.player

import com.noah060315.oneuimusic.data.model.RepeatMode
import kotlin.random.Random

/**
 * Pure immutable queue navigation logic shared by [MusicPlayerController] and JVM unit tests.
 */
object QueueManager {

    fun nextIndex(
        currentIndex: Int,
        size: Int,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        random: Random = Random.Default,
        manualSkip: Boolean = false,
    ): Int? {
        if (size <= 0) return null
        val safeCurrent = currentIndex.coerceIn(0, size - 1)
        if (!manualSkip && repeatMode == RepeatMode.ONE) return safeCurrent
        if (size == 1) {
            return if (repeatMode == RepeatMode.ALL || repeatMode == RepeatMode.ONE) 0 else null
        }
        if (shuffle) {
            var candidate = random.nextInt(size)
            if (candidate == safeCurrent) {
                candidate = (candidate + 1) % size
            }
            return candidate
        }
        val next = safeCurrent + 1
        return when {
            next < size -> next
            repeatMode == RepeatMode.ALL -> 0
            else -> null
        }
    }

    fun previousIndex(
        currentIndex: Int,
        size: Int,
        positionMs: Long,
        repeatMode: RepeatMode,
        restartThresholdMs: Long = 3_000L,
    ): Int? {
        if (size <= 0) return null
        val safeCurrent = currentIndex.coerceIn(0, size - 1)
        if (positionMs > restartThresholdMs) return safeCurrent
        val prev = safeCurrent - 1
        return when {
            prev >= 0 -> prev
            repeatMode == RepeatMode.ALL -> size - 1
            else -> 0
        }
    }

    fun buildShuffledIndices(
        size: Int,
        anchorIndex: Int,
        random: Random = Random.Default,
    ): List<Int> {
        if (size <= 0) return emptyList()
        val safeAnchor = anchorIndex.coerceIn(0, size - 1)
        val remaining = (0 until size).filterNot { it == safeAnchor }.shuffled(random)
        return listOf(safeAnchor) + remaining
    }

    fun shouldExtendDynamicQueue(
        autoplayEnabled: Boolean,
        isLocalTrack: Boolean,
        queueSize: Int,
        currentIndex: Int,
        force: Boolean = false,
        maxQueueSize: Int = 200,
        prefetchThreshold: Int = 3,
    ): Boolean {
        if (!autoplayEnabled || isLocalTrack || queueSize >= maxQueueSize) return false
        if (force || queueSize <= 1) return true
        val remaining = (queueSize - 1) - currentIndex.coerceIn(0, queueSize - 1)
        return remaining <= prefetchThreshold
    }

    fun mergeUniqueAutoplayTracks(
        existingIds: Set<String>,
        dislikedIds: Set<String>,
        candidateIds: List<String>,
    ): List<String> {
        val seen = existingIds.toMutableSet()
        return candidateIds.filter { id ->
            id.isNotBlank() && id !in dislikedIds && seen.add(id)
        }
    }
}
