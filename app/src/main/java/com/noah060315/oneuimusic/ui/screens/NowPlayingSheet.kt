package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.data.model.formatDurationMillis
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.DolbyDoubleDEmblem
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

private enum class NowPlayingTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Up Next"),
}

@Composable
fun NowPlayingSheet(
    playerState: PlayerUiState,
    isLiked: Boolean,
    isDisliked: Boolean = false,
    isSignedIn: Boolean = false,
    playlists: List<MediaCardItem> = emptyList(),
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit = {},
    onAddToPlaylist: (String, Track) -> Unit = { _, _ -> },
    onCreatePlaylistWithTrack: (String, Track) -> Unit = { _, _ -> },
    onSelectQueueTrack: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var selectedTab by remember { mutableStateOf(NowPlayingTab.PLAYER) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    if (showPlaylistPicker) {
        val currentTrack = playerState.currentTrack
        val selectablePlaylists = playlists.filter {
            val pid = it.playlistId ?: it.browseId?.removePrefix("VL")
            !pid.isNullOrBlank() && pid != "LM"
        }
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = colors.surface,
            title = { Text("Add to playlist", color = colors.onSurfaceHighest) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            singleLine = true,
                            label = { Text("New playlist") },
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = CircleShape,
                                    onClick = {
                                        val clean = newPlaylistName.trim()
                                        if (clean.isNotEmpty()) {
                                            onCreatePlaylistWithTrack(clean, currentTrack)
                                            newPlaylistName = ""
                                            showPlaylistPicker = false
                                        }
                                    },
                                )
                                .background(colors.primary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create playlist and add song",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    if (selectablePlaylists.isEmpty()) {
                        Text(
                            text = "No playlists yet. Create one above to save this song.",
                            color = colors.onSurfaceLowest,
                            fontSize = 13.5.sp,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(
                                items = selectablePlaylists,
                                key = { idx, item -> "${idx}_${item.id}" },
                            ) { _, item ->
                                val pid = item.playlistId ?: item.browseId?.removePrefix("VL") ?: return@itemsIndexed
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(OneUiShapes.MiniThumb)
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilListScale,
                                            shape = OneUiShapes.MiniThumb,
                                            onClick = {
                                                onAddToPlaylist(pid, currentTrack)
                                                showPlaylistPicker = false
                                            },
                                        )
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ArtworkCard(
                                        imageUrl = item.thumbnailUrl,
                                        title = item.title,
                                        size = 36.dp,
                                        shape = OneUiShapes.MiniThumb,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = colors.onSurfaceHighest,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = item.subtitle,
                                            color = colors.onSurfaceLowest,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text("Close", color = colors.primaryHigh)
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            Color(0xFF1F1C3A),
                            Color(0xFF0E0E14),
                            Color(0xFF010102),
                        )
                    } else {
                        listOf(
                            Color(0xFFE7E8F8),
                            colors.background,
                            colors.background,
                        )
                    },
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with collapse chevron & One UI RoundedTabLayout-style segmented toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onDismiss,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse player",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // RoundedTabLayout-inspired segmented switcher
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(OneUiShapes.Pill)
                        .background(colors.surfacePill.copy(alpha = 0.85f))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NowPlayingTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(OneUiShapes.Pill)
                                .background(
                                    if (active) colors.surfaceContainerHigh else Color.Transparent,
                                    OneUiShapes.Pill,
                                )
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = OneUiShapes.Pill,
                                    onClick = { selectedTab = tab },
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                color = if (active) colors.onSurfaceHighest else colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(42.dp))
            }

            // Tab content
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(220, easing = OneUiMotion.SineInOut80)) togetherWith
                        fadeOut(tween(180, easing = OneUiMotion.SineInOut80))
                },
                label = "nowPlayingTab",
                modifier = Modifier.weight(1f),
            ) { tab ->
                when (tab) {
                    NowPlayingTab.PLAYER -> PlayerControlPane(
                        playerState = playerState,
                        isLiked = isLiked,
                        isDisliked = isDisliked,
                        showAddToPlaylist = isSignedIn && !playerState.isPreviewTrack,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onToggleLike = onToggleLike,
                        onToggleDislike = onToggleDislike,
                        onOpenPlaylistPicker = { showPlaylistPicker = true },
                    )
                    NowPlayingTab.LYRICS -> LyricsPane(
                        playerState = playerState,
                        onSeekTo = onSeekTo,
                    )
                    NowPlayingTab.QUEUE -> QueuePane(
                        playerState = playerState,
                        onSelectQueueTrack = onSelectQueueTrack,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerControlPane(
    playerState: PlayerUiState,
    isLiked: Boolean,
    isDisliked: Boolean,
    showAddToPlaylist: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
) {
    val colors = OneUiTheme.colors
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val artworkScale by animateFloatAsState(
        targetValue = if (playerState.isPlaying) 1f else 0.91f,
        animationSpec = tween(durationMillis = 380, easing = OneUiMotion.SineInOut90),
        label = "artworkScale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 26.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(0.8f))

        // Large rounded cover art scaling gently with play/pause state
        ArtworkCard(
            imageUrl = playerState.currentTrack.thumbnailUrl,
            title = playerState.currentTrack.title,
            size = 296.dp,
            shape = RoundedCornerShape(26.dp),
            badgeLabel = "VALUE".takeIf { playerState.isPreviewTrack },
            accentStart = 0xFF566B30L.takeIf { playerState.isPreviewTrack },
            accentEnd = 0xFF1D2414L.takeIf { playerState.isPreviewTrack },
            labelSize = 24.sp,
            modifier = Modifier.graphicsLayer {
                scaleX = artworkScale
                scaleY = artworkScale
            },
        )

        Spacer(modifier = Modifier.weight(1f))

        // Track Title + Artist + Like Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playerState.currentTrack.title,
                    color = colors.onSurfaceHighest,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = playerState.currentTrack.artist,
                    color = colors.onSurfaceLow,
                    fontSize = 15.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            if (showAddToPlaylist) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_add_to_playlist")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = onOpenPlaylistPicker,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = colors.onSurfaceLow,
                        modifier = Modifier.size(25.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_dislike_button")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = onToggleDislike,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                        contentDescription = if (isDisliked) "Remove dislike" else "Dislike song",
                        tint = if (isDisliked) colors.onSurfaceHighest else colors.onSurfaceLow,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_like_button")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onToggleLike,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) colors.functionalRed else colors.onSurfaceLow,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Audio quality pill badge
        Row(
            modifier = Modifier
                .align(Alignment.Start)
                .clip(OneUiShapes.Pill)
                .background(colors.surfacePill.copy(alpha = 0.75f))
                .border(0.6.dp, colors.artRimStroke, OneUiShapes.Pill)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playerState.audioFormatBadge.contains("Dolby", ignoreCase = true) ||
                playerState.currentTrack.isDolbyAtmos
            ) {
                DolbyDoubleDEmblem(
                    color = colors.onSurfaceHigh,
                    modifier = Modifier.padding(end = 5.dp),
                )
            }
            Text(
                text = playerState.audioFormatBadge,
                color = colors.onSurfaceHigh,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // One UI SeekBar
        val sliderValue = if (isDragging) dragFraction else playerState.progress
        Slider(
            value = sliderValue,
            onValueChange = { fraction ->
                isDragging = true
                dragFraction = fraction
            },
            onValueChangeFinished = {
                isDragging = false
                val targetMs = (dragFraction * playerState.durationMs).toLong()
                onSeekTo(targetMs)
            },
            colors = SliderDefaults.colors(
                thumbColor = colors.onSurfaceHighest,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.onSurfaceHighest.copy(alpha = 0.16f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayPos = if (isDragging) (dragFraction * playerState.durationMs).toLong() else playerState.positionMs
            Text(
                text = formatDurationMillis(displayPos),
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
            )
            Text(
                text = formatDurationMillis(playerState.durationMs),
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Playback Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onToggleShuffle,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (playerState.shuffleEnabled) colors.primaryHigh else colors.onSurfaceLowest,
                    modifier = Modifier.size(24.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onSkipPrevious,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(38.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onTogglePlayPause,
                    )
                    .background(colors.onSurfaceHighest, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (playerState.isBuffering) {
                    CircularProgressIndicator(
                        color = colors.background,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = colors.background,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onSkipNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(38.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onCycleRepeat,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playerState.repeatMode == RepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = "Repeat",
                    tint = if (playerState.repeatMode != RepeatMode.OFF) colors.primaryHigh else colors.onSurfaceLowest,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun LyricsPane(
    playerState: PlayerUiState,
    onSeekTo: (Long) -> Unit,
) {
    val colors = OneUiTheme.colors
    val lyrics = playerState.lyrics

    when {
        lyrics.isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }
        }
        lyrics.syncedLines.isNotEmpty() -> {
            val activeIndex = lyrics.syncedLines.indexOfLast { playerState.positionMs >= it.startMillis }
                .coerceAtLeast(0)
            val listState = rememberLazyListState()

            LaunchedEffect(activeIndex) {
                listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(lyrics.syncedLines) { idx, line ->
                    val active = idx == activeIndex
                    Text(
                        text = line.text,
                        color = if (active) colors.onSurfaceHighest else colors.onSurfaceLowest.copy(alpha = 0.55f),
                        fontSize = if (active) 24.sp else 19.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        lineHeight = if (active) 31.sp else 25.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = OneUiShapes.MiniThumb,
                                onClick = { onSeekTo(line.startMillis) },
                            )
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
        !lyrics.plainText.isNullOrBlank() -> {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Text(
                        text = lyrics.plainText,
                        color = colors.onSurfaceHigh,
                        fontSize = 18.sp,
                        lineHeight = 29.sp,
                    )
                }
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (playerState.isPreviewTrack) {
                        "Play any track to load live synced lyrics from YouTube Music."
                    } else {
                        "No lyrics available for this track."
                    },
                    color = colors.onSurfaceLowest,
                    fontSize = 15.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun QueuePane(
    playerState: PlayerUiState,
    onSelectQueueTrack: (Track) -> Unit,
) {
    val colors = OneUiTheme.colors
    if (playerState.queue.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Your Up Next queue will populate automatically when you play a song.",
                color = colors.onSurfaceLowest,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = OneUiSpacing.ScreenHorizontal,
            vertical = 16.dp,
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "queue_card") {
            OneUiGroupedCard {
                playerState.queue.forEachIndexed { idx, track ->
                    val isCurrent = idx == playerState.currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onSelectQueueTrack(track) },
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkCard(
                            imageUrl = track.thumbnailUrl,
                            title = track.title,
                            size = 46.dp,
                            shape = OneUiShapes.MiniThumb,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (isCurrent) colors.primaryHigh else colors.onSurfaceHighest,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                color = colors.onSurfaceLowest,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (idx < playerState.queue.lastIndex) {
                        OneUiInsetDivider(startInset = 72.dp)
                    }
                }
            }
        }
    }
}
