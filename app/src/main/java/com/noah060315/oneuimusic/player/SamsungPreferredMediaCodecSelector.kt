package com.noah060315.oneuimusic.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil

/**
 * Ranks built-in device and Samsung hardware decoders ahead of generic software decoders
 * so Atmos (E-AC-3 JOC / AC-4) and multichannel audio decode natively through hardware DSP.
 */
object SamsungCodecRanker {
    fun codecPriorityRank(codecName: String): Int {
        val lower = codecName.trim().lowercase()
        return when {
            lower.startsWith("c2.dolby.") -> 0
            lower.startsWith("c2.sec.") || lower.startsWith("omx.sec.") -> 1
            lower.startsWith("c2.qti.") || lower.startsWith("omx.qcom.") ||
                lower.startsWith("c2.exynos.") || lower.startsWith("omx.exynos.") -> 2
            lower.startsWith("c2.android.") || lower.startsWith("omx.google.") -> 4
            else -> 3
        }
    }

    fun <T> sortByCodecPriority(
        codecs: List<T>,
        nameProvider: (T) -> String,
    ): List<T> = codecs.sortedBy { codecPriorityRank(nameProvider(it)) }
}

@OptIn(UnstableApi::class)
class SamsungPreferredMediaCodecSelector : MediaCodecSelector {
    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean,
    ): List<MediaCodecInfo> {
        val base = MediaCodecUtil.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder,
        )
        return SamsungCodecRanker.sortByCodecPriority(base) { it.name }
    }
}
