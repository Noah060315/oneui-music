package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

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
            easing = if (isPressed) OneUiMotion.SineInOut70 else OneUiMotion.RecoilReleaseEasing,
        ),
        label = "oneUiRecoilScale",
    )
    val tintAlpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 90 else 280,
            easing = OneUiMotion.RecoilReleaseEasing,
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
    HorizontalDivider(
        modifier = Modifier.padding(start = startInset, end = endInset),
        thickness = 0.75.dp,
        color = OneUiTheme.colors.divider,
    )
}

/**
 * Section header styled identically to "Listen again >" and "Mixed for you >" in the reference.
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurfaceHighest,
            maxLines = 1,
        )
        if (onMoreClick != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "See more $title",
                tint = colors.onSurfaceLow,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Signature One UI rounded pill play/pause button used underneath "Listen again" cards
 * (148dp × 36dp) and trailing "Mixed for you" rows (54dp × 34dp).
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
        targetValue = if (isPlaying) colors.primary.copy(alpha = 0.25f) else colors.surfacePill,
        animationSpec = tween(200, easing = OneUiMotion.SineInOut80),
        label = "pillPlayBg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isPlaying) colors.primaryHigh else colors.onSurfaceHighest,
        animationSpec = tween(200, easing = OneUiMotion.SineInOut80),
        label = "pillPlayTint",
    )

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilButtonScale,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(bgColor, OneUiShapes.Pill),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
    }
}
