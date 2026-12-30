package com.noah060315.oneuimusic

import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.PageContinuation
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.Section
import com.metrolist.innertubex.pages.SongItem
import com.noah060315.oneuimusic.data.MusicMapper
import com.noah060315.oneuimusic.data.model.HomeShelfStyle
import com.noah060315.oneuimusic.player.WatchtimeSchedule
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAndTrackingTest {

    private fun song(id: String, title: String = "Track $id") = SongItem(
        id = id,
        title = title,
        thumbnail = null,
        artists = listOf(ArtistRef("Artist $id", "a_$id")),
    )

    @Test
    fun mapHomePageExtractsQuickPicksDetectsGridAndCapturesContinuation() {
        val page = BrowsePage(
            title = "Home",
            chips = emptyList(),
            sections = listOf(
                Section(
                    title = "Quick picks",
                    items = (1..8).map { song("q$it") },
                ),
                Section(
                    title = "Listen again",
                    items = listOf(song("l1"), song("l2")),
                ),
                Section(
                    title = "Mixed for you",
                    items = listOf(PlaylistItem("VLPL1", "Discover Mix", null)),
                ),
                Section(
                    title = "Trending songs for you",
                    items = (1..4).map { song("t$it") },
                ),
                Section(
                    title = "Recommended albums",
                    items = listOf(AlbumItem("MPRE1", "Midnight", null, listOf(ArtistRef("Nova", null)), 2026)),
                ),
                Section(
                    title = "Late night grooves",
                    items = (1..8).map { song("g$it") },
                ),
            ),
            continuation = PageContinuation(token = "tok_page_2", visitorData = "vd_1"),
        )

        val mapped = MusicMapper.mapHomePage(page)

        assertTrue(mapped.isLive)
        assertEquals("Quick picks", mapped.quickPicksTitle)
        assertEquals(8, mapped.quickPicks.size)
        assertEquals(2, mapped.listenAgain.size)
        assertEquals(1, mapped.mixedForYou.size)
        assertEquals("tok_page_2", mapped.continuationToken)
        assertEquals("vd_1", mapped.continuationVisitorData)
        assertTrue(mapped.hasMore)

        val extraByTitle = mapped.extraSections.associateBy { it.title }
        assertEquals(HomeShelfStyle.COMPACT_GRID, extraByTitle["Trending songs for you"]?.style)
        assertEquals(HomeShelfStyle.CAROUSEL, extraByTitle["Recommended albums"]?.style)
        assertEquals(HomeShelfStyle.COMPACT_GRID, extraByTitle["Late night grooves"]?.style)
    }

    @Test
    fun mergeHomeContinuationPromotesLateQuickPicksDeduplicatesAndUpdatesToken() {
        val initial = MusicMapper.mapHomePage(
            BrowsePage(
                title = "Home",
                chips = emptyList(),
                sections = listOf(
                    Section(title = "Listen again", items = listOf(song("l1"))),
                    Section(title = "Mixed for you", items = listOf(PlaylistItem("VLPL1", "My Mix", null))),
                    Section(title = "New releases", items = listOf(AlbumItem("MPRE1", "Fresh", null, emptyList()))),
                ),
                continuation = PageContinuation(token = "tok_2", visitorData = "vd_2"),
            ),
        )
        assertTrue(initial.quickPicks.isEmpty())

        val continuation = BrowsePage(
            title = null,
            chips = emptyList(),
            sections = listOf(
                Section(title = "Quick picks", items = (1..5).map { song("qp$it") }),
                Section(title = "New releases", items = listOf(AlbumItem("MPRE2", "Duplicate", null, emptyList()))),
                Section(title = "Forgotten favorites", items = listOf(song("f1"), song("f2"))),
            ),
            continuation = null,
        )

        val merged = MusicMapper.mergeHomeContinuation(initial, continuation)

        assertEquals("Quick picks", merged.quickPicksTitle)
        assertEquals(5, merged.quickPicks.size)
        assertEquals(listOf("New releases", "Forgotten favorites"), merged.extraSections.map { it.title })
        assertEquals(HomeShelfStyle.COMPACT_GRID, merged.extraSections[1].style)
        assertNull(merged.continuationToken)
        assertFalse(merged.hasMore)
    }

    @Test
    fun watchtimeScheduleFormatsSecondsAndComputesNextDelay() {
        assertEquals("0.000", WatchtimeSchedule.formatSeconds(0L))
        assertEquals("12.345", WatchtimeSchedule.formatSeconds(12_345L))
        assertEquals("0.000", WatchtimeSchedule.formatSeconds(-2_500L))

        val schedule = listOf(10, 30, 60, 120)
        assertEquals(10, WatchtimeSchedule.nextFlushDelaySeconds(0L, schedule, null))
        assertEquals(18, WatchtimeSchedule.nextFlushDelaySeconds(12L, schedule, null))
        assertEquals(5, WatchtimeSchedule.nextFlushDelaySeconds(28L, schedule, null))
        assertEquals(45, WatchtimeSchedule.nextFlushDelaySeconds(130L, schedule, 45))
        assertEquals(30, WatchtimeSchedule.nextFlushDelaySeconds(130L, schedule, null))
        assertEquals(10, WatchtimeSchedule.nextFlushDelaySeconds(130L, emptyList(), 3))
    }

    @Test
    fun artworkCacheKeyStripsQueryOnGoogleHostsAndKeepsTierSuffix() {
        assertEquals(
            "https://lh3.googleusercontent.com/abc123@544",
            ArtworkCache.cacheKey("https://lh3.googleusercontent.com/abc123=w544-h544?sqp=xyz&rs=123"),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/abc123@180",
            ArtworkCache.cacheKey(
                "https://lh3.googleusercontent.com/abc123=w544-h544?sqp=xyz&rs=123",
                tier = com.noah060315.oneuimusic.ui.components.ArtworkTier.SMALL,
            ),
        )
        assertEquals(
            "https://yt3.ggpht.com/avatar@544",
            ArtworkCache.cacheKey("https://yt3.ggpht.com/avatar=s544?token=abc"),
        )
        assertEquals(
            "https://example.com/cover.jpg?v=2@544",
            ArtworkCache.cacheKey("https://example.com/cover.jpg?v=2"),
        )
        assertEquals("", ArtworkCache.cacheKey("   "))
    }
}
