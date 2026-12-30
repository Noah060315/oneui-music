package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.player.AudioEffectsConfig
import com.noah060315.oneuimusic.player.DolbyAtmosPreset
import com.noah060315.oneuimusic.player.QueueManager
import com.noah060315.oneuimusic.player.computePresetBandGainsMillibels
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEffectsAndAutoplayTest {

    private val fiveBandFreqsMilliHz = intArrayOf(60_000, 230_000, 910_000, 3_600_000, 14_000_000)

    @Test
    fun computesExpectedEqCurvesAndRespectsHardwareClamp() {
        for (preset in DolbyAtmosPreset.entries) {
            val gains = computePresetBandGainsMillibels(preset, fiveBandFreqsMilliHz, -1500, 1500)
            assertEquals(fiveBandFreqsMilliHz.size, gains.size)
            gains.forEach { gain ->
                assertTrue("Gain out of bounds for $preset: $gain", gain in -1500..1500)
            }
        }

        val voiceGains = computePresetBandGainsMillibels(DolbyAtmosPreset.VOICE, fiveBandFreqsMilliHz, -1500, 1500)
        assertTrue("Voice preset should cut sub-bass", voiceGains[0] < 0)
        assertTrue("Voice preset should boost vocal clarity band", voiceGains[3] > 0)

        val movieGains = computePresetBandGainsMillibels(DolbyAtmosPreset.MOVIE, fiveBandFreqsMilliHz, -1500, 1500)
        assertTrue("Movie preset should boost bass stronger than Voice", movieGains[0] > voiceGains[0])

        val tightClamp = computePresetBandGainsMillibels(DolbyAtmosPreset.MOVIE, fiveBandFreqsMilliHz, -100, 100)
        tightClamp.forEach { gain -> assertTrue(gain in -100..100) }
        assertEquals(0, computePresetBandGainsMillibels(DolbyAtmosPreset.AUTO, IntArray(0), -1500, 1500).size)
    }

    @Test
    fun audioEffectsConfigRoundTripsJson() {
        val original = AudioEffectsConfig(
            dolbyAtmosEnabled = true,
            dolbyPreset = DolbyAtmosPreset.MOVIE,
            spatial360Enabled = true,
        )
        val encoded = Json.encodeToString(original)
        val decoded = Json.decodeFromString<AudioEffectsConfig>(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun shouldExtendDynamicQueueRespectsFlagsThresholdAndCap() {
        assertTrue(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = true, isLocalTrack = false, queueSize = 1, currentIndex = 0))
        assertTrue(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = true, isLocalTrack = false, queueSize = 10, currentIndex = 7))
        assertFalse(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = true, isLocalTrack = false, queueSize = 10, currentIndex = 2))
        assertTrue(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = true, isLocalTrack = false, queueSize = 10, currentIndex = 2, force = true))
        assertFalse(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = false, isLocalTrack = false, queueSize = 1, currentIndex = 0))
        assertFalse(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = true, isLocalTrack = true, queueSize = 1, currentIndex = 0))
        assertFalse(QueueManager.shouldExtendDynamicQueue(autoplayEnabled = true, isLocalTrack = false, queueSize = 200, currentIndex = 199))
    }

    @Test
    fun mergeUniqueAutoplayTracksFiltersExistingDislikedAndBlankIds() {
        val merged = QueueManager.mergeUniqueAutoplayTracks(
            existingIds = setOf("a", "b"),
            dislikedIds = setOf("bad"),
            candidateIds = listOf("", "a", "c", "bad", "c", "d", "b"),
        )
        assertEquals(listOf("c", "d"), merged)
    }
}
