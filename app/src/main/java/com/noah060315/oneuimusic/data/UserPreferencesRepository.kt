package com.noah060315.oneuimusic.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "oneui_music_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val audioQuality: PreferredAudioQuality = PreferredAudioQuality.HIGH,
    val likedTracks: List<Track> = emptyList(),
    val recentTracks: List<Track> = emptyList(),
)

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val LIKED_TRACKS = stringPreferencesKey("liked_tracks")
        val RECENT_TRACKS = stringPreferencesKey("recent_tracks")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { name ->
            runCatching { ThemeMode.valueOf(name) }.getOrNull()
        } ?: ThemeMode.DARK

        val quality = prefs[Keys.AUDIO_QUALITY]?.let { name ->
            runCatching { PreferredAudioQuality.valueOf(name) }.getOrNull()
        } ?: PreferredAudioQuality.HIGH

        val liked = prefs[Keys.LIKED_TRACKS]?.let { raw ->
            runCatching { json.decodeFromString<List<Track>>(raw) }.getOrNull()
        }.orEmpty()

        val recent = prefs[Keys.RECENT_TRACKS]?.let { raw ->
            runCatching { json.decodeFromString<List<Track>>(raw) }.getOrNull()
        }.orEmpty()

        UserPreferences(
            themeMode = theme,
            audioQuality = quality,
            likedTracks = liked,
            recentTracks = recent,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAudioQuality(quality: PreferredAudioQuality) {
        context.dataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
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
            prefs[Keys.LIKED_TRACKS] = json.encodeToString(updated.take(200))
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
