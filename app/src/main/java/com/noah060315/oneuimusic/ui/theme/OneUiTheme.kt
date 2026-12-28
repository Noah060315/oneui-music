package com.noah060315.oneuimusic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

val LocalOneUiColors = staticCompositionLocalOf { DarkOneUiColors }

object OneUiTheme {
    val colors: OneUiColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalOneUiColors.current
}

val OneUiTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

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
    val materialScheme = if (isDark) {
        darkColorScheme(
            primary = oneUiColors.primary,
            onPrimary = OneUiTokens.DarkOnSurfaceHighest,
            background = oneUiColors.background,
            onBackground = oneUiColors.onSurfaceHighest,
            surface = oneUiColors.surface,
            onSurface = oneUiColors.onSurfaceHighest,
            surfaceVariant = oneUiColors.surfaceBright,
            onSurfaceVariant = oneUiColors.onSurfaceLowest,
            outline = oneUiColors.outlineLow,
            error = oneUiColors.functionalRed,
        )
    } else {
        lightColorScheme(
            primary = oneUiColors.primary,
            onPrimary = OneUiTokens.DarkOnSurfaceHighest,
            background = oneUiColors.background,
            onBackground = oneUiColors.onSurfaceHighest,
            surface = oneUiColors.surface,
            onSurface = oneUiColors.onSurfaceHighest,
            surfaceVariant = oneUiColors.surfaceBright,
            onSurfaceVariant = oneUiColors.onSurfaceLowest,
            outline = oneUiColors.outlineLow,
            error = oneUiColors.functionalRed,
        )
    }

    CompositionLocalProvider(LocalOneUiColors provides oneUiColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = OneUiTypography,
            content = content,
        )
    }
}
