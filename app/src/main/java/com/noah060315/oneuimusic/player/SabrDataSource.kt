package com.noah060315.oneuimusic.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.metrolist.innertubex.extraction.PlayableStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Custom Media3 [BaseDataSource] bridging InnerTubeX's [PlayableStream.Sabr.audio] Flow
 * into ExoPlayer's pull-based `read(...)` pipeline using a bounded queue.
 */
@OptIn(UnstableApi::class)
class SabrDataSource(
    private val sabrStream: PlayableStream.Sabr,
    private val playbackPositionMs: () -> Long,
    private val startMs: Long = 0L,
) : BaseDataSource(/* isNetwork = */ true) {

    private sealed interface QueueEntry {
        data class Chunk(val bytes: ByteArray) : QueueEntry
        data object EndOfStream : QueueEntry
        data class Failure(val error: Throwable) : QueueEntry
    }

    private val queue = LinkedBlockingQueue<QueueEntry>(MAX_QUEUED_CHUNKS)
    private var streamScope: CoroutineScope? = null
    private val fatalError = AtomicReference<Throwable?>(null)
    private var collectorJob: Job? = null
    private var currentBuffer: ByteArray? = null
    private var currentOffset = 0
    private var uri: Uri? = null
    @Volatile
    private var opened = false
    @Volatile
    private var closed = false
    private var ended = false

    private suspend fun enqueue(entry: QueueEntry) {
        while (currentCoroutineContext().isActive && !closed) {
            if (queue.offer(entry, 50L, TimeUnit.MILLISECONDS)) return
        }
    }

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        ended = false
        closed = false
        currentBuffer = null
        currentOffset = 0
        fatalError.set(null)
        queue.clear()

        collectorJob?.cancel()
        streamScope?.cancel()
        val openScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        streamScope = openScope

        collectorJob = openScope.launch {
            try {
                sabrStream.audio(
                    startMs = startMs,
                    playbackPositionMs = playbackPositionMs,
                    partialSegments = true,
                ).collect { chunk ->
                    if (chunk.data.isNotEmpty()) {
                        enqueue(QueueEntry.Chunk(chunk.data))
                    }
                }
                enqueue(QueueEntry.EndOfStream)
            } catch (t: Throwable) {
                if (t !is kotlinx.coroutines.CancellationException && !closed) {
                    fatalError.compareAndSet(null, t)
                    queue.offer(QueueEntry.Failure(t))
                }
            }
        }

        opened = true
        transferStarted(dataSpec)
        return C.LENGTH_UNSET.toLong()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (closed || ended) return C.RESULT_END_OF_INPUT

        val existing = currentBuffer
        if (existing != null && currentOffset < existing.size) {
            return copyFromCurrent(existing, buffer, offset, length)
        }

        while (true) {
            if (closed || !opened) return C.RESULT_END_OF_INPUT
            val err = fatalError.get()
            if (err != null) throw IOException("SABR audio stream failed", err)

            val entry = try {
                queue.poll(READ_POLL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return C.RESULT_END_OF_INPUT
            }

            if (entry == null) {
                if (closed || !opened) return C.RESULT_END_OF_INPUT
                continue
            }

            when (entry) {
                is QueueEntry.Chunk -> {
                    currentBuffer = entry.bytes
                    currentOffset = 0
                    return copyFromCurrent(entry.bytes, buffer, offset, length)
                }
                QueueEntry.EndOfStream -> {
                    ended = true
                    return C.RESULT_END_OF_INPUT
                }
                is QueueEntry.Failure -> {
                    ended = true
                    throw IOException("SABR audio stream failed", entry.error)
                }
            }
        }
    }

    private fun copyFromCurrent(source: ByteArray, target: ByteArray, offset: Int, length: Int): Int {
        val available = source.size - currentOffset
        val toCopy = minOf(available, length)
        System.arraycopy(source, currentOffset, target, offset, toCopy)
        currentOffset += toCopy
        if (currentOffset >= source.size) {
            currentBuffer = null
            currentOffset = 0
        }
        bytesTransferred(toCopy)
        return toCopy
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val wasOpened = opened
        closed = true
        opened = false
        uri = null
        collectorJob?.cancel()
        collectorJob = null
        queue.clear()
        // Immediately wake any ExoPlayer loader thread waiting in queue.poll(...).
        queue.offer(QueueEntry.EndOfStream)
        currentBuffer = null
        currentOffset = 0
        if (wasOpened) {
            transferEnded()
        }
        streamScope?.cancel()
        streamScope = null
    }

    class Factory(
        private val sabrStream: PlayableStream.Sabr,
        private val playbackPositionMs: () -> Long,
        private val startMs: Long = 0L,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            SabrDataSource(
                sabrStream = sabrStream,
                playbackPositionMs = playbackPositionMs,
                startMs = startMs,
            )
    }

    private companion object {
        const val MAX_QUEUED_CHUNKS = 48
        const val READ_POLL_TIMEOUT_MS = 250L
    }
}
