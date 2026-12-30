package com.noah060315.oneuimusic.data.local

import android.content.ContentUris
import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.MediaStore
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.model.LocalFormatTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LocalIndexerStatus(
    val isScanning: Boolean = false,
    val indexedCount: Int = 0,
    val lastScannedAtMs: Long = 0L,
)

/**
 * Resource-efficient incremental delta indexer for MediaStore audio files.
 * Runs strictly on Dispatchers.IO with THREAD_PRIORITY_BACKGROUND and inspects headers
 * via MediaExtractor ONLY for newly added or modified files.
 */
class LocalLibraryIndexer(
    context: Context,
    private val dao: LocalResolverDao,
) {
    private val appContext = context.applicationContext
    private val syncMutex = Mutex()

    private val _status = MutableStateFlow(LocalIndexerStatus())
    val status: StateFlow<LocalIndexerStatus> = _status.asStateFlow()

    suspend fun syncIncremental(): Result<Int> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            if (!LocalMusicRepository.hasAudioPermission(appContext)) {
                val count = runCatching { dao.countTracks() }.getOrDefault(0)
                _status.value = LocalIndexerStatus(isScanning = false, indexedCount = count)
                return@withContext Result.success(count)
            }
            _status.value = _status.value.copy(isScanning = true)
            runCatching {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                val existing = dao.getAllSyncSnapshots().associateBy { it.mediaStoreId }
                val seenIds = HashSet<Long>(existing.size)
                val upserts = mutableListOf<LocalTrackEntity>()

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
                    MediaStore.Audio.Media.MIME_TYPE,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.SIZE,
                )
                val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

                appContext.contentResolver.query(collection, projection, selection, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val dateModified = cursor.getLong(modCol)
                        val sizeBytes = cursor.getLong(sizeCol)
                        seenIds += id

                        val prev = existing[id]
                        if (prev != null && prev.dateModifiedSec == dateModified && prev.sizeBytes == sizeBytes) {
                            // Unchanged file: skip normalization and codec inspection completely
                            continue
                        }

                        val rawName = cursor.getString(nameCol)?.trim().orEmpty()
                        val rawTitle = cursor.getString(titleCol)?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?: rawName.substringBeforeLast('.')
                        val rawArtist = cursor.getString(artistCol)?.trim().orEmpty()
                        val rawAlbum = cursor.getString(albumCol)?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        val storeMime = cursor.getString(mimeCol)?.trim().orEmpty()
                        val contentUri = ContentUris.withAppendedId(collection, id)

                        val inspected = inspectAudioFormat(contentUri, storeMime, rawName)
                        val norm = LocalTrackMatcher.normalizeMetadata(
                            title = rawTitle,
                            artist = if (rawArtist == "<unknown>") "" else rawArtist,
                            album = rawAlbum,
                        )
                        upserts += LocalTrackEntity(
                            mediaStoreId = id,
                            contentUri = contentUri.toString(),
                            rawTitle = rawTitle,
                            rawArtist = rawArtist,
                            rawAlbum = rawAlbum,
                            normTitleKey = norm.normTitleKey,
                            primaryArtistKey = norm.primaryArtistKey,
                            artistTokensCsv = norm.artistTokens.joinToString(","),
                            versionModifiersCsv = norm.versionModifiers.sorted().joinToString(","),
                            mimeType = inspected.mimeType,
                            codecLabel = inspected.codecLabel,
                            formatTier = inspected.tier.id,
                            qualityRank = inspected.qualityRank,
                            dateModifiedSec = dateModified,
                            sizeBytes = sizeBytes,
                        )
                    }
                }

                val deletedIds = existing.keys.filter { it !in seenIds }
                dao.applySyncDelta(upserts = upserts, deletedIds = deletedIds)
                val totalCount = dao.countTracks()
                _status.value = LocalIndexerStatus(
                    isScanning = false,
                    indexedCount = totalCount,
                    lastScannedAtMs = System.currentTimeMillis(),
                )
                totalCount
            }.onFailure {
                val count = runCatching { dao.countTracks() }.getOrDefault(0)
                _status.value = _status.value.copy(isScanning = false, indexedCount = count)
            }
        }
    }

    private data class InspectedFormat(
        val mimeType: String,
        val codecLabel: String,
        val tier: LocalFormatTier,
        val qualityRank: Int,
    )

    private fun inspectAudioFormat(
        uri: Uri,
        fallbackMime: String,
        displayName: String,
    ): InspectedFormat {
        var mime = fallbackMime.lowercase()
        var channelCount = 2
        var sampleRate = 0
        var bitrateBps = 0
        var bitDepth = 16

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(appContext, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME)?.lowercase().orEmpty()
                if (trackMime.startsWith("audio/")) {
                    mime = trackMime
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        bitrateBps = format.getInteger(MediaFormat.KEY_BIT_RATE)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        bitDepth = when (format.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
                            else -> 16
                        }
                    }
                    break
                }
            }
        } catch (_: Exception) {
            // Fall back to MediaStore MIME / file extension cleanly.
        } finally {
            runCatching { extractor.release() }.getOrNull()
        }

        val ext = displayName.substringAfterLast('.', "").lowercase()
        val (tier, codecLabel) = classifyCodec(mime, ext, channelCount)
        val bitrateKbps = (bitrateBps / 1000).coerceAtLeast(0)
        val qualityRank = (channelCount.coerceAtMost(8) * 10_000) +
            (bitDepth.coerceAtMost(32) * 100) +
            (sampleRate / 1000).coerceAtLeast(0) +
            bitrateKbps.coerceAtMost(9_999)

        return InspectedFormat(
            mimeType = mime.ifBlank { fallbackMime },
            codecLabel = codecLabel,
            tier = tier,
            qualityRank = qualityRank,
        )
    }

    private fun classifyCodec(mime: String, ext: String, channelCount: Int): Pair<LocalFormatTier, String> {
        val m = mime.lowercase()
        return when {
            m.contains("eac3-joc") || m == "audio/ac4" || m == "audio/ac-4" ||
                ((m.contains("eac3") || m.contains("ec-3")) && channelCount > 2) ->
                LocalFormatTier.ATMOS to "ATMOS"
            m.contains("flac") || ext == "flac" -> LocalFormatTier.LOSSLESS to "FLAC"
            m.contains("alac") || ext == "alac" -> LocalFormatTier.LOSSLESS to "ALAC"
            m.contains("wav") || m.contains("x-wav") || m.contains("raw") || ext == "wav" -> LocalFormatTier.LOSSLESS to "WAV"
            m.contains("aiff") || ext == "aiff" -> LocalFormatTier.LOSSLESS to "AIFF"
            m.contains("wavpack") || ext == "wv" -> LocalFormatTier.LOSSLESS to "WV"
            m.contains("opus") || ext == "opus" -> LocalFormatTier.LOSSY to "OPUS"
            m.contains("ogg") || m.contains("vorbis") || ext == "ogg" -> LocalFormatTier.LOSSY to "OGG"
            m.contains("mp4a") || m.contains("aac") || ext == "m4a" || ext == "aac" -> LocalFormatTier.LOSSY to "AAC"
            m.contains("mpeg") || ext == "mp3" -> LocalFormatTier.LOSSY to "MP3"
            m.contains("wma") || ext == "wma" -> LocalFormatTier.LOSSY to "WMA"
            m.contains("eac3") || m.contains("ec-3") -> LocalFormatTier.ATMOS to "ATMOS"
            else -> LocalFormatTier.LOSSY to ext.uppercase().ifBlank { "AUDIO" }
        }
    }
}
