package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.data.model.PersistedPlaybackState
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.player.PlaybackStateRestorer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStateRestorerTest {

    private fun remoteTrack(id: String, durationSeconds: Int = 200) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist $id",
        durationSeconds = durationSeconds,
    )

    private fun localTrack(id: String, uri: String, durationSeconds: Int = 180) = Track(
        id = id,
        title = "Local $id",
        artist = "Local Artist",
        durationSeconds = durationSeconds,
        localUri = uri,
    )

    @Test
    fun trimsQueueTo200PreservingCurrentTrack() {
        val queue = (0 until 320).map { remoteTrack("t$it") }
        val targetIndex = 250
        val state = PersistedPlaybackState(
            currentTrack = queue[targetIndex],
            queue = queue,
            currentIndex = targetIndex,
            positionMs = 45_000L,
            durationMs = 200_000L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL,
            playlistId = "PL123",
            autoplayTrackIds = listOf("t250", "t251"),
        )

        val trimmed = PlaybackStateRestorer.trimForPersistence(state)
        assertEquals(PlaybackStateRestorer.MAX_PERSISTED_QUEUE_SIZE, trimmed.queue.size)
        assertEquals("t250", trimmed.currentTrack.id)
        assertEquals("t250", trimmed.queue[trimmed.currentIndex].id)
        assertEquals(45_000L, trimmed.positionMs)
        assertTrue(trimmed.shuffleEnabled)
        assertEquals(RepeatMode.ALL, trimmed.repeatMode)
    }

    @Test
    fun restoresValidLocalTrackKeepingPositionAndMetadata() {
        val queue = listOf(
            localTrack("l1", "content://media/external/audio/media/1"),
            localTrack("l2", "content://media/external/audio/media/2"),
        )
        val persisted = PersistedPlaybackState(
            currentTrack = queue[1],
            queue = queue,
            currentIndex = 1,
            positionMs = 62_500L,
            durationMs = 180_000L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.ONE,
            playlistId = "LOCAL_ALL",
            autoplayTrackIds = listOf("l2", "deleted_id"),
        )

        val restored = PlaybackStateRestorer.resolveValidSnapshot(
            persisted = persisted,
            isLocalUriValid = { true },
        )
        assertNotNull(restored)
        assertEquals("l2", restored!!.currentTrack.id)
        assertEquals(1, restored.currentIndex)
        assertEquals(62_500L, restored.positionMs)
        assertEquals(180_000L, restored.durationMs)
        assertEquals(RepeatMode.ONE, restored.repeatMode)
        assertEquals(setOf("l2"), restored.autoplayTrackIds)
    }

    @Test
    fun fallsBackToNextValidTrackWithZeroPositionWhenCurrentLocalTrackDeleted() {
        val queue = listOf(
            localTrack("l1", "content://media/1"),
            localTrack("l2", "content://media/deleted"),
            localTrack("l3", "content://media/3"),
        )
        val persisted = PersistedPlaybackState(
            currentTrack = queue[1],
            queue = queue,
            currentIndex = 1,
            positionMs = 50_000L,
            durationMs = 180_000L,
        )

        val restored = PlaybackStateRestorer.resolveValidSnapshot(
            persisted = persisted,
            isLocalUriValid = { !it.endsWith("deleted") },
        )
        assertNotNull(restored)
        assertEquals(listOf("l1", "l3"), restored!!.queue.map { it.id })
        assertEquals("l3", restored.currentTrack.id)
        assertEquals(1, restored.currentIndex)
        assertEquals(0L, restored.positionMs)
    }

    @Test
    fun wrapsAroundToFirstValidTrackWhenLastLocalTrackDeleted() {
        val queue = listOf(
            localTrack("l1", "content://media/1"),
            localTrack("l2", "content://media/2"),
            localTrack("l3", "content://media/deleted"),
        )
        val persisted = PersistedPlaybackState(
            currentTrack = queue[2],
            queue = queue,
            currentIndex = 2,
            positionMs = 90_000L,
            durationMs = 180_000L,
        )

        val restored = PlaybackStateRestorer.resolveValidSnapshot(
            persisted = persisted,
            isLocalUriValid = { !it.endsWith("deleted") },
        )
        assertNotNull(restored)
        assertEquals("l1", restored!!.currentTrack.id)
        assertEquals(0, restored.currentIndex)
        assertEquals(0L, restored.positionMs)
    }

    @Test
    fun returnsNullWhenAllLocalTracksAreDeleted() {
        val queue = listOf(
            localTrack("l1", "content://media/deleted1"),
            localTrack("l2", "content://media/deleted2"),
        )
        val persisted = PersistedPlaybackState(
            currentTrack = queue[0],
            queue = queue,
            currentIndex = 0,
            positionMs = 10_000L,
            durationMs = 180_000L,
        )
        assertNull(PlaybackStateRestorer.resolveValidSnapshot(persisted) { false })
    }

    @Test
    fun persistedPlaybackStateRoundTripsJsonWithRepeatMode() {
        val json = Json { ignoreUnknownKeys = true }
        val track = remoteTrack("vid42", durationSeconds = 215)
        val original = PersistedPlaybackState(
            currentTrack = track,
            queue = listOf(track, remoteTrack("vid99")),
            currentIndex = 0,
            positionMs = 31_250L,
            durationMs = 215_000L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL,
            playlistId = "PL_abc",
            autoplayTrackIds = listOf("vid99"),
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<PersistedPlaybackState>(encoded)
        assertEquals(original, decoded)
    }
}
