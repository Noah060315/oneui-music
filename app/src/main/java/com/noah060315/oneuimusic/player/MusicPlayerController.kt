package com.noah060315.oneuimusic.player

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.innertubex.extraction.PlayableStream
import com.metrolist.innertubex.pages.PageContinuation
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import android.net.Uri
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.PremiumAccountDetector
import com.noah060315.oneuimusic.data.SongVersionFilter
import java.io.File
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.data.local.LocalMatchOverrideEntity
import com.noah060315.oneuimusic.data.local.LocalResolverDao
import com.noah060315.oneuimusic.data.local.LocalTrackEntity
import com.noah060315.oneuimusic.data.local.LocalTrackMatcher
import com.noah060315.oneuimusic.data.local.LocalTrackMatcher.toCandidate
import com.noah060315.oneuimusic.data.model.AudioStreamInfo
import com.noah060315.oneuimusic.data.model.DirectMultichannelStatus
import com.noah060315.oneuimusic.data.model.LyricsState
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.PersistedPlaybackState
import com.noah060315.oneuimusic.data.model.PlaybackSourceState
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.AdaptivePalette
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import com.noah060315.oneuimusic.ui.components.ArtworkPaletteExtractor
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs

data class PlayerUiState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val ytMetadataDurationMs: Long = 0L,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val autoplayEnabled: Boolean = true,
    val isLoadingAutoplay: Boolean = false,
    val autoplayTrackIds: Set<String> = emptySet(),
    val audioEffectsConfig: AudioEffectsConfig = AudioEffectsConfig(),
    val audioEffectsStatus: AudioEffectsHardwareStatus = AudioEffectsHardwareStatus(),
    val audioFormatBadge: String = "",
    val audioStreamInfo: AudioStreamInfo = AudioStreamInfo(),
    val audioRoute: AudioRouteStatus = AudioRouteStatus(),
    val playbackSourceState: PlaybackSourceState = PlaybackSourceState(),
    val directMultichannelStatus: DirectMultichannelStatus = DirectMultichannelStatus(),
    val adaptivePalette: AdaptivePalette = AdaptivePalette.BLANK_BLACK,
    val isLyricsTimingDrifted: Boolean = false,
    val errorMessage: String? = null,
    val lyrics: LyricsState = LyricsState(),
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Coordinates metadata-driven local-first audio resolution, InnerTubeX stream extraction,
 * foreground [PlaybackService] lifecycle with platform MediaSession controls, instant playlist playback,
 * dynamic autoplay, lyrics with drift guard, telemetry reporting, and predictive artwork prefetching.
 */
@OptIn(UnstableApi::class)
class MusicPlayerController(
    private val context: Context,
    private val repository: InnerTubeMusicRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val audioRouteMonitor: AudioRouteMonitor,
    private val audioEffectsController: SamsungAudioEffectsController,
    private val localResolverDao: LocalResolverDao,
    private val directMultichannelMonitor: DirectMultichannelMonitor,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(
        PlayerUiState(
            audioRoute = audioRouteMonitor.status.value,
            directMultichannelStatus = directMultichannelMonitor.status.value,
        ),
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val playbackReporter = PlaybackReporter(
        repository = repository,
        scope = scope,
    )
    private val localTelemetryReporter = LocalPlaybackTelemetryReporter(
        repository = repository,
        localResolverDao = localResolverDao,
        scope = scope,
    )
    private val transitionTracker = PlaybackTransitionTracker()

    @Volatile
    private var latestPreferences: UserPreferences = UserPreferences()

    fun latestPreferencesSnapshot(): UserPreferences = latestPreferences
    private var activePlayable: PlayableStream? = null

    @Volatile
    private var activeLocalUri: String? = null

    @Volatile
    private var activeIsLocalRouted: Boolean = false
    private var activePlaylistId: String? = null
    private var queueContinuation: PageContinuation? = null
    private var queueRadioPlaylistId: String? = null
    private var lastBaseFormatLabel: String = ""
    private var excludedClientsForCurrent = mutableSetOf<String>()
    private var retryCountForCurrent = 0
    private var mediaCardJob: Job? = null
    private var playlistPaginationJob: Job? = null
    private var resolveJob: Job? = null
    private var autoplayJob: Job? = null
    private var preloadNextJob: Job? = null

    @Volatile
    private var preloadingVideoId: String? = null
    private var positionTickerJob: Job? = null
    private var lyricsJob: Job? = null
    private var isServiceBound: Boolean = false
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isServiceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isServiceBound = false
        }
    }
    private val songVersionCache = LinkedHashMap<String, Track>(32, 0.75f, true)
    private val persistenceMutex = Mutex()

    @Volatile
    private var lastPersistedAtMs: Long = 0L

    @Volatile
    private var hasRestoredPlaybackState: Boolean = false

    @Volatile
    private var hasWarnedNotificationsDisabled: Boolean = false

    var onWidgetStateDirty: ((PlayerUiState) -> Unit)? = null
    var onNotice: ((String) -> Unit)? = null

    init {
        bindBridgeCallbacks()
        restorePersistedPlaybackIfIdle()
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                latestPreferences = prefs
                localTelemetryReporter.updateSyncEnabled(prefs.syncLocalPlaysToYouTube)
                PlaybackEngineBridge.updatePlaybackPolicy(
                    backgroundEnabled = prefs.backgroundPlaybackEnabled,
                    lockScreenEnabled = prefs.lockScreenPlayerEnabled,
                )
                _state.update { current ->
                    current.copy(
                        autoplayEnabled = prefs.autoplayEnabled,
                        audioEffectsConfig = prefs.audioEffectsConfig,
                    )
                }
                PlaybackEngineBridge.exoPlayer?.let { player ->
                    audioEffectsController.attachToPlayer(player, prefs.audioEffectsConfig)
                }
                if (prefs.autoplayEnabled) {
                    val cur = _state.value
                    val track = cur.currentTrack
                    if (track != null && !track.isLocal) {
                        maybeExtendDynamicQueue(generation = -1L, force = false)
                    }
                }
            }
        }
        scope.launch {
            audioEffectsController.status.collect { fxStatus ->
                _state.update { it.copy(audioEffectsStatus = fxStatus) }
            }
        }
        scope.launch {
            directMultichannelMonitor.status.collect { dmStatus ->
                _state.update { it.copy(directMultichannelStatus = dmStatus) }
            }
        }
        scope.launch {
            audioRouteMonitor.status.collect { route ->
                _state.update { current ->
                    current.copy(audioRoute = route)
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
        scope.launch {
            _state
                .map { it.currentTrack?.thumbnailUrl }
                .distinctUntilChanged()
                .collect { thumbnailUrl ->
                    if (thumbnailUrl.isNullOrBlank()) {
                        _state.update { it.copy(adaptivePalette = AdaptivePalette.BLANK_BLACK) }
                        return@collect
                    }
                    ArtworkPaletteExtractor.cached(thumbnailUrl)?.let { cached ->
                        _state.update { it.copy(adaptivePalette = cached) }
                        return@collect
                    }
                    // Retain previous track's palette while the new one computes so background never flashes black.
                    val extracted = ArtworkPaletteExtractor.extract(context, thumbnailUrl)
                    if (_state.value.currentTrack?.thumbnailUrl == thumbnailUrl) {
                        _state.update { it.copy(adaptivePalette = extracted) }
                    }
                }
        }
    }

    private fun notifyWidgetUpdated() {
        onWidgetStateDirty?.invoke(_state.value)
    }

    private fun syncPlaybackOrderBridge() {
        val current = _state.value
        PlaybackEngineBridge.updatePlaybackOrder(current.shuffleEnabled, current.repeatMode)
        notifyWidgetUpdated()
        persistPlaybackState(force = true)
    }

    fun bindBridgeCallbacks() {
        PlaybackEngineBridge.onIsPlayingChanged = { playing ->
            if (!transitionTracker.isLoadedCurrent()) {
                if (!playing) {
                    _state.update { it.copy(isPlaying = false, isBuffering = transitionTracker.isResolving) }
                    stopPositionTicker()
                    notifyWidgetUpdated()
                }
            } else {
                val pos = _state.value.positionMs
                _state.update {
                    it.copy(
                        isPlaying = playing,
                        isBuffering = if (playing) false else transitionTracker.effectiveBuffering(it.isBuffering),
                    )
                }
                if (activeIsLocalRouted) {
                    localTelemetryReporter.onPlayStateChanged(playing, pos)
                } else {
                    playbackReporter.onPlayStateChanged(playing, pos)
                }
                persistPlaybackState(force = !playing)
                if (playing) startPositionTicker() else stopPositionTicker()
                notifyWidgetUpdated()
            }
        }
        PlaybackEngineBridge.onBufferingChanged = { buffering ->
            _state.update { it.copy(isBuffering = transitionTracker.effectiveBuffering(buffering)) }
        }
        PlaybackEngineBridge.onAudioDurationReady = { readyDurationMs ->
            if (readyDurationMs > 0L) {
                _state.update { current ->
                    val drifted = isTimingDrifted(
                        isLocal = current.playbackSourceState.isLocal,
                        playerDurationMs = readyDurationMs,
                        ytDurationMs = current.ytMetadataDurationMs,
                    )
                    current.copy(
                        durationMs = readyDurationMs,
                        isLyricsTimingDrifted = drifted,
                    )
                }
            }
        }
        PlaybackEngineBridge.onLocalFallbackToStream = { _, _ ->
            val currentTrack = _state.value.currentTrack
            if (currentTrack != null && activeIsLocalRouted) {
                PlaybackEngineBridge.sessionStreamOnlyVideoIds.add(currentTrack.id)
                scope.launch(Dispatchers.Main.immediate) {
                    onNotice?.invoke("Local file unavailable — switched to stream")
                    if (_state.value.currentTrack?.id == currentTrack.id) {
                        playTrack(
                            track = currentTrack,
                            queue = _state.value.queue,
                            startPositionMs = _state.value.positionMs,
                        )
                    }
                }
            }
        }
        PlaybackEngineBridge.onPlaybackEnded = {
            if (transitionTracker.isLoadedCurrent()) {
                scope.launch { handleTrackEnded() }
            }
        }
        PlaybackEngineBridge.onPlaybackError = { error ->
            if (transitionTracker.isLoadedCurrent()) {
                handlePlaybackError(error)
            }
        }
        PlaybackEngineBridge.onSkipNextRequested = { skipNext() }
        PlaybackEngineBridge.onSkipPreviousRequested = { skipPrevious() }
        PlaybackEngineBridge.onSeekToRequested = { posMs -> seekTo(posMs) }
        PlaybackEngineBridge.onResumeRequested = { togglePlayPause() }
        PlaybackEngineBridge.onToggleLikeRequested = { toggleLikeCurrentTrack() }
        PlaybackEngineBridge.onCyclePlaybackOrderRequested = { cyclePlaybackOrder() }
        PlaybackEngineBridge.onSetShuffleRequested = { enabled -> setShuffleEnabled(enabled) }
        PlaybackEngineBridge.onSetRepeatRequested = { mode -> setRepeatMode(mode) }
        PlaybackEngineBridge.onServiceStopping = {
            playbackReporter.flushFinal(_state.value.positionMs)
            localTelemetryReporter.flushFinal(_state.value.positionMs)
            flushPersistedPlaybackState()
        }
        PlaybackEngineBridge.exoPlayer?.let { player ->
            audioEffectsController.attachToPlayer(player, latestPreferences.audioEffectsConfig)
        }
    }

    fun toggleLikeCurrentTrack(onResult: ((likedNow: Boolean, error: String?) -> Unit)? = null) {
        val track = _state.value.currentTrack ?: return
        scope.launch {
            val account = repository.accountState.value
            if (account.isSignedIn) {
                val isLiked = track.id in account.library.likedSongIds
                PlaybackEngineBridge.updateLikedState(!isLiked)
                val res = if (isLiked) repository.unlikeTrack(track) else repository.likeTrack(track)
                res.onSuccess {
                    val nowLiked = !isLiked
                    if (nowLiked) {
                        preferencesRepository.setTrackDisliked(track.id, false)
                    }
                    PlaybackEngineBridge.updateLikedState(nowLiked)
                    onResult?.invoke(nowLiked, null)
                }.onFailure { err ->
                    PlaybackEngineBridge.updateLikedState(isLiked)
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

    private fun stopCurrentAudioImmediately() {
        stopPositionTicker()
        val player = PlaybackEngineBridge.exoPlayer ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            PlaybackEngineBridge.stopCurrent(player)
        } else {
            scope.launch(Dispatchers.Main.immediate) {
                PlaybackEngineBridge.exoPlayer?.let { PlaybackEngineBridge.stopCurrent(it) }
            }
        }
    }

    private fun ensureServiceAndPlayer(): ExoPlayer? {
        val serviceIntent = Intent(context, PlaybackService::class.java)
        runCatching {
            context.startService(serviceIntent)
        }
        if (!isServiceBound) {
            runCatching {
                isServiceBound = context.bindService(
                    serviceIntent,
                    serviceConnection,
                    Context.BIND_AUTO_CREATE,
                )
            }
        }
        return PlaybackEngineBridge.exoPlayer
    }

    private fun checkNotificationsAvailableOnce() {
        if (hasWarnedNotificationsDisabled) return
        val enabled = runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
            .getOrDefault(true)
        val channelBlocked = if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java)
                val channel = nm?.getNotificationChannel(PlaybackService.NOTIFICATION_CHANNEL_ID)
                channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE
            }.getOrDefault(false)
        } else {
            false
        }
        if (!enabled || channelBlocked) {
            hasWarnedNotificationsDisabled = true
            onNotice?.invoke("Turn on notifications in Settings to show playback controls")
        }
    }

    private suspend fun awaitPlayer(): ExoPlayer? {
        ensureServiceAndPlayer()?.let { return it }
        return suspendCancellableCoroutine { cont ->
            val previous = PlaybackEngineBridge.onPlayerAttached
            lateinit var listener: (ExoPlayer) -> Unit
            listener = { player ->
                previous?.invoke(player)
                if (PlaybackEngineBridge.onPlayerAttached === listener) {
                    PlaybackEngineBridge.onPlayerAttached = previous
                }
                if (cont.isActive) cont.resume(player)
            }
            PlaybackEngineBridge.onPlayerAttached = listener
            val pollJob = scope.launch {
                repeat(80) {
                    PlaybackEngineBridge.exoPlayer?.let { ready ->
                        if (PlaybackEngineBridge.onPlayerAttached === listener) {
                            PlaybackEngineBridge.onPlayerAttached = previous
                        }
                        if (cont.isActive) cont.resume(ready)
                        return@launch
                    }
                    delay(25L)
                }
                if (PlaybackEngineBridge.onPlayerAttached === listener) {
                    PlaybackEngineBridge.onPlayerAttached = previous
                }
                if (cont.isActive) cont.resume(PlaybackEngineBridge.exoPlayer)
            }
            cont.invokeOnCancellation {
                pollJob.cancel()
                if (PlaybackEngineBridge.onPlayerAttached === listener) {
                    PlaybackEngineBridge.onPlayerAttached = previous
                }
            }
        }
    }

    fun playMediaCard(item: MediaCardItem, fallbackQueue: List<MediaCardItem> = emptyList()) {
        mediaCardJob?.cancel()
        if (!item.videoId.isNullOrBlank()) {
            val resolvedTrack = Track(
                id = item.videoId,
                title = item.title,
                artist = item.subtitle.substringBefore(" •").ifBlank { "YouTube Music" },
                album = item.albumTitle,
                albumId = item.albumId,
                thumbnailUrl = item.thumbnailUrl,
                qualityLabel = "",
                musicVideoType = item.musicVideoType,
                artists = item.resolvedArtists(),
            )
            val queueTracks = fallbackQueue.mapNotNull { card ->
                card.videoId?.let { vid ->
                    Track(
                        id = vid,
                        title = card.title,
                        artist = card.subtitle.substringBefore(" •").ifBlank { "YouTube Music" },
                        album = card.albumTitle,
                        albumId = card.albumId,
                        thumbnailUrl = card.thumbnailUrl,
                        musicVideoType = card.musicVideoType,
                        artists = card.resolvedArtists(),
                    )
                }
            }.ifEmpty { listOf(resolvedTrack) }
            playTrack(resolvedTrack, queueTracks)
            return
        }

        // Stop currently playing audio immediately when switching to a playlist/album/mix
        resolveJob?.cancel()
        playlistPaginationJob?.cancel()
        transitionTracker.beginTransition()
        stopCurrentAudioImmediately()
        _state.update { it.copy(isPlaying = false, isBuffering = true, errorMessage = null) }
        notifyWidgetUpdated()

        val resolvedPlaylistId = when {
            item.playlistId?.equals("LM", ignoreCase = true) == true -> "LM"
            item.browseId?.equals("VLLM", ignoreCase = true) == true -> "LM"
            !item.playlistId.isNullOrBlank() -> item.playlistId
            item.browseId?.startsWith("VL") == true -> item.browseId.removePrefix("VL")
            else -> null
        }
        if (!resolvedPlaylistId.isNullOrBlank()) {
            playPlaylistImmediate(playlistId = resolvedPlaylistId, shuffle = false)
            return
        }

        mediaCardJob = scope.launch {
            val prefs = latestPreferences
            val query = item.fallbackSearchQuery ?: item.title
            val resolvedTrack = when {
                item.kind == MediaKind.ALBUM && !item.browseId.isNullOrBlank() -> {
                    val page = repository.loadAlbum(item.browseId).getOrNull()
                    if (page != null && page.tracks.isNotEmpty()) {
                        playTrack(page.tracks.first(), page.tracks, playlistId = item.playlistId)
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
                            artists = card.resolvedArtists(),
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

    /**
     * Fetches ONLY page 1 of a playlist (including 1,500+ Liked Songs) and starts playback
     * immediately, while paginating remaining continuations on `Dispatchers.IO` into the queue.
     */
    fun playPlaylistImmediate(playlistId: String, shuffle: Boolean = false) {
        val cleanId = if (playlistId.equals("VLLM", ignoreCase = true) || playlistId.equals("LM", ignoreCase = true)) {
            "LM"
        } else {
            playlistId.removePrefix("VL")
        }
        mediaCardJob?.cancel()
        playlistPaginationJob?.cancel()
        resolveJob?.cancel()
        transitionTracker.beginTransition()
        stopCurrentAudioImmediately()
        _state.update { it.copy(isPlaying = false, isBuffering = true, errorMessage = null) }
        notifyWidgetUpdated()

        mediaCardJob = scope.launch {
            val firstPageResult = repository.loadPlaylistFirstPage(cleanId)
            val firstPage = firstPageResult.getOrNull()
            if (firstPage == null || firstPage.tracks.isEmpty()) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = firstPageResult.exceptionOrNull()?.message ?: "Could not load playlist",
                    )
                }
                return@launch
            }
            val initialQueue = if (shuffle) firstPage.tracks.shuffled() else firstPage.tracks
            if (shuffle) {
                setShuffleEnabled(true)
            }
            playTrack(initialQueue.first(), initialQueue, playlistId = cleanId)

            val initialToken = firstPage.continuationToken
            if (!initialToken.isNullOrBlank()) {
                val activeGenerationId = cleanId
                playlistPaginationJob = scope.launch(Dispatchers.IO) {
                    var nextToken: String? = initialToken
                    var nextVisitor: String? = firstPage.continuationVisitorData
                    val seenTokens = mutableSetOf<String>()
                    var pageCount = 1
                    while (!nextToken.isNullOrBlank() && pageCount < MAX_PLAYLIST_PAGES && isActive) {
                        if (!seenTokens.add(nextToken)) break
                        if (activePlaylistId != activeGenerationId) break
                        val batch = repository.loadPlaylistContinuationPage(
                            token = nextToken,
                            visitorData = nextVisitor,
                        ).getOrNull() ?: break
                        if (batch.tracks.isEmpty()) break
                        _state.update { current ->
                            if (activePlaylistId != activeGenerationId) {
                                current
                            } else {
                                val existingIds = current.queue.mapTo(mutableSetOf()) { it.id }
                                val unique = batch.tracks.filter { it.id !in existingIds }
                                if (unique.isEmpty()) {
                                    current
                                } else {
                                    val appended = if (shuffle) unique.shuffled() else unique
                                    current.copy(queue = current.queue + appended)
                                }
                            }
                        }
                        nextToken = batch.nextToken
                        nextVisitor = batch.nextVisitorData
                        pageCount++
                    }
                }
            }
        }
    }

    fun playNext(track: Track) {
        _state.update { current ->
            if (current.queue.isEmpty() || current.currentTrack == null) {
                return@update current
            }
            val filtered = current.queue.filterNot { it.id == track.id && it.id != current.currentTrack.id }
            val activeIdx = filtered.indexOfFirst { it.id == current.currentTrack.id }.coerceAtLeast(0)
            val insertAt = (activeIdx + 1).coerceAtMost(filtered.size)
            val mutable = filtered.toMutableList()
            mutable.add(insertAt, track)
            current.copy(queue = mutable, currentIndex = activeIdx)
        }
        val state = _state.value
        if (state.currentTrack == null) {
            playTrack(track, listOf(track))
        } else {
            ArtworkCache.prefetchQueueNeighbors(context, state.queue, state.currentIndex)
            onNotice?.invoke("Playing next: ${track.title}")
            notifyWidgetUpdated()
        }
    }

    fun addToQueue(track: Track) {
        val hadTrack = _state.value.currentTrack != null
        if (!hadTrack) {
            playTrack(track, listOf(track))
            return
        }
        _state.update { current ->
            if (current.queue.any { it.id == track.id }) {
                current
            } else {
                current.copy(queue = current.queue + track)
            }
        }
        onNotice?.invoke("Added to queue: ${track.title}")
        notifyWidgetUpdated()
    }

    fun playTrack(
        track: Track,
        queue: List<Track> = emptyList(),
        startPositionMs: Long = 0L,
        playlistId: String? = null,
    ) {
        playbackReporter.flushFinal(_state.value.positionMs)
        localTelemetryReporter.flushFinal(_state.value.positionMs)
        mediaCardJob?.cancel()
        resolveJob?.cancel()
        lyricsJob?.cancel()
        if (preloadingVideoId != track.id) {
            preloadNextJob?.cancel()
            preloadNextJob = null
            preloadingVideoId = null
        }

        val generation = transitionTracker.beginTransition()
        PlaybackEngineBridge.lastKnownPositionMs = startPositionMs.coerceAtLeast(0L)
        PlaybackEngineBridge.updateCurrentTrack(track)
        stopCurrentAudioImmediately()
        ensureServiceAndPlayer()
        checkNotificationsAvailableOnce()

        excludedClientsForCurrent.clear()
        retryCountForCurrent = 0
        activePlayable = null
        activeLocalUri = null
        activeIsLocalRouted = false
        activePlaylistId = if (track.isLocal) null else (playlistId ?: activePlaylistId.takeIf { queue.isEmpty() })
        lastBaseFormatLabel = track.qualityLabel

        val normalizedQueue = if (queue.isNotEmpty()) {
            if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        } else {
            val currentQueue = _state.value.queue
            if (currentQueue.any { it.id == track.id }) currentQueue else listOf(track)
        }
        val replacedQueueContext = queue.isNotEmpty() || _state.value.queue.none { it.id == track.id }
        if (replacedQueueContext) {
            autoplayJob?.cancel()
            autoplayJob = null
            queueContinuation = null
            queueRadioPlaylistId = activePlaylistId
        }
        val targetIndex = normalizedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val ytMetaDurMs = (track.durationSeconds ?: 0).toLong() * 1000L

        _state.update {
            it.copy(
                currentTrack = track,
                isBuffering = true,
                isPlaying = false,
                positionMs = startPositionMs,
                durationMs = ytMetaDurMs,
                ytMetadataDurationMs = ytMetaDurMs,
                queue = normalizedQueue,
                currentIndex = targetIndex,
                autoplayTrackIds = if (replacedQueueContext) emptySet() else it.autoplayTrackIds,
                isLoadingAutoplay = false,
                audioFormatBadge = if (track.isLocal) "LOCAL" else "STREAM",
                audioStreamInfo = AudioStreamInfo(
                    formatLabel = track.qualityLabel,
                    mimeType = track.mimeType,
                    container = parseContainer(track.mimeType),
                    protocol = if (track.isLocal) "Local file" else "Streaming",
                    sourceLabel = if (track.isLocal) "On this device" else "YouTube Music",
                ),
                playbackSourceState = PlaybackSourceState(
                    isLocal = track.isLocal,
                    contentUri = track.localUri,
                ),
                isLyricsTimingDrifted = false,
                audioRoute = audioRouteMonitor.status.value,
                errorMessage = null,
                lyrics = if (track.isLocal) LyricsState() else LyricsState(isLoading = true),
            )
        }
        ArtworkCache.prefetchQueueNeighbors(context, normalizedQueue, targetIndex)
        notifyWidgetUpdated()
        persistPlaybackState(force = true)

        scope.launch { preferencesRepository.recordRecent(track) }

        if (track.isLocal) {
            resolveJob = scope.launch {
                val player = awaitPlayer()
                if (!transitionTracker.isCurrent(generation)) return@launch
                if (player == null) {
                    if (transitionTracker.markFailed(generation)) {
                        _state.update { it.copy(isBuffering = false, errorMessage = "Audio engine unavailable") }
                    }
                    return@launch
                }
                withContext(Dispatchers.Main.immediate) {
                    if (!transitionTracker.markLoaded(generation)) return@withContext
                    activeIsLocalRouted = true
                    activeLocalUri = track.localUri
                    PlaybackEngineBridge.playLocal(context, player, track, startPositionMs)
                    audioEffectsController.attachToPlayer(player, latestPreferences.audioEffectsConfig)
                }
                if (transitionTracker.isCurrent(generation)) {
                    _state.update {
                        it.copy(
                            errorMessage = null,
                            playbackSourceState = PlaybackSourceState(
                                isLocal = true,
                                codecLabel = parseContainer(track.mimeType)?.uppercase().orEmpty(),
                                contentUri = track.localUri,
                            ),
                        )
                    }
                    scheduleNextTrackPreload(generation)
                }
            }
            return
        }

        resolveJob = scope.launch {
            val prefs = latestPreferences
            // 1. Metadata-driven Local-First Resolver (indexed Room query, zero duration gating)
            if (prefs.enableLocalResolver && track.id !in PlaybackEngineBridge.sessionStreamOnlyVideoIds) {
                val match = withContext(Dispatchers.IO) {
                    runCatching { resolveLocalMatch(track, prefs) }.getOrNull()
                }
                if (!transitionTracker.isCurrent(generation)) return@launch
                if (match != null) {
                    if (prefs.localResolverDryRun) {
                        Log.i(TAG, "Dry-run local match found (${match.formatTier?.id ?: "PIN"})")
                    } else {
                        val player = awaitPlayer()
                        if (!transitionTracker.isCurrent(generation)) return@launch
                        if (player != null) {
                            val sourceState = PlaybackSourceState(
                                isLocal = true,
                                codecLabel = match.codecLabel,
                                formatTier = match.formatTier,
                                contentUri = match.contentUri,
                                isPinned = match.isPinned,
                            )
                            val started = withContext(Dispatchers.Main.immediate) {
                                if (!transitionTracker.markLoaded(generation)) return@withContext false
                                activeIsLocalRouted = true
                                activeLocalUri = match.contentUri
                                PlaybackEngineBridge.playLocalFirst(
                                    context = context,
                                    player = player,
                                    track = track,
                                    localUri = match.contentUri,
                                    startPositionMs = startPositionMs,
                                )
                                audioEffectsController.attachToPlayer(player, prefs.audioEffectsConfig)
                                true
                            }
                            if (started) {
                                localTelemetryReporter.onLocalPlaybackStarted(
                                    track = track,
                                    playlistId = activePlaylistId,
                                    startPositionMs = startPositionMs,
                                    syncToYouTube = prefs.syncLocalPlaysToYouTube,
                                )
                                _state.update {
                                    it.copy(
                                        audioFormatBadge = sourceState.badgeLabel,
                                        playbackSourceState = sourceState,
                                        audioStreamInfo = AudioStreamInfo(
                                            formatLabel = sourceState.badgeLabel,
                                            codec = match.codecLabel.takeIf { c -> c.isNotBlank() },
                                            protocol = "Local file",
                                            sourceLabel = "On this device",
                                        ),
                                        errorMessage = null,
                                    )
                                }
                                loadLyricsForVideo(track.id)
                                maybeExtendDynamicQueue(
                                    generation = generation,
                                    force = normalizedQueue.size <= 1,
                                )
                                scheduleNextTrackPreload(generation)
                                return@launch
                            }
                        }
                    }
                }
            }

            // 2. Non-skipping Official Song (`ATV`) version resolution when enabled
            var targetTrack = track
            if (prefs.songVersionsOnly && !SongVersionFilter.isStrictSongVersion(track.musicVideoType)) {
                val cachedSong = synchronized(songVersionCache) { songVersionCache[track.id] }
                val songVersion = cachedSong ?: withTimeoutOrNull(SONG_VERSION_LOOKUP_TIMEOUT_MS) {
                    repository.resolveOfficialSongVersion(track)
                }?.also { resolved ->
                    synchronized(songVersionCache) {
                        songVersionCache[track.id] = resolved
                        while (songVersionCache.size > MAX_SONG_VERSION_CACHE_ENTRIES) {
                            val oldest = songVersionCache.keys.firstOrNull() ?: break
                            songVersionCache.remove(oldest)
                        }
                    }
                }
                if (!transitionTracker.isCurrent(generation)) return@launch
                if (songVersion != null && songVersion.id != track.id) {
                    targetTrack = songVersion
                    val newYtDurMs = (songVersion.durationSeconds ?: 0).toLong() * 1000L
                    _state.update { current ->
                        if (current.currentTrack?.id == track.id) {
                            val updatedQueue = current.queue.map { queued ->
                                if (queued.id == track.id) songVersion else queued
                            }
                            current.copy(
                                currentTrack = songVersion,
                                queue = updatedQueue,
                                durationMs = newYtDurMs,
                                ytMetadataDurationMs = newYtDurMs,
                            )
                        } else {
                            current
                        }
                    }
                    notifyWidgetUpdated()
                }
            }

            // 3. Fall back seamlessly to streaming targetTrack (never skipping)
            resolveAndStart(targetTrack, prefs.audioQuality, startPositionMs, generation)

            if (transitionTracker.isCurrent(generation)) {
                loadLyricsForVideo(targetTrack.id)
                maybeExtendDynamicQueue(
                    generation = generation,
                    force = normalizedQueue.size <= 1,
                )
            }
        }
    }

    private suspend fun resolveLocalMatch(
        track: Track,
        prefs: UserPreferences,
    ): LocalTrackMatcher.LocalMatchWinner? {
        val overrideEntity = localResolverDao.getOverride(track.id)
        val overrideSpec = overrideEntity?.let {
            LocalTrackMatcher.LocalOverrideSpec(mode = it.mode, pinnedUri = it.pinnedUri)
        }
        val pinnedCandidate = if (overrideEntity?.mode == LocalTrackMatcher.OVERRIDE_PIN && !overrideEntity.pinnedUri.isNullOrBlank()) {
            localResolverDao.findByContentUri(overrideEntity.pinnedUri)?.toCandidate()
        } else {
            null
        }
        val query = LocalTrackMatcher.RemoteTrackQuery(
            videoId = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
        )
        if (overrideSpec != null) {
            return LocalTrackMatcher.selectBestMatch(
                query = query,
                override = overrideSpec,
                titlePassCandidates = emptyList(),
                preferredFormatTier = prefs.preferredFormatTier,
                fallbackFormatTier = prefs.fallbackFormatTier,
                pinnedCandidate = pinnedCandidate,
            )
        }
        val norm = LocalTrackMatcher.normalizeMetadata(track.title, track.artist, track.album)
        if (norm.normTitleKey.isBlank() || LocalTrackMatcher.isGenericOrBlankArtist(norm.primaryArtistKey)) {
            return null
        }
        val titlePass = localResolverDao.findByNormTitle(norm.normTitleKey).map { it.toCandidate() }
        val artistPass = if (titlePass.isEmpty()) {
            localResolverDao.findByPrimaryArtist(norm.primaryArtistKey).map { it.toCandidate() }
        } else {
            emptyList()
        }
        return LocalTrackMatcher.selectBestMatch(
            query = query,
            override = null,
            titlePassCandidates = titlePass,
            artistPassCandidates = artistPass,
            preferredFormatTier = prefs.preferredFormatTier,
            fallbackFormatTier = prefs.fallbackFormatTier,
        )
    }

    private suspend fun resolveAndStart(
        track: Track,
        quality: PreferredAudioQuality,
        startPositionMs: Long,
        generation: Long,
    ) {
        try {
            val excludedSnapshot = excludedClientsForCurrent.toSet()
            val resolved = repository.resolveStream(
                videoId = track.id,
                quality = quality,
                excludedClients = excludedSnapshot,
            )
            val playable = resolved.playable
            if (!transitionTracker.isCurrent(generation)) return

            val player = awaitPlayer()
            if (!transitionTracker.isCurrent(generation)) return
            if (player == null) {
                if (transitionTracker.markFailed(generation)) {
                    _state.update { it.copy(isBuffering = false, errorMessage = "Audio engine unavailable") }
                }
                return
            }

            val baseFormat = buildFormatBadge(playable)
            lastBaseFormatLabel = baseFormat

            val started = withContext(Dispatchers.Main.immediate) {
                if (!transitionTracker.markLoaded(generation)) return@withContext false
                activePlayable = playable
                activeIsLocalRouted = false
                activeLocalUri = null
                PlaybackEngineBridge.playStream(context, player, track, playable, startPositionMs)
                audioEffectsController.attachToPlayer(player, latestPreferences.audioEffectsConfig)
                true
            }
            if (!started) return

            playbackReporter.onStreamStarted(
                videoId = track.id,
                playable = playable,
                playlistId = activePlaylistId,
                startPositionMs = startPositionMs,
            )

            val streamInfo = buildStreamInfo(resolved, baseFormat)
            if (PremiumAccountDetector.isPremiumStreamFormat(streamInfo.itag, streamInfo.bitrateKbps)) {
                repository.markAccountPremiumConfirmed()
            }
            if (transitionTracker.isCurrent(generation)) {
                _state.update {
                    it.copy(
                        audioFormatBadge = baseFormat,
                        audioStreamInfo = streamInfo,
                        playbackSourceState = PlaybackSourceState(isLocal = false),
                        isLyricsTimingDrifted = false,
                        currentTrack = it.currentTrack?.copy(qualityLabel = baseFormat),
                        errorMessage = null,
                    )
                }
                scheduleNextTrackPreload(generation)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (transitionTracker.markFailed(generation)) {
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "Unable to stream track (${e.message?.take(60) ?: "network error"})",
                    )
                }
            }
        }
    }

    // --- Local-First Resolver Override Controls ---

    fun playStreamOnceForCurrent() {
        val current = _state.value
        val track = current.currentTrack ?: return
        PlaybackEngineBridge.sessionStreamOnlyVideoIds.add(track.id)
        onNotice?.invoke("Playing stream once")
        playTrack(track, current.queue, startPositionMs = current.positionMs)
    }

    fun alwaysStreamCurrentTrack() {
        val current = _state.value
        val track = current.currentTrack ?: return
        PlaybackEngineBridge.sessionStreamOnlyVideoIds.add(track.id)
        scope.launch(Dispatchers.IO) {
            runCatching {
                localResolverDao.upsertOverride(
                    LocalMatchOverrideEntity(
                        videoId = track.id,
                        mode = LocalTrackMatcher.OVERRIDE_IGNORE,
                        pinnedUri = null,
                        updatedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
        onNotice?.invoke("Always streaming this track")
        playTrack(track, current.queue, startPositionMs = current.positionMs)
    }

    fun pinLocalTrackForCurrent(localTrack: LocalTrackEntity) {
        val current = _state.value
        val track = current.currentTrack ?: return
        PlaybackEngineBridge.sessionStreamOnlyVideoIds.remove(track.id)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    localResolverDao.upsertOverride(
                        LocalMatchOverrideEntity(
                            videoId = track.id,
                            mode = LocalTrackMatcher.OVERRIDE_PIN,
                            pinnedUri = localTrack.contentUri,
                            updatedAtMs = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            onNotice?.invoke("Pinned local ${localTrack.codecLabel}")
            playTrack(track, current.queue, startPositionMs = 0L)
        }
    }

    fun clearLocalOverrideForCurrent() {
        val current = _state.value
        val track = current.currentTrack ?: return
        PlaybackEngineBridge.sessionStreamOnlyVideoIds.remove(track.id)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { localResolverDao.deleteOverride(track.id) }
            }
            playTrack(track, current.queue, startPositionMs = 0L)
        }
    }

    suspend fun getAvailableLocalTracks(): List<LocalTrackEntity> = withContext(Dispatchers.IO) {
        runCatching { localResolverDao.getAllTracks() }.getOrDefault(emptyList())
    }

    private fun scheduleNextTrackPreload(generation: Long) {
        val current = _state.value
        if (current.shuffleEnabled || current.queue.size <= 1) return
        val nextIdx = QueueManager.nextIndex(
            currentIndex = current.currentIndex,
            size = current.queue.size,
            shuffle = false,
            repeatMode = current.repeatMode,
            manualSkip = true,
        ) ?: return
        val nextTrack = current.queue.getOrNull(nextIdx) ?: return
        if (nextTrack.isLocal || nextTrack.id == current.currentTrack?.id) return
        if (preloadingVideoId == nextTrack.id && preloadNextJob?.isActive == true) return

        preloadNextJob?.cancel()
        preloadingVideoId = nextTrack.id
        val prefs = latestPreferences
        preloadNextJob = scope.launch(Dispatchers.IO) {
            delay(NEXT_TRACK_PRELOAD_DELAY_MS)
            if (!transitionTracker.isCurrent(generation)) return@launch
            // Never download/resolve remote stream URLs when next track matches locally.
            if (prefs.enableLocalResolver &&
                !prefs.localResolverDryRun &&
                nextTrack.id !in PlaybackEngineBridge.sessionStreamOnlyVideoIds
            ) {
                val localHit = runCatching { resolveLocalMatch(nextTrack, prefs) }.getOrNull()
                if (localHit != null) return@launch
            }
            repository.preResolveStream(nextTrack.id, prefs.audioQuality)
        }
    }

    private fun extractHttpStatusCode(error: Throwable?): Int? {
        var current = error
        var depth = 0
        while (current != null && depth < 6) {
            if (current is HttpDataSource.InvalidResponseCodeException) {
                return current.responseCode
            }
            current = current.cause
            depth++
        }
        return null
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

    private fun buildStreamInfo(
        resolved: com.noah060315.oneuimusic.data.ResolvedPlayableStream,
        baseFormat: String,
    ): AudioStreamInfo {
        val playable = resolved.playable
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
            profileId = stream.profileId.takeIf { it.isNotBlank() },
            qualityMode = resolved.qualityMode,
            resolutionNote = resolved.resolutionNote,
        )
    }

    private fun buildFormatBadge(playable: PlayableStream): String {
        val stream = playable.stream
        val codec = stream.codecs?.lowercase().orEmpty()
        val bitrateKbps = stream.bitrate?.div(1000)?.takeIf { it > 0 }
        return when {
            codec.contains("ec-3") || codec.contains("eac3") -> "E-AC-3"
            codec.contains("ac-4") || codec.contains("ac4") -> "AC-4"
            codec.contains("ac-3") || codec.contains("ac3") -> "AC-3"
            codec.contains("opus") && bitrateKbps != null -> "Opus ${bitrateKbps}k"
            codec.contains("opus") -> "Opus"
            codec.contains("mp4a") && bitrateKbps != null -> "AAC ${bitrateKbps}k"
            bitrateKbps != null -> "${bitrateKbps}k"
            playable is PlayableStream.Sabr -> "SABR"
            playable is PlayableStream.Hls -> "HLS"
            else -> "STREAM"
        }
    }

    fun reloadCurrentStreamQuality(newQuality: PreferredAudioQuality) {
        val current = _state.value
        val activeTrack = current.currentTrack ?: return
        if (activeTrack.isLocal || activeIsLocalRouted) return
        val resumePosMs = (
            if (Looper.myLooper() == Looper.getMainLooper()) {
                PlaybackEngineBridge.exoPlayer?.currentPosition?.coerceAtLeast(0L)
            } else {
                null
            }
            ) ?: current.positionMs
        excludedClientsForCurrent.clear()
        retryCountForCurrent = 0
        resolveJob?.cancel()
        preloadNextJob?.cancel()
        preloadNextJob = null
        preloadingVideoId = null
        val generation = transitionTracker.beginTransition()
        stopCurrentAudioImmediately()
        _state.update { it.copy(isBuffering = true, isPlaying = false, errorMessage = null) }
        resolveJob = scope.launch {
            repository.prepareForQualityReload(activeTrack.id, newQuality)
            resolveAndStart(activeTrack, newQuality, resumePosMs, generation)
        }
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val current = _state.value
        val activeTrack = current.currentTrack

        // Runtime decoder / file auto-fallback for local-first multichannel or unsupported files.
        if (activeTrack != null && activeIsLocalRouted && error.errorCode in LOCAL_FALLBACK_ERROR_CODES) {
            PlaybackEngineBridge.sessionStreamOnlyVideoIds.add(activeTrack.id)
            activeIsLocalRouted = false
            activeLocalUri = null
            onNotice?.invoke("Local format unsupported — switched to stream")
            val resumePos = current.positionMs.coerceAtLeast(0L)
            playTrack(activeTrack, current.queue, startPositionMs = resumePos)
            return
        }

        val playable = activePlayable
        if (activeTrack != null && !activeTrack.isLocal && playable != null && retryCountForCurrent < 2) {
            retryCountForCurrent++
            excludedClientsForCurrent += playable.stream.profileId
            val httpCode = extractHttpStatusCode(error)
            resolveJob?.cancel()
            val generation = transitionTracker.beginTransition()
            stopCurrentAudioImmediately()
            _state.update { it.copy(isBuffering = true, isPlaying = false, errorMessage = null) }
            resolveJob = scope.launch {
                repository.reportStreamFailure(activeTrack.id, playable, httpCode)
                resolveAndStart(activeTrack, latestPreferences.audioQuality, current.positionMs, generation)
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
        val current = _state.value
        val activeTrack = current.currentTrack ?: return
        if (transitionTracker.isResolving || current.isBuffering) {
            mediaCardJob?.cancel()
            resolveJob?.cancel()
            transitionTracker.beginTransition()
            stopCurrentAudioImmediately()
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            notifyWidgetUpdated()
            persistPlaybackState(force = true)
            return
        }
        if (!transitionTracker.isLoadedCurrent()) {
            playTrack(activeTrack, current.queue, startPositionMs = current.positionMs)
            return
        }
        val player = ensureServiceAndPlayer() ?: return
        val toggleAction = {
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            toggleAction()
        } else {
            scope.launch(Dispatchers.Main.immediate) { toggleAction() }
        }
    }

    fun pauseIfPlaying() {
        val current = _state.value
        if (transitionTracker.isResolving || current.isBuffering) {
            mediaCardJob?.cancel()
            resolveJob?.cancel()
            transitionTracker.beginTransition()
            stopCurrentAudioImmediately()
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            notifyWidgetUpdated()
            persistPlaybackState(force = true)
            return
        }
        val player = PlaybackEngineBridge.exoPlayer ?: return
        val pauseAction = {
            if (player.isPlaying || player.playWhenReady) {
                player.pause()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            pauseAction()
        } else {
            scope.launch(Dispatchers.Main.immediate) { pauseAction() }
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
        )
        if (nextIdx != null) {
            playTrack(current.queue[nextIdx], current.queue)
            return
        }
        val activeTrack = current.currentTrack
        if (current.autoplayEnabled && !activeTrack.isLocal) {
            scope.launch {
                val added = fetchAndAppendAutoplayTracks(force = true)
                val updated = _state.value
                if (added > 0 && updated.currentIndex + 1 < updated.queue.size) {
                    playTrack(updated.queue[updated.currentIndex + 1], updated.queue)
                }
            }
        }
    }

    fun playQueueIndex(index: Int) {
        val current = _state.value
        val target = current.queue.getOrNull(index) ?: return
        playTrack(target, current.queue)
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
        if (activeIsLocalRouted) {
            localTelemetryReporter.onSeek(fromPositionMs = current.positionMs, toPositionMs = clamped)
        } else if (!activeTrack.isLocal) {
            playbackReporter.onSeek(fromPositionMs = current.positionMs, toPositionMs = clamped)
        }
        PlaybackEngineBridge.lastKnownPositionMs = clamped
        _state.update { it.copy(positionMs = clamped) }
        persistPlaybackState(force = true)

        if (!transitionTracker.isLoadedCurrent()) return
        val playable = activePlayable
        val player = PlaybackEngineBridge.exoPlayer ?: return
        val seekAction = {
            if (!activeIsLocalRouted && playable is PlayableStream.Sabr) {
                PlaybackEngineBridge.playStream(context, player, activeTrack, playable, clamped)
                audioEffectsController.attachToPlayer(player, latestPreferences.audioEffectsConfig)
            } else {
                player.seekTo(clamped)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            seekAction()
        } else {
            scope.launch(Dispatchers.Main.immediate) { seekAction() }
        }
    }

    fun toggleShuffle() {
        setShuffleEnabled(!_state.value.shuffleEnabled)
    }

    fun setShuffleEnabled(enabled: Boolean) {
        _state.update { it.copy(shuffleEnabled = enabled) }
        if (enabled) {
            preloadNextJob?.cancel()
            preloadNextJob = null
            preloadingVideoId = null
        }
        syncPlaybackOrderBridge()
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun setRepeatMode(mode: RepeatMode) {
        _state.update { it.copy(repeatMode = mode) }
        syncPlaybackOrderBridge()
    }

    fun cyclePlaybackOrder() {
        val current = _state.value
        when {
            !current.shuffleEnabled && current.repeatMode == RepeatMode.OFF -> {
                _state.update { it.copy(shuffleEnabled = false, repeatMode = RepeatMode.ALL) }
            }
            !current.shuffleEnabled && current.repeatMode == RepeatMode.ALL -> {
                _state.update { it.copy(shuffleEnabled = false, repeatMode = RepeatMode.ONE) }
            }
            !current.shuffleEnabled && current.repeatMode == RepeatMode.ONE -> {
                _state.update { it.copy(shuffleEnabled = true, repeatMode = RepeatMode.OFF) }
                preloadNextJob?.cancel()
                preloadNextJob = null
                preloadingVideoId = null
            }
            else -> {
                _state.update { it.copy(shuffleEnabled = false, repeatMode = RepeatMode.OFF) }
            }
        }
        syncPlaybackOrderBridge()
    }

    fun applyAudioEffectsConfig(config: AudioEffectsConfig) {
        _state.update { it.copy(audioEffectsConfig = config) }
        PlaybackEngineBridge.exoPlayer?.let { player ->
            audioEffectsController.attachToPlayer(player, config)
        }
    }

    fun maybeExtendDynamicQueue(generation: Long = -1L, force: Boolean = false) {
        val current = _state.value
        val activeTrack = current.currentTrack ?: return
        val shouldExtend = QueueManager.shouldExtendDynamicQueue(
            autoplayEnabled = latestPreferences.autoplayEnabled && current.autoplayEnabled,
            isLocalTrack = activeTrack.isLocal,
            queueSize = current.queue.size,
            currentIndex = current.currentIndex,
            force = force,
        )
        if (!shouldExtend) return
        if (autoplayJob?.isActive == true) return
        autoplayJob = scope.launch {
            fetchAndAppendAutoplayTracks(force = force)
            if (generation >= 0L && transitionTracker.isCurrent(generation) && transitionTracker.isLoadedCurrent()) {
                scheduleNextTrackPreload(generation)
            }
        }
    }

    private suspend fun fetchAndAppendAutoplayTracks(force: Boolean): Int {
        val current = _state.value
        val activeTrack = current.currentTrack ?: return 0
        if (!current.autoplayEnabled || activeTrack.isLocal) return 0
        if (!force && current.queue.size >= MAX_DYNAMIC_QUEUE_SIZE) return 0

        val seedTrack = current.queue.lastOrNull { !it.isLocal } ?: activeTrack
        val seedQueueId = queueRadioPlaylistId
        val continuation = queueContinuation
        val prefs = latestPreferences

        _state.update { it.copy(isLoadingAutoplay = true) }
        val batch = try {
            repository.loadAutoplayQueue(
                videoId = seedTrack.id,
                playlistId = seedQueueId,
                continuation = continuation,
                songVersionsOnly = false, // Never filter/skip videos; ATV resolution happens at playback time
            )
        } catch (e: CancellationException) {
            _state.update { it.copy(isLoadingAutoplay = false) }
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(isLoadingAutoplay = false) }
            return 0
        }

        val fallbackBatch = if (batch.tracks.isEmpty() && continuation != null) {
            repository.loadAutoplayQueue(
                videoId = seedTrack.id,
                playlistId = "RDAMVM${seedTrack.id}",
                continuation = null,
                songVersionsOnly = false,
            )
        } else {
            batch
        }

        var addedCount = 0
        _state.update { latest ->
            val existingIds = latest.queue.map { it.id }.toSet()
            val allowedIds = QueueManager.mergeUniqueAutoplayTracks(
                existingIds = existingIds,
                dislikedIds = prefs.dislikedTrackIds,
                candidateIds = fallbackBatch.tracks.map { it.id },
            ).toSet()
            val toAppend = fallbackBatch.tracks.filter { it.id in allowedIds }.distinctBy { it.id }
            addedCount = toAppend.size
            if (toAppend.isEmpty()) {
                latest.copy(isLoadingAutoplay = false)
            } else {
                val merged = (latest.queue + toAppend).take(MAX_DYNAMIC_QUEUE_SIZE)
                latest.copy(
                    queue = merged,
                    autoplayTrackIds = latest.autoplayTrackIds + toAppend.map { it.id },
                    isLoadingAutoplay = false,
                )
            }
        }
        queueContinuation = fallbackBatch.continuation
        queueRadioPlaylistId = fallbackBatch.radioPlaylistId ?: queueRadioPlaylistId
        if (addedCount > 0) {
            val stateNow = _state.value
            ArtworkCache.prefetchQueueNeighbors(context, stateNow.queue, stateNow.currentIndex)
            notifyWidgetUpdated()
        }
        return addedCount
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

    private suspend fun handleTrackEnded() {
        val current = _state.value
        val endMs = current.durationMs.takeIf { it > 0L } ?: current.positionMs
        if (activeIsLocalRouted) {
            localTelemetryReporter.flushFinal(endMs)
        } else {
            playbackReporter.flushFinal(endMs)
        }
        val nextIdx = QueueManager.nextIndex(
            currentIndex = current.currentIndex,
            size = current.queue.size,
            shuffle = current.shuffleEnabled,
            repeatMode = current.repeatMode,
            manualSkip = false,
        )
        if (nextIdx != null && current.queue.isNotEmpty()) {
            playTrack(current.queue[nextIdx], current.queue)
            return
        }
        val activeTrack = current.currentTrack
        if (activeTrack != null && !activeTrack.isLocal && current.autoplayEnabled && current.repeatMode == RepeatMode.OFF) {
            val added = fetchAndAppendAutoplayTracks(force = true)
            val updated = _state.value
            if (added > 0 && updated.currentIndex + 1 < updated.queue.size) {
                playTrack(updated.queue[updated.currentIndex + 1], updated.queue)
                return
            }
        }
        _state.update { it.copy(isPlaying = false, positionMs = 0L) }
        persistPlaybackState(force = true)
        notifyWidgetUpdated()
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = PlaybackEngineBridge.exoPlayer
                if (player != null && transitionTracker.isLoadedCurrent()) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    PlaybackEngineBridge.lastKnownPositionMs = pos
                    val dur = player.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    val fmt = player.audioFormat
                    if (activeIsLocalRouted) {
                        localTelemetryReporter.onPositionUpdated(pos, dur)
                    } else {
                        playbackReporter.onPositionUpdated(pos)
                    }
                    persistPlaybackState(force = false)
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
                        val drifted = isTimingDrifted(
                            isLocal = current.playbackSourceState.isLocal,
                            playerDurationMs = dur,
                            ytDurationMs = current.ytMetadataDurationMs,
                        )
                        current.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isLyricsTimingDrifted = drifted,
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

    private fun snapshotForPersistence(): PersistedPlaybackState? {
        val current = _state.value
        val track = current.currentTrack ?: return null
        val safeIndex = if (current.queue.isEmpty()) 0 else current.currentIndex.coerceIn(0, current.queue.lastIndex)
        return PersistedPlaybackState(
            currentTrack = track,
            queue = current.queue.ifEmpty { listOf(track) },
            currentIndex = safeIndex,
            positionMs = current.positionMs.coerceAtLeast(0L),
            durationMs = current.durationMs.coerceAtLeast(0L),
            shuffleEnabled = current.shuffleEnabled,
            repeatMode = current.repeatMode,
            playlistId = activePlaylistId ?: queueRadioPlaylistId,
            autoplayTrackIds = current.autoplayTrackIds.toList(),
            savedAtEpochMs = System.currentTimeMillis(),
        )
    }

    private fun persistPlaybackState(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastPersistedAtMs < PERSIST_INTERVAL_MS) return
        val snapshot = snapshotForPersistence() ?: return
        lastPersistedAtMs = now
        scope.launch(Dispatchers.IO) {
            persistenceMutex.withLock {
                preferencesRepository.savePlaybackState(snapshot)
            }
        }
    }

    fun flushPersistedPlaybackState() {
        persistPlaybackState(force = true)
    }

    fun restorePersistedPlaybackIfIdle(prepareLocalOnPlayer: ExoPlayer? = null) {
        if (transitionTracker.isLoadedCurrent() || transitionTracker.isResolving) return
        val existingTrack = _state.value.currentTrack
        if (existingTrack != null) {
            if (existingTrack.isLocal && prepareLocalOnPlayer != null) {
                val resumePos = _state.value.positionMs
                scope.launch(Dispatchers.Main.immediate) {
                    if (!transitionTracker.isLoadedCurrent() &&
                        !transitionTracker.isResolving &&
                        prepareLocalOnPlayer.mediaItemCount == 0
                    ) {
                        val gen = transitionTracker.beginTransition()
                        if (transitionTracker.markLoaded(gen)) {
                            activeIsLocalRouted = true
                            activeLocalUri = existingTrack.localUri
                            PlaybackEngineBridge.prepareLocalPaused(context, prepareLocalOnPlayer, existingTrack, resumePos)
                            audioEffectsController.attachToPlayer(prepareLocalOnPlayer, latestPreferences.audioEffectsConfig)
                        }
                    }
                }
            }
            return
        }
        if (hasRestoredPlaybackState) return
        hasRestoredPlaybackState = true
        scope.launch(Dispatchers.IO) {
            val persisted = preferencesRepository.loadPlaybackState() ?: return@launch
            val restored = PlaybackStateRestorer.resolveValidSnapshot(
                persisted = persisted,
                isLocalUriValid = { uri ->
                    if (uri.startsWith("file:", ignoreCase = true)) {
                        runCatching {
                            val path = Uri.parse(uri).path ?: return@runCatching false
                            File(path).let { it.exists() && it.canRead() }
                        }.getOrDefault(false)
                    } else {
                        LocalMusicRepository.isMediaStoreUriValid(context, uri)
                    }
                },
            )
            if (restored == null) {
                persistenceMutex.withLock {
                    preferencesRepository.clearPlaybackState()
                }
                return@launch
            }
            if (transitionTracker.isLoadedCurrent() ||
                transitionTracker.isResolving ||
                _state.value.currentTrack != null
            ) {
                return@launch
            }
            val track = restored.currentTrack
            activePlaylistId = restored.playlistId
            queueRadioPlaylistId = restored.playlistId
            lastBaseFormatLabel = track.qualityLabel
            val ytDurMs = (track.durationSeconds ?: 0).toLong() * 1000L
            _state.update {
                it.copy(
                    currentTrack = track,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = restored.positionMs,
                    durationMs = restored.durationMs,
                    ytMetadataDurationMs = ytDurMs,
                    queue = restored.queue,
                    currentIndex = restored.currentIndex,
                    shuffleEnabled = restored.shuffleEnabled,
                    repeatMode = restored.repeatMode,
                    autoplayTrackIds = restored.autoplayTrackIds,
                    audioFormatBadge = if (track.isLocal) "LOCAL" else "STREAM",
                    audioStreamInfo = AudioStreamInfo(
                        formatLabel = track.qualityLabel,
                        mimeType = track.mimeType,
                        container = parseContainer(track.mimeType),
                        protocol = if (track.isLocal) "Local file" else "Streaming",
                        sourceLabel = if (track.isLocal) "On this device" else "YouTube Music",
                    ),
                    playbackSourceState = PlaybackSourceState(
                        isLocal = track.isLocal,
                        contentUri = track.localUri,
                    ),
                    audioRoute = audioRouteMonitor.status.value,
                    errorMessage = null,
                    lyrics = LyricsState(),
                )
            }
            ArtworkCache.prefetchQueueNeighbors(context, restored.queue, restored.currentIndex)
            PlaybackEngineBridge.updateCurrentTrack(track)
            PlaybackEngineBridge.updatePlaybackOrder(restored.shuffleEnabled, restored.repeatMode)
            notifyWidgetUpdated()
            val player = prepareLocalOnPlayer ?: PlaybackEngineBridge.exoPlayer
            if (track.isLocal && player != null) {
                withContext(Dispatchers.Main.immediate) {
                    if (!transitionTracker.isLoadedCurrent() &&
                        !transitionTracker.isResolving &&
                        player.mediaItemCount == 0
                    ) {
                        val gen = transitionTracker.beginTransition()
                        if (transitionTracker.markLoaded(gen)) {
                            activeIsLocalRouted = true
                            activeLocalUri = track.localUri
                            PlaybackEngineBridge.prepareLocalPaused(context, player, track, restored.positionMs)
                            audioEffectsController.attachToPlayer(player, latestPreferences.audioEffectsConfig)
                        }
                    }
                }
            }
        }
    }

    fun release() {
        playbackReporter.release()
        localTelemetryReporter.release()
        audioEffectsController.release()
        mediaCardJob?.cancel()
        playlistPaginationJob?.cancel()
        resolveJob?.cancel()
        autoplayJob?.cancel()
        preloadNextJob?.cancel()
        preloadingVideoId = null
        positionTickerJob?.cancel()
        lyricsJob?.cancel()
        if (isServiceBound) {
            runCatching { context.unbindService(serviceConnection) }
            isServiceBound = false
        }
    }

    companion object {
        private const val TAG = "MusicPlayerController"
        private const val NEXT_TRACK_PRELOAD_DELAY_MS = 400L
        private const val SONG_VERSION_LOOKUP_TIMEOUT_MS = 2_000L
        private const val MAX_SONG_VERSION_CACHE_ENTRIES = 32
        private const val MAX_DYNAMIC_QUEUE_SIZE = 200
        private const val MAX_PLAYLIST_PAGES = 40
        private const val PERSIST_INTERVAL_MS = 5_000L
        const val LYRICS_DRIFT_THRESHOLD_MS = 3_000L

        private val LOCAL_FALLBACK_ERROR_CODES = setOf(
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        )

        /** Pure JVM-testable helper for synced lyrics drift guarding. */
        fun isTimingDrifted(
            isLocal: Boolean,
            playerDurationMs: Long,
            ytDurationMs: Long,
        ): Boolean = isLocal &&
            playerDurationMs > 0L &&
            ytDurationMs > 0L &&
            abs(playerDurationMs - ytDurationMs) > LYRICS_DRIFT_THRESHOLD_MS
    }
}
