package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.ui.components.FrostedTexturePreset
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.components.SamsungBlurMode
import com.noah060315.oneuimusic.ui.components.SamsungBlurPreset
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SamsungBlurConfigTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun defaultsMatchVersion2BalancedBlurConfig() {
        val defaults = SamsungBlurConfig()
        assertEquals(SamsungBlurMode.CANVAS, defaults.mode)
        assertEquals(180, defaults.blurRadius)
        assertEquals(SamsungBlurPreset.HIGH_DARK, defaults.preset)
        assertFalse(defaults.useCustomCurve)
        assertEquals(0.85f, defaults.frostedGrain, 0.0001f)
        assertEquals(0.45f, defaults.glassGlint, 0.0001f)
        assertEquals(0.50f, defaults.fluidBlend, 0.0001f)
        assertEquals(FrostedTexturePreset.EFFICIENT, defaults.frostedTexturePreset)
        assertEquals(0.65f, defaults.crystalGrainShadow, 0.0001f)
        assertEquals(1.0f, defaults.frostedGrainSize, 0.0001f)
    }

    @Test
    fun serializationRoundTripPreservesAllFields() {
        val custom = SamsungBlurConfig(
            mode = SamsungBlurMode.PRESET,
            blurRadius = 260,
            preset = SamsungBlurPreset.LOW_LIGHT,
            useCustomCurve = true,
            curveSaturation = 0.72f,
            curveLevel = -22f,
            curveMinY = 18f,
            curveMaxY = 190f,
            tintAlpha = 0.35f,
            coverArtAlpha = 0.62f,
            fluidIntensity = 0.94f,
            fluidReach = 0.78f,
            fluidSpeed = 1.6f,
            fluidBlend = 0.28f,
            topScrimAlpha = 0.55f,
            bottomScrimAlpha = 0.25f,
            frostedGrain = 1.35f,
            glassGlint = 0.80f,
            frostedTexturePreset = FrostedTexturePreset.HIGH,
            crystalGrainShadow = 1.25f,
            frostedGrainSize = 2.45f,
        )

        val encoded = json.encodeToString(custom)
        val decoded = json.decodeFromString<SamsungBlurConfig>(encoded)
        assertEquals(custom, decoded)
    }

    @Test
    fun frostedTexturePresetRoundTripsEveryTier() {
        FrostedTexturePreset.entries.forEach { tier ->
            val cfg = SamsungBlurConfig(frostedTexturePreset = tier)
            val decoded = json.decodeFromString<SamsungBlurConfig>(json.encodeToString(cfg))
            assertEquals(tier, decoded.frostedTexturePreset)
        }
    }

    @Test
    fun unknownKeysAndPartialJsonFallBackToDefaults() {
        val partial = """{"mode":"WINDOW","blurRadius":120,"grainScale":1.25,"grainRelief":0.95,"frostFullScreen":true,"unknownFutureKey":true}"""
        val decoded = json.decodeFromString<SamsungBlurConfig>(partial)
        assertEquals(SamsungBlurMode.WINDOW, decoded.mode)
        assertEquals(120, decoded.blurRadius)
        assertEquals(SamsungBlurPreset.HIGH_DARK, decoded.preset)
        assertEquals(0.85f, decoded.frostedGrain, 0.0001f)
        assertEquals(0.45f, decoded.glassGlint, 0.0001f)
        assertEquals(0.50f, decoded.fluidBlend, 0.0001f)
        assertEquals(FrostedTexturePreset.EFFICIENT, decoded.frostedTexturePreset)
        assertEquals(0.65f, decoded.crystalGrainShadow, 0.0001f)
        assertEquals(1.0f, decoded.frostedGrainSize, 0.0001f)
    }
}
