package com.noah060315.oneuimusic.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.IOException

/**
 * Wraps an HTTP [DataSource] to fetch direct media in bounded byte-range chunks (starting with a
 * small probe chunk for fast TTFB) instead of open-ended `bytes=0-` requests that YouTube CDN
 * throttles more aggressively.
 */
@OptIn(UnstableApi::class)
class ChunkedHttpDataSource(
    private val upstream: DataSource,
    private val totalContentLength: Long,
    private val chunkSizeBytes: Long = DEFAULT_CHUNK_SIZE_BYTES,
    private val initialChunkSizeBytes: Long = INITIAL_PROBE_CHUNK_BYTES,
) : BaseDataSource(/* isNetwork = */ true) {

    private var baseSpec: DataSpec? = null
    private var currentPosition = 0L
    private var endPosition = 0L
    private var chunkBytesRead = 0L
    private var chunkOpen = false
    private var opened = false

    init {
        require(totalContentLength >= 0L) { "totalContentLength cannot be negative" }
        require(chunkSizeBytes > 0L) { "chunkSizeBytes must be positive" }
        require(initialChunkSizeBytes > 0L) { "initialChunkSizeBytes must be positive" }
    }

    override fun open(dataSpec: DataSpec): Long {
        baseSpec = dataSpec
        currentPosition = dataSpec.position.coerceAtLeast(0L)
        chunkBytesRead = 0L
        chunkOpen = false

        if (currentPosition >= totalContentLength) {
            endPosition = currentPosition
            opened = true
            transferInitializing(dataSpec)
            transferStarted(dataSpec)
            return 0L
        }

        val maxAvailable = totalContentLength - currentPosition
        val requestedLength = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length.coerceAtLeast(0L), maxAvailable)
        } else {
            maxAvailable
        }
        endPosition = currentPosition + requestedLength

        if (requestedLength == 0L) {
            opened = true
            transferInitializing(dataSpec)
            transferStarted(dataSpec)
            return 0L
        }

        val useInitialProbe = dataSpec.length == C.LENGTH_UNSET.toLong() &&
            requestedLength > initialChunkSizeBytes
        val firstChunkLength = minOf(
            requestedLength,
            if (useInitialProbe) initialChunkSizeBytes else chunkSizeBytes,
        )

        transferInitializing(dataSpec)
        try {
            openChunk(currentPosition, firstChunkLength)
        } catch (t: Throwable) {
            runCatching { upstream.close() }
            chunkOpen = false
            baseSpec = null
            throw t
        }
        opened = true
        transferStarted(dataSpec)
        return requestedLength
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!opened || currentPosition >= endPosition) return C.RESULT_END_OF_INPUT

        while (true) {
            if (!chunkOpen) {
                val remaining = endPosition - currentPosition
                if (remaining <= 0L) return C.RESULT_END_OF_INPUT
                openChunk(currentPosition, minOf(remaining, chunkSizeBytes))
            }

            val remaining = endPosition - currentPosition
            val toRead = minOf(length.toLong(), remaining).toInt()
            val bytesRead = upstream.read(buffer, offset, toRead)
            if (bytesRead == C.RESULT_END_OF_INPUT) {
                val readAnyFromChunk = chunkBytesRead > 0L
                closeUpstreamQuietly()
                if (!readAnyFromChunk || currentPosition >= endPosition) {
                    return C.RESULT_END_OF_INPUT
                }
                continue
            }
            if (bytesRead > 0) {
                currentPosition += bytesRead
                chunkBytesRead += bytesRead
                bytesTransferred(bytesRead)
            }
            return bytesRead
        }
    }

    private fun openChunk(position: Long, length: Long) {
        val spec = checkNotNull(baseSpec)
        val chunkSpec = spec.subrange(position - spec.position, length)
        chunkBytesRead = 0L
        upstream.open(chunkSpec)
        chunkOpen = true
    }

    private fun closeUpstreamQuietly() {
        if (chunkOpen) {
            chunkOpen = false
            runCatching { upstream.close() }
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        closeUpstreamQuietly()
        baseSpec = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val totalContentLength: Long,
        private val chunkSizeBytes: Long = DEFAULT_CHUNK_SIZE_BYTES,
        private val initialChunkSizeBytes: Long = INITIAL_PROBE_CHUNK_BYTES,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = ChunkedHttpDataSource(
            upstream = upstreamFactory.createDataSource(),
            totalContentLength = totalContentLength,
            chunkSizeBytes = chunkSizeBytes,
            initialChunkSizeBytes = initialChunkSizeBytes,
        )
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE_BYTES = 1_048_576L
        const val INITIAL_PROBE_CHUNK_BYTES = 65_536L
    }
}
