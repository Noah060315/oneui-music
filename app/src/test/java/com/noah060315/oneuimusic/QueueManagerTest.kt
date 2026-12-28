package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.player.QueueManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class QueueManagerTest {

    @Test
    fun nextIndexRespectsRepeatModes() {
        assertNull(QueueManager.nextIndex(currentIndex = 0, size = 0, shuffle = false, repeatMode = RepeatMode.OFF))
        assertEquals(1, QueueManager.nextIndex(currentIndex = 0, size = 3, shuffle = false, repeatMode = RepeatMode.OFF))
        assertNull(QueueManager.nextIndex(currentIndex = 2, size = 3, shuffle = false, repeatMode = RepeatMode.OFF))
        assertEquals(0, QueueManager.nextIndex(currentIndex = 2, size = 3, shuffle = false, repeatMode = RepeatMode.ALL))
        assertEquals(2, QueueManager.nextIndex(currentIndex = 2, size = 3, shuffle = false, repeatMode = RepeatMode.ONE, manualSkip = false))
        assertNull(QueueManager.nextIndex(currentIndex = 2, size = 3, shuffle = false, repeatMode = RepeatMode.ONE, manualSkip = true))
    }

    @Test
    fun shuffleNeverRepeatsCurrentWhenMultipleTracksExist() {
        val random = Random(42)
        repeat(20) {
            val next = QueueManager.nextIndex(currentIndex = 1, size = 4, shuffle = true, repeatMode = RepeatMode.OFF, random = random)
            assertNotEquals(1, next)
        }
    }

    @Test
    fun previousIndexRespectsRestartThresholdAndWrap() {
        assertEquals(1, QueueManager.previousIndex(currentIndex = 1, size = 3, positionMs = 5_000L, repeatMode = RepeatMode.OFF))
        assertEquals(0, QueueManager.previousIndex(currentIndex = 1, size = 3, positionMs = 1_000L, repeatMode = RepeatMode.OFF))
        assertEquals(0, QueueManager.previousIndex(currentIndex = 0, size = 3, positionMs = 500L, repeatMode = RepeatMode.OFF))
        assertEquals(2, QueueManager.previousIndex(currentIndex = 0, size = 3, positionMs = 500L, repeatMode = RepeatMode.ALL))
    }

    @Test
    fun buildShuffledIndicesKeepsAnchorFirst() {
        val order = QueueManager.buildShuffledIndices(size = 5, anchorIndex = 3, random = Random(7))
        assertEquals(3, order.first())
        assertEquals(setOf(0, 1, 2, 3, 4), order.toSet())
    }
}
