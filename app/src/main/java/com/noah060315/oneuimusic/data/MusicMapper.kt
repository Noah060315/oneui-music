package com.noah060315.oneuimusic.data

import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.ArtistPage
import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.BrowseLink
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.EpisodeItem
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.PodcastItem
import com.metrolist.innertubex.pages.Section
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.YTItem
import com.noah060315.oneuimusic.data.model.ArtistPageData
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.FeedSection
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.HomeShelfStyle
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.Track

/**
 * Normalizes YouTube Music auto-playlist identifiers (especially Liked Music `VLLM` / `LM`).
 */
object PlaylistIdNormalizer {
    const val LIKED_MUSIC_BROWSE_ID = "VLLM"
    const val LIKED_MUSIC_PLAYLIST_ID = "LM"

    fun isLikedMusicId(browseId: String?, playlistId: String?, title: String? = null): Boolean {
        val cleanBrowse = browseId?.trim().orEmpty()
        val cleanPlaylist = playlistId?.trim().orEmpty()
        if (cleanBrowse.equals(LIKED_MUSIC_BROWSE_ID, ignoreCase = true)) return true
        if (cleanPlaylist.equals(LIKED_MUSIC_PLAYLIST_ID, ignoreCase = true)) return true
        if (cleanBrowse.equals(LIKED_MUSIC_PLAYLIST_ID, ignoreCase = true)) return true
        val lowerTitle = title?.trim()?.lowercase().orEmpty()
        return lowerTitle == "liked music" || lowerTitle == "liked songs" || lowerTitle == "your likes"
    }

    fun normalizeForBrowse(browseId: String?, playlistId: String?, title: String? = null): String? {
        if (isLikedMusicId(browseId, playlistId, title)) return LIKED_MUSIC_PLAYLIST_ID
        val cleanPlaylist = playlistId?.trim()?.takeIf { it.isNotEmpty() && !it.equals("FEmusic_liked_videos", ignoreCase = true) }
        if (cleanPlaylist != null) return cleanPlaylist.removePrefix("VL")
        val cleanBrowse = browseId?.trim()?.takeIf { it.isNotEmpty() && !it.equals("FEmusic_liked_videos", ignoreCase = true) }
        return cleanBrowse?.removePrefix("VL")
    }

    fun normalizeForPlayback(browseId: String?, playlistId: String?, title: String? = null): String? =
        normalizeForBrowse(browseId, playlistId, title)
}

/**
 * Pure mapper functions converting `innertubex` parsed pages into UI models.
 */
object MusicMapper {

    const val FOR_YOU_CHIP_ID = "for_you"
    const val FOR_YOU_CHIP_LABEL = "For you"

    private val preferredChipKeywords = listOf(
        "Energize" to listOf("energize", "energise", "workout", "party"),
        "Relax" to listOf("relax", "chill"),
        "Sleep" to listOf("sleep"),
    )

    private val heroSlideTitles = listOf(
        "Featured picks",
        "Listen again",
        "Up next",
        "Daily highlights",
        "Top tracks",
    )

    private val heroSlidePalettes = listOf(
        listOf(0xFF151428L, 0xFF221D52L, 0xFF332570L, 0xFF8B7CFFL),
        listOf(0xFF12232BL, 0xFF1B3A46L, 0xFF295663L, 0xFF69C5D1L),
        listOf(0xFF271825L, 0xFF42223CL, 0xFF5D2E4CL, 0xFFE394B3L),
        listOf(0xFF261C14L, 0xFF432E20L, 0xFF62422CL, 0xFFE6AC7DL),
        listOf(0xFF161F2AL, 0xFF223347L, 0xFF334966L, 0xFF7CA8FFL),
    )

    fun mapHomePage(page: BrowsePage, preservedChips: List<MoodChip>? = null): HomeFeedData {
        val mappedChips = if (page.chips.isNotEmpty()) {
            mapMoodChips(page.chips)
        } else {
            ensureForYouFirst(preservedChips.orEmpty())
        }

        val sections = page.sections.filter { it.items.isNotEmpty() }

        val quickPicksSection = sections.firstOrNull { section ->
            val t = section.title.orEmpty()
            (t.contains("quick pick", ignoreCase = true) || t.contains("start radio", ignoreCase = true)) &&
                section.items.any { it is SongItem }
        }

        val listenAgainSection = sections.firstOrNull { section ->
            section !== quickPicksSection && (
                section.title?.contains("listen", ignoreCase = true) == true ||
                    section.title?.contains("again", ignoreCase = true) == true
                )
        } ?: sections.firstOrNull { it !== quickPicksSection }

        val mixedSection = sections.firstOrNull { section ->
            section !== quickPicksSection && section !== listenAgainSection && (
                section.title?.contains("mix", ignoreCase = true) == true ||
                    section.title?.contains("for you", ignoreCase = true) == true ||
                    section.title?.contains("playlist", ignoreCase = true) == true
                )
        } ?: sections.firstOrNull { it !== quickPicksSection && it !== listenAgainSection }

        val quickPicksItems = quickPicksSection?.items
            ?.mapNotNull { it.toMediaCardItem(defaultBadge = null) }
            ?.distinctBy { it.id }
            ?.take(20)
            .orEmpty()

        val listenAgainItems = listenAgainSection?.items
            ?.mapNotNull { it.toMediaCardItem(defaultBadge = null) }
            ?.distinctBy { it.id }
            ?.take(16)
            .orEmpty()

        val mixedItems = mixedSection?.items
            ?.mapNotNull { it.toMediaCardItem(defaultBadge = null) }
            ?.distinctBy { it.id }
            ?.take(10)
            .orEmpty()

        val mixedIds = mixedItems.map { it.id }.toSet()
        val usedExtraTitles = buildSet {
            add("listen again")
            add("mixed for you")
            if (quickPicksItems.isNotEmpty()) {
                add((quickPicksSection?.title?.takeIf { it.isNotBlank() } ?: "Quick picks").trim().lowercase())
            }
        }.toMutableSet()

        val extraSections = sections
            .filter { it !== quickPicksSection && it !== listenAgainSection && it !== mixedSection }
            .mapNotNull { section -> section.toFeedSection(detectStyle = true) }
            .mapNotNull { mapped ->
                val rawTitle = mapped.title.trim().ifBlank { "Recommended" }
                val lower = rawTitle.lowercase()
                if (lower in usedExtraTitles) {
                    if (lower == "mixed for you") {
                        val overlap = mapped.items.count { it.id in mixedIds }
                        if (overlap * 2 > mapped.items.size) {
                            return@mapNotNull null
                        }
                        val renamed = when {
                            "personalized mixes" !in usedExtraTitles -> "Personalized mixes"
                            "more mixes for you" !in usedExtraTitles -> "More mixes for you"
                            else -> return@mapNotNull null
                        }
                        usedExtraTitles += renamed.lowercase()
                        mapped.copy(title = renamed)
                    } else {
                        null
                    }
                } else {
                    usedExtraTitles += lower
                    mapped.copy(title = rawTitle)
                }
            }

        val banners = buildHeroBanners(
            quickPicks = quickPicksItems,
            listenAgain = listenAgainItems,
            mixedForYou = mixedItems,
            extraSections = extraSections,
        )

        return HomeFeedData(
            banners = banners,
            chips = mappedChips,
            quickPicksTitle = quickPicksSection?.title?.takeIf { it.isNotBlank() } ?: "Quick picks",
            quickPicks = quickPicksItems,
            listenAgain = listenAgainItems,
            mixedForYou = mixedItems,
            extraSections = extraSections,
            isLive = sections.isNotEmpty(),
            continuationToken = page.continuation?.token,
            continuationVisitorData = page.continuation?.visitorData,
            isLoadingMore = false,
        )
    }

    /**
     * Merges a `moreSections` continuation page from YouTube Music into the existing Home feed,
     * promoting a late `"Quick picks"` shelf if missing and deduplicating repeated shelf titles.
     */
    fun mergeHomeContinuation(current: HomeFeedData, continuationPage: BrowsePage): HomeFeedData {
        val incomingSections = continuationPage.sections.filter { it.items.isNotEmpty() }
        var quickPicksTitle = current.quickPicksTitle
        var quickPicks = current.quickPicks

        val existingTitles = buildSet {
            add("listen again")
            add("mixed for you")
            if (quickPicks.isNotEmpty()) add(quickPicksTitle.lowercase())
            current.extraSections.forEach { add(it.title.lowercase()) }
        }.toMutableSet()

        val appended = mutableListOf<FeedSection>()
        incomingSections.forEach { section ->
            val rawTitle = section.title?.takeIf { it.isNotBlank() } ?: "Recommended"
            if (quickPicks.isEmpty() &&
                (rawTitle.contains("quick pick", ignoreCase = true) || rawTitle.contains("start radio", ignoreCase = true)) &&
                section.items.any { it is SongItem }
            ) {
                quickPicksTitle = rawTitle
                quickPicks = section.items
                    .mapNotNull { it.toMediaCardItem(defaultBadge = null) }
                    .distinctBy { it.id }
                    .take(20)
                existingTitles.add(rawTitle.lowercase())
                return@forEach
            }

            if (existingTitles.add(rawTitle.lowercase())) {
                section.toFeedSection(detectStyle = true)?.let(appended::add)
            }
        }

        val combinedExtra = current.extraSections + appended
        val updatedBanners = if (current.banners.isEmpty() || current.banners.size < 3) {
            buildHeroBanners(
                quickPicks = quickPicks,
                listenAgain = current.listenAgain,
                mixedForYou = current.mixedForYou,
                extraSections = combinedExtra,
            ).ifEmpty { current.banners }
        } else {
            current.banners
        }

        return current.copy(
            banners = updatedBanners,
            quickPicksTitle = quickPicksTitle,
            quickPicks = quickPicks,
            extraSections = combinedExtra,
            continuationToken = continuationPage.continuation?.token,
            continuationVisitorData = continuationPage.continuation?.visitorData,
            isLoadingMore = false,
        )
    }

    /**
     * Builds up to 5 distinct featured Home spotlight cards sourced from YouTube Music API
     * sections (Most Listened, Recommended, Trending, Featured Album, and Quick Picks).
     */
    fun buildHeroBanners(
        quickPicks: List<MediaCardItem>,
        listenAgain: List<MediaCardItem>,
        mixedForYou: List<MediaCardItem>,
        extraSections: List<FeedSection>,
    ): List<HeroBannerSlide> {
        data class SpotlightCandidate(
            val item: MediaCardItem,
            val kicker: String,
            val footerSubtitle: String,
            val sectionContext: List<MediaCardItem>,
        )

        val candidates = mutableListOf<SpotlightCandidate>()

        fun sectionQueue(item: MediaCardItem, source: List<MediaCardItem>): List<MediaCardItem> =
            if (item.kind == MediaKind.SONG) {
                (listOf(item) + source.filter { it.kind == MediaKind.SONG && !it.videoId.isNullOrBlank() && it.id != item.id })
                    .distinctBy { it.videoId ?: it.id }
                    .take(10)
            } else {
                listOf(item)
            }

        // 1. Most Listened (top item from Listen again)
        (listenAgain.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }
            ?: listenAgain.firstOrNull())
            ?.let { item ->
                val role = when (item.kind) {
                    MediaKind.ALBUM -> "Top Album"
                    MediaKind.PLAYLIST -> "Listen Again"
                    MediaKind.ARTIST -> "Top Artist"
                    MediaKind.SONG -> "Listen Again"
                }
                candidates += SpotlightCandidate(
                    item = item,
                    kicker = "MOST LISTENED",
                    footerSubtitle = role,
                    sectionContext = sectionQueue(item, listenAgain + quickPicks),
                )
            }

        // 2. Recommended Playlist (from Mixed for you or any playlist section)
        val playlistSources = mixedForYou + extraSections.flatMap { it.items }.filter { it.kind == MediaKind.PLAYLIST }
        val topPlaylist = playlistSources.firstOrNull { it.kind == MediaKind.PLAYLIST && !it.thumbnailUrl.isNullOrBlank() }
            ?: mixedForYou.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }
            ?: playlistSources.firstOrNull()
        if (topPlaylist != null) {
            candidates += SpotlightCandidate(
                item = topPlaylist,
                kicker = "RECOMMENDED",
                footerSubtitle = "Playlist",
                sectionContext = sectionQueue(topPlaylist, mixedForYou),
            )
        }

        // 3. Trending / Charts / Popular highlights
        val trendingSection = extraSections.firstOrNull { section ->
            val t = section.title
            t.contains("trend", ignoreCase = true) ||
                t.contains("chart", ignoreCase = true) ||
                t.contains("popular", ignoreCase = true) ||
                t.contains("top", ignoreCase = true)
        }
        val trendingItem = trendingSection?.items?.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }
            ?: trendingSection?.items?.firstOrNull()
        if (trendingItem != null && trendingSection != null) {
            val shortSection = trendingSection.title.trim().take(20)
            candidates += SpotlightCandidate(
                item = trendingItem,
                kicker = "TRENDING",
                footerSubtitle = shortSection.ifBlank { "Trending" },
                sectionContext = sectionQueue(trendingItem, trendingSection.items),
            )
        }

        // 4. Featured Album
        val allPool = extraSections.flatMap { it.items } + listenAgain + mixedForYou
        val topAlbum = allPool.firstOrNull { it.kind == MediaKind.ALBUM && !it.thumbnailUrl.isNullOrBlank() }
            ?: allPool.firstOrNull { it.kind == MediaKind.ALBUM }
        if (topAlbum != null) {
            candidates += SpotlightCandidate(
                item = topAlbum,
                kicker = "FEATURED ALBUM",
                footerSubtitle = "Album",
                sectionContext = sectionQueue(topAlbum, allPool),
            )
        }

        // 5. Fill remaining slots up to 5 from Quick picks, remaining Listen again, Mixed, and extra sections
        quickPicks.forEach { item ->
            candidates += SpotlightCandidate(
                item = item,
                kicker = "QUICK PICK",
                footerSubtitle = if (item.kind == MediaKind.SONG) "For you" else item.kind.name.lowercase().replaceFirstChar { it.uppercase() },
                sectionContext = sectionQueue(item, quickPicks),
            )
        }
        listenAgain.drop(1).forEach { item ->
            candidates += SpotlightCandidate(
                item = item,
                kicker = "MOST LISTENED",
                footerSubtitle = "Listen Again",
                sectionContext = sectionQueue(item, listenAgain),
            )
        }
        mixedForYou.drop(1).forEach { item ->
            candidates += SpotlightCandidate(
                item = item,
                kicker = "RECOMMENDED",
                footerSubtitle = "Playlist",
                sectionContext = sectionQueue(item, mixedForYou),
            )
        }
        extraSections.forEach { section ->
            val kicker = section.title.trim().uppercase().take(14).ifBlank { "FOR YOU" }
            section.items.forEach { item ->
                candidates += SpotlightCandidate(
                    item = item,
                    kicker = kicker,
                    footerSubtitle = section.title.trim().take(22).ifBlank { "Recommended" },
                    sectionContext = sectionQueue(item, section.items),
                )
            }
        }

        // Prefer items with cover artwork first, deduplicating by canonical media key
        val ordered = candidates.filter { !it.item.thumbnailUrl.isNullOrBlank() } +
            candidates.filter { it.item.thumbnailUrl.isNullOrBlank() }

        val seenKeys = mutableSetOf<String>()
        val selected = mutableListOf<SpotlightCandidate>()
        for (candidate in ordered) {
            val key = candidate.item.videoId
                ?: candidate.item.playlistId
                ?: candidate.item.browseId
                ?: candidate.item.id
            if (seenKeys.add(key)) {
                selected += candidate
                if (selected.size == 5) break
            }
        }
        if (selected.isEmpty()) return emptyList()

        return selected.mapIndexed { idx, entry ->
            val item = entry.item
            val fallbackKindLabel = item.kind.name.lowercase().replaceFirstChar { it.uppercase() }
            val rawSubtitle = item.subtitle.ifBlank { fallbackKindLabel }
            val segments = rawSubtitle.split(" • ").map { it.trim() }.filter { it.isNotBlank() }
            val displaySubtitle = segments.firstOrNull() ?: fallbackKindLabel
            val extraMeta = segments.drop(1).joinToString(" • ")

            val footerTitle = when {
                extraMeta.isNotBlank() &&
                    !extraMeta.equals(displaySubtitle, ignoreCase = true) &&
                    !extraMeta.equals(item.title, ignoreCase = true) -> extraMeta
                !entry.footerSubtitle.equals(displaySubtitle, ignoreCase = true) &&
                    !entry.footerSubtitle.equals(item.title, ignoreCase = true) -> entry.footerSubtitle
                else -> ""
            }
            val footerSubtitle = if (
                entry.footerSubtitle.isBlank() ||
                entry.footerSubtitle.equals(footerTitle, ignoreCase = true) ||
                entry.footerSubtitle.equals(displaySubtitle, ignoreCase = true) ||
                entry.footerSubtitle.equals(item.title, ignoreCase = true)
            ) {
                ""
            } else {
                entry.footerSubtitle
            }

            HeroBannerSlide(
                id = "hero_slide_$idx",
                title = item.title,
                subtitle = displaySubtitle,
                accentColors = heroSlidePalettes[idx % heroSlidePalettes.size],
                browseId = item.browseId,
                query = item.fallbackSearchQuery ?: item.title,
                thumbnailUrl = item.thumbnailUrl,
                tracks = entry.sectionContext,
                kicker = entry.kicker,
                footerTitle = footerTitle,
                footerSubtitle = footerSubtitle,
                featuredItem = item,
            )
        }
    }

    /**
     * Deduplicates mood & genre tiles by normalized title while standardizing Energize spelling.
     */
    fun deduplicateMoodTiles(items: List<MediaCardItem>): List<MediaCardItem> {
        val seenTitles = mutableSetOf<String>()
        return items.mapNotNull { item ->
            val standardized = if (item.title.trim().equals("Energise", ignoreCase = true)) {
                item.copy(title = "Energize")
            } else {
                item.copy(title = item.title.trim())
            }
            val key = standardized.title.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
            if (key.isEmpty() || !seenTitles.add(key)) null else standardized
        }
    }

    /**
     * Guarantees `"For you"` (unfiltered default home feed) is always at index 0 and
     * normalizes `"Energise"` -> `"Energize"`.
     */
    fun ensureForYouFirst(chips: List<MoodChip>): List<MoodChip> {
        if (chips.isEmpty()) return emptyList()
        val forYou = MoodChip(
            id = FOR_YOU_CHIP_ID,
            label = FOR_YOU_CHIP_LABEL,
            params = null,
            fallbackQuery = null,
        )
        val remaining = chips
            .filterNot {
                it.id == FOR_YOU_CHIP_ID || it.label.equals(FOR_YOU_CHIP_LABEL, ignoreCase = true)
            }
            .map { chip ->
                if (chip.label.equals("Energise", ignoreCase = true)) chip.copy(label = "Energize") else chip
            }
        return listOf(forYou) + remaining
    }

    /**
     * Always surfaces `"For you"` first (default unfiltered Home feed), followed by
     * `Energize`, `Relax`, `Sleep` mapped to real YouTube Music chip `params` when available,
     * and up to 8 additional YTM mood chips.
     */
    fun mapMoodChips(remoteChips: List<BrowseLink>): List<MoodChip> {
        val usedIndices = mutableSetOf<Int>()
        val usedIds = mutableSetOf(FOR_YOU_CHIP_ID)
        val result = mutableListOf(
            MoodChip(
                id = FOR_YOU_CHIP_ID,
                label = FOR_YOU_CHIP_LABEL,
                params = null,
                fallbackQuery = null,
            ),
        )

        fun uniqueChipId(base: String): String {
            val sanitized = base.ifBlank { "chip" }
            if (usedIds.add(sanitized)) return sanitized
            var suffix = 2
            while (!usedIds.add("${sanitized}_$suffix")) {
                suffix++
            }
            return "${sanitized}_$suffix"
        }

        // Skip any remote "For you" chip since index 0 is already the default unfiltered feed.
        remoteChips.forEachIndexed { idx, chip ->
            if (chip.title.equals(FOR_YOU_CHIP_LABEL, ignoreCase = true)) {
                usedIndices += idx
            }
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

    fun List<ArtistRef>.toArtistUiModels(): List<ArtistUiModel> =
        mapNotNull { ref ->
            val cleanName = ref.name.trim()
            if (cleanName.isEmpty()) null else ArtistUiModel(name = cleanName, browseId = ref.id?.trim()?.takeIf { it.isNotEmpty() })
        }

    fun SongItem.toTrack(defaultQuality: String = ""): Track {
        val structuredArtists = artists.toArtistUiModels()
        val artistName = structuredArtists.joinToString(", ") { it.name }.ifBlank { "YouTube Music" }
        return Track(
            id = id,
            title = title,
            artist = artistName,
            album = album?.name,
            albumId = album?.id?.trim()?.takeIf { it.isNotEmpty() },
            thumbnailUrl = upgradeThumbnail(thumbnail),
            durationSeconds = durationSeconds,
            qualityLabel = defaultQuality,
            isDolbyAtmos = false,
            playlistSetVideoId = playlistSetVideoId,
            musicVideoType = musicVideoType,
            artists = structuredArtists,
        )
    }

    fun YTItem.toMediaCardItem(defaultBadge: String? = null): MediaCardItem? = when (this) {
        is SongItem -> {
            val structuredArtists = artists.toArtistUiModels()
            val artist = structuredArtists.joinToString(", ") { it.name }.ifBlank { "Selected" }
            MediaCardItem(
                id = "song_$id",
                title = title,
                subtitle = artist,
                badge = defaultBadge,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.SONG,
                videoId = id,
                browseId = null,
                playlistId = null,
                fallbackSearchQuery = "$title $artist",
                musicVideoType = musicVideoType,
                artists = structuredArtists,
                albumId = album?.id?.trim()?.takeIf { it.isNotEmpty() },
                albumTitle = album?.name?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
        is AlbumItem -> {
            val structuredArtists = artists.toArtistUiModels()
            val artist = structuredArtists.joinToString(", ") { it.name }.ifBlank { "Album" }
            val sub = if (year != null) "$artist • $year" else artist
            MediaCardItem(
                id = "album_$id",
                title = title,
                subtitle = sub,
                badge = defaultBadge,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.ALBUM,
                videoId = null,
                browseId = id.trim().takeIf { it.isNotEmpty() },
                playlistId = playlistId?.trim()?.takeIf { it.isNotEmpty() },
                fallbackSearchQuery = "$title $artist",
                artists = structuredArtists,
                albumId = id.trim().takeIf { it.isNotEmpty() },
                albumTitle = title,
            )
        }
        is PlaylistItem -> {
            val isLiked = PlaylistIdNormalizer.isLikedMusicId(id, playlistId, title)
            val resolvedBrowseId = if (isLiked) {
                PlaylistIdNormalizer.LIKED_MUSIC_BROWSE_ID
            } else {
                id.trim().takeIf { it.isNotEmpty() }
            }
            val resolvedPlaylistId = if (isLiked) {
                PlaylistIdNormalizer.LIKED_MUSIC_PLAYLIST_ID
            } else {
                playlistId?.trim()?.takeIf { it.isNotEmpty() }
            }
            val sub = subtitle?.takeIf { it.isNotBlank() }
                ?: author?.name?.let { "$it • Playlist" }
                ?: if (isLiked) "Auto playlist" else "Playlist"
            MediaCardItem(
                id = if (isLiked) "playlist_VLLM" else "playlist_$id",
                title = title,
                subtitle = sub,
                badge = defaultBadge,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.PLAYLIST,
                videoId = null,
                browseId = resolvedBrowseId,
                playlistId = resolvedPlaylistId,
                fallbackSearchQuery = title,
            )
        }
        is ArtistItem -> {
            val cleanBrowseId = id.trim().takeIf { it.isNotEmpty() }
            MediaCardItem(
                id = "artist_$id",
                title = title,
                subtitle = subtitle?.takeIf { it.isNotBlank() } ?: "Artist",
                badge = null,
                thumbnailUrl = upgradeThumbnail(thumbnail),
                kind = MediaKind.ARTIST,
                videoId = null,
                browseId = cleanBrowseId,
                playlistId = null,
                fallbackSearchQuery = title,
                artists = listOf(ArtistUiModel(name = title.trim(), browseId = cleanBrowseId)),
            )
        }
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
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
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

    fun mapArtistPage(page: ArtistPage, browseId: String): ArtistPageData {
        val songSection = page.sections.firstOrNull { section ->
            val t = section.title.orEmpty()
            (t.contains("song", ignoreCase = true) || t.contains("top", ignoreCase = true) || t.contains("popular", ignoreCase = true)) &&
                section.items.any { it is SongItem }
        } ?: page.sections.firstOrNull { section -> section.items.any { it is SongItem } }

        val popularSongs = songSection?.items
            ?.filterIsInstance<SongItem>()
            ?.distinctBy { it.id }
            ?.map { it.toTrack() }
            .orEmpty()

        val otherSections = page.sections
            .filter { it !== songSection }
            .mapNotNull { it.toFeedSection(detectStyle = false) }

        val latestRelease = otherSections
            .firstOrNull { section ->
                val t = section.title
                t.contains("album", ignoreCase = true) || t.contains("single", ignoreCase = true) || t.contains("release", ignoreCase = true)
            }?.items?.firstOrNull { it.kind == MediaKind.ALBUM }
            ?: otherSections.flatMap { it.items }.firstOrNull { it.kind == MediaKind.ALBUM }

        return ArtistPageData(
            browseId = browseId,
            name = page.artist.title,
            bannerUrl = upgradeThumbnail(page.artist.thumbnail),
            subscriberOrListenerText = page.subscriberCountText ?: page.artist.subtitle,
            description = page.description,
            isVerified = true,
            popularSongs = popularSongs,
            popularMoreBrowseId = songSection?.more?.id?.takeIf { it.isNotBlank() },
            popularMoreParams = songSection?.more?.params,
            popularContinuationToken = songSection?.continuation?.token,
            popularContinuationVisitorData = songSection?.continuation?.visitorData,
            latestRelease = latestRelease,
            sections = otherSections,
        )
    }

    fun Section.toFeedSection(detectStyle: Boolean = false): FeedSection? {
        val mapped = items.mapNotNull { it.toMediaCardItem() }.distinctBy { it.id }
        if (mapped.isEmpty()) return null
        val sectionTitle = title?.takeIf { it.isNotBlank() } ?: "Recommended"
        val songRatio = mapped.count { it.kind == MediaKind.SONG }.toFloat() / mapped.size.toFloat()
        val style = if (detectStyle) {
            when {
                sectionTitle.contains("quick pick", ignoreCase = true) ||
                    sectionTitle.contains("trending", ignoreCase = true) ||
                    sectionTitle.contains("forgotten", ignoreCase = true) ||
                    (songRatio >= 0.75f && mapped.size >= 8) -> HomeShelfStyle.COMPACT_GRID
                sectionTitle.contains("from your library", ignoreCase = true) && songRatio >= 0.5f ->
                    HomeShelfStyle.COMPACT_GRID
                else -> HomeShelfStyle.CAROUSEL
            }
        } else {
            HomeShelfStyle.CAROUSEL
        }
        return FeedSection(
            title = sectionTitle,
            items = mapped,
            moreBrowseId = more?.id?.takeIf { it.isNotBlank() },
            moreParams = more?.params,
            style = style,
        )
    }

    fun upgradeThumbnail(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return url
            .replace(Regex("=w\\d+-h\\d+"), "=w544-h544")
            .replace(Regex("=s\\d+"), "=s544")
    }
}
