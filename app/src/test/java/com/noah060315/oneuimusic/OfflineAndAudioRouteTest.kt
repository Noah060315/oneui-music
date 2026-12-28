package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.data.LocalAudioFormatMapper
import com.noah060315.oneuimusic.player.AudioRouteClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAndAudioRouteTest {

    @Test
    fun detectsGalaxyBudsAndBuildsSamsungPathSummary() {
        assertTrue(AudioRouteClassifier.isGalaxyBudsName("Galaxy Buds3 Pro"))
        assertTrue(AudioRouteClassifier.isGalaxyBudsName("SM-R630"))
        assertFalse(AudioRouteClassifier.isGalaxyBudsName("Phone speaker"))
        assertFalse(AudioRouteClassifier.isGalaxyBudsName(null))

        val route = AudioRouteClassifier.classify(
            deviceLabel = "Galaxy Buds3 Pro",
            isBluetooth = true,
            isGalaxyBuds = true,
            isSpatialActive = true,
            isDirectMultichannel = true,
            isAtmosCapable = true,
            isSamsungDevice = true,
        )
        assertEquals("Dolby Atmos • Galaxy Buds", route.activePathBadge)
        assertTrue(route.decoderSummary.contains("System decoder"))
        assertTrue(route.decoderSummary.contains("Samsung audio path"))
        assertTrue(route.decoderSummary.contains("Direct multichannel • Atmos"))

        assertEquals(
            "Dolby Atmos • Galaxy Buds • FLAC",
            AudioRouteClassifier.combineFormatBadge("FLAC", route),
        )
        assertEquals(
            "Dolby Atmos • Galaxy Buds",
            AudioRouteClassifier.combineFormatBadge("Dolby Atmos", route),
        )
    }

    @Test
    fun mapsLocalAudioMimeTypesAndExtensions() {
        assertEquals("Dolby Atmos", LocalAudioFormatMapper.qualityLabelForMimeType("audio/eac3-joc"))
        assertEquals("FLAC", LocalAudioFormatMapper.qualityLabelForMimeType("audio/flac"))
        assertEquals("ALAC", LocalAudioFormatMapper.qualityLabelForMimeType(null, "track.alac"))
        assertEquals("AAC", LocalAudioFormatMapper.qualityLabelForMimeType("audio/mp4"))
        assertEquals("Opus", LocalAudioFormatMapper.qualityLabelForMimeType("audio/opus"))
        assertEquals("MP3", LocalAudioFormatMapper.qualityLabelForMimeType("audio/mpeg"))
        assertEquals("WAV", LocalAudioFormatMapper.qualityLabelForMimeType("audio/x-wav"))
        assertEquals("Device Audio", LocalAudioFormatMapper.qualityLabelForMimeType(null, null))

        assertTrue(LocalAudioFormatMapper.isAtmosMimeType("audio/eac3-joc"))
        assertTrue(LocalAudioFormatMapper.isAtmosMimeType("audio/ac-4"))
        assertFalse(LocalAudioFormatMapper.isAtmosMimeType("audio/flac"))
    }
}
