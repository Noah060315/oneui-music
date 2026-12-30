package com.noah060315.oneuimusic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.noah060315.oneuimusic.ui.theme.DarkOneUiColors
import com.noah060315.oneuimusic.ui.theme.LightOneUiColors
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTypography
import com.noah060315.oneuimusic.ui.theme.SamsungSansFontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneUiTokensTest {

    @Test
    fun darkPaletteMatchesExtractedSeslTokens() {
        assertTrue(DarkOneUiColors.isDark)
        assertEquals(Color(0xFF010102), DarkOneUiColors.background)
        assertEquals(Color(0xFF17171A), DarkOneUiColors.surface)
        assertEquals(Color(0xFF2D2D30), DarkOneUiColors.surfacePill)
        assertEquals(Color(0xFF387AFF), DarkOneUiColors.primary)
        assertEquals(Color(0xFFFCFCFF), DarkOneUiColors.onSurfaceHighest)
        assertEquals(Color(0xFFA3A3A7), DarkOneUiColors.onSurfaceLowest)
    }

    @Test
    fun lightPaletteMatchesExtractedSeslTokens() {
        assertFalse(LightOneUiColors.isDark)
        assertEquals(Color(0xFFF3F3F5), LightOneUiColors.background)
        assertEquals(Color(0xFFFCFCFF), LightOneUiColors.surface)
        assertEquals(Color(0xFFE4E4E7), LightOneUiColors.surfacePill)
    }

    @Test
    fun shapesAndRecoilPhysicsMatchSeslSpecs() {
        assertEquals(26.dp, OneUiShapes.SectionCardCorner)
        assertEquals(26.dp, OneUiShapes.DialogCorner)
        assertEquals(26.dp, OneUiShapes.MiniPlayerCorner)
        assertEquals(26.dp, OneUiShapes.BannerCorner)
        assertEquals(34.dp, OneUiShapes.FloatingNavCorner)
        assertEquals(100, OneUiMotion.RecoilPressDurationMs)
        assertEquals(350, OneUiMotion.RecoilReleaseDurationMs)
        assertEquals(300, OneUiMotion.StandardTransitionDurationMs)
        assertEquals(0.96f, OneUiMotion.RecoilButtonScale, 0.0001f)
        assertEquals(0.98f, OneUiMotion.RecoilCardScale, 0.0001f)
        assertEquals(0.99f, OneUiMotion.RecoilListScale, 0.0001f)
    }

    @Test
    fun typographyUsesSamsungSansFontFamily() {
        val styles = listOf(
            OneUiTypography.displayLarge,
            OneUiTypography.headlineLarge,
            OneUiTypography.headlineMedium,
            OneUiTypography.titleLarge,
            OneUiTypography.titleMedium,
            OneUiTypography.titleSmall,
            OneUiTypography.bodyLarge,
            OneUiTypography.bodyMedium,
            OneUiTypography.bodySmall,
            OneUiTypography.labelLarge,
            OneUiTypography.labelMedium,
            OneUiTypography.labelSmall,
        )
        assertTrue(styles.all { it.fontFamily == SamsungSansFontFamily })
    }
}
