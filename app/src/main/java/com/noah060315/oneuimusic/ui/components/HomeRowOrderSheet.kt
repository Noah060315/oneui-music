package com.noah060315.oneuimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.data.HomeRowDescriptor
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Bottom sheet allowing users to switch between Automatic (smart algorithmic priority)
 * and Manual (custom move-up / move-down order) Home screen row positioning.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRowOrderSheet(
    mode: HomeRowOrderMode,
    rows: List<HomeRowDescriptor>,
    onSelectMode: (HomeRowOrderMode) -> Unit,
    onMoveRow: (String, Int) -> Unit,
    onResetOrder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.onSurfaceHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Home row layout",
                        color = colors.onSurfaceHighest,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (mode == HomeRowOrderMode.AUTOMATIC) {
                            "Quick picks first, then Listen again, Radios, mixes & more."
                        } else {
                            "Use the arrows to choose which rows come first and last."
                        },
                        color = colors.onSurfaceLowest,
                        fontSize = 12.5.sp,
                    )
                }
                if (mode == HomeRowOrderMode.MANUAL) {
                    TextButton(
                        onClick = onResetOrder,
                        modifier = Modifier.testTag("row_order_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset order",
                            tint = colors.primaryHigh,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", color = colors.primaryHigh, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Mode switcher: Automatic vs Manual
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RowOrderModePill(
                    label = "Automatic",
                    icon = Icons.Rounded.AutoAwesome,
                    selected = mode == HomeRowOrderMode.AUTOMATIC,
                    onClick = { onSelectMode(HomeRowOrderMode.AUTOMATIC) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("row_order_auto_button"),
                )
                RowOrderModePill(
                    label = "Manual",
                    icon = Icons.Rounded.Tune,
                    selected = mode == HomeRowOrderMode.MANUAL,
                    onClick = { onSelectMode(HomeRowOrderMode.MANUAL) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("row_order_manual_button"),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                    val canMoveUp = index > 0
                    val canMoveDown = index < rows.lastIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceContainer, OneUiShapes.RowThumb)
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(colors.surfacePill, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = colors.primaryHigh,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = row.title,
                            color = colors.onSurfaceHighest,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (mode == HomeRowOrderMode.MANUAL) {
                            IconButton(
                                enabled = canMoveUp,
                                onClick = { onMoveRow(row.key, -1) },
                                modifier = Modifier.testTag("row_move_up_${row.key}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Move ${row.title} up",
                                    tint = if (canMoveUp) colors.onSurfaceHighest else colors.muted.copy(alpha = 0.4f),
                                )
                            }
                            IconButton(
                                enabled = canMoveDown,
                                onClick = { onMoveRow(row.key, 1) },
                                modifier = Modifier.testTag("row_move_down_${row.key}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Move ${row.title} down",
                                    tint = if (canMoveDown) colors.onSurfaceHighest else colors.muted.copy(alpha = 0.4f),
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(48.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowOrderModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .height(48.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilButtonScale,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(
                color = if (selected) colors.primary else colors.surfacePill,
                shape = OneUiShapes.Pill,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else colors.onSurfaceLow,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) Color.White else colors.onSurfaceLow,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
