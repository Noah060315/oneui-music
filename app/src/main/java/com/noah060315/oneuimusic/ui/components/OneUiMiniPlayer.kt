package com.noah060315.oneuimusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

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
) {
    val track = playerState.currentTrack ?: return
    val colors = OneUiTheme.colors

    val containerModifier = if (showBackdrop) {
        modifier
            .fillMaxWidth()
            .padding(horizontal = MiniPlayerMetrics.HorizontalMargin)
            .height(MiniPlayerMetrics.Height)
            .clip(MiniPlayerMetrics.Shape)
            .border(
                width = 0.6.dp,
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

    Box(
        modifier = containerModifier
            .testTag("mini_player_bar")
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = MiniPlayerMetrics.Shape,
                onClick = onOpenNowPlaying,
            ),
    ) {
        if (showBackdrop) {
            NativeBlurredCoverBackdrop(
                imageUrl = track.thumbnailUrl,
                title = track.title,
                blurRadius = 36.dp,
                scrimAlpha = 0.28f,
                bottomScrimExtra = 0f,
                fluidBottomProgress = 0f,
                showFrostedTexture = true,
                cornerRadius = MiniPlayerMetrics.CornerRadius,
                useSamsungBlur = true,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = MiniPlayerMetrics.ThumbnailStartPadding, end = 4.dp),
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
                    labelSize = 9.sp,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Marquee-scrolling title & artist with soft horizontal edge fades
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        alpha = contentAlpha
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.08f to Color.Black,
                                0.88f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = track.title,
                    color = colors.onSurfaceHighest,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 28.dp,
                    ),
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = track.artist,
                    color = colors.onSurfaceHighest.copy(alpha = 0.78f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 24.dp,
                    ),
                )
            }

            // 4 right-side controls matching screenshot: Previous | Play-Pause | Next | Queue
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha },
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_prev")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onSkipPrevious,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_play_pause")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onTogglePlayPause,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (playerState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.onSurfaceHighest,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = colors.onSurfaceHighest,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_next")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onSkipNext,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_queue")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onOpenQueue,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Open queue",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

/**
 * Tiny double-D spatial audio emblem drawn cleanly with vector strokes for the Dolby Atmos badge.
 */
@Composable
fun DolbyDoubleDEmblem(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .width(12.dp)
            .height(9.dp),
    ) {
        val h = size.height
        val w = size.width
        val half = w * 0.45f
        // Left D
        drawRoundRect(
            color = color,
            topLeft = Offset(0f, 0f),
            size = Size(half, h),
            cornerRadius = CornerRadius(h * 0.5f, h * 0.5f),
        )
        drawRect(
            color = color,
            topLeft = Offset(0f, 0f),
            size = Size(half * 0.5f, h),
        )
        // Right D mirrored
        drawRoundRect(
            color = color,
            topLeft = Offset(w - half, 0f),
            size = Size(half, h),
            cornerRadius = CornerRadius(h * 0.5f, h * 0.5f),
        )
        drawRect(
            color = color,
            topLeft = Offset(w - half * 0.5f, 0f),
            size = Size(half * 0.5f, h),
        )
    }
}
