package com.noah060315.oneuimusic.widget

import android.content.Context
import android.content.res.Configuration
import kotlin.math.roundToInt

enum class WidgetBgColor {
    WHITE,
    BLACK,
}

data class WidgetConfig(
    val bgColor: WidgetBgColor = WidgetBgColor.BLACK,
    val alphaPercent: Int = 100,
    val matchDarkMode: Boolean = true,
    val blurBackground: Boolean = true,
    val blendWallpaper: Boolean = false,
)

/**
 * Pure JVM-testable helper resolving whether the widget should render its dark palette.
 */
fun resolveWidgetDarkMode(config: WidgetConfig, systemIsDark: Boolean): Boolean =
    if (config.matchDarkMode) systemIsDark else config.bgColor == WidgetBgColor.BLACK

/**
 * Pure JVM-testable helper computing the ARGB scrim overlay applied on top of a blurred cover
 * (or standalone solid/frosted card when blur is disabled or no track art is loaded).
 */
fun resolveWidgetScrimArgb(
    isDark: Boolean,
    alphaPercent: Int,
    hasBlurredCover: Boolean,
): Int {
    val fraction = alphaPercent.coerceIn(0, 100) / 100f
    val maxAlpha = if (hasBlurredCover) {
        if (isDark) 0.68f else 0.72f
    } else {
        if (isDark) 0.90f else 0.92f
    }
    val alpha = (fraction * maxAlpha * 255f).roundToInt().coerceIn(0, 255)
    val rgb = if (isDark) 0x00121216 else 0x00F6F6FA
    return (alpha shl 24) or rgb
}

object WidgetPrefs {
    private const val PREFS_NAME = "oneui_music_widgets"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(context: Context, appWidgetId: Int): WidgetConfig {
        val sp = prefs(context)
        val colorName = sp.getString("bg_$appWidgetId", WidgetBgColor.BLACK.name)
        val bgColor = runCatching { WidgetBgColor.valueOf(colorName ?: WidgetBgColor.BLACK.name) }
            .getOrDefault(WidgetBgColor.BLACK)
        val alphaPercent = sp.getInt("alpha_$appWidgetId", 100).coerceIn(0, 100)
        val matchDark = sp.getBoolean("match_dark_$appWidgetId", true)
        val blurBg = sp.getBoolean("blur_bg_$appWidgetId", true)
        val blendWp = sp.getBoolean("blend_wp_$appWidgetId", false)
        return WidgetConfig(
            bgColor = bgColor,
            alphaPercent = alphaPercent,
            matchDarkMode = matchDark,
            blurBackground = blurBg,
            blendWallpaper = blendWp,
        )
    }

    fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        prefs(context).edit()
            .putString("bg_$appWidgetId", config.bgColor.name)
            .putInt("alpha_$appWidgetId", config.alphaPercent.coerceIn(0, 100))
            .putBoolean("match_dark_$appWidgetId", config.matchDarkMode)
            .putBoolean("blur_bg_$appWidgetId", config.blurBackground)
            .putBoolean("blend_wp_$appWidgetId", config.blendWallpaper)
            .apply()
    }

    fun deleteConfig(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove("bg_$appWidgetId")
            .remove("alpha_$appWidgetId")
            .remove("match_dark_$appWidgetId")
            .remove("blur_bg_$appWidgetId")
            .remove("blend_wp_$appWidgetId")
            .apply()
    }

    fun isSystemDarkMode(context: Context): Boolean {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }
}
