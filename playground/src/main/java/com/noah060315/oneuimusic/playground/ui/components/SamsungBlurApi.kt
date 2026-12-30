package com.noah060315.oneuimusic.playground.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.Immutable
import java.lang.reflect.Constructor
import java.lang.reflect.Method

enum class SamsungBlurMode(val rawMode: Int, val label: String) {
    CANVAS(rawMode = 2, label = "Canvas"),
    PRESET(rawMode = 2, label = "Preset"),
    WINDOW(rawMode = 0, label = "Window"),
}

enum class SamsungBlurPreset(val code: Int, val label: String) {
    LOW_DARK(code = 120, label = "Low D"),
    MED_DARK(code = 125, label = "Med D"),
    HIGH_DARK(code = 130, label = "High D"),
    LOW_LIGHT(code = 105, label = "Low L"),
    MED_LIGHT(code = 110, label = "Med L"),
    HIGH_LIGHT(code = 115, label = "High L"),
}

@Immutable
data class SamsungBlurConfig(
    val mode: SamsungBlurMode = SamsungBlurMode.CANVAS,
    val blurRadius: Int = 180,
    val preset: SamsungBlurPreset = SamsungBlurPreset.HIGH_DARK,
    val useCustomCurve: Boolean = false,
    val curveSaturation: Float = 0.45f,
    val curveLevel: Float = -15f,
    val curveMinY: Float = 31f,
    val curveMaxY: Float = 113f,
    val tintAlpha: Float = 0.22f,
    val coverArtAlpha: Float = 0.78f,
    val fluidIntensity: Float = 0.88f,
    val fluidReach: Float = 0.62f,
    val fluidSpeed: Float = 1.0f,
    val topScrimAlpha: Float = 0.68f,
    val bottomScrimAlpha: Float = 0.18f,
    val frostedGrain: Float = 1.0f,
    val glassGlint: Float = 0.50f,
    val grainScale: Float = 1.25f,
    val grainRelief: Float = 0.95f,
    val frostFullScreen: Boolean = false,
)

@Immutable
data class SamsungBlurStatus(
    val isOneUi: Boolean,
    val apiSupported: Boolean,
    val isApplied: Boolean,
    val customCurveSupported: Boolean,
    val reduceTransparencyEnabled: Boolean,
    val label: String,
)

/**
 * Safe cached-reflection wrapper over Samsung's native `android.view.SemBlurInfo$Builder` and
 * `View.semSetBlurInfo` APIs, mirroring the method lookups in `sesl-androidx`'s
 * `SeslSemBlurInfoReflector` and `SeslViewReflector` with `hidden_*` and standard fallbacks.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi")
object SamsungBlurApi {
    private const val SEM_BLUR_INFO_CLASS = "android.view.SemBlurInfo"
    private const val SEM_BLUR_INFO_BUILDER_CLASS = "android.view.SemBlurInfo\$Builder"

    val isOneUiDevice: Boolean by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@lazy false
        runCatching {
            val field = Build.VERSION::class.java.getDeclaredField("SEM_PLATFORM_INT")
            val value = field.get(null) as? Int ?: 0
            value >= 100000
        }.getOrDefault(false)
    }

    private val semBlurInfoClass: Class<*>? by lazy {
        runCatching { Class.forName(SEM_BLUR_INFO_CLASS) }.getOrNull()
    }

    private val builderClass: Class<*>? by lazy {
        runCatching { Class.forName(SEM_BLUR_INFO_BUILDER_CLASS) }.getOrNull()
    }

    private val builderConstructor: Constructor<*>? by lazy {
        runCatching {
            builderClass?.getConstructor(Int::class.javaPrimitiveType)
        }.getOrNull()
    }

    private val setRadiusMethod: Method? by lazy {
        findBuilderMethod("hidden_setRadius", Int::class.javaPrimitiveType!!)
            ?: findBuilderMethod("setRadius", Int::class.javaPrimitiveType!!)
    }

    private val setBackgroundColorMethod: Method? by lazy {
        findBuilderMethod("hidden_setBackgroundColor", Int::class.javaPrimitiveType!!)
            ?: findBuilderMethod("setBackgroundColor", Int::class.javaPrimitiveType!!)
    }

    private val setBackgroundCornerRadiusMethod: Method? by lazy {
        findBuilderMethod("hidden_setBackgroundCornerRadius", Float::class.javaPrimitiveType!!)
            ?: findBuilderMethod("setBackgroundCornerRadius", Float::class.javaPrimitiveType!!)
    }

    private val setColorCurvePresetMethod: Method? by lazy {
        findBuilderMethod("setColorCurvePreset", Int::class.javaPrimitiveType!!)
            ?: findBuilderMethod("hidden_setColorCurvePreset", Int::class.javaPrimitiveType!!)
    }

    private val setColorCurveMethod: Method? by lazy {
        if (Build.VERSION.SDK_INT < 35) return@lazy null
        val f = Float::class.javaPrimitiveType!!
        findBuilderMethod("setColorCurve", f, f, f, f, f, f)
            ?: findBuilderMethod("hidden_setColorCurve", f, f, f, f, f, f)
    }

    private val buildMethod: Method? by lazy {
        findBuilderMethod("hidden_build")
            ?: findBuilderMethod("build")
    }

    private val semSetBlurInfoMethod: Method? by lazy {
        val infoCls = semBlurInfoClass ?: return@lazy null
        runCatching {
            View::class.java.getDeclaredMethod("hidden_semSetBlurInfo", infoCls).apply {
                isAccessible = true
            }
        }.getOrNull() ?: runCatching {
            View::class.java.getMethod("semSetBlurInfo", infoCls)
        }.getOrNull()
    }

    private fun findBuilderMethod(name: String, vararg paramTypes: Class<*>): Method? {
        val cls = builderClass ?: return null
        return runCatching {
            cls.getDeclaredMethod(name, *paramTypes).apply {
                isAccessible = true
            }
        }.getOrNull()
    }

    val isApiSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            isOneUiDevice &&
            builderConstructor != null &&
            buildMethod != null &&
            semSetBlurInfoMethod != null

    val isCustomCurveSupported: Boolean
        get() = isApiSupported && setColorCurveMethod != null

    fun isReduceTransparencyEnabled(context: Context): Boolean =
        runCatching {
            Settings.System.getInt(context.contentResolver, "accessibility_reduce_transparency", 0) == 1
        }.getOrDefault(false)

    fun initialStatus(): SamsungBlurStatus = SamsungBlurStatus(
        isOneUi = isOneUiDevice,
        apiSupported = isApiSupported,
        isApplied = false,
        customCurveSupported = isCustomCurveSupported,
        reduceTransparencyEnabled = false,
        label = if (isApiSupported) "Samsung Blur • Ready" else "Fallback • RenderEffect",
    )

    fun applyBlur(
        view: View,
        config: SamsungBlurConfig,
        tintColorInt: Int,
        cornerRadiusPx: Float,
    ): SamsungBlurStatus {
        val reduceTransparency = isReduceTransparencyEnabled(view.context)
        if (!isApiSupported) {
            return SamsungBlurStatus(
                isOneUi = isOneUiDevice,
                apiSupported = false,
                isApplied = false,
                customCurveSupported = false,
                reduceTransparencyEnabled = reduceTransparency,
                label = "Fallback • RenderEffect",
            )
        }

        if (reduceTransparency) {
            clearBlur(view)
            return SamsungBlurStatus(
                isOneUi = isOneUiDevice,
                apiSupported = true,
                isApplied = false,
                customCurveSupported = isCustomCurveSupported,
                reduceTransparencyEnabled = true,
                label = "Reduce Transparency On",
            )
        }

        if (config.mode == SamsungBlurMode.CANVAS && config.blurRadius <= 0 && !config.useCustomCurve) {
            clearBlur(view)
            return SamsungBlurStatus(
                isOneUi = isOneUiDevice,
                apiSupported = true,
                isApplied = true,
                customCurveSupported = isCustomCurveSupported,
                reduceTransparencyEnabled = false,
                label = "Samsung Blur • Off (0 px)",
            )
        }

        val applied = runCatching {
            val ctor = builderConstructor ?: return@runCatching false
            val builder = ctor.newInstance(config.mode.rawMode) ?: return@runCatching false

            if (config.mode == SamsungBlurMode.PRESET) {
                val presetMethod = setColorCurvePresetMethod
                if (presetMethod != null) {
                    presetMethod.invoke(builder, config.preset.code)
                } else {
                    setRadiusMethod?.invoke(builder, config.blurRadius.coerceIn(0, 400))
                }
            } else {
                setRadiusMethod?.invoke(builder, config.blurRadius.coerceIn(0, 400))
                if (config.useCustomCurve) {
                    setColorCurveMethod?.invoke(
                        builder,
                        config.curveSaturation.coerceIn(-1f, 1f),
                        config.curveLevel.coerceIn(-50f, 50f),
                        0f,
                        235f,
                        config.curveMinY.coerceIn(0f, 255f),
                        config.curveMaxY.coerceIn(0f, 255f),
                    )
                }
            }

            setBackgroundColorMethod?.invoke(builder, tintColorInt)
            setBackgroundCornerRadiusMethod?.invoke(builder, cornerRadiusPx.coerceAtLeast(0f))
            val blurInfo = buildMethod?.invoke(builder) ?: return@runCatching false
            semSetBlurInfoMethod?.invoke(view, blurInfo)
            true
        }.getOrDefault(false)

        return SamsungBlurStatus(
            isOneUi = isOneUiDevice,
            apiSupported = true,
            isApplied = applied,
            customCurveSupported = isCustomCurveSupported,
            reduceTransparencyEnabled = false,
            label = if (applied) {
                when (config.mode) {
                    SamsungBlurMode.CANVAS -> "Samsung Blur • Active"
                    SamsungBlurMode.PRESET -> "Samsung Blur • ${config.preset.label}"
                    SamsungBlurMode.WINDOW -> "Samsung Blur • Window"
                }
            } else {
                "Fallback • RenderEffect"
            },
        )
    }

    fun clearBlur(view: View) {
        runCatching {
            semSetBlurInfoMethod?.invoke(view, null)
        }.getOrNull()
    }
}
