package com.noah060315.oneuimusic.data

import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class StreamCacheKey(
    val videoId: String,
    val quality: PreferredAudioQuality,
    val sessionKey: String,
    val excludedClients: Set<String> = emptySet(),
) {
    override fun toString(): String = "StreamCacheKey(redacted)"
}

/**
 * In-memory LRU stream cache with single-flight deduplication and generation-safe invalidation.
 * Preload flights survive caller cancellations; abandoned foreground flights are cancelled
 * immediately when their last waiter cancels so rapid skips stop wasting bandwidth.
 */
class StreamResolutionCache<T>(
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val maxEntries: Int = 64,
    private val expirySafetyWindowMs: Long = 30_000L,
    private val fallbackTtlMs: Long = 120_000L,
) {
    private data class CachedEntry<T>(
        val value: T,
        val expiresAtMs: Long,
    )

    private class Flight<T>(
        val deferred: CompletableDeferred<T>,
        val generation: Long,
        val globalGeneration: Long,
        var waiters: Int,
        var isPreloadOnly: Boolean,
        var job: Job? = null,
    )

    private val mutex = Mutex()
    private val entries = LinkedHashMap<StreamCacheKey, CachedEntry<T>>(maxEntries, 0.75f, true)
    private val inFlight = mutableMapOf<StreamCacheKey, Flight<T>>()
    private val videoGenerations = mutableMapOf<String, Long>()
    private var globalGeneration = 0L

    suspend fun peek(key: StreamCacheKey): T? = mutex.withLock {
        val now = nowMs()
        pruneExpiredLocked(now)
        entries[key]?.value
    }

    suspend fun getOrResolve(
        key: StreamCacheKey,
        isPreload: Boolean = false,
        expiresAtMs: (T) -> Long?,
        shouldCache: (T) -> Boolean = { true },
        resolve: suspend () -> T,
    ): T {
        val flight: Flight<T> = mutex.withLock {
            val now = nowMs()
            pruneExpiredLocked(now)
            entries[key]?.let { return it.value }

            val existing = inFlight[key]
            if (existing != null) {
                existing.waiters++
                if (!isPreload) existing.isPreloadOnly = false
                existing
            } else {
                val videoGen = videoGenerations[key.videoId] ?: 0L
                val globalGen = globalGeneration
                val created = Flight(
                    deferred = CompletableDeferred<T>(),
                    generation = videoGen,
                    globalGeneration = globalGen,
                    waiters = 1,
                    isPreloadOnly = isPreload,
                )
                inFlight[key] = created
                val job = scope.launch(start = CoroutineStart.LAZY) {
                    try {
                        val value = resolve()
                        val cacheable = shouldCache(value)
                        val computedExpiry = expiresAtMs(value) ?: (nowMs() + fallbackTtlMs)
                        withContext(NonCancellable) {
                            mutex.withLock {
                                val currentVideoGen = videoGenerations[key.videoId] ?: 0L
                                if (cacheable &&
                                    inFlight[key] === created &&
                                    created.generation == currentVideoGen &&
                                    created.globalGeneration == globalGeneration &&
                                    nowMs() < computedExpiry - expirySafetyWindowMs
                                ) {
                                    entries[key] = CachedEntry(value, computedExpiry)
                                    evictExcessLocked()
                                }
                                if (inFlight[key] === created) {
                                    inFlight.remove(key)
                                }
                                created.deferred.complete(value)
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        withContext(NonCancellable) {
                            mutex.withLock {
                                if (inFlight[key] === created) {
                                    inFlight.remove(key)
                                }
                                created.deferred.cancel(cancelled)
                            }
                        }
                    } catch (error: Throwable) {
                        withContext(NonCancellable) {
                            mutex.withLock {
                                if (inFlight[key] === created) {
                                    inFlight.remove(key)
                                }
                                created.deferred.completeExceptionally(error)
                            }
                        }
                    }
                }
                created.job = job
                job.start()
                created
            }
        }

        var waiterReleased = false
        return try {
            flight.deferred.await()
        } catch (cancelled: CancellationException) {
            waiterReleased = true
            withContext(NonCancellable) {
                mutex.withLock {
                    flight.waiters = (flight.waiters - 1).coerceAtLeast(0)
                    if (flight.waiters <= 0 && !flight.isPreloadOnly && inFlight[key] === flight) {
                        inFlight.remove(key)
                        flight.job?.cancel(cancelled)
                        flight.deferred.cancel(cancelled)
                    }
                }
            }
            throw cancelled
        } finally {
            if (!waiterReleased) {
                withContext(NonCancellable) {
                    mutex.withLock {
                        flight.waiters = (flight.waiters - 1).coerceAtLeast(0)
                    }
                }
            }
        }
    }

    suspend fun invalidateVideo(videoId: String) {
        mutex.withLock {
            videoGenerations[videoId] = (videoGenerations[videoId] ?: 0L) + 1L
            val entryIter = entries.entries.iterator()
            while (entryIter.hasNext()) {
                if (entryIter.next().key.videoId == videoId) {
                    entryIter.remove()
                }
            }
            val flightIter = inFlight.entries.iterator()
            while (flightIter.hasNext()) {
                val (k, flight) = flightIter.next()
                if (k.videoId == videoId) {
                    flightIter.remove()
                    flight.job?.cancel(CancellationException("Stream invalidated for video"))
                    flight.deferred.cancel(CancellationException("Stream invalidated for video"))
                }
            }
        }
    }

    suspend fun invalidateAll() {
        mutex.withLock {
            globalGeneration++
            entries.clear()
            videoGenerations.clear()
            val pending = inFlight.values.toList()
            inFlight.clear()
            pending.forEach { flight ->
                flight.job?.cancel(CancellationException("Stream cache invalidated"))
                flight.deferred.cancel(CancellationException("Stream cache invalidated"))
            }
        }
    }

    private fun pruneExpiredLocked(now: Long) {
        val iter = entries.entries.iterator()
        while (iter.hasNext()) {
            if (now >= iter.next().value.expiresAtMs - expirySafetyWindowMs) {
                iter.remove()
            }
        }
    }

    private fun evictExcessLocked() {
        val iter = entries.entries.iterator()
        while (entries.size > maxEntries && iter.hasNext()) {
            iter.next()
            iter.remove()
        }
    }
}

/**
 * Temporarily routes audio extraction to fast tokenless clients after repeated PO-token-backed
 * HTTP 403 rejections within a short window, preventing a single transient glitch from locking
 * out authenticated high-quality audio.
 */
class PoTokenCooldownTracker(
    private val cooldownMs: Long = 3 * 60_000L,
    private val failureThreshold: Int = 2,
    private val failureWindowMs: Long = 2 * 60_000L,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()

    @Volatile
    private var cooldownUntilMs: Long = 0L
    private var consecutiveFailures: Int = 0
    private var firstFailureAtMs: Long = 0L

    fun recordFailure(): Boolean = synchronized(lock) {
        val now = nowMs()
        if (consecutiveFailures == 0 || now - firstFailureAtMs > failureWindowMs) {
            consecutiveFailures = 1
            firstFailureAtMs = now
        } else {
            consecutiveFailures++
        }
        if (consecutiveFailures >= failureThreshold) {
            cooldownUntilMs = now + cooldownMs
            consecutiveFailures = 0
            firstFailureAtMs = 0L
            true
        } else {
            false
        }
    }

    fun recordSuccess() {
        synchronized(lock) {
            consecutiveFailures = 0
            firstFailureAtMs = 0L
        }
    }

    fun isCoolingDown(): Boolean = nowMs() < cooldownUntilMs

    fun reset() {
        synchronized(lock) {
            cooldownUntilMs = 0L
            consecutiveFailures = 0
            firstFailureAtMs = 0L
        }
    }
}
