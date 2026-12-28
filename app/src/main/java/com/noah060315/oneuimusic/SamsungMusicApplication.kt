package com.noah060315.oneuimusic

import android.app.Application
import android.content.Context
import android.os.Build
import com.noah060315.oneuimusic.data.FeedCacheStore
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.NetworkMonitor
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.player.AudioRouteMonitor
import com.noah060315.oneuimusic.player.MusicPlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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
        // Warm up stream extraction in background only when internet is available.
        applicationScope.launch(Dispatchers.IO) {
            if (networkMonitor.isOnline.value) {
                musicRepository.prewarm()
            }
        }
    }
}

class SamsungMusicApplication : Application() {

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
}
