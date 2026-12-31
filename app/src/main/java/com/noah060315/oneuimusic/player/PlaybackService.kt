package com.noah060315.oneuimusic.player

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata as PlatformMediaMetadata
import android.media.session.MediaSession as PlatformMediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioOffloadSupportProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.innertubex.extraction.PlayableStream
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.data.Ipv4PreferredDns
import com.noah060315.oneuimusic.data.local.LocalResolverDao
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.LockScreenPlayerActivity
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ArtworkUrlOptimizer
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Process-scoped stream cache used EXCLUSIVELY for remote HTTP audio streams.
 * Local `content://` / `file://` files sit outside [CacheDataSource] via [LocalFirstRoutingDataSource].
 */
@OptIn(UnstableApi::class)
object PlaybackStreamCache {
    private const val MAX_CACHE_BYTES = 150L * 1024L * 1024L

    @Volatile
    private var instance: SimpleCache? = null

    fun get(context: Context): SimpleCache {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: run {
                val appContext = context.applicationContext
                val dir = File(appContext.cacheDir, "media_stream_cache")
                val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
                val dbProvider = StandaloneDatabaseProvider(appContext)
                SimpleCache(dir, evictor, dbProvider).also { instance = it }
            }
        }
    }
}

/**
 * Loads notification and MediaSession album art. Decodes local `file://` artwork directly on a
 * background executor and fetches remote / `content://` artwork through the shared Coil singleton.
 */
private class NotificationArtworkLoader(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun load(uriString: String, onLoaded: (Bitmap?) -> Unit) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        if (uri == null) {
            mainHandler.post { onLoaded(null) }
            return
        }
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path
            if (path.isNullOrBlank()) {
                mainHandler.post { onLoaded(null) }
                return
            }
            runCatching {
                executor.execute {
                    val bitmap = runCatching { decodeScaledFileBitmap(path, MAX_ARTWORK_PX) }.getOrNull()
                    mainHandler.post { onLoaded(bitmap) }
                }
            }.onFailure {
                mainHandler.post { onLoaded(null) }
            }
            return
        }
        val optimized = if (uri.scheme == "http" || uri.scheme == "https") {
            ArtworkUrlOptimizer.optimize(uriString, ArtworkTier.LARGE) ?: uriString
        } else {
            uri
        }
        val request = ImageRequest.Builder(appContext)
            .data(optimized)
            .size(MAX_ARTWORK_PX)
            .allowHardware(false)
            .target(
                onSuccess = { image ->
                    val bitmap = runCatching { image.toBitmap() }.getOrNull()
                    mainHandler.post { onLoaded(bitmap) }
                },
                onError = {
                    mainHandler.post { onLoaded(null) }
                },
            )
            .build()
        runCatching {
            SingletonImageLoader.get(appContext).enqueue(request)
        }.onFailure {
            mainHandler.post { onLoaded(null) }
        }
    }

    fun shutdown() {
        mainHandler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
    }

    private fun decodeScaledFileBitmap(path: String, maxDimen: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null
        var sampleSize = 1
        while ((rawW / sampleSize) > maxDimen * 2 || (rawH / sampleSize) > maxDimen * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    private companion object {
        const val MAX_ARTWORK_PX = 544
    }
}

/**
 * Pure JVM-testable audio routing policy separating bit-clean 2-channel stereo playback
 * from multichannel / Atmos Spatializer routing.
 */
object PlaybackRoutingPolicy {
    const val MIN_PCM_BUFFER_DURATION_US = 500_000
    const val MAX_PCM_BUFFER_DURATION_US = 1_000_000
    const val PCM_BUFFER_MULTIPLICATION_FACTOR = 4

    fun shouldUseSpatializer(mimeType: String?, channelCount: Int): Boolean =
        DirectMultichannelClassifier.isMultichannelFormat(mimeType, channelCount)
}

/**
 * In-process bridge exposing the active Media3 [ExoPlayer] hosted inside [PlaybackService]
 * so local files sit outside stream caches and remote streams route through platform hardware
 * decoders with raw multichannel output intact.
 */
object PlaybackEngineBridge {
    @Volatile
    var exoPlayer: ExoPlayer? = null
        internal set

    @Volatile
    var mediaHttpClient: OkHttpClient? = null

    @Volatile
    var localResolverDao: LocalResolverDao? = null

    @Volatile
    var directMultichannelMonitor: DirectMultichannelMonitor? = null

    /** Thread-safe per-session blacklist of tracks whose local file failed decoding/reading. */
    val sessionStreamOnlyVideoIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private val fallbackMediaHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Ipv4PreferredDns())
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @Volatile
    var isTrackTransitioning: Boolean = false

    @Volatile
    var hasActiveTrack: Boolean = false

    @Volatile
    var currentTrack: Track? = null

    @Volatile
    var isCurrentTrackLiked: Boolean = false

    @Volatile
    var shuffleEnabled: Boolean = false

    @Volatile
    var repeatMode: RepeatMode = RepeatMode.OFF

    @Volatile
    var lastKnownPositionMs: Long = 0L

    @Volatile
    var backgroundPlaybackEnabled: Boolean = true

    @Volatile
    var lockScreenPlayerEnabled: Boolean = true

    @Volatile
    var isMainActivityForeground: Boolean = false

    @Volatile
    var isLockScreenActivityActive: Boolean = false

    @Volatile
    var lastMainActivityStopElapsedMs: Long = 0L

    @Volatile
    var lastPlayingElapsedMs: Long = 0L

    var onPlaybackPolicyChanged: (() -> Unit)? = null
    var onPlayerAttached: ((ExoPlayer) -> Unit)? = null
    var onSkipNextRequested: (() -> Unit)? = null
    var onSkipPreviousRequested: (() -> Unit)? = null
    var onSeekToRequested: ((Long) -> Unit)? = null
    var onResumeRequested: (() -> Unit)? = null
    var onToggleLikeRequested: (() -> Unit)? = null
    var onCyclePlaybackOrderRequested: (() -> Unit)? = null
    var onSetShuffleRequested: ((Boolean) -> Unit)? = null
    var onSetRepeatRequested: ((RepeatMode) -> Unit)? = null
    var onLikeStateChanged: ((Boolean) -> Unit)? = null
    var onPlaybackOrderChanged: ((Boolean, RepeatMode) -> Unit)? = null
    var onActiveTrackChanged: ((Boolean) -> Unit)? = null
    var onCurrentTrackChanged: ((Track?) -> Unit)? = null
    var onServiceStopping: (() -> Unit)? = null
    var onPlaybackEnded: (() -> Unit)? = null
    var onPlaybackError: ((PlaybackException) -> Unit)? = null
    var onIsPlayingChanged: ((Boolean) -> Unit)? = null
    var onBufferingChanged: ((Boolean) -> Unit)? = null
    var onAudioDurationReady: ((Long) -> Unit)? = null
    var onAudioFormatChanged: ((Format?) -> Unit)? = null
    var onLocalFallbackToStream: ((staleUri: String, cause: Throwable) -> Unit)? = null

    private fun resolveMediaOkHttpClient(): OkHttpClient = mediaHttpClient ?: fallbackMediaHttpClient

    fun updateActiveTrack(hasTrack: Boolean) {
        hasActiveTrack = hasTrack
        onActiveTrackChanged?.invoke(hasTrack)
    }

    fun updateCurrentTrack(track: Track?) {
        currentTrack = track
        hasActiveTrack = track != null
        onCurrentTrackChanged?.invoke(track)
        onActiveTrackChanged?.invoke(track != null)
    }

    fun updateLikedState(liked: Boolean) {
        isCurrentTrackLiked = liked
        onLikeStateChanged?.invoke(liked)
    }

    fun updatePlaybackOrder(shuffle: Boolean, repeat: RepeatMode) {
        shuffleEnabled = shuffle
        repeatMode = repeat
        onPlaybackOrderChanged?.invoke(shuffle, repeat)
    }

    fun updatePlaybackPolicy(backgroundEnabled: Boolean, lockScreenEnabled: Boolean) {
        val changed = backgroundPlaybackEnabled != backgroundEnabled ||
            lockScreenPlayerEnabled != lockScreenEnabled
        backgroundPlaybackEnabled = backgroundEnabled
        lockScreenPlayerEnabled = lockScreenEnabled
        if (changed) {
            onPlaybackPolicyChanged?.invoke()
        }
    }

    @OptIn(UnstableApi::class)
    internal fun applyOffloadModeForFormat(player: ExoPlayer, format: Format?) {
        val useSpatializer = PlaybackRoutingPolicy.shouldUseSpatializer(
            mimeType = format?.sampleMimeType,
            channelCount = format?.channelCount ?: 0,
        )
        val targetOffloadMode = TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        val currentOffload = player.trackSelectionParameters.audioOffloadPreferences
        if (currentOffload.audioOffloadMode != targetOffloadMode) {
            val updated = TrackSelectionParameters.AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(targetOffloadMode)
                .setIsGaplessSupportRequired(false)
                .build()
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setAudioOffloadPreferences(updated)
                .build()
        }
        val targetSpatialBehavior = if (useSpatializer) {
            C.SPATIALIZATION_BEHAVIOR_AUTO
        } else {
            C.SPATIALIZATION_BEHAVIOR_NEVER
        }
        if (player.audioAttributes.spatializationBehavior != targetSpatialBehavior) {
            val updatedAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setSpatializationBehavior(targetSpatialBehavior)
                .build()
            player.setAudioAttributes(updatedAttributes, true)
        }
    }

    @OptIn(UnstableApi::class)
    fun stopCurrent(player: ExoPlayer) {
        isTrackTransitioning = true
        lastKnownPositionMs = 0L
        player.playWhenReady = false
        player.stop()
        directMultichannelMonitor?.clearActiveFormat()
    }

    @OptIn(UnstableApi::class)
    private fun buildStreamCacheFactory(
        context: Context,
        upstreamFactory: DataSource.Factory,
    ): DataSource.Factory = CacheDataSource.Factory()
        .setCache(PlaybackStreamCache.get(context))
        .setUpstreamDataSourceFactory(upstreamFactory)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    @OptIn(UnstableApi::class)
    private fun buildMediaMetadata(track: Track): MediaMetadata = MediaMetadata.Builder()
        .setTitle(track.title)
        .setArtist(track.artist)
        .setAlbumTitle(track.album)
        .setArtworkUri(track.thumbnailUrl?.let(Uri::parse))
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .build()

    @OptIn(UnstableApi::class)
    fun playLocalFirst(
        context: Context,
        player: ExoPlayer,
        track: Track,
        localUri: String,
        startPositionMs: Long = 0L,
        mimeType: String? = null,
    ) {
        updateCurrentTrack(track)
        val item = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(localUri))
            .setMimeType(mimeType ?: track.mimeType)
            .setMediaMetadata(buildMediaMetadata(track))
            .build()
        val emptyStreamFactory = DataSource.Factory {
            object : DataSource {
                override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) = Unit
                override fun open(dataSpec: DataSpec): Long =
                    throw java.io.FileNotFoundException("Local file unavailable")
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = -1
                override fun getUri(): Uri? = null
                override fun close() = Unit
            }
        }
        val routingFactory = LocalFirstRoutingDataSource.Factory(
            context = context.applicationContext,
            streamDataSourceFactory = emptyStreamFactory,
            localResolverDao = localResolverDao,
            onLocalFallbackToStream = onLocalFallbackToStream,
        )
        val source = ProgressiveMediaSource.Factory(routingFactory).createMediaSource(item)
        applyOffloadModeForFormat(player, null)
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = safeStartMs
        isTrackTransitioning = false
        player.setMediaSource(source, safeStartMs)
        player.prepare()
        player.playWhenReady = true
    }

    @OptIn(UnstableApi::class)
    fun playLocal(
        context: Context,
        player: ExoPlayer,
        track: Track,
        startPositionMs: Long = 0L,
    ) {
        val localUri = track.localUri ?: return
        playLocalFirst(
            context = context,
            player = player,
            track = track,
            localUri = localUri,
            startPositionMs = startPositionMs,
            mimeType = track.mimeType,
        )
    }

    @OptIn(UnstableApi::class)
    fun prepareLocalPaused(
        context: Context,
        player: ExoPlayer,
        track: Track,
        startPositionMs: Long = 0L,
    ) {
        val localUri = track.localUri ?: return
        updateCurrentTrack(track)
        val item = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(localUri))
            .setMimeType(track.mimeType)
            .setMediaMetadata(buildMediaMetadata(track))
            .build()
        val emptyStreamFactory = DataSource.Factory {
            object : DataSource {
                override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) = Unit
                override fun open(dataSpec: DataSpec): Long =
                    throw java.io.FileNotFoundException("Local file unavailable")
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = -1
                override fun getUri(): Uri? = null
                override fun close() = Unit
            }
        }
        val routingFactory = LocalFirstRoutingDataSource.Factory(
            context = context.applicationContext,
            streamDataSourceFactory = emptyStreamFactory,
            localResolverDao = localResolverDao,
            onLocalFallbackToStream = onLocalFallbackToStream,
        )
        val source = ProgressiveMediaSource.Factory(routingFactory).createMediaSource(item)
        applyOffloadModeForFormat(player, null)
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = safeStartMs
        isTrackTransitioning = false
        player.playWhenReady = false
        player.setMediaSource(source, safeStartMs)
        player.prepare()
    }

    @OptIn(UnstableApi::class)
    fun playStream(
        context: Context,
        player: ExoPlayer,
        track: Track,
        playable: PlayableStream,
        startPositionMs: Long = 0L,
    ) {
        updateCurrentTrack(track)
        val metadata = buildMediaMetadata(track)
        val source = when (playable) {
            is PlayableStream.Direct -> {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(playable.audioUrl)
                    .setCustomCacheKey("yt_stream_${track.id}_${playable.stream.itag}")
                    .setMediaMetadata(metadata)
                    .build()
                val httpFactory = OkHttpDataSource.Factory(resolveMediaOkHttpClient())
                    .setDefaultRequestProperties(playable.stream.headers)
                val contentLength = playable.stream.contentLengthBytes
                val upstreamFactory: DataSource.Factory = if (contentLength != null && contentLength > 0L) {
                    ChunkedHttpDataSource.Factory(
                        upstreamFactory = httpFactory,
                        totalContentLength = contentLength,
                        chunkSizeBytes = playable.stream.rangeChunkSizeBytes
                            .takeIf { it > 0L }
                            ?: ChunkedHttpDataSource.DEFAULT_CHUNK_SIZE_BYTES,
                    )
                } else {
                    httpFactory
                }
                val streamCacheFactory = buildStreamCacheFactory(context, upstreamFactory)
                val routingFactory = LocalFirstRoutingDataSource.Factory(
                    context = context.applicationContext,
                    streamDataSourceFactory = streamCacheFactory,
                    localResolverDao = localResolverDao,
                )
                ProgressiveMediaSource.Factory(routingFactory)
                    .setContinueLoadingCheckIntervalBytes(PROGRESSIVE_LOAD_CHECK_INTERVAL_BYTES)
                    .createMediaSource(item)
            }
            is PlayableStream.Hls -> {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(playable.url)
                    .setMediaMetadata(metadata)
                    .build()
                val factory = OkHttpDataSource.Factory(resolveMediaOkHttpClient())
                    .setDefaultRequestProperties(playable.stream.headers)
                HlsMediaSource.Factory(factory).createMediaSource(item)
            }
            is PlayableStream.Sabr -> {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri("sabr://youtube/${track.id}")
                    .setMediaMetadata(metadata)
                    .build()
                val factory = SabrDataSource.Factory(
                    sabrStream = playable,
                    playbackPositionMs = { lastKnownPositionMs },
                    startMs = startPositionMs,
                )
                ProgressiveMediaSource.Factory(factory)
                    .setContinueLoadingCheckIntervalBytes(PROGRESSIVE_LOAD_CHECK_INTERVAL_BYTES)
                    .createMediaSource(item)
            }
        }

        // Disable offload upfront for known multichannel streams so the Samsung mixer stays engaged.
        val isMultichannelMime = DirectMultichannelClassifier.isMultichannelFormat(
            mimeType = playable.stream.mimeType,
            channelCount = 0,
        )
        if (isMultichannelMime) {
            val disabled = TrackSelectionParameters.AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED)
                .setIsGaplessSupportRequired(false)
                .build()
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setAudioOffloadPreferences(disabled)
                .build()
        }

        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        lastKnownPositionMs = safeStartMs
        isTrackTransitioning = false
        player.setMediaSource(source, safeStartMs)
        player.prepare()
        player.playWhenReady = true
    }

    private const val PROGRESSIVE_LOAD_CHECK_INTERVAL_BYTES = 65_536
}

/**
 * Foreground playback service using the Android platform [PlatformMediaSession] API directly
 * with `Notification.MediaStyle` so system media controls, Quick Settings / Now Bar player,
 * lock screen card, seek bar, and Bluetooth/headset controls update immediately with zero
 * Media3 notification-provider indirection.
 */
@OptIn(UnstableApi::class)
class PlaybackService : Service() {

    private val localBinder = LocalBinder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaSession: PlatformMediaSession? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var artworkLoader: NotificationArtworkLoader? = null
    private var notificationManager: NotificationManager? = null

    private var currentArtworkUri: String? = null
    private var currentArtworkBitmap: Bitmap? = null
    private var lastKnownDurationMs: Long = 0L
    private var isForegroundActive: Boolean = false
    private var isScreenReceiverRegistered: Boolean = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_OFF) return
            val player = PlaybackEngineBridge.exoPlayer
            val now = SystemClock.elapsedRealtime()
            val wasPlaying = player?.isPlaying == true ||
                (player?.playWhenReady == true && player.playbackState == Player.STATE_BUFFERING) ||
                (now - PlaybackEngineBridge.lastPlayingElapsedMs < RECENT_ACTIVE_WINDOW_MS)
            val wasForeground = PlaybackEngineBridge.isMainActivityForeground ||
                (now - PlaybackEngineBridge.lastMainActivityStopElapsedMs < RECENT_ACTIVE_WINDOW_MS)
            val shouldOpenLockScreen = PlaybackEngineBridge.lockScreenPlayerEnabled &&
                PlaybackEngineBridge.hasActiveTrack &&
                (wasPlaying || wasForeground)

            if (!PlaybackEngineBridge.backgroundPlaybackEnabled && player != null && player.playWhenReady) {
                player.pause()
                PlaybackEngineBridge.onIsPlayingChanged?.invoke(false)
            }

            if (shouldOpenLockScreen && !PlaybackEngineBridge.isLockScreenActivityActive) {
                val lockIntent = Intent(this@PlaybackService, LockScreenPlayerActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION,
                    )
                }
                runCatching {
                    startActivity(lockIntent)
                }.onFailure { err ->
                    Log.w(TAG, "Unable to launch LockScreenPlayerActivity on screen off", err)
                }
            }
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): PlaybackService = this@PlaybackService
    }

    private val mediaSessionCallback = object : PlatformMediaSession.Callback() {
        override fun onPlay() {
            val player = PlaybackEngineBridge.exoPlayer
            if (player != null && player.mediaItemCount > 0 && !PlaybackEngineBridge.isTrackTransitioning) {
                player.play()
                syncSessionAndNotification()
            } else if (PlaybackEngineBridge.hasActiveTrack) {
                PlaybackEngineBridge.onResumeRequested?.invoke()
            }
        }

        override fun onPause() {
            PlaybackEngineBridge.exoPlayer?.pause()
            syncSessionAndNotification()
        }

        override fun onSkipToNext() {
            PlaybackEngineBridge.onSkipNextRequested?.invoke()
        }

        override fun onSkipToPrevious() {
            PlaybackEngineBridge.onSkipPreviousRequested?.invoke()
        }

        override fun onSeekTo(pos: Long) {
            val safePos = pos.coerceAtLeast(0L)
            PlaybackEngineBridge.lastKnownPositionMs = safePos
            val callback = PlaybackEngineBridge.onSeekToRequested
            if (callback != null) {
                callback.invoke(safePos)
            } else {
                PlaybackEngineBridge.exoPlayer?.seekTo(safePos)
            }
            updatePlaybackState()
        }

        override fun onStop() {
            PlaybackEngineBridge.exoPlayer?.pause()
            dismissNotification(keepSessionActive = false)
        }

        override fun onCustomAction(action: String, extras: Bundle?) {
            when (action) {
                ACTION_TOGGLE_LIKE -> PlaybackEngineBridge.onToggleLikeRequested?.invoke()
                ACTION_CYCLE_ORDER -> PlaybackEngineBridge.onCyclePlaybackOrderRequested?.invoke()
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                PlaybackEngineBridge.lastPlayingElapsedMs = SystemClock.elapsedRealtime()
            }
            PlaybackEngineBridge.onIsPlayingChanged?.invoke(isPlaying)
            mainHandler.post { syncSessionAndNotification() }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady &&
                (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
            ) {
                PlaybackEngineBridge.onIsPlayingChanged?.invoke(false)
            }
            mainHandler.post { syncSessionAndNotification() }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            PlaybackEngineBridge.lastKnownPositionMs = newPosition.positionMs.coerceAtLeast(0L)
            mainHandler.post { updatePlaybackState() }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mainHandler.post {
                val track = resolveDisplayTrack()
                if (track != null) {
                    requestArtworkIfChanged(track.thumbnailUrl)
                }
                syncSessionAndNotification()
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            mainHandler.post { syncSessionAndNotification() }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            PlaybackEngineBridge.onBufferingChanged?.invoke(playbackState == Player.STATE_BUFFERING)
            if (playbackState == Player.STATE_READY) {
                val dur = PlaybackEngineBridge.exoPlayer?.duration ?: C.TIME_UNSET
                if (dur > 0L) {
                    lastKnownDurationMs = dur
                    PlaybackEngineBridge.onAudioDurationReady?.invoke(dur)
                }
            } else if (playbackState == Player.STATE_ENDED) {
                PlaybackEngineBridge.onPlaybackEnded?.invoke()
            }
            mainHandler.post { syncSessionAndNotification() }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "ExoPlayer error: ${error.errorCodeName}", error)
            PlaybackEngineBridge.onPlaybackError?.invoke(error)
            mainHandler.post { syncSessionAndNotification() }
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
        ) {
            PlaybackEngineBridge.directMultichannelMonitor?.updateActiveFormat(format)
            PlaybackEngineBridge.onAudioFormatChanged?.invoke(format)
            PlaybackEngineBridge.exoPlayer?.let { player ->
                PlaybackEngineBridge.applyOffloadModeForFormat(player, format)
            }
        }
    }

    private fun ensureNotificationChannel() {
        val nm = notificationManager ?: return
        if (nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        ensureNotificationChannel()
        artworkLoader = NotificationArtworkLoader(this)

        val audioBufferSizeProvider = DefaultAudioTrackBufferSizeProvider.Builder()
            .setMinPcmBufferDurationUs(PlaybackRoutingPolicy.MIN_PCM_BUFFER_DURATION_US)
            .setMaxPcmBufferDurationUs(PlaybackRoutingPolicy.MAX_PCM_BUFFER_DURATION_US)
            .setPcmBufferMultiplicationFactor(PlaybackRoutingPolicy.PCM_BUFFER_MULTIPLICATION_FACTOR)
            .build()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(true)
                .setAudioTrackBufferSizeProvider(audioBufferSizeProvider)
                .setAudioOffloadSupportProvider(DefaultAudioOffloadSupportProvider(context))
                .build()
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            setMediaCodecSelector(SamsungPreferredMediaCodecSelector())
            setEnableDecoderFallback(true)
            setEnableAudioFloatOutput(false)
            setEnableAudioTrackPlaybackParams(true)
        }

        val selector = DefaultTrackSelector(this).apply {
            parameters = DefaultTrackSelector.Parameters.Builder(this@PlaybackService)
                .setConstrainAudioChannelCountToDeviceCapabilities(true)
                .build()
        }
        trackSelector = selector

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_NEVER)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 500, 1_500)
            .setBufferDurationsMsForStreaming(15_000, 50_000, 500, 1_500)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(playerListener)
                addAnalyticsListener(analyticsListener)
            }

        val session = PlatformMediaSession(this, SESSION_TAG).apply {
            setSessionActivity(buildContentPendingIntent())
            setCallback(mediaSessionCallback, mainHandler)
            setMediaButtonReceiver(buildMediaButtonPendingIntent())
        }
        mediaSession = session

        PlaybackEngineBridge.directMultichannelMonitor?.onCapabilitiesChanged = {
            mainHandler.post {
                trackSelector?.let { s ->
                    s.setParameters(s.buildUponParameters())
                }
            }
        }
        PlaybackEngineBridge.onCurrentTrackChanged = { track ->
            mainHandler.post {
                val trackDurMs = (track?.durationSeconds ?: 0).toLong() * 1000L
                lastKnownDurationMs = if (trackDurMs > 0L) trackDurMs else 0L
                requestArtworkIfChanged(track?.thumbnailUrl)
                syncSessionAndNotification()
            }
        }
        PlaybackEngineBridge.onActiveTrackChanged = { hasTrack ->
            mainHandler.post {
                if (hasTrack) {
                    syncSessionAndNotification()
                } else {
                    dismissNotification(keepSessionActive = false)
                }
            }
        }
        PlaybackEngineBridge.onLikeStateChanged = {
            mainHandler.post { syncSessionAndNotification() }
        }
        PlaybackEngineBridge.onPlaybackOrderChanged = { _, _ ->
            mainHandler.post { syncSessionAndNotification() }
        }
        PlaybackEngineBridge.onPlaybackPolicyChanged = {
            mainHandler.post { syncSessionAndNotification() }
        }

        if (!isScreenReceiverRegistered) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOffReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenOffReceiver, filter)
            }
            isScreenReceiverRegistered = true
        }

        PlaybackEngineBridge.exoPlayer = player
        PlaybackEngineBridge.onPlayerAttached?.invoke(player)

        (application as? SamsungMusicApplication)?.let { app ->
            if (app.isContainerReady) {
                runCatching {
                    app.container.playerController.bindBridgeCallbacks()
                    app.container.playerController.restorePersistedPlaybackIfIdle(prepareLocalOnPlayer = player)
                }
            }
        }

        resolveDisplayTrack()?.let { track ->
            requestArtworkIfChanged(track.thumbnailUrl)
            syncSessionAndNotification()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> {
                val player = PlaybackEngineBridge.exoPlayer
                if (player != null && player.isPlaying) {
                    mediaSessionCallback.onPause()
                } else {
                    mediaSessionCallback.onPlay()
                }
            }
            ACTION_PLAY -> mediaSessionCallback.onPlay()
            ACTION_PAUSE -> mediaSessionCallback.onPause()
            ACTION_PREVIOUS -> mediaSessionCallback.onSkipToPrevious()
            ACTION_NEXT -> mediaSessionCallback.onSkipToNext()
            ACTION_TOGGLE_LIKE -> mediaSessionCallback.onCustomAction(ACTION_TOGGLE_LIKE, null)
            ACTION_CYCLE_ORDER -> mediaSessionCallback.onCustomAction(ACTION_CYCLE_ORDER, null)
            ACTION_STOP -> mediaSessionCallback.onStop()
            Intent.ACTION_MEDIA_BUTTON -> {
                val keyEvent = extractMediaKeyEvent(intent)
                if (keyEvent != null) {
                    mediaSession?.controller?.dispatchMediaButtonEvent(keyEvent)
                }
            }
            else -> {
                if (PlaybackEngineBridge.hasActiveTrack || PlaybackEngineBridge.currentTrack != null) {
                    mainHandler.post { syncSessionAndNotification() }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = localBinder

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = PlaybackEngineBridge.exoPlayer
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            PlaybackEngineBridge.onServiceStopping?.invoke()
            dismissNotification(keepSessionActive = false)
            stopSelf()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        PlaybackEngineBridge.onServiceStopping?.invoke()
        PlaybackEngineBridge.directMultichannelMonitor?.onCapabilitiesChanged = null
        PlaybackEngineBridge.onCurrentTrackChanged = null
        PlaybackEngineBridge.onActiveTrackChanged = null
        PlaybackEngineBridge.onLikeStateChanged = null
        PlaybackEngineBridge.onPlaybackOrderChanged = null
        PlaybackEngineBridge.onPlaybackPolicyChanged = null
        if (isScreenReceiverRegistered) {
            runCatching { unregisterReceiver(screenOffReceiver) }
            isScreenReceiverRegistered = false
        }
        artworkLoader?.shutdown()
        artworkLoader = null
        dismissNotification(keepSessionActive = false)
        PlaybackEngineBridge.exoPlayer?.let { player ->
            player.removeAnalyticsListener(analyticsListener)
            player.removeListener(playerListener)
            player.release()
        }
        PlaybackEngineBridge.exoPlayer = null
        trackSelector = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private fun resolveDisplayTrack(): Track? {
        PlaybackEngineBridge.currentTrack?.let { return it }
        val meta = PlaybackEngineBridge.exoPlayer?.mediaMetadata ?: return null
        val title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
        return Track(
            id = PlaybackEngineBridge.exoPlayer?.currentMediaItem?.mediaId ?: title,
            title = title,
            artist = meta.artist?.toString().orEmpty(),
            album = meta.albumTitle?.toString(),
            thumbnailUrl = meta.artworkUri?.toString(),
        )
    }

    private fun requestArtworkIfChanged(uriString: String?) {
        if (uriString == currentArtworkUri) return
        currentArtworkUri = uriString
        currentArtworkBitmap = null
        if (uriString.isNullOrBlank()) return
        artworkLoader?.load(uriString) { bitmap ->
            if (currentArtworkUri != uriString) return@load
            currentArtworkBitmap = bitmap
            syncSessionAndNotification()
        }
    }

    private fun syncSessionAndNotification() {
        val session = mediaSession ?: return
        val track = resolveDisplayTrack()
        if (track == null) {
            dismissNotification(keepSessionActive = false)
            return
        }

        if (!session.isActive) {
            session.isActive = true
        }
        updateMetadata(track)
        updatePlaybackState()

        val player = PlaybackEngineBridge.exoPlayer
        val isPlayingOrStarting = player != null &&
            player.playWhenReady &&
            (player.isPlaying ||
                player.playbackState == Player.STATE_BUFFERING ||
                player.playbackState == Player.STATE_READY)

        val notification = buildMediaNotification(
            session = session,
            track = track,
            isPlaying = isPlayingOrStarting,
            artwork = currentArtworkBitmap,
        )

        if (isPlayingOrStarting) {
            promoteToForeground(notification)
        } else {
            postPausedNotification(notification)
        }
    }

    private fun updateMetadata(track: Track) {
        val session = mediaSession ?: return
        val playerDur = PlaybackEngineBridge.exoPlayer?.duration?.takeIf { it > 0L } ?: 0L
        val trackDur = (track.durationSeconds ?: 0).toLong() * 1000L
        val durationMs = maxOf(playerDur, lastKnownDurationMs, trackDur)
        if (durationMs > 0L) {
            lastKnownDurationMs = durationMs
        }

        val builder = PlatformMediaMetadata.Builder()
            .putString(PlatformMediaMetadata.METADATA_KEY_MEDIA_ID, track.id)
            .putString(PlatformMediaMetadata.METADATA_KEY_TITLE, track.title)
            .putString(PlatformMediaMetadata.METADATA_KEY_ARTIST, track.artist)
            .putString(PlatformMediaMetadata.METADATA_KEY_DISPLAY_TITLE, track.title)
            .putString(PlatformMediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, track.artist)
            .apply {
                if (!track.album.isNullOrBlank()) {
                    putString(PlatformMediaMetadata.METADATA_KEY_ALBUM, track.album)
                }
                if (durationMs > 0L) {
                    putLong(PlatformMediaMetadata.METADATA_KEY_DURATION, durationMs)
                }
                currentArtworkBitmap?.let { bmp ->
                    putBitmap(PlatformMediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
                    putBitmap(PlatformMediaMetadata.METADATA_KEY_DISPLAY_ICON, bmp)
                }
            }
        session.setMetadata(builder.build())
    }

    private fun updatePlaybackState() {
        val session = mediaSession ?: return
        val player = PlaybackEngineBridge.exoPlayer
        val posMs = (player?.currentPosition?.takeIf { it >= 0L } ?: PlaybackEngineBridge.lastKnownPositionMs)
            .coerceAtLeast(0L)
        val (stateCode, speed) = when {
            player == null -> PlaybackState.STATE_PAUSED to 0f
            player.playerError != null -> PlaybackState.STATE_ERROR to 0f
            player.isPlaying -> PlaybackState.STATE_PLAYING to (player.playbackParameters.speed.takeIf { it > 0f } ?: 1f)
            player.playWhenReady && player.playbackState == Player.STATE_BUFFERING -> PlaybackState.STATE_BUFFERING to 0f
            player.playbackState == Player.STATE_IDLE && PlaybackEngineBridge.hasActiveTrack -> PlaybackState.STATE_PAUSED to 0f
            player.playbackState == Player.STATE_ENDED -> PlaybackState.STATE_STOPPED to 0f
            else -> PlaybackState.STATE_PAUSED to 0f
        }

        val liked = PlaybackEngineBridge.isCurrentTrackLiked
        val likeAction = PlaybackState.CustomAction.Builder(
            ACTION_TOGGLE_LIKE,
            if (liked) "Unlike" else "Like",
            if (liked) R.drawable.ic_oui_heart else R.drawable.ic_oui_heart_outline,
        ).build()

        val (orderIcon, orderLabel) = orderIconAndLabel()
        val orderAction = PlaybackState.CustomAction.Builder(
            ACTION_CYCLE_ORDER,
            orderLabel,
            orderIcon,
        ).build()

        val state = PlaybackState.Builder()
            .setActions(SUPPORTED_ACTIONS)
            .setState(stateCode, posMs, speed, SystemClock.elapsedRealtime())
            .addCustomAction(likeAction)
            .addCustomAction(orderAction)
            .build()
        session.setPlaybackState(state)
    }

    private fun buildMediaNotification(
        session: PlatformMediaSession,
        track: Track,
        isPlaying: Boolean,
        artwork: Bitmap?,
    ): Notification {
        ensureNotificationChannel()
        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_oui_skip_previous),
            "Previous",
            buildServiceActionIntent(ACTION_PREVIOUS, REQ_PREV),
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isPlaying) R.drawable.ic_oui_control_pause else R.drawable.ic_oui_control_play,
            ),
            if (isPlaying) "Pause" else "Play",
            buildServiceActionIntent(ACTION_PLAY_PAUSE, REQ_PLAY_PAUSE),
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_oui_skip_next),
            "Next",
            buildServiceActionIntent(ACTION_NEXT, REQ_NEXT),
        ).build()

        val liked = PlaybackEngineBridge.isCurrentTrackLiked
        val likeAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (liked) R.drawable.ic_oui_heart else R.drawable.ic_oui_heart_outline,
            ),
            if (liked) "Unlike" else "Like",
            buildServiceActionIntent(ACTION_TOGGLE_LIKE, REQ_LIKE),
        ).build()

        val (orderIcon, orderLabel) = orderIconAndLabel()
        val orderAction = Notification.Action.Builder(
            Icon.createWithResource(this, orderIcon),
            orderLabel,
            buildServiceActionIntent(ACTION_CYCLE_ORDER, REQ_ORDER),
        ).build()

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(session.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        return Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_music_note)
            .setContentTitle(track.title)
            .setContentText(track.artist)
            .apply {
                if (!track.album.isNullOrBlank()) {
                    setSubText(track.album)
                }
                if (artwork != null) {
                    setLargeIcon(artwork)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                }
            }
            .setContentIntent(buildContentPendingIntent())
            .setDeleteIntent(buildServiceActionIntent(ACTION_STOP, REQ_STOP))
            .setVisibility(
                if (PlaybackEngineBridge.lockScreenPlayerEnabled) {
                    Notification.VISIBILITY_PUBLIC
                } else {
                    Notification.VISIBILITY_SECRET
                },
            )
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(isPlaying)
            .setStyle(mediaStyle)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(likeAction)
            .addAction(orderAction)
            .build()
    }

    private fun promoteToForeground(notification: Notification) {
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
            isForegroundActive = true
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "Foreground start blocked; posting regular notification", e)
            } else {
                Log.w(TAG, "startForeground failed; posting regular notification", e)
            }
            isForegroundActive = false
            runCatching { notificationManager?.notify(NOTIFICATION_ID, notification) }
        }
    }

    private fun postPausedNotification(notification: Notification) {
        if (isForegroundActive) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            isForegroundActive = false
        }
        runCatching { notificationManager?.notify(NOTIFICATION_ID, notification) }
            .onFailure { Log.w(TAG, "notify failed", it) }
    }

    private fun dismissNotification(keepSessionActive: Boolean) {
        if (isForegroundActive) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundActive = false
        }
        runCatching { notificationManager?.cancel(NOTIFICATION_ID) }
        if (!keepSessionActive) {
            mediaSession?.isActive = false
        }
    }

    private fun orderIconAndLabel(): Pair<Int, String> = when {
        PlaybackEngineBridge.shuffleEnabled -> R.drawable.ic_oui_shuffle to "Shuffle"
        PlaybackEngineBridge.repeatMode == RepeatMode.ONE -> R.drawable.ic_oui_repeat_1 to "Repeat one"
        PlaybackEngineBridge.repeatMode == RepeatMode.ALL -> R.drawable.ic_oui_repeat to "Repeat all"
        else -> R.drawable.ic_oui_shuffle to "Shuffle off"
    }

    private fun buildContentPendingIntent(): PendingIntent {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
        }
        return PendingIntent.getActivity(
            this,
            REQ_CONTENT,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun buildServiceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun buildMediaButtonPendingIntent(): PendingIntent {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON).setClass(this, PlaybackService::class.java)
        return PendingIntent.getService(
            this,
            REQ_MEDIA_BUTTON,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun extractMediaKeyEvent(intent: Intent): KeyEvent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        }

    companion object {
        private const val TAG = "PlaybackService"
        private const val SESSION_TAG = "OneUiMusicSession"
        const val NOTIFICATION_CHANNEL_ID = "oneui_music_playback"
        private const val NOTIFICATION_ID = 1001
        private const val RECENT_ACTIVE_WINDOW_MS = 2_000L

        private const val ACTION_PLAY = "com.noah060315.oneuimusic.ACTION_PLAY"
        private const val ACTION_PAUSE = "com.noah060315.oneuimusic.ACTION_PAUSE"
        private const val ACTION_PLAY_PAUSE = "com.noah060315.oneuimusic.ACTION_PLAY_PAUSE"
        private const val ACTION_PREVIOUS = "com.noah060315.oneuimusic.ACTION_PREVIOUS"
        private const val ACTION_NEXT = "com.noah060315.oneuimusic.ACTION_NEXT"
        private const val ACTION_STOP = "com.noah060315.oneuimusic.ACTION_STOP"
        private const val ACTION_CYCLE_ORDER = "com.noah060315.oneuimusic.ACTION_CYCLE_ORDER"
        private const val ACTION_TOGGLE_LIKE = "com.noah060315.oneuimusic.ACTION_TOGGLE_LIKE"

        private const val REQ_CONTENT = 10
        private const val REQ_PREV = 11
        private const val REQ_PLAY_PAUSE = 12
        private const val REQ_NEXT = 13
        private const val REQ_LIKE = 14
        private const val REQ_ORDER = 15
        private const val REQ_STOP = 16
        private const val REQ_MEDIA_BUTTON = 17

        private const val SUPPORTED_ACTIONS: Long =
            PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_STOP or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SEEK_TO
    }
}
