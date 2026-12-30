package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.player.PlaybackTransitionTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackTransitionTrackerTest {

    @Test
    fun beginTransitionIncrementsGenerationAndInvalidatesLoadedState() {
        val tracker = PlaybackTransitionTracker()
        val gen1 = tracker.beginTransition()
        assertEquals(1L, gen1)
        assertTrue(tracker.isResolving)
        assertTrue(tracker.isCurrent(gen1))
        assertFalse(tracker.isLoadedCurrent())
        assertFalse(tracker.shouldAllowPlayResume())

        assertTrue(tracker.markLoaded(gen1))
        assertFalse(tracker.isResolving)
        assertTrue(tracker.isLoadedCurrent())
        assertTrue(tracker.shouldAllowPlayResume())

        val gen2 = tracker.beginTransition()
        assertEquals(2L, gen2)
        assertTrue(tracker.isResolving)
        assertFalse(tracker.isCurrent(gen1))
        assertTrue(tracker.isCurrent(gen2))
        assertFalse(tracker.isLoadedCurrent())
        assertFalse(tracker.shouldAllowPlayResume())
    }

    @Test
    fun effectiveBufferingStaysTrueWhileResolving() {
        val tracker = PlaybackTransitionTracker()
        assertFalse(tracker.effectiveBuffering(false))
        assertTrue(tracker.effectiveBuffering(true))

        val gen = tracker.beginTransition()
        assertTrue(tracker.effectiveBuffering(false))
        assertTrue(tracker.effectiveBuffering(true))

        assertTrue(tracker.markLoaded(gen))
        assertFalse(tracker.effectiveBuffering(false))
        assertTrue(tracker.effectiveBuffering(true))
    }

    @Test
    fun staleLoadAndFailureCompletionsAreRejectedAcrossRapidSkips() {
        val tracker = PlaybackTransitionTracker()
        val gen1 = tracker.beginTransition()
        val gen2 = tracker.beginTransition()
        val gen3 = tracker.beginTransition()

        assertFalse(tracker.markLoaded(gen1))
        assertFalse(tracker.markFailed(gen2))
        assertTrue(tracker.isResolving)
        assertFalse(tracker.isLoadedCurrent())
        assertFalse(tracker.shouldAllowPlayResume())

        assertTrue(tracker.markLoaded(gen3))
        assertFalse(tracker.isResolving)
        assertTrue(tracker.isLoadedCurrent())
        assertTrue(tracker.shouldAllowPlayResume())

        // Late failure from an older generation must not disturb current playback.
        assertFalse(tracker.markFailed(gen1))
        assertTrue(tracker.isLoadedCurrent())
    }
}
