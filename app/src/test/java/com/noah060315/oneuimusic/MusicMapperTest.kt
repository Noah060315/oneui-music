package com.noah060315.oneuimusic

import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.BrowseLink
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.Section
import com.metrolist.innertubex.pages.SongItem
import com.noah060315.oneuimusic.data.MusicMapper
import com.noah060315.oneuimusic.data.MusicMapper.toMediaCardItem
import com.noah060315.oneuimusic.data.MusicMapper.toTrack
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.formatDurationMillis
import com.noah060315.oneuimusic.data.model.formatDurationSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicMapperTest {

    @Test
    fun mapsSongAlbumAndPlaylistItemsProperly() {
        val song = SongItem(
            id = "vid123",
            title = "Ride It",
            thumbnail = "https://lh3.googleusercontent.com/abc=w120-h120",
            artists = listOf(ArtistRef("Regard", "art1")),
            durationSeconds = 158,
        )
        val track = song.toTrack()
        assertEquals("vid123", track.id)
        assertEquals("Regard", track.artist)
        assertEquals("", track.qualityLabel)
        assertEquals("https://lh3.googleusercontent.com/abc=w544-h544", track.thumbnailUrl)

        val songCard = song.toMediaCardItem()
        assertNotNull(songCard)
        assertNull(songCard!!.badge)
        assertEquals("Regard", songCard.subtitle)
        assertTrue(!songCard.subtitle.contains("Lossless", ignoreCase = true))

        val album = AlbumItem(
            id = "MPREb123",
            title = "Deep House 2026",
            thumbnail = "https://lh3.googleusercontent.com/def=s120",
            artists = listOf(ArtistRef("Selected", null)),
            year = 2026,
        )
        val albumCard = album.toMediaCardItem()
        assertNotNull(albumCard)
        assertEquals(MediaKind.ALBUM, albumCard!!.kind)
        assertEquals("Selected • 2026", albumCard.subtitle)
        assertEquals("https://lh3.googleusercontent.com/def=s544", albumCard.thumbnailUrl)

        val albumNoYear = AlbumItem(
            id = "MPREb456",
            title = "Untitled",
            thumbnail = null,
            artists = listOf(ArtistRef("Nova", null)),
            year = null,
        ).toMediaCardItem()
        assertNotNull(albumNoYear)
        assertEquals("Nova", albumNoYear!!.subtitle)
        assertNotEquals("Hi-Res", albumNoYear.subtitle)

        val playlist = PlaylistItem(
            id = "VLPL12345",
            title = "Energy Mix",
            thumbnail = null,
            author = ArtistRef("YouTube Music", null),
            subtitle = "Daily Mix • 2026",
        )
        val playlistCard = playlist.toMediaCardItem()
        assertEquals("PL12345", playlistCard?.playlistId)
        assertEquals(MediaKind.PLAYLIST, playlistCard?.kind)
    }

    @Test
    fun mapsPreferredMoodChipsWithForYouFirstAndDefault() {
        val page = BrowsePage(
            title = "Home",
            chips = listOf(
                BrowseLink(id = "c1", title = "Energize", params = "p_energy"),
                BrowseLink(id = "c2", title = "Relax", params = "p_relax"),
                BrowseLink(id = "c3", title = "Focus", params = "p_focus"),
            ),
            sections = listOf(
                Section(
                    title = "Listen again",
                    items = listOf(
                        SongItem("s1", "Track 1", null, listOf(ArtistRef("Artist 1", null))),
                    ),
                ),
                Section(
                    title = "Mixed for you",
                    items = listOf(
                        PlaylistItem("VLPL1", "Chill Mix", null),
                    ),
                ),
            ),
            continuation = null,
        )

        val mapped = MusicMapper.mapHomePage(page)
        assertTrue(mapped.isLive)
        assertEquals(MusicMapper.FOR_YOU_CHIP_ID, mapped.chips[0].id)
        assertEquals("For you", mapped.chips[0].label)
        assertNull(mapped.chips[0].params)
        assertEquals("Energise", mapped.chips[1].label)
        assertEquals("p_energy", mapped.chips[1].params)
        assertEquals("Relax", mapped.chips[2].label)
        assertEquals("p_relax", mapped.chips[2].params)
        assertEquals("Sleep", mapped.chips[3].label)
        assertEquals("Focus", mapped.chips[4].label)
        assertEquals("Track 1", mapped.listenAgain.first().title)
        assertEquals("Chill Mix", mapped.mixedForYou.first().title)
    }

    @Test
    fun formatsDurationsAccurately() {
        assertEquals("0:00", formatDurationMillis(0))
        assertEquals("3:34", formatDurationMillis(214_000))
        assertEquals("2:05", formatDurationSeconds(125))
        assertEquals("--:--", formatDurationSeconds(null))
    }

    @Test
    fun mapsSharedBrowseIdChipsAndLinksToUniqueIds() {
        val chips = listOf(
            BrowseLink(id = "FEmusic_home", title = "Energize", params = "p1"),
            BrowseLink(id = "FEmusic_home", title = "Feel good", params = "p2"),
            BrowseLink(id = "FEmusic_home", title = "Relax", params = "p3"),
            BrowseLink(id = "FEmusic_home", title = "Sleep", params = "p4"),
            BrowseLink(id = "FEmusic_home", title = "Workout", params = "p5"),
            BrowseLink(id = "FEmusic_home", title = "Focus", params = "p6"),
        )
        val mappedChips = MusicMapper.mapMoodChips(chips)
        assertEquals("For you", mappedChips.first().label)
        assertEquals(7, mappedChips.size)
        assertEquals(mappedChips.size, mappedChips.map { it.id }.toSet().size)

        val moodLinks = listOf(
            BrowseLink(id = "FEmusic_moods_and_genres_category", title = "Pop", params = "m1"),
            BrowseLink(id = "FEmusic_moods_and_genres_category", title = "Rock", params = "m2"),
        ).mapNotNull { it.toMediaCardItem() }
        assertEquals(2, moodLinks.map { it.id }.toSet().size)
    }

    @Test
    fun buildsHeroBannersWithThreeRowsEachUpToFiveSlides() {
        val songs = (1..18).mapNotNull { idx ->
            SongItem(
                id = "vid_$idx",
                title = "Song $idx",
                thumbnail = "https://lh3.googleusercontent.com/s$idx=w120-h120",
                artists = listOf(ArtistRef("Artist $idx", null)),
            ).toMediaCardItem(defaultBadge = null)
        }
        val slides = MusicMapper.buildHeroBanners(
            quickPicks = songs,
            listenAgain = emptyList(),
            mixedForYou = emptyList(),
            extraSections = emptyList(),
        )
        assertEquals(5, slides.size)
        assertTrue(slides.all { it.tracks.size == 3 })
        assertTrue(slides.all { !it.thumbnailUrl.isNullOrBlank() })
        assertEquals("vid_1", slides[0].tracks[0].videoId)
        assertEquals("vid_4", slides[1].tracks[0].videoId)
    }

    @Test
    fun ensureForYouFirstMovesOrInsertsForYouAtIndexZero() {
        val reordered = MusicMapper.ensureForYouFirst(
            listOf(
                MoodChip(id = "energy", label = "Energise", params = "p1"),
                MoodChip(id = "remote_for_you", label = "For you", params = "p_fy"),
                MoodChip(id = "relax", label = "Relax", params = "p2"),
            ),
        )
        assertEquals(3, reordered.size)
        assertEquals(MusicMapper.FOR_YOU_CHIP_ID, reordered[0].id)
        assertEquals("For you", reordered[0].label)
        assertNull(reordered[0].params)
        assertEquals("Energise", reordered[1].label)
        assertEquals("Relax", reordered[2].label)
        assertTrue(MusicMapper.ensureForYouFirst(emptyList()).isEmpty())
    }
}
