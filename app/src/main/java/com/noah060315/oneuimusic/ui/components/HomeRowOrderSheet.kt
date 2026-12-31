package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.HomeRowDescriptor
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Bottom sheet allowing users to switch between Automatic (smart algorithmic priority)
 * and Manual (custom move-up / move-down order) Home screen row positioning.
 */
@Composable
fun HomeRowOrderSheet(
    mode: HomeRowOrderMode,
    rows: List<HomeRowDescriptor>,
    hiddenRowKeys: Set<String> = emptySet(),
    onSelectMode: (HomeRowOrderMode) -> Unit,
    onMoveRow: (String, Int) -> Unit,
    onToggleRowVisibility: (String) -> Unit = {},
    onResetOrder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OneUiTheme.colors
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
                delay(200L)
                onDismiss()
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
            exit = fadeOut(tween(180, easing = OneUiMotion.StandardEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = animatedDismiss,
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedVisibility(
                    visibleState = visibleState,
                    enter = slideInVertically(
                        tween(280, easing = OneUiMotion.StandardEasing),
                    ) { it } + fadeIn(tween(200, easing = OneUiMotion.StandardEasing)),
                    exit = slideOutVertically(
                        tween(210, easing = OneUiMotion.StandardEasing),
                    ) { it } + fadeOut(tween(180, easing = OneUiMotion.StandardEasing)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .clip(OneUiShapes.Dialog)
                            .background(colors.surface)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .padding(horizontal = 16.dp)
                            .padding(top = 10.dp, bottom = 22.dp),
                    ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 14.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.onSurfaceLowest.copy(alpha = 0.35f)),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OneUiText(
                            text = "Home row layout",
                            color = colors.onSurfaceHighest,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        OneUiText(
                            text = if (mode == HomeRowOrderMode.AUTOMATIC) {
                                "Toggle switches to show or hide Home rows."
                            } else {
                                "Reorder with arrows or toggle switches to show or hide rows."
                            },
                            color = colors.onSurfaceLowest,
                            fontSize = 12.5.sp,
                        )
                    }
                    if (mode == HomeRowOrderMode.MANUAL || hiddenRowKeys.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("row_order_reset_button")
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = OneUiShapes.Pill,
                                    onClick = onResetOrder,
                                )
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OneUiIcon(
                                resId = R.drawable.ic_oui_restart,
                                contentDescription = "Reset layout",
                                tint = colors.primaryHigh,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            OneUiText(
                                text = "Reset",
                                color = colors.primaryHigh,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OneUiSlidingSegmentedControl(
                    options = listOf("Automatic", "Manual"),
                    selectedIndex = if (mode == HomeRowOrderMode.AUTOMATIC) 0 else 1,
                    onSelectIndex = { idx ->
                        onSelectMode(
                            if (idx == 0) HomeRowOrderMode.AUTOMATIC else HomeRowOrderMode.MANUAL,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("row_order_mode_control"),
                )

                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(rows, key = { idx, row -> "${idx}_${row.key}" }) { index, row ->
                        val canMoveUp = index > 0
                        val canMoveDown = index < rows.lastIndex
                        val isHidden = row.key in hiddenRowKeys
                        val contentAlpha = if (isHidden) 0.45f else 1f
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceContainer, OneUiShapes.RowThumb)
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .alpha(contentAlpha)
                                    .background(colors.surfacePill, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                OneUiText(
                                    text = "${index + 1}",
                                    color = colors.primaryHigh,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            OneUiText(
                                text = row.title,
                                color = colors.onSurfaceHighest,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(contentAlpha),
                            )
                            if (mode == HomeRowOrderMode.MANUAL) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("row_move_up_${row.key}")
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = CircleShape,
                                            enabled = canMoveUp,
                                            onClick = { onMoveRow(row.key, -1) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OneUiIcon(
                                        resId = R.drawable.ic_oui_arrow_up,
                                        contentDescription = "Move ${row.title} up",
                                        tint = if (canMoveUp) colors.onSurfaceHighest else colors.muted.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("row_move_down_${row.key}")
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = CircleShape,
                                            enabled = canMoveDown,
                                            onClick = { onMoveRow(row.key, 1) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OneUiIcon(
                                        resId = R.drawable.ic_oui_arrow_down,
                                        contentDescription = "Move ${row.title} down",
                                        tint = if (canMoveDown) colors.onSurfaceHighest else colors.muted.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier.size(width = 52.dp, height = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OneUiSwitch(
                                    checked = !isHidden,
                                    onCheckedChange = { onToggleRowVisibility(row.key) },
                                    modifier = Modifier
                                        .testTag("row_visibility_toggle_${row.key}")
                                        .semantics {
                                            contentDescription = if (isHidden) {
                                                "Show ${row.title}"
                                            } else {
                                                "Hide ${row.title}"
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
            }
                }
            }
        }
    }
}
