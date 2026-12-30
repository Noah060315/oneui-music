package com.noah060315.oneuimusic.playground.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.noah060315.oneuimusic.playground.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.playground.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.playground.ui.theme.OneUiTheme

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
