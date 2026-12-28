package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    DISCOVER("Discover", Icons.Rounded.Explore, Icons.Outlined.Explore),
    MENU("Menu", Icons.Rounded.Menu, Icons.Rounded.Menu),
}

/**
 * Centered floating capsule bottom navigation bar matching One UI 8/9 and the reference screenshot:
 * `276.dp × 66.dp`, `RoundedCornerShape(34.dp)`, frosted dark glass + top-lit `1.dp` border,
 * and an animated sliding active pill indicator (`OneUiMotion.SineInOut90`, 320ms).
 */
@Composable
fun OneUiFloatingBottomNav(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val tabs = MainTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .width(OneUiSpacing.FloatingNavWidth)
            .height(OneUiSpacing.FloatingNavHeight)
            .shadow(
                elevation = 18.dp,
                shape = OneUiShapes.FloatingNav,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.65f),
            )
            .clip(OneUiShapes.FloatingNav)
            .background(colors.floatingNavFill)
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.floatingBorderTop, colors.floatingBorderBottom),
                ),
                shape = OneUiShapes.FloatingNav,
            )
            .padding(5.dp),
    ) {
        val segmentWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = tween(durationMillis = 320, easing = OneUiMotion.SineInOut90),
            label = "bottomNavIndicatorOffset",
        )

        // Sliding active pill enclosing both icon and label
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.floatingNavActivePill),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) colors.onSurfaceHighest else colors.onSurfaceLowest,
                    animationSpec = tween(durationMillis = 220, easing = OneUiMotion.SineInOut80),
                    label = "navItemColor_${tab.name}",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(28.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = contentColor,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
