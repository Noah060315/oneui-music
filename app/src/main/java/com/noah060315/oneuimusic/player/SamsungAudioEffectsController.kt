package com.noah060315.oneuimusic.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.roundToInt

@Serializable
enum class DolbyAtmosPreset(val label: String, val description: String) {
    AUTO("Auto", "Balances bass, vocals, and surround depth automatically"),
    MOVIE("Movie", "Wide cinematic soundstage with deep bass and clear dialogue"),
    MUSIC("Music", "Tight punchy lows, crisp highs, and balanced stereo imaging"),
    VOICE("Voice", "Focuses 1–4 kHz vocal clarity with reduced low rumble"),
}

@Immutable
@Serializable
data class AudioEffectsConfig(
    val dolbyAtmosEnabled: Boolean = false,
    val dolbyPreset: DolbyAtmosPreset = DolbyAtmosPreset.AUTO,
    val spatial360Enabled: Boolean = false,
)

@Immutable
data class AudioEffectsHardwareStatus(
    val hasSamsungDolbyLibrary: Boolean = false,
    val systemDolbyEnabled: Boolean? = null,
    val spatializerAvailable: Boolean = false,
    val spatializerEnabled: Boolean = false,
    val headTrackingAvailable: Boolean = false,
    val engineModeLabel: String = "",
    val audioSessionId: Int = 0,
)

/**
 * Pure JVM-testable EQ curve calculator kept for compatibility.
 */
fun computePresetBandGainsMillibels(
    preset: DolbyAtmosPreset,
    bandCenterFreqsMilliHz: IntArray,
    minLevelMb: Short,
    maxLevelMb: Short,
): ShortArray {
    if (bandCenterFreqsMilliHz.isEmpty()) return ShortArray(0)
    val lo = minLevelMb.toInt()
    val hi = maxLevelMb.toInt().coerceAtLeast(lo)
    val safeSpan = (hi - lo).coerceAtLeast(0)
    // Cap boost comfortably so we add spacious coloring without clipping headroom
    val maxBoostMb = (safeSpan * 0.24f).roundToInt().coerceAtMost(450)

    return ShortArray(bandCenterFreqsMilliHz.size) { idx ->
        val hz = bandCenterFreqsMilliHz[idx] / 1000f
        val normGain = when (preset) {
            DolbyAtmosPreset.AUTO -> when {
                hz < 120f -> 0.42f
                hz < 320f -> 0.14f
                hz < 1_400f -> 0.0f
                hz < 4_500f -> 0.26f
                else -> 0.36f
            }
            DolbyAtmosPreset.MOVIE -> when {
                hz < 100f -> 0.72f
                hz < 300f -> 0.34f
                hz < 1_200f -> 0.10f
                hz < 4_000f -> 0.56f
                else -> 0.60f
            }
            DolbyAtmosPreset.MUSIC -> when {
                hz < 110f -> 0.62f
                hz < 280f -> 0.22f
                hz < 1_200f -> -0.06f
                hz < 4_000f -> 0.28f
                else -> 0.52f
            }
            DolbyAtmosPreset.VOICE -> when {
                hz < 150f -> -0.55f
                hz < 350f -> -0.20f
                hz < 1_000f -> 0.32f
                hz < 4_200f -> 0.78f
                else -> 0.15f
            }
        }
        val mb = (normGain * maxBoostMb).roundToInt().coerceIn(lo, hi)
        mb.toShort()
    }
}

/**
 * Keeps audio routing unmodified with `SPATIALIZATION_BEHAVIOR_AUTO` so Samsung's proprietary
 * Spatializer and system audio path receive raw discrete multichannel frames intact.
 */
@Suppress("DEPRECATION")
class SamsungAudioEffectsController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _status = MutableStateFlow(AudioEffectsHardwareStatus())
    val status: StateFlow<AudioEffectsHardwareStatus> = _status.asStateFlow()

    private var boundSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var bassBoost: BassBoost? = null
    private var reflectiveDolbyEffect: AudioEffect? = null

    private val hasSamsungDolbyLibrary: Boolean by lazy {
        runCatching {
            val descriptors = AudioEffect.queryEffects().orEmpty()
            descriptors.any { desc ->
                val uuid = desc.uuid?.toString()?.lowercase().orEmpty()
                val name = desc.name.orEmpty().lowercase()
                val impl = desc.implementor.orEmpty().lowercase()
                uuid == DOLBY_DAP_UUID ||
                    uuid == DOLBY_LEGACY_UUID ||
                    name.contains("dolby") ||
                    name.contains("soundalive") ||
                    impl.contains("dolby")
            }
        }.getOrDefault(false)
    }

    fun attachToPlayer(player: ExoPlayer, config: AudioEffectsConfig) {
        // Bypass all in-app AudioProcessor/DSP instances and never overwrite PlaybackService's
        // AudioAttributes here — toggling SpatializationBehavior mid-stream forces AudioTrack HAL
        // sink recreation (audible EQ shift + playback jump).
        releaseSessionEffects()

        val sessionId = runCatching { player.audioSessionId }.getOrDefault(0)
        val systemDolby = readSystemDolbyEnabled()
        val (spatAvailable, spatEnabled, headTracking) = readSpatializerCapabilities()

        _status.value = AudioEffectsHardwareStatus(
            hasSamsungDolbyLibrary = hasSamsungDolbyLibrary,
            systemDolbyEnabled = systemDolby,
            spatializerAvailable = spatAvailable,
            spatializerEnabled = spatEnabled,
            headTrackingAvailable = headTracking,
            engineModeLabel = "",
            audioSessionId = sessionId,
        )
    }

    private fun createEffectsForSession(sessionId: Int) {
        if (hasSamsungDolbyLibrary) {
            reflectiveDolbyEffect = runCatching {
                val ctor = AudioEffect::class.java.getDeclaredConstructor(
                    UUID::class.java,
                    UUID::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                )
                ctor.isAccessible = true
                val typeUuid = UUID.fromString(DOLBY_TYPE_UUID)
                val implUuid = UUID.fromString(DOLBY_DAP_UUID)
                ctor.newInstance(typeUuid, implUuid, 0, sessionId) as AudioEffect
            }.getOrNull()
        }
        equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
    }

    private fun readSystemDolbyEnabled(): Boolean? {
        val resolver = appContext.contentResolver
        return runCatching {
            val raw = Settings.System.getInt(resolver, "dolby_atmos_enabled", -1)
            when {
                raw >= 1 -> true
                raw == 0 -> false
                else -> {
                    val alt = Settings.System.getInt(resolver, "dolby_atmos_mode", -1)
                    if (alt >= 0) alt > 0 else null
                }
            }
        }.getOrNull()
    }

    private fun readSpatializerCapabilities(): Triple<Boolean, Boolean, Boolean> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) {
            return Triple(false, false, false)
        }
        return runCatching {
            val sp = audioManager?.spatializer ?: return@runCatching Triple(false, false, false)
            val available = sp.isAvailable
            val enabled = sp.isEnabled
            val headTracking = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sp.isHeadTrackerAvailable
            } else {
                false
            }
            Triple(available, enabled, headTracking)
        }.getOrDefault(Triple(false, false, false))
    }

    private fun releaseSessionEffects() {
        runCatching { reflectiveDolbyEffect?.release() }
        reflectiveDolbyEffect = null
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching { virtualizer?.release() }
        virtualizer = null
        runCatching { bassBoost?.release() }
        bassBoost = null
        boundSessionId = 0
    }

    fun release() {
        releaseSessionEffects()
    }

    companion object {
        private const val DOLBY_TYPE_UUID = "ec7178ec-e5e1-4432-a3f4-4657e6795210"
        private const val DOLBY_DAP_UUID = "9d4921da-8225-4f29-aefa-39537a04bcaa"
        private const val DOLBY_LEGACY_UUID = "46d279d9-9be7-453d-9d7c-ef937f675587"

        fun openSystemSoundAlive(context: Context, audioSessionId: Int): Boolean {
            val pm = context.packageManager
            val eqIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                if (audioSessionId > 0) {
                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (eqIntent.resolveActivity(pm) != null && runCatching { context.startActivity(eqIntent) }.isSuccess) {
                return true
            }

            val soundAliveLaunch = runCatching { pm.getLaunchIntentForPackage("com.sec.android.app.soundalive") }.getOrNull()
            if (soundAliveLaunch != null) {
                soundAliveLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(soundAliveLaunch) }.isSuccess) return true
            }

            val soundSettings = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching { context.startActivity(soundSettings) }.isSuccess
        }

        fun openGalaxyWearable360(context: Context): Boolean {
            val intent = runCatching {
                context.packageManager.getLaunchIntentForPackage("com.samsung.android.app.watchmanager")
            }.getOrNull() ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching { context.startActivity(intent) }.isSuccess
        }

        /** Pure check helper ensuring EQ band level stays safe even if hardware range is inverted or tiny. */
        internal fun safeBandClamp(valueMb: Int, minMb: Short, maxMb: Short): Short =
            valueMb.coerceIn(minMb.toInt(), maxMb.toInt().coerceAtLeast(minMb.toInt())).toShort()
    }
}
