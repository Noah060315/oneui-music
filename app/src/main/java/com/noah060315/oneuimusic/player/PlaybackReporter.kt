package com.noah060315.oneuimusic.player

import android.os.SystemClock
import android.util.Log
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.extraction.PlayableStream
import com.metrolist.innertubex.extraction.PlaybackTrackingData
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Pure helper formatting media/real timestamps for YouTube Music `videostats` reporting.
 */
object WatchtimeSchedule {
    const val FIRST_FLUSH_MS = 10_000L
    const val DEFAULT_FLUSH_INTERVAL_SECONDS = 30
    const val MIN_SEGMENT_MS = 1_000L
    const val MAX_RETRY_ATTEMPTS = 3

    fun formatSeconds(millis: Long): String {
        val safeSec = (millis.coerceAtLeast(0L)) / 1000.0
        return String.format(Locale.US, "%.3f", safeSec)
    }

    /**
     * Resolves the delay (in seconds) until the next scheduled watchtime flush using YouTube's
     * server-provided `scheduledFlushWalltimeSeconds` schedule (falling back to default interval).
     */
    fun nextFlushDelaySeconds(
        elapsedWallSeconds: Long,
        scheduledSeconds: List<Int>,
        defaultIntervalSeconds: Int?,
    ): Int {
        val nextMark = scheduledSeconds
            .filter { it > elapsedWallSeconds }
            .minOrNull()
        if (nextMark != null) {
            return (nextMark - elapsedWallSeconds).coerceIn(5L, 120L).toInt()
        }
        return (defaultIntervalSeconds ?: DEFAULT_FLUSH_INTERVAL_SECONDS).coerceIn(10, 120)
    }
}

/**
 * Reports playback start (`registerPlaybackWithSession`) and periodic/final watchtime
 * (`registerWatchtimeWithSession`) directly to YouTube Music using the session snapshot captured
 * when playback began, mirroring official YouTube Music & Metrolist history/algorithm reporting.
 * Retries transient 429/5xx/network failures up to 3 times.
 * Never logs tracking URLs, nonces, cookies, or media identifiers.
 */
class PlaybackReporter(
    private val repository: InnerTubeMusicRepository,
    private val scope: CoroutineScope,
) {
    private var flushJob: Job? = null
    private var activeTracking: PlaybackTrackingData? = null
    private var activeSession: InnerTube.SessionSnapshot? = null
    private var activeItag: Int? = null
    private var activeVideoId: String? = null

    private var startedWallMs: Long = 0L
    private var segmentStartMs: Long = 0L
    private var lastKnownPositionMs: Long = 0L
    private var watchedMs: Long = 0L
    private var nextFlushWatchedMs: Long = WatchtimeSchedule.FIRST_FLUSH_MS
    private var isPlaying: Boolean = false
    private var hasReportedStart: Boolean = false

    fun onStreamStarted(
        videoId: String,
        playable: PlayableStream,
        playlistId: String?,
        startPositionMs: Long,
    ) {
        // Finalize any previous track before replacing active state.
        flushFinal(lastKnownPositionMs)

        val snapshot = repository.captureSessionSnapshot() ?: return
        val tracking = playable.stream.playbackTracking ?: return

        activeVideoId = videoId
        activeTracking = tracking
        activeSession = snapshot
        activeItag = playable.stream.itag.takeIf { it > 0 }
        startedWallMs = SystemClock.elapsedRealtime()
        segmentStartMs = startPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = segmentStartMs
        watchedMs = 0L
        nextFlushWatchedMs = WatchtimeSchedule.FIRST_FLUSH_MS
        isPlaying = true
        hasReportedStart = false

        val playbackUrl = tracking.playbackUrl
        val cpn = tracking.clientPlaybackNonce
        if (!playbackUrl.isNullOrBlank() && cpn.isNotBlank()) {
            hasReportedStart = true
            sendWithRetry("playback") {
                repository.reportPlaybackStart(
                    playbackUrl = playbackUrl,
                    cpn = cpn,
                    playlistId = playlistId,
                    session = snapshot,
                    positionMs = startPositionMs,
                    itag = activeItag,
                )
            }
        }

        startFlushLoop()
    }

    fun onPositionUpdated(positionMs: Long) {
        if (activeTracking == null || positionMs < 0L) return
        val prev = lastKnownPositionMs
        val delta = positionMs - prev
        if (isPlaying && delta in 1L..MAX_POSITION_STEP_MS) {
            watchedMs += delta
        }
        lastKnownPositionMs = positionMs
        if (isPlaying && watchedMs >= nextFlushWatchedMs) {
            flushSegment(endPositionMs = positionMs, isFinal = false)
            val elapsedWallSec = ((SystemClock.elapsedRealtime() - startedWallMs) / 1000L).coerceAtLeast(0L)
            val intervalSec = WatchtimeSchedule.nextFlushDelaySeconds(
                elapsedWallSeconds = elapsedWallSec,
                scheduledSeconds = activeTracking?.scheduledFlushWalltimeSeconds.orEmpty(),
                defaultIntervalSeconds = activeTracking?.defaultFlushIntervalSeconds,
            )
            nextFlushWatchedMs = watchedMs + intervalSec * 1000L
        }
    }

    fun onPlayStateChanged(playing: Boolean, positionMs: Long) {
        if (activeTracking == null) return
        lastKnownPositionMs = positionMs.coerceAtLeast(0L)
        if (isPlaying && !playing) {
            isPlaying = false
            // Keep active tracking alive across pauses/buffering; flush any accumulated segment.
            flushSegment(endPositionMs = lastKnownPositionMs, isFinal = false)
            stopFlushLoop()
        } else if (!isPlaying && playing) {
            isPlaying = true
            if (segmentStartMs <= 0L || lastKnownPositionMs < segmentStartMs) {
                segmentStartMs = lastKnownPositionMs
            }
            startFlushLoop()
        }
    }

    fun onSeek(fromPositionMs: Long, toPositionMs: Long) {
        if (activeTracking == null) return
        if (isPlaying) {
            flushSegment(endPositionMs = fromPositionMs.coerceAtLeast(0L), isFinal = false)
        }
        segmentStartMs = toPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = segmentStartMs
    }

    fun flushFinal(endPositionMs: Long = lastKnownPositionMs) {
        stopFlushLoop()
        if (activeTracking != null && activeSession != null) {
            flushSegment(endPositionMs = endPositionMs.coerceAtLeast(0L), isFinal = true)
        }
        activeTracking = null
        activeSession = null
        activeItag = null
        activeVideoId = null
        watchedMs = 0L
        isPlaying = false
        hasReportedStart = false
    }

    private fun startFlushLoop() {
        flushJob?.cancel()
        val tracking = activeTracking ?: return
        flushJob = scope.launch(Dispatchers.IO) {
            while (isActive && isPlaying && activeTracking === tracking) {
                val elapsedWallSec = ((SystemClock.elapsedRealtime() - startedWallMs) / 1000L).coerceAtLeast(0L)
                val waitSec = WatchtimeSchedule.nextFlushDelaySeconds(
                    elapsedWallSeconds = elapsedWallSec,
                    scheduledSeconds = tracking.scheduledFlushWalltimeSeconds.orEmpty(),
                    defaultIntervalSeconds = tracking.defaultFlushIntervalSeconds,
                )
                delay(waitSec * 1000L)
                if (isPlaying && activeTracking === tracking) {
                    flushSegment(endPositionMs = lastKnownPositionMs, isFinal = false)
                }
            }
        }
    }

    private fun stopFlushLoop() {
        flushJob?.cancel()
        flushJob = null
    }

    private fun flushSegment(endPositionMs: Long, isFinal: Boolean) {
        val tracking = activeTracking ?: return
        val session = activeSession ?: return
        val watchtimeUrl = tracking.watchtimeUrl ?: return
        val cpn = tracking.clientPlaybackNonce
        if (cpn.isBlank()) return

        val stMs = segmentStartMs.coerceAtLeast(0L)
        val etMs = endPositionMs.coerceAtLeast(stMs)
        val deltaMs = etMs - stMs
        if (!isFinal && deltaMs < WatchtimeSchedule.MIN_SEGMENT_MS) return
        if (isFinal && deltaMs <= 0L && watchedMs <= 0L) return

        val rtMs = watchedMs.coerceAtLeast((SystemClock.elapsedRealtime() - startedWallMs).coerceAtLeast(0L))
        segmentStartMs = etMs

        val itag = activeItag
        sendWithRetry("watchtime") {
            repository.reportWatchtime(
                watchtimeUrl = watchtimeUrl,
                cpn = cpn,
                startPositionMs = stMs,
                endPositionMs = etMs,
                currentPositionMs = etMs,
                realElapsedMs = rtMs,
                isFinal = isFinal,
                itag = itag,
                session = session,
            )
        }
    }

    private fun sendWithRetry(kind: String, request: suspend () -> Int) {
        scope.launch(Dispatchers.IO) {
            repeat(WatchtimeSchedule.MAX_RETRY_ATTEMPTS) { attempt ->
                val status = try {
                    request()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    -1
                }
                if (status in 200..299) return@launch
                if (status in 400..499 && status != 429) {
                    Log.w(TAG, "$kind report rejected (HTTP $status)")
                    return@launch
                }
                if (attempt == WatchtimeSchedule.MAX_RETRY_ATTEMPTS - 1) {
                    Log.w(TAG, "$kind report failed after retries (code $status)")
                } else {
                    delay(RETRY_BASE_DELAY_MS shl attempt)
                }
            }
        }
    }

    fun release() {
        flushFinal(lastKnownPositionMs)
    }

    private companion object {
        const val TAG = "PlaybackReporter"
        const val MAX_POSITION_STEP_MS = 2_500L
        const val RETRY_BASE_DELAY_MS = 5_000L
    }
}
