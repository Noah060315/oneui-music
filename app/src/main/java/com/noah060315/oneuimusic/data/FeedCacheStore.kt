package com.noah060315.oneuimusic.data

import android.content.Context
import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.HomeFeedData
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists the last real loaded Home and Discover feeds in app-private storage
 * so cold launches restore the user's last actual status instead of placeholder cards.
 */
class FeedCacheStore(context: Context) {
    private val cacheDir = File(context.applicationContext.filesDir, "feed_cache").apply {
        mkdirs()
    }
    private val homeFile = File(cacheDir, "home_last_status.json")
    private val discoverFile = File(cacheDir, "discover_last_status.json")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun loadHome(): HomeFeedData? = runCatching {
        if (!homeFile.exists()) return null
        val parsed = json.decodeFromString<HomeFeedData>(homeFile.readText(Charsets.UTF_8))
        parsed.takeIf { it.hasContent }?.copy(isLoadingMore = false)
    }.getOrNull()

    fun saveHome(feed: HomeFeedData) {
        if (!feed.hasContent) return
        val sanitized = feed.copy(isLoadingMore = false)
        writeAtomically(homeFile, json.encodeToString(sanitized))
    }

    fun loadDiscover(): DiscoverFeedData? = runCatching {
        if (!discoverFile.exists()) return null
        val parsed = json.decodeFromString<DiscoverFeedData>(discoverFile.readText(Charsets.UTF_8))
        parsed.takeIf { it.hasContent }
    }.getOrNull()

    fun saveDiscover(feed: DiscoverFeedData) {
        if (!feed.hasContent) return
        writeAtomically(discoverFile, json.encodeToString(feed))
    }

    fun clearAll() {
        runCatching { homeFile.delete() }
        runCatching { discoverFile.delete() }
    }

    private fun writeAtomically(target: File, content: String) {
        runCatching {
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeText(content, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                temp.delete()
            }
        }
    }
}
