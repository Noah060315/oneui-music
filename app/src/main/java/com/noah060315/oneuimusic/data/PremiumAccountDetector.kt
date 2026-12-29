package com.noah060315.oneuimusic.data

/**
 * Pure helper detecting YouTube Music Premium membership from InnerTube responses
 * and authenticated stream format signals.
 */
object PremiumAccountDetector {
    private val nonPremiumIndicators = listOf(
        "get music premium",
        "try music premium",
        "get youtube premium",
        "upgrade to music premium",
        "subscribe to music premium",
        "try it free",
        "music_premium_upsell",
        "unlimited_upsell",
        "\"iconType\":\"MUSIC_PREMIUM_UPSELL\"",
    )

    private val activePremiumIndicators = listOf(
        "\"iconType\":\"YOUTUBE_MUSIC_PREMIUM\"",
        "\"iconType\":\"MUSIC_PREMIUM_LOGO\"",
        "\"iconType\":\"PREMIUM_BADGE\"",
        "\"iconType\":\"YOUTUBE_MUSIC_PREMIUM_LOGO\"",
        "your premium benefits",
        "music premium member",
        "manage your membership",
        "youtube music premium member",
    )

    /**
     * Checks raw `account/account_menu` response JSON.
     * Returns `true` if active Premium signals exist without upsell, `false` if explicit upsell
     * signals exist, or `null` when inconclusive.
     */
    fun detectFromAccountMenuJson(rawJson: String?): Boolean? {
        val text = rawJson?.lowercase().orEmpty()
        if (text.isBlank()) return null
        val compact = text.replace(" ", "")
        if (nonPremiumIndicators.any { text.contains(it) || compact.contains(it.replace(" ", "")) }) {
            return false
        }
        if (activePremiumIndicators.any { text.contains(it) || compact.contains(it.replace(" ", "")) }) {
            return true
        }
        return null
    }

    /**
     * Checks raw `FEmusic_home` browse JSON for the language-independent `topbarLogoRenderer`
     * iconType (`YOUTUBE_MUSIC_PREMIUM`) or Premium upsell banner text.
     */
    fun detectFromHomeJson(rawJson: String?): Boolean? {
        val text = rawJson?.lowercase().orEmpty()
        if (text.isBlank()) return null
        val compact = text.replace(" ", "")
        if (compact.contains("\"icontype\":\"youtube_music_premium\"") ||
            compact.contains("\"icontype\":\"music_premium_logo\"") ||
            compact.contains("\"icontype\":\"youtube_music_premium_logo\"")
        ) {
            return true
        }
        if (text.contains("get music premium") ||
            text.contains("try music premium") ||
            text.contains("music_premium_upsell") ||
            text.contains("unlimited_upsell")
        ) {
            return false
        }
        return null
    }

    /**
     * Returns true when an authenticated audio stream delivers a Premium-only high bitrate format:
     * itag 141 (256kbps AAC), itag 774 (256kbps Opus), or any audio bitrate >= 200 kbps.
     */
    fun isPremiumStreamFormat(itag: Int?, bitrateKbps: Int?): Boolean {
        if (itag == 141 || itag == 774) return true
        return bitrateKbps != null && bitrateKbps >= 200
    }
}
