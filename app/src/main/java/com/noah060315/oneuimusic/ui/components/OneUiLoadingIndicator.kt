package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Samsung One UI-style indeterminate circular progress spinner modeled after `sesl_progress`
 * with smooth sweeping arc expansion/contraction and crisp rounded caps.
 *
 * For buffering inside players, pass `monochrome = true` to render plain white in dark mode
 * and plain black in light mode as requested.
 */
@Composable
fun OneUiLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color? = null,
    monochrome: Boolean = false,
    strokeWidth: Dp = 2.6.dp,
) {
    val colors = OneUiTheme.colors
    val effectiveColor = color ?: when {
        monochrome -> if (colors.isDark) Color.White else Color.Black
        else -> colors.primaryHigh
    }

    val transition = rememberInfiniteTransition(label = "oneUiLoading")
    val baseRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "oneUiLoadingRot",
    )
    val sweepFraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_320, easing = CubicBezierEasing(0.35f, 0f, 0.25f, 1f)),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "oneUiLoadingSweep",
    )

    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(
            width = (size.width - strokePx).coerceAtLeast(1f),
            height = (size.height - strokePx).coerceAtLeast(1f),
        )
        val sweep = 28f + sweepFraction * 240f
        val startAngle = baseRotation - 90f + sweepFraction * 45f

        drawArc(
            color = effectiveColor,
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

/**
 * Pure Canvas One UI linear progress bar (determinate when [progress] is non-null,
 * smooth indeterminate sweep when [progress] is null).
 */
@Composable
fun OneUiLinearProgressBar(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    color: Color = OneUiTheme.colors.primary,
    trackColor: Color = OneUiTheme.colors.surfacePill,
) {
    val indeterminateOffset = if (progress == null) {
        val transition = rememberInfiniteTransition(label = "oneUiLinearBar")
        val value by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = OneUiMotion.StandardEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "oneUiLinearOffset",
        )
        value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = radius,
        )
        if (progress != null) {
            val clamped = progress.coerceIn(0f, 1f)
            if (clamped > 0f) {
                drawRoundRect(
                    color = color,
                    size = Size(size.width * clamped, size.height),
                    cornerRadius = radius,
                )
            }
        } else {
            val barWidth = size.width * 0.36f
            val startX = (indeterminateOffset * size.width).coerceIn(0f, size.width)
            val endX = (indeterminateOffset * size.width + barWidth).coerceIn(0f, size.width)
            if (endX > startX) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(startX, 0f),
                    size = Size(endX - startX, size.height),
                    cornerRadius = radius,
                )
            }
        }
    }
}

/**
 * Pure nestedScroll One UI pull-to-refresh container positioned below a pinned header
 * so the refresh spinner never overlaps branding text.
 */
@Composable
fun OneUiPullToRefreshLayout(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentRefreshing by rememberUpdatedState(isRefreshing)
    val currentOnRefresh by rememberUpdatedState(onRefresh)

    val maxPullPx = with(density) { 104.dp.toPx() }
    val triggerPx = with(density) { 68.dp.toPx() }
    val holdingPx = with(density) { 52.dp.toPx() }
    val indicatorSizePx = with(density) { 38.dp.toPx() }
    val pullOffset = remember { Animatable(0f) }

    LaunchedEffect(isRefreshing) {
        val target = if (isRefreshing) holdingPx else 0f
        pullOffset.animateTo(
            targetValue = target,
            animationSpec = tween(
                durationMillis = OneUiMotion.StandardTransitionDurationMs,
                easing = OneUiMotion.StandardEasing,
            ),
        )
    }

    val nestedScrollConnection = remember(maxPullPx, triggerPx, holdingPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && pullOffset.value > 0f) {
                    val consumedY = available.y.coerceAtLeast(-pullOffset.value)
                    scope.launch {
                        pullOffset.snapTo((pullOffset.value + consumedY).coerceIn(0f, maxPullPx))
                    }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !currentRefreshing) {
                    val dampened = available.y * 0.48f
                    val next = (pullOffset.value + dampened).coerceIn(0f, maxPullPx)
                    scope.launch { pullOffset.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffset.value >= triggerPx && !currentRefreshing) {
                    currentOnRefresh()
                    pullOffset.animateTo(
                        targetValue = holdingPx,
                        animationSpec = tween(
                            durationMillis = OneUiMotion.StandardTransitionDurationMs,
                            easing = OneUiMotion.StandardEasing,
                        ),
                    )
                } else if (!currentRefreshing && pullOffset.value > 0f) {
                    pullOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = OneUiMotion.StandardTransitionDurationMs,
                            easing = OneUiMotion.StandardEasing,
                        ),
                    )
                }
                return Velocity.Zero
            }
        }
    }

    Box(modifier = modifier.nestedScroll(nestedScrollConnection)) {
        content()

        val progress = (pullOffset.value / triggerPx).coerceIn(0f, 1f)
        if (pullOffset.value > 1f || isRefreshing) {
            val indicatorY = (pullOffset.value - indicatorSizePx).coerceAtLeast(with(density) { 8.dp.toPx() } - (1f - progress) * indicatorSizePx)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, indicatorY.roundToInt()) }
                    .size(38.dp)
                    .graphicsLayer {
                        alpha = if (isRefreshing) 1f else OneUiMotion.AlphaEasing.transform(progress)
                        scaleX = 0.72f + 0.28f * progress
                        scaleY = 0.72f + 0.28f * progress
                    }
                    .clip(CircleShape)
                    .background(colors.surfaceBright),
                contentAlignment = Alignment.Center,
            ) {
                OneUiLoadingIndicator(
                    color = colors.primaryHigh,
                    strokeWidth = 2.4.dp,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
