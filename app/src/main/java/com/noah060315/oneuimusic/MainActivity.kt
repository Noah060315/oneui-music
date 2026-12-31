package com.noah060315.oneuimusic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noah060315.oneuimusic.player.PlaybackEngineBridge
import com.noah060315.oneuimusic.ui.MainScreen
import com.noah060315.oneuimusic.ui.components.SamsungBlurMode
import com.noah060315.oneuimusic.ui.theme.DarkOneUiColors
import com.noah060315.oneuimusic.ui.theme.LightOneUiColors
import com.noah060315.oneuimusic.ui.theme.OneUiMusicTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import com.noah060315.oneuimusic.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private var openQueueFromIntent by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* MediaSession handles graceful fallback if denied */ }

    private val viewModel: MainViewModel by viewModels {
        val container = (application as SamsungMusicApplication).container
        MainViewModel.Factory(
            repository = container.musicRepository,
            preferencesRepository = container.preferencesRepository,
            playerController = container.playerController,
            feedCacheStore = container.feedCacheStore,
            networkMonitor = container.networkMonitor,
            localMusicRepository = container.localMusicRepository,
            localLibraryIndexer = container.localLibraryIndexer,
            localResolverDao = container.localResolverDatabase.localResolverDao(),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        handleLaunchIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
            val isDark = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            LaunchedEffect(prefs.blurConfig.mode, isNowPlayingOpen, isDark) {
                if (prefs.blurConfig.mode == SamsungBlurMode.WINDOW && isNowPlayingOpen) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                    val bgColor = if (isDark) DarkOneUiColors.background else LightOneUiColors.background
                    window.setBackgroundDrawable(ColorDrawable(bgColor.toArgb()))
                }
            }

            OneUiMusicTheme(themeMode = prefs.themeMode) {
                MainScreen(
                    viewModel = viewModel,
                    openQueueRequested = openQueueFromIntent,
                    onOpenQueueHandled = { openQueueFromIntent = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        PlaybackEngineBridge.isMainActivityForeground = true
    }

    override fun onStop() {
        PlaybackEngineBridge.isMainActivityForeground = false
        PlaybackEngineBridge.lastMainActivityStopElapsedMs = SystemClock.elapsedRealtime()
        val app = application as? SamsungMusicApplication
        if (app != null && app.isContainerReady) {
            if (!isChangingConfigurations && !PlaybackEngineBridge.backgroundPlaybackEnabled) {
                app.container.playerController.pauseIfPlaying()
            }
            app.container.playerController.flushPersistedPlaybackState()
        }
        super.onStop()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val wantsQueue = intent.getBooleanExtra(EXTRA_OPEN_QUEUE, false)
        val wantsNowPlaying = intent.getBooleanExtra(EXTRA_OPEN_NOW_PLAYING, false) || wantsQueue
        if (wantsNowPlaying) {
            openQueueFromIntent = wantsQueue
            viewModel.requestOpenNowPlayingOnLaunch()
            intent.removeExtra(EXTRA_OPEN_NOW_PLAYING)
            intent.removeExtra(EXTRA_OPEN_QUEUE)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "com.noah060315.oneuimusic.EXTRA_OPEN_NOW_PLAYING"
        const val EXTRA_OPEN_QUEUE = "com.noah060315.oneuimusic.EXTRA_OPEN_QUEUE"
    }
}
