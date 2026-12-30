package com.noah060315.oneuimusic

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noah060315.oneuimusic.ui.MainScreen
import com.noah060315.oneuimusic.ui.components.SamsungBlurMode
import com.noah060315.oneuimusic.ui.theme.DarkOneUiColors
import com.noah060315.oneuimusic.ui.theme.LightOneUiColors
import com.noah060315.oneuimusic.ui.theme.OneUiMusicTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import com.noah060315.oneuimusic.ui.viewmodel.MainViewModel
import androidx.compose.ui.graphics.toArgb

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val container = (application as SamsungMusicApplication).container
        MainViewModel.Factory(
            repository = container.musicRepository,
            preferencesRepository = container.preferencesRepository,
            playerController = container.playerController,
            feedCacheStore = container.feedCacheStore,
            networkMonitor = container.networkMonitor,
            localMusicRepository = container.localMusicRepository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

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
                MainScreen(viewModel = viewModel)
            }
        }
    }
}
