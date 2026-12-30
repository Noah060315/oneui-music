package com.noah060315.oneuimusic.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioOffloadSupportProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.metrolist.innertubex.extraction.PlayableStream
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.data.Ipv4PreferredDns
import com.noah060315.oneuimusic.data.model.Track
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * In-process bridge exposing the active Media3 [ExoPlayer] hosted inside [PlaybackService]
 * so local `content://` tracks, custom `Direct` headers, `HlsMediaSource`, and `SabrDataSource`
 * all play through system platform decoders with direct multichannel / Spatial / Atmos routing.
 */
object PlaybackEngineBridge {
    @Volatile
    var exoPlayer: ExoPlayer? = null
        internal set

    @Volatile
    var mediaHttpClient: OkHttpClient? = null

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

    var onPlayerAttached: ((ExoPlayer) -> Unit)? = null
    var onSkipNextRequested: (() -> Unit)? = null
    var onSkipPreviousRequested: (() -> Unit)? = null
    var onToggleLikeRequested: (() -> Unit)? = null
    var onLikeStateChanged: ((Boolean) -> Unit)? = null
    var onActiveTrackChanged: ((Boolean) -> Unit)? = null
    var onServiceStopping: (() -> Unit)? = null
    var onPlaybackEnded: (() -> Unit)? = null
    var onPlaybackError: ((PlaybackException) -> Unit)? = null
    var onIsPlayingChanged: ((Boolean) -> Unit)? = null
    var onBufferingChanged: ((Boolean) -> Unit)? = null

    private fun resolveMediaOkHttpClient(): OkHttpClient = mediaHttpClient ?: fallbackMediaHttpClient

    fun updateActiveTrack(hasTrack: Boolean) {
        hasActiveTrack = hasTrack
        onActiveTrackChanged?.invoke(hasTrack)
    }

    fun updateLikedState(liked: Boolean) {
        isCurrentTrackLiked = liked
        onLikeStateChanged?.invoke(liked)
    }

    @OptIn(UnstableApi::class)
    fun stopCurrent(player: ExoPlayer) {
        isTrackTransitioning = true
        player.playWhenReady = false
        player.stop()
    }

    @OptIn(UnstableApi::class)
    fun playLocal(
        context: Context,
        player: ExoPlayer,
        track: Track,
        startPositionMs: Long = 0L,
    ) {
        val localUri = track.localUri ?: return
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(track.thumbnailUrl?.let(Uri::parse))
            .build()

        val item = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(localUri))
            .setMimeType(track.mimeType)
            .setMediaMetadata(metadata)
            .build()

        val factory = DefaultDataSource.Factory(context.applicationContext)
        val source = ProgressiveMediaSource.Factory(factory).createMediaSource(item)
        isTrackTransitioning = false
        player.setMediaSource(source, startPositionMs)
        player.prepare()
        player.playWhenReady = true
    }

    @OptIn(UnstableApi::class)
    fun playStream(
        player: ExoPlayer,
        track: Track,
        playable: PlayableStream,
        startPositionMs: Long = 0L,
    ) {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(track.thumbnailUrl?.let(Uri::parse))
            .build()

        val source = when (playable) {
            is PlayableStream.Direct -> {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(playable.audioUrl)
                    .setMediaMetadata(metadata)
                    .build()
                val httpFactory = OkHttpDataSource.Factory(resolveMediaOkHttpClient())
                    .setDefaultRequestProperties(playable.stream.headers)
                val contentLength = playable.stream.contentLengthBytes
                val dataSourceFactory: DataSource.Factory = if (contentLength != null && contentLength > 0L) {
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
                ProgressiveMediaSource.Factory(dataSourceFactory)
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
                    playbackPositionMs = { player.currentPosition.coerceAtLeast(0L) },
                    startMs = startPositionMs,
                )
                ProgressiveMediaSource.Factory(factory)
                    .setContinueLoadingCheckIntervalBytes(PROGRESSIVE_LOAD_CHECK_INTERVAL_BYTES)
                    .createMediaSource(item)
            }
        }

        isTrackTransitioning = false
        player.setMediaSource(source, startPositionMs)
        player.prepare()
        player.playWhenReady = true
    }

    private const val PROGRESSIVE_LOAD_CHECK_INTERVAL_BYTES = 65_536
}

/**
 * Exposes Previous and Next transport commands in the system MediaSession notification even when
 * ExoPlayer itself holds only the single currently streaming MediaItem.
 */
@OptIn(UnstableApi::class)
private class QueueAwareForwardingPlayer(player: ExoPlayer) : ForwardingPlayer(player) {
    private val wrappedListeners = HashMap<Player.Listener, Player.Listener>()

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

    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        return if (hasTrack()) {
            base.buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                )
                .build()
        } else {
            base
        }
    }

    override fun isCommandAvailable(command: Int): Boolean {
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

    override fun play() {
        if (PlaybackEngineBridge.isTrackTransitioning) return
        super.play()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady && PlaybackEngineBridge.isTrackTransitioning) return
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
    private val mainHandler = Handler(Looper.getMainLooper())

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            PlaybackEngineBridge.onIsPlayingChanged?.invoke(isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            PlaybackEngineBridge.onBufferingChanged?.invoke(playbackState == Player.STATE_BUFFERING)
            if (playbackState == Player.STATE_ENDED) {
                PlaybackEngineBridge.onPlaybackEnded?.invoke()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            PlaybackEngineBridge.onPlaybackError?.invoke(error)
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(TOGGLE_LIKE_COMMAND)
                .build()
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                .buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                )
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder()
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .setMediaButtonPreferences(listOf(buildLikeButton(PlaybackEngineBridge.isCurrentTrackLiked)))
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == ACTION_TOGGLE_LIKE) {
                PlaybackEngineBridge.onToggleLikeRequested?.invoke()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    private fun buildLikeButton(isLiked: Boolean): CommandButton =
        CommandButton.Builder(
            if (isLiked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED,
        )
            .setDisplayName(if (isLiked) "Unlike" else "Like")
            .setSessionCommand(TOGGLE_LIKE_COMMAND)
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW)
            .build()

    override fun onCreate() {
        super.onCreate()

        // Always route through platform/system decoders so built-in Samsung audio paths
        // (direct multichannel, Dolby Atmos, 360 Audio / Spatializer for Galaxy Buds) stay active.
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(true)
                .setEnableAudioTrackPlaybackParams(true)
                .setAudioOffloadSupportProvider(DefaultAudioOffloadSupportProvider(context))
                .build()
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            setMediaCodecSelector(MediaCodecSelector.DEFAULT)
            setEnableDecoderFallback(true)
            setEnableAudioFloatOutput(true)
            setEnableAudioTrackPlaybackParams(true)
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 500, 1_500)
            .setBufferDurationsMsForStreaming(15_000, 50_000, 500, 1_500)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                val offloadPrefs = TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(
                        TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED,
                    )
                    .setIsGaplessSupportRequired(true)
                    .build()
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setAudioOffloadPreferences(offloadPrefs)
                    .build()
                addListener(playerListener)
            }

        val forwardingPlayer = QueueAwareForwardingPlayer(player)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivity)
            .setMediaButtonPreferences(listOf(buildLikeButton(PlaybackEngineBridge.isCurrentTrackLiked)))
            .setCallback(sessionCallback)
            .build()

        PlaybackEngineBridge.onLikeStateChanged = { liked ->
            mainHandler.post {
                mediaSession?.setMediaButtonPreferences(listOf(buildLikeButton(liked)))
            }
        }
        PlaybackEngineBridge.onActiveTrackChanged = {
            mainHandler.post {
                forwardingPlayer.notifyAvailableCommandsChanged()
            }
        }

        PlaybackEngineBridge.exoPlayer = player
        PlaybackEngineBridge.onPlayerAttached?.invoke(player)

        // Ensure controller hooks are wired even if service restarts independently
        (application as? SamsungMusicApplication)?.let { app ->
            runCatching { app.container.playerController.bindBridgeCallbacks() }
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
        PlaybackEngineBridge.onServiceStopping?.invoke()
        PlaybackEngineBridge.onLikeStateChanged = null
        PlaybackEngineBridge.onActiveTrackChanged = null
        PlaybackEngineBridge.exoPlayer?.removeListener(playerListener)
        PlaybackEngineBridge.exoPlayer = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val ACTION_TOGGLE_LIKE = "com.noah060315.oneuimusic.ACTION_TOGGLE_LIKE"
        val TOGGLE_LIKE_COMMAND = SessionCommand(ACTION_TOGGLE_LIKE, Bundle.EMPTY)
    }
}
