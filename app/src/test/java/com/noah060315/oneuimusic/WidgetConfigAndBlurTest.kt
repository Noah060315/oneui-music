package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.widget.WidgetBgColor
import com.noah060315.oneuimusic.widget.WidgetConfig
import com.noah060315.oneuimusic.widget.boxBlurArgbPixels
import com.noah060315.oneuimusic.widget.resolveWidgetDarkMode
import com.noah060315.oneuimusic.widget.resolveWidgetScrimArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigAndBlurTest {

    @Test
    fun resolveWidgetDarkModeFollowsSystemOnlyWhenMatchEnabled() {
        val matchOn = WidgetConfig(bgColor = WidgetBgColor.WHITE, matchDarkMode = true)
        assertTrue(resolveWidgetDarkMode(matchOn, systemIsDark = true))
        assertFalse(resolveWidgetDarkMode(matchOn, systemIsDark = false))

        val forcedWhite = WidgetConfig(bgColor = WidgetBgColor.WHITE, matchDarkMode = false)
        assertFalse(resolveWidgetDarkMode(forcedWhite, systemIsDark = true))
        assertFalse(resolveWidgetDarkMode(forcedWhite, systemIsDark = false))

        val forcedBlack = WidgetConfig(bgColor = WidgetBgColor.BLACK, matchDarkMode = false)
        assertTrue(resolveWidgetDarkMode(forcedBlack, systemIsDark = false))
    }

    @Test
    fun resolveWidgetScrimArgbScalesOpacityMonotonically() {
        val zero = (resolveWidgetScrimArgb(isDark = true, alphaPercent = 0, hasBlurredCover = true) ushr 24) and 0xFF
        val mid = (resolveWidgetScrimArgb(isDark = true, alphaPercent = 50, hasBlurredCover = true) ushr 24) and 0xFF
        val full = (resolveWidgetScrimArgb(isDark = true, alphaPercent = 100, hasBlurredCover = true) ushr 24) and 0xFF
        val solidFull = (resolveWidgetScrimArgb(isDark = true, alphaPercent = 100, hasBlurredCover = false) ushr 24) and 0xFF

        assertEquals(0, zero)
        assertTrue(mid in 1 until full)
        assertTrue(solidFull > full)
    }

    @Test
    fun boxBlurPreservesUniformImageAndSmoothsImpulse() {
        val w = 9
        val h = 9
        val uniform = IntArray(w * h) { 0xFF4080C0.toInt() }
        val blurredUniform = boxBlurArgbPixels(uniform, w, h, radius = 2)
        // Tolerate at most ±1 rounding drift across integer division passes
        for (px in blurredUniform) {
            assertTrue(kotlin.math.abs(((px ushr 24) and 0xFF) - 0xFF) <= 2)
            assertTrue(kotlin.math.abs(((px ushr 16) and 0xFF) - 0x40) <= 2)
            assertTrue(kotlin.math.abs(((px ushr 8) and 0xFF) - 0x80) <= 2)
            assertTrue(kotlin.math.abs((px and 0xFF) - 0xC0) <= 2)
        }

        val impulse = IntArray(w * h) { 0xFF000000.toInt() }
        impulse[4 * w + 4] = 0xFFFFFFFF.toInt()
        val blurredImpulse = boxBlurArgbPixels(impulse, w, h, radius = 2)
        val centerR = (blurredImpulse[4 * w + 4] ushr 16) and 0xFF
        val neighborR = (blurredImpulse[4 * w + 5] ushr 16) and 0xFF
        assertTrue("Impulse center should attenuate significantly", centerR in 1..120)
        assertTrue("Neighbor should receive diffused energy", neighborR > 0)
        assertEquals(impulse.size, blurredImpulse.size)
    }
}
