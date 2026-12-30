package com.noah060315.oneuimusic.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.noah060315.oneuimusic.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class LocalLibraryState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val errorMessage: String? = null,
)

/**
 * Pure helper mapping audio MIME types/extensions to concise quality labels.
 */
object LocalAudioFormatMapper {
    fun qualityLabelForMimeType(mimeType: String?, displayName: String? = null): String {
        val mime = mimeType?.lowercase().orEmpty()
        val ext = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when {
            mime.contains("eac3-joc") || ext == "ec3" -> "ATMOS"
            mime.contains("flac") || ext == "flac" -> "FLAC"
            mime.contains("alac") || ext == "alac" -> "ALAC"
            mime.contains("wav") || mime.contains("x-wav") || ext == "wav" -> "WAV"
            mime.contains("aiff") || ext == "aiff" -> "AIFF"
            mime.contains("dsd") || mime.contains("dsf") || ext == "dsf" || ext == "dff" -> "DSD"
            mime.contains("opus") || ext == "opus" -> "Opus"
            mime.contains("ogg") || mime.contains("vorbis") || ext == "ogg" -> "OGG"
            mime.contains("mp4") || mime.contains("aac") || ext == "m4a" || ext == "aac" -> "AAC"
            mime.contains("mpeg") || ext == "mp3" -> "MP3"
            else -> "Device Audio"
        }
    }

    fun isAtmosMimeType(mimeType: String?): Boolean {
        val mime = mimeType?.lowercase().orEmpty()
        return mime.contains("eac3-joc") || mime.contains("ec-3") || mime.contains("ac-4")
    }
}

/**
 * Reads on-device music files through [MediaStore.Audio.Media] using audio-only runtime
 * permission (`READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` on API 26–32).
 */
class LocalMusicRepository(private val context: Context) {
    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(
        LocalLibraryState(hasPermission = hasAudioPermission(appContext)),
    )
    val state: StateFlow<LocalLibraryState> = _state.asStateFlow()

    suspend fun refresh() {
        val granted = hasAudioPermission(appContext)
        if (!granted) {
            _state.value = LocalLibraryState(hasPermission = false, isLoading = false, tracks = emptyList())
            return
        }
        _state.value = _state.value.copy(hasPermission = true, isLoading = true, errorMessage = null)
        val result = withContext(Dispatchers.IO) {
            runCatching { queryDeviceMusic() }
        }
        result.onSuccess { tracks ->
            _state.value = LocalLibraryState(
                hasPermission = true,
                isLoading = false,
                tracks = tracks,
                errorMessage = null,
            )
        }.onFailure { err ->
            _state.value = LocalLibraryState(
                hasPermission = true,
                isLoading = false,
                tracks = emptyList(),
                errorMessage = err.message ?: "Unable to read local audio files",
            )
        }
    }

    private fun queryDeviceMusic(): List<Track> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        val results = mutableListOf<Track>()
        appContext.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val durationMs = cursor.getLong(durationCol)
                val rawTitle = cursor.getString(titleCol)?.trim().orEmpty()
                val rawName = cursor.getString(nameCol)?.trim().orEmpty()
                val title = rawTitle.ifBlank { rawName.substringBeforeLast('.') }.ifBlank { "Untitled track" }
                val rawArtist = cursor.getString(artistCol)?.trim().orEmpty()
                val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown artist" else rawArtist
                val rawAlbum = cursor.getString(albumCol)?.trim().orEmpty()
                val album = rawAlbum.takeIf { it.isNotBlank() && it != "<unknown>" }
                val albumId = cursor.getLong(albumIdCol)
                val mimeType = cursor.getString(mimeCol)

                val contentUri = ContentUris.withAppendedId(collection, id)
                val artUri = if (albumId > 0L) ContentUris.withAppendedId(albumArtBase, albumId).toString() else null

                results += Track(
                    id = "local_$id",
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId.takeIf { it > 0L }?.toString(),
                    thumbnailUrl = artUri,
                    durationSeconds = (durationMs / 1000L).toInt().takeIf { it > 0 },
                    qualityLabel = LocalAudioFormatMapper.qualityLabelForMimeType(mimeType, rawName),
                    isDolbyAtmos = LocalAudioFormatMapper.isAtmosMimeType(mimeType),
                    localUri = contentUri.toString(),
                    mimeType = mimeType,
                )
            }
        }
        return results
    }

    companion object {
        fun requiredPermission(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        fun hasAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, requiredPermission()) ==
                PackageManager.PERMISSION_GRANTED

        fun isMediaStoreUriValid(context: Context, uriString: String): Boolean {
            if (uriString.isBlank()) return false
            val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
            if (!uri.scheme.equals("content", ignoreCase = true)) return false
            return runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns._ID),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    cursor.moveToFirst()
                } ?: false
            }.getOrDefault(false)
        }
    }
}
