package com.noah060315.oneuimusic.ui.components

import java.net.URI

enum class ArtworkTier(val suffix: String, val sizePx: Int) {
    SMALL("=w180-h180-l90-rj", 180),
    MEDIUM("=w360-h360-l90-rj", 360),
    LARGE("=w544-h544-l90-rj", 544),
}

/**
 * Pure JVM-testable helper rewriting Googleusercontent / YouTube artwork URLs to resolution-matched
 * WebP (`-rj`) tiers and generating canonical cache keys shared across Home, Queue, and Players.
 */
object ArtworkUrlOptimizer {
    private val googleArtHosts = setOf(
        "lh3.googleusercontent.com",
        "yt3.ggpht.com",
        "yt3.googleusercontent.com",
    )
    private val sizeSuffixRegex = Regex("""=(?:w\d+-h\d+|s\d+)[^/?&]*$""")
    private val pathSizeSuffixRegex = Regex("""=(?:w\d+-h\d+|s\d+)[^/?&]*""")

    fun tierForDp(sizeDp: Float?): ArtworkTier = when {
        sizeDp == null -> ArtworkTier.MEDIUM
        sizeDp <= 72f -> ArtworkTier.SMALL
        sizeDp <= 200f -> ArtworkTier.MEDIUM
        else -> ArtworkTier.LARGE
    }

    fun isGoogleArtUrl(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host?.lowercase() }.getOrNull() ?: return false
        return host in googleArtHosts
    }

    fun optimize(url: String?, tier: ArtworkTier): String? {
        val trimmed = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase() ?: return trimmed
        if (host !in googleArtHosts) return trimmed

        val rawPath = uri.rawPath.orEmpty()
        val updatedPath = if (pathSizeSuffixRegex.containsMatchIn(rawPath)) {
            rawPath.replace(pathSizeSuffixRegex, tier.suffix)
        } else {
            val base = rawPath.replace(sizeSuffixRegex, "")
            "$base${tier.suffix}"
        }
        val scheme = uri.scheme?.lowercase() ?: "https"
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        return "$scheme://$host$updatedPath$query"
    }

    fun canonicalBaseKey(url: String?): String {
        val trimmed = url?.trim()?.takeIf { it.isNotEmpty() } ?: return ""
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = uri.host?.lowercase() ?: return trimmed
        return if (host in googleArtHosts) {
            val scheme = uri.scheme?.lowercase() ?: "https"
            val basePath = uri.rawPath.orEmpty().replace(pathSizeSuffixRegex, "")
            "$scheme://$host$basePath"
        } else {
            trimmed
        }
    }

    fun cacheKey(url: String?, tier: ArtworkTier): String {
        val base = canonicalBaseKey(url)
        if (base.isEmpty()) return ""
        return "$base@${tier.sizePx}"
    }
}
