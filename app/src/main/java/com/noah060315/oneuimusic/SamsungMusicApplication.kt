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
import coil3.network.CacheStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.crossfade
import com.noah060315.oneuimusic.data.FeedCacheStore
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.Ipv4PreferredDns
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.NetworkMonitor
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.data.local.LocalLibraryIndexer
import com.noah060315.oneuimusic.data.local.LocalResolverDatabase
import com.noah060315.oneuimusic.player.AudioRouteMonitor
import com.noah060315.oneuimusic.player.DirectMultichannelMonitor
import com.noah060315.oneuimusic.player.MusicPlayerController
import com.noah060315.oneuimusic.player.PlaybackEngineBridge
import com.noah060315.oneuimusic.player.SamsungAudioEffectsController
import com.noah060315.oneuimusic.widget.MusicWidgetUpdater
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("SamsungMusicApp", "Unhandled coroutine exception", throwable)
    }
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + coroutineExceptionHandler)
    val musicRepository = InnerTubeMusicRepository(appContext)
    val preferencesRepository = UserPreferencesRepository(appContext)
    val feedCacheStore = FeedCacheStore(appContext)
    val networkMonitor = NetworkMonitor(appContext)
    val localMusicRepository = LocalMusicRepository(appContext)
    val localResolverDatabase = LocalResolverDatabase.getInstance(appContext)
    val localLibraryIndexer = LocalLibraryIndexer(appContext, localResolverDatabase.localResolverDao())
    val audioRouteMonitor = AudioRouteMonitor(appContext)
    val directMultichannelMonitor = DirectMultichannelMonitor(appContext)
    val audioEffectsController = SamsungAudioEffectsController(appContext)
    val playerController = MusicPlayerController(
        context = appContext,
        repository = musicRepository,
        preferencesRepository = preferencesRepository,
        audioRouteMonitor = audioRouteMonitor,
        audioEffectsController = audioEffectsController,
        localResolverDao = localResolverDatabase.localResolverDao(),
        directMultichannelMonitor = directMultichannelMonitor,
        scope = applicationScope,
    )

    init {
        PlaybackEngineBridge.mediaHttpClient = musicRepository.mediaOkHttpClient
        PlaybackEngineBridge.localResolverDao = localResolverDatabase.localResolverDao()
        PlaybackEngineBridge.directMultichannelMonitor = directMultichannelMonitor
        playerController.onWidgetStateDirty = { state ->
            MusicWidgetUpdater.requestUpdate(appContext, state)
        }
        // Debounced cold-start incremental local audio scan (keeps startup instantaneous)
        applicationScope.launch(Dispatchers.IO) {
            delay(3_000L)
            runCatching { localLibraryIndexer.syncIncremental() }
                .onFailure { if (it is CancellationException) throw it }
        }
        // Warm up stream extraction in background only when internet is available, and re-warm on reconnect.
        applicationScope.launch(Dispatchers.IO) {
            var wasOnline = networkMonitor.isOnline.value
            if (wasOnline) {
                runCatching { musicRepository.prewarm() }
                    .onFailure { if (it is CancellationException) throw it }
            }
            networkMonitor.isOnline.collect { online ->
                if (online && !wasOnline) {
                    runCatching { musicRepository.onNetworkReconnected() }
                        .onFailure { if (it is CancellationException) throw it }
                }
                wasOnline = online
            }
        }
    }
}

class SamsungMusicApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    val isContainerReady: Boolean
        get() = ::container.isInitialized

    private val imageOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(Ipv4PreferredDns())
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 16
                },
            )
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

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
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageOkHttpClient },
                        cacheStrategy = { CacheStrategy.DEFAULT },
                    ),
                )
            }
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
                    .maxSizeBytes(300L * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(120)
            .build()
}
