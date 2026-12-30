package com.noah060315.oneuimusic.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "oneui_music_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val audioQuality: PreferredAudioQuality = PreferredAudioQuality.HIGH,
    val songVersionsOnly: Boolean = false,
    val homeRowOrderMode: HomeRowOrderMode = HomeRowOrderMode.AUTOMATIC,
    val homeRowOrder: List<String> = emptyList(),
    val blurConfig: SamsungBlurConfig = SamsungBlurConfig(),
    val likedTracks: List<Track> = emptyList(),
    val dislikedTrackIds: Set<String> = emptySet(),
    val recentTracks: List<Track> = emptyList(),
)

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val SONG_VERSIONS_ONLY = booleanPreferencesKey("song_versions_only")
        val HOME_ROW_ORDER_MODE = stringPreferencesKey("home_row_order_mode")
        val HOME_ROW_ORDER = stringPreferencesKey("home_row_order")
        val BLUR_CONFIG = stringPreferencesKey("blur_config")
        val LIKED_TRACKS = stringPreferencesKey("liked_tracks")
        val DISLIKED_TRACK_IDS = stringPreferencesKey("disliked_track_ids")
        val RECENT_TRACKS = stringPreferencesKey("recent_tracks")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            runCatching { ThemeMode.valueOf(name) }.getOrNull()
        } ?: ThemeMode.DARK

        val quality = prefs[Keys.AUDIO_QUALITY]?.let { name ->
            runCatching { PreferredAudioQuality.valueOf(name) }.getOrNull()
        } ?: PreferredAudioQuality.HIGH

        val songVersionsOnly = prefs[Keys.SONG_VERSIONS_ONLY] ?: false

        val rowOrderMode = prefs[Keys.HOME_ROW_ORDER_MODE]?.let { name ->
            runCatching { HomeRowOrderMode.valueOf(name) }.getOrNull()
        } ?: HomeRowOrderMode.AUTOMATIC

        val rowOrder = prefs[Keys.HOME_ROW_ORDER]?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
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

        UserPreferences(
            themeMode = theme,
            audioQuality = quality,
            songVersionsOnly = songVersionsOnly,
            homeRowOrderMode = rowOrderMode,
            homeRowOrder = rowOrder,
            blurConfig = blurConfig,
            likedTracks = liked,
            dislikedTrackIds = dislikedIds,
            recentTracks = recent,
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

    suspend fun setHomeRowOrderMode(mode: HomeRowOrderMode) {
        context.dataStore.edit { it[Keys.HOME_ROW_ORDER_MODE] = mode.name }
    }

    suspend fun setHomeRowOrder(order: List<String>) {
        context.dataStore.edit { it[Keys.HOME_ROW_ORDER] = json.encodeToString(order.distinct()) }
    }

    suspend fun setBlurConfig(config: SamsungBlurConfig) {
        context.dataStore.edit { it[Keys.BLUR_CONFIG] = json.encodeToString(config) }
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

    private companion object {
        const val MAX_RECENTS = 30
    }
}
