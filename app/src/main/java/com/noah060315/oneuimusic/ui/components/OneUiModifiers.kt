package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.OneUiTokens

/**
 * Samsung One UI recoil press modifier replicating `sesl_recoil_*_selector.xml`:
 * fast 100ms press-down scale + smooth 350ms `CubicBezier(0.22, 0.25, 0.0, 1.0)` release
 * with subtle pressed highlight overlay.
 */
fun Modifier.oneUiRecoilClickable(
    scaleDown: Float = OneUiMotion.RecoilCardScale,
    shape: Shape = OneUiShapes.SectionCard,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val overlayColor = OneUiTheme.colors.pressedOverlay

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) {
                OneUiMotion.RecoilPressDurationMs
            } else {
                OneUiMotion.RecoilReleaseDurationMs
            },
            easing = if (isPressed) OneUiMotion.SineInOut70 else OneUiMotion.StandardEasing,
        ),
        label = "oneUiRecoilScale",
    )
    val tintAlpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 100 else 260,
            easing = OneUiMotion.AlphaEasing,
        ),
        label = "oneUiRecoilTint",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (tintAlpha > 0f) {
                drawRect(color = overlayColor.copy(alpha = overlayColor.alpha * tintAlpha))
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Lightweight GPU-only directional tap-squeeze modifier: reads the touch position relative to
 * the composable center (`-1f..1f`), depresses the tapped corner/edge with `rotationX/Y` up to
 * `±3.5°` + `scale = 0.96f` (`cameraDistance = 12f * density`, `120ms` down / `180ms` release),
 * and optionally triggers haptic long-press context menus.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.oneUiDirectionalPress(
    scaleDown: Float = 0.96f,
    maxTiltDegrees: Float = 3.5f,
    shape: Shape = OneUiShapes.SectionCard,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val overlayColor = OneUiTheme.colors.pressedOverlay
    var isPressed by remember { mutableStateOf(false) }
    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 120 else 180,
            easing = OneUiMotion.StandardEasing,
        ),
        label = "oneUiDirScale",
    )
    val rotX by animateFloatAsState(
        targetValue = if (isPressed && enabled) targetTiltX else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 120 else 180,
            easing = OneUiMotion.StandardEasing,
        ),
        label = "oneUiDirRotX",
    )
    val rotY by animateFloatAsState(
        targetValue = if (isPressed && enabled) targetTiltY else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 120 else 180,
            easing = OneUiMotion.StandardEasing,
        ),
        label = "oneUiDirRotY",
    )
    val tintAlpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 100 else 180,
            easing = OneUiMotion.StandardEasing,
        ),
        label = "oneUiDirTint",
    )

    val clickModifier = if (onClick != null || onLongClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = { onClick?.invoke() },
            onLongClick = if (onLongClick != null) {
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            } else {
                null
            },
        )
    } else {
        Modifier
    }

    this
        .pointerInput(enabled, maxTiltDegrees) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val w = size.width.coerceAtLeast(1)
                val h = size.height.coerceAtLeast(1)
                val nx = ((down.position.x / w) * 2f - 1f).coerceIn(-1f, 1f)
                val ny = ((down.position.y / h) * 2f - 1f).coerceIn(-1f, 1f)
                targetTiltX = -ny * maxTiltDegrees
                targetTiltY = nx * maxTiltDegrees
                isPressed = true
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                isPressed = false
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationX = rotX
            rotationY = rotY
            cameraDistance = 12f * density
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (tintAlpha > 0f) {
                drawRect(color = overlayColor.copy(alpha = overlayColor.alpha * tintAlpha))
            }
        }
        .then(clickModifier)
}

/**
 * One UI 26dp rounded grouped surface container matching `RoundedLinearLayout` / `RoundedRecyclerView`.
 */
@Composable
fun OneUiGroupedCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = OneUiTheme.colors.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(OneUiShapes.SectionCard)
            .background(backgroundColor),
        content = content,
    )
}

@Composable
fun OneUiInsetDivider(
    startInset: Dp = 18.dp,
    endInset: Dp = 18.dp,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset, end = endInset)
            .height(0.75.dp)
            .background(OneUiTheme.colors.divider),
    )
}

/**
 * Section header styled identically to "Listen again >" and "Mixed for you >".
 */
@Composable
fun OneUiSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onMoreClick != null) {
                    Modifier.oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilListScale,
                        shape = OneUiShapes.MiniThumb,
                        onClick = onMoreClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = OneUiSpacing.ScreenHorizontal, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiText(
            text = title,
            style = OneUiTheme.typography.titleLarge,
            color = colors.onSurfaceHighest,
            maxLines = 1,
        )
        if (onMoreClick != null) {
            OneUiIcon(
                resId = R.drawable.ic_oui_arrow_right,
                contentDescription = "See more $title",
                tint = colors.onSurfaceLow,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Signature One UI rounded pill play/pause button turning One UI Blue (`#3E7BFA`) when active.
 */
@Composable
fun OneUiPillPlayButton(
    isPlaying: Boolean,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = if (isPlaying) "Pause" else "Play",
) {
    val colors = OneUiTheme.colors
    val bgColor by animateColorAsState(
        targetValue = if (isPlaying) OneUiTokens.ActivePlayingBlue else colors.surfacePill,
        animationSpec = tween(220, easing = OneUiMotion.StandardEasing),
        label = "pillPlayBg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isPlaying) Color.White else colors.onSurfaceHighest,
        animationSpec = tween(220, easing = OneUiMotion.StandardEasing),
        label = "pillPlayTint",
    )

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .oneUiDirectionalPress(
                scaleDown = 0.96f,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(bgColor, OneUiShapes.Pill),
        contentAlignment = Alignment.Center,
    ) {
        OneUiIcon(
            resId = if (isPlaying) R.drawable.ic_oui_control_pause else R.drawable.ic_oui_control_play,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
    }
}
