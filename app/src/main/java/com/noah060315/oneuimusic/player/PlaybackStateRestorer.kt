package com.noah060315.oneuimusic.player

import com.noah060315.oneuimusic.data.model.PersistedPlaybackState
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track

data class RestoredPlaybackSnapshot(
    val currentTrack: Track,
    val queue: List<Track>,
    val currentIndex: Int,
    val positionMs: Long,
    val durationMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode,
    val playlistId: String?,
    val autoplayTrackIds: Set<String>,
)

/**
 * Pure helper handling queue trimming before persistence and validating restored tracks
 * (skipping deleted local MediaStore URIs cleanly).
 */
object PlaybackStateRestorer {
    const val MAX_PERSISTED_QUEUE_SIZE = 200

    fun trimForPersistence(state: PersistedPlaybackState): PersistedPlaybackState {
        val rawQueue = if (state.queue.isEmpty()) listOf(state.currentTrack) else state.queue
        val clampedIndex = state.currentIndex.coerceIn(0, rawQueue.lastIndex)
        if (rawQueue.size <= MAX_PERSISTED_QUEUE_SIZE) {
            return state.copy(
                currentTrack = rawQueue[clampedIndex],
                queue = rawQueue,
                currentIndex = clampedIndex,
                positionMs = state.positionMs.coerceAtLeast(0L),
                durationMs = state.durationMs.coerceAtLeast(0L),
            )
        }
        val half = MAX_PERSISTED_QUEUE_SIZE / 2
        val start = (clampedIndex - half).coerceIn(0, rawQueue.size - MAX_PERSISTED_QUEUE_SIZE)
        val end = start + MAX_PERSISTED_QUEUE_SIZE
        val sliced = rawQueue.subList(start, end)
        val newIndex = (clampedIndex - start).coerceIn(0, sliced.lastIndex)
        return state.copy(
            currentTrack = sliced[newIndex],
            queue = sliced,
            currentIndex = newIndex,
            positionMs = state.positionMs.coerceAtLeast(0L),
            durationMs = state.durationMs.coerceAtLeast(0L),
        )
    }

    fun resolveValidSnapshot(
        persisted: PersistedPlaybackState,
        isLocalUriValid: (String) -> Boolean,
    ): RestoredPlaybackSnapshot? {
        val sourceQueue = if (persisted.queue.isEmpty()) listOf(persisted.currentTrack) else persisted.queue
        val clampedIdx = persisted.currentIndex.coerceIn(0, sourceQueue.lastIndex)

        fun isTrackValid(track: Track): Boolean {
            if (!track.isLocal) return true
            val uri = track.localUri ?: return false
            return isLocalUriValid(uri)
        }

        val validIndexed = sourceQueue.mapIndexedNotNull { idx, track ->
            if (isTrackValid(track)) idx to track else null
        }
        if (validIndexed.isEmpty()) return null

        val validQueue = validIndexed.map { it.second }
        val exactMatchPos = validIndexed.indexOfFirst { it.first == clampedIdx }
        val fallbackPos = if (exactMatchPos >= 0) {
            exactMatchPos
        } else {
            val nextAfter = validIndexed.indexOfFirst { it.first > clampedIdx }
            if (nextAfter >= 0) nextAfter else 0
        }

        val restoredTrack = validQueue[fallbackPos]
        val keptOriginal = exactMatchPos >= 0
        val trackDurMs = (restoredTrack.durationSeconds ?: 0).toLong().coerceAtLeast(0L) * 1000L
        val restoredDurationMs = if (keptOriginal) {
            maxOf(persisted.durationMs.coerceAtLeast(0L), trackDurMs)
        } else {
            trackDurMs
        }
        val restoredPositionMs = if (keptOriginal) {
            val rawPos = persisted.positionMs.coerceAtLeast(0L)
            if (restoredDurationMs > 0L) rawPos.coerceAtMost(restoredDurationMs) else rawPos
        } else {
            0L
        }
        val validIds = validQueue.mapTo(mutableSetOf()) { it.id }

        return RestoredPlaybackSnapshot(
            currentTrack = restoredTrack,
            queue = validQueue,
            currentIndex = fallbackPos,
            positionMs = restoredPositionMs,
            durationMs = restoredDurationMs,
            shuffleEnabled = persisted.shuffleEnabled,
            repeatMode = persisted.repeatMode,
            playlistId = persisted.playlistId,
            autoplayTrackIds = persisted.autoplayTrackIds.filterTo(mutableSetOf()) { it in validIds },
        )
    }
}
