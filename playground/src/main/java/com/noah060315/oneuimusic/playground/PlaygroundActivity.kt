package com.noah060315.oneuimusic.playground

import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.playground.ui.components.ArtworkCard
import com.noah060315.oneuimusic.playground.ui.components.FloatingBlurCustomizerOverlay
import com.noah060315.oneuimusic.playground.ui.components.LocalSamsungBlurConfig
import com.noah060315.oneuimusic.playground.ui.components.LocalSamsungBlurStatusCallback
import com.noah060315.oneuimusic.playground.ui.components.MiniPlayerMetrics
import com.noah060315.oneuimusic.playground.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.playground.ui.components.OneUiMiniPlayer
import com.noah060315.oneuimusic.playground.ui.components.SamsungBlurApi
import com.noah060315.oneuimusic.playground.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.playground.ui.components.SamsungBlurMode
import com.noah060315.oneuimusic.playground.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.playground.ui.screens.NowPlayingMetrics
import com.noah060315.oneuimusic.playground.ui.screens.NowPlayingSheet
import com.noah060315.oneuimusic.playground.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.playground.ui.theme.OneUiMusicTheme
import com.noah060315.oneuimusic.playground.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.playground.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.playground.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class PlaygroundActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.DARK) }
            var blurConfig by remember { mutableStateOf(SamsungBlurConfig()) }
            var blurStatus by remember { mutableStateOf(SamsungBlurApi.initialStatus()) }
            val isDark = themeMode != ThemeMode.LIGHT

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                )
            }

            OneUiMusicTheme(themeMode = themeMode) {
                val bgColor = OneUiTheme.colors.background
                LaunchedEffect(blurConfig.mode, bgColor) {
                    if (blurConfig.mode == SamsungBlurMode.WINDOW) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                        window.setBackgroundDrawable(ColorDrawable(bgColor.toArgb()))
                    }
                }

                CompositionLocalProvider(
                    LocalSamsungBlurConfig provides blurConfig,
                    LocalSamsungBlurStatusCallback provides { blurStatus = it },
                ) {
                    NowPlayingPlaygroundRoot(
                        themeMode = themeMode,
                        onToggleTheme = {
                            themeMode = if (themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                        },
                        blurConfig = blurConfig,
                        onBlurConfigChange = { blurConfig = it },
                        onResetBlurConfig = { blurConfig = SamsungBlurConfig() },
                        blurStatus = blurStatus,
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingPlaygroundRoot(
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    blurConfig: SamsungBlurConfig,
    onBlurConfigChange: (SamsungBlurConfig) -> Unit,
    onResetBlurConfig: () -> Unit,
    blurStatus: com.noah060315.oneuimusic.playground.ui.components.SamsungBlurStatus,
) {
    val colors = OneUiTheme.colors
    var playerState by remember { mutableStateOf(MockCatalog.initialPlayerState()) }
    var isNowPlayingOpen by remember { mutableStateOf(true) }
    var openNowPlayingToQueue by remember { mutableStateOf(false) }
    var likedTrackIds by remember { mutableStateOf(setOf("the_door")) }
    var dislikedTrackIds by remember { mutableStateOf(emptySet<String>()) }
    var mockPlaylists by remember { mutableStateOf(MockCatalog.initialPlaylists) }

    val selectTrackByIndex: (Int) -> Unit = { rawIndex ->
        val queue = playerState.queue
        if (queue.isNotEmpty()) {
            val wrapped = ((rawIndex % queue.size) + queue.size) % queue.size
            val nextTrack = queue[wrapped]
            playerState = playerState.copy(
                currentTrack = nextTrack,
                currentIndex = wrapped,
                positionMs = 0L,
                durationMs = (nextTrack.durationSeconds ?: 210) * 1000L,
                lyrics = MockCatalog.lyricsFor(nextTrack),
            )
        }
    }

    val skipNext: () -> Unit = {
        val queue = playerState.queue
        if (queue.size > 1 && playerState.shuffleEnabled) {
            val candidates = queue.indices.filter { it != playerState.currentIndex }
            selectTrackByIndex(candidates.random())
        } else {
            selectTrackByIndex(playerState.currentIndex + 1)
        }
    }

    val skipPrevious: () -> Unit = {
        if (playerState.positionMs > 4_000L) {
            playerState = playerState.copy(positionMs = 0L)
        } else {
            selectTrackByIndex(playerState.currentIndex - 1)
        }
    }

    // Silent simulated playback ticker so timelines, seekbar, and lyrics stay alive with zero audio.
    LaunchedEffect(
        playerState.isPlaying,
        playerState.isBuffering,
        playerState.currentIndex,
        playerState.repeatMode,
    ) {
        while (playerState.isPlaying && !playerState.isBuffering) {
            delay(200L)
            val duration = playerState.durationMs.coerceAtLeast(1_000L)
            val nextPos = playerState.positionMs + 200L
            if (nextPos >= duration) {
                if (playerState.repeatMode == RepeatMode.ONE) {
                    playerState = playerState.copy(positionMs = 0L)
                } else {
                    val queue = playerState.queue
                    if (queue.isNotEmpty()) {
                        val nextIndex = (playerState.currentIndex + 1) % queue.size
                        val nextTrack = queue[nextIndex]
                        playerState = playerState.copy(
                            currentTrack = nextTrack,
                            currentIndex = nextIndex,
                            positionMs = 0L,
                            durationMs = (nextTrack.durationSeconds ?: 210) * 1000L,
                            lyrics = MockCatalog.lyricsFor(nextTrack),
                        )
                    } else {
                        playerState = playerState.copy(positionMs = 0L)
                    }
                }
            } else {
                playerState = playerState.copy(positionMs = nextPos)
            }
        }
    }

    BackHandler(enabled = isNowPlayingOpen) {
        isNowPlayingOpen = false
    }

    val activeTrack = playerState.currentTrack ?: return
    val expandProgress = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()
    var hideOverlayArtwork by remember(activeTrack.id) { mutableStateOf(false) }

    LaunchedEffect(isNowPlayingOpen) {
        if (isNowPlayingOpen) {
            expandProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 420,
                    easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f),
                ),
            )
        } else {
            expandProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 360,
                    easing = CubicBezierEasing(0.32f, 0.0f, 0.2f, 1.0f),
                ),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (blurConfig.mode == SamsungBlurMode.WINDOW) Color.Transparent else colors.background),
    ) {
        // Minimal clean canvas visible when collapsed to the floating OneUiMiniPlayer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Now Playing Lab",
                color = colors.onSurfaceHighest,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${activeTrack.artist} • ${activeTrack.title} (No audio mockup)",
                color = colors.onSurfaceLowest,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(24.dp))

            PlaygroundPillButton(
                label = "Open Now Playing",
                containerColor = colors.primary,
                contentColor = Color.White,
                onClick = {
                    openNowPlayingToQueue = false
                    isNowPlayingOpen = true
                },
            )
            Spacer(modifier = Modifier.height(10.dp))
            PlaygroundPillButton(
                label = "Theme: ${if (themeMode == ThemeMode.DARK) "Dark" else "Light"}",
                containerColor = colors.surfacePill,
                contentColor = colors.onSurfaceHighest,
                onClick = onToggleTheme,
            )
            Spacer(modifier = Modifier.height(10.dp))
            PlaygroundPillButton(
                label = "Buffering: ${if (playerState.isBuffering) "On" else "Off"}",
                containerColor = colors.surfacePill,
                contentColor = colors.onSurfaceHighest,
                onClick = {
                    playerState = playerState.copy(isBuffering = !playerState.isBuffering)
                },
            )
        }

        // Exact unified expanding mini-player -> Now Playing morph overlay from MainScreen.kt
        val density = LocalDensity.current
        val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val trackId = activeTrack.id
        val isLiked = trackId in likedTrackIds
        val isDisliked = trackId in dislikedTrackIds

        var overlayCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var miniThumbRect by remember { mutableStateOf<Rect?>(null) }
        var nowPlayingArtRect by remember { mutableStateOf<Rect?>(null) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { overlayCoords = it },
        ) {
            val p = expandProgress.value.coerceIn(0f, 1f)
            val screenWidth = maxWidth
            val screenHeight = maxHeight
            val maxWidthPx = with(density) { screenWidth.toPx() }
            val maxHeightPx = with(density) { screenHeight.toPx() }

            val collapsedBottom = maxHeight - navBottomInset - 20.dp
            val collapsedTop = collapsedBottom - MiniPlayerMetrics.Height
            val collapsedLeft = MiniPlayerMetrics.HorizontalMargin
            val collapsedWidth = (maxWidth - MiniPlayerMetrics.HorizontalMargin * 2).coerceAtLeast(1.dp)

            val sheetLeft = lerp(collapsedLeft, 0.dp, p)
            val sheetTop = lerp(collapsedTop, 0.dp, p)
            val sheetWidth = lerp(collapsedWidth, maxWidth, p)
            val sheetHeight = lerp(MiniPlayerMetrics.Height, maxHeight, p)
            val sheetCorner = lerp(MiniPlayerMetrics.CornerRadius, 0.dp, p)
            val sheetShape = RoundedCornerShape(sheetCorner)
            val blurRadius = lerp(36.dp, 76.dp, p)
            val scrimAlpha = 0.28f + (0.48f - 0.28f) * p
            val bottomScrimExtra = -0.18f * p
            val topScrimExtra = 0.36f * p
            val sheetLeftPx = with(density) { sheetLeft.toPx() }
            val sheetTopPx = with(density) { sheetTop.toPx() }

            if (p > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = p * 0.54f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (isNowPlayingOpen) isNowPlayingOpen = false },
                        ),
                )
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(sheetLeftPx.roundToInt(), sheetTopPx.roundToInt()) }
                    .size(width = sheetWidth, height = sheetHeight)
                    .clip(sheetShape)
                    .then(
                        if (p < 0.98f) {
                            Modifier.border(
                                width = 0.6.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        colors.floatingBorderTop.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                                        colors.floatingBorderBottom.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                                    ),
                                ),
                                shape = sheetShape,
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                NativeBlurredCoverBackdrop(
                    imageUrl = activeTrack.thumbnailUrl,
                    title = activeTrack.title,
                    blurRadius = blurRadius,
                    scrimAlpha = scrimAlpha,
                    bottomScrimExtra = bottomScrimExtra,
                    topScrimExtra = topScrimExtra,
                    fluidBottomProgress = p,
                    showFrostedTexture = true,
                    blurConfig = blurConfig,
                    cornerRadius = sheetCorner,
                    modifier = Modifier.fillMaxSize(),
                )

                if (p > 0.02f) {
                    val nowPlayingAlpha = ((p - 0.28f) / 0.72f).coerceIn(0f, 1f)
                    NowPlayingSheet(
                        playerState = playerState,
                        isLiked = isLiked,
                        isDisliked = isDisliked,
                        isSignedIn = true,
                        playlists = mockPlaylists,
                        onDismiss = { isNowPlayingOpen = false },
                        onTogglePlayPause = {
                            playerState = playerState.copy(isPlaying = !playerState.isPlaying)
                        },
                        onSkipNext = skipNext,
                        onSkipPrevious = skipPrevious,
                        onSeekTo = { targetMs ->
                            playerState = playerState.copy(
                                positionMs = targetMs.coerceIn(0L, playerState.durationMs.coerceAtLeast(0L)),
                            )
                        },
                        onToggleShuffle = {
                            playerState = playerState.copy(shuffleEnabled = !playerState.shuffleEnabled)
                        },
                        onCycleRepeat = {
                            val nextRepeat = when (playerState.repeatMode) {
                                RepeatMode.OFF -> RepeatMode.ALL
                                RepeatMode.ALL -> RepeatMode.ONE
                                RepeatMode.ONE -> RepeatMode.OFF
                            }
                            playerState = playerState.copy(repeatMode = nextRepeat)
                        },
                        onToggleLike = {
                            likedTrackIds = if (trackId in likedTrackIds) {
                                likedTrackIds - trackId
                            } else {
                                dislikedTrackIds = dislikedTrackIds - trackId
                                likedTrackIds + trackId
                            }
                        },
                        onToggleDislike = {
                            dislikedTrackIds = if (trackId in dislikedTrackIds) {
                                dislikedTrackIds - trackId
                            } else {
                                likedTrackIds = likedTrackIds - trackId
                                dislikedTrackIds + trackId
                            }
                        },
                        onAddToPlaylist = { _, _ -> },
                        onCreatePlaylistWithTrack = { title, track ->
                            val newId = "pl_${mockPlaylists.size + 1}"
                            mockPlaylists = mockPlaylists + MediaCardItem(
                                id = newId,
                                title = title,
                                subtitle = "1 song • Mock playlist",
                                thumbnailUrl = track.thumbnailUrl,
                                kind = MediaKind.PLAYLIST,
                                playlistId = newId,
                            )
                        },
                        onSelectQueueTrack = { track ->
                            val idx = playerState.queue.indexOfFirst { it.id == track.id }
                            if (idx >= 0) selectTrackByIndex(idx)
                        },
                        showBackdrop = false,
                        showArtwork = p >= 0.995f || hideOverlayArtwork,
                        contentAlpha = nowPlayingAlpha,
                        onArtworkSlotPositioned = { coords ->
                            val root = overlayCoords
                            if (root != null && root.isAttached && coords.isAttached) {
                                val box = root.localBoundingBoxOf(coords, clipBounds = false)
                                val resting = Rect(
                                    left = box.left,
                                    top = box.top - sheetTopPx,
                                    right = box.right,
                                    bottom = box.bottom - sheetTopPx,
                                )
                                val prev = nowPlayingArtRect
                                if (prev == null ||
                                    abs(prev.left - resting.left) > 1f ||
                                    abs(prev.top - resting.top) > 1f ||
                                    abs(prev.width - resting.width) > 1f
                                ) {
                                    nowPlayingArtRect = resting
                                }
                            }
                        },
                        onOverlayArtworkHiddenChanged = { hidden ->
                            hideOverlayArtwork = hidden
                        },
                        openToQueue = openNowPlayingToQueue,
                        onOpenToQueueConsumed = {
                            openNowPlayingToQueue = false
                        },
                        onDragDeltaY = { dy ->
                            val delta = -dy / maxHeightPx.coerceAtLeast(1f)
                            coroutineScope.launch {
                                expandProgress.snapTo((expandProgress.value + delta).coerceIn(0f, 1f))
                            }
                        },
                        onDragEnd = { vy ->
                            val shouldDismiss = expandProgress.value < 0.65f || vy > 1100f
                            if (shouldDismiss) {
                                if (isNowPlayingOpen) {
                                    isNowPlayingOpen = false
                                } else {
                                    coroutineScope.launch {
                                        expandProgress.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 360f))
                                    }
                                }
                            } else {
                                coroutineScope.launch {
                                    expandProgress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 320f))
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .requiredSize(width = screenWidth, height = screenHeight),
                    )
                }

                if (p < 0.55f) {
                    val miniAlpha = (1f - p * 2.8f).coerceIn(0f, 1f)
                    OneUiMiniPlayer(
                        playerState = playerState,
                        onOpenNowPlaying = {
                            openNowPlayingToQueue = false
                            isNowPlayingOpen = true
                        },
                        onTogglePlayPause = {
                            playerState = playerState.copy(isPlaying = !playerState.isPlaying)
                        },
                        onSkipPrevious = skipPrevious,
                        onSkipNext = skipNext,
                        onOpenQueue = {
                            openNowPlayingToQueue = true
                            hideOverlayArtwork = true
                            isNowPlayingOpen = true
                        },
                        showBackdrop = false,
                        showThumbnail = p <= 0.005f || hideOverlayArtwork,
                        contentAlpha = miniAlpha,
                        onThumbnailPositioned = { coords ->
                            val root = overlayCoords
                            if (p <= 0.01f && root != null && root.isAttached && coords.isAttached) {
                                val box = root.localBoundingBoxOf(coords, clipBounds = false)
                                val prev = miniThumbRect
                                if (prev == null ||
                                    abs(prev.left - box.left) > 1f ||
                                    abs(prev.top - box.top) > 1f
                                ) {
                                    miniThumbRect = box
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    )
                }
            }

            // Shared-element morphing artwork gliding smoothly between mini-player and Now Playing
            if (p > 0.005f && p < 0.995f && !hideOverlayArtwork) {
                val fallbackMiniLeftPx = with(density) {
                    (collapsedLeft + MiniPlayerMetrics.ThumbnailStartPadding).toPx()
                }
                val fallbackMiniTopPx = with(density) {
                    (collapsedTop + (MiniPlayerMetrics.Height - MiniPlayerMetrics.ThumbnailSize) / 2).toPx()
                }
                val fallbackMiniSizePx = with(density) { MiniPlayerMetrics.ThumbnailSize.toPx() }
                val fallbackMini = Rect(
                    left = fallbackMiniLeftPx,
                    top = fallbackMiniTopPx,
                    right = fallbackMiniLeftPx + fallbackMiniSizePx,
                    bottom = fallbackMiniTopPx + fallbackMiniSizePx,
                )

                val fallbackArtDp = minOf(maxWidth - 44.dp, NowPlayingMetrics.ArtworkSize)
                val fallbackArtSizePx = with(density) { fallbackArtDp.toPx() }
                val fallbackArtLeftPx = (maxWidthPx - fallbackArtSizePx) / 2f
                val fallbackArtTopPx = with(density) {
                    statusTopInset.toPx() + 92.dp.toPx()
                }
                val fallbackFull = Rect(
                    left = fallbackArtLeftPx,
                    top = fallbackArtTopPx,
                    right = fallbackArtLeftPx + fallbackArtSizePx,
                    bottom = fallbackArtTopPx + fallbackArtSizePx,
                )

                val startRect = miniThumbRect ?: fallbackMini
                val endRect = nowPlayingArtRect ?: fallbackFull

                val morphedLeft = startRect.left + (endRect.left - startRect.left) * p
                val morphedTop = startRect.top + (endRect.top - startRect.top) * p
                val morphedWidth = startRect.width + (endRect.width - startRect.width) * p
                val morphedHeight = startRect.height + (endRect.height - startRect.height) * p
                val morphedWidthDp = with(density) { morphedWidth.toDp() }
                val morphedHeightDp = with(density) { morphedHeight.toDp() }
                val morphedCorner = lerp(MiniPlayerMetrics.ThumbnailCorner, NowPlayingMetrics.ArtworkCorner, p)
                val targetPlayScale = if (playerState.isPlaying) 1f else NowPlayingMetrics.PausedArtworkScale
                val morphedScale = 1f + (targetPlayScale - 1f) * p

                ArtworkCard(
                    imageUrl = activeTrack.thumbnailUrl,
                    title = activeTrack.title,
                    shape = RoundedCornerShape(morphedCorner),
                    labelSize = (9f + 15f * p).sp,
                    modifier = Modifier
                        .offset { IntOffset(morphedLeft.roundToInt(), morphedTop.roundToInt()) }
                        .size(width = morphedWidthDp, height = morphedHeightDp)
                        .graphicsLayer {
                            scaleX = morphedScale
                            scaleY = morphedScale
                        },
                )
            }
        }

        FloatingBlurCustomizerOverlay(
            config = blurConfig,
            onConfigChange = onBlurConfigChange,
            onReset = onResetBlurConfig,
            blurStatus = blurStatus,
            isNowPlayingOpen = isNowPlayingOpen,
            onToggleNowPlaying = {
                openNowPlayingToQueue = false
                isNowPlayingOpen = !isNowPlayingOpen
            },
            onNextCover = skipNext,
        )
    }
}

@Composable
private fun PlaygroundPillButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.72f)
            .height(46.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilButtonScale,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(containerColor, OneUiShapes.Pill),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
