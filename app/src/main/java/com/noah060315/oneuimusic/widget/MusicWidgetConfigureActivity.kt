package com.noah060315.oneuimusic.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiRadioRow
import com.noah060315.oneuimusic.ui.components.OneUiSwitch
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiMusicTheme
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Samsung Music-styled widget configuration screen matching the One UI design:
 * starry live preview (26dp outer, 16dp artwork, 18dp inner queue corners),
 * Background colour White/Black radios, 11-dot opacity slider, Match with Dark mode toggle,
 * Blurred cover background toggle, Blend with wallpaper toggle, and Cancel / Save bar.
 */
class MusicWidgetConfigureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
        val isQueueWidget = info?.provider?.className == PlayerQueueWidgetProvider::class.java.name
        val initialConfig = WidgetPrefs.loadConfig(this, appWidgetId)
        val app = application as? SamsungMusicApplication
        val playerState = runCatching { app?.container?.playerController?.state?.value }.getOrNull() ?: PlayerUiState()

        setContent {
            OneUiMusicTheme(themeMode = ThemeMode.DARK) {
                WidgetConfigureScreen(
                    initialConfig = initialConfig,
                    isQueueWidget = isQueueWidget,
                    playerState = playerState,
                    onCancel = { finish() },
                    onSave = { config ->
                        WidgetPrefs.saveConfig(this, appWidgetId, config)
                        MusicWidgetUpdater.requestUpdate(this, playerState)
                        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(RESULT_OK, result)
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigureScreen(
    initialConfig: WidgetConfig,
    isQueueWidget: Boolean,
    playerState: PlayerUiState,
    onCancel: () -> Unit,
    onSave: (WidgetConfig) -> Unit,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    val systemIsDark = remember { WidgetPrefs.isSystemDarkMode(context) }
    var draft by remember { mutableStateOf(initialConfig) }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(playerState.currentTrack?.thumbnailUrl) {
        coverBitmap = MusicWidgetUpdater.loadCoverBitmap(context, playerState.currentTrack?.thumbnailUrl)
    }

    val effectiveDark = resolveWidgetDarkMode(draft, systemIsDark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OneUiText(
            text = "Samsung Music",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isQueueWidget) 204.dp else 132.dp)
                    .clip(RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center,
            ) {
                StarryPreviewBackdrop(modifier = Modifier.fillMaxSize())
                WidgetLivePreview(
                    config = draft,
                    isDark = effectiveDark,
                    isQueueWidget = isQueueWidget,
                    playerState = playerState,
                    coverBitmap = coverBitmap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            OneUiText(
                text = "Background colour",
                color = colors.onSurfaceLowest,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
            )

            OneUiGroupedCard {
                OneUiRadioRow(
                    label = "White",
                    selected = draft.bgColor == WidgetBgColor.WHITE,
                    enabled = !draft.matchDarkMode,
                    onClick = { draft = draft.copy(bgColor = WidgetBgColor.WHITE) },
                )
                OneUiInsetDivider(startInset = 54.dp)
                OneUiRadioRow(
                    label = "Black",
                    selected = draft.bgColor == WidgetBgColor.BLACK,
                    enabled = !draft.matchDarkMode,
                    onClick = { draft = draft.copy(bgColor = WidgetBgColor.BLACK) },
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OneUiGroupedCard {
                DiscreteOpacitySliderRow(
                    alphaPercent = draft.alphaPercent,
                    onAlphaChange = { draft = draft.copy(alphaPercent = it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OneUiGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { draft = draft.copy(matchDarkMode = !draft.matchDarkMode) }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OneUiText(
                        text = "Match with Dark mode",
                        color = colors.onSurfaceHighest,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    OneUiSwitch(
                        checked = draft.matchDarkMode,
                        onCheckedChange = { draft = draft.copy(matchDarkMode = it) },
                    )
                }

                OneUiInsetDivider(startInset = 18.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { draft = draft.copy(blurBackground = !draft.blurBackground) }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OneUiText(
                            text = "Blurred cover background",
                            color = colors.onSurfaceHighest,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Normal,
                        )
                        OneUiText(
                            text = "Use frosted album art behind controls",
                            color = colors.onSurfaceLowest,
                            fontSize = 12.sp,
                        )
                    }
                    OneUiSwitch(
                        checked = draft.blurBackground,
                        onCheckedChange = { draft = draft.copy(blurBackground = it) },
                    )
                }

                OneUiInsetDivider(startInset = 18.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { draft = draft.copy(blendWallpaper = !draft.blendWallpaper) }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OneUiText(
                            text = "Blend with wallpaper",
                            color = colors.onSurfaceHighest,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Normal,
                        )
                        OneUiText(
                            text = "Blur home wallpaper beneath frosted glass",
                            color = colors.onSurfaceLowest,
                            fontSize = 12.sp,
                        )
                    }
                    OneUiSwitch(
                        checked = draft.blendWallpaper,
                        onCheckedChange = { draft = draft.copy(blendWallpaper = it) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Bottom equal-weight Cancel | Save bar matching One UI widget configure screen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(OneUiShapes.Pill)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onCancel,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiText(
                    text = "Cancel",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(OneUiShapes.Pill)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = { onSave(draft) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiText(
                    text = "Save",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun StarryPreviewBackdrop(modifier: Modifier = Modifier) {
    val stars = remember {
        val rng = Random(42)
        List(70) {
            Triple(rng.nextFloat(), rng.nextFloat(), 0.7f + rng.nextFloat() * 1.4f)
        }
    }
    Canvas(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(Color(0xFF060B18), Color(0xFF0E1D38), Color(0xFF091224)),
            ),
        ),
    ) {
        stars.forEach { (fx, fy, r) ->
            drawCircle(
                color = Color.White.copy(alpha = 0.25f + (r / 2.2f) * 0.45f),
                radius = r.dp.toPx() * 0.65f,
                center = Offset(fx * size.width, fy * size.height),
            )
        }
    }
}

@Composable
private fun WidgetLivePreview(
    config: WidgetConfig,
    isDark: Boolean,
    isQueueWidget: Boolean,
    playerState: PlayerUiState,
    coverBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { 26.dp.toPx() }
    val previewHeightDp = if (isQueueWidget) 152.dp else 72.dp
    val wallpaperBitmap = remember(config.blendWallpaper) {
        if (config.blendWallpaper) MusicWidgetUpdater.loadWallpaperBitmap(context) else null
    }
    val previewBgBitmap = remember(coverBitmap, wallpaperBitmap, isDark, config.alphaPercent, config.blurBackground, config.blendWallpaper, isQueueWidget) {
        WidgetBlurredArtRenderer.renderWidgetBackground(
            coverBitmap = coverBitmap,
            widthPx = 640,
            heightPx = if (isQueueWidget) 304 else 144,
            cornerRadiusPx = cornerRadiusPx,
            isDark = isDark,
            alphaPercent = config.alphaPercent,
            blurBackground = config.blurBackground,
            wallpaperBitmap = wallpaperBitmap,
        )
    }

    val fg = if (isDark) Color.White else Color(0xFF18181D)
    val fgSub = if (isDark) Color.White.copy(alpha = 0.78f) else Color(0xFF18181D).copy(alpha = 0.72f)
    val accent = Color(0xFF3E91FF)
    val shape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .height(previewHeightDp)
            .clip(shape),
    ) {
        Image(
            bitmap = previewBgBitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (coverBitmap != null && !coverBitmap.isRecycled) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        OneUiIcon(
                            resId = R.drawable.ic_oui_audio,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    OneUiText(
                        text = playerState.currentTrack?.title ?: "Track",
                        color = fg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OneUiText(
                        text = playerState.currentTrack?.artist ?: "Artist",
                        color = fgSub,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OneUiIcon(
                            resId = R.drawable.ic_oui_shuffle,
                            contentDescription = null,
                            tint = if (playerState.shuffleEnabled) accent else fg,
                            modifier = Modifier.size(16.dp),
                        )
                        OneUiIcon(
                            resId = R.drawable.ic_oui_skip_previous,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(18.dp),
                        )
                        OneUiIcon(
                            resId = if (playerState.isPlaying) {
                                R.drawable.ic_oui_control_pause
                            } else {
                                R.drawable.ic_oui_control_play
                            },
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(20.dp),
                        )
                        OneUiIcon(
                            resId = R.drawable.ic_oui_skip_next,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(18.dp),
                        )
                        OneUiIcon(
                            resId = if (playerState.repeatMode == RepeatMode.ONE) {
                                R.drawable.ic_oui_repeat_1
                            } else {
                                R.drawable.ic_oui_repeat
                            },
                            contentDescription = null,
                            tint = if (playerState.repeatMode != RepeatMode.OFF) accent else fg,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            if (isQueueWidget) {
                val queueBg = if (isDark) Color(0x40141418) else Color(0x55FFFFFF)
                val firstTitle = playerState.queue.getOrNull(playerState.currentIndex)?.title ?: "Track"
                val firstArtist = playerState.queue.getOrNull(playerState.currentIndex)?.artist ?: "Artist"
                val secondTitle = playerState.queue.getOrNull(playerState.currentIndex + 1)?.title ?: "Track"
                val secondArtist = playerState.queue.getOrNull(playerState.currentIndex + 1)?.artist ?: "Artist"

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(queueBg)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = firstTitle,
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = firstArtist,
                                color = accent.copy(alpha = 0.78f),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OneUiIcon(
                            resId = R.drawable.ic_oui_wave,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Column {
                        OneUiText(
                            text = secondTitle,
                            color = fg,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OneUiText(
                            text = secondArtist,
                            color = fgSub,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscreteOpacitySliderRow(
    alphaPercent: Int,
    onAlphaChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var widthPx by remember { mutableStateOf(1f) }

    fun snapPercent(x: Float): Int {
        val ratio = (x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (ratio * 10f).roundToInt().coerceIn(0, 10) * 10
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiText(
            text = "$alphaPercent%",
            color = colors.onSurfaceHighest,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.width(46.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { pos -> onAlphaChange(snapPercent(pos.x)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onAlphaChange(snapPercent(change.position.x))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padX = 10.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val cy = size.height / 2f
                val step = alphaPercent.coerceIn(0, 100) / 10

                for (i in 0..10) {
                    val cx = padX + usableW * (i / 10f)
                    if (i == step) {
                        drawCircle(
                            color = Color.Black,
                            radius = 9.5.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = colors.primaryHigh,
                            radius = 9.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    } else {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.34f),
                            radius = 2.6.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
        }
    }
}
