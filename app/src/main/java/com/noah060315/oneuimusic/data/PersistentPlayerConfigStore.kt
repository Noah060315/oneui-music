package com.noah060315.oneuimusic.data

import android.content.Context
import com.metrolist.innertubex.cipher.PlayerConfigRepository

/**
 * Disk-backed [PlayerConfigRepository] and public signed-out player bootstrap snapshot store.
 * Reads are served from `@Volatile` in-memory fields so stream resolution never blocks on disk I/O;
 * writes update memory immediately and persist asynchronously via `SharedPreferences.apply()`.
 * Stores only public Faraday config metadata and the signed-out player bootstrap (no cookies or account data).
 */
class PersistentPlayerConfigRepository(context: Context) : PlayerConfigRepository {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val enabled: Boolean = true
    override val defaultSourceUrl: String = DEFAULT_FARADAY_URL
    override val sourceUrl: String = DEFAULT_FARADAY_URL

    @Volatile
    private var _cachedJson: String = prefs.getString(KEY_CACHED_JSON, "").orEmpty()

    @Volatile
    private var _cachedAtMs: Long = prefs.getLong(KEY_CACHED_AT_MS, 0L)

    @Volatile
    private var _cachedSourceUrl: String = prefs.getString(KEY_CACHED_SOURCE_URL, "").orEmpty()

    @Volatile
    private var _cachedEtag: String = prefs.getString(KEY_CACHED_ETAG, "").orEmpty()

    @Volatile
    private var _playerBootstrap: String? = prefs.getString(KEY_PLAYER_BOOTSTRAP, null)

    override var cachedJson: String
        get() = _cachedJson
        set(value) {
            _cachedJson = value
            prefs.edit().putString(KEY_CACHED_JSON, value).apply()
        }

    override var cachedAtMs: Long
        get() = _cachedAtMs
        set(value) {
            _cachedAtMs = value
            prefs.edit().putLong(KEY_CACHED_AT_MS, value).apply()
        }

    override var cachedSourceUrl: String
        get() = _cachedSourceUrl
        set(value) {
            _cachedSourceUrl = value
            prefs.edit().putString(KEY_CACHED_SOURCE_URL, value).apply()
        }

    override var cachedEtag: String
        get() = _cachedEtag
        set(value) {
            _cachedEtag = value
            prefs.edit().putString(KEY_CACHED_ETAG, value).apply()
        }

    fun readPlayerBootstrap(): String? = _playerBootstrap

    fun writePlayerBootstrap(value: String) {
        _playerBootstrap = value
        prefs.edit().putString(KEY_PLAYER_BOOTSTRAP, value).apply()
    }

    companion object {
        private const val PREFS_NAME = "oneui_music_player_config"
        private const val KEY_CACHED_JSON = "cached_json"
        private const val KEY_CACHED_AT_MS = "cached_at_ms"
        private const val KEY_CACHED_SOURCE_URL = "cached_source_url"
        private const val KEY_CACHED_ETAG = "cached_etag"
        private const val KEY_PLAYER_BOOTSTRAP = "player_bootstrap_snapshot"
        const val DEFAULT_FARADAY_URL =
            "https://raw.githubusercontent.com/MetrolistGroup/faraday/master/registry/player_configs.json"
    }
}
