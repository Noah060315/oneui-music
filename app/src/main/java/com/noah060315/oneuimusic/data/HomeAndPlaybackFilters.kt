package com.noah060315.oneuimusic.data

import com.metrolist.innertubex.pages.SongItem
import com.noah060315.oneuimusic.data.model.FeedSection
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.Track

/**
 * Pure helper for identifying, filtering, and upgrading YouTube Music video versions (OMV/UGC)
 * into official audio song versions (ATV) when "Song versions only" mode is enabled.
 */
object SongVersionFilter {
    const val MUSIC_VIDEO_TYPE_ATV = "MUSIC_VIDEO_TYPE_ATV"
    private val videoTypes = setOf(
        "MUSIC_VIDEO_TYPE_OMV",
        "MUSIC_VIDEO_TYPE_UGC",
        "MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC",
        "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
    )

    private val videoTitleRegex = Regex(
        pattern = """[\(\[\{]\s*(official\s+(music\s+)?video|music\s+video|lyric(s)?\s+video|official\s+mv|m/v|mv|live\s+video|performance\s+video|official\s+visualizer|visualizer)\s*[\)\]\}]""",
        option = RegexOption.IGNORE_CASE,
    )

    private val trailingVideoTagRegex = Regex(
        pattern = """\s*-\s*(official\s+(music\s+)?video|music\s+video|official\s+mv|m/v)\s*$""",
        option = RegexOption.IGNORE_CASE,
    )

    private val videoShelfTitleRegex = Regex(
        pattern = """\b(music\s+videos?|recommended\s+videos?|live\s+performances?)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    fun isStrictSongVersion(musicVideoType: String?): Boolean =
        musicVideoType.equals(MUSIC_VIDEO_TYPE_ATV, ignoreCase = true)

    fun isVideoVersion(musicVideoType: String?, title: String): Boolean {
        if (!musicVideoType.isNullOrBlank()) {
            val normalized = musicVideoType.uppercase()
            if (normalized == MUSIC_VIDEO_TYPE_ATV) return false
            if (normalized in videoTypes) return true
        }
        return videoTitleRegex.containsMatchIn(title) || trailingVideoTagRegex.containsMatchIn(title)
    }

    fun isVideoShelfTitle(title: String): Boolean = videoShelfTitleRegex.containsMatchIn(title)

    fun cleanTitleForSongLookup(title: String): String = title
        .replace(videoTitleRegex, "")
        .replace(trailingVideoTagRegex, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .ifBlank { title.trim() }

    fun filterCards(
        items: List<MediaCardItem>,
        songVersionsOnly: Boolean,
        keepOriginalIfAllFiltered: Boolean = false,
    ): List<MediaCardItem> {
        if (!songVersionsOnly || items.isEmpty()) return items
        val filtered = items.filter { item ->
            item.kind != MediaKind.SONG || !isVideoVersion(item.musicVideoType, item.title)
        }
        return if (filtered.isEmpty() && keepOriginalIfAllFiltered) items else filtered
    }

    fun filterTracks(
        tracks: List<Track>,
        songVersionsOnly: Boolean,
        keepOriginalIfAllFiltered: Boolean = true,
    ): List<Track> {
        if (!songVersionsOnly || tracks.isEmpty()) return tracks
        val filtered = tracks.filterNot { isVideoVersion(it.musicVideoType, it.title) }
        return if (filtered.isEmpty() && keepOriginalIfAllFiltered) tracks else filtered
    }

    /**
     * Picks the best official audio song replacement for a music video track from SONG search results.
     */
    fun pickBestSongMatch(original: Track, candidates: List<SongItem>): SongItem? {
        if (candidates.isEmpty()) return null
        val targetTitle = normalizeText(cleanTitleForSongLookup(original.title))
        val targetArtist = normalizeText(
            original.artist
                .substringBefore(",")
                .substringBefore("•")
                .substringBefore("feat.")
                .substringBefore("ft."),
        )

        val scored = candidates
            .filterNot { isVideoVersion(it.musicVideoType, it.title) }
            .map { candidate ->
                val candTitle = normalizeText(cleanTitleForSongLookup(candidate.title))
                val candArtists = normalizeText(candidate.artists.joinToString(" ") { it.name })
                var score = 0
                if (isStrictSongVersion(candidate.musicVideoType)) score += 100
                if (candTitle == targetTitle) {
                    score += 60
                } else if (targetTitle.isNotEmpty() && (candTitle.contains(targetTitle) || targetTitle.contains(candTitle))) {
                    score += 30
                }
                if (targetArtist.isNotEmpty() && candArtists.contains(targetArtist)) {
                    score += 40
                }
                candidate to score
            }
            .filter { (_, score) -> score >= 40 }
            .sortedByDescending { (_, score) -> score }

        return scored.firstOrNull()?.first
    }

    private fun normalizeText(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
}

enum class HomeRowKind {
    QUICK_PICKS,
    LISTEN_AGAIN,
    MIXED_FOR_YOU,
    EXTRA_SECTION,
}

data class HomeRowDescriptor(
    val key: String,
    val title: String,
    val kind: HomeRowKind,
    val section: FeedSection? = null,
)

/**
 * Pure organizer computing automatic (YT Music algorithmic priority) and manual (user-chosen)
 * Home screen row ordering.
 */
object HomeRowOrganizer {
    const val KEY_QUICK_PICKS = "quick_picks"
    const val KEY_LISTEN_AGAIN = "listen_again"
    const val KEY_MIXED_FOR_YOU = "mixed_for_you"

    fun extraSectionKey(title: String): String {
        val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        return "section_${slug.ifBlank { "recommended" }}"
    }

    fun availableRows(feed: HomeFeedData, songVersionsOnly: Boolean = false): List<HomeRowDescriptor> {
        val rows = mutableListOf<HomeRowDescriptor>()
        val seenKeys = mutableSetOf<String>()
        val seenTitles = mutableSetOf<String>()
        val mixedIds = feed.mixedForYou.map { it.id }.toSet()

        val quickPicksItems = SongVersionFilter.filterCards(
            items = feed.quickPicks,
            songVersionsOnly = songVersionsOnly,
            keepOriginalIfAllFiltered = true,
        )
        if (quickPicksItems.isNotEmpty()) {
            val title = feed.quickPicksTitle.ifBlank { "Quick picks" }
            seenKeys += KEY_QUICK_PICKS
            seenTitles += title.trim().lowercase()
            rows += HomeRowDescriptor(
                key = KEY_QUICK_PICKS,
                title = title,
                kind = HomeRowKind.QUICK_PICKS,
            )
        }

        if (feed.listenAgain.isNotEmpty()) {
            seenKeys += KEY_LISTEN_AGAIN
            seenTitles += "listen again"
            rows += HomeRowDescriptor(
                key = KEY_LISTEN_AGAIN,
                title = "Listen again",
                kind = HomeRowKind.LISTEN_AGAIN,
            )
        }

        if (feed.mixedForYou.isNotEmpty()) {
            seenKeys += KEY_MIXED_FOR_YOU
            seenTitles += "mixed for you"
            rows += HomeRowDescriptor(
                key = KEY_MIXED_FOR_YOU,
                title = "Mixed for you",
                kind = HomeRowKind.MIXED_FOR_YOU,
            )
        }

        feed.extraSections.forEach { section ->
            if (songVersionsOnly && SongVersionFilter.isVideoShelfTitle(section.title)) {
                return@forEach
            }
            val filteredItems = SongVersionFilter.filterCards(
                items = section.items,
                songVersionsOnly = songVersionsOnly,
                keepOriginalIfAllFiltered = false,
            )
            if (filteredItems.isEmpty()) return@forEach

            var resolvedTitle = section.title.trim().ifBlank { "Recommended" }
            val normalizedTitle = resolvedTitle.lowercase()
            if (normalizedTitle in seenTitles) {
                if (normalizedTitle == "mixed for you") {
                    val overlap = filteredItems.count { it.id in mixedIds }
                    if (overlap * 2 > filteredItems.size) {
                        return@forEach
                    }
                    resolvedTitle = when {
                        "personalized mixes" !in seenTitles -> "Personalized mixes"
                        "more mixes for you" !in seenTitles -> "More mixes for you"
                        else -> return@forEach
                    }
                } else {
                    return@forEach
                }
            }
            val key = extraSectionKey(resolvedTitle)
            if (seenKeys.add(key)) {
                seenTitles += resolvedTitle.lowercase()
                rows += HomeRowDescriptor(
                    key = key,
                    title = resolvedTitle,
                    kind = HomeRowKind.EXTRA_SECTION,
                    section = section.copy(title = resolvedTitle, items = filteredItems),
                )
            }
        }

        return rows
    }

    fun automaticOrder(rows: List<HomeRowDescriptor>): List<HomeRowDescriptor> {
        return rows.withIndex()
            .sortedWith(compareBy({ automaticPriority(it.value) }, { it.index }))
            .map { it.value }
    }

    private fun automaticPriority(row: HomeRowDescriptor): Int {
        val title = row.title.lowercase()
        return when {
            row.kind == HomeRowKind.QUICK_PICKS || title.contains("quick pick") -> 0
            row.kind == HomeRowKind.LISTEN_AGAIN || title.contains("listen again") -> 1
            title.contains("radio") || title.contains("start radio") -> 2
            row.kind == HomeRowKind.MIXED_FOR_YOU || title.contains("mixed for you") || title.contains("mix") -> 3
            title.contains("forgotten") || title.contains("from your library") -> 4
            title.contains("trending") || title.contains("chart") || title.contains("top ") -> 5
            title.contains("new release") || title.contains("recommended album") || title.contains("album") -> 6
            SongVersionFilter.isVideoShelfTitle(row.title) -> 8
            else -> 7
        }
    }

    fun orderedRows(
        feed: HomeFeedData,
        mode: HomeRowOrderMode,
        manualOrder: List<String>,
        songVersionsOnly: Boolean = false,
    ): List<HomeRowDescriptor> {
        val available = availableRows(feed, songVersionsOnly = songVersionsOnly)
        if (mode == HomeRowOrderMode.AUTOMATIC || manualOrder.isEmpty()) {
            return automaticOrder(available)
        }
        val rankMap = manualOrder.withIndex().associate { (idx, key) -> key to idx }
        val autoSorted = automaticOrder(available)
        val pinned = autoSorted.filter { it.key in rankMap }.sortedBy { rankMap.getValue(it.key) }
        val unpinned = autoSorted.filterNot { it.key in rankMap }
        return pinned + unpinned
    }

    fun normalizeManualOrder(
        feed: HomeFeedData,
        savedOrder: List<String>,
        songVersionsOnly: Boolean = false,
    ): List<String> = orderedRows(
        feed = feed,
        mode = HomeRowOrderMode.MANUAL,
        manualOrder = savedOrder,
        songVersionsOnly = songVersionsOnly,
    ).map { it.key }

    fun moveRow(currentOrder: List<String>, key: String, direction: Int): List<String> {
        val idx = currentOrder.indexOf(key)
        if (idx == -1) return currentOrder
        val target = idx + direction
        if (target !in currentOrder.indices) return currentOrder
        val mutable = currentOrder.toMutableList()
        val moved = mutable.removeAt(idx)
        mutable.add(target, moved)
        return mutable
    }

    fun visibleRows(
        rows: List<HomeRowDescriptor>,
        hiddenKeys: Set<String>,
    ): List<HomeRowDescriptor> {
        if (hiddenKeys.isEmpty()) return rows
        return rows.filterNot { it.key in hiddenKeys }
    }
}

/**
 * Shared row-density limits: cap every shelf vertically at 4 songs/items and horizontally
 * at a 4x3 grid (up to 3 columns, 12 items total when available).
 */
object HomeRowLayout {
    const val MAX_VERTICAL_ITEMS = 4
    const val MAX_HORIZONTAL_COLUMNS = 3
    const val MAX_ROW_ITEMS = MAX_VERTICAL_ITEMS * MAX_HORIZONTAL_COLUMNS

    fun <T> compactGridColumns(items: List<T>): List<List<T>> =
        items.take(MAX_ROW_ITEMS).chunked(MAX_VERTICAL_ITEMS)

    fun <T> horizontalRowItems(items: List<T>): List<T> =
        items.take(MAX_ROW_ITEMS)

    fun shouldUseCompactGrid(itemCount: Int): Boolean =
        itemCount > MAX_VERTICAL_ITEMS
}
