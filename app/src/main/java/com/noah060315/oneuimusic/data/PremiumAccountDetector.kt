package com.noah060315.oneuimusic.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.util.Locale

enum class MusicMembership {
    UNKNOWN,
    FREE,
    PREMIUM,
}

/**
 * Pure helper detecting YouTube Music Premium membership from InnerTube responses
 * and authenticated stream format signals, matching Metrolist's precedence rules.
 */
object PremiumAccountDetector {
    private val parserJson = Json { ignoreUnknownKeys = true }

    private val musicPremiumUpsellIndicators = listOf(
        "get music premium",
        "try music premium",
        "upgrade to music premium",
        "subscribe to music premium",
        "music_premium_upsell",
        "\"icontype\":\"music_premium_upsell\"",
    )

    private val activePremiumTextIndicators = listOf(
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

    private val activePremiumIconTypes = setOf(
        "MONETIZATION_ON",
        "YOUTUBE_MUSIC_PREMIUM",
        "MUSIC_PREMIUM_LOGO",
        "PREMIUM_BADGE",
        "YOUTUBE_MUSIC_PREMIUM_LOGO",
        "YOUTUBE_PREMIUM_LOGO",
        "YOUTUBE_MUSIC_PREMIUM_BADGE",
    )

    /**
     * Parses membership state from `account/account_menu` JSON following Metrolist precedence:
     * 1. Any target opening `/music_premium` -> [MusicMembership.FREE]
     * 2. `SPunlimited` or `UNLIMITED` icon -> [MusicMembership.UNKNOWN] (Music Premium can still see YT Premium upgrades)
     * 3. `SPmemberships`, `/paid_memberships`, or Premium icon types -> [MusicMembership.PREMIUM]
     * 4. Fallback to explicit Music Premium upsell or active Premium indicators.
     */
    fun parseMembershipFromAccountMenuJson(rawJson: String?): MusicMembership {
        if (rawJson.isNullOrBlank()) return MusicMembership.UNKNOWN

        val root = runCatching { parserJson.parseToJsonElement(rawJson).jsonObject }.getOrNull()
        if (root != null) {
            val hasHeader = root.findObject("activeAccountHeaderRenderer") != null
            val scopeElements = if (hasHeader) {
                buildList { root.collectObjects("compactLinkRenderer", this) }
            } else {
                listOf(root)
            }
            val targets = buildList { scopeElements.forEach { it.collectTargets(this) } }
            val iconTypes = buildSet { scopeElements.forEach { it.collectIconTypes(this) } }

            fun opensPath(path: String): Boolean =
                targets.any { it.substringBefore('?').endsWith(path) }

            when {
                opensPath("/music_premium") -> return MusicMembership.FREE
                "SPunlimited" in targets || "UNLIMITED" in iconTypes -> return MusicMembership.UNKNOWN
                "SPmemberships" in targets ||
                    opensPath("/paid_memberships") ||
                    iconTypes.any { it in activePremiumIconTypes } -> return MusicMembership.PREMIUM
                hasHeader -> return MusicMembership.UNKNOWN
            }
        }

        val text = rawJson.lowercase(Locale.ROOT)
        val compact = text.filterNot(Char::isWhitespace)
        if (musicPremiumUpsellIndicators.any { text.contains(it) || compact.contains(it.filterNot(Char::isWhitespace)) }) {
            return MusicMembership.FREE
        }
        if (activePremiumTextIndicators.any { text.contains(it) || compact.contains(it.filterNot(Char::isWhitespace)) }) {
            return MusicMembership.PREMIUM
        }
        return MusicMembership.UNKNOWN
    }

    /**
     * Checks raw `account/account_menu` response JSON.
     * Returns `true` for active Premium, `false` for explicit Music Premium free/upsell,
     * or `null` when inconclusive.
     */
    fun detectFromAccountMenuJson(rawJson: String?): Boolean? =
        when (parseMembershipFromAccountMenuJson(rawJson)) {
            MusicMembership.PREMIUM -> true
            MusicMembership.FREE -> false
            MusicMembership.UNKNOWN -> null
        }

    /**
     * Checks raw `FEmusic_home` browse JSON for the language-independent `topbarLogoRenderer`
     * iconType (`YOUTUBE_MUSIC_PREMIUM`), tooltip/label, or Music Premium upsell banner text.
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
            text.contains("music_premium_upsell")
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

    private fun JsonElement.findObject(key: String): JsonObject? =
        when (this) {
            is JsonObject -> (this[key] as? JsonObject) ?: values.firstNotNullOfOrNull { it.findObject(key) }
            is JsonArray -> firstNotNullOfOrNull { it.findObject(key) }
            else -> null
        }

    private fun JsonElement.collectObjects(key: String, into: MutableList<JsonObject>) {
        when (this) {
            is JsonObject -> {
                (this[key] as? JsonObject)?.let(into::add)
                values.forEach { it.collectObjects(key, into) }
            }
            is JsonArray -> forEach { it.collectObjects(key, into) }
            else -> Unit
        }
    }

    private fun JsonElement.collectTargets(into: MutableList<String>) {
        when (this) {
            is JsonObject -> {
                forEach { (key, value) ->
                    if (key == "browseId" || key == "canonicalBaseUrl" || key == "url") {
                        (value as? JsonPrimitive)?.contentOrNull?.let(into::add)
                    } else {
                        value.collectTargets(into)
                    }
                }
            }
            is JsonArray -> forEach { it.collectTargets(into) }
            else -> Unit
        }
    }

    private fun JsonElement.collectIconTypes(into: MutableSet<String>) {
        when (this) {
            is JsonObject -> {
                val iconObj = this["icon"] as? JsonObject
                val type = (iconObj?.get("iconType") as? JsonPrimitive)?.contentOrNull
                if (!type.isNullOrBlank()) {
                    into.add(type.uppercase(Locale.ROOT))
                }
                val directType = (this["iconType"] as? JsonPrimitive)?.contentOrNull
                if (!directType.isNullOrBlank()) {
                    into.add(directType.uppercase(Locale.ROOT))
                }
                values.forEach { it.collectIconTypes(into) }
            }
            is JsonArray -> forEach { it.collectIconTypes(into) }
            else -> Unit
        }
    }
}
