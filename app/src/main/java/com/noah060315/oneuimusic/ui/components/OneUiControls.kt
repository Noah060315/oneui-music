package com.noah060315.oneuimusic.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.SamsungSansFontFamily
import kotlin.math.roundToInt

/**
 * Authentic Samsung One UI toggle switch matching `sesl-androidx`:
 * `42×22dp` pill track with an `18dp` white thumb carrying a `2dp` track-colored ring.
 */
@Composable
fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = OneUiTheme.colors
    val targetTrackColor = when {
        !enabled && checked -> colors.primary.copy(alpha = 0.40f)
        !enabled -> if (colors.isDark) Color(0xFF3E3E42) else Color(0xFFC7C7CC)
        checked -> colors.primary
        else -> if (colors.isDark) Color(0xFF5C5C60) else Color(0xFFA6A6AA)
    }
    val trackColor by animateColorAsState(
        targetValue = targetTrackColor,
        animationSpec = tween(durationMillis = 180, easing = OneUiMotion.AlphaEasing),
        label = "oneUiSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = tween(durationMillis = 200, easing = OneUiMotion.StandardEasing),
        label = "oneUiSwitchThumbOffset",
    )
    val ringColor by animateColorAsState(
        targetValue = targetTrackColor,
        animationSpec = tween(durationMillis = 180, easing = OneUiMotion.AlphaEasing),
        label = "oneUiSwitchRing",
    )
    val thumbFill = if (enabled) {
        Color(0xFFFCFCFF)
    } else {
        if (colors.isDark) Color(0xFFADADB2) else Color(0xFFF2F2F7)
    }

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 32.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(trackColor),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(thumbFill)
                    .border(width = 2.dp, color = ringColor, shape = CircleShape),
            )
        }
    }
}

/**
 * Bottom-anchored Samsung One UI alert dialog modeled directly after `sesl_alert_dialog.xml`
 * and `sesl_alert_dialog_button_bar.xml` (26dp radius, 10dp insets, equal-weight divided buttons).
 */
@Composable
fun OneUiDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmColor: Color? = null,
    dismissText: String? = null,
    onDismissAction: (() -> Unit)? = null,
    neutralText: String? = null,
    onNeutral: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = OneUiTheme.colors
    val cardBg = if (colors.isDark) Color(0xFF222226) else Color(0xFFFCFCFF)
    val dividerColor = if (colors.isDark) Color.White.copy(alpha = 0.23f) else Color.Black.copy(alpha = 0.23f)
    val visibleState = remember { MutableTransitionState(false) }
    val scope = rememberCoroutineScope()
    var dismissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visibleState.targetState = true
    }
    val animatedDismiss: () -> Unit = {
        if (!dismissing) {
            dismissing = true
            visibleState.targetState = false
            scope.launch {
                delay(180L)
                onDismissRequest()
            }
        }
    }

    Dialog(
        onDismissRequest = animatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(200, easing = OneUiMotion.StandardEasing)),
            exit = fadeOut(tween(170, easing = OneUiMotion.StandardEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = animatedDismiss,
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = slideInVertically(
                        tween(260, easing = OneUiMotion.StandardEasing),
                    ) { it / 6 } + scaleIn(
                        tween(260, easing = OneUiMotion.StandardEasing),
                        initialScale = 0.94f,
                    ) + fadeIn(tween(210, easing = OneUiMotion.StandardEasing)),
                    exit = slideOutVertically(
                        tween(180, easing = OneUiMotion.StandardEasing),
                    ) { it / 8 } + scaleOut(
                        tween(180, easing = OneUiMotion.StandardEasing),
                        targetScale = 0.95f,
                    ) + fadeOut(tween(160, easing = OneUiMotion.StandardEasing)),
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .clip(OneUiShapes.Dialog)
                            .background(cardBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                OneUiText(
                    text = title,
                    color = colors.onSurfaceHighest,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    content = content,
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val hasNeutral = neutralText != null && onNeutral != null
                    val hasDismiss = dismissText != null
                    if (hasNeutral) {
                        OneUiDialogButton(
                            text = neutralText,
                            color = colors.onSurfaceLow,
                            enabled = true,
                            onClick = onNeutral,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(dividerColor),
                        )
                    }
                    if (hasDismiss) {
                        OneUiDialogButton(
                            text = dismissText,
                            color = colors.onSurfaceLow,
                            enabled = true,
                            onClick = onDismissAction ?: animatedDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(dividerColor),
                        )
                    }
                    OneUiDialogButton(
                        text = confirmText,
                        color = confirmColor ?: colors.primaryHigh,
                        enabled = confirmEnabled,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
                }
            }
        }
    }
}

@Composable
private fun OneUiDialogButton(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(OneUiShapes.Pill)
            .then(
                if (enabled) {
                    Modifier.oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        OneUiText(
            text = text,
            color = if (enabled) color else color.copy(alpha = 0.38f),
            fontSize = 16.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Pure Compose One UI popup menu matching `sesl_menu_popup_background_dark.xml` (26dp corners, no drop shadows).
 */
@Composable
fun OneUiPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 46.dp.roundToPx() }
    val bgColor = if (colors.isDark) Color(0xFF242428) else Color(0xFFFCFCFF)

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, yOffsetPx),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = modifier
                .widthIn(min = 216.dp, max = 264.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(bgColor)
                .padding(vertical = 8.dp),
            content = content,
        )
    }
}

@Composable
fun OneUiPopupMenuItem(
    text: String,
    @DrawableRes iconRes: Int? = null,
    textColor: Color? = null,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val effectiveColor = textColor ?: colors.onSurfaceHighest
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            OneUiIcon(
                resId = iconRes,
                contentDescription = null,
                tint = colors.onSurfaceHigh,
                modifier = Modifier.size(21.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        OneUiText(
            text = text,
            color = effectiveColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Pure Canvas One UI slider with crisp circular thumb, smooth pill track, instant tap, and horizontal drag.
 */
@Composable
fun OneUiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeTrackColor: Color = OneUiTheme.colors.primaryHigh,
    inactiveTrackColor: Color = OneUiTheme.colors.outlineLow,
    thumbColor: Color = OneUiTheme.colors.onSurfaceHighest,
    trackHeight: Dp = 3.5.dp,
    thumbRadius: Dp = 8.dp,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    var widthPx by remember { mutableFloatStateOf(1f) }

    fun valueForX(x: Float, thumbRadiusPx: Float): Float {
        val usable = (widthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
        val f = ((x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
        return valueRange.start + f * span
    }

    val density = LocalDensity.current
    val thumbRadiusPx = with(density) { thumbRadius.toPx() }

    Box(
        modifier = modifier
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange, thumbRadiusPx) {
                detectTapGestures { pos ->
                    currentOnValueChange(valueForX(pos.x, thumbRadiusPx))
                    currentOnFinished?.invoke()
                }
            }
            .pointerInput(valueRange, thumbRadiusPx) {
                detectHorizontalDragGestures(
                    onDragStart = { pos ->
                        currentOnValueChange(valueForX(pos.x, thumbRadiusPx))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        currentOnValueChange(valueForX(change.position.x, thumbRadiusPx))
                    },
                    onDragEnd = {
                        currentOnFinished?.invoke()
                    },
                    onDragCancel = {
                        currentOnFinished?.invoke()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val trackH = trackHeight.toPx()
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            val usableW = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val startX = thumbRadiusPx
            val activeX = startX + usableW * fraction

            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(startX, cy - trackH / 2f),
                size = Size(usableW, trackH),
                cornerRadius = radius,
            )
            if (activeX > startX) {
                drawRoundRect(
                    color = activeTrackColor,
                    topLeft = Offset(startX, cy - trackH / 2f),
                    size = Size(activeX - startX, trackH),
                    cornerRadius = radius,
                )
            }
            drawCircle(
                color = thumbColor,
                radius = thumbRadiusPx,
                center = Offset(activeX, cy),
            )
        }
    }
}

/**
 * Pure Foundation One UI text field styled as a rounded pill-like container (`16dp` corner radius).
 */
@Composable
fun OneUiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    val colors = OneUiTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfacePill)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            OneUiText(
                text = placeholder,
                color = colors.onSurfaceLowest,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                color = colors.onSurfaceHighest,
                fontSize = 15.sp,
                fontFamily = SamsungSansFontFamily,
                fontWeight = FontWeight.Normal,
            ),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Authentic Samsung One UI circular radio button row with animated filled center dot.
 */
@Composable
fun OneUiRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    subtitle: String? = null,
) {
    val colors = OneUiTheme.colors
    val ringColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.muted,
        animationSpec = tween(durationMillis = 160, easing = OneUiMotion.AlphaEasing),
        label = "oneUiRadioRing",
    )
    val dotScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = OneUiMotion.StandardEasing),
        label = "oneUiRadioDot",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.40f)
            .then(
                if (enabled) {
                    Modifier.oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilListScale,
                        shape = RoundedCornerShape(0.dp),
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(width = 1.8.dp, color = ringColor, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (dotScale > 0.01f) {
                Box(
                    modifier = Modifier
                        .size(10.dp * dotScale)
                        .background(colors.primary, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            OneUiText(
                text = label,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                OneUiText(
                    text = subtitle,
                    color = colors.onSurfaceLowest,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Interactive Samsung One UI sliding segmented control supporting both tap selection
 * and horizontal drag-sliding with smooth spring indicator animation.
 */
@Composable
fun OneUiSlidingSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    fontSize: TextUnit = 13.5.sp,
) {
    if (options.isEmpty()) return
    val colors = OneUiTheme.colors
    val safeSelected = selectedIndex.coerceIn(0, options.lastIndex)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var dragIndexFloat by remember { mutableStateOf<Float?>(null) }

    val animatedIndex by animateFloatAsState(
        targetValue = dragIndexFloat ?: safeSelected.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = 420f,
        ),
        label = "slidingSegmentIndex",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(OneUiShapes.Pill)
            .background(colors.surfacePill)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(options.size) {
                detectHorizontalDragGestures(
                    onDragStart = { pos ->
                        val frac = (pos.x / trackWidthPx).coerceIn(0f, 1f)
                        dragIndexFloat = (frac * options.size - 0.5f).coerceIn(0f, options.lastIndex.toFloat())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        dragIndexFloat = (frac * options.size - 0.5f).coerceIn(0f, options.lastIndex.toFloat())
                    },
                    onDragEnd = {
                        val finalIdx = (dragIndexFloat ?: safeSelected.toFloat())
                            .roundToInt()
                            .coerceIn(0, options.lastIndex)
                        dragIndexFloat = null
                        onSelectIndex(finalIdx)
                    },
                    onDragCancel = {
                        dragIndexFloat = null
                    },
                )
            }
            .padding(4.dp),
    ) {
        val segWidth = maxWidth / options.size
        val pillOffset = segWidth * animatedIndex
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segWidth)
                .height(height - 8.dp)
                .clip(OneUiShapes.Pill)
                .background(colors.primary),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                val isSelected = idx == (dragIndexFloat?.roundToInt() ?: safeSelected)
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else colors.onSurfaceLow,
                    animationSpec = tween(durationMillis = 160, easing = OneUiMotion.AlphaEasing),
                    label = "segmentLabelColor_$idx",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(height - 8.dp)
                        .clip(OneUiShapes.Pill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectIndex(idx) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = label,
                        color = labelColor,
                        fontSize = fontSize,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}
