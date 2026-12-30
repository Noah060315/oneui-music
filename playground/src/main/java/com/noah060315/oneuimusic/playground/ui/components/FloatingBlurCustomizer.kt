package com.noah060315.oneuimusic.playground.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Floating customization sliders card overlay on top of the playground app, with a minimize button
 * that collapses it into a small round button draggable anywhere on screen.
 */
@Composable
fun FloatingBlurCustomizerOverlay(
    config: SamsungBlurConfig,
    onConfigChange: (SamsungBlurConfig) -> Unit,
    onReset: () -> Unit,
    blurStatus: SamsungBlurStatus,
    isNowPlayingOpen: Boolean,
    onToggleNowPlaying: () -> Unit,
    onNextCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val statusTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var isMinimized by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val topSafePx = with(density) { (statusTopInset + 8.dp).toPx() }
        val bottomSafePx = with(density) { (navBottomInset + 8.dp).toPx() }
        val edgePadPx = with(density) { 8.dp.toPx() }

        val bubbleSize = 54.dp
        val bubbleSizePx = with(density) { bubbleSize.toPx() }
        val defaultBubbleX = (maxWidthPx - bubbleSizePx - with(density) { 14.dp.toPx() }).coerceAtLeast(edgePadPx)
        val defaultBubbleY = with(density) { (statusTopInset + 64.dp).toPx() }

        var bubbleOffsetX by remember { mutableFloatStateOf(-1f) }
        var bubbleOffsetY by remember { mutableFloatStateOf(-1f) }
        if (bubbleOffsetX < 0f || bubbleOffsetY < 0f) {
            bubbleOffsetX = defaultBubbleX
            bubbleOffsetY = defaultBubbleY
        }

        val cardWidth = minOf(maxWidth - 24.dp, 352.dp)
        val cardWidthPx = with(density) { cardWidth.toPx() }
        val defaultCardX = ((maxWidthPx - cardWidthPx) / 2f).coerceAtLeast(edgePadPx)
        val defaultCardY = with(density) { (statusTopInset + 54.dp).toPx() }

        var cardOffsetX by remember { mutableFloatStateOf(-1f) }
        var cardOffsetY by remember { mutableFloatStateOf(-1f) }
        if (cardOffsetX < 0f || cardOffsetY < 0f) {
            cardOffsetX = defaultCardX
            cardOffsetY = defaultCardY
        }

        val clampedBubbleX = bubbleOffsetX.coerceIn(
            edgePadPx,
            (maxWidthPx - bubbleSizePx - edgePadPx).coerceAtLeast(edgePadPx),
        )
        val clampedBubbleY = bubbleOffsetY.coerceIn(
            topSafePx,
            (maxHeightPx - bubbleSizePx - bottomSafePx).coerceAtLeast(topSafePx),
        )

        if (isMinimized) {
            // Small round floating button draggable anywhere inside safe screen bounds
            val statusDotColor = if (blurStatus.isApplied) {
                Color(0xFF4ADE80)
            } else {
                Color(0xFF60A5FA)
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(clampedBubbleX.roundToInt(), clampedBubbleY.roundToInt()) }
                    .size(bubbleSize)
                    .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Color(0xE01A1B22))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x66FFFFFF), Color(0x22FFFFFF)),
                        ),
                        shape = CircleShape,
                    )
                    .pointerInput(maxWidthPx, maxHeightPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val maxX = (maxWidthPx - bubbleSizePx - edgePadPx).coerceAtLeast(edgePadPx)
                            val maxY = (maxHeightPx - bubbleSizePx - bottomSafePx).coerceAtLeast(topSafePx)
                            bubbleOffsetX = (bubbleOffsetX + dragAmount.x).coerceIn(edgePadPx, maxX)
                            bubbleOffsetY = (bubbleOffsetY + dragAmount.y).coerceIn(topSafePx, maxY)
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { isMinimized = false },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                SlidersTuneIcon(
                    color = Color.White,
                    modifier = Modifier.size(22.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(7.dp)
                        .background(statusDotColor, CircleShape)
                        .border(0.8.dp, Color(0xAA000000), CircleShape),
                )
            }
        } else {
            val maxCardHeight = maxHeight * 0.56f
            val clampedCardX = cardOffsetX.coerceIn(
                edgePadPx,
                (maxWidthPx - cardWidthPx - edgePadPx).coerceAtLeast(edgePadPx),
            )
            val clampedCardY = cardOffsetY.coerceIn(
                topSafePx,
                (maxHeightPx - with(density) { 120.dp.toPx() } - bottomSafePx).coerceAtLeast(topSafePx),
            )

            Column(
                modifier = Modifier
                    .offset { IntOffset(clampedCardX.roundToInt(), clampedCardY.roundToInt()) }
                    .width(cardWidth)
                    .heightIn(max = maxCardHeight)
                    .shadow(elevation = 14.dp, shape = RoundedCornerShape(24.dp), clip = false)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xE816171D))
                    .border(
                        width = 0.8.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF)),
                        ),
                        shape = RoundedCornerShape(24.dp),
                    ),
            ) {
                // Draggable header bar with drag handle, status label, Reset, and Minimize buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(maxWidthPx, maxHeightPx) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val maxX = (maxWidthPx - cardWidthPx - edgePadPx).coerceAtLeast(edgePadPx)
                                val maxY = (maxHeightPx - with(density) { 120.dp.toPx() } - bottomSafePx)
                                    .coerceAtLeast(topSafePx)
                                cardOffsetX = (cardOffsetX + dragAmount.x).coerceIn(edgePadPx, maxX)
                                cardOffsetY = (cardOffsetY + dragAmount.y).coerceIn(topSafePx, maxY)
                            }
                        }
                        .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(34.dp)
                            .height(3.5.dp)
                            .background(Color(0x44FFFFFF), CircleShape),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Samsung Blur Lab",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(
                                            if (blurStatus.isApplied) Color(0xFF4ADE80) else Color(0xFF60A5FA),
                                            CircleShape,
                                        ),
                                )
                                Text(
                                    text = blurStatus.label,
                                    color = Color(0xB8FFFFFF),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Reset button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0x1FFFFFFF))
                                .clickable(onClick = onReset),
                            contentAlignment = Alignment.Center,
                        ) {
                            ResetUndoIcon(
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        // Minimize button -> collapses card into draggable round bubble
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0x2EFFFFFF))
                                .clickable(onClick = { isMinimized = true }),
                            contentAlignment = Alignment.Center,
                        ) {
                            MinimizeMinusIcon(
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(Color(0x1FFFFFFF)),
                )

                // Scrollable customization sliders body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Quick Actions: Mini/Full toggle + Next Cover
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CustomizerChip(
                            label = if (isNowPlayingOpen) "Mini View" else "Full View",
                            selected = !isNowPlayingOpen,
                            onClick = onToggleNowPlaying,
                            modifier = Modifier.weight(1f),
                        )
                        CustomizerChip(
                            label = "Next Cover",
                            selected = false,
                            onClick = onNextCover,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Blur Mode selector
                    SectionLabel("Blur Mode")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SamsungBlurMode.entries.forEach { mode ->
                            CustomizerChip(
                                label = mode.label,
                                selected = config.mode == mode,
                                onClick = { onConfigChange(config.copy(mode = mode)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (config.mode == SamsungBlurMode.PRESET) {
                        SectionLabel("Color Curve Preset")
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SamsungBlurPreset.entries.take(3).forEach { preset ->
                                    CustomizerChip(
                                        label = "${preset.label} ${preset.code}",
                                        selected = config.preset == preset,
                                        onClick = { onConfigChange(config.copy(preset = preset)) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SamsungBlurPreset.entries.drop(3).forEach { preset ->
                                    CustomizerChip(
                                        label = "${preset.label} ${preset.code}",
                                        selected = config.preset == preset,
                                        onClick = { onConfigChange(config.copy(preset = preset)) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    } else {
                        CompactSliderRow(
                            label = "Blur Radius",
                            valueText = "${config.blurRadius} px",
                            value = config.blurRadius.toFloat(),
                            valueRange = 0f..400f,
                            onValueChange = { onConfigChange(config.copy(blurRadius = it.roundToInt())) },
                        )

                        CustomizerChip(
                            label = "Custom Color Curve (One UI 7+): ${if (config.useCustomCurve) "On" else "Off"}",
                            selected = config.useCustomCurve,
                            onClick = { onConfigChange(config.copy(useCustomCurve = !config.useCustomCurve)) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (config.useCustomCurve) {
                            CompactSliderRow(
                                label = "Curve Saturation",
                                valueText = String.format(Locale.US, "%.2f", config.curveSaturation),
                                value = config.curveSaturation,
                                valueRange = -1f..1f,
                                onValueChange = { onConfigChange(config.copy(curveSaturation = it)) },
                            )
                            CompactSliderRow(
                                label = "Curve Level",
                                valueText = String.format(Locale.US, "%.0f", config.curveLevel),
                                value = config.curveLevel,
                                valueRange = -50f..50f,
                                onValueChange = { onConfigChange(config.copy(curveLevel = it)) },
                            )
                            CompactSliderRow(
                                label = "Curve Min Y",
                                valueText = String.format(Locale.US, "%.0f", config.curveMinY),
                                value = config.curveMinY,
                                valueRange = 0f..255f,
                                onValueChange = { onConfigChange(config.copy(curveMinY = it)) },
                            )
                            CompactSliderRow(
                                label = "Curve Max Y",
                                valueText = String.format(Locale.US, "%.0f", config.curveMaxY),
                                value = config.curveMaxY,
                                valueRange = 0f..255f,
                                onValueChange = { onConfigChange(config.copy(curveMaxY = it)) },
                            )
                        }
                    }

                    SectionLabel("Surface & Fluid")
                    CompactSliderRow(
                        label = "Blur Tint Alpha",
                        valueText = "${(config.tintAlpha * 100f).roundToInt()}%",
                        value = config.tintAlpha,
                        valueRange = 0f..0.90f,
                        onValueChange = { onConfigChange(config.copy(tintAlpha = it)) },
                    )
                    CompactSliderRow(
                        label = "Cover Art Opacity",
                        valueText = "${(config.coverArtAlpha * 100f).roundToInt()}%",
                        value = config.coverArtAlpha,
                        valueRange = 0f..1f,
                        onValueChange = { onConfigChange(config.copy(coverArtAlpha = it)) },
                    )
                    CompactSliderRow(
                        label = "Fluid Glow Intensity",
                        valueText = "${(config.fluidIntensity * 100f).roundToInt()}%",
                        value = config.fluidIntensity,
                        valueRange = 0f..1f,
                        onValueChange = { onConfigChange(config.copy(fluidIntensity = it)) },
                    )
                    CompactSliderRow(
                        label = "Fluid Height Reach",
                        valueText = "${(config.fluidReach * 100f).roundToInt()}%",
                        value = config.fluidReach,
                        valueRange = 0.20f..1f,
                        onValueChange = { onConfigChange(config.copy(fluidReach = it)) },
                    )
                    CompactSliderRow(
                        label = "Fluid Drift Speed",
                        valueText = String.format(Locale.US, "%.1fx", config.fluidSpeed),
                        value = config.fluidSpeed,
                        valueRange = 0f..3f,
                        onValueChange = { onConfigChange(config.copy(fluidSpeed = it)) },
                    )

                    SectionLabel("Scrim & Frosted Glass")
                    CompactSliderRow(
                        label = "Top Dark Scrim",
                        valueText = "${(config.topScrimAlpha * 100f).roundToInt()}%",
                        value = config.topScrimAlpha,
                        valueRange = 0f..0.95f,
                        onValueChange = { onConfigChange(config.copy(topScrimAlpha = it)) },
                    )
                    CompactSliderRow(
                        label = "Bottom Dark Scrim",
                        valueText = "${(config.bottomScrimAlpha * 100f).roundToInt()}%",
                        value = config.bottomScrimAlpha,
                        valueRange = 0f..0.90f,
                        onValueChange = { onConfigChange(config.copy(bottomScrimAlpha = it)) },
                    )
                    CompactSliderRow(
                        label = "Frosted Grain",
                        valueText = "${(config.frostedGrain * 100f).roundToInt()}%",
                        value = config.frostedGrain,
                        valueRange = 0f..1.50f,
                        onValueChange = { onConfigChange(config.copy(frostedGrain = it)) },
                    )
                    CompactSliderRow(
                        label = "Grain Scale",
                        valueText = String.format(Locale.US, "%.2fx", config.grainScale),
                        value = config.grainScale,
                        valueRange = 0.5f..3.0f,
                        onValueChange = { onConfigChange(config.copy(grainScale = it)) },
                    )
                    CompactSliderRow(
                        label = "Surface Relief",
                        valueText = "${(config.grainRelief * 100f).roundToInt()}%",
                        value = config.grainRelief,
                        valueRange = 0f..1.50f,
                        onValueChange = { onConfigChange(config.copy(grainRelief = it)) },
                    )
                    CompactSliderRow(
                        label = "Glass Reflection Glint",
                        valueText = "${(config.glassGlint * 100f).roundToInt()}%",
                        value = config.glassGlint,
                        valueRange = 0f..1f,
                        onValueChange = { onConfigChange(config.copy(glassGlint = it)) },
                    )
                    CustomizerChip(
                        label = "Frost Area: ${if (config.frostFullScreen) "Full Screen" else "Fluid Region"}",
                        selected = config.frostFullScreen,
                        onClick = { onConfigChange(config.copy(frostFullScreen = !config.frostFullScreen)) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.US),
        color = Color(0xFF7FB2FF),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun CustomizerChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) Color(0xFF387AFF) else Color(0x22FFFFFF)
    val textColor = if (selected) Color.White else Color(0xDDFFFFFF)
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = Color(0xE0FFFFFF),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = valueText,
                color = Color(0xB8FFFFFF),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
        val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
        val sliderState = remember { SliderState(value = fraction) }
        LaunchedEffect(fraction) {
            if (kotlin.math.abs(sliderState.value - fraction) > 1e-4f) {
                sliderState.value = fraction
            }
        }
        val interactionSource = remember { MutableInteractionSource() }
        Slider(
            state = sliderState,
            onValueChange = { nextFraction ->
                val clamped = nextFraction.coerceIn(0f, 1f)
                sliderState.value = clamped
                onValueChange(valueRange.start + clamped * span)
            },
            interactionSource = interactionSource,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(Color.White, CircleShape),
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier.height(3.dp),
                    colors = SliderDefaults.colors(
                        activeTrackColor = Color(0xFF598FFF),
                        inactiveTrackColor = Color(0x38FFFFFF),
                    ),
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        )
    }
}

@Composable
private fun SlidersTuneIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.9.dp.toPx()
        val r = 2.4.dp.toPx()
        val ys = floatArrayOf(0.24f, 0.50f, 0.76f)
        val knobs = floatArrayOf(0.36f, 0.68f, 0.44f)
        ys.forEachIndexed { idx, yf ->
            val y = size.height * yf
            val kx = size.width * knobs[idx]
            drawLine(
                color = color,
                start = Offset(size.width * 0.12f, y),
                end = Offset((kx - r * 1.15f).coerceAtLeast(size.width * 0.12f), y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset((kx + r * 1.15f).coerceAtMost(size.width * 0.88f), y),
                end = Offset(size.width * 0.88f, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                radius = r,
                center = Offset(kx, y),
                style = Stroke(width = stroke),
            )
        }
    }
}

@Composable
private fun MinimizeMinusIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 2.1.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.22f, size.height * 0.52f),
            end = Offset(size.width * 0.78f, size.height * 0.52f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ResetUndoIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val inset = size.minDimension * 0.16f
        val rectSize = size.minDimension - inset * 2f
        drawArc(
            color = color,
            startAngle = -60f,
            sweepAngle = 295f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(rectSize, rectSize),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        val arrow = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.18f)
            lineTo(size.width * 0.22f, size.height * 0.42f)
            lineTo(size.width * 0.44f, size.height * 0.34f)
        }
        drawPath(
            path = arrow,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
