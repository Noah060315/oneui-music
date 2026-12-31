package com.noah060315.oneuimusic.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.BitmapLoader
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
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.metrolist.innertubex.extraction.PlayableStream
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.data.Ipv4PreferredDns
import com.noah060315.oneuimusic.data.local.LocalResolverDao
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ArtworkUrlOptimizer
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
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
 * Loads notification artwork through the process-wide Coil singleton so Media3 notification cards
 * hit the same memory/disk cache as Compose screens.
 */
@OptIn(UnstableApi::class)
private class CoilBitmapLoader(context: Context) : BitmapLoader {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()

    override fun supportsMimeType(mimeType: String): Boolean =
        mimeType.startsWith("image/", ignoreCase = true)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        runCatching {
            executor.execute {
                try {
                    val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
                    if (bitmap != null) {
                        future.set(bitmap)
                    } else {
                        future.setException(IllegalArgumentException("Could not decode artwork bytes"))
                    }
                } catch (t: Throwable) {
                    future.setException(t)
                }
            }
        }.onFailure { future.setException(it) }
        return future
    }

    fun shutdown() {
        executor.shutdownNow()
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val optimized = if (uri.scheme == "http" || uri.scheme == "https") {
            ArtworkUrlOptimizer.optimize(uri.toString(), ArtworkTier.LARGE) ?: uri.toString()
        } else {
            uri
        }
        val request = ImageRequest.Builder(appContext)
            .data(optimized)
            .size(544)
            .allowHardware(false)
            .target(
                onSuccess = { image ->
                    runCatching { image.toBitmap() }
                        .onSuccess { future.set(it) }
                        .onFailure { future.setException(it) }
                },
                onError = {
                    future.setException(IllegalStateException("Artwork load failed"))
                },
            )
            .build()
        runCatching {
            SingletonImageLoader.get(appContext).enqueue(request)
        }.onFailure {
            future.setException(it)
        }
        return future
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
    var isCurrentTrackLiked: Boolean = false

    @Volatile
    var shuffleEnabled: Boolean = false

    @Volatile
    var repeatMode: RepeatMode = RepeatMode.OFF

    @Volatile
    var lastKnownPositionMs: Long = 0L

    var onPlayerAttached: ((ExoPlayer) -> Unit)? = null
    var onSkipNextRequested: (() -> Unit)? = null
    var onSkipPreviousRequested: (() -> Unit)? = null
    var onResumeRequested: (() -> Unit)? = null
    var onToggleLikeRequested: (() -> Unit)? = null
    var onCyclePlaybackOrderRequested: (() -> Unit)? = null
    var onSetShuffleRequested: ((Boolean) -> Unit)? = null
    var onSetRepeatRequested: ((RepeatMode) -> Unit)? = null
    var onLikeStateChanged: ((Boolean) -> Unit)? = null
    var onPlaybackOrderChanged: ((Boolean, RepeatMode) -> Unit)? = null
    var onActiveTrackChanged: ((Boolean) -> Unit)? = null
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

    fun updateLikedState(liked: Boolean) {
        isCurrentTrackLiked = liked
        onLikeStateChanged?.invoke(liked)
    }

    fun updatePlaybackOrder(shuffle: Boolean, repeat: RepeatMode) {
        shuffleEnabled = shuffle
        repeatMode = repeat
        onPlaybackOrderChanged?.invoke(shuffle, repeat)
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
            player.setAudioAttributes(updatedAttributes, false)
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
 * Exposes Previous, Next, Shuffle, and Repeat commands in the system MediaSession notification
 * even when ExoPlayer itself holds only the single currently playing MediaItem.
 */
@OptIn(UnstableApi::class)
private class QueueAwareForwardingPlayer(player: ExoPlayer) : ForwardingPlayer(player) {
    private val wrappedListeners = ConcurrentHashMap<Player.Listener, Player.Listener>()

    private fun hasTrack(): Boolean =
        PlaybackEngineBridge.hasActiveTrack || super.getMediaItemCount() > 0

    override fun addListener(listener: Player.Listener) {
        val wrapper = wrappedListeners.getOrPut(listener) {
            object : Player.Listener by listener {
                override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                    listener.onAvailableCommandsChanged(this@QueueAwareForwardingPlayer.availableCommands)
                }
            }
        }
        super.addListener(wrapper)
    }

    override fun removeListener(listener: Player.Listener) {
        val wrapper = wrappedListeners.remove(listener) ?: listener
        super.removeListener(wrapper)
    }

    fun notifyAvailableCommandsChanged() {
        val commands = availableCommands
        wrappedListeners.keys.toList().forEach { it.onAvailableCommandsChanged(commands) }
    }

    fun notifyPlaybackOrderChanged() {
        val playerRepeat = repeatMode
        val playerShuffle = shuffleModeEnabled
        wrappedListeners.keys.toList().forEach { listener ->
            listener.onRepeatModeChanged(playerRepeat)
            listener.onShuffleModeEnabledChanged(playerShuffle)
        }
    }

    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        return if (hasTrack()) {
            base.buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SET_REPEAT_MODE,
                    Player.COMMAND_SET_SHUFFLE_MODE,
                )
                .build()
        } else {
            base.buildUpon()
                .addAll(
                    Player.COMMAND_SET_REPEAT_MODE,
                    Player.COMMAND_SET_SHUFFLE_MODE,
                )
                .build()
        }
    }

    override fun isCommandAvailable(command: Int): Boolean {
        if (command == Player.COMMAND_SET_REPEAT_MODE || command == Player.COMMAND_SET_SHUFFLE_MODE) {
            return true
        }
        if (hasTrack() &&
            (command == Player.COMMAND_SEEK_TO_PREVIOUS ||
                command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
                command == Player.COMMAND_SEEK_TO_NEXT ||
                command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        ) {
            return true
        }
        return super.isCommandAvailable(command)
    }

    override fun getRepeatMode(): Int = when (PlaybackEngineBridge.repeatMode) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    override fun setRepeatMode(repeatMode: Int) {
        val mapped = when (repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        PlaybackEngineBridge.onSetRepeatRequested?.invoke(mapped)
    }

    override fun getShuffleModeEnabled(): Boolean = PlaybackEngineBridge.shuffleEnabled

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        PlaybackEngineBridge.onSetShuffleRequested?.invoke(shuffleModeEnabled)
    }

    override fun play() {
        if (PlaybackEngineBridge.isTrackTransitioning) return
        if (mediaItemCount == 0 && hasTrack()) {
            PlaybackEngineBridge.onResumeRequested?.invoke()
            return
        }
        super.play()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady && PlaybackEngineBridge.isTrackTransitioning) return
        if (playWhenReady && mediaItemCount == 0 && hasTrack()) {
            PlaybackEngineBridge.onResumeRequested?.invoke()
            return
        }
        super.setPlayWhenReady(playWhenReady)
    }

    override fun hasNextMediaItem(): Boolean = hasTrack()

    override fun hasPreviousMediaItem(): Boolean = hasTrack()

    override fun seekToNext() {
        PlaybackEngineBridge.onSkipNextRequested?.invoke()
    }

    override fun seekToNextMediaItem() {
        PlaybackEngineBridge.onSkipNextRequested?.invoke()
    }

    override fun seekToPrevious() {
        PlaybackEngineBridge.onSkipPreviousRequested?.invoke()
    }

    override fun seekToPreviousMediaItem() {
        PlaybackEngineBridge.onSkipPreviousRequested?.invoke()
    }
}

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var coilBitmapLoader: CoilBitmapLoader? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            PlaybackEngineBridge.onIsPlayingChanged?.invoke(isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            PlaybackEngineBridge.onBufferingChanged?.invoke(playbackState == Player.STATE_BUFFERING)
            if (playbackState == Player.STATE_READY) {
                val player = PlaybackEngineBridge.exoPlayer
                val dur = player?.duration ?: C.TIME_UNSET
                if (dur > 0L) {
                    PlaybackEngineBridge.onAudioDurationReady?.invoke(dur)
                }
            } else if (playbackState == Player.STATE_ENDED) {
                PlaybackEngineBridge.onPlaybackEnded?.invoke()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            PlaybackEngineBridge.onPlaybackError?.invoke(error)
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

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(CYCLE_ORDER_COMMAND)
                .add(TOGGLE_LIKE_COMMAND)
                .build()
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                .buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SET_REPEAT_MODE,
                    Player.COMMAND_SET_SHUFFLE_MODE,
                )
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder()
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .setMediaButtonPreferences(currentNotificationButtons())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = when (customCommand.customAction) {
            ACTION_CYCLE_ORDER -> {
                PlaybackEngineBridge.onCyclePlaybackOrderRequested?.invoke()
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            ACTION_TOGGLE_LIKE -> {
                PlaybackEngineBridge.onToggleLikeRequested?.invoke()
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            else -> super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    private fun currentNotificationButtons(): List<CommandButton> =
        buildNotificationButtons(
            shuffleEnabled = PlaybackEngineBridge.shuffleEnabled,
            repeatMode = PlaybackEngineBridge.repeatMode,
            isLiked = PlaybackEngineBridge.isCurrentTrackLiked,
        )

    private fun buildNotificationButtons(
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        isLiked: Boolean,
    ): List<CommandButton> {
        val likeButton = CommandButton.Builder(
            if (isLiked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED,
        )
            .setDisplayName(if (isLiked) "Unlike" else "Like")
            .setSessionCommand(TOGGLE_LIKE_COMMAND)
            .setSlots(CommandButton.SLOT_BACK_SECONDARY)
            .build()
        val (orderIcon, orderLabel) = when {
            shuffleEnabled -> CommandButton.ICON_SHUFFLE_ON to "Shuffle"
            repeatMode == RepeatMode.ONE -> CommandButton.ICON_REPEAT_ONE to "Repeat one"
            repeatMode == RepeatMode.ALL -> CommandButton.ICON_REPEAT_ALL to "Repeat all"
            else -> CommandButton.ICON_SHUFFLE_OFF to "Shuffle"
        }
        val orderButton = CommandButton.Builder(orderIcon)
            .setDisplayName(orderLabel)
            .setSessionCommand(CYCLE_ORDER_COMMAND)
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW)
            .build()
        return listOf(likeButton, orderButton)
    }

    private fun ensureNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
                val channel = android.app.NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    android.app.NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = getString(R.string.notification_channel_description)
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_stat_music_note)
            }
        setMediaNotificationProvider(notificationProvider)

        // Route strictly through built-in platform hardware decoders with zero bundled software overrides.
        // Disable global 32-bit float output so 16-bit and 24-bit stereo FLAC/WAV stay native integer PCM
        // without triggering Samsung's Hi-Res float upscaler HAL mismatch.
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

        val forwardingPlayer = QueueAwareForwardingPlayer(player)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val rawBitmapLoader = CoilBitmapLoader(this).also { coilBitmapLoader = it }
        val bitmapLoader = CacheBitmapLoader(rawBitmapLoader)
        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(bitmapLoader)
            .setMediaButtonPreferences(currentNotificationButtons())
            .setCallback(sessionCallback)
            .build()

        PlaybackEngineBridge.directMultichannelMonitor?.onCapabilitiesChanged = {
            mainHandler.post {
                trackSelector?.let { selector ->
                    selector.setParameters(selector.buildUponParameters())
                }
            }
        }

        PlaybackEngineBridge.onLikeStateChanged = {
            mainHandler.post {
                mediaSession?.setMediaButtonPreferences(currentNotificationButtons())
            }
        }
        PlaybackEngineBridge.onPlaybackOrderChanged = { _, _ ->
            mainHandler.post {
                forwardingPlayer.notifyPlaybackOrderChanged()
                mediaSession?.setMediaButtonPreferences(currentNotificationButtons())
            }
        }
        PlaybackEngineBridge.onActiveTrackChanged = {
            mainHandler.post {
                forwardingPlayer.notifyAvailableCommandsChanged()
            }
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
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            PlaybackEngineBridge.onServiceStopping?.invoke()
            stopSelf()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        PlaybackEngineBridge.onServiceStopping?.invoke()
        PlaybackEngineBridge.directMultichannelMonitor?.onCapabilitiesChanged = null
        PlaybackEngineBridge.onLikeStateChanged = null
        PlaybackEngineBridge.onPlaybackOrderChanged = null
        PlaybackEngineBridge.onActiveTrackChanged = null
        PlaybackEngineBridge.exoPlayer?.removeAnalyticsListener(analyticsListener)
        PlaybackEngineBridge.exoPlayer?.removeListener(playerListener)
        PlaybackEngineBridge.exoPlayer = null
        trackSelector = null
        coilBitmapLoader?.shutdown()
        coilBitmapLoader = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val NOTIFICATION_CHANNEL_ID = "oneui_music_playback"
        const val ACTION_CYCLE_ORDER = "com.noah060315.oneuimusic.ACTION_CYCLE_ORDER"
        const val ACTION_TOGGLE_LIKE = "com.noah060315.oneuimusic.ACTION_TOGGLE_LIKE"
        val CYCLE_ORDER_COMMAND = SessionCommand(ACTION_CYCLE_ORDER, Bundle.EMPTY)
        val TOGGLE_LIKE_COMMAND = SessionCommand(ACTION_TOGGLE_LIKE, Bundle.EMPTY)
    }
}
