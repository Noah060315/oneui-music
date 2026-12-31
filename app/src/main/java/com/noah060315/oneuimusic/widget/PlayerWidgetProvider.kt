package com.noah060315.oneuimusic.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.player.PlayerUiState

abstract class BaseMusicWidgetProvider : AppWidgetProvider() {

    private fun currentState(context: Context): PlayerUiState {
        val app = context.applicationContext as? SamsungMusicApplication ?: return PlayerUiState()
        if (!app.isContainerReady) return PlayerUiState()
        return runCatching { app.container.playerController.state.value }.getOrElse { PlayerUiState() }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        MusicWidgetUpdater.requestUpdate(context, currentState(context))
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        MusicWidgetUpdater.requestUpdate(context, currentState(context))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.deleteConfig(context, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val app = context.applicationContext as? SamsungMusicApplication ?: return
        if (!app.isContainerReady) return
        val controller = runCatching { app.container.playerController }.getOrNull() ?: return

        when (action) {
            MusicWidgetUpdater.ACTION_TOGGLE_PLAY_PAUSE -> {
                if (controller.state.value.currentTrack == null) {
                    val open = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    runCatching { context.startActivity(open) }
                } else {
                    controller.togglePlayPause()
                }
            }
            MusicWidgetUpdater.ACTION_SKIP_NEXT -> controller.skipNext()
            MusicWidgetUpdater.ACTION_SKIP_PREVIOUS -> controller.skipPrevious()
            MusicWidgetUpdater.ACTION_TOGGLE_SHUFFLE -> controller.toggleShuffle()
            MusicWidgetUpdater.ACTION_CYCLE_REPEAT -> controller.cycleRepeatMode()
            MusicWidgetUpdater.ACTION_PLAY_QUEUE_INDEX -> {
                val idx = intent.getIntExtra(MusicWidgetUpdater.EXTRA_QUEUE_INDEX, -1)
                if (idx >= 0) controller.playQueueIndex(idx)
            }
        }
    }
}

class PlayerWidgetProvider : BaseMusicWidgetProvider()
