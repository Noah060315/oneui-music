package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import kotlinx.coroutines.launch

object MiniPlayerMetrics {
    val Height = 68.dp
    val HorizontalMargin = 8.dp
    val CornerRadius = 34.dp
    val Shape = RoundedCornerShape(CornerRadius)
    val ThumbnailSize = 48.dp
    val ThumbnailCorner = 24.dp
    val ThumbnailShape = CircleShape
    val ThumbnailStartPadding = 10.dp
}

/**
 * Full-capsule One UI mini-player matching Samsung Music's exact pill silhouette:
 * - Full pill shape (`CornerRadius = Height / 2`) backed by full native RenderEffect cover blur
 * - Circular `48.dp` album cover on the left
 * - Horizontally marquee-scrolling title & artist with soft fading left/right edges
 * - 4 crisp right-side controls: Previous | Play-Pause | Next | Queue (each 48.dp touch target)
 */
@Composable
fun OneUiMiniPlayer(
    playerState: PlayerUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    showBackdrop: Boolean = true,
    showThumbnail: Boolean = true,
    contentAlpha: Float = 1f,
    onThumbnailPositioned: ((LayoutCoordinates) -> Unit)? = null,
    onDragStart: (() -> Unit)? = null,
    onDragDeltaY: ((Float) -> Unit)? = null,
    onDragEnd: ((Float) -> Unit)? = null,
) {
    val track = playerState.currentTrack ?: return
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnSkipNext by rememberUpdatedState(onSkipNext)
    val currentOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val swipeOffsetX = remember { Animatable(0f) }
    val swipeThresholdPx = with(density) { 56.dp.toPx() }
    val maxSwipeSlidePx = with(density) { 72.dp.toPx() }

    val containerModifier = if (showBackdrop) {
        modifier
            .fillMaxWidth()
            .padding(horizontal = MiniPlayerMetrics.HorizontalMargin)
            .height(MiniPlayerMetrics.Height)
            .clip(MiniPlayerMetrics.Shape)
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.floatingBorderTop, colors.floatingBorderBottom),
                ),
                shape = MiniPlayerMetrics.Shape,
            )
    } else {
        modifier
            .fillMaxWidth()
            .height(MiniPlayerMetrics.Height)
    }

    val horizontalSwipeModifier = Modifier.pointerInput(swipeThresholdPx, maxSwipeSlidePx) {
        val velocityTracker = VelocityTracker()
        detectHorizontalDragGestures(
            onDragStart = {
                velocityTracker.resetTracking()
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                coroutineScope.launch {
                    val next = (swipeOffsetX.value + dragAmount).coerceIn(-maxSwipeSlidePx, maxSwipeSlidePx)
                    swipeOffsetX.snapTo(next)
                }
            },
            onDragEnd = {
                val vx = velocityTracker.calculateVelocity().x
                val offset = swipeOffsetX.value
                when {
                    offset < -swipeThresholdPx || vx < -650f -> currentOnSkipNext()
                    offset > swipeThresholdPx || vx > 650f -> currentOnSkipPrevious()
                }
                coroutineScope.launch {
                    swipeOffsetX.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.74f, stiffness = 380f),
                    )
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    swipeOffsetX.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.74f, stiffness = 380f),
                    )
                }
            },
        )
    }

    val dragModifier = if (onDragDeltaY != null || onDragEnd != null) {
        Modifier.pointerInput(Unit) {
            val velocityTracker = VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                    onDragStart?.invoke()
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    onDragDeltaY?.invoke(dragAmount)
                },
                onDragEnd = {
                    val vy = velocityTracker.calculateVelocity().y
                    onDragEnd?.invoke(vy)
                },
                onDragCancel = {
                    onDragEnd?.invoke(0f)
                },
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = containerModifier
            .testTag("mini_player_bar")
            .then(horizontalSwipeModifier)
            .then(dragModifier)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = MiniPlayerMetrics.Shape,
                onClick = onOpenNowPlaying,
            ),
    ) {
        if (showBackdrop) {
            val palette = rememberAdaptivePalette(track.thumbnailUrl, animDurationMs = 400)
            NativeBlurredCoverBackdrop(
                imageUrl = track.thumbnailUrl,
                title = track.title,
                blurRadius = 36.dp,
                scrimAlpha = 0.24f,
                bottomScrimExtra = 0f,
                fluidBottomProgress = 0f,
                fluidGlowProgress = 0.72f,
                fluidExpandProgress = 0f,
                showFrostedTexture = true,
                cornerRadius = MiniPlayerMetrics.CornerRadius,
                useSamsungBlur = true,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.primaryDeep.copy(alpha = 0.28f),
                                palette.secondaryDeep.copy(alpha = 0.28f),
                            ),
                        ),
                    ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = swipeOffsetX.value * 0.6f
                }
                .padding(start = MiniPlayerMetrics.ThumbnailStartPadding, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Circular album cover anchored snugly inside the left pill cap
            Box(
                modifier = Modifier
                    .size(MiniPlayerMetrics.ThumbnailSize)
                    .onGloballyPositioned { coords -> onThumbnailPositioned?.invoke(coords) }
                    .alpha(if (showThumbnail) contentAlpha else 0f),
            ) {
                ArtworkCard(
                    imageUrl = track.thumbnailUrl,
                    title = track.title,
                    size = MiniPlayerMetrics.ThumbnailSize,
                    shape = MiniPlayerMetrics.ThumbnailShape,
                    tier = ArtworkTier.SMALL,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Marquee-scrolling title & artist with soft right-edge fade (no left clipping)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 2.dp, end = 6.dp)
                    .graphicsLayer {
                        alpha = contentAlpha
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Black,
                                0.88f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                verticalArrangement = Arrangement.Center,
            ) {
                OneUiText(
                    text = track.title,
                    color = colors.onSurfaceHighest,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1500,
                        repeatDelayMillis = 1800,
                        velocity = 28.dp,
                    ),
                )
                Spacer(modifier = Modifier.height(1.dp))
                OneUiText(
                    text = track.artist,
                    color = colors.onSurfaceHighest.copy(alpha = 0.78f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1500,
                        repeatDelayMillis = 1800,
                        velocity = 28.dp,
                    ),
                )
            }

            // 4 right-side controls: Previous | Play-Pause | Next | Queue
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha },
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 48.dp)
                        .testTag("mini_player_prev")
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
                            shape = OneUiShapes.Pill,
                            onClick = onSkipPrevious,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_skip_previous,
                        contentDescription = "Previous track",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 48.dp)
                        .testTag("mini_player_play_pause")
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
                            shape = OneUiShapes.Pill,
                            onClick = onTogglePlayPause,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (playerState.isBuffering) {
                        OneUiLoadingIndicator(
                            monochrome = true,
                            strokeWidth = 2.2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        OneUiIcon(
                            resId = if (playerState.isPlaying) {
                                R.drawable.ic_oui_control_pause
                            } else {
                                R.drawable.ic_oui_control_play
                            },
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = colors.onSurfaceHighest,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 48.dp)
                        .testTag("mini_player_next")
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
                            shape = OneUiShapes.Pill,
                            onClick = onSkipNext,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_skip_next,
                        contentDescription = "Next track",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 48.dp)
                        .testTag("mini_player_queue")
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
                            shape = OneUiShapes.Pill,
                            onClick = onOpenQueue,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_list_audio,
                        contentDescription = "Open queue",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
