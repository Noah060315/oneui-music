package com.noah060315.oneuimusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Clean One UI empty state shown when no cached feed exists and the device is offline
 * (or the initial load returned no content).
 */
@Composable
fun OneUiNoNetworkEmptyState(
    isOnline: Boolean,
    onRetry: () -> Unit,
    onOpenOfflineLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OneUiSpacing.ScreenHorizontal, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = colors.primaryHigh,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (isOnline) "Couldn't load feed" else "No network available",
            color = colors.onSurfaceHighest,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isOnline) {
                "Try refreshing or listen to music stored on this device."
            } else {
                "Connect to the internet to stream online music, or open your offline music library."
            },
            color = colors.onSurfaceLowest,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("empty_open_offline_library_button")
                .oneUiRecoilClickable(
                    scaleDown = OneUiMotion.RecoilButtonScale,
                    shape = OneUiShapes.Pill,
                    onClick = onOpenOfflineLibrary,
                )
                .background(colors.primary, OneUiShapes.Pill),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Open offline library",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("empty_retry_network_button")
                .oneUiRecoilClickable(
                    scaleDown = OneUiMotion.RecoilButtonScale,
                    shape = OneUiShapes.Pill,
                    onClick = onRetry,
                )
                .background(colors.surfacePill, OneUiShapes.Pill),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = colors.onSurfaceHighest,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Retry",
                color = colors.onSurfaceHighest,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/**
 * Compact One UI banner displayed above the cached last-status feed when offline.
 */
@Composable
fun OneUiOfflineBanner(
    onOpenOfflineLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = OneUiSpacing.ScreenHorizontal)
            .clip(OneUiShapes.SectionCard)
            .background(colors.surfaceContainer)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = colors.onSurfaceLow,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Offline • Last loaded feed",
            color = colors.onSurfaceLow,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .height(48.dp)
                .testTag("offline_banner_open_library_button")
                .oneUiRecoilClickable(
                    scaleDown = OneUiMotion.RecoilButtonScale,
                    shape = OneUiShapes.Pill,
                    onClick = onOpenOfflineLibrary,
                )
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Local music",
                color = colors.primaryHigh,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
