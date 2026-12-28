package com.noah060315.oneuimusic.data

import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.Track

/**
 * Instant-frame curated catalog mirroring the Samsung Music reference screenshot.
 * Replaced seamlessly once live YouTube Music data loads from InnerTubeX; tapping any item
 * resolves and plays a real YouTube Music track via InnerTubeX search.
 */
object SampleCatalog {

    val defaultBanners: List<HeroBannerSlide> = listOf(
        HeroBannerSlide(
            id = "banner_2026",
            title = "Your 2026 in Music",
            subtitle = "Relive your top tracks\nand artists",
            accentColors = listOf(0xFF151428L, 0xFF221D52L, 0xFF332570L, 0xFF8B7CFFL),
            query = "Top hits 2026",
        ),
        HeroBannerSlide(
            id = "banner_top_hits",
            title = "Top Hits 2026",
            subtitle = "The biggest global songs\nstreaming right now",
            accentColors = listOf(0xFF0E1D2EL, 0xFF173558L, 0xFF23528FL, 0xFF598FFFL),
            query = "Global Top Hits 2026",
        ),
        HeroBannerSlide(
            id = "banner_deep_focus",
            title = "Deep Focus Waves",
            subtitle = "Ambient beats & synths\nfor pure flow state",
            accentColors = listOf(0xFF102424L, 0xFF143C3EL, 0xFF1B5B60L, 0xFF43BFAFL),
            query = "Deep focus ambient music",
        ),
        HeroBannerSlide(
            id = "banner_late_night",
            title = "Late Night Lo-Fi",
            subtitle = "Warm textures to slow\ndown after midnight",
            accentColors = listOf(0xFF261524L, 0xFF43203DL, 0xFF642C5AL, 0xFFE07BC8L),
            query = "Late night lofi chill beats",
        ),
        HeroBannerSlide(
            id = "banner_spatial",
            title = "Spatial Atmos Picks",
            subtitle = "Wide soundscapes mastered\nfor immersive listening",
            accentColors = listOf(0xFF1E172DL, 0xFF332258L, 0xFF4B3082L, 0xFF9F85FFL),
            query = "Electronic spatial audio mix",
        ),
    )

    val defaultChips: List<MoodChip> = listOf(
        MoodChip(id = "energise", label = "Energise", fallbackQuery = "Energise workout dance hits"),
        MoodChip(id = "for_you", label = "For you", fallbackQuery = "Today's top music hits"),
        MoodChip(id = "relax", label = "Relax", fallbackQuery = "Relax chill acoustic songs"),
        MoodChip(id = "sleep", label = "Sleep", fallbackQuery = "Sleep calm ambient piano"),
    )

    val defaultListenAgain: List<MediaCardItem> = listOf(
        MediaCardItem(
            id = "sample_deep_house",
            title = "Deep House 2026",
            subtitle = "Selected • Hi-Res",
            badge = "2026",
            thumbnailUrl = null,
            kind = MediaKind.SONG,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "Deep House 2026 mix",
            accentStart = 0xFFFF5E1EL,
            accentEnd = 0xFF14182EL,
        ),
        MediaCardItem(
            id = "sample_ride_it",
            title = "Ride It",
            subtitle = "Regard • Lossless",
            badge = "REGARD",
            thumbnailUrl = null,
            kind = MediaKind.SONG,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "Regard Ride It",
            accentStart = 0xFFFF9EC2L,
            accentEnd = 0xFF2D6C94L,
        ),
        MediaCardItem(
            id = "sample_the_city",
            title = "The City",
            subtitle = "David G.",
            badge = "THE CITY",
            thumbnailUrl = null,
            kind = MediaKind.SONG,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "The City electronic",
            accentStart = 0xFF2B3A55L,
            accentEnd = 0xFF0A0D18L,
        ),
        MediaCardItem(
            id = "sample_value",
            title = "Value",
            subtitle = "Thimlife • Dolby Atmos",
            badge = "VALUE",
            thumbnailUrl = null,
            kind = MediaKind.SONG,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "Thimlife Value Alessa",
            accentStart = 0xFF566B30L,
            accentEnd = 0xFF1D2414L,
        ),
    )

    val defaultMixedForYou: List<MediaCardItem> = listOf(
        MediaCardItem(
            id = "sample_energy_mix",
            title = "Energy Mix",
            subtitle = "Daily Mix • 2026",
            badge = "Energy\nMix",
            thumbnailUrl = null,
            kind = MediaKind.PLAYLIST,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "Energy workout music mix 2026",
            accentStart = 0xFFD9FF5AL,
            accentEnd = 0xFF5AE89BL,
        ),
        MediaCardItem(
            id = "sample_chill_mix",
            title = "Chill Mix",
            subtitle = "Chill Mix • Daily",
            badge = "Chill\nMix",
            thumbnailUrl = null,
            kind = MediaKind.PLAYLIST,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "Chill electronic daily mix",
            accentStart = 0xFF6B7CFFL,
            accentEnd = 0xFFB084FFL,
        ),
        MediaCardItem(
            id = "sample_focus_mix",
            title = "Focus Flow",
            subtitle = "Deep Work • Daily",
            badge = "Focus\nFlow",
            thumbnailUrl = null,
            kind = MediaKind.PLAYLIST,
            videoId = null,
            browseId = null,
            playlistId = null,
            fallbackSearchQuery = "Deep focus instrumental mix",
            accentStart = 0xFF39C6B8L,
            accentEnd = 0xFF1F6682L,
        ),
    )

    val defaultMiniPlayerTrack: Track = Track(
        id = "sample_now_playing",
        title = "Value (feat. Alessa...",
        artist = "Thimlife",
        album = "Value",
        thumbnailUrl = null,
        durationSeconds = 214,
        qualityLabel = "Dolby Atmos",
        isDolbyAtmos = true,
    )

    fun defaultHomeFeed(): HomeFeedData = HomeFeedData(
        banners = defaultBanners,
        chips = defaultChips,
        listenAgain = defaultListenAgain,
        mixedForYou = defaultMixedForYou,
        extraSections = emptyList(),
        isLive = false,
    )

    fun defaultDiscoverFeed(): DiscoverFeedData = DiscoverFeedData(
        moodsAndGenres = listOf(
            MediaCardItem("m_pop", "Pop", "Top hits", kind = MediaKind.PLAYLIST, videoId = null, browseId = null, playlistId = null, fallbackSearchQuery = "Pop hits 2026", accentStart = 0xFFE94E77L, accentEnd = 0xFF7B2F52L),
            MediaCardItem("m_electronic", "Electronic", "House & EDM", kind = MediaKind.PLAYLIST, videoId = null, browseId = null, playlistId = null, fallbackSearchQuery = "Deep house electronic mix", accentStart = 0xFF387AFFL, accentEnd = 0xFF1B3573L),
            MediaCardItem("m_chill", "Chill", "Relax & unwind", kind = MediaKind.PLAYLIST, videoId = null, browseId = null, playlistId = null, fallbackSearchQuery = "Chill electronic music", accentStart = 0xFF5D50C6L, accentEnd = 0xFF282059L),
            MediaCardItem("m_hiphop", "Hip-Hop", "Fresh drops", kind = MediaKind.PLAYLIST, videoId = null, browseId = null, playlistId = null, fallbackSearchQuery = "Hip hop new music", accentStart = 0xFFF27E2AL, accentEnd = 0xFF6B3210L),
            MediaCardItem("m_focus", "Focus", "Stay in zone", kind = MediaKind.PLAYLIST, videoId = null, browseId = null, playlistId = null, fallbackSearchQuery = "Focus ambient beats", accentStart = 0xFF2EA98CL, accentEnd = 0xFF13483BL),
            MediaCardItem("m_workout", "Workout", "High energy", kind = MediaKind.PLAYLIST, videoId = null, browseId = null, playlistId = null, fallbackSearchQuery = "Workout gym music", accentStart = 0xFFD93E36L, accentEnd = 0xFF5E1B18L),
        ),
        chartSections = emptyList(),
        isLive = false,
    )
}
