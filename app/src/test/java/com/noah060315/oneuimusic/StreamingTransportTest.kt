package com.noah060315.oneuimusic

import android.net.StubUri
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.noah060315.oneuimusic.data.Ipv4PreferredDns
import com.noah060315.oneuimusic.player.ChunkedHttpDataSource
import okhttp3.Dns
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.InetAddress

@OptIn(UnstableApi::class)
class StreamingTransportTest {

    private class FakeRangeDataSource(
        private val data: ByteArray,
        private val failStatusCode: Int? = null,
        private val truncateAfterBytes: Int? = null,
    ) : BaseDataSource(true) {
        val requests = mutableListOf<Pair<Long, Long>>()
        private var pos = 0
        private var remaining = 0
        private var emitted = 0
        private var uri: Uri? = null

        override fun open(dataSpec: DataSpec): Long {
            uri = dataSpec.uri
            requests.add(dataSpec.position to dataSpec.length)
            if (failStatusCode != null) {
                throw HttpDataSource.InvalidResponseCodeException(
                    failStatusCode,
                    "Forbidden",
                    IOException("HTTP $failStatusCode"),
                    emptyMap(),
                    dataSpec,
                    ByteArray(0),
                )
            }
            pos = dataSpec.position.toInt().coerceAtLeast(0)
            val available = (data.size - pos).coerceAtLeast(0)
            remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length.toInt(), available)
            } else {
                available
            }
            emitted = 0
            return remaining.toLong()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (remaining <= 0) return C.RESULT_END_OF_INPUT
            val cap = truncateAfterBytes?.let { (it - emitted).coerceAtLeast(0) } ?: remaining
            if (cap <= 0) return C.RESULT_END_OF_INPUT
            val toRead = minOf(length, remaining, cap)
            System.arraycopy(data, pos, buffer, offset, toRead)
            pos += toRead
            remaining -= toRead
            emitted += toRead
            return toRead
        }

        override fun getUri(): Uri? = uri

        override fun close() {
            uri = null
        }
    }

    private fun readAll(source: ChunkedHttpDataSource): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = source.read(buf, 0, buf.size)
            if (n == C.RESULT_END_OF_INPUT) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    @Test
    fun chunkedDataSourceUsesProbeThenBoundedChunksAcrossEof() {
        val totalSize = 65_536 + 100_000 + 12_345
        val payload = ByteArray(totalSize) { i -> (i * 31 + 7).toByte() }
        val upstream = FakeRangeDataSource(payload)
        val source = ChunkedHttpDataSource(
            upstream = upstream,
            totalContentLength = totalSize.toLong(),
            chunkSizeBytes = 100_000L,
            initialChunkSizeBytes = 65_536L,
        )
        val spec = DataSpec(StubUri("https://example.com/audio"), 0L, C.LENGTH_UNSET.toLong())
        assertEquals(totalSize.toLong(), source.open(spec))
        val actual = readAll(source)
        source.close()

        assertArrayEquals(payload, actual)
        assertEquals(
            listOf(
                0L to 65_536L,
                65_536L to 100_000L,
                165_536L to 12_345L,
            ),
            upstream.requests,
        )
    }

    @Test
    fun chunkedDataSourceHandlesSeekAndBoundedLength() {
        val payload = ByteArray(250_000) { i -> (i % 251).toByte() }
        val upstream = FakeRangeDataSource(payload)
        val source = ChunkedHttpDataSource(
            upstream = upstream,
            totalContentLength = payload.size.toLong(),
            chunkSizeBytes = 50_000L,
            initialChunkSizeBytes = 65_536L,
        )
        val spec = DataSpec(StubUri("https://example.com/audio"), 40_000L, 120_000L)
        assertEquals(120_000L, source.open(spec))
        val actual = readAll(source)
        source.close()

        assertArrayEquals(payload.copyOfRange(40_000, 160_000), actual)
        assertEquals(
            listOf(
                40_000L to 50_000L,
                90_000L to 50_000L,
                140_000L to 20_000L,
            ),
            upstream.requests,
        )
    }

    @Test
    fun chunkedDataSourcePropagatesHttp403FromOpen() {
        val upstream = FakeRangeDataSource(ByteArray(100_000), failStatusCode = 403)
        val source = ChunkedHttpDataSource(
            upstream = upstream,
            totalContentLength = 100_000L,
        )
        try {
            source.open(DataSpec(StubUri("https://example.com/audio"), 0L, C.LENGTH_UNSET.toLong()))
            fail("Expected HTTP 403 InvalidResponseCodeException")
        } catch (err: HttpDataSource.InvalidResponseCodeException) {
            assertEquals(403, err.responseCode)
        } finally {
            source.close()
        }
    }

    @Test
    fun chunkedDataSourceStopsCleanlyOnEmptyUpstreamEof() {
        val upstream = FakeRangeDataSource(ByteArray(200_000), truncateAfterBytes = 0)
        val source = ChunkedHttpDataSource(
            upstream = upstream,
            totalContentLength = 200_000L,
            chunkSizeBytes = 65_536L,
            initialChunkSizeBytes = 65_536L,
        )
        source.open(DataSpec(StubUri("https://example.com/audio"), 0L, C.LENGTH_UNSET.toLong()))
        val bytes = readAll(source)
        source.close()

        assertEquals(0, bytes.size)
        assertEquals(1, upstream.requests.size)
    }

    @Test
    fun ipv4PreferredDnsOrdersIpv4FirstAndPreservesIpv6Fallback() {
        val v6a = InetAddress.getByName("2001:4860:4860::8888")
        val v4a = InetAddress.getByName("142.250.190.46")
        val v6b = InetAddress.getByName("2607:f8b0:4005:805::200e")
        val v4b = InetAddress.getByName("172.217.14.206")

        val dualStack = Ipv4PreferredDns(Dns { listOf(v6a, v4a, v6b, v4b) }).lookup("googlevideo.com")
        assertEquals(listOf(v4a, v4b, v6a, v6b), dualStack)

        val ipv6Only = Ipv4PreferredDns(Dns { listOf(v6a, v6b) }).lookup("googlevideo.com")
        assertEquals(listOf(v6a, v6b), ipv6Only)

        val ipv4Only = Ipv4PreferredDns(Dns { listOf(v4a, v4b) }).lookup("googlevideo.com")
        assertEquals(listOf(v4a, v4b), ipv4Only)
        assertTrue(dualStack.first() is java.net.Inet4Address)
    }
}
