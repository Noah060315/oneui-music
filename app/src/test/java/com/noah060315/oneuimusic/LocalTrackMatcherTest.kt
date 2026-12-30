package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.data.local.LocalTrackMatcher
import com.noah060315.oneuimusic.data.local.LocalTrackMatcher.LocalCandidate
import com.noah060315.oneuimusic.data.local.LocalTrackMatcher.LocalOverrideSpec
import com.noah060315.oneuimusic.data.local.LocalTrackMatcher.RemoteTrackQuery
import com.noah060315.oneuimusic.data.model.LocalFormatTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalTrackMatcherTest {

    private fun buildCandidate(
        uri: String,
        title: String,
        artist: String,
        album: String? = null,
        codecLabel: String = "FLAC",
        tier: LocalFormatTier = LocalFormatTier.LOSSLESS,
        qualityRank: Int = 200,
        sizeBytes: Long = 20_000_000L,
    ): LocalCandidate {
        val norm = LocalTrackMatcher.normalizeMetadata(title = title, artist = artist, album = album)
        return LocalCandidate(
            contentUri = uri,
            rawTitle = title,
            rawArtist = artist,
            rawAlbum = album,
            normTitleKey = norm.normTitleKey,
            primaryArtistKey = norm.primaryArtistKey,
            artistTokens = norm.artistTokens,
            versionModifiers = norm.versionModifiers,
            codecLabel = codecLabel,
            formatTier = tier,
            qualityRank = qualityRank,
            sizeBytes = sizeBytes,
        )
    }

    @Test
    fun atmosLengthIndependenceMatchesWithoutDurationGating() {
        // Spec case 1: "Song (Official Audio)" (3:15) matches local "Song (Dolby Atmos)" (4:02)
        val query = RemoteTrackQuery(
            videoId = "yt_song_1",
            title = "Song (Official Audio)",
            artist = "Artist Alpha",
        )
        val atmosCandidate = buildCandidate(
            uri = "content://media/external/audio/media/101",
            title = "Song (Dolby Atmos)",
            artist = "Artist Alpha",
            codecLabel = "ATMOS",
            tier = LocalFormatTier.ATMOS,
            qualityRank = 300,
        )

        val winner = LocalTrackMatcher.selectBestMatch(
            query = query,
            override = null,
            titlePassCandidates = listOf(atmosCandidate),
        )
        assertNotNull(winner)
        assertEquals(atmosCandidate.contentUri, winner?.contentUri)
        assertEquals("ATMOS", winner?.codecLabel)
        assertEquals(LocalFormatTier.ATMOS, winner?.formatTier)
    }

    @Test
    fun versionParityRejectsMismatchedModifiers() {
        // Spec case 2: Studio version must not match Acoustic / Live / Remix / Sped Up / Slowed+Reverb
        val studioQuery = RemoteTrackQuery(
            videoId = "yt_studio",
            title = "Blinding Lights",
            artist = "The Weeknd",
        )
        val mismatched = listOf(
            buildCandidate("content://1", "Blinding Lights (Acoustic)", "The Weeknd"),
            buildCandidate("content://2", "Blinding Lights (Live)", "The Weeknd"),
            buildCandidate("content://3", "Blinding Lights (Remix)", "The Weeknd"),
            buildCandidate("content://4", "Blinding Lights (Sped Up)", "The Weeknd"),
            buildCandidate("content://5", "Blinding Lights (Slowed + Reverb)", "The Weeknd"),
        )
        assertNull(
            LocalTrackMatcher.selectBestMatch(
                query = studioQuery,
                override = null,
                titlePassCandidates = mismatched,
            ),
        )

        // Matching version modifier should succeed
        val spedUpQuery = RemoteTrackQuery(
            videoId = "yt_sped",
            title = "Blinding Lights (Speed Up)",
            artist = "The Weeknd",
        )
        val spedUpCandidate = buildCandidate("content://6", "Blinding Lights (Sped Up)", "The Weeknd")
        val matched = LocalTrackMatcher.selectBestMatch(
            query = spedUpQuery,
            override = null,
            titlePassCandidates = listOf(spedUpCandidate),
        )
        assertEquals("content://6", matched?.contentUri)
    }

    @Test
    fun youtubeNoiseAndTopicChannelCleanupMatchesCleanLocalFile() {
        // Spec case 3: Noise tags + "- Topic" / "VEVO" suffixes are stripped cleanly
        val query = RemoteTrackQuery(
            videoId = "yt_noise",
            title = "Midnight City (Official Music Video) [4K] [Remastered 2023]",
            artist = "M83 - Topic",
        )
        val local = buildCandidate(
            uri = "content://202",
            title = "Midnight City (Hi-Res 24-bit Lossless)",
            artist = "M83",
        )

        val winner = LocalTrackMatcher.selectBestMatch(
            query = query,
            override = null,
            titlePassCandidates = listOf(local),
        )
        assertNotNull(winner)
        assertEquals("content://202", winner?.contentUri)
    }

    @Test
    fun featuredArtistReorderingAndExtractionMatches() {
        // Spec case 4: feat. in title vs artist column
        val query = RemoteTrackQuery(
            videoId = "yt_feat",
            title = "Starboy (feat. Daft Punk)",
            artist = "The Weeknd",
        )
        val local = buildCandidate(
            uri = "content://303",
            title = "Starboy",
            artist = "The Weeknd, Daft Punk",
        )

        val winner = LocalTrackMatcher.selectBestMatch(
            query = query,
            override = null,
            titlePassCandidates = listOf(local),
        )
        assertNotNull(winner)
        assertEquals("content://303", winner?.contentUri)

        val normQuery = LocalTrackMatcher.normalizeMetadata("Starboy (ft. Daft Punk)", "The Weeknd")
        assertEquals("starboy", normQuery.normTitleKey)
        assertTrue(normQuery.artistTokens.contains("the weeknd"))
        assertTrue(normQuery.artistTokens.contains("daft punk"))
    }

    @Test
    fun genericOrBlankArtistsAreSafelyRejected() {
        // Spec case 5: Never match generic artist buckets
        val genericNames = listOf("", "Unknown", "Unknown Artist", "<unknown>", "Various Artists")
        for (artist in genericNames) {
            val query = RemoteTrackQuery("yt_gen", "Intro", artist)
            val candidate = buildCandidate("content://404", "Intro", "Real Artist")
            assertNull(
                "Expected rejection for query artist '$artist'",
                LocalTrackMatcher.selectBestMatch(query, null, listOf(candidate)),
            )

            val realQuery = RemoteTrackQuery("yt_real", "Intro", "Real Artist")
            val genericCandidate = buildCandidate("content://405", "Intro", artist)
            assertNull(
                "Expected rejection for candidate artist '$artist'",
                LocalTrackMatcher.selectBestMatch(realQuery, null, listOf(genericCandidate)),
            )
        }
    }

    @Test
    fun configurableMultiFormatTieBreakAndAutoSwapWork() {
        // Spec case 6: Exact [preferred, fallback, remainingThird] tie-break order
        val query = RemoteTrackQuery("yt_multi", "Lose Yourself", "Eminem")
        val atmos = buildCandidate("content://atmos", "Lose Yourself", "Eminem", codecLabel = "ATMOS", tier = LocalFormatTier.ATMOS, qualityRank = 300)
        val flac = buildCandidate("content://flac", "Lose Yourself", "Eminem", codecLabel = "FLAC", tier = LocalFormatTier.LOSSLESS, qualityRank = 200)
        val mp3 = buildCandidate("content://mp3", "Lose Yourself", "Eminem", codecLabel = "MP3", tier = LocalFormatTier.LOSSY, qualityRank = 100)
        val pool = listOf(mp3, flac, atmos)

        assertEquals(
            "content://atmos",
            LocalTrackMatcher.selectBestMatch(query, null, pool, preferredFormatTier = LocalFormatTier.ATMOS, fallbackFormatTier = LocalFormatTier.LOSSLESS)?.contentUri,
        )
        assertEquals(
            "content://flac",
            LocalTrackMatcher.selectBestMatch(query, null, pool, preferredFormatTier = LocalFormatTier.LOSSLESS, fallbackFormatTier = LocalFormatTier.ATMOS)?.contentUri,
        )
        assertEquals(
            "content://mp3",
            LocalTrackMatcher.selectBestMatch(query, null, pool, preferredFormatTier = LocalFormatTier.LOSSY, fallbackFormatTier = LocalFormatTier.LOSSLESS)?.contentUri,
        )
        // Without preferred tier, falls back to fallbackFormatTier before third tier
        assertEquals(
            "content://atmos",
            LocalTrackMatcher.selectBestMatch(query, null, listOf(mp3, atmos), preferredFormatTier = LocalFormatTier.LOSSLESS, fallbackFormatTier = LocalFormatTier.ATMOS)?.contentUri,
        )

        // Setting preferred = current fallback auto-swaps both
        val (newPref, newFallback) = LocalTrackMatcher.reconcileFormatPriority(
            currentPreferred = LocalFormatTier.ATMOS,
            currentFallback = LocalFormatTier.LOSSLESS,
            newPreferred = LocalFormatTier.LOSSLESS,
        )
        assertEquals(LocalFormatTier.LOSSLESS, newPref)
        assertEquals(LocalFormatTier.ATMOS, newFallback)
    }

    @Test
    fun ignoreAndPinOverridesTakePrecedenceOverAutoMatch() {
        // Spec case 7: IGNORE forces stream; PIN forces chosen URI even if metadata differs
        val query = RemoteTrackQuery("yt_ovr", "Exact Match", "Exact Artist")
        val autoCandidate = buildCandidate("content://auto", "Exact Match", "Exact Artist")
        val pinnedCandidate = buildCandidate("content://pinned", "Alt Master", "Different Artist", codecLabel = "ALAC", tier = LocalFormatTier.LOSSLESS)

        assertNull(
            LocalTrackMatcher.selectBestMatch(
                query = query,
                override = LocalOverrideSpec(mode = LocalTrackMatcher.OVERRIDE_IGNORE),
                titlePassCandidates = listOf(autoCandidate),
            ),
        )

        val pinned = LocalTrackMatcher.selectBestMatch(
            query = query,
            override = LocalOverrideSpec(mode = LocalTrackMatcher.OVERRIDE_PIN, pinnedUri = "content://pinned"),
            titlePassCandidates = listOf(autoCandidate),
            pinnedCandidate = pinnedCandidate,
        )
        assertNotNull(pinned)
        assertTrue(pinned!!.isPinned)
        assertEquals("content://pinned", pinned.contentUri)
        assertEquals("ALAC", pinned.codecLabel)
    }
}
