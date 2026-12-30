package com.noah060315.oneuimusic.player

import android.os.SystemClock
import com.metrolist.innertubex.InnerTube
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.local.LocalResolverDao
import com.noah060315.oneuimusic.data.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.security.SecureRandom

data class LightweightPlaybackTracking(
    val playbackUrl: String?,
    val watchtimeUrl: String?,
    val ytDurationMs: Long,
)

/**
 * Pure JVM-testable helpers for local playback telemetry & length-safe YouTube `videostats` clamping.
 */
object LocalTelemetryRules {
    const val PLAY_COUNT_THRESHOLD_MS = 10_000L
    const val INITIAL_PING_THRESHOLD_MS = 3_000L
    val WATCHTIME_MARKS_MS = longArrayOf(10_000L, 30_000L)
    const val WATCHTIME_INTERVAL_MS = 35_000L
    private const val CPN_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /**
     * Clamps reported `et` / `cmt` timestamps to `min(posMs, ytDurationMs)` when YouTube metadata
     * provides a positive duration so longer local Atmos masters pass server-side `len` validation.
     */
    fun clampReportPositionMs(posMs: Long, ytDurationMs: Long): Long {
        val safePos = posMs.coerceAtLeast(0L)
        return if (ytDurationMs > 0L) safePos.coerceAtMost(ytDurationMs) else safePos
    }

    fun shouldRecordLocalPlay(activeWatchedMs: Long, durationMs: Long): Boolean {
        if (activeWatchedMs >= PLAY_COUNT_THRESHOLD_MS) return true
        return durationMs > 0L && activeWatchedMs >= (durationMs / 2L).coerceAtLeast(2_000L)
    }

    fun generateCpn(random: SecureRandom = SecureRandom()): String {
        val chars = CharArray(16) { CPN_ALPHABET[random.nextInt(CPN_ALPHABET.length)] }
        return String(chars)
    }
}

/**
 * Reports local-file playback of YouTube-backed tracks:
 * 1. Increments Room local play count + inserts a `local_play_events` row at 10s or 50% duration.
 * 2. When signed in and `syncLocalPlaysToYouTube` is enabled, fetches only lightweight
 *    `playbackTracking` JSON at 3s (zero stream audio bytes downloaded) and sends clamped
 *    `videostatsPlaybackUrl` + `videostatsWatchtimeUrl` pings (10s, 30s, every 35s, pause, seek, final).
 */
class LocalPlaybackTelemetryReporter(
    private val repository: InnerTubeMusicRepository,
    private val localResolverDao: LocalResolverDao?,
    private val scope: CoroutineScope,
) {
    private var activeTrack: Track? = null
    private var activePlaylistId: String? = null
    private var activeCpn: String = ""
    private var activeTracking: LightweightPlaybackTracking? = null
    private var activeSession: InnerTube.SessionSnapshot? = null
    private var syncEnabled: Boolean = true
    private var isPlaying: Boolean = false
    private var startedWallMs: Long = 0L
    private var segmentStartMs: Long = 0L
    private var lastKnownPositionMs: Long = 0L
    private var activeWatchedMs: Long = 0L
    private var trackDurationMs: Long = 0L
    private var recordedLocalPlay: Boolean = false
    private var fetchTrackingStarted: Boolean = false
    private var sentInitialPing: Boolean = false
    private var nextWatchtimeStage: Int = 0
    private var nextWatchtimeThresholdMs: Long = LocalTelemetryRules.WATCHTIME_MARKS_MS[0]
    private var trackingFetchJob: Job? = null
    private var heartbeatJob: Job? = null

    fun onLocalPlaybackStarted(
        track: Track,
        playlistId: String?,
        startPositionMs: Long,
        syncToYouTube: Boolean,
    ) {
        flushFinal(lastKnownPositionMs)
        activeTrack = track
        activePlaylistId = playlistId
        activeCpn = LocalTelemetryRules.generateCpn()
        activeTracking = null
        activeSession = repository.captureSessionSnapshot()
        syncEnabled = syncToYouTube
        isPlaying = true
        startedWallMs = SystemClock.elapsedRealtime()
        segmentStartMs = startPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = segmentStartMs
        activeWatchedMs = 0L
        trackDurationMs = (track.durationSeconds ?: 0).toLong() * 1000L
        recordedLocalPlay = false
        fetchTrackingStarted = false
        sentInitialPing = false
        nextWatchtimeStage = 0
        nextWatchtimeThresholdMs = LocalTelemetryRules.WATCHTIME_MARKS_MS[0]
    }

    fun updateSyncEnabled(enabled: Boolean) {
        syncEnabled = enabled
    }

    fun onPositionUpdated(positionMs: Long, playerDurationMs: Long) {
        val track = activeTrack ?: return
        if (playerDurationMs > 0L) trackDurationMs = playerDurationMs
        val delta = positionMs - lastKnownPositionMs
        if (isPlaying && delta in 1L..MAX_POSITION_STEP_MS) {
            activeWatchedMs += delta
        }
        lastKnownPositionMs = positionMs.coerceAtLeast(0L)

        // 1. Local play count & history event (works offline too)
        if (!recordedLocalPlay && LocalTelemetryRules.shouldRecordLocalPlay(activeWatchedMs, trackDurationMs)) {
            recordedLocalPlay = true
            localResolverDao?.let { dao ->
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        dao.recordPlay(
                            videoId = track.id,
                            title = track.title,
                            artist = track.artist,
                            thumbnailUrl = track.thumbnailUrl,
                            playedLocally = true,
                        )
                    }
                }
            }
        }

        // 2. Signed-in lightweight YouTube `videostats` sync
        if (!syncEnabled || !isPlaying) return
        val session = activeSession ?: repository.captureSessionSnapshot().also { activeSession = it } ?: return

        if (!fetchTrackingStarted && activeWatchedMs >= LocalTelemetryRules.INITIAL_PING_THRESHOLD_MS) {
            fetchTrackingStarted = true
            val cpn = activeCpn
            val playlistId = activePlaylistId
            val currentPos = lastKnownPositionMs
            trackingFetchJob?.cancel()
            trackingFetchJob = scope.launch(Dispatchers.IO) {
                val fetched = try {
                    repository.fetchLightweightPlaybackTracking(track.id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                } ?: return@launch
                if (activeTrack?.id != track.id || activeCpn != cpn) return@launch
                activeTracking = fetched
                if (!sentInitialPing && !fetched.playbackUrl.isNullOrBlank()) {
                    sentInitialPing = true
                    val clampedPos = LocalTelemetryRules.clampReportPositionMs(currentPos, fetched.ytDurationMs)
                    runCatching {
                        repository.reportPlaybackStart(
                            playbackUrl = fetched.playbackUrl,
                            cpn = cpn,
                            playlistId = playlistId,
                            session = session,
                            positionMs = clampedPos,
                            itag = null,
                        )
                    }
                    startHeartbeatLoop(track.id, cpn, fetched, session)
                }
            }
        }

        if (activeTracking != null && activeWatchedMs >= nextWatchtimeThresholdMs) {
            flushWatchtime(endPositionMs = lastKnownPositionMs, isFinal = false)
            nextWatchtimeStage++
            nextWatchtimeThresholdMs = if (nextWatchtimeStage < LocalTelemetryRules.WATCHTIME_MARKS_MS.size) {
                LocalTelemetryRules.WATCHTIME_MARKS_MS[nextWatchtimeStage]
            } else {
                activeWatchedMs + LocalTelemetryRules.WATCHTIME_INTERVAL_MS
            }
        }
    }

    fun onPlayStateChanged(playing: Boolean, positionMs: Long) {
        if (activeTrack == null) return
        lastKnownPositionMs = positionMs.coerceAtLeast(0L)
        if (isPlaying && !playing) {
            isPlaying = false
            flushWatchtime(endPositionMs = lastKnownPositionMs, isFinal = false)
            heartbeatJob?.cancel()
            heartbeatJob = null
        } else if (!isPlaying && playing) {
            isPlaying = true
            if (segmentStartMs <= 0L || lastKnownPositionMs < segmentStartMs) {
                segmentStartMs = lastKnownPositionMs
            }
            val tracking = activeTracking
            val session = activeSession
            val trackId = activeTrack?.id
            if (tracking != null && session != null && trackId != null) {
                startHeartbeatLoop(trackId, activeCpn, tracking, session)
            }
        }
    }

    fun onSeek(fromPositionMs: Long, toPositionMs: Long) {
        if (activeTrack == null) return
        if (isPlaying) {
            flushWatchtime(endPositionMs = fromPositionMs.coerceAtLeast(0L), isFinal = false)
        }
        segmentStartMs = toPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = segmentStartMs
    }

    fun flushFinal(endPositionMs: Long = lastKnownPositionMs) {
        trackingFetchJob?.cancel()
        trackingFetchJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (activeTrack != null && activeTracking != null && activeSession != null) {
            flushWatchtime(endPositionMs = endPositionMs.coerceAtLeast(0L), isFinal = true)
        }
        activeTrack = null
        activePlaylistId = null
        activeTracking = null
        activeSession = null
        activeCpn = ""
        activeWatchedMs = 0L
        isPlaying = false
        recordedLocalPlay = false
        fetchTrackingStarted = false
        sentInitialPing = false
    }

    private fun startHeartbeatLoop(
        trackId: String,
        cpn: String,
        tracking: LightweightPlaybackTracking,
        session: InnerTube.SessionSnapshot,
    ) {
        heartbeatJob?.cancel()
        if (tracking.watchtimeUrl.isNullOrBlank()) return
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && isPlaying && activeTrack?.id == trackId && activeCpn == cpn) {
                delay(LocalTelemetryRules.WATCHTIME_INTERVAL_MS)
                if (isPlaying && syncEnabled && activeTrack?.id == trackId && activeCpn == cpn) {
                    flushWatchtime(endPositionMs = lastKnownPositionMs, isFinal = false, explicitSession = session)
                }
            }
        }
    }

    private fun flushWatchtime(
        endPositionMs: Long,
        isFinal: Boolean,
        explicitSession: InnerTube.SessionSnapshot? = activeSession,
    ) {
        if (!syncEnabled) return
        val tracking = activeTracking ?: return
        val session = explicitSession ?: return
        val watchtimeUrl = tracking.watchtimeUrl?.takeIf { it.isNotBlank() } ?: return
        val cpn = activeCpn.takeIf { it.isNotBlank() } ?: return

        val clampedStart = LocalTelemetryRules.clampReportPositionMs(segmentStartMs, tracking.ytDurationMs)
        val clampedEnd = LocalTelemetryRules.clampReportPositionMs(endPositionMs, tracking.ytDurationMs)
            .coerceAtLeast(clampedStart)
        if (!isFinal && (clampedEnd - clampedStart) < MIN_SEGMENT_MS) return
        if (isFinal && (clampedEnd - clampedStart) <= 0L && activeWatchedMs <= 0L) return

        val rtMs = activeWatchedMs.coerceAtLeast((SystemClock.elapsedRealtime() - startedWallMs).coerceAtLeast(0L))
        segmentStartMs = clampedEnd

        scope.launch(Dispatchers.IO) {
            runCatching {
                repository.reportWatchtime(
                    watchtimeUrl = watchtimeUrl,
                    cpn = cpn,
                    startPositionMs = clampedStart,
                    endPositionMs = clampedEnd,
                    currentPositionMs = clampedEnd,
                    realElapsedMs = rtMs,
                    isFinal = isFinal,
                    itag = null,
                    session = session,
                )
            }
        }
    }

    fun release() {
        flushFinal(lastKnownPositionMs)
    }

    private companion object {
        const val MAX_POSITION_STEP_MS = 2_500L
        const val MIN_SEGMENT_MS = 1_000L
    }
}
