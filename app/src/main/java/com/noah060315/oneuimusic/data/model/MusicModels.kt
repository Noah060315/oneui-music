package com.noah060315.oneuimusic.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class PreferredAudioQuality {
    AUTO,
    HIGH,
    LOW,
}

@Serializable
enum class HomeRowOrderMode {
    AUTOMATIC,
    MANUAL,
}

@Serializable
enum class MediaKind {
    SONG,
    ALBUM,
    PLAYLIST,
    ARTIST,
}

@Serializable
data class ArtistUiModel(
    val name: String,
    val browseId: String? = null,
) {
    val normalizedBrowseId: String?
        get() = browseId?.trim()?.takeIf { it.isNotEmpty() }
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
    val qualityLabel: String = "",
    val isDolbyAtmos: Boolean = false,
    val playlistSetVideoId: String? = null,
    val musicVideoType: String? = null,
    val localUri: String? = null,
    val mimeType: String? = null,
    val artists: List<ArtistUiModel> = emptyList(),
) {
    val isLocal: Boolean
        get() = !localUri.isNullOrBlank()

    val subtitleText: String
        get() = if (qualityLabel.isNotBlank()) "$artist • $qualityLabel" else artist

    fun resolvedArtists(): List<ArtistUiModel> {
        if (artists.isNotEmpty()) {
            return artists.mapNotNull { entry ->
                val cleanName = entry.name.trim()
                if (cleanName.isEmpty()) null else ArtistUiModel(cleanName, entry.normalizedBrowseId)
            }
        }
        return artist.split(", ")
            .mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty() || clean.equals("YouTube Music", ignoreCase = true) || clean.equals("Unknown artist", ignoreCase = true)) {
                    null
                } else {
                    ArtistUiModel(name = clean, browseId = null)
                }
            }
    }
}

@Serializable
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
    val artists: List<ArtistUiModel> = emptyList(),
    val albumId: String? = null,
    val albumTitle: String? = null,
) {
    fun resolvedArtists(): List<ArtistUiModel> {
        if (artists.isNotEmpty()) {
            return artists.mapNotNull { entry ->
                val cleanName = entry.name.trim()
                if (cleanName.isEmpty()) null else ArtistUiModel(cleanName, entry.normalizedBrowseId)
            }
        }
        if (kind == MediaKind.ARTIST) {
            return listOf(ArtistUiModel(title.trim(), browseId?.trim()?.takeIf { it.isNotEmpty() }))
        }
        val primaryPart = subtitle.substringBefore(" •").trim()
        return primaryPart.split(", ")
            .mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty() || clean in setOf("Selected", "Album", "Artist", "Playlist", "Mood & Genre", "Auto playlist")) {
                    null
                } else {
                    ArtistUiModel(name = clean, browseId = null)
                }
            }
    }
}

@Serializable
data class HeroBannerSlide(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentColors: List<Long>,
    val browseId: String? = null,
    val query: String? = null,
    val thumbnailUrl: String? = null,
    val tracks: List<MediaCardItem> = emptyList(),
    val kicker: String = "",
    val footerTitle: String = "",
    val footerSubtitle: String = "",
    val featuredItem: MediaCardItem? = null,
)

@Serializable
data class MoodChip(
    val id: String,
    val label: String,
    val params: String? = null,
    val fallbackQuery: String? = null,
)

@Serializable
enum class HomeShelfStyle {
    CAROUSEL,
    COMPACT_GRID,
    VERTICAL_LIST,
}

@Serializable
data class FeedSection(
    val title: String,
    val items: List<MediaCardItem>,
    val moreBrowseId: String? = null,
    val moreParams: String? = null,
    val style: HomeShelfStyle = HomeShelfStyle.CAROUSEL,
)

@Serializable
data class HomeFeedData(
    val banners: List<HeroBannerSlide> = emptyList(),
    val chips: List<MoodChip> = emptyList(),
    val quickPicksTitle: String = "Quick picks",
    val quickPicks: List<MediaCardItem> = emptyList(),
    val listenAgain: List<MediaCardItem> = emptyList(),
    val mixedForYou: List<MediaCardItem> = emptyList(),
    val extraSections: List<FeedSection> = emptyList(),
    val isLive: Boolean = false,
    val continuationToken: String? = null,
    val continuationVisitorData: String? = null,
    val isLoadingMore: Boolean = false,
) {
    val hasMore: Boolean
        get() = !continuationToken.isNullOrBlank()

    val hasContent: Boolean
        get() = banners.isNotEmpty() ||
            quickPicks.isNotEmpty() ||
            listenAgain.isNotEmpty() ||
            mixedForYou.isNotEmpty() ||
            extraSections.isNotEmpty()

    companion object {
        fun empty(): HomeFeedData = HomeFeedData()
    }
}

@Serializable
data class DiscoverFeedData(
    val moodsAndGenres: List<MediaCardItem> = emptyList(),
    val chartSections: List<FeedSection> = emptyList(),
    val isLive: Boolean = false,
) {
    val hasContent: Boolean
        get() = moodsAndGenres.isNotEmpty() || chartSections.isNotEmpty()

    companion object {
        fun empty(): DiscoverFeedData = DiscoverFeedData()
    }
}

data class DetailPageData(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val tracks: List<Track>,
    val kind: MediaKind,
    val isUserEditablePlaylist: Boolean = false,
    val artists: List<ArtistUiModel> = emptyList(),
    val continuationToken: String? = null,
    val continuationVisitorData: String? = null,
    val isLoadingMore: Boolean = false,
) {
    val hasMore: Boolean
        get() = !continuationToken.isNullOrBlank()
}

data class ArtistPageData(
    val browseId: String,
    val name: String,
    val bannerUrl: String? = null,
    val subscriberOrListenerText: String? = null,
    val description: String? = null,
    val isVerified: Boolean = true,
    val popularSongs: List<Track> = emptyList(),
    val popularMoreBrowseId: String? = null,
    val popularMoreParams: String? = null,
    val popularContinuationToken: String? = null,
    val popularContinuationVisitorData: String? = null,
    val latestRelease: MediaCardItem? = null,
    val sections: List<FeedSection> = emptyList(),
)

@Serializable
enum class LocalFormatTier(val id: String, val displayLabel: String) {
    ATMOS("ATMOS", "Dolby Atmos"),
    LOSSLESS("LOSSLESS", "Lossless"),
    LOSSY("LOSSY", "Lossy"),
}

data class PlaybackSourceState(
    val isLocal: Boolean = false,
    val codecLabel: String = "",
    val formatTier: LocalFormatTier? = null,
    val contentUri: String? = null,
    val isPinned: Boolean = false,
) {
    val badgeLabel: String
        get() = when {
            isLocal && codecLabel.isNotBlank() -> "LOCAL • ${codecLabel.uppercase()}"
            isLocal -> "LOCAL"
            else -> "STREAM"
        }
}

data class DirectMultichannelStatus(
    val isActive: Boolean = false,
    val isStandby: Boolean = false,
    val displayText: String = "Inactive",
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

@Serializable
data class AccountSession(
    val cookie: String,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val authUser: String = "0",
    val pageId: String? = null,
    val accountName: String? = null,
    val email: String? = null,
    val channelHandle: String? = null,
    val avatarUrl: String? = null,
    val isPremium: Boolean = false,
) {
    val hasValidAuthCookie: Boolean
        get() = AuthValidation.hasAuthCookie(cookie)
}

data class AccountProfile(
    val name: String,
    val email: String? = null,
    val channelHandle: String? = null,
    val avatarUrl: String? = null,
    val authUser: String = "0",
    val pageId: String? = null,
    val isPremium: Boolean = false,
)

data class AccountOption(
    val id: String,
    val name: String,
    val byline: String? = null,
    val channelHandle: String? = null,
    val avatarUrl: String? = null,
    val isSelected: Boolean = false,
    val pageId: String? = null,
    val dataSyncId: String? = null,
)

data class AccountLibraryData(
    val likedSongs: List<Track> = emptyList(),
    val playlists: List<MediaCardItem> = emptyList(),
    val albums: List<MediaCardItem> = emptyList(),
    val artists: List<MediaCardItem> = emptyList(),
    val history: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val likedSongIds: Set<String>
        get() = likedSongs.mapTo(mutableSetOf()) { it.id }

    val savedPlaylistIds: Set<String>
        get() = playlists.mapNotNull { it.playlistId ?: it.browseId?.removePrefix("VL") }.toSet()

    val subscribedArtistIds: Set<String>
        get() = artists.mapNotNull { it.browseId }.toSet()
}

data class AccountState(
    val isSignedIn: Boolean = false,
    val isAuthenticating: Boolean = false,
    val profile: AccountProfile? = null,
    val availableAccounts: List<AccountOption> = emptyList(),
    val library: AccountLibraryData = AccountLibraryData(),
    val errorMessage: String? = null,
) {
    val isPremium: Boolean
        get() = isSignedIn && profile?.isPremium == true
}

object AuthValidation {
    private val allowedHostSuffixes = listOf(
        ".google.com",
        ".youtube.com",
        ".googleusercontent.com",
        ".gstatic.com",
        ".googleapis.com",
    )
    private val allowedExactHosts = setOf(
        "google.com",
        "accounts.google.com",
        "myaccount.google.com",
        "youtube.com",
        "music.youtube.com",
        "accounts.youtube.com",
        "m.youtube.com",
        "consent.youtube.com",
        "consent.google.com",
    )

    fun parseCookies(cookieHeader: String?): Map<String, String> {
        if (cookieHeader.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        cookieHeader.split(';').forEach { part ->
            val trimmed = part.trim()
            val eqIdx = trimmed.indexOf('=')
            if (eqIdx > 0) {
                val key = trimmed.substring(0, eqIdx).trim()
                val value = trimmed.substring(eqIdx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    result[key] = value
                }
            }
        }
        return result
    }

    fun hasAuthCookie(cookieHeader: String?): Boolean {
        val map = parseCookies(cookieHeader)
        return !map["SAPISID"].isNullOrBlank() || !map["__Secure-3PAPISID"].isNullOrBlank()
    }

    fun isAllowedAuthUrl(scheme: String?, host: String?): Boolean {
        if (!scheme.equals("https", ignoreCase = true)) return false
        val normalizedHost = host?.trim()?.lowercase() ?: return false
        if (normalizedHost in allowedExactHosts) return true
        return allowedHostSuffixes.any { normalizedHost.endsWith(it) }
    }

    fun sanitizePlaylistTitle(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.take(MAX_PLAYLIST_TITLE_LENGTH)
    }

    fun sanitizeYtCfgValue(rawJsResult: String?): String? {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null" || rawJsResult == "undefined") {
            return null
        }
        val unquoted = rawJsResult.trim()
            .removeSurrounding("\"")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .trim()
        return unquoted.takeIf { it.isNotEmpty() && it != "null" && it != "undefined" }
    }

    /**
     * Normalizes YouTube Music `ytcfg.get('DATASYNC_ID')` values such as `"12345||"` or
     * `"brandId||personalId"` so InnerTube `onBehalfOfUser` never receives invalid `||` suffixes
     * that trigger HTTP 400 INVALID_ARGUMENT responses.
     */
    fun normalizeDataSyncId(raw: String?): String? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty() || cleaned == "null" || cleaned == "undefined") return null
        val candidate = if (cleaned.contains("||")) {
            cleaned.substringBefore("||").trim().ifEmpty {
                cleaned.substringAfter("||").trim()
            }
        } else {
            cleaned
        }
        if (candidate.isEmpty() || candidate == "0" || !candidate.all(Char::isDigit)) {
            return null
        }
        return candidate
    }

    private const val MAX_PLAYLIST_TITLE_LENGTH = 150
}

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

@Serializable
enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

@Serializable
data class PersistedPlaybackState(
    val currentTrack: Track,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playlistId: String? = null,
    val autoplayTrackIds: List<String> = emptyList(),
    val savedAtEpochMs: Long = 0L,
)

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
