package com.noah060315.oneuimusic.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.noah060315.oneuimusic.data.local.LocalTrackMatcher
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.LocalFormatTier
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.player.AudioEffectsConfig
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "oneui_music_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val audioQuality: PreferredAudioQuality = PreferredAudioQuality.HIGH,
    val songVersionsOnly: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val backgroundPlaybackEnabled: Boolean = true,
    val lockScreenPlayerEnabled: Boolean = true,
    val audioEffectsConfig: AudioEffectsConfig = AudioEffectsConfig(),
    val homeRowOrderMode: HomeRowOrderMode = HomeRowOrderMode.AUTOMATIC,
    val homeRowOrder: List<String> = emptyList(),
    val hiddenHomeRows: Set<String> = emptySet(),
    val blurConfig: SamsungBlurConfig = SamsungBlurConfig(),
    val likedTracks: List<Track> = emptyList(),
    val dislikedTrackIds: Set<String> = emptySet(),
    val recentTracks: List<Track> = emptyList(),
    val enableLocalResolver: Boolean = true,
    val localResolverDryRun: Boolean = false,
    val preferredFormatTier: LocalFormatTier = LocalFormatTier.ATMOS,
    val fallbackFormatTier: LocalFormatTier = LocalFormatTier.LOSSLESS,
    val syncLocalPlaysToYouTube: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val SONG_VERSIONS_ONLY = booleanPreferencesKey("song_versions_only")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val BACKGROUND_PLAYBACK_ENABLED = booleanPreferencesKey("background_playback_enabled")
        val LOCK_SCREEN_PLAYER_ENABLED = booleanPreferencesKey("lock_screen_player_enabled")
        val AUDIO_EFFECTS_CONFIG = stringPreferencesKey("audio_effects_config")
        val HOME_ROW_ORDER_MODE = stringPreferencesKey("home_row_order_mode")
        val HOME_ROW_ORDER = stringPreferencesKey("home_row_order")
        val HIDDEN_HOME_ROWS = stringPreferencesKey("hidden_home_rows")
        val BLUR_CONFIG = stringPreferencesKey("blur_config")
        val LIKED_TRACKS = stringPreferencesKey("liked_tracks")
        val DISLIKED_TRACK_IDS = stringPreferencesKey("disliked_track_ids")
        val RECENT_TRACKS = stringPreferencesKey("recent_tracks")
        val PLAYBACK_STATE = stringPreferencesKey("playback_state")
        val ENABLE_LOCAL_RESOLVER = booleanPreferencesKey("enable_local_resolver")
        val LOCAL_RESOLVER_DRY_RUN = booleanPreferencesKey("local_resolver_dry_run")
        val PREFERRED_FORMAT_TIER = stringPreferencesKey("preferred_format_tier")
        val FALLBACK_FORMAT_TIER = stringPreferencesKey("fallback_format_tier")
        val SYNC_LOCAL_PLAYS_TO_YOUTUBE = booleanPreferencesKey("sync_local_plays_to_youtube")
    }

    private val safePreferencesData: Flow<Preferences> = context.dataStore.data.catch { err ->
        if (err is IOException) {
            emit(emptyPreferences())
        } else {
            throw err
        }
    }

    val preferences: Flow<UserPreferences> = safePreferencesData.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            runCatching { ThemeMode.valueOf(name) }.getOrNull()
        } ?: ThemeMode.DARK

        val quality = prefs[Keys.AUDIO_QUALITY]?.let { name ->
            runCatching { PreferredAudioQuality.valueOf(name) }.getOrNull()
        } ?: PreferredAudioQuality.HIGH

        val songVersionsOnly = prefs[Keys.SONG_VERSIONS_ONLY] ?: false
        val autoplayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true
        val backgroundPlaybackEnabled = prefs[Keys.BACKGROUND_PLAYBACK_ENABLED] ?: true
        val lockScreenPlayerEnabled = prefs[Keys.LOCK_SCREEN_PLAYER_ENABLED] ?: true

        val audioEffectsConfig = prefs[Keys.AUDIO_EFFECTS_CONFIG]?.let { raw ->
            runCatching { json.decodeFromString<AudioEffectsConfig>(raw) }.getOrNull()
        } ?: AudioEffectsConfig()

        val rowOrderMode = prefs[Keys.HOME_ROW_ORDER_MODE]?.let { name ->
            runCatching { HomeRowOrderMode.valueOf(name) }.getOrNull()
        } ?: HomeRowOrderMode.AUTOMATIC

        val rowOrder = prefs[Keys.HOME_ROW_ORDER]?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
        }.orEmpty()

        val hiddenHomeRows = prefs[Keys.HIDDEN_HOME_ROWS]?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw).toSet() }.getOrNull()
        }.orEmpty()

        val blurConfig = prefs[Keys.BLUR_CONFIG]?.let { raw ->
            runCatching { json.decodeFromString<SamsungBlurConfig>(raw) }.getOrNull()
        } ?: SamsungBlurConfig()

        val liked = prefs[Keys.LIKED_TRACKS]?.let { raw ->
            runCatching { json.decodeFromString<List<Track>>(raw) }.getOrNull()
        }.orEmpty()

        val dislikedIds = prefs[Keys.DISLIKED_TRACK_IDS]?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw).toSet() }.getOrNull()
        }.orEmpty()

        val recent = prefs[Keys.RECENT_TRACKS]?.let { raw ->
            runCatching { json.decodeFromString<List<Track>>(raw) }.getOrNull()
        }.orEmpty()

        val enableLocalResolver = prefs[Keys.ENABLE_LOCAL_RESOLVER] ?: true
        val localResolverDryRun = prefs[Keys.LOCAL_RESOLVER_DRY_RUN] ?: false
        val preferredTier = prefs[Keys.PREFERRED_FORMAT_TIER]?.let { raw ->
            LocalFormatTier.entries.firstOrNull { it.id == raw || it.name == raw }
        } ?: LocalFormatTier.ATMOS
        val rawFallbackTier = prefs[Keys.FALLBACK_FORMAT_TIER]?.let { raw ->
            LocalFormatTier.entries.firstOrNull { it.id == raw || it.name == raw }
        } ?: LocalFormatTier.LOSSLESS
        val fallbackTier = if (rawFallbackTier == preferredTier) {
            LocalFormatTier.entries.first { it != preferredTier }
        } else {
            rawFallbackTier
        }
        val syncLocalPlaysToYouTube = prefs[Keys.SYNC_LOCAL_PLAYS_TO_YOUTUBE] ?: true

        UserPreferences(
            themeMode = theme,
            audioQuality = quality,
            songVersionsOnly = songVersionsOnly,
            autoplayEnabled = autoplayEnabled,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
            lockScreenPlayerEnabled = lockScreenPlayerEnabled,
            audioEffectsConfig = audioEffectsConfig,
            homeRowOrderMode = rowOrderMode,
            homeRowOrder = rowOrder,
            hiddenHomeRows = hiddenHomeRows,
            blurConfig = blurConfig,
            likedTracks = liked,
            dislikedTrackIds = dislikedIds,
            recentTracks = recent,
            enableLocalResolver = enableLocalResolver,
            localResolverDryRun = localResolverDryRun,
            preferredFormatTier = preferredTier,
            fallbackFormatTier = fallbackTier,
            syncLocalPlaysToYouTube = syncLocalPlaysToYouTube,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAudioQuality(quality: PreferredAudioQuality) {
        context.dataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setSongVersionsOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SONG_VERSIONS_ONLY] = enabled }
    }

    suspend fun setAutoplayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled }
    }

    suspend fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_PLAYBACK_ENABLED] = enabled }
    }

    suspend fun setLockScreenPlayerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_SCREEN_PLAYER_ENABLED] = enabled }
    }

    suspend fun setAudioEffectsConfig(config: AudioEffectsConfig) {
        context.dataStore.edit { it[Keys.AUDIO_EFFECTS_CONFIG] = json.encodeToString(config) }
    }

    suspend fun setHomeRowOrderMode(mode: HomeRowOrderMode) {
        context.dataStore.edit { it[Keys.HOME_ROW_ORDER_MODE] = mode.name }
    }

    suspend fun setHomeRowOrder(order: List<String>) {
        context.dataStore.edit { it[Keys.HOME_ROW_ORDER] = json.encodeToString(order.distinct()) }
    }

    suspend fun setHiddenHomeRows(hiddenKeys: Set<String>) {
        context.dataStore.edit { it[Keys.HIDDEN_HOME_ROWS] = json.encodeToString(hiddenKeys.sorted()) }
    }

    suspend fun setBlurConfig(config: SamsungBlurConfig) {
        context.dataStore.edit { it[Keys.BLUR_CONFIG] = json.encodeToString(config) }
    }

    suspend fun setEnableLocalResolver(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_LOCAL_RESOLVER] = enabled }
    }

    suspend fun setLocalResolverDryRun(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCAL_RESOLVER_DRY_RUN] = enabled }
    }

    suspend fun setPreferredFormatTier(newPreferred: LocalFormatTier) {
        context.dataStore.edit { prefs ->
            val currentPreferred = prefs[Keys.PREFERRED_FORMAT_TIER]?.let { raw ->
                LocalFormatTier.entries.firstOrNull { it.id == raw || it.name == raw }
            } ?: LocalFormatTier.ATMOS
            val currentFallback = prefs[Keys.FALLBACK_FORMAT_TIER]?.let { raw ->
                LocalFormatTier.entries.firstOrNull { it.id == raw || it.name == raw }
            } ?: LocalFormatTier.LOSSLESS
            val (nextPreferred, nextFallback) = LocalTrackMatcher.reconcileFormatPriority(
                currentPreferred = currentPreferred,
                currentFallback = currentFallback,
                newPreferred = newPreferred,
            )
            prefs[Keys.PREFERRED_FORMAT_TIER] = nextPreferred.id
            prefs[Keys.FALLBACK_FORMAT_TIER] = nextFallback.id
        }
    }

    suspend fun setFallbackFormatTier(newFallback: LocalFormatTier) {
        context.dataStore.edit { prefs ->
            val currentPreferred = prefs[Keys.PREFERRED_FORMAT_TIER]?.let { raw ->
                LocalFormatTier.entries.firstOrNull { it.id == raw || it.name == raw }
            } ?: LocalFormatTier.ATMOS
            val safeFallback = if (newFallback == currentPreferred) {
                LocalFormatTier.entries.first { it != currentPreferred }
            } else {
                newFallback
            }
            prefs[Keys.FALLBACK_FORMAT_TIER] = safeFallback.id
        }
    }

    suspend fun setSyncLocalPlaysToYouTube(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SYNC_LOCAL_PLAYS_TO_YOUTUBE] = enabled }
    }

    suspend fun toggleLiked(track: Track) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.LIKED_TRACKS]?.let { raw ->
                runCatching { json.decodeFromString<List<Track>>(raw) }.getOrNull()
            }.orEmpty()
            val updated = if (current.any { it.id == track.id }) {
                current.filterNot { it.id == track.id }
            } else {
                listOf(track) + current
            }
            prefs[Keys.LIKED_TRACKS] = json.encodeToString(updated.take(500))
        }
    }

    suspend fun setTrackDisliked(videoId: String, disliked: Boolean) {
        if (videoId.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DISLIKED_TRACK_IDS]?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw).toMutableSet() }.getOrNull()
            } ?: mutableSetOf()
            if (disliked) {
                current.add(videoId)
            } else {
                current.remove(videoId)
            }
            prefs[Keys.DISLIKED_TRACK_IDS] = json.encodeToString(current.toList().takeLast(500))
        }
    }

    suspend fun recordRecent(track: Track) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_TRACKS]?.let { raw ->
                runCatching { json.decodeFromString<List<Track>>(raw) }.getOrNull()
            }.orEmpty()
            val updated = (listOf(track) + current.filterNot { it.id == track.id }).take(MAX_RECENTS)
            prefs[Keys.RECENT_TRACKS] = json.encodeToString(updated)
        }
    }

    suspend fun loadPlaybackState(): com.noah060315.oneuimusic.data.model.PersistedPlaybackState? {
        val raw = safePreferencesData.map { it[Keys.PLAYBACK_STATE] }.first() ?: return null
        return runCatching {
            json.decodeFromString<com.noah060315.oneuimusic.data.model.PersistedPlaybackState>(raw)
        }.getOrNull()
    }

    suspend fun savePlaybackState(state: com.noah060315.oneuimusic.data.model.PersistedPlaybackState) {
        val trimmed = com.noah060315.oneuimusic.player.PlaybackStateRestorer.trimForPersistence(state)
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_STATE] = json.encodeToString(trimmed)
        }
    }

    suspend fun clearPlaybackState() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PLAYBACK_STATE)
        }
    }

    private companion object {
        const val MAX_RECENTS = 30
    }
}
