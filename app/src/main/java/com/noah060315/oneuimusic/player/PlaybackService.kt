package com.noah060315.oneuimusic.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.metrolist.innertubex.extraction.PlayableStream
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.data.model.Track

/**
 * In-process bridge exposing the active Media3 [ExoPlayer] hosted inside [PlaybackService]
 * so custom `Direct` headers, `HlsMediaSource`, and `SabrDataSource` can be loaded while
 * preserving full Android `MediaSession` lockscreen/notification integration.
 */
object PlaybackEngineBridge {
    @Volatile
    var exoPlayer: ExoPlayer? = null
        internal set

    var onPlayerAttached: ((ExoPlayer) -> Unit)? = null
    var onSkipNextRequested: (() -> Unit)? = null
    var onSkipPreviousRequested: (() -> Unit)? = null
    var onPlaybackEnded: (() -> Unit)? = null
    var onPlaybackError: ((PlaybackException) -> Unit)? = null
    var onIsPlayingChanged: ((Boolean) -> Unit)? = null
    var onBufferingChanged: ((Boolean) -> Unit)? = null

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
            .setArtworkUri(track.thumbnailUrl?.let { android.net.Uri.parse(it) })
            .build()

        val source = when (playable) {
            is PlayableStream.Direct -> {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(playable.audioUrl)
                    .setMediaMetadata(metadata)
                    .build()
                val factory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setDefaultRequestProperties(playable.stream.headers)
                ProgressiveMediaSource.Factory(factory).createMediaSource(item)
            }
            is PlayableStream.Hls -> {
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(playable.url)
                    .setMediaMetadata(metadata)
                    .build()
                val factory = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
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
                ProgressiveMediaSource.Factory(factory).createMediaSource(item)
            }
        }

        player.setMediaSource(source, startPositionMs)
        player.prepare()
        player.playWhenReady = true
    }
}

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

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

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(playerListener)
            }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()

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
            stopSelf()
        }
    }

    override fun onDestroy() {
        PlaybackEngineBridge.exoPlayer?.removeListener(playerListener)
        PlaybackEngineBridge.exoPlayer = null
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
