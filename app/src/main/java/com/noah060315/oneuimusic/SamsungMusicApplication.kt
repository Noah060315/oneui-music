package com.noah060315.oneuimusic

import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.crossfade
import com.noah060315.oneuimusic.data.FeedCacheStore
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.NetworkMonitor
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.player.AudioRouteMonitor
import com.noah060315.oneuimusic.player.MusicPlayerController
import com.noah060315.oneuimusic.player.PlaybackEngineBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val musicRepository = InnerTubeMusicRepository(appContext)
    val preferencesRepository = UserPreferencesRepository(appContext)
    val feedCacheStore = FeedCacheStore(appContext)
    val networkMonitor = NetworkMonitor(appContext)
    val localMusicRepository = LocalMusicRepository(appContext)
    val audioRouteMonitor = AudioRouteMonitor(appContext)
    val playerController = MusicPlayerController(
        context = appContext,
        repository = musicRepository,
        preferencesRepository = preferencesRepository,
        audioRouteMonitor = audioRouteMonitor,
        scope = applicationScope,
    )

    init {
        PlaybackEngineBridge.mediaHttpClient = musicRepository.mediaOkHttpClient
        // Warm up stream extraction in background only when internet is available, and re-warm on reconnect.
        applicationScope.launch(Dispatchers.IO) {
            var wasOnline = networkMonitor.isOnline.value
            if (wasOnline) {
                musicRepository.prewarm()
            }
            networkMonitor.isOnline.collect { online ->
                if (online && !wasOnline) {
                    musicRepository.onNetworkReconnected()
                }
                wasOnline = online
            }
        }
    }
}

class SamsungMusicApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // InnerTubeX spawns a separate `:potoken` WebView process; skip heavy app initialization there.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && getProcessName() != packageName) {
            return
        }
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .strongReferencesEnabled(true)
                    .weakReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "artwork_disk_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
}
