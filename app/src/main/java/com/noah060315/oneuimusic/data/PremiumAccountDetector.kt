package com.noah060315.oneuimusic.data

import java.util.Locale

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
        "\"icontype\":\"music_premium_upsell\"",
    )

    private val activePremiumIndicators = listOf(
        "\"icontype\":\"youtube_music_premium\"",
        "\"icontype\":\"music_premium_logo\"",
        "\"icontype\":\"premium_badge\"",
        "\"icontype\":\"youtube_music_premium_logo\"",
        "\"icontype\":\"youtube_premium_logo\"",
        "\"icontype\":\"youtube_music_premium_badge\"",
        "\"tooltip\":\"youtube music premium\"",
        "\"label\":\"youtube music premium\"",
        "paid memberships",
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
        val text = rawJson?.lowercase(Locale.ROOT).orEmpty()
        if (text.isBlank()) return null
        val compact = text.filterNot(Char::isWhitespace)
        if (nonPremiumIndicators.any { text.contains(it) || compact.contains(it.filterNot(Char::isWhitespace)) }) {
            return false
        }
        if (activePremiumIndicators.any { text.contains(it) || compact.contains(it.filterNot(Char::isWhitespace)) }) {
            return true
        }
        return null
    }

    /**
     * Checks raw `FEmusic_home` browse JSON for the language-independent `topbarLogoRenderer`
     * iconType (`YOUTUBE_MUSIC_PREMIUM`), tooltip/label, or Premium upsell banner text.
     */
    fun detectFromHomeJson(rawJson: String?): Boolean? {
        val text = rawJson?.lowercase(Locale.ROOT).orEmpty()
        if (text.isBlank()) return null
        val compact = text.filterNot(Char::isWhitespace)
        if (compact.contains("\"icontype\":\"youtube_music_premium\"") ||
            compact.contains("\"icontype\":\"music_premium_logo\"") ||
            compact.contains("\"icontype\":\"youtube_music_premium_logo\"") ||
            compact.contains("\"icontype\":\"youtube_premium_logo\"") ||
            compact.contains("\"icontype\":\"youtube_music_premium_badge\"") ||
            compact.contains("\"tooltip\":\"youtubemusicpremium\"") ||
            compact.contains("\"label\":\"youtubemusicpremium\"")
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
