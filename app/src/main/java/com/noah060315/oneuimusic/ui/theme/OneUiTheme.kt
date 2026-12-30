package com.noah060315.oneuimusic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

@Immutable
data class OneUiTypographyPalette(
    val displayLarge: TextStyle,
    val headlineLarge: TextStyle,
    val headlineMedium: TextStyle,
    val titleLarge: TextStyle,
    val titleMedium: TextStyle,
    val titleSmall: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val bodySmall: TextStyle,
    val labelLarge: TextStyle,
    val labelMedium: TextStyle,
    val labelSmall: TextStyle,
)

val SamsungSansFontFamily = FontFamily(
    Font(resId = R.font.samsung_sans_thin, weight = FontWeight.Thin),
    Font(resId = R.font.samsung_sans_light, weight = FontWeight.Light),
    Font(resId = R.font.samsung_sans_regular, weight = FontWeight.Normal),
    Font(resId = R.font.samsung_sans_medium, weight = FontWeight.Medium),
    Font(resId = R.font.samsung_sans_medium, weight = FontWeight.SemiBold),
    Font(resId = R.font.samsung_sans_bold, weight = FontWeight.Bold),
)

val OneUiTypography = OneUiTypographyPalette(
    displayLarge = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = SamsungSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

val LocalOneUiColors = staticCompositionLocalOf { DarkOneUiColors }
val LocalOneUiTypography = staticCompositionLocalOf { OneUiTypography }
val LocalOneUiContentColor = staticCompositionLocalOf { OneUiTokens.DarkOnSurfaceHighest }
val LocalOneUiTextStyle = staticCompositionLocalOf { OneUiTypography.bodyMedium }

object OneUiTheme {
    val colors: OneUiColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalOneUiColors.current

    val typography: OneUiTypographyPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalOneUiTypography.current
}

@Composable
fun OneUiMusicTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val oneUiColors = if (isDark) DarkOneUiColors else LightOneUiColors

    CompositionLocalProvider(
        LocalOneUiColors provides oneUiColors,
        LocalOneUiTypography provides OneUiTypography,
        LocalOneUiContentColor provides oneUiColors.onSurfaceHighest,
        LocalOneUiTextStyle provides OneUiTypography.bodyMedium,
        content = content,
    )
}
