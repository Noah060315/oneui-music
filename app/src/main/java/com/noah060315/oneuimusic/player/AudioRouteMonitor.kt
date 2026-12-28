package com.noah060315.oneuimusic.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioRouteStatus(
    val deviceLabel: String = "System audio",
    val isGalaxyBuds: Boolean = false,
    val isBluetooth: Boolean = false,
    val isSpatialActive: Boolean = false,
    val isDirectMultichannel: Boolean = false,
    val isAtmosCapable: Boolean = false,
    val decoderSummary: String = "System decoder • Standard path",
) {
    val activePathBadge: String
        get() = when {
            isAtmosCapable && isGalaxyBuds -> "Dolby Atmos • Galaxy Buds"
            isSpatialActive && isGalaxyBuds -> "Spatial Audio • Galaxy Buds"
            isAtmosCapable && isDirectMultichannel -> "Direct Multichannel • Atmos"
            isAtmosCapable -> "Dolby Atmos"
            isSpatialActive -> "Spatial Audio • Direct"
            isDirectMultichannel -> "Direct Multichannel"
            isGalaxyBuds -> "Galaxy Buds • System"
            else -> ""
        }
}

/**
 * Pure classifier turning hardware audio output capabilities into an honest route summary.
 */
object AudioRouteClassifier {
    private val galaxyBudsKeywords = listOf("buds", "galaxy bud", "sm-r", "sm-l")

    fun isGalaxyBudsName(productName: String?): Boolean {
        val normalized = productName?.lowercase().orEmpty()
        if (normalized.isBlank()) return false
        return galaxyBudsKeywords.any { normalized.contains(it) }
    }

    fun classify(
        deviceLabel: String,
        isBluetooth: Boolean,
        isGalaxyBuds: Boolean,
        isSpatialActive: Boolean,
        isDirectMultichannel: Boolean,
        isAtmosCapable: Boolean,
        isSamsungDevice: Boolean,
    ): AudioRouteStatus {
        val pathParts = buildList {
            add("System decoder")
            if (isSamsungDevice) add("Samsung audio path")
            when {
                isDirectMultichannel && isAtmosCapable -> add("Direct multichannel • Atmos")
                isDirectMultichannel -> add("Direct multichannel")
                isSpatialActive -> add("Spatial Audio")
                isAtmosCapable -> add("Atmos capable")
                else -> add("Direct float output")
            }
        }
        return AudioRouteStatus(
            deviceLabel = deviceLabel.ifBlank { "System audio" },
            isGalaxyBuds = isGalaxyBuds,
            isBluetooth = isBluetooth,
            isSpatialActive = isSpatialActive,
            isDirectMultichannel = isDirectMultichannel,
            isAtmosCapable = isAtmosCapable,
            decoderSummary = pathParts.joinToString(" • "),
        )
    }

    fun combineFormatBadge(baseFormat: String, route: AudioRouteStatus): String {
        val cleanBase = baseFormat.trim()
        val routeBadge = route.activePathBadge
        return when {
            routeBadge.isEmpty() -> cleanBase.ifBlank { "System Audio" }
            cleanBase.isEmpty() -> routeBadge
            cleanBase.contains("Dolby", ignoreCase = true) && route.isGalaxyBuds -> "Dolby Atmos • Galaxy Buds"
            cleanBase.contains("Dolby", ignoreCase = true) -> cleanBase
            route.isGalaxyBuds && (route.isAtmosCapable || route.isSpatialActive) -> "$routeBadge • $cleanBase"
            route.isDirectMultichannel -> "$routeBadge • $cleanBase"
            route.isSpatialActive -> "Spatial • $cleanBase"
            else -> cleanBase
        }
    }
}

/**
 * Monitors real Android audio output routing (`AudioDeviceCallback`), Bluetooth/Galaxy Buds
 * connection state, multichannel/Atmos encodings, and API 32+ `Spatializer` status.
 */
class AudioRouteMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isSamsungDevice = Build.MANUFACTURER.equals("samsung", ignoreCase = true) ||
        Build.BRAND.equals("samsung", ignoreCase = true)

    private val _status = MutableStateFlow(AudioRouteStatus())
    val status: StateFlow<AudioRouteStatus> = _status.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoute()
        }
    }

    private var spatializerStateListener: Any? = null

    init {
        runCatching {
            audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler)
        }
        registerSpatializerListener()
        refreshRoute()
    }

    private fun registerSpatializerListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return
        val spatializer = runCatching { audioManager?.spatializer }.getOrNull() ?: return
        val listener = object : Spatializer.OnSpatializerStateChangedListener {
            override fun onSpatializerEnabledChanged(spat: Spatializer, enabled: Boolean) {
                refreshRoute()
            }

            override fun onSpatializerAvailableChanged(spat: Spatializer, available: Boolean) {
                refreshRoute()
            }
        }
        runCatching {
            spatializer.addOnSpatializerStateChangedListener(
                appContext.mainExecutor,
                listener,
            )
            spatializerStateListener = listener
        }
    }

    fun refreshRoute() {
        val am = audioManager ?: return
        val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
        val preferred = pickPrimaryOutputDevice(outputs)

        val productName = preferred?.productName?.toString()?.trim().orEmpty()
        val isBluetooth = preferred != null && isBluetoothType(preferred.type)
        val isGalaxyBuds = isBluetooth && AudioRouteClassifier.isGalaxyBudsName(productName)

        val maxChannels = preferred?.channelCounts?.maxOrNull() ?: 2
        val encodings = preferred?.encodings?.toSet().orEmpty()
        val supportsAtmosEncoding = encodings.any { enc ->
            enc == AudioFormat.ENCODING_E_AC3_JOC ||
                enc == AudioFormat.ENCODING_DOLBY_TRUEHD ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && enc == AudioFormat.ENCODING_DOLBY_MAT)
        }
        val supportsMultichannelEncoding = encodings.any { enc ->
            enc == AudioFormat.ENCODING_E_AC3 ||
                enc == AudioFormat.ENCODING_AC3 ||
                enc == AudioFormat.ENCODING_DTS ||
                enc == AudioFormat.ENCODING_DTS_HD
        }

        val isSpatialActive = isSpatializerActive(am)
        val isDirectMultichannel = maxChannels > 2 || supportsMultichannelEncoding || supportsAtmosEncoding
        val isAtmosCapable = supportsAtmosEncoding || (isSpatialActive && isGalaxyBuds)

        val deviceLabel = when {
            productName.isNotBlank() && isBluetooth -> productName
            preferred == null -> "System audio"
            preferred.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && preferred.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && preferred.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) ->
                "Bluetooth Audio"
            preferred.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                preferred.type == AudioDeviceInfo.TYPE_USB_DEVICE -> productName.ifBlank { "USB Audio" }
            preferred.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                preferred.type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headphones"
            preferred.type == AudioDeviceInfo.TYPE_HDMI ||
                preferred.type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && preferred.type == AudioDeviceInfo.TYPE_HDMI_EARC) ->
                productName.ifBlank { "HDMI Output" }
            preferred.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speakers"
            else -> productName.ifBlank { "System audio" }
        }

        _status.value = AudioRouteClassifier.classify(
            deviceLabel = deviceLabel,
            isBluetooth = isBluetooth,
            isGalaxyBuds = isGalaxyBuds,
            isSpatialActive = isSpatialActive,
            isDirectMultichannel = isDirectMultichannel,
            isAtmosCapable = isAtmosCapable,
            isSamsungDevice = isSamsungDevice,
        )
    }

    private fun isSpatializerActive(am: AudioManager): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return false
        return runCatching {
            val sp = am.spatializer
            sp.isEnabled &&
                sp.isAvailable &&
                sp.immersiveAudioLevel != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
        }.getOrDefault(false)
    }

    private fun isBluetoothType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
    }

    private fun pickPrimaryOutputDevice(devices: Array<out AudioDeviceInfo>): AudioDeviceInfo? {
        if (devices.isEmpty()) return null
        fun priority(dev: AudioDeviceInfo): Int {
            val name = dev.productName?.toString().orEmpty()
            return when {
                isBluetoothType(dev.type) && AudioRouteClassifier.isGalaxyBudsName(name) -> 0
                isBluetoothType(dev.type) -> 1
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_HDMI_EARC -> 2
                dev.type == AudioDeviceInfo.TYPE_HDMI || dev.type == AudioDeviceInfo.TYPE_HDMI_ARC -> 3
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET || dev.type == AudioDeviceInfo.TYPE_USB_DEVICE -> 4
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> 5
                dev.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 6
                else -> 7
            }
        }
        return devices.minByOrNull(::priority)
    }

    fun release() {
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            val listener = spatializerStateListener as? Spatializer.OnSpatializerStateChangedListener
            if (listener != null) {
                runCatching { audioManager?.spatializer?.removeOnSpatializerStateChangedListener(listener) }
            }
        }
        spatializerStateListener = null
    }
}
