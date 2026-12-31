package com.noah060315.oneuimusic.widget

import android.app.PendingIntent
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

object MusicWidgetUpdater {
    const val ACTION_TOGGLE_PLAY_PAUSE = "com.noah060315.oneuimusic.widget.ACTION_TOGGLE_PLAY_PAUSE"
    const val ACTION_SKIP_NEXT = "com.noah060315.oneuimusic.widget.ACTION_SKIP_NEXT"
    const val ACTION_SKIP_PREVIOUS = "com.noah060315.oneuimusic.widget.ACTION_SKIP_PREVIOUS"
    const val ACTION_TOGGLE_SHUFFLE = "com.noah060315.oneuimusic.widget.ACTION_TOGGLE_SHUFFLE"
    const val ACTION_CYCLE_REPEAT = "com.noah060315.oneuimusic.widget.ACTION_CYCLE_REPEAT"
    const val ACTION_PLAY_QUEUE_INDEX = "com.noah060315.oneuimusic.widget.ACTION_PLAY_QUEUE_INDEX"
    const val EXTRA_QUEUE_INDEX = "com.noah060315.oneuimusic.widget.EXTRA_QUEUE_INDEX"

    private val widgetExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("MusicWidgetUpdater", "Unhandled widget update exception", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + widgetExceptionHandler)
    private var updateJob: Job? = null

    @Volatile
    private var cachedArtUrl: String? = null

    @Volatile
    private var cachedArtBitmap: Bitmap? = null

    fun requestUpdate(context: Context, state: PlayerUiState) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val playerIds = manager.getAppWidgetIds(ComponentName(appContext, PlayerWidgetProvider::class.java))
        val queueIds = manager.getAppWidgetIds(ComponentName(appContext, PlayerQueueWidgetProvider::class.java))
        if (playerIds.isEmpty() && queueIds.isEmpty()) return

        updateJob?.cancel()
        updateJob = scope.launch {
            val coverUrl = state.currentTrack?.thumbnailUrl
            val coverBitmap = loadCoverBitmap(appContext, coverUrl)
            val systemIsDark = WidgetPrefs.isSystemDarkMode(appContext)

            playerIds.forEach { widgetId ->
                val config = WidgetPrefs.loadConfig(appContext, widgetId)
                val views = buildWidgetRemoteViews(
                    context = appContext,
                    widgetId = widgetId,
                    isQueueWidget = false,
                    providerClass = PlayerWidgetProvider::class.java,
                    options = manager.getAppWidgetOptions(widgetId),
                    config = config,
                    systemIsDark = systemIsDark,
                    state = state,
                    coverBitmap = coverBitmap,
                )
                runCatching { manager.updateAppWidget(widgetId, views) }
            }

            queueIds.forEach { widgetId ->
                val config = WidgetPrefs.loadConfig(appContext, widgetId)
                val views = buildWidgetRemoteViews(
                    context = appContext,
                    widgetId = widgetId,
                    isQueueWidget = true,
                    providerClass = PlayerQueueWidgetProvider::class.java,
                    options = manager.getAppWidgetOptions(widgetId),
                    config = config,
                    systemIsDark = systemIsDark,
                    state = state,
                    coverBitmap = coverBitmap,
                )
                runCatching { manager.updateAppWidget(widgetId, views) }
            }
        }
    }

    internal suspend fun loadCoverBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) {
            cachedArtUrl = null
            cachedArtBitmap = null
            return null
        }
        val existing = cachedArtBitmap
        if (url == cachedArtUrl && existing != null && !existing.isRecycled) {
            return existing
        }
        val loaded = runCatching {
            val loader = SingletonImageLoader.get(context.applicationContext)
            val request = ArtworkCache.buildRequest(context.applicationContext, url)
                .newBuilder()
                .allowHardware(false)
                .size(256)
                .build()
            val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
            val raw = (result.image as? BitmapImage)?.bitmap ?: return@runCatching null
            if (raw.config == Bitmap.Config.HARDWARE) {
                raw.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                raw
            }
        }.getOrNull()
        if (loaded != null && !loaded.isRecycled) {
            cachedArtUrl = url
            cachedArtBitmap = loaded
        }
        return loaded
    }

    internal fun loadWallpaperBitmap(context: Context): Bitmap? = runCatching {
        val drawable = WallpaperManager.getInstance(context.applicationContext).drawable ?: return@runCatching null
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, 128, 128)
        drawable.draw(canvas)
        bmp
    }.getOrNull()

    private fun buildWidgetRemoteViews(
        context: Context,
        widgetId: Int,
        isQueueWidget: Boolean,
        providerClass: Class<*>,
        options: Bundle?,
        config: WidgetConfig,
        systemIsDark: Boolean,
        state: PlayerUiState,
        coverBitmap: Bitmap?,
    ): RemoteViews {
        val density = context.resources.displayMetrics.density
        val isDark = resolveWidgetDarkMode(config, systemIsDark)
        val layoutId = if (isQueueWidget) R.layout.widget_player_queue_4x2 else R.layout.widget_player_4x1
        val views = RemoteViews(context.packageName, layoutId)

        val bgW = ((options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)?.takeIf { it > 0 } ?: 320) * density)
            .roundToInt().coerceIn(280, 720)
        val defaultH = if (isQueueWidget) 156 else 74
        val bgH = ((options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: defaultH) * density)
            .roundToInt().coerceIn(96, 360)
        val bgCornerPx = 26f * density

        val wallpaperBitmap = if (config.blendWallpaper) loadWallpaperBitmap(context) else null
        val adaptivePalette = if (state.currentTrack != null && coverBitmap != null && !coverBitmap.isRecycled) {
            com.noah060315.oneuimusic.ui.components.ArtworkPaletteExtractor.extractFromBitmap(coverBitmap)
        } else {
            null
        }
        val bgBitmap = WidgetBlurredArtRenderer.renderWidgetBackground(
            coverBitmap = coverBitmap,
            widthPx = bgW,
            heightPx = bgH,
            cornerRadiusPx = bgCornerPx,
            isDark = isDark,
            alphaPercent = config.alphaPercent,
            blurBackground = config.blurBackground,
            wallpaperBitmap = wallpaperBitmap,
            primaryDeepArgb = adaptivePalette?.primaryDeepArgb,
            secondaryDeepArgb = adaptivePalette?.secondaryDeepArgb,
        )
        wallpaperBitmap?.recycle()
        views.setImageViewBitmap(R.id.widget_bg, bgBitmap)

        val primaryText = if (isDark) Color.WHITE else Color.parseColor("#18181D")
        val secondaryText = if (isDark) Color.parseColor("#CCFFFFFF") else Color.parseColor("#B018181D")
        val activeAccent = Color.parseColor("#3E91FF")

        val track = state.currentTrack
        views.setTextViewText(R.id.widget_title, track?.title ?: context.getString(R.string.app_name))
        views.setTextViewText(R.id.widget_artist, track?.artist ?: "Tap to play")
        views.setTextColor(R.id.widget_title, primaryText)
        views.setTextColor(R.id.widget_artist, secondaryText)

        if (coverBitmap != null && !coverBitmap.isRecycled) {
            val artSizePx = (54f * density).roundToInt().coerceIn(96, 220)
            val roundedArt = WidgetBlurredArtRenderer.renderRoundedArtwork(
                source = coverBitmap,
                sizePx = artSizePx,
                cornerRadiusPx = 16f * density,
            )
            views.setImageViewBitmap(R.id.widget_artwork, roundedArt)
        } else {
            views.setImageViewResource(R.id.widget_artwork, R.drawable.widget_cover_placeholder)
        }

        // Control icons and active tinting
        views.setImageViewResource(
            R.id.widget_btn_play_pause,
            if (state.isPlaying) R.drawable.ic_oui_control_pause else R.drawable.ic_oui_control_play,
        )
        val repeatIcon = when (state.repeatMode) {
            RepeatMode.OFF -> R.drawable.ic_oui_repeat
            RepeatMode.ALL -> R.drawable.ic_oui_repeat
            RepeatMode.ONE -> R.drawable.ic_oui_repeat_1
        }
        views.setImageViewResource(R.id.widget_btn_repeat, repeatIcon)

        views.setInt(R.id.widget_btn_shuffle, "setColorFilter", if (state.shuffleEnabled) activeAccent else primaryText)
        views.setInt(R.id.widget_btn_prev, "setColorFilter", primaryText)
        views.setInt(R.id.widget_btn_play_pause, "setColorFilter", primaryText)
        views.setInt(R.id.widget_btn_next, "setColorFilter", primaryText)
        views.setInt(
            R.id.widget_btn_repeat,
            "setColorFilter",
            if (state.repeatMode != RepeatMode.OFF) activeAccent else primaryText,
        )

        // Launch Now Playing on root/artwork/title tap
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
        }
        val openAppPi = PendingIntent.getActivity(
            context,
            widgetId * 20 + 1,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.widget_artwork, openAppPi)
        views.setOnClickPendingIntent(R.id.widget_title, openAppPi)
        views.setOnClickPendingIntent(R.id.widget_artist, openAppPi)

        // Transport broadcast actions
        views.setOnClickPendingIntent(
            R.id.widget_btn_shuffle,
            broadcastPendingIntent(context, providerClass, ACTION_TOGGLE_SHUFFLE, widgetId * 20 + 2),
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_prev,
            broadcastPendingIntent(context, providerClass, ACTION_SKIP_PREVIOUS, widgetId * 20 + 3),
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_play_pause,
            broadcastPendingIntent(context, providerClass, ACTION_TOGGLE_PLAY_PAUSE, widgetId * 20 + 4),
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_next,
            broadcastPendingIntent(context, providerClass, ACTION_SKIP_NEXT, widgetId * 20 + 5),
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_repeat,
            broadcastPendingIntent(context, providerClass, ACTION_CYCLE_REPEAT, widgetId * 20 + 6),
        )

        if (isQueueWidget) {
            views.setInt(
                R.id.widget_queue_container,
                "setBackgroundResource",
                if (isDark) R.drawable.widget_queue_inner_dark else R.drawable.widget_queue_inner_light,
            )

            val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 140
            val maxVisibleRows = if (minHeightDp >= 180) 3 else 2
            val queue = state.queue
            val startIdx = if (queue.isEmpty()) 0 else state.currentIndex.coerceIn(0, queue.lastIndex)

            val rowIds = intArrayOf(R.id.widget_queue_row_0, R.id.widget_queue_row_1, R.id.widget_queue_row_2)
            val titleIds = intArrayOf(R.id.widget_queue_title_0, R.id.widget_queue_title_1, R.id.widget_queue_title_2)
            val artistIds = intArrayOf(R.id.widget_queue_artist_0, R.id.widget_queue_artist_1, R.id.widget_queue_artist_2)

            if (queue.isEmpty()) {
                views.setViewVisibility(R.id.widget_queue_container, View.VISIBLE)
                views.setViewVisibility(rowIds[0], View.VISIBLE)
                views.setTextViewText(titleIds[0], "No songs in queue")
                views.setTextViewText(artistIds[0], "Open Samsung Music to start listening")
                views.setTextColor(titleIds[0], primaryText)
                views.setTextColor(artistIds[0], secondaryText)
                views.setViewVisibility(R.id.widget_queue_eq_0, View.GONE)
                views.setOnClickPendingIntent(rowIds[0], openAppPi)
                views.setViewVisibility(rowIds[1], View.GONE)
                views.setViewVisibility(rowIds[2], View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_queue_container, View.VISIBLE)
                for (offset in 0 until 3) {
                    val queueIdx = startIdx + offset
                    if (offset < maxVisibleRows && queueIdx < queue.size) {
                        val rowTrack = queue[queueIdx]
                        val isCurrent = offset == 0
                        views.setViewVisibility(rowIds[offset], View.VISIBLE)
                        views.setTextViewText(titleIds[offset], rowTrack.title)
                        views.setTextViewText(artistIds[offset], rowTrack.artist)
                        views.setTextColor(titleIds[offset], if (isCurrent) activeAccent else primaryText)
                        views.setTextColor(
                            artistIds[offset],
                            if (isCurrent) Color.parseColor("#B83E91FF") else secondaryText,
                        )
                        if (isCurrent) {
                            views.setViewVisibility(R.id.widget_queue_eq_0, View.VISIBLE)
                            views.setInt(R.id.widget_queue_eq_0, "setColorFilter", activeAccent)
                        }
                        val rowPi = broadcastPendingIntent(
                            context = context,
                            providerClass = providerClass,
                            action = ACTION_PLAY_QUEUE_INDEX,
                            requestCode = widgetId * 20 + 10 + offset,
                            queueIndex = queueIdx,
                        )
                        views.setOnClickPendingIntent(rowIds[offset], rowPi)
                    } else {
                        views.setViewVisibility(rowIds[offset], View.GONE)
                    }
                }
            }
        }

        return views
    }

    private fun broadcastPendingIntent(
        context: Context,
        providerClass: Class<*>,
        action: String,
        requestCode: Int,
        queueIndex: Int = -1,
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply {
            this.action = action
            if (queueIndex >= 0) {
                putExtra(EXTRA_QUEUE_INDEX, queueIndex)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
