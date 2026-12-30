package com.noah060315.oneuimusic.player

/**
 * Thread-safe generation guard ensuring rapid track switches immediately invalidate in-flight
 * stream resolutions, suppress stale player callbacks, and prevent resuming a stopped track.
 */
class PlaybackTransitionTracker {
    private var currentGeneration: Long = 0L
    private var loadedGeneration: Long = -1L
    private var resolving: Boolean = false

    @Synchronized
    fun beginTransition(): Long {
        currentGeneration++
        loadedGeneration = -1L
        resolving = true
        return currentGeneration
    }

    @Synchronized
    fun markLoaded(generation: Long): Boolean {
        if (generation != currentGeneration) return false
        loadedGeneration = generation
        resolving = false
        return true
    }

    @Synchronized
    fun markFailed(generation: Long): Boolean {
        if (generation != currentGeneration) return false
        resolving = false
        return true
    }

    @Synchronized
    fun isCurrent(generation: Long): Boolean = generation == currentGeneration

    @Synchronized
    fun isLoadedCurrent(): Boolean = loadedGeneration >= 0L && loadedGeneration == currentGeneration

    val isResolving: Boolean
        @Synchronized get() = resolving

    @Synchronized
    fun effectiveBuffering(playerBuffering: Boolean): Boolean = playerBuffering || resolving

    @Synchronized
    fun shouldAllowPlayResume(): Boolean = !resolving && isLoadedCurrent()
}
