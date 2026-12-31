package com.noah060315.oneuimusic.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import com.noah060315.oneuimusic.data.local.LocalResolverDao
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Outermost Media3 [DataSource] that sits OUTSIDE `CacheDataSource` so:
 * 1. Local `content://` / `file://` files never touch stream caches or reuse HTTP headers.
 * 2. Readability is probed before opening; stale/revoked URIs are asynchronously purged from Room
 *    and silently fall back to the stream pipeline without interrupting playback.
 */
@OptIn(UnstableApi::class)
class LocalFirstRoutingDataSource(
    private val context: Context,
    private val streamDataSource: DataSource,
    private val localResolverDao: LocalResolverDao?,
    private val localUriResolver: ((DataSpec) -> String?)? = null,
    private val onLocalFallbackToStream: ((staleUri: String, cause: Throwable) -> Unit)? = null,
    private val cleanupScope: CoroutineScope = sharedCleanupScope,
) : DataSource {

    private val localDataSource: DataSource = BufferedLocalDataSource(
        delegate = DefaultDataSource.Factory(context.applicationContext).createDataSource(),
        bufferSizeBytes = LOCAL_READ_BUFFER_BYTES,
    )
    private val transferListeners = mutableListOf<TransferListener>()
    private var activeDelegate: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners += transferListener
        localDataSource.addTransferListener(transferListener)
        streamDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val candidateLocalUri = resolveLocalCandidateUri(dataSpec)
        if (!candidateLocalUri.isNullOrBlank()) {
            val parsedUri = runCatching { Uri.parse(candidateLocalUri) }.getOrNull()
            if (parsedUri != null && probeReadable(parsedUri)) {
                // Build a completely fresh DataSpec without HTTP headers, customCacheKey, or stream flags.
                val localSpec = DataSpec.Builder()
                    .setUri(parsedUri)
                    .setPosition(dataSpec.position)
                    .setLength(dataSpec.length)
                    .build()
                try {
                    activeDelegate = localDataSource
                    return localDataSource.open(localSpec)
                } catch (err: Exception) {
                    if (err is FileNotFoundException || err is SecurityException || err is IOException) {
                        runCatching { localDataSource.close() }
                        pruneStaleLocalUri(candidateLocalUri, err)
                    } else {
                        throw err
                    }
                }
            } else if (candidateLocalUri.isNotBlank()) {
                pruneStaleLocalUri(
                    candidateLocalUri,
                    FileNotFoundException("Local audio URI unreadable"),
                )
            }
        }
        activeDelegate = streamDataSource
        return streamDataSource.open(dataSpec)
    }

    private fun resolveLocalCandidateUri(dataSpec: DataSpec): String? {
        val explicitScheme = dataSpec.uri.scheme?.lowercase()
        if (explicitScheme == "content" || explicitScheme == "file") {
            return dataSpec.uri.toString()
        }
        return localUriResolver?.invoke(dataSpec)?.takeIf { it.isNotBlank() }
    }

    private fun probeReadable(uri: Uri): Boolean = try {
        when (uri.scheme?.lowercase()) {
            "content" -> {
                val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
                if (afd != null) {
                    afd.close()
                    true
                } else {
                    false
                }
            }
            "file" -> {
                val path = uri.path ?: return false
                val file = File(path)
                file.exists() && file.canRead()
            }
            else -> false
        }
    } catch (_: FileNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IOException) {
        false
    } catch (_: Exception) {
        false
    }

    private fun pruneStaleLocalUri(uri: String, cause: Throwable) {
        localResolverDao?.let { dao ->
            cleanupScope.launch(Dispatchers.IO) {
                runCatching { dao.deleteByContentUri(uri) }
            }
        }
        onLocalFallbackToStream?.invoke(uri, cause)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        activeDelegate?.read(buffer, offset, length) ?: -1

    override fun getUri(): Uri? = activeDelegate?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeDelegate?.responseHeaders ?: emptyMap()

    override fun close() {
        val delegate = activeDelegate
        activeDelegate = null
        delegate?.close()
    }

    class Factory(
        private val context: Context,
        private val streamDataSourceFactory: DataSource.Factory,
        private val localResolverDao: LocalResolverDao?,
        private val localUriResolver: ((DataSpec) -> String?)? = null,
        private val onLocalFallbackToStream: ((staleUri: String, cause: Throwable) -> Unit)? = null,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = LocalFirstRoutingDataSource(
            context = context.applicationContext,
            streamDataSource = streamDataSourceFactory.createDataSource(),
            localResolverDao = localResolverDao,
            localUriResolver = localUriResolver,
            onLocalFallbackToStream = onLocalFallbackToStream,
        )
    }

    companion object {
        const val LOCAL_READ_BUFFER_BYTES = 65_536
        private val cleanupExceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e("LocalFirstRoutingDS", "Unhandled local cleanup coroutine exception", throwable)
        }
        private val sharedCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + cleanupExceptionHandler)
    }
}

/**
 * Buffers reads from local `ContentDataSource` / `DefaultDataSource` in 64 KB chunks so storage I/O
 * never stalls lossless 16-bit / 24-bit FLAC or WAV frame decoding.
 */
@OptIn(UnstableApi::class)
private class BufferedLocalDataSource(
    private val delegate: DataSource,
    private val bufferSizeBytes: Int = LocalFirstRoutingDataSource.LOCAL_READ_BUFFER_BYTES,
) : DataSource {
    private val readBuffer = ByteArray(bufferSizeBytes)
    private var bufferPos = 0
    private var bufferLimit = 0
    private var reachedEof = false

    override fun addTransferListener(transferListener: TransferListener) {
        delegate.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        bufferPos = 0
        bufferLimit = 0
        reachedEof = false
        return delegate.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bufferPos >= bufferLimit) {
            if (reachedEof) return -1
            if (length >= bufferSizeBytes) {
                return delegate.read(buffer, offset, length)
            }
            val loaded = delegate.read(readBuffer, 0, bufferSizeBytes)
            if (loaded <= 0) {
                reachedEof = true
                return loaded
            }
            bufferPos = 0
            bufferLimit = loaded
        }
        val toCopy = minOf(length, bufferLimit - bufferPos)
        System.arraycopy(readBuffer, bufferPos, buffer, offset, toCopy)
        bufferPos += toCopy
        return toCopy
    }

    override fun getUri(): Uri? = delegate.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    override fun close() {
        bufferPos = 0
        bufferLimit = 0
        reachedEof = false
        delegate.close()
    }
}
