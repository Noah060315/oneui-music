package com.noah060315.oneuimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.BuildConfig
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode

@Composable
fun MenuScreen(
    preferences: UserPreferences,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAudioQuality: (PreferredAudioQuality) -> Unit,
    onPrewarmClick: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var showLiked by remember { mutableStateOf(false) }
    var showRecent by remember { mutableStateOf(false) }
    var prewarmStatus by remember { mutableStateOf("Ready") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(
            start = OneUiSpacing.ScreenHorizontal,
            end = OneUiSpacing.ScreenHorizontal,
            bottom = OneUiSpacing.BottomListClearance,
        ),
    ) {
        item(key = "menu_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp, bottom = 16.dp),
            ) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onSurfaceHighest,
                )
            }
        }

        // Library Group Card
        item(key = "library_group") {
            OneUiGroupLabel("Library")
            OneUiGroupedCard {
                OneUiMenuRow(
                    icon = Icons.Rounded.Favorite,
                    title = "Liked songs",
                    subtitle = "${preferences.likedTracks.size} saved tracks",
                    onClick = { showLiked = !showLiked },
                )
                if (showLiked && preferences.likedTracks.isNotEmpty()) {
                    OneUiInsetDivider(startInset = 56.dp)
                    preferences.likedTracks.take(8).forEachIndexed { idx, track ->
                        MiniTrackListItem(
                            track = track,
                            onClick = { onPlayTrack(track, preferences.likedTracks) },
                        )
                        if (idx < preferences.likedTracks.take(8).lastIndex) {
                            OneUiInsetDivider(startInset = 72.dp)
                        }
                    }
                }
                OneUiInsetDivider(startInset = 56.dp)
                OneUiMenuRow(
                    icon = Icons.Rounded.History,
                    title = "Recently played",
                    subtitle = "${preferences.recentTracks.size} tracks",
                    onClick = { showRecent = !showRecent },
                )
                if (showRecent && preferences.recentTracks.isNotEmpty()) {
                    OneUiInsetDivider(startInset = 56.dp)
                    preferences.recentTracks.take(8).forEachIndexed { idx, track ->
                        MiniTrackListItem(
                            track = track,
                            onClick = { onPlayTrack(track, preferences.recentTracks) },
                        )
                        if (idx < preferences.recentTracks.take(8).lastIndex) {
                            OneUiInsetDivider(startInset = 72.dp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // Playback & Appearance Group Card
        item(key = "settings_group") {
            OneUiGroupLabel("Playback & appearance")
            OneUiGroupedCard {
                // Audio Quality Row
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = colors.primaryHigh,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Streaming audio quality",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Applied when resolving InnerTubeX streams",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PreferredAudioQuality.entries.forEach { quality ->
                            val selected = preferences.audioQuality == quality
                            val label = quality.name.lowercase().replaceFirstChar { it.uppercase() }
                            OneUiChoicePill(
                                label = label,
                                selected = selected,
                                onClick = { onSelectAudioQuality(quality) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                OneUiInsetDivider(startInset = 56.dp)

                // Theme Selector Row
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = colors.accentIndigo,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Theme",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Authentic One UI 8/9 SESL color tokens",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = preferences.themeMode == mode
                            val label = when (mode) {
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.SYSTEM -> "System"
                            }
                            OneUiChoicePill(
                                label = label,
                                selected = selected,
                                onClick = { onSelectTheme(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                OneUiInsetDivider(startInset = 56.dp)

                OneUiMenuRow(
                    icon = Icons.Rounded.Bolt,
                    title = "Prewarm stream engine",
                    subtitle = prewarmStatus,
                    onClick = {
                        prewarmStatus = "Prewarming InnerTubeX..."
                        onPrewarmClick()
                    },
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // About Group Card
        item(key = "about_group") {
            OneUiGroupLabel("About")
            OneUiGroupedCard {
                OneUiMenuRow(
                    icon = Icons.Rounded.Info,
                    title = "Samsung Music (One UI Compose)",
                    subtitle = "v${BuildConfig.VERSION_NAME} • InnerTubeX + Media3 + SESL Tokens",
                    showChevron = false,
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun OneUiGroupLabel(text: String) {
    Text(
        text = text,
        color = OneUiTheme.colors.onSurfaceLowest,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun OneUiMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceHigh,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun OneUiChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Box(
        modifier = modifier
            .height(36.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilButtonScale,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(
                color = if (selected) colors.primary else colors.surfacePill,
                shape = OneUiShapes.Pill,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.onSurfaceHighest else colors.onSurfaceLow,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun MiniTrackListItem(
    track: Track,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkCard(
            imageUrl = track.thumbnailUrl,
            title = track.title,
            size = 42.dp,
            shape = OneUiShapes.MiniThumb,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = colors.onSurfaceHighest,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
