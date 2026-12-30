package com.noah060315.oneuimusic.data.local

import com.noah060315.oneuimusic.data.model.LocalFormatTier
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin, duration-free local track matcher and metadata normalizer.
 * Zero Android/Context dependencies and ZERO duration/length gating so Atmos / spatial masters
 * always match their stereo YouTube Music counterparts.
 */
object LocalTrackMatcher {

    const val OVERRIDE_PIN = "PIN"
    const val OVERRIDE_IGNORE = "IGNORE"

    data class NormalizedMetadata(
        val normTitleKey: String,
        val normAlbum: String,
        val primaryArtistKey: String,
        val artistTokens: Set<String>,
        val versionModifiers: Set<String>,
    )

    data class RemoteTrackQuery(
        val videoId: String,
        val title: String,
        val artist: String,
        val album: String? = null,
    )

    data class LocalCandidate(
        val contentUri: String,
        val rawTitle: String,
        val rawArtist: String,
        val rawAlbum: String? = null,
        val normTitleKey: String,
        val primaryArtistKey: String,
        val artistTokens: Set<String>,
        val versionModifiers: Set<String>,
        val codecLabel: String,
        val formatTier: LocalFormatTier,
        val qualityRank: Int,
        val sizeBytes: Long,
    )

    data class LocalOverrideSpec(
        val mode: String,
        val pinnedUri: String? = null,
    )

    data class LocalMatchWinner(
        val contentUri: String,
        val codecLabel: String,
        val formatTier: LocalFormatTier?,
        val isPinned: Boolean,
    )

    private val genericArtists = setOf(
        "",
        "unknown",
        "unknown artist",
        "<unknown>",
        "various artists",
        "various",
    )

    private val combiningMarksRegex = Regex("""\p{InCombiningDiacriticalMarks}+""")
    private val smartSingleQuotesRegex = Regex("""[‘’‚‛′`]""")
    private val smartDoubleQuotesRegex = Regex("""[“”„‟″]""")
    private val smartDashesRegex = Regex("""[‐‑‒–—―]""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val nonAlnumSpaceRegex = Regex("""[^a-z0-9\s]+""")
    private val trailingTopicRegex = Regex("""\s*-\s*topic\s*$""", RegexOption.IGNORE_CASE)
    private val trailingVevoRegex = Regex("""\s*vevo\s*$""", RegexOption.IGNORE_CASE)

    private val artistSplitRegex = Regex(
        """(?:\s*,\s*|\s*&\s*|\s*;\s*|\s*/\s*|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s*×\s*|\s+and\s+)""",
        RegexOption.IGNORE_CASE,
    )

    private val featuredInBracketsRegex = Regex(
        """[\(\[\{]\s*(?:feat\.?|ft\.?|with)\s+([^\)\]\}]*?)[\)\]\}]""",
        RegexOption.IGNORE_CASE,
    )
    private val featuredTrailingRegex = Regex(
        """\s+(?:feat\.?|ft\.?)\s+([^-–—\(\[\{]+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val versionSynonyms = listOf(
        Regex("""\bspeded\s+up\b""") to "sped up",
        Regex("""\bspeed\s+up\b""") to "sped up",
        Regex("""\ba\s+cappella\b""") to "acapella",
        Regex("""\b8\s*d\b""") to "8d",
    )

    // Longer multi-word phrases checked before single tokens to avoid partial overlap confusion.
    private val versionModifierPatterns: List<Pair<String, Regex>> = listOf(
        "radio edit" to Regex("""\bradio\s+edit\b"""),
        "sped up" to Regex("""\bsped\s+up\b"""),
        "slowed" to Regex("""\bslowed\b"""),
        "reverb" to Regex("""\breverb\b"""),
        "live" to Regex("""\blive\b"""),
        "remix" to Regex("""\bremix\b"""),
        "acoustic" to Regex("""\bacoustic\b"""),
        "instrumental" to Regex("""\binstrumental\b"""),
        "karaoke" to Regex("""\bkaraoke\b"""),
        "nightcore" to Regex("""\bnightcore\b"""),
        "8d" to Regex("""\b8d\b"""),
        "demo" to Regex("""\bdemo\b"""),
        "cover" to Regex("""\bcover\b"""),
        "mashup" to Regex("""\bmashup\b"""),
        "clean" to Regex("""\bclean\b"""),
        "unplugged" to Regex("""\bunplugged\b"""),
        "orchestral" to Regex("""\borchestral\b"""),
        "extended" to Regex("""\bextended\b"""),
        "acapella" to Regex("""\bacapella\b"""),
        "chopped" to Regex("""\bchopped\b"""),
        "mix" to Regex("""\bmix\b"""),
    )

    private val noisePhrasePatterns = listOf(
        Regex("""\bofficial\s+music\s+video\b"""),
        Regex("""\bofficial\s+lyric\s+video\b"""),
        Regex("""\bofficial\s+video\b"""),
        Regex("""\bofficial\s+audio\b"""),
        Regex("""\blyric\s+video\b"""),
        Regex("""\blyrics\b"""),
        Regex("""\bvisualizer\b"""),
        Regex("""\bdolby\s+atmos\b"""),
        Regex("""\batmos\b"""),
        Regex("""\bspatial\s+audio\b"""),
        Regex("""\b360\s+reality\s+audio\b"""),
        Regex("""\bhigh\s+resolution\b"""),
        Regex("""\bhi\s*[- ]?\s*res\b"""),
        Regex("""\b24\s*[- ]?\s*bit\b"""),
        Regex("""\blossless\b"""),
        Regex("""\bmaster\b"""),
        Regex("""\bmqa\b"""),
        Regex("""\bexplicit\b"""),
        Regex("""\bdeluxe\b"""),
        Regex("""\b(?:19|20)\d{2}\s*remaster(?:ed)?\b"""),
        Regex("""\bremastered\b"""),
        Regex("""\bremaster\b"""),
        Regex("""\baudio\b"""),
        Regex("""\bhd\b"""),
        Regex("""\b4k\b"""),
        Regex("""\bhq\b"""),
    )

    private val emptyBracketsRegex = Regex("""[\(\[\{][\s\-\+/,•|]*[\)\]\}]""")
    private val trailingDashVersionRegex = Regex("""\s*-\s*(?:remaster(?:ed)?|(?:19|20)\d{2}\s*remaster(?:ed)?|official\s+(?:audio|video)|dolby\s+atmos|atmos|spatial\s+audio|explicit|deluxe)\s*$""")

    fun tierOrder(
        preferred: LocalFormatTier,
        fallback: LocalFormatTier,
    ): List<LocalFormatTier> {
        val safeFallback = if (fallback == preferred) {
            LocalFormatTier.entries.first { it != preferred }
        } else {
            fallback
        }
        val third = LocalFormatTier.entries.first { it != preferred && it != safeFallback }
        return listOf(preferred, safeFallback, third)
    }

    fun reconcileFormatPriority(
        currentPreferred: LocalFormatTier,
        currentFallback: LocalFormatTier,
        newPreferred: LocalFormatTier,
    ): Pair<LocalFormatTier, LocalFormatTier> {
        if (newPreferred == currentFallback) {
            return newPreferred to currentPreferred
        }
        return newPreferred to currentFallback
    }

    fun normalizeMetadata(
        title: String,
        artist: String,
        album: String? = null,
    ): NormalizedMetadata {
        val preNormTitle = normalizeTextBase(title)
        val preNormAlbum = normalizeTextBase(album.orEmpty())

        // 1. Extract version modifiers FIRST (before stripping brackets / noise tags)
        val modifiers = extractVersionModifiers(preNormTitle) + extractVersionModifiers(preNormAlbum)

        // 2. Extract featured artists from title and remove them
        val extraArtistFragments = mutableListOf<String>()
        var workingTitle = featuredInBracketsRegex.replace(preNormTitle) { match ->
            extraArtistFragments += match.groupValues[1]
            " "
        }
        workingTitle = featuredTrailingRegex.replace(workingTitle) { match ->
            extraArtistFragments += match.groupValues[1]
            " "
        }

        // 3. Strip ignorable audio edition & noise tags
        workingTitle = stripNoiseTags(workingTitle)
        // Remove extracted version keywords inside brackets or trailing dashes after parity set is captured
        var cleanedTitle = workingTitle
        versionModifierPatterns.forEach { (_, regex) ->
            cleanedTitle = regex.replace(cleanedTitle, " ")
        }
        cleanedTitle = cleanedTitle
            .replace(emptyBracketsRegex, " ")
            .replace(nonAlnumSpaceRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
        val normTitleKey = cleanedTitle.ifBlank {
            preNormTitle.replace(nonAlnumSpaceRegex, " ").replace(multiSpaceRegex, " ").trim()
        }

        // 4. Normalize artists (including extracted feat. artists)
        val artistTokensOrdered = LinkedHashSet<String>()
        val allArtistRaw = buildList {
            add(artist)
            addAll(extraArtistFragments)
        }
        for (raw in allArtistRaw) {
            val cleaned = normalizeTextBase(raw)
                .replace(trailingTopicRegex, "")
                .replace(trailingVevoRegex, "")
                .trim()
            if (cleaned.isEmpty()) continue
            artistSplitRegex.split(cleaned).forEach { part ->
                val token = part
                    .replace(trailingTopicRegex, "")
                    .replace(trailingVevoRegex, "")
                    .replace(nonAlnumSpaceRegex, " ")
                    .replace(multiSpaceRegex, " ")
                    .trim()
                if (token.isNotEmpty() && token !in genericArtists) {
                    artistTokensOrdered += token
                }
            }
        }
        val primaryArtistKey = artistTokensOrdered.firstOrNull().orEmpty()

        // 5. Normalize album for tie-breaking
        val normAlbum = stripNoiseTags(preNormAlbum)
            .replace(emptyBracketsRegex, " ")
            .replace(nonAlnumSpaceRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()

        return NormalizedMetadata(
            normTitleKey = normTitleKey,
            normAlbum = normAlbum,
            primaryArtistKey = primaryArtistKey,
            artistTokens = artistTokensOrdered,
            versionModifiers = modifiers,
        )
    }

    private fun extractVersionModifiers(normalizedText: String): Set<String> {
        if (normalizedText.isBlank()) return emptySet()
        var text = normalizedText
        versionSynonyms.forEach { (regex, canonical) ->
            text = regex.replace(text, canonical)
        }
        val found = mutableSetOf<String>()
        for ((key, regex) in versionModifierPatterns) {
            if (regex.containsMatchIn(text)) {
                found += key
            }
        }
        return found
    }

    private fun stripNoiseTags(input: String): String {
        var text = input
        versionSynonyms.forEach { (regex, canonical) ->
            text = regex.replace(text, canonical)
        }
        noisePhrasePatterns.forEach { regex ->
            text = regex.replace(text, " ")
        }
        text = text.replace(trailingDashVersionRegex, " ")
        return text
    }

    internal fun normalizeTextBase(raw: String): String {
        if (raw.isBlank()) return ""
        val nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        val nfd = Normalizer.normalize(nfkc, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(nfd, "")
            .lowercase()
            .replace(smartSingleQuotesRegex, "'")
            .replace(smartDoubleQuotesRegex, "\"")
            .replace(smartDashesRegex, "-")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun isGenericOrBlankArtist(primaryArtistKey: String): Boolean =
        primaryArtistKey.trim().lowercase() in genericArtists

    /**
     * Normalized Levenshtein similarity in `0.0..1.0`.
     */
    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = max(a.length, b.length)
        val dist = levenshteinDistance(a, b)
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    fun selectBestMatch(
        query: RemoteTrackQuery,
        override: LocalOverrideSpec?,
        titlePassCandidates: List<LocalCandidate>,
        artistPassCandidates: List<LocalCandidate> = emptyList(),
        preferredFormatTier: LocalFormatTier = LocalFormatTier.ATMOS,
        fallbackFormatTier: LocalFormatTier = LocalFormatTier.LOSSLESS,
        pinnedCandidate: LocalCandidate? = null,
    ): LocalMatchWinner? {
        // 1. Override precedence (O(1))
        if (override != null) {
            when (override.mode) {
                OVERRIDE_IGNORE -> return null
                OVERRIDE_PIN -> {
                    val uri = override.pinnedUri?.takeIf { it.isNotBlank() } ?: return null
                    return LocalMatchWinner(
                        contentUri = uri,
                        codecLabel = pinnedCandidate?.codecLabel.orEmpty(),
                        formatTier = pinnedCandidate?.formatTier,
                        isPinned = true,
                    )
                }
            }
        }

        // 2. Normalize YouTube metadata & guard against generic/blank artists
        val ytNorm = normalizeMetadata(query.title, query.artist, query.album)
        if (ytNorm.normTitleKey.isBlank() || isGenericOrBlankArtist(ytNorm.primaryArtistKey)) {
            return null
        }

        // 3. Pass 1 (exact normalized title), Pass 2 (artist fallback >= 0.90 title similarity)
        val rawPool = if (titlePassCandidates.isNotEmpty()) {
            titlePassCandidates
        } else {
            artistPassCandidates.filter { candidate ->
                similarity(candidate.normTitleKey, ytNorm.normTitleKey) >= 0.90
            }
        }
        if (rawPool.isEmpty()) return null

        // 4. Hard rejection gates (NO duration gating anywhere!)
        val passing = rawPool.filter { candidate ->
            if (isGenericOrBlankArtist(candidate.primaryArtistKey)) return@filter false
            if (candidate.versionModifiers != ytNorm.versionModifiers) return@filter false
            val artistOverlap = ytNorm.primaryArtistKey in candidate.artistTokens ||
                similarity(candidate.primaryArtistKey, ytNorm.primaryArtistKey) >= 0.90
            artistOverlap
        }
        if (passing.isEmpty()) return null

        // 5. Configurable 3-tier format tie-breaker -> album match -> qualityRank -> sizeBytes
        val orderedTiers = tierOrder(preferredFormatTier, fallbackFormatTier)
        val winner = passing.minWithOrNull(
            compareBy<LocalCandidate>(
                { orderedTiers.indexOf(it.formatTier).let { idx -> if (idx >= 0) idx else Int.MAX_VALUE } },
                { candidate ->
                    val candAlbum = candidate.rawAlbum?.let {
                        normalizeMetadata("", "", it).normAlbum
                    }.orEmpty()
                    if (ytNorm.normAlbum.isNotEmpty() && candAlbum == ytNorm.normAlbum) 0 else 1
                },
                { -it.qualityRank },
                { -it.sizeBytes },
            ),
        ) ?: return null

        return LocalMatchWinner(
            contentUri = winner.contentUri,
            codecLabel = winner.codecLabel,
            formatTier = winner.formatTier,
            isPinned = false,
        )
    }

    fun LocalTrackEntity.toCandidate(): LocalCandidate = LocalCandidate(
        contentUri = contentUri,
        rawTitle = rawTitle,
        rawArtist = rawArtist,
        rawAlbum = rawAlbum,
        normTitleKey = normTitleKey,
        primaryArtistKey = primaryArtistKey,
        artistTokens = artistTokensCsv.split(',').filterTo(mutableSetOf()) { it.isNotBlank() },
        versionModifiers = versionModifiersCsv.split(',').filterTo(mutableSetOf()) { it.isNotBlank() },
        codecLabel = codecLabel,
        formatTier = LocalFormatTier.entries.firstOrNull { it.id == formatTier } ?: LocalFormatTier.LOSSY,
        qualityRank = qualityRank,
        sizeBytes = sizeBytes,
    )
}
