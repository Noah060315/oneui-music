package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Floating glassmorphic One UI mini-player matching the screenshot:
 * - `26.dp` corner radius with subtle top-lit translucent gradient border
 * - `46.dp` rounded artwork (`12.dp` corners)
 * - Track title + subtitle with crisp spatial-audio double-D emblem
 * - Pause/Play + Skip Next recoil controls
 * - Glowing blue-to-indigo progress bar clipped cleanly along the bottom edge
 */
@Composable
fun OneUiMiniPlayer(
    playerState: PlayerUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val animatedProgress by animateFloatAsState(
        targetValue = playerState.progress,
        animationSpec = tween(durationMillis = 220, easing = OneUiMotion.SineInOut70),
        label = "miniPlayerProgress",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OneUiSpacing.MiniPlayerHorizontal)
            .shadow(
                elevation = 16.dp,
                shape = OneUiShapes.MiniPlayer,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.65f),
            )
            .height(68.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = OneUiShapes.MiniPlayer,
                onClick = onOpenNowPlaying,
            )
            .background(
                brush = Brush.horizontalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            Color(0xE82A2A32),
                            Color(0xE0212127),
                            Color(0xE825242E),
                        )
                    } else {
                        listOf(
                            colors.floatingGlassFill,
                            colors.floatingGlassFill,
                        )
                    },
                ),
                shape = OneUiShapes.MiniPlayer,
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.floatingBorderTop, colors.floatingBorderBottom),
                ),
                shape = OneUiShapes.MiniPlayer,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkCard(
                imageUrl = playerState.currentTrack.thumbnailUrl,
                title = playerState.currentTrack.title,
                size = 46.dp,
                shape = OneUiShapes.MiniThumb,
                badgeLabel = "VALUE".takeIf { playerState.isPreviewTrack },
                accentStart = 0xFF566B30L.takeIf { playerState.isPreviewTrack },
                accentEnd = 0xFF1D2414L.takeIf { playerState.isPreviewTrack },
                labelSize = 9.sp,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = playerState.currentTrack.title,
                    color = colors.onSurfaceHighest,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${playerState.currentTrack.artist} • ",
                        color = colors.onSurfaceLowest,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (playerState.audioFormatBadge.contains("Dolby", ignoreCase = true) ||
                        playerState.currentTrack.isDolbyAtmos
                    ) {
                        DolbyDoubleDEmblem(
                            color = colors.onSurfaceLowest,
                            modifier = Modifier.padding(end = 3.dp),
                        )
                    }
                    Text(
                        text = playerState.audioFormatBadge,
                        color = colors.onSurfaceLowest,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Play / Pause / Buffering button
            Box(
                modifier = Modifier
                    .size(42.dp)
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

            // Skip Next button
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onSkipNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Skip next",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // Signature glowing blue-to-indigo progress bar clipped along bottom edge
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp),
        ) {
            // Subtle background track
            drawRect(
                color = colors.onSurfaceHighest.copy(alpha = 0.08f),
                topLeft = Offset.Zero,
                size = size,
            )
            val fillWidth = (size.width * animatedProgress).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(colors.primary, colors.primaryHigh, colors.accentIndigo),
                        startX = 0f,
                        endX = fillWidth,
                    ),
                    topLeft = Offset.Zero,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(size.height, size.height),
                )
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
