package com.noah060315.oneuimusic

import android.app.Application
import android.content.Context
import android.os.Build
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.player.MusicPlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val musicRepository = InnerTubeMusicRepository(context.applicationContext)
    val preferencesRepository = UserPreferencesRepository(context.applicationContext)
    val playerController = MusicPlayerController(
        context = context.applicationContext,
        repository = musicRepository,
        preferencesRepository = preferencesRepository,
        scope = applicationScope,
    )

    init {
        // Warm up stream extraction in background so the first track plays faster.
        applicationScope.launch(Dispatchers.IO) {
            musicRepository.prewarm()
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
