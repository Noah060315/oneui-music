package com.noah060315.oneuimusic

import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.SongItem
import com.noah060315.oneuimusic.data.HomeRowLayout
import com.noah060315.oneuimusic.data.HomeRowOrganizer
import com.noah060315.oneuimusic.data.SongVersionFilter
import com.noah060315.oneuimusic.data.model.FeedSection
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRowAndSongFilterTest {

    private fun card(
        id: String,
        title: String,
        kind: MediaKind = MediaKind.SONG,
        musicVideoType: String? = null,
    ) = MediaCardItem(
        id = id,
        title = title,
        subtitle = "Artist • Lossless",
        kind = kind,
        videoId = if (kind == MediaKind.SONG) id else null,
        musicVideoType = musicVideoType,
    )

    private fun sampleFeed() = HomeFeedData(
        banners = emptyList(),
        chips = emptyList(),
        quickPicksTitle = "Quick picks",
        quickPicks = listOf(
            card("qp1", "Blinding Lights", musicVideoType = "MUSIC_VIDEO_TYPE_ATV"),
            card("qp2", "Starboy (Official Video)", musicVideoType = "MUSIC_VIDEO_TYPE_OMV"),
        ),
        listenAgain = listOf(card("la1", "Midnight City", musicVideoType = "MUSIC_VIDEO_TYPE_ATV")),
        mixedForYou = listOf(card("mix1", "My Mix", kind = MediaKind.PLAYLIST)),
        extraSections = listOf(
            FeedSection("Music videos for you", listOf(card("mv1", "Live Show", musicVideoType = "MUSIC_VIDEO_TYPE_OMV"))),
            FeedSection("Recommended albums", listOf(card("a1", "Album One", kind = MediaKind.ALBUM))),
            FeedSection("Start radio", listOf(card("r1", "Chill Radio", musicVideoType = "MUSIC_VIDEO_TYPE_ATV"))),
            FeedSection("Trending songs", listOf(card("t1", "Top Hit", musicVideoType = "MUSIC_VIDEO_TYPE_ATV"))),
        ),
    )

    @Test
    fun detectsVideoVersionsAndCleansVideoTitles() {
        assertFalse(SongVersionFilter.isVideoVersion("MUSIC_VIDEO_TYPE_ATV", "Song (Official Video)"))
        assertTrue(SongVersionFilter.isVideoVersion("MUSIC_VIDEO_TYPE_OMV", "Song"))
        assertTrue(SongVersionFilter.isVideoVersion("MUSIC_VIDEO_TYPE_UGC", "Song"))
        assertTrue(SongVersionFilter.isVideoVersion(null, "Levitating (Official Music Video)"))
        assertTrue(SongVersionFilter.isVideoVersion(null, "Blinding Lights [MV]"))
        assertTrue(SongVersionFilter.isVideoVersion(null, "Save Your Tears - Official Video"))
        assertFalse(SongVersionFilter.isVideoVersion(null, "Save Your Tears"))

        assertEquals("Levitating", SongVersionFilter.cleanTitleForSongLookup("Levitating (Official Music Video)"))
        assertEquals("Save Your Tears", SongVersionFilter.cleanTitleForSongLookup("Save Your Tears - Official Video"))
    }

    @Test
    fun pickBestSongMatchPrefersAtvAudioVersionOverVideo() {
        val original = Track(
            id = "vid_omv",
            title = "Blinding Lights (Official Video)",
            artist = "The Weeknd",
            musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
        )
        val candidates = listOf(
            SongItem(
                id = "vid_omv_2",
                title = "Blinding Lights (Official Video)",
                thumbnail = null,
                artists = listOf(ArtistRef("The Weeknd", null)),
                musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
            ),
            SongItem(
                id = "vid_cover",
                title = "Blinding Lights",
                thumbnail = null,
                artists = listOf(ArtistRef("Random Cover", null)),
                musicVideoType = "MUSIC_VIDEO_TYPE_UGC",
            ),
            SongItem(
                id = "vid_atv",
                title = "Blinding Lights",
                thumbnail = null,
                artists = listOf(ArtistRef("The Weeknd", null)),
                musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
            ),
        )

        val picked = SongVersionFilter.pickBestSongMatch(original, candidates)
        assertEquals("vid_atv", picked?.id)
    }

    @Test
    fun songVersionsOnlyFiltersVideoCardsAndVideoShelves() {
        val feed = sampleFeed()
        val withVideos = HomeRowOrganizer.availableRows(feed, songVersionsOnly = false)
        assertTrue(withVideos.any { it.title == "Music videos for you" })

        val songsOnly = HomeRowOrganizer.availableRows(feed, songVersionsOnly = true)
        assertFalse(songsOnly.any { it.title == "Music videos for you" })

        val filteredQuickPicks = SongVersionFilter.filterCards(feed.quickPicks, songVersionsOnly = true)
        assertEquals(listOf("qp1"), filteredQuickPicks.map { it.id })
    }

    @Test
    fun automaticOrderPrioritizesQuickPicksThenListenAgainThenRadiosThenMixes() {
        val ordered = HomeRowOrganizer.orderedRows(
            feed = sampleFeed(),
            mode = HomeRowOrderMode.AUTOMATIC,
            manualOrder = emptyList(),
        )
        assertEquals(
            listOf(
                "Quick picks",
                "Listen again",
                "Start radio",
                "Mixed for you",
                "Trending songs",
                "Recommended albums",
                "Music videos for you",
            ),
            ordered.map { it.title },
        )
    }

    @Test
    fun manualOrderReordersRowsAppendsNewRowsAndSupportsMovingUpDown() {
        val feed = sampleFeed()
        val customOrder = listOf(
            HomeRowOrganizer.extraSectionKey("Start radio"),
            HomeRowOrganizer.KEY_QUICK_PICKS,
            HomeRowOrganizer.KEY_MIXED_FOR_YOU,
        )
        val ordered = HomeRowOrganizer.orderedRows(
            feed = feed,
            mode = HomeRowOrderMode.MANUAL,
            manualOrder = customOrder,
            songVersionsOnly = true,
        )
        assertEquals("Start radio", ordered[0].title)
        assertEquals("Quick picks", ordered[1].title)
        assertEquals("Mixed for you", ordered[2].title)
        // Remaining rows still appear afterward so nothing is lost
        assertTrue(ordered.map { it.title }.containsAll(listOf("Listen again", "Trending songs", "Recommended albums")))

        val movedDown = HomeRowOrganizer.moveRow(customOrder, HomeRowOrganizer.extraSectionKey("Start radio"), 1)
        assertEquals(HomeRowOrganizer.KEY_QUICK_PICKS, movedDown[0])
        assertEquals(HomeRowOrganizer.extraSectionKey("Start radio"), movedDown[1])

        val clampedUp = HomeRowOrganizer.moveRow(customOrder, HomeRowOrganizer.extraSectionKey("Start radio"), -1)
        assertEquals(customOrder, clampedUp)
    }

    @Test
    fun homeRowLayoutLimitsEveryRowToFourVerticalByThreeHorizontal() {
        val twentyItems = (1..20).map { "item_$it" }
        val columns = HomeRowLayout.compactGridColumns(twentyItems)
        assertEquals(3, columns.size)
        assertTrue(columns.all { it.size == 4 })
        assertEquals(12, HomeRowLayout.horizontalRowItems(twentyItems).size)

        val tenItems = (1..10).map { "item_$it" }
        val partialColumns = HomeRowLayout.compactGridColumns(tenItems)
        assertEquals(listOf(4, 4, 2), partialColumns.map { it.size })

        assertFalse(HomeRowLayout.shouldUseCompactGrid(4))
        assertTrue(HomeRowLayout.shouldUseCompactGrid(5))
    }

    @Test
    fun availableRowsDropsOverlappingAndRenamesDistinctMixedForYouExtras() {
        val feed = HomeFeedData(
            banners = emptyList(),
            chips = emptyList(),
            quickPicksTitle = "Quick picks",
            quickPicks = emptyList(),
            listenAgain = emptyList(),
            mixedForYou = listOf(
                card("mix1", "Mix 1", kind = MediaKind.PLAYLIST),
                card("mix2", "Mix 2", kind = MediaKind.PLAYLIST),
            ),
            extraSections = listOf(
                FeedSection(
                    title = "Mixed for you",
                    items = listOf(
                        card("mix1", "Mix 1", kind = MediaKind.PLAYLIST),
                        card("mix2", "Mix 2", kind = MediaKind.PLAYLIST),
                    ),
                ),
                FeedSection(
                    title = "Mixed for you",
                    items = listOf(
                        card("mix3", "Mix 3", kind = MediaKind.PLAYLIST),
                        card("mix4", "Mix 4", kind = MediaKind.PLAYLIST),
                    ),
                ),
            ),
        )
        val rows = HomeRowOrganizer.availableRows(feed, songVersionsOnly = false)
        assertEquals(listOf("Mixed for you", "Personalized mixes"), rows.map { it.title })
    }

    @Test
    fun visibleRowsHidesSelectedRowsAndPreservesOrder() {
        val ordered = HomeRowOrganizer.orderedRows(
            feed = sampleFeed(),
            mode = HomeRowOrderMode.AUTOMATIC,
            manualOrder = emptyList(),
        )
        assertEquals(ordered, HomeRowOrganizer.visibleRows(ordered, emptySet()))

        val hidden = setOf(
            HomeRowOrganizer.KEY_LISTEN_AGAIN,
            HomeRowOrganizer.extraSectionKey("Music videos for you"),
        )
        val visible = HomeRowOrganizer.visibleRows(ordered, hidden)
        assertEquals(
            listOf(
                "Quick picks",
                "Start radio",
                "Mixed for you",
                "Trending songs",
                "Recommended albums",
            ),
            visible.map { it.title },
        )

        val allHidden = ordered.map { it.key }.toSet()
        assertTrue(HomeRowOrganizer.visibleRows(ordered, allHidden).isEmpty())
    }
}
