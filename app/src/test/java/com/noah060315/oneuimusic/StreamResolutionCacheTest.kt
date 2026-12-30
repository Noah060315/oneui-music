package com.noah060315.oneuimusic

import com.noah060315.oneuimusic.data.PoTokenCooldownTracker
import com.noah060315.oneuimusic.data.StreamCacheKey
import com.noah060315.oneuimusic.data.StreamResolutionCache
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class StreamResolutionCacheTest {

    @Test
    fun cacheHitAvoidsDuplicateResolution() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var now = 1_000L
            val cache = StreamResolutionCache<String>(
                scope = scope,
                nowMs = { now },
                expirySafetyWindowMs = 30_000L,
            )
            val calls = AtomicInteger(0)
            val key = StreamCacheKey("vid1", PreferredAudioQuality.HIGH, "sess1")

            val first = cache.getOrResolve(
                key = key,
                expiresAtMs = { now + 120_000L },
                resolve = {
                    calls.incrementAndGet()
                    "stream-1"
                },
            )
            val second = cache.getOrResolve(
                key = key,
                expiresAtMs = { now + 120_000L },
                resolve = {
                    calls.incrementAndGet()
                    "stream-2"
                },
            )

            assertEquals("stream-1", first)
            assertEquals("stream-1", second)
            assertEquals(1, calls.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun singleFlightSharesOneResolutionBetweenPreloadAndForeground() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = StreamResolutionCache<String>(scope = scope, nowMs = { 0L })
            val calls = AtomicInteger(0)
            val gate = CompletableDeferred<String>()
            val started = CompletableDeferred<Unit>()
            val key = StreamCacheKey("vid2", PreferredAudioQuality.HIGH, "sess1")

            val preload = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = true,
                    expiresAtMs = { 120_000L },
                    resolve = {
                        calls.incrementAndGet()
                        started.complete(Unit)
                        gate.await()
                    },
                )
            }
            started.await()
            val foreground = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = false,
                    expiresAtMs = { 120_000L },
                    resolve = {
                        calls.incrementAndGet()
                        "should-not-run"
                    },
                )
            }
            delay(30L)
            gate.complete("shared-stream")

            assertEquals("shared-stream", preload.await())
            assertEquals("shared-stream", foreground.await())
            assertEquals(1, calls.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun expirySafetyWindowInvalidatesNearExpiryEntries() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var now = 10_000L
            val cache = StreamResolutionCache<String>(
                scope = scope,
                nowMs = { now },
                expirySafetyWindowMs = 30_000L,
            )
            val key = StreamCacheKey("vid3", PreferredAudioQuality.AUTO, "sess1")
            cache.getOrResolve(key = key, expiresAtMs = { 100_000L }, resolve = { "old" })

            now = 69_999L
            assertEquals("old", cache.peek(key))

            now = 70_000L
            assertNull(cache.peek(key))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun sessionKeyChangeIsolatesCacheEntries() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val cache = StreamResolutionCache<String>(scope = scope, nowMs = { 0L })
            val keyA = StreamCacheKey("vid4", PreferredAudioQuality.HIGH, "sessA")
            val keyB = StreamCacheKey("vid4", PreferredAudioQuality.HIGH, "sessB")

            cache.getOrResolve(key = keyA, expiresAtMs = { 120_000L }, resolve = { "stream-A" })
            assertEquals("stream-A", cache.peek(keyA))
            assertNull(cache.peek(keyB))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun cancellingSoleForegroundCallerCancelsInFlightJob() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = StreamResolutionCache<String>(scope = scope, nowMs = { 0L })
            val started = CompletableDeferred<Unit>()
            val cancelledFlag = CompletableDeferred<Unit>()
            val key = StreamCacheKey("vid5", PreferredAudioQuality.HIGH, "sess1")

            val job = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = false,
                    expiresAtMs = { 120_000L },
                    resolve = {
                        started.complete(Unit)
                        try {
                            delay(10_000L)
                            "late"
                        } finally {
                            cancelledFlag.complete(Unit)
                        }
                    },
                )
            }
            started.await()
            job.cancel()
            cancelledFlag.await()
            assertNull(cache.peek(key))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun cancellingOneOfTwoWaitersKeepsFlightAliveForOther() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = StreamResolutionCache<String>(scope = scope, nowMs = { 0L })
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<String>()
            val key = StreamCacheKey("vid6", PreferredAudioQuality.HIGH, "sess1")

            val waiter1 = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = false,
                    expiresAtMs = { 120_000L },
                    resolve = {
                        started.complete(Unit)
                        release.await()
                    },
                )
            }
            started.await()
            val waiter2 = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = false,
                    expiresAtMs = { 120_000L },
                    resolve = { "unexpected" },
                )
            }
            delay(30L)
            waiter1.cancel()
            delay(30L)
            release.complete("kept-alive")
            assertEquals("kept-alive", waiter2.await())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun invalidateVideoAndInvalidateAllEvictEntries() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val cache = StreamResolutionCache<String>(scope = scope, nowMs = { 0L })
            val key1 = StreamCacheKey("v1", PreferredAudioQuality.HIGH, "s1")
            val key2 = StreamCacheKey("v2", PreferredAudioQuality.HIGH, "s1")

            cache.getOrResolve(key = key1, expiresAtMs = { 120_000L }, resolve = { "s1" })
            cache.getOrResolve(key = key2, expiresAtMs = { 120_000L }, resolve = { "s2" })

            cache.invalidateVideo("v1")
            assertNull(cache.peek(key1))
            assertNotNull(cache.peek(key2))

            cache.invalidateAll()
            assertNull(cache.peek(key2))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun shouldCacheFalseReturnsValueToSharedWaitersWithoutCaching() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = StreamResolutionCache<String>(scope = scope, nowMs = { 0L })
            val calls = AtomicInteger(0)
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<String>()
            val key = StreamCacheKey("vid7", PreferredAudioQuality.HIGH, "sess1")

            val first = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = false,
                    expiresAtMs = { 120_000L },
                    shouldCache = { value -> value != "degraded" },
                    resolve = {
                        calls.incrementAndGet()
                        started.complete(Unit)
                        gate.await()
                    },
                )
            }
            started.await()
            val second = async {
                cache.getOrResolve(
                    key = key,
                    isPreload = false,
                    expiresAtMs = { 120_000L },
                    shouldCache = { value -> value != "degraded" },
                    resolve = {
                        calls.incrementAndGet()
                        "should-not-run"
                    },
                )
            }
            delay(30L)
            gate.complete("degraded")

            assertEquals("degraded", first.await())
            assertEquals("degraded", second.await())
            assertEquals(1, calls.get())
            assertNull(cache.peek(key))

            val retry = cache.getOrResolve(
                key = key,
                isPreload = false,
                expiresAtMs = { 120_000L },
                shouldCache = { value -> value != "degraded" },
                resolve = {
                    calls.incrementAndGet()
                    "high-quality"
                },
            )
            assertEquals("high-quality", retry)
            assertEquals(2, calls.get())
            assertEquals("high-quality", cache.peek(key))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun poTokenCooldownRecordsExpiresAndResets() {
        var now = 1_000L
        val tracker = PoTokenCooldownTracker(
            cooldownMs = 60_000L,
            failureThreshold = 2,
            failureWindowMs = 120_000L,
            nowMs = { now },
        )

        assertFalse(tracker.isCoolingDown())
        assertFalse(tracker.recordFailure())
        assertFalse(tracker.isCoolingDown())

        // Success clears the failure streak so a subsequent single failure still does not cool down.
        tracker.recordSuccess()
        assertFalse(tracker.recordFailure())
        assertFalse(tracker.isCoolingDown())

        // Failures separated by more than failureWindowMs restart the window.
        now += 120_001L
        assertFalse(tracker.recordFailure())
        assertFalse(tracker.isCoolingDown())

        // Second failure within failureWindowMs activates cooldown.
        now += 30_000L
        assertTrue(tracker.recordFailure())
        assertTrue(tracker.isCoolingDown())

        val cooldownEnd = now + 60_000L
        now = cooldownEnd - 1L
        assertTrue(tracker.isCoolingDown())

        now = cooldownEnd
        assertFalse(tracker.isCoolingDown())

        // reset() clears both active cooldown and partial failure streak.
        assertFalse(tracker.recordFailure())
        assertTrue(tracker.recordFailure())
        assertTrue(tracker.isCoolingDown())
        tracker.reset()
        assertFalse(tracker.isCoolingDown())
        assertFalse(tracker.recordFailure())
        assertFalse(tracker.isCoolingDown())
    }
}
