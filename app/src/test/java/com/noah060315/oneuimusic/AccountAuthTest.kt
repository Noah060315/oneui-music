package com.noah060315.oneuimusic

import com.metrolist.innertubex.pages.ArtistRef
import com.metrolist.innertubex.pages.SongItem
import com.noah060315.oneuimusic.data.MusicMapper.toTrack
import com.noah060315.oneuimusic.data.model.AccountLibraryData
import com.noah060315.oneuimusic.data.model.AccountSession
import com.noah060315.oneuimusic.data.model.AuthValidation
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountAuthTest {

    @Test
    fun parsesAndValidatesYouTubeAuthCookies() {
        assertFalse(AuthValidation.hasAuthCookie(null))
        assertFalse(AuthValidation.hasAuthCookie(""))
        assertFalse(AuthValidation.hasAuthCookie("PREF=tz=UTC; VISITOR_INFO1_LIVE=abc"))
        assertFalse(AuthValidation.hasAuthCookie("FOOSAPISID=fake_value"))

        assertTrue(AuthValidation.hasAuthCookie("PREF=tz=UTC; SAPISID=abc123/def; HSID=xyz"))
        assertTrue(AuthValidation.hasAuthCookie("__Secure-3PAPISID=tok987; SID=s123"))

        val session = AccountSession(cookie = "SAPISID=abc123; SID=xyz")
        assertTrue(session.hasValidAuthCookie)
    }

    @Test
    fun enforcesStrictHttpsAllowlistForLoginWebView() {
        assertTrue(AuthValidation.isAllowedAuthUrl("https", "accounts.google.com"))
        assertTrue(AuthValidation.isAllowedAuthUrl("https", "music.youtube.com"))
        assertTrue(AuthValidation.isAllowedAuthUrl("https", "accounts.youtube.com"))
        assertTrue(AuthValidation.isAllowedAuthUrl("https", "ogs.google.com"))

        assertFalse(AuthValidation.isAllowedAuthUrl("http", "accounts.google.com"))
        assertFalse(AuthValidation.isAllowedAuthUrl("javascript", "accounts.google.com"))
        assertFalse(AuthValidation.isAllowedAuthUrl("file", ""))
        assertFalse(AuthValidation.isAllowedAuthUrl("intent", "music.youtube.com"))
        assertFalse(AuthValidation.isAllowedAuthUrl("https", "accounts.google.com.evil.example"))
        assertFalse(AuthValidation.isAllowedAuthUrl("https", "notgoogle.com"))
        assertFalse(AuthValidation.isAllowedAuthUrl("https", null))
    }

    @Test
    fun sanitizesPlaylistTitlesAndYtCfgValues() {
        assertNull(AuthValidation.sanitizePlaylistTitle("   "))
        assertEquals("My Mix", AuthValidation.sanitizePlaylistTitle("  My Mix  "))
        assertEquals(150, AuthValidation.sanitizePlaylistTitle("a".repeat(200))?.length)

        assertNull(AuthValidation.sanitizeYtCfgValue(null))
        assertNull(AuthValidation.sanitizeYtCfgValue("null"))
        assertNull(AuthValidation.sanitizeYtCfgValue("\"\""))
        assertEquals(
            "{\"v\":\"abc\",\"u\":\"0\"}",
            AuthValidation.sanitizeYtCfgValue("\"{\\\"v\\\":\\\"abc\\\",\\\"u\\\":\\\"0\\\"}\""),
        )
    }

    @Test
    fun preservesPlaylistSetVideoIdAndLibraryIdSets() {
        val song = SongItem(
            id = "vid1",
            title = "Song 1",
            thumbnail = null,
            artists = listOf(ArtistRef("Artist", "UC123")),
            playlistSetVideoId = "SETVID999",
        )
        val track = song.toTrack()
        assertEquals("SETVID999", track.playlistSetVideoId)

        val library = AccountLibraryData(
            likedSongs = listOf(track),
            playlists = listOf(
                MediaCardItem(
                    id = "playlist_VLPL123",
                    title = "Favorites",
                    subtitle = "Playlist",
                    kind = MediaKind.PLAYLIST,
                    browseId = "VLPL123",
                    playlistId = "PL123",
                ),
            ),
            artists = listOf(
                MediaCardItem(
                    id = "artist_UC123",
                    title = "Artist",
                    subtitle = "Artist",
                    kind = MediaKind.ARTIST,
                    browseId = "UC123",
                ),
            ),
        )
        assertTrue("vid1" in library.likedSongIds)
        assertTrue("PL123" in library.savedPlaylistIds)
        assertTrue("UC123" in library.subscribedArtistIds)
    }

    @Test
    fun normalizesCompositeDataSyncIds() {
        assertNull(AuthValidation.normalizeDataSyncId(null))
        assertNull(AuthValidation.normalizeDataSyncId("   "))
        assertNull(AuthValidation.normalizeDataSyncId("||"))
        assertEquals("10987654321", AuthValidation.normalizeDataSyncId("10987654321||"))
        assertEquals("10987654321", AuthValidation.normalizeDataSyncId("  10987654321  "))
        assertEquals("999111", AuthValidation.normalizeDataSyncId("999111||10987654321"))
        assertEquals("10987654321", AuthValidation.normalizeDataSyncId("||10987654321"))
    }
}
