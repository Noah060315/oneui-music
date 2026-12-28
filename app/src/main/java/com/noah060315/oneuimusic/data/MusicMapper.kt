package com.noah060315.oneuimusic.data

import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.BrowseLink
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.EpisodeItem
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.PodcastItem
import com.metrolist.innertubex.pages.Section
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.YTItem
import com.noah060315.oneuimusic.data.model.FeedSection
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.Track

/**
 * Pure mapper functions converting `innertubex` parsed pages into UI models.
 */
object MusicMapper {

    private val preferredChipKeywords = listOf(
        "Energise" to listOf("energize", "energise", "workout", "party"),
        "For you" to listOf("feel good", "commute", "for you"),
        "Relax" to listOf("relax", "chill"),
        "Sleep" to listOf("sleep"),
    )

    fun mapHomePage(page: BrowsePage, preservedChips: List<MoodChip>? = null): HomeFeedData {
        val mappedChips = if (page.chips.isNotEmpty()) {
            mapMoodChips(page.chips)
        } else {
            preservedChips?.takeIf { it.isNotEmpty() } ?: SampleCatalog.defaultChips
        }

        val sections = page.sections.filter { it.items.isNotEmpty() }
        val listenAgainSection = sections.firstOrNull { section ->
            section.title?.contains("listen", ignoreCase = true) == true ||
                section.title?.contains("quick", ignoreCase = true) == true ||
                section.title?.contains("again", ignoreCase = true) == true
        } ?: sections.firstOrNull()

        val mixedSection = sections.firstOrNull { section ->
            section !== listenAgainSection && (
                section.title?.contains("mix", ignoreCase = true) == true ||
                    section.title?.contains("for you", ignoreCase = true) == true ||
                    section.title?.contains("playlist", ignoreCase = true) == true
                )
        } ?: sections.firstOrNull { it !== listenAgainSection }

        val listenAgainItems = listenAgainSection?.items
            ?.mapNotNull { it.toMediaCardItem(defaultBadge = "Hi-Res") }
            ?.distinctBy { it.id }
            ?.take(12)
            .orEmpty()
            .ifEmpty { SampleCatalog.defaultListenAgain }

        val mixedItems = mixedSection?.items
            ?.mapNotNull { it.toMediaCardItem(defaultBadge = "Daily Mix") }
            ?.distinctBy { it.id }
            ?.take(8)
            .orEmpty()
            .ifEmpty { SampleCatalog.defaultMixedForYou }

        val extraSections = sections
            .filter { it !== listenAgainSection && it !== mixedSection }
            .mapNotNull { section -> section.toFeedSection() }

        return HomeFeedData(
            banners = SampleCatalog.defaultBanners,
            chips = mappedChips,
            listenAgain = listenAgainItems,
            mixedForYou = mixedItems,
            extraSections = extraSections,
            isLive = sections.isNotEmpty(),
        )
    }

    /**
     * Always surfaces the 4 signature Samsung Music mood chips (`Energise`, `For you`, `Relax`, `Sleep`)
     * mapped to real YouTube Music chip `params` when available, followed by additional YTM chips.
     */
    fun mapMoodChips(remoteChips: List<BrowseLink>): List<MoodChip> {
        val usedIndices = mutableSetOf<Int>()
        val usedIds = mutableSetOf<String>()
        val result = mutableListOf<MoodChip>()

        fun uniqueChipId(base: String): String {
            val sanitized = base.ifBlank { "chip" }
            if (usedIds.add(sanitized)) return sanitized
            var suffix = 2
            while (!usedIds.add("${sanitized}_$suffix")) {
                suffix++
            }
            return "${sanitized}_$suffix"
        }

        preferredChipKeywords.forEach { (displayLabel, keywords) ->
            val matchIndex = remoteChips.indexOfFirst { chip ->
                keywords.any { kw -> chip.title.contains(kw, ignoreCase = true) }
            }
            val match = remoteChips.getOrNull(matchIndex)
            val slug = displayLabel.lowercase().replace(' ', '_')
            if (match != null) {
                usedIndices += matchIndex
                val rawId = if (match.id.isNotBlank() && match.id != "FEmusic_home") {
                    "${match.id}_$slug"
                } else {
                    slug
                }
                result += MoodChip(
                    id = uniqueChipId(rawId),
                    label = displayLabel,
                    params = match.params,
                    fallbackQuery = match.title,
                )
            } else {
                result += MoodChip(
                    id = uniqueChipId(slug),
                    label = displayLabel,
                    params = null,
                    fallbackQuery = "$displayLabel music mix",
                )
            }
        }

        remoteChips
            .filterIndexed { index, _ -> index !in usedIndices }
            .take(8)
            .forEach { chip ->
                val slug = chip.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                val rawId = when {
                    !chip.params.isNullOrBlank() -> "chip_${slug.ifBlank { chip.id }}_${chip.params.hashCode().toUInt()}"
                    chip.id.isNotBlank() && chip.id != "FEmusic_home" -> "${chip.id}_$slug"
                    else -> "chip_$slug"
                }
                result += MoodChip(
                    id = uniqueChipId(rawId),
                    label = chip.title,
                    params = chip.params,
                    fallbackQuery = "${chip.title} music",
                )
            }

        return result
    }

    fun SongItem.toTrack(defaultQuality: String = "Hi-Res"): Track {
        val artistName = artists.joinToString(", ") { it.name }.ifBlank { "YouTube Music" }
        return Track(
            id = id,
            title = title,
            artist = artistName,
            album = album?.name,
            albumId = album?.id,
            thumbnailUrl = upgradeThumbnail(thumbnail),
            durationSeconds = durationSeconds,
            qualityLabel = defaultQuality,
            isDolbyAtmos = false,
            playlistSetVideoId = playlistSetVideoId,
        )
    }

    fun YTItem.toMediaCardItem(defaultBadge: String? = null): MediaCardItem? = when (this) {
        is SongItem -> {
            val artist = artists.joinToString(", ") { it.name }.ifBlank { "Selected" }
            val quality = if (defaultBadge == "Daily Mix") "2026" else "Lossless"
            MediaCardItem(
                id = "song_$id",
                title = title,
                subtitle = "$artist • $quality",
                badge = defaultBadge,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.SONG,
                videoId = id,
                browseId = null,
                playlistId = null,
                fallbackSearchQuery = "$title $artist",
            )
        }
        is AlbumItem -> {
            val artist = artists.joinToString(", ") { it.name }.ifBlank { "Album" }
            val yearSuffix = year?.toString() ?: "Hi-Res"
            MediaCardItem(
                id = "album_$id",
                title = title,
                subtitle = "$artist • $yearSuffix",
                badge = defaultBadge,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.ALBUM,
                videoId = null,
                browseId = id,
                playlistId = playlistId,
                fallbackSearchQuery = "$title $artist",
            )
        }
        is PlaylistItem -> {
            val sub = subtitle?.takeIf { it.isNotBlank() }
                ?: author?.name?.let { "$it • Playlist" }
                ?: "Daily Mix • 2026"
            MediaCardItem(
                id = "playlist_$id",
                title = title,
                subtitle = sub,
                badge = defaultBadge,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.PLAYLIST,
                videoId = null,
                browseId = id,
                playlistId = playlistId,
                fallbackSearchQuery = title,
            )
        }
        is ArtistItem -> MediaCardItem(
            id = "artist_$id",
            title = title,
            subtitle = subtitle?.takeIf { it.isNotBlank() } ?: "Artist",
            badge = null,
            thumbnailUrl = upgradeThumbnail(thumbnail),
            kind = MediaKind.ARTIST,
            videoId = null,
            browseId = id,
            playlistId = null,
            fallbackSearchQuery = title,
        )
        is BrowseLink -> {
            val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val suffix = params?.takeIf { it.isNotBlank() }?.hashCode()?.toUInt()?.toString() ?: slug
            MediaCardItem(
                id = "link_${id}_$suffix",
                title = title,
                subtitle = "Mood & Genre",
                badge = null,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.PLAYLIST,
                videoId = null,
                browseId = id.takeIf { it.isNotBlank() },
                playlistId = null,
                fallbackSearchQuery = "$title music",
                accentStart = color,
                accentEnd = 0xFF1A1A28L,
            )
        }
        is EpisodeItem -> MediaCardItem(
            id = "ep_$id",
            title = title,
            subtitle = author?.name ?: subtitle ?: "Episode",
            badge = durationText,
            thumbnailUrl = upgradeThumbnail(thumbnail),
            kind = MediaKind.SONG,
            videoId = id,
            browseId = podcastId,
            playlistId = null,
            fallbackSearchQuery = title,
        )
        is PodcastItem -> MediaCardItem(
            id = "pod_$id",
            title = title,
            subtitle = author?.name ?: "Podcast",
            badge = null,
            thumbnailUrl = upgradeThumbnail(thumbnail),
            kind = MediaKind.PLAYLIST,
            videoId = null,
            browseId = id,
            playlistId = null,
            fallbackSearchQuery = title,
        )
    }

    fun Section.toFeedSection(): FeedSection? {
        val mapped = items.mapNotNull { it.toMediaCardItem() }.distinctBy { it.id }
        if (mapped.isEmpty()) return null
        return FeedSection(
            title = title?.takeIf { it.isNotBlank() } ?: "Recommended",
            items = mapped,
            moreBrowseId = more?.id?.takeIf { it.isNotBlank() },
            moreParams = more?.params,
        )
    }

    fun upgradeThumbnail(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return url
            .replace(Regex("=w\\d+-h\\d+"), "=w544-h544")
            .replace(Regex("=s\\d+"), "=s544")
    }
}
