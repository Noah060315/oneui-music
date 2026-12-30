package com.noah060315.oneuimusic.player

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import com.noah060315.oneuimusic.data.model.DirectMultichannelStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure JVM-testable classifier for live Direct Multi-Channel Audio status.
 */
object DirectMultichannelClassifier {
    private val multichannelMimeTypes = setOf(
        "audio/eac3",
        "audio/eac3-joc",
        "audio/ac3",
        "audio/ac4",
        "audio/vnd.dts",
        "audio/vnd.dts.hd",
        "audio/dts",
    )

    fun isMultichannelFormat(mimeType: String?, channelCount: Int): Boolean {
        if (channelCount > 2) return true
        val clean = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return clean in multichannelMimeTypes
    }

    fun classifyDirectMultichannelStatus(
        spatializerAvailable: Boolean,
        spatializerEnabled: Boolean,
        immersiveSupported: Boolean,
        channelCount: Int,
        canBeSpatialized: Boolean,
        isMultichannelMime: Boolean = false,
    ): DirectMultichannelStatus {
        val ready = spatializerAvailable && spatializerEnabled && immersiveSupported
        if (!ready) {
            return DirectMultichannelStatus(
                isActive = false,
                isStandby = false,
                displayText = "Inactive",
            )
        }
        val isMultichannelStream = channelCount > 2 || isMultichannelMime
        return if (isMultichannelStream && (canBeSpatialized || channelCount > 2)) {
            val channelLabel = when {
                channelCount >= 8 -> "Active (7.1)"
                channelCount >= 6 -> "Active (5.1)"
                else -> "Active (Multichannel)"
            }
            DirectMultichannelStatus(
                isActive = true,
                isStandby = false,
                displayText = channelLabel,
            )
        } else {
            DirectMultichannelStatus(
                isActive = false,
                isStandby = true,
                displayText = "Standby (Stereo source)",
            )
        }
    }
}

/**
 * Observes live Spatializer state, head-tracker availability (API 33+), and audio output device
 * changes to report honest Direct Multi-Channel Audio status and notify `TrackSelector`.
 */
@OptIn(UnstableApi::class)
class DirectMultichannelMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(DirectMultichannelStatus())
    val status: StateFlow<DirectMultichannelStatus> = _status.asStateFlow()

    @Volatile
    private var currentMimeType: String? = null

    @Volatile
    private var currentChannelCount: Int = 0

    @Volatile
    private var currentSampleRateHz: Int = 48_000

    var onCapabilitiesChanged: (() -> Unit)? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
            onCapabilitiesChanged?.invoke()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
            onCapabilitiesChanged?.invoke()
        }
    }

    private var spatializerStateListener: Any? = null
    private var headTrackerListener: Any? = null

    init {
        runCatching { audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler) }
        registerSpatializerListeners()
        refresh()
    }

    private fun registerSpatializerListeners() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return
        val spatializer = runCatching { audioManager?.spatializer }.getOrNull() ?: return
        val stateListener = object : Spatializer.OnSpatializerStateChangedListener {
            override fun onSpatializerEnabledChanged(spat: Spatializer, enabled: Boolean) {
                refresh()
                onCapabilitiesChanged?.invoke()
            }

            override fun onSpatializerAvailableChanged(spat: Spatializer, available: Boolean) {
                refresh()
                onCapabilitiesChanged?.invoke()
            }
        }
        runCatching {
            spatializer.addOnSpatializerStateChangedListener(appContext.mainExecutor, stateListener)
            spatializerStateListener = stateListener
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val htListener = object : Spatializer.OnHeadTrackerAvailableListener {
                override fun onHeadTrackerAvailableChanged(spat: Spatializer, available: Boolean) {
                    refresh()
                    onCapabilitiesChanged?.invoke()
                }
            }
            runCatching {
                spatializer.addOnHeadTrackerAvailableListener(appContext.mainExecutor, htListener)
                headTrackerListener = htListener
            }
        }
    }

    fun updateActiveFormat(format: Format?) {
        currentMimeType = format?.sampleMimeType
        currentChannelCount = format?.channelCount?.takeIf { it > 0 } ?: 0
        currentSampleRateHz = format?.sampleRate?.takeIf { it > 0 } ?: 48_000
        refresh()
    }

    fun clearActiveFormat() {
        currentMimeType = null
        currentChannelCount = 0
        refresh()
    }

    fun refresh() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) {
            _status.value = DirectMultichannelStatus(
                isActive = false,
                isStandby = false,
                displayText = "Inactive",
            )
            return
        }
        val spatializer = runCatching { audioManager?.spatializer }.getOrNull()
        if (spatializer == null) {
            _status.value = DirectMultichannelStatus(displayText = "Inactive")
            return
        }
        val available = runCatching { spatializer.isAvailable }.getOrDefault(false)
        val enabled = runCatching { spatializer.isEnabled }.getOrDefault(false)
        val immersiveSupported = runCatching {
            spatializer.immersiveAudioLevel != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
        }.getOrDefault(false)

        val channels = currentChannelCount
        val isMultichannelMime = DirectMultichannelClassifier.isMultichannelFormat(currentMimeType, channels)
        val canSpatialize = if (available && enabled && (channels > 2 || isMultichannelMime)) {
            runCatching {
                val attrs = PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val channelMask = when {
                    channels >= 8 -> AudioFormat.CHANNEL_OUT_7POINT1_SURROUND
                    channels >= 6 -> AudioFormat.CHANNEL_OUT_5POINT1
                    channels == 4 -> AudioFormat.CHANNEL_OUT_QUAD
                    else -> AudioFormat.CHANNEL_OUT_5POINT1
                }
                val audioFormat = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(channelMask)
                    .setSampleRate(currentSampleRateHz.coerceIn(8_000, 192_000))
                    .build()
                spatializer.canBeSpatialized(attrs, audioFormat)
            }.getOrDefault(channels > 2)
        } else {
            false
        }

        _status.value = DirectMultichannelClassifier.classifyDirectMultichannelStatus(
            spatializerAvailable = available,
            spatializerEnabled = enabled,
            immersiveSupported = immersiveSupported,
            channelCount = channels,
            canBeSpatialized = canSpatialize,
            isMultichannelMime = isMultichannelMime,
        )
    }

    fun release() {
        onCapabilitiesChanged = null
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            val spatializer = runCatching { audioManager?.spatializer }.getOrNull()
            (spatializerStateListener as? Spatializer.OnSpatializerStateChangedListener)?.let { listener ->
                runCatching { spatializer?.removeOnSpatializerStateChangedListener(listener) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                (headTrackerListener as? Spatializer.OnHeadTrackerAvailableListener)?.let { listener ->
                    runCatching { spatializer?.removeOnHeadTrackerAvailableListener(listener) }
                }
            }
        }
        spatializerStateListener = null
        headTrackerListener = null
    }
}
