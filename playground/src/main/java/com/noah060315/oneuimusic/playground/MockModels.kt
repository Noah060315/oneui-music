package com.noah060315.oneuimusic.playground

enum class MediaKind {
    SONG,
    ALBUM,
    PLAYLIST,
    ARTIST,
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val albumId: String? = null,
    val thumbnailUrl: String? = null,
    val durationSeconds: Int? = null,
    val qualityLabel: String = "",
    val isDolbyAtmos: Boolean = false,
    val playlistSetVideoId: String? = null,
    val musicVideoType: String? = null,
    val localUri: String? = null,
    val mimeType: String? = null,
) {
    val isLocal: Boolean
        get() = !localUri.isNullOrBlank()

    val subtitleText: String
        get() = if (qualityLabel.isNotBlank()) "$artist • $qualityLabel" else artist
}

data class MediaCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String? = null,
    val thumbnailUrl: String? = null,
    val kind: MediaKind,
    val videoId: String? = null,
    val browseId: String? = null,
    val playlistId: String? = null,
    val fallbackSearchQuery: String? = null,
    val accentStart: Long? = null,
    val accentEnd: Long? = null,
    val musicVideoType: String? = null,
)

data class TimedLyricLine(
    val text: String,
    val startMillis: Long,
    val endMillis: Long,
)

data class LyricsState(
    val isLoading: Boolean = false,
    val syncedLines: List<TimedLyricLine> = emptyList(),
    val plainText: String? = null,
)

data class AudioStreamInfo(
    val formatLabel: String = "",
    val codec: String? = null,
    val container: String? = null,
    val mimeType: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val channelCount: Int? = null,
    val loudnessDb: Double? = null,
    val contentLengthBytes: Long? = null,
    val itag: Int? = null,
    val protocol: String? = null,
    val sourceLabel: String = "",
    val clientName: String? = null,
    val profileId: String? = null,
    val qualityMode: String? = null,
    val resolutionNote: String? = null,
)

data class AudioRouteStatus(
    val deviceLabel: String = "System audio",
    val isGalaxyBuds: Boolean = false,
    val isBluetooth: Boolean = false,
    val isSpatialActive: Boolean = false,
    val isDirectMultichannel: Boolean = false,
    val isAtmosCapable: Boolean = false,
    val decoderSummary: String = "System decoder • Standard path",
) {
    val activePathBadge: String
        get() = when {
            isAtmosCapable && isGalaxyBuds -> "Dolby Atmos • Galaxy Buds"
            isSpatialActive && isGalaxyBuds -> "Spatial Audio • Galaxy Buds"
            isAtmosCapable && isDirectMultichannel -> "Direct Multichannel • Atmos"
            isAtmosCapable -> "Dolby Atmos"
            isSpatialActive -> "Spatial Audio • Direct"
            isDirectMultichannel -> "Direct Multichannel"
            isGalaxyBuds -> "Galaxy Buds • System"
            else -> ""
        }
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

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

fun formatDurationSeconds(seconds: Int?): String {
    if (seconds == null || seconds < 0) return "--:--"
    val mins = seconds / 60
    val secs = seconds % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}

fun formatDurationMillis(millis: Long): String {
    if (millis <= 0L) return "0:00"
    val totalSeconds = millis / 1000L
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

object MockCatalog {
    const val COVER_THE_DOOR = "res://cover_the_door"
    const val COVER_LOSE_CONTROL = "res://cover_lose_control"
    const val COVER_BAD_DREAMS = "res://cover_bad_dreams"

    val tracks: List<Track> = listOf(
        Track(
            id = "the_door",
            title = "The Door",
            artist = "Teddy Swims",
            album = "I've Tried Everything But Therapy (Part 1)",
            thumbnailUrl = COVER_THE_DOOR,
            durationSeconds = 212,
            qualityLabel = "AAC 256k",
        ),
        Track(
            id = "lose_control",
            title = "Lose Control",
            artist = "Teddy Swims",
            album = "I've Tried Everything But Therapy (Part 1)",
            thumbnailUrl = COVER_LOSE_CONTROL,
            durationSeconds = 210,
            qualityLabel = "AAC 256k",
        ),
        Track(
            id = "bad_dreams",
            title = "Bad Dreams",
            artist = "Teddy Swims",
            album = "I've Tried Everything But Therapy (Part 2)",
            thumbnailUrl = COVER_BAD_DREAMS,
            durationSeconds = 184,
            qualityLabel = "AAC 256k",
        ),
    )

    val defaultStreamInfo = AudioStreamInfo(
        formatLabel = "AAC 256k",
        codec = "mp4a.40.2",
        container = "MP4",
        mimeType = "audio/mp4",
        bitrateKbps = 256,
        sampleRateHz = 48000,
        channelCount = 2,
        loudnessDb = -2.4,
        contentLengthBytes = 6_812_400L,
        itag = 141,
        protocol = "Mockup (No Audio)",
        sourceLabel = "Design Playground",
        clientName = "PLAYGROUND",
        profileId = "mock-ui-preview",
        qualityMode = "Simulated",
        resolutionNote = "Silent timer only — no audio playback",
    )

    val defaultAudioRoute = AudioRouteStatus(
        deviceLabel = "Mock Output (Muted)",
        decoderSummary = "UI Playground • No audio playback",
    )

    val initialPlaylists: List<MediaCardItem> = listOf(
        MediaCardItem(
            id = "pl_late_night",
            title = "Late Night Soul",
            subtitle = "12 songs • Mock playlist",
            thumbnailUrl = COVER_THE_DOOR,
            kind = MediaKind.PLAYLIST,
            playlistId = "pl_late_night",
        ),
        MediaCardItem(
            id = "pl_design_lab",
            title = "Design Lab Picks",
            subtitle = "3 songs • Mock playlist",
            thumbnailUrl = COVER_BAD_DREAMS,
            kind = MediaKind.PLAYLIST,
            playlistId = "pl_design_lab",
        ),
    )

    fun lyricsFor(track: Track): LyricsState {
        val totalMs = ((track.durationSeconds ?: 200) * 1000L).coerceAtLeast(36_000L)
        val previewLines = listOf(
            "${track.title} — ${track.artist}",
            "Synced lyrics layout preview",
            "No actual audio is playing",
            "Tap any line to seek timeline",
            "Fluid frosted glass design lab",
            "Watch colors drift below the midpoint",
            "Check specular grain under active hues",
            "Test typography weight and spacing",
            "Notice how neighboring lines dim out",
            "Tap the album art to flip back",
            "Try pausing for the scale bounce",
            "Drag the top bar down to collapse",
            "Inspect the floating mini player pill",
            "Skip next to test cover color shifts",
            "Toggle Dark and Light behind the sheet",
            "Edit NowPlayingSheet.kt to experiment",
            "Rebuild quickly with :playground:assembleDebug",
            "Looping mock timer • end of preview",
        )
        val stepMs = totalMs / previewLines.size
        val lines = previewLines.mapIndexed { idx, text ->
            val start = idx * stepMs
            val end = if (idx == previewLines.lastIndex) totalMs else (idx + 1) * stepMs
            TimedLyricLine(text = text, startMillis = start, endMillis = end)
        }
        return LyricsState(isLoading = false, syncedLines = lines)
    }

    fun initialPlayerState(): PlayerUiState {
        val first = tracks.first()
        return PlayerUiState(
            currentTrack = first,
            isPlaying = true,
            isBuffering = false,
            positionMs = 24_000L,
            durationMs = (first.durationSeconds ?: 212) * 1000L,
            queue = tracks,
            currentIndex = 0,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
            audioFormatBadge = defaultStreamInfo.formatLabel,
            audioStreamInfo = defaultStreamInfo,
            audioRoute = defaultAudioRoute,
            lyrics = lyricsFor(first),
        )
    }
}
