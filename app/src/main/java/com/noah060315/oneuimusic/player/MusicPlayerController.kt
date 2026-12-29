package com.noah060315.oneuimusic.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.metrolist.innertubex.extraction.PlayableStream
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.PremiumAccountDetector
import com.noah060315.oneuimusic.data.SongVersionFilter
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.data.model.AudioStreamInfo
import com.noah060315.oneuimusic.data.model.LyricsState
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class PlayerUiState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val audioFormatBadge: String = "",
    val audioStreamInfo: AudioStreamInfo = AudioStreamInfo(),
    val audioRoute: AudioRouteStatus = AudioRouteStatus(),
    val errorMessage: String? = null,
    val lyrics: LyricsState = LyricsState(),
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Coordinates stream extraction (`InnerTubeX`), local `MediaStore` playback, hardware audio route
 * detection, queue navigation (`QueueManager`), background playback (`PlaybackService` +
 * `MediaController`), lyrics, and smooth progress updates.
 */
@OptIn(UnstableApi::class)
class MusicPlayerController(
    private val context: Context,
    private val repository: InnerTubeMusicRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val audioRouteMonitor: AudioRouteMonitor,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PlayerUiState(audioRoute = audioRouteMonitor.status.value))
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val playbackReporter = PlaybackReporter(
        repository = repository,
        scope = scope,
    )
    private var activePlayable: PlayableStream? = null
    private var activePlaylistId: String? = null
    private var lastBaseFormatLabel: String = ""
    private var excludedClientsForCurrent = mutableSetOf<String>()
    private var retryCountForCurrent = 0
    private var resolveJob: Job? = null
    private var positionTickerJob: Job? = null
    private var lyricsJob: Job? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    init {
        bindBridgeCallbacks()
        scope.launch {
            audioRouteMonitor.status.collect { route ->
                _state.update { current ->
                    val updatedBadge = if (current.currentTrack != null) {
                        AudioRouteClassifier.combineFormatBadge(
                            baseFormat = lastBaseFormatLabel.ifBlank { current.currentTrack.qualityLabel },
                            route = route,
                        )
                    } else {
                        current.audioFormatBadge
                    }
                    current.copy(audioRoute = route, audioFormatBadge = updatedBadge)
                }
            }
        }
        scope.launch {
            combine(
                _state.map { it.currentTrack?.id }.distinctUntilChanged(),
                repository.accountState,
                preferencesRepository.preferences,
            ) { trackId, account, prefs ->
                val isLiked = when {
                    trackId == null -> false
                    account.isSignedIn -> trackId in account.library.likedSongIds
                    else -> prefs.likedTracks.any { it.id == trackId }
                }
                (trackId != null) to isLiked
            }.distinctUntilChanged().collect { (hasTrack, liked) ->
                PlaybackEngineBridge.updateActiveTrack(hasTrack)
                PlaybackEngineBridge.updateLikedState(liked)
            }
        }
    }

    fun bindBridgeCallbacks() {
        PlaybackEngineBridge.onIsPlayingChanged = { playing ->
            val pos = _state.value.positionMs
            _state.update { it.copy(isPlaying = playing, isBuffering = if (playing) false else it.isBuffering) }
            playbackReporter.onPlayStateChanged(playing, pos)
            if (playing) startPositionTicker() else stopPositionTicker()
        }
        PlaybackEngineBridge.onBufferingChanged = { buffering ->
            _state.update { it.copy(isBuffering = buffering) }
        }
        PlaybackEngineBridge.onPlaybackEnded = {
            scope.launch { handleTrackEnded() }
        }
        PlaybackEngineBridge.onPlaybackError = { error ->
            handlePlaybackError(error)
        }
        PlaybackEngineBridge.onSkipNextRequested = {
            skipNext()
        }
        PlaybackEngineBridge.onSkipPreviousRequested = {
            skipPrevious()
        }
        PlaybackEngineBridge.onToggleLikeRequested = {
            toggleLikeCurrentTrack()
        }
        PlaybackEngineBridge.onServiceStopping = {
            playbackReporter.flushFinal(_state.value.positionMs)
        }
    }

    fun toggleLikeCurrentTrack(onResult: ((likedNow: Boolean, error: String?) -> Unit)? = null) {
        val track = _state.value.currentTrack ?: return
        scope.launch {
            val account = repository.accountState.value
            if (account.isSignedIn) {
                val isLiked = track.id in account.library.likedSongIds
                val res = if (isLiked) repository.unlikeTrack(track) else repository.likeTrack(track)
                res.onSuccess {
                    val nowLiked = !isLiked
                    if (nowLiked) {
                        preferencesRepository.setTrackDisliked(track.id, false)
                    }
                    PlaybackEngineBridge.updateLikedState(nowLiked)
                    onResult?.invoke(nowLiked, null)
                }.onFailure { err ->
                    onResult?.invoke(isLiked, err.message ?: "Could not update like")
                }
            } else {
                val alreadyLiked = preferencesRepository.preferences.first().likedTracks.any { it.id == track.id }
                preferencesRepository.toggleLiked(track)
                val nowLiked = !alreadyLiked
                PlaybackEngineBridge.updateLikedState(nowLiked)
                onResult?.invoke(nowLiked, null)
            }
        }
    }

    private fun ensureServiceAndPlayer(): ExoPlayer? {
        PlaybackEngineBridge.exoPlayer?.let { return it }
        runCatching {
            val intent = Intent(context, PlaybackService::class.java)
            context.startService(intent)
        }
        if (controllerFuture == null) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            controllerFuture = MediaController.Builder(context, token).buildAsync()
        }
        return PlaybackEngineBridge.exoPlayer
    }

    private suspend fun awaitPlayer(): ExoPlayer? {
        ensureServiceAndPlayer()?.let { return it }
        return suspendCancellableCoroutine { cont ->
            val previous = PlaybackEngineBridge.onPlayerAttached
            PlaybackEngineBridge.onPlayerAttached = { player ->
                previous?.invoke(player)
                if (cont.isActive) cont.resume(player)
            }
            scope.launch {
                repeat(20) {
                    PlaybackEngineBridge.exoPlayer?.let { ready ->
                        if (cont.isActive) cont.resume(ready)
                        return@launch
                    }
                    delay(100)
                }
                if (cont.isActive) cont.resume(PlaybackEngineBridge.exoPlayer)
            }
        }
    }

    fun playMediaCard(item: MediaCardItem, fallbackQueue: List<MediaCardItem> = emptyList()) {
        scope.launch {
            _state.update { it.copy(isBuffering = true, errorMessage = null) }
            val prefs = preferencesRepository.preferences.first()
            val query = item.fallbackSearchQuery ?: item.title
            val resolvedTrack = when {
                !item.videoId.isNullOrBlank() -> Track(
                    id = item.videoId,
                    title = item.title,
                    artist = item.subtitle.substringBefore(" •").ifBlank { "YouTube Music" },
                    thumbnailUrl = item.thumbnailUrl,
                    qualityLabel = "",
                    musicVideoType = item.musicVideoType,
                )
                !item.playlistId.isNullOrBlank() -> {
                    val page = repository.loadPlaylist(item.playlistId).getOrNull()
                    if (page != null && page.tracks.isNotEmpty()) {
                        val tracks = SongVersionFilter.filterTracks(page.tracks, prefs.songVersionsOnly)
                        playTrack(tracks.first(), tracks, playlistId = item.playlistId)
                        return@launch
                    }
                    repository.resolveSearchPlayableTrack(query, songVersionsOnly = prefs.songVersionsOnly)
                }
                item.kind == MediaKind.ALBUM && !item.browseId.isNullOrBlank() -> {
                    val page = repository.loadAlbum(item.browseId).getOrNull()
                    if (page != null && page.tracks.isNotEmpty()) {
                        val tracks = SongVersionFilter.filterTracks(page.tracks, prefs.songVersionsOnly)
                        playTrack(tracks.first(), tracks, playlistId = item.playlistId)
                        return@launch
                    }
                    repository.resolveSearchPlayableTrack(query, songVersionsOnly = prefs.songVersionsOnly)
                }
                else -> repository.resolveSearchPlayableTrack(query, songVersionsOnly = prefs.songVersionsOnly)
            }

            if (resolvedTrack != null) {
                val queueTracks = fallbackQueue.mapNotNull { card ->
                    card.videoId?.let { vid ->
                        Track(
                            id = vid,
                            title = card.title,
                            artist = card.subtitle.substringBefore(" •").ifBlank { "YouTube Music" },
                            thumbnailUrl = card.thumbnailUrl,
                            musicVideoType = card.musicVideoType,
                        )
                    }
                }.ifEmpty { listOf(resolvedTrack) }
                playTrack(resolvedTrack, queueTracks)
            } else {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = "Could not load track right now. Check connection and try again.",
                    )
                }
            }
        }
    }

    fun playTrack(
        track: Track,
        queue: List<Track> = emptyList(),
        startPositionMs: Long = 0L,
        playlistId: String? = null,
    ) {
        playbackReporter.flushFinal(_state.value.positionMs)
        resolveJob?.cancel()
        lyricsJob?.cancel()
        excludedClientsForCurrent.clear()
        retryCountForCurrent = 0
        activePlayable = null
        activePlaylistId = if (track.isLocal) null else (playlistId ?: activePlaylistId.takeIf { queue.isEmpty() })
        lastBaseFormatLabel = track.qualityLabel

        val normalizedQueue = if (queue.isNotEmpty()) {
            if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        } else {
            val currentQueue = _state.value.queue
            if (currentQueue.any { it.id == track.id }) currentQueue else listOf(track)
        }
        val targetIndex = normalizedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val combinedBadge = AudioRouteClassifier.combineFormatBadge(
            baseFormat = track.qualityLabel,
            route = audioRouteMonitor.status.value,
        )

        _state.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                isPlaying = false,
                positionMs = startPositionMs,
                durationMs = (track.durationSeconds ?: 0).toLong() * 1000L,
                queue = normalizedQueue,
                currentIndex = targetIndex,
                audioFormatBadge = combinedBadge,
                audioStreamInfo = AudioStreamInfo(
                    formatLabel = track.qualityLabel,
                    mimeType = track.mimeType,
                    container = parseContainer(track.mimeType),
                    protocol = if (track.isLocal) "Local file" else "Streaming",
                    sourceLabel = if (track.isLocal) "On this device" else "YouTube Music",
                ),
                audioRoute = audioRouteMonitor.status.value,
                errorMessage = null,
                lyrics = if (track.isLocal) LyricsState() else LyricsState(isLoading = true),
            )
        }

        scope.launch { preferencesRepository.recordRecent(track) }

        if (track.isLocal) {
            resolveJob = scope.launch {
                val player = awaitPlayer()
                if (player == null) {
                    _state.update {
                        it.copy(isBuffering = false, errorMessage = "Audio engine unavailable")
                    }
                    return@launch
                }
                withContext(Dispatchers.Main.immediate) {
                    PlaybackEngineBridge.playLocal(context, player, track, startPositionMs)
                }
                _state.update {
                    it.copy(errorMessage = null)
                }
            }
            return
        }

        loadLyricsForVideo(track.id)

        val currentPlaylistId = activePlaylistId
        resolveJob = scope.launch {
            val prefs = preferencesRepository.preferences.first()
            var targetTrack = track
            if (prefs.songVersionsOnly && SongVersionFilter.isVideoVersion(track.musicVideoType, track.title)) {
                val songVersion = repository.resolveSongVersion(track)
                if (songVersion != null && songVersion.id != track.id) {
                    targetTrack = songVersion
                    _state.update { current ->
                        if (current.currentTrack?.id == track.id) {
                            val updatedQueue = current.queue.map { queued ->
                                if (queued.id == track.id) songVersion else queued
                            }
                            current.copy(
                                currentTrack = songVersion,
                                queue = updatedQueue,
                                durationMs = (songVersion.durationSeconds ?: 0).toLong() * 1000L,
                            )
                        } else {
                            current
                        }
                    }
                    loadLyricsForVideo(songVersion.id)
                }
            }

            resolveAndStart(targetTrack, prefs.audioQuality, startPositionMs)

            if (normalizedQueue.size <= 1) {
                val related = repository.loadWatchQueue(
                    videoId = targetTrack.id,
                    playlistId = currentPlaylistId,
                    songVersionsOnly = prefs.songVersionsOnly,
                )
                if (related.isNotEmpty()) {
                    _state.update { current ->
                        if (current.currentTrack?.id == targetTrack.id) {
                            val merged = (listOf(targetTrack) + related.filterNot { it.id == targetTrack.id }).distinctBy { it.id }
                            current.copy(queue = merged, currentIndex = 0)
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    private suspend fun resolveAndStart(
        track: Track,
        quality: PreferredAudioQuality,
        startPositionMs: Long,
    ) {
        try {
            val playable = repository.resolveStream(
                videoId = track.id,
                quality = quality,
                excludedClients = excludedClientsForCurrent,
            )
            activePlayable = playable

            val baseFormat = buildFormatBadge(playable)
            lastBaseFormatLabel = baseFormat
            val route = audioRouteMonitor.status.value
            val formatLabel = AudioRouteClassifier.combineFormatBadge(baseFormat, route)
            val player = awaitPlayer()
            if (player == null) {
                _state.update {
                    it.copy(isBuffering = false, errorMessage = "Audio engine unavailable")
                }
                return
            }

            withContext(Dispatchers.Main.immediate) {
                PlaybackEngineBridge.playStream(player, track, playable, startPositionMs)
            }

            playbackReporter.onStreamStarted(
                videoId = track.id,
                playable = playable,
                playlistId = activePlaylistId,
                startPositionMs = startPositionMs,
            )

            val streamInfo = buildStreamInfo(playable, baseFormat)
            if (PremiumAccountDetector.isPremiumStreamFormat(streamInfo.itag, streamInfo.bitrateKbps)) {
                repository.markAccountPremiumConfirmed()
            }
            _state.update {
                it.copy(
                    audioFormatBadge = formatLabel,
                    audioStreamInfo = streamInfo,
                    audioRoute = route,
                    currentTrack = it.currentTrack?.copy(qualityLabel = baseFormat),
                    errorMessage = null,
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Unable to stream track (${e.message?.take(60) ?: "network error"})",
                )
            }
        }
    }

    private fun parseContainer(mimeType: String?): String? {
        val raw = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return when {
            raw.isEmpty() -> null
            raw.contains("webm") -> "WebM"
            raw.contains("mp4") || raw.contains("m4a") -> "MP4 / M4A"
            raw.contains("mpeg") -> "MP3"
            raw.contains("flac") -> "FLAC"
            raw.contains("ogg") -> "Ogg"
            raw.contains("wav") || raw.contains("x-wav") -> "WAV"
            raw.contains("aac") -> "AAC"
            else -> raw.substringAfter('/').uppercase()
        }
    }

    private fun buildStreamInfo(playable: PlayableStream, baseFormat: String): AudioStreamInfo {
        val stream = playable.stream
        val protocol = when (playable) {
            is PlayableStream.Sabr -> "SABR adaptive"
            is PlayableStream.Hls -> "HLS live"
            is PlayableStream.Direct -> "Direct HTTP"
            else -> "Streaming"
        }
        return AudioStreamInfo(
            formatLabel = baseFormat,
            codec = stream.codecs?.takeIf { it.isNotBlank() },
            container = parseContainer(stream.mimeType),
            mimeType = stream.mimeType?.takeIf { it.isNotBlank() },
            bitrateKbps = stream.bitrate?.div(1000)?.takeIf { it > 0 },
            sampleRateHz = stream.sampleRate?.takeIf { it > 0 },
            channelCount = null,
            loudnessDb = stream.loudnessDb ?: stream.perceptualLoudnessDb,
            contentLengthBytes = stream.contentLengthBytes?.takeIf { it > 0L },
            itag = stream.itag.takeIf { it > 0 },
            protocol = protocol,
            sourceLabel = "YouTube Music",
            clientName = stream.clientName?.takeIf { it.isNotBlank() },
        )
    }

    private fun buildFormatBadge(playable: PlayableStream): String {
        val stream = playable.stream
        val codec = stream.codecs?.lowercase().orEmpty()
        val bitrateKbps = stream.bitrate?.div(1000)?.takeIf { it > 0 }
        return when {
            codec.contains("ec-3") || codec.contains("ac-3") -> "Dolby Atmos"
            codec.contains("opus") && bitrateKbps != null -> "Opus ${bitrateKbps}k"
            codec.contains("opus") -> "Opus"
            codec.contains("mp4a") && bitrateKbps != null -> "AAC ${bitrateKbps}k"
            bitrateKbps != null && bitrateKbps >= 192 -> "Hi-Res ${bitrateKbps}k"
            bitrateKbps != null -> "${bitrateKbps}k"
            playable is PlayableStream.Sabr -> "SABR Audio"
            playable is PlayableStream.Hls -> "HLS Live"
            else -> "System Audio"
        }
    }

    fun reloadCurrentStreamQuality(newQuality: PreferredAudioQuality) {
        val current = _state.value
        val activeTrack = current.currentTrack ?: return
        if (activeTrack.isLocal) return
        val resumePosMs = PlaybackEngineBridge.exoPlayer?.currentPosition?.coerceAtLeast(0L)
            ?: current.positionMs
        excludedClientsForCurrent.clear()
        retryCountForCurrent = 0
        resolveJob?.cancel()
        _state.update { it.copy(isBuffering = true, errorMessage = null) }
        resolveJob = scope.launch {
            resolveAndStart(activeTrack, newQuality, resumePosMs)
        }
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val current = _state.value
        val activeTrack = current.currentTrack
        val playable = activePlayable
        if (activeTrack != null && !activeTrack.isLocal && playable != null && retryCountForCurrent < 2) {
            retryCountForCurrent++
            excludedClientsForCurrent += playable.stream.profileId
            resolveJob?.cancel()
            resolveJob = scope.launch {
                val prefs = preferencesRepository.preferences.first()
                resolveAndStart(activeTrack, prefs.audioQuality, current.positionMs)
            }
        } else {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Playback failed: ${error.errorCodeName}",
                )
            }
        }
    }

    fun togglePlayPause() {
        if (_state.value.currentTrack == null) return
        val player = ensureServiceAndPlayer() ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun skipNext() {
        val current = _state.value
        if (current.currentTrack == null || current.queue.isEmpty()) return
        val nextIdx = QueueManager.nextIndex(
            currentIndex = current.currentIndex,
            size = current.queue.size,
            shuffle = current.shuffleEnabled,
            repeatMode = current.repeatMode,
            manualSkip = true,
        ) ?: return
        playTrack(current.queue[nextIdx], current.queue)
    }

    fun skipPrevious() {
        val current = _state.value
        if (current.currentTrack == null || current.queue.isEmpty()) return
        val prevIdx = QueueManager.previousIndex(
            currentIndex = current.currentIndex,
            size = current.queue.size,
            positionMs = current.positionMs,
            repeatMode = current.repeatMode,
        ) ?: return
        if (prevIdx == current.currentIndex && current.positionMs > 3_000L) {
            seekTo(0L)
        } else {
            playTrack(current.queue[prevIdx], current.queue)
        }
    }

    fun seekTo(positionMs: Long) {
        val current = _state.value
        val activeTrack = current.currentTrack ?: return
        val clamped = positionMs.coerceIn(0L, current.durationMs.coerceAtLeast(1L))
        if (!activeTrack.isLocal) {
            playbackReporter.onSeek(fromPositionMs = current.positionMs, toPositionMs = clamped)
        }
        _state.update { it.copy(positionMs = clamped) }

        val playable = activePlayable
        val player = PlaybackEngineBridge.exoPlayer ?: return
        if (playable is PlayableStream.Sabr) {
            // SABR seeks by restarting the segmented flow from the requested timestamp.
            PlaybackEngineBridge.playStream(player, activeTrack, playable, clamped)
        } else {
            player.seekTo(clamped)
        }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { current ->
            val next = when (current.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            current.copy(repeatMode = next)
        }
    }

    fun loadLyricsForCurrent() {
        val activeTrack = _state.value.currentTrack ?: return
        if (activeTrack.isLocal) return
        loadLyricsForVideo(activeTrack.id)
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun loadLyricsForVideo(videoId: String) {
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            _state.update { it.copy(lyrics = LyricsState(isLoading = true)) }
            val result = repository.loadLyrics(videoId)
            _state.update { current ->
                if (current.currentTrack?.id == videoId) {
                    current.copy(lyrics = result)
                } else {
                    current
                }
            }
        }
    }

    private fun handleTrackEnded() {
        val current = _state.value
        playbackReporter.flushFinal(current.durationMs.takeIf { it > 0L } ?: current.positionMs)
        val nextIdx = QueueManager.nextIndex(
            currentIndex = current.currentIndex,
            size = current.queue.size,
            shuffle = current.shuffleEnabled,
            repeatMode = current.repeatMode,
            manualSkip = false,
        )
        if (nextIdx != null && current.queue.isNotEmpty()) {
            playTrack(current.queue[nextIdx], current.queue)
        } else {
            _state.update { it.copy(isPlaying = false, positionMs = 0L) }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = PlaybackEngineBridge.exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    val fmt = player.audioFormat
                    playbackReporter.onPositionUpdated(pos)
                    _state.update { current ->
                        val enrichedInfo = if (fmt != null) {
                            current.audioStreamInfo.copy(
                                codec = current.audioStreamInfo.codec ?: fmt.codecs?.takeIf { it.isNotBlank() },
                                mimeType = current.audioStreamInfo.mimeType ?: fmt.sampleMimeType?.takeIf { it.isNotBlank() },
                                container = current.audioStreamInfo.container ?: parseContainer(fmt.sampleMimeType),
                                bitrateKbps = current.audioStreamInfo.bitrateKbps
                                    ?: fmt.bitrate.takeIf { it > 0 }?.div(1000),
                                sampleRateHz = current.audioStreamInfo.sampleRateHz
                                    ?: fmt.sampleRate.takeIf { it > 0 },
                                channelCount = fmt.channelCount.takeIf { it > 0 }
                                    ?: current.audioStreamInfo.channelCount,
                            )
                        } else {
                            current.audioStreamInfo
                        }
                        current.copy(
                            positionMs = pos,
                            durationMs = dur,
                            audioStreamInfo = enrichedInfo,
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun release() {
        playbackReporter.release()
        resolveJob?.cancel()
        positionTickerJob?.cancel()
        lyricsJob?.cancel()
        controllerFuture?.let { future ->
            runCatching { MediaController.releaseFuture(future) }
        }
        controllerFuture = null
    }
}
