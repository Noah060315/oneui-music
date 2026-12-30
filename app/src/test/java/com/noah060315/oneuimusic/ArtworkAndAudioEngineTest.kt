package com.noah060315.oneuimusic

import com.metrolist.innertubex.pages.ArtistRef
import com.noah060315.oneuimusic.data.MusicMapper.toArtistUiModels
import com.noah060315.oneuimusic.data.PlaylistIdNormalizer
import com.noah060315.oneuimusic.player.DirectMultichannelClassifier
import com.noah060315.oneuimusic.player.LocalFirstRoutingDataSource
import com.noah060315.oneuimusic.player.LocalTelemetryRules
import com.noah060315.oneuimusic.player.MusicPlayerController
import com.noah060315.oneuimusic.player.PlaybackRoutingPolicy
import com.noah060315.oneuimusic.player.SamsungCodecRanker
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ArtworkUrlOptimizer
import com.noah060315.oneuimusic.ui.components.normalizeAdaptivePaletteArgb
import com.noah060315.oneuimusic.ui.components.rgbToHslJvm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkAndAudioEngineTest {

    @Test
    fun artworkUrlOptimizerRewritesGoogleHostsAndCacheKeys() {
        val raw = "https://lh3.googleusercontent.com/abc123=w120-h120-l90-rj"
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=w180-h180-l90-rj",
            ArtworkUrlOptimizer.optimize(raw, ArtworkTier.SMALL),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=w360-h360-l90-rj",
            ArtworkUrlOptimizer.optimize(raw, ArtworkTier.MEDIUM),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/abc123=w544-h544-l90-rj",
            ArtworkUrlOptimizer.optimize(raw, ArtworkTier.LARGE),
        )
        assertEquals(ArtworkTier.SMALL, ArtworkUrlOptimizer.tierForDp(48f))
        assertEquals(ArtworkTier.MEDIUM, ArtworkUrlOptimizer.tierForDp(156f))
        assertEquals(ArtworkTier.LARGE, ArtworkUrlOptimizer.tierForDp(304f))

        val smallKey = ArtworkUrlOptimizer.cacheKey(raw, ArtworkTier.SMALL)
        val largeKey = ArtworkUrlOptimizer.cacheKey(raw, ArtworkTier.LARGE)
        assertTrue(smallKey.endsWith("@180"))
        assertTrue(largeKey.endsWith("@544"))
        assertEquals(smallKey.substringBefore('@'), largeKey.substringBefore('@'))

        val nonGoogle = "https://example.com/cover.jpg"
        assertEquals(nonGoogle, ArtworkUrlOptimizer.optimize(nonGoogle, ArtworkTier.LARGE))
    }

    @Test
    fun adaptivePaletteNormalizerHandlesMonochromeAndChromatic() {
        val (monoPrimary, monoSecondary) = normalizeAdaptivePaletteArgb(0xFF808080.toInt())
        assertEquals(0xFF141418.toInt(), monoPrimary)
        assertEquals(0xFF0A0A0D.toInt(), monoSecondary)

        val (redPrimary, redSecondary) = normalizeAdaptivePaletteArgb(0xFFFF0000.toInt())
        val pHsl = rgbToHslJvm(redPrimary)
        val sHsl = rgbToHslJvm(redSecondary)
        assertTrue("Expected primary saturation in 0.58..0.90, got ${pHsl[1]}", pHsl[1] in 0.57f..0.91f)
        assertTrue("Expected primary lightness in 0.17..0.27, got ${pHsl[2]}", pHsl[2] in 0.16f..0.28f)
        assertTrue("Expected secondary lightness in 0.08..0.14, got ${sHsl[2]}", sHsl[2] in 0.07f..0.15f)
        assertTrue(sHsl[2] < pHsl[2])
    }

    @Test
    fun playlistIdNormalizerMapsLikedMusicAndRejectsLikedVideos() {
        assertEquals("LM", PlaylistIdNormalizer.normalizeForBrowse("VLLM", null, null))
        assertEquals("LM", PlaylistIdNormalizer.normalizeForBrowse(null, "LM", null))
        assertEquals("LM", PlaylistIdNormalizer.normalizeForBrowse("FEmusic_liked_videos", null, "Liked Music"))
        assertNull(PlaylistIdNormalizer.normalizeForBrowse("FEmusic_liked_videos", null, "Other"))
        assertEquals("PL12345", PlaylistIdNormalizer.normalizeForBrowse("VLPL12345", null, "My Mix"))
    }

    @Test
    fun samsungCodecRankerOrdersHardwareDecodersAheadOfSoftware() {
        val shuffled = listOf(
            "c2.android.eac3.decoder",
            "c2.exynos.aac.decoder",
            "c2.sec.aac.decoder",
            "c2.dolby.eac3_joc.decoder",
            "OMX.google.aac.decoder",
            "c2.vendor.custom",
        )
        val sorted = SamsungCodecRanker.sortByCodecPriority(shuffled) { it }
        assertEquals("c2.dolby.eac3_joc.decoder", sorted[0])
        assertEquals("c2.sec.aac.decoder", sorted[1])
        assertEquals("c2.exynos.aac.decoder", sorted[2])
        assertEquals("c2.vendor.custom", sorted[3])
        assertTrue(sorted.takeLast(2).all { it.contains("android") || it.contains("google") })
    }

    @Test
    fun directMultichannelClassifierReportsHonestStates() {
        val inactive = DirectMultichannelClassifier.classifyDirectMultichannelStatus(
            spatializerAvailable = true,
            spatializerEnabled = false,
            immersiveSupported = true,
            channelCount = 6,
            canBeSpatialized = true,
        )
        assertFalse(inactive.isActive)
        assertFalse(inactive.isStandby)
        assertEquals("Inactive", inactive.displayText)

        val standby = DirectMultichannelClassifier.classifyDirectMultichannelStatus(
            spatializerAvailable = true,
            spatializerEnabled = true,
            immersiveSupported = true,
            channelCount = 2,
            canBeSpatialized = false,
        )
        assertFalse(standby.isActive)
        assertTrue(standby.isStandby)
        assertEquals("Standby (Stereo source)", standby.displayText)

        val active51 = DirectMultichannelClassifier.classifyDirectMultichannelStatus(
            spatializerAvailable = true,
            spatializerEnabled = true,
            immersiveSupported = true,
            channelCount = 6,
            canBeSpatialized = true,
        )
        assertTrue(active51.isActive)
        assertEquals("Active (5.1)", active51.displayText)

        val active71 = DirectMultichannelClassifier.classifyDirectMultichannelStatus(
            spatializerAvailable = true,
            spatializerEnabled = true,
            immersiveSupported = true,
            channelCount = 8,
            canBeSpatialized = true,
        )
        assertTrue(active71.isActive)
        assertEquals("Active (7.1)", active71.displayText)
    }

    @Test
    fun telemetryClampingAndLyricsDriftGuard() {
        assertEquals(195_000L, LocalTelemetryRules.clampReportPositionMs(242_000L, 195_000L))
        assertEquals(120_000L, LocalTelemetryRules.clampReportPositionMs(120_000L, 195_000L))
        assertEquals(0L, LocalTelemetryRules.clampReportPositionMs(-5_000L, 195_000L))
        assertEquals(242_000L, LocalTelemetryRules.clampReportPositionMs(242_000L, 0L))

        assertTrue(MusicPlayerController.isTimingDrifted(isLocal = true, playerDurationMs = 242_000L, ytDurationMs = 195_000L))
        assertFalse(MusicPlayerController.isTimingDrifted(isLocal = true, playerDurationMs = 198_000L, ytDurationMs = 195_000L))
        assertFalse(MusicPlayerController.isTimingDrifted(isLocal = false, playerDurationMs = 242_000L, ytDurationMs = 195_000L))
    }

    @Test
    fun musicMapperNormalizesBlankArtistIdsToNull() {
        val refs = listOf(
            ArtistRef(name = "Artist One", id = "UC_1"),
            ArtistRef(name = "Artist Two", id = "   "),
            ArtistRef(name = " ", id = "UC_empty"),
        )
        val mapped = refs.toArtistUiModels()
        assertEquals(2, mapped.size)
        assertEquals("Artist One", mapped[0].name)
        assertEquals("UC_1", mapped[0].browseId)
        assertEquals("Artist Two", mapped[1].name)
        assertNull(mapped[1].browseId)
    }

    @Test
    fun playbackRoutingPolicySeparatesStereoFromMultichannelAndBuffersLocalIo() {
        // 2-channel stereo FLAC / WAV / MP3 / AAC / YouTube streams stay bit-clean (no Spatializer)
        assertFalse(PlaybackRoutingPolicy.shouldUseSpatializer("audio/flac", 2))
        assertFalse(PlaybackRoutingPolicy.shouldUseSpatializer("audio/raw", 2))
        assertFalse(PlaybackRoutingPolicy.shouldUseSpatializer("audio/mpeg", 2))
        assertFalse(PlaybackRoutingPolicy.shouldUseSpatializer("audio/mp4a-latm", 2))
        assertFalse(PlaybackRoutingPolicy.shouldUseSpatializer("audio/opus", 2))
        assertFalse(PlaybackRoutingPolicy.shouldUseSpatializer(null, 1))

        // True multichannel & Atmos/DTS route through Samsung Spatializer / Direct Multi-Channel
        assertTrue(PlaybackRoutingPolicy.shouldUseSpatializer("audio/flac", 6))
        assertTrue(PlaybackRoutingPolicy.shouldUseSpatializer("audio/raw", 8))
        assertTrue(PlaybackRoutingPolicy.shouldUseSpatializer("audio/eac3-joc", 2))
        assertTrue(PlaybackRoutingPolicy.shouldUseSpatializer("audio/ac4", 2))
        assertTrue(PlaybackRoutingPolicy.shouldUseSpatializer("audio/vnd.dts", 6))
        assertTrue(PlaybackRoutingPolicy.shouldUseSpatializer("audio/vnd.dts.hd", 2))

        assertEquals(500_000, PlaybackRoutingPolicy.MIN_PCM_BUFFER_DURATION_US)
        assertEquals(1_000_000, PlaybackRoutingPolicy.MAX_PCM_BUFFER_DURATION_US)
        assertEquals(4, PlaybackRoutingPolicy.PCM_BUFFER_MULTIPLICATION_FACTOR)
        assertEquals(65_536, LocalFirstRoutingDataSource.LOCAL_READ_BUFFER_BYTES)
    }
}
