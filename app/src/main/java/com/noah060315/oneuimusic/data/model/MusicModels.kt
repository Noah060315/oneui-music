package com.noah060315.oneuimusic.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class PreferredAudioQuality {
    AUTO,
    HIGH,
    LOW,
}

enum class MediaKind {
    SONG,
    ALBUM,
    PLAYLIST,
    ARTIST,
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val albumId: String? = null,
    val thumbnailUrl: String? = null,
    val durationSeconds: Int? = null,
    val qualityLabel: String = "Hi-Res",
    val isDolbyAtmos: Boolean = false,
) {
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
)

data class HeroBannerSlide(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentColors: List<Long>,
    val browseId: String? = null,
    val query: String? = null,
)

data class MoodChip(
    val id: String,
    val label: String,
    val params: String? = null,
    val fallbackQuery: String? = null,
)

data class FeedSection(
    val title: String,
    val items: List<MediaCardItem>,
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
)

data class HomeFeedData(
    val banners: List<HeroBannerSlide>,
    val chips: List<MoodChip>,
    val listenAgain: List<MediaCardItem>,
    val mixedForYou: List<MediaCardItem>,
    val extraSections: List<FeedSection> = emptyList(),
    val isLive: Boolean = false,
)

data class DiscoverFeedData(
    val moodsAndGenres: List<MediaCardItem>,
    val chartSections: List<FeedSection>,
    val isLive: Boolean = false,
)

data class DetailPageData(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val tracks: List<Track>,
    val kind: MediaKind,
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

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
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
