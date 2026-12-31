package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.ui.components.extractThreeCoverColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverColorExtractorTest {

    @Test
    fun extractsCrimsonAccentFromRedBlackWhiteCover() {
        val pixels = IntArray(100) { idx ->
            when {
                idx < 50 -> 0xFF050505.toInt() // black frame
                idx < 85 -> 0xFF9F1D28.toInt() // crimson band
                else -> 0xFFEAEAEA.toInt() // white text/photo
            }
        }
        val palette = extractThreeCoverColors(pixels, "Thank You")
        assertTrue(palette.primary.red > palette.primary.green)
        assertTrue(palette.primary.red > palette.primary.blue)
        assertEquals(1f, palette.primary.alpha, 0.001f)
        assertEquals(1f, palette.secondary.alpha, 0.001f)
        assertEquals(1f, palette.highlight.alpha, 0.001f)
    }

    @Test
    fun extractsDistinctColorsFromTealAndAmberCover() {
        val pixels = IntArray(100) { idx ->
            if (idx < 55) 0xFF28A4B8.toInt() else 0xFFE08C52.toInt()
        }
        val palette = extractThreeCoverColors(pixels, "Split Cover")
        // Primary should be cool teal/blue-dominant, secondary warm amber/red-dominant
        assertTrue(palette.primary.blue > palette.primary.red)
        assertTrue(palette.secondary.red > palette.secondary.blue)
    }

    @Test
    fun handlesMonochromeAndEmptyCoversGracefully() {
        val grayscale = IntArray(64) { idx ->
            val v = if (idx < 32) 0x44 else 0xCC
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val monoPalette = extractThreeCoverColors(grayscale, "Mono Album")
        assertEquals(1f, monoPalette.primary.alpha, 0.001f)
        assertTrue(monoPalette.highlight.red > monoPalette.primary.red)

        val emptyPalette = extractThreeCoverColors(IntArray(0), "Empty Seed")
        assertEquals(1f, emptyPalette.primary.alpha, 0.001f)
        assertEquals(1f, emptyPalette.secondary.alpha, 0.001f)
        assertEquals(1f, emptyPalette.highlight.alpha, 0.001f)
    }

    @Test
    fun extractsVibrantGoldFromDarkAccentedCover() {
        val pixels = IntArray(200) { idx ->
            if (idx < 176) 0xFF040405.toInt() else 0xFFD4A24E.toInt() // mostly black + warm gold spikes
        }
        val palette = extractThreeCoverColors(pixels, "All The Stars")
        assertTrue(palette.primary.red > palette.primary.blue)
        assertTrue(palette.primary.red >= 0.62f)
        val maxChannel = maxOf(palette.primary.red, palette.primary.green, palette.primary.blue)
        val minChannel = minOf(palette.primary.red, palette.primary.green, palette.primary.blue)
        val saturation = (maxChannel - minChannel) / maxChannel
        assertTrue("Expected vibrant saturation, got $saturation", saturation >= 0.58f)
    }

    @Test
    fun ignoresTinyStrayBlueOnRedAndYellowCover() {
        val pixels = IntArray(200) { idx ->
            when {
                idx < 105 -> 0xFFD9382E.toInt() // red (52.5%)
                idx < 194 -> 0xFFF2C94C.toInt() // yellow (44.5%)
                else -> 0xFF1F6FEB.toInt() // tiny stray blue logo/sliver (3%)
            }
        }
        val palette = extractThreeCoverColors(pixels, "Red Yellow Cover")
        // Neither primary, secondary, nor derived highlight should be blue-dominant
        assertTrue("Primary should not be blue", palette.primary.red > palette.primary.blue)
        assertTrue("Secondary should not be blue", palette.secondary.red > palette.secondary.blue)
        assertTrue("Highlight should not be blue", palette.highlight.red > palette.highlight.blue)
    }
}
