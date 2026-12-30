package com.noah060315.oneuimusic.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Exact One UI 8/9 color, shape, spacing, and motion tokens extracted from
 * `sesl-androidx` (`appcompat/res/values/colors.xml`, `dimens.xml`, `SeslAnimationUtils.java`,
 * `animator/sesl_recoil_*.xml`) and `oneui-design` (`values-night/colors.xml`, `dimens.xml`).
 */
@Immutable
data class OneUiColorPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceBright: Color,
    val surfacePill: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val floatingGlassFill: Color,
    val floatingNavFill: Color,
    val floatingNavActivePill: Color,
    val floatingBorderTop: Color,
    val floatingBorderBottom: Color,
    val onSurfaceHighest: Color,
    val onSurfaceHigh: Color,
    val onSurface: Color,
    val onSurfaceLow: Color,
    val onSurfaceLowest: Color,
    val muted: Color,
    val divider: Color,
    val outlineLow: Color,
    val primary: Color,
    val primaryHigh: Color,
    val accentIndigo: Color,
    val functionalRed: Color,
    val toneOnTone: Color,
    val pressedOverlay: Color,
    val artRimStroke: Color,
)

object OneUiTokens {
    // Dark mode palette (default — matches Samsung Music reference screenshot)
    val DarkBackground = Color(0xFF010102) // basic_token_gray_100 / sesl_round_and_bgcolor_dark
    val DarkSurface = Color(0xFF17171A) // basic_token_gray_95 / sesl_background_color_dark
    val DarkSurfaceBright = Color(0xFF252528) // basic_token_gray_90
    val DarkSurfacePill = Color(0xFF2D2D30) // sesl_gray_D4 (active mood chip & pill play buttons)
    val DarkSurfaceContainer = Color(0xFF3A3A3D) // basic_token_gray_80
    val DarkSurfaceContainerHigh = Color(0xFF4D4D52) // basic_token_gray_70
    val DarkFloatingGlassFill = Color(0xDF1E1E23) // translucent mini-player glass surface
    val DarkFloatingNavFill = Color(0xEB222226) // translucent floating nav capsule surface
    val DarkFloatingNavActivePill = Color(0xFF3E3E44) // active capsule pill indicator
    val DarkFloatingBorderTop = Color(0x38DDDDDD) // oui_des_floating_action_bar_border_stroke_color
    val DarkFloatingBorderBottom = Color(0x14DDDDDD)
    val DarkOnSurfaceHighest = Color(0xFFFCFCFF) // basic_token_gray_01
    val DarkOnSurfaceHigh = Color(0xFFE9E9EC) // basic_token_gray_10
    val DarkOnSurface = Color(0xFFCCCCCE) // basic_token_gray_20
    val DarkOnSurfaceLow = Color(0xFFB7B7BB) // basic_token_gray_30
    val DarkOnSurfaceLowest = Color(0xFFA3A3A7) // basic_token_gray_40
    val DarkMuted = Color(0xFF848487) // basic_token_gray_50
    val DarkDivider = Color(0xFF2C2C30)
    val DarkOutlineLow = Color(0xFF3A3A3D) // basic_token_sys_outline_low_dark
    val Primary = Color(0xFF387AFF) // basic_token_primary_50
    val PrimaryHigh = Color(0xFF598FFF) // basic_token_primary_40
    val ActivePlayingBlue = Color(0xFF3E7BFA) // active playing pill & card highlight
    val AccentIndigo = Color(0xFF7B61FF)
    val FunctionalRed = Color(0xFFF56962) // basic_token_red_30
    val DarkToneOnTone = Color(0x1AFCFCFF) // basic_token_sys_tone_on_tone_dark
    val DarkPressedOverlay = Color(0x29FFFFFF) // basic_token_state_pressed_on_color_dark
    val DarkArtRimStroke = Color(0x1AFFFFFF)

    // Light mode palette (extracted from sesl-androidx light tokens)
    val LightBackground = Color(0xFFF3F3F5) // basic_token_gray_05
    val LightSurface = Color(0xFFFCFCFF) // basic_token_gray_01
    val LightSurfaceBright = Color(0xFFEEEEF0) // sesl_gray_L4
    val LightSurfacePill = Color(0xFFE4E4E7) // basic_token_gray_15
    val LightSurfaceContainer = Color(0xFFDEDEE1) // sesl_gray_L7
    val LightSurfaceContainerHigh = Color(0xFFC9C9CC) // sesl_gray_L8
    val LightFloatingGlassFill = Color(0xE8F7F7FA)
    val LightFloatingNavFill = Color(0xF0F2F2F5)
    val LightFloatingNavActivePill = Color(0xFFDADADF)
    val LightFloatingBorderTop = Color(0x55FFFFFF)
    val LightFloatingBorderBottom = Color(0x22000000)
    val LightOnSurfaceHighest = Color(0xFF010102)
    val LightOnSurfaceHigh = Color(0xFF252528)
    val LightOnSurface = Color(0xFF3A3A3D)
    val LightOnSurfaceLow = Color(0xFF4D4D52)
    val LightOnSurfaceLowest = Color(0xFF636368)
    val LightMuted = Color(0xFF848487)
    val LightDivider = Color(0xFFE4E4E7)
    val LightOutlineLow = Color(0xFFD6D6DA)
    val LightToneOnTone = Color(0x0D17171A)
    val LightPressedOverlay = Color(0x1A000000)
    val LightArtRimStroke = Color(0x14000000)
}

val DarkOneUiColors = OneUiColorPalette(
    isDark = true,
    background = OneUiTokens.DarkBackground,
    surface = OneUiTokens.DarkSurface,
    surfaceBright = OneUiTokens.DarkSurfaceBright,
    surfacePill = OneUiTokens.DarkSurfacePill,
    surfaceContainer = OneUiTokens.DarkSurfaceContainer,
    surfaceContainerHigh = OneUiTokens.DarkSurfaceContainerHigh,
    floatingGlassFill = OneUiTokens.DarkFloatingGlassFill,
    floatingNavFill = OneUiTokens.DarkFloatingNavFill,
    floatingNavActivePill = OneUiTokens.DarkFloatingNavActivePill,
    floatingBorderTop = OneUiTokens.DarkFloatingBorderTop,
    floatingBorderBottom = OneUiTokens.DarkFloatingBorderBottom,
    onSurfaceHighest = OneUiTokens.DarkOnSurfaceHighest,
    onSurfaceHigh = OneUiTokens.DarkOnSurfaceHigh,
    onSurface = OneUiTokens.DarkOnSurface,
    onSurfaceLow = OneUiTokens.DarkOnSurfaceLow,
    onSurfaceLowest = OneUiTokens.DarkOnSurfaceLowest,
    muted = OneUiTokens.DarkMuted,
    divider = OneUiTokens.DarkDivider,
    outlineLow = OneUiTokens.DarkOutlineLow,
    primary = OneUiTokens.Primary,
    primaryHigh = OneUiTokens.PrimaryHigh,
    accentIndigo = OneUiTokens.AccentIndigo,
    functionalRed = OneUiTokens.FunctionalRed,
    toneOnTone = OneUiTokens.DarkToneOnTone,
    pressedOverlay = OneUiTokens.DarkPressedOverlay,
    artRimStroke = OneUiTokens.DarkArtRimStroke,
)

val LightOneUiColors = OneUiColorPalette(
    isDark = false,
    background = OneUiTokens.LightBackground,
    surface = OneUiTokens.LightSurface,
    surfaceBright = OneUiTokens.LightSurfaceBright,
    surfacePill = OneUiTokens.LightSurfacePill,
    surfaceContainer = OneUiTokens.LightSurfaceContainer,
    surfaceContainerHigh = OneUiTokens.LightSurfaceContainerHigh,
    floatingGlassFill = OneUiTokens.LightFloatingGlassFill,
    floatingNavFill = OneUiTokens.LightFloatingNavFill,
    floatingNavActivePill = OneUiTokens.LightFloatingNavActivePill,
    floatingBorderTop = OneUiTokens.LightFloatingBorderTop,
    floatingBorderBottom = OneUiTokens.LightFloatingBorderBottom,
    onSurfaceHighest = OneUiTokens.LightOnSurfaceHighest,
    onSurfaceHigh = OneUiTokens.LightOnSurfaceHigh,
    onSurface = OneUiTokens.LightOnSurface,
    onSurfaceLow = OneUiTokens.LightOnSurfaceLow,
    onSurfaceLowest = OneUiTokens.LightOnSurfaceLowest,
    muted = OneUiTokens.LightMuted,
    divider = OneUiTokens.LightDivider,
    outlineLow = OneUiTokens.LightOutlineLow,
    primary = OneUiTokens.Primary,
    primaryHigh = OneUiTokens.PrimaryHigh,
    accentIndigo = OneUiTokens.AccentIndigo,
    functionalRed = OneUiTokens.FunctionalRed,
    toneOnTone = OneUiTokens.LightToneOnTone,
    pressedOverlay = OneUiTokens.LightPressedOverlay,
    artRimStroke = OneUiTokens.LightArtRimStroke,
)

object OneUiShapes {
    val SectionCardCorner = 26.dp // sesl_rounded_corner_radius
    val DialogCorner = 26.dp // sesl_dialog_background_corner_radius
    val BannerCorner = 26.dp
    val MiniPlayerCorner = 26.dp
    val FloatingNavCorner = 34.dp
    val AlbumCardCorner = 18.dp
    val RowThumbCorner = 14.dp
    val MiniThumbCorner = 12.dp
    val PillCornerPercent = 50

    val SectionCard = RoundedCornerShape(SectionCardCorner)
    val Dialog = RoundedCornerShape(DialogCorner)
    val Banner = RoundedCornerShape(BannerCorner)
    val MiniPlayer = RoundedCornerShape(MiniPlayerCorner)
    val FloatingNav = RoundedCornerShape(FloatingNavCorner)
    val AlbumCard = RoundedCornerShape(AlbumCardCorner)
    val RowThumb = RoundedCornerShape(RowThumbCorner)
    val MiniThumb = RoundedCornerShape(MiniThumbCorner)
    val Pill = RoundedCornerShape(PillCornerPercent)
}

object OneUiSpacing {
    val ScreenHorizontal = 20.dp
    val CardPadding = 16.dp
    val MiniPlayerHorizontal = 14.dp
    val MiniPlayerGapAboveNav = 10.dp
    val FloatingNavWidth = 276.dp
    val FloatingNavHeight = 66.dp
    val BottomListClearance = 188.dp
}

/**
 * Exact cubic bezier curves and recoil physics from `SeslAnimationUtils.java`
 * and `sesl_recoil_*.xml`.
 */
object OneUiMotion {
    val SineInOut33: Easing = CubicBezierEasing(0.33f, 0.0f, 0.67f, 1.0f)
    val SineInOut60: Easing = CubicBezierEasing(0.33f, 0.0f, 0.4f, 1.0f)
    val SineInOut70: Easing = CubicBezierEasing(0.33f, 0.0f, 0.3f, 1.0f)
    val SineInOut80: Easing = CubicBezierEasing(0.33f, 0.0f, 0.2f, 1.0f)
    val SineInOut90: Easing = CubicBezierEasing(0.33f, 0.0f, 0.1f, 1.0f)
    val SineOut80: Easing = CubicBezierEasing(0.17f, 0.17f, 0.2f, 1.0f)
    val RecoilReleaseEasing: Easing = CubicBezierEasing(0.22f, 0.25f, 0.0f, 1.0f)
    val StandardEasing: Easing = CubicBezierEasing(0.22f, 0.25f, 0.00f, 1.00f)
    val AlphaEasing: Easing = LinearEasing

    const val StandardTransitionDurationMs: Int = 300
    const val RecoilPressDurationMs: Int = 100
    const val RecoilReleaseDurationMs: Int = 350
    const val RecoilButtonScale: Float = 0.96f
    const val RecoilCardScale: Float = 0.98f
    const val RecoilListScale: Float = 0.99f
}
