package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.data.model.formatDurationMillis
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.DolbyDoubleDEmblem
import com.noah060315.oneuimusic.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import kotlin.math.abs

object NowPlayingMetrics {
    val ArtworkSize = 312.dp
    val ArtworkCorner = 28.dp
    val ArtworkShape = RoundedCornerShape(ArtworkCorner)
    const val PausedArtworkScale = 0.78f
}

private enum class NowPlayingTab(val label: String) {
    PLAYER("Player"),
    LYRICS("Lyrics"),
    QUEUE("Up Next"),
}

/**
 * Samsung Music-inspired Now Playing sheet:
 * - Minimal top bar: collapse chevron left + Lyrics, Audio Info, and Overflow Menu right
 * - Large rounded squircle artwork with "Synced lyrics" badge tucked inside bottom-left corner
 * - Play/pause spring bounce & tap-cover inline synced lyrics crossfade over dimmed artwork
 * - Centered marquee title with soft fading left/right edges + crisp centered artist subtitle
 * - Spacious 3-icon action bar (Queue | Like | Add to playlist / Lyrics)
 * - Clean thin white seekbar with crisp circular white thumb & timestamps tucked underneath
 * - 5 floating minimalist transport icons (Shuffle | Prev | Play-Pause | Next | Repeat)
 */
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
    showBackdrop: Boolean = true,
    showArtwork: Boolean = true,
    contentAlpha: Float = 1f,
    onArtworkSlotPositioned: ((LayoutCoordinates) -> Unit)? = null,
    onOverlayArtworkHiddenChanged: ((Boolean) -> Unit)? = null,
    openToQueue: Boolean = false,
    onOpenToQueueConsumed: (() -> Unit)? = null,
    onDragDeltaY: ((Float) -> Unit)? = null,
    onDragEnd: ((Float) -> Unit)? = null,
) {
    val colors = OneUiTheme.colors
    var selectedTab by remember {
        mutableStateOf(if (openToQueue) NowPlayingTab.QUEUE else NowPlayingTab.PLAYER)
    }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAudioInfoDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val activeTrack = playerState.currentTrack ?: return
    var showInlineLyrics by remember(activeTrack.id) { mutableStateOf(false) }

    LaunchedEffect(openToQueue) {
        if (openToQueue) {
            selectedTab = NowPlayingTab.QUEUE
            onOpenToQueueConsumed?.invoke()
        }
    }

    LaunchedEffect(selectedTab, showInlineLyrics) {
        onOverlayArtworkHiddenChanged?.invoke(selectedTab != NowPlayingTab.PLAYER || showInlineLyrics)
    }

    if (showAudioInfoDialog) {
        AlertDialog(
            onDismissRequest = { showAudioInfoDialog = false },
            containerColor = colors.surface,
            title = { Text("Audio stream", color = colors.onSurfaceHighest) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (playerState.audioFormatBadge.contains("Dolby", ignoreCase = true) ||
                            activeTrack.isDolbyAtmos
                        ) {
                            DolbyDoubleDEmblem(
                                color = colors.primaryHigh,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                        Text(
                            text = playerState.audioFormatBadge.ifBlank { "Standard stereo" },
                            color = colors.primaryHigh,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "${activeTrack.title} • ${activeTrack.artist}",
                        color = colors.onSurfaceLow,
                        fontSize = 13.5.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioInfoDialog = false }) {
                    Text("Done", color = colors.primaryHigh)
                }
            },
        )
    }

    if (showPlaylistPicker) {
        val currentTrack = activeTrack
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

    Box(modifier = modifier.fillMaxSize()) {
        if (showBackdrop) {
            NativeBlurredCoverBackdrop(
                imageUrl = activeTrack.thumbnailUrl,
                title = activeTrack.title,
                blurRadius = 56.dp,
                scrimAlpha = 0.56f,
                bottomScrimExtra = -0.14f,
                topScrimExtra = 0.24f,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Minimal Samsung Music top bar: Collapse chevron (left) | Lyrics, Quality, More (right)
            val dragModifier = if (onDragDeltaY != null || onDragEnd != null) {
                Modifier.pointerInput(Unit) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { velocityTracker.resetTracking() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            onDragDeltaY?.invoke(dragAmount)
                        },
                        onDragEnd = {
                            val vy = velocityTracker.calculateVelocity().y
                            onDragEnd?.invoke(vy)
                        },
                        onDragCancel = {
                            onDragEnd?.invoke(0f)
                        },
                    )
                }
            } else {
                Modifier
            }

            val glassFill = if (colors.isDark) Color(0x4224242C) else Color(0xCCF4F4F8)
            val glassBorderBrush = Brush.verticalGradient(
                colors = listOf(colors.floatingBorderTop, colors.floatingBorderBottom),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = contentAlpha }
                    .then(dragModifier)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // One UI floating circular glass collapse button
                val collapseLabel = if (selectedTab != NowPlayingTab.PLAYER) "Back to player" else "Collapse player"
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_collapse")
                        .semantics { contentDescription = collapseLabel }
                        .background(glassFill, CircleShape)
                        .border(0.8.dp, glassBorderBrush, CircleShape)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = {
                                if (selectedTab != NowPlayingTab.PLAYER) {
                                    selectedTab = NowPlayingTab.PLAYER
                                } else {
                                    onDismiss()
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiCollapseChevronIcon(
                        color = colors.onSurfaceHighest,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Subtle centered pane title only when viewing full Lyrics or Up Next
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selectedTab != NowPlayingTab.PLAYER) {
                        Text(
                            text = selectedTab.label,
                            color = colors.onSurfaceHighest,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // One UI floating capsule pill grouping Lyrics, Equalizer, and Overflow actions
                Box {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .background(glassFill, OneUiShapes.Pill)
                            .border(0.8.dp, glassBorderBrush, OneUiShapes.Pill),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val lyricsActive = selectedTab == NowPlayingTab.LYRICS || showInlineLyrics
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("now_playing_lyrics_button")
                                .semantics { contentDescription = "Lyrics" }
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = CircleShape,
                                    onClick = {
                                        if (selectedTab == NowPlayingTab.PLAYER) {
                                            showInlineLyrics = !showInlineLyrics
                                        } else {
                                            selectedTab = if (selectedTab == NowPlayingTab.LYRICS) {
                                                NowPlayingTab.PLAYER
                                            } else {
                                                NowPlayingTab.LYRICS
                                            }
                                        }
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (lyricsActive) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(colors.primaryHigh.copy(alpha = 0.24f), CircleShape),
                                )
                            }
                            OneUiLyricsLinesIcon(
                                color = if (lyricsActive) colors.primaryHigh else colors.onSurfaceHighest,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("now_playing_audio_info")
                                .semantics { contentDescription = "Audio stream quality" }
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = CircleShape,
                                    onClick = { showAudioInfoDialog = true },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            OneUiEqualizerBarsIcon(
                                color = colors.onSurfaceHighest,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("now_playing_more_button")
                                .semantics { contentDescription = "More options" }
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = CircleShape,
                                    onClick = { showOverflowMenu = true },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            OneUiOverflowDotsIcon(
                                color = colors.onSurfaceHighest,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = colors.surface,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Full lyrics", color = colors.onSurfaceHighest) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = colors.onSurfaceHigh)
                            },
                            onClick = {
                                showOverflowMenu = false
                                selectedTab = NowPlayingTab.LYRICS
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Up Next queue", color = colors.onSurfaceHighest) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = colors.onSurfaceHigh)
                            },
                            onClick = {
                                showOverflowMenu = false
                                selectedTab = NowPlayingTab.QUEUE
                            },
                        )
                        if (isSignedIn) {
                            DropdownMenuItem(
                                text = { Text("Add to playlist", color = colors.onSurfaceHighest) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = colors.onSurfaceHigh)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showPlaylistPicker = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isDisliked) "Remove dislike" else "Dislike song",
                                        color = colors.onSurfaceHighest,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isDisliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                        contentDescription = null,
                                        tint = colors.onSurfaceHigh,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleDislike()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Audio quality", color = colors.onSurfaceHighest) },
                            leadingIcon = {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = colors.onSurfaceHigh)
                            },
                            onClick = {
                                showOverflowMenu = false
                                showAudioInfoDialog = true
                            },
                        )
                    }
                }
            }

            // Main content area
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(240, easing = OneUiMotion.SineInOut80)) togetherWith
                        fadeOut(tween(180, easing = OneUiMotion.SineInOut80))
                },
                label = "nowPlayingTab",
                modifier = Modifier.weight(1f),
            ) { tab ->
                when (tab) {
                    NowPlayingTab.PLAYER -> PlayerControlPane(
                        playerState = playerState,
                        isLiked = isLiked,
                        showAddToPlaylist = isSignedIn,
                        showArtwork = showArtwork,
                        showInlineLyrics = showInlineLyrics,
                        contentAlpha = contentAlpha,
                        onToggleInlineLyrics = { showInlineLyrics = !showInlineLyrics },
                        onOpenQueue = { selectedTab = NowPlayingTab.QUEUE },
                        onArtworkSlotPositioned = onArtworkSlotPositioned,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onToggleLike = onToggleLike,
                        onOpenPlaylistPicker = { showPlaylistPicker = true },
                    )
                    NowPlayingTab.LYRICS -> LyricsPane(
                        playerState = playerState,
                        onSeekTo = onSeekTo,
                        compactInline = false,
                        modifier = Modifier.graphicsLayer { alpha = contentAlpha },
                    )
                    NowPlayingTab.QUEUE -> QueuePane(
                        playerState = playerState,
                        onSelectQueueTrack = onSelectQueueTrack,
                        modifier = Modifier.graphicsLayer { alpha = contentAlpha },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerControlPane(
    playerState: PlayerUiState,
    isLiked: Boolean,
    showAddToPlaylist: Boolean,
    showArtwork: Boolean,
    showInlineLyrics: Boolean,
    contentAlpha: Float,
    onToggleInlineLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onArtworkSlotPositioned: ((LayoutCoordinates) -> Unit)?,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
) {
    val currentTrack = playerState.currentTrack ?: return
    val colors = OneUiTheme.colors
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val hasSyncedLyrics = playerState.lyrics.syncedLines.isNotEmpty()
    val hasAnyLyrics = hasSyncedLyrics || !playerState.lyrics.plainText.isNullOrBlank()

    // Signature Samsung Music play/pause artwork bounce (0.78 paused -> 1.0 playing)
    val artworkScale by animateFloatAsState(
        targetValue = when {
            showInlineLyrics -> 0.92f
            playerState.isPlaying -> 1f
            else -> NowPlayingMetrics.PausedArtworkScale
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 240f),
        label = "artworkScale",
    )
    val artworkAlpha by animateFloatAsState(
        targetValue = if (showInlineLyrics) 0.18f else 1f,
        animationSpec = tween(durationMillis = 280, easing = OneUiMotion.SineInOut80),
        label = "artworkDimAlpha",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(0.25f))

        // Large rounded squircle artwork with "Synced lyrics" badge tucked inside bottom-left corner
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(322.dp),
            contentAlignment = Alignment.Center,
        ) {
            val targetArtworkSize = minOf(maxWidth, NowPlayingMetrics.ArtworkSize)

            Box(
                modifier = Modifier
                    .size(targetArtworkSize)
                    .onGloballyPositioned { coords -> onArtworkSlotPositioned?.invoke(coords) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(targetArtworkSize)
                        .alpha(if (showArtwork || showInlineLyrics) 1f else 0f)
                        .graphicsLayer {
                            scaleX = artworkScale
                            scaleY = artworkScale
                            alpha = artworkAlpha
                        }
                        .clip(NowPlayingMetrics.ArtworkShape)
                        .testTag("now_playing_artwork")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleInlineLyrics,
                        ),
                ) {
                    ArtworkCard(
                        imageUrl = currentTrack.thumbnailUrl,
                        title = currentTrack.title,
                        size = targetArtworkSize,
                        shape = NowPlayingMetrics.ArtworkShape,
                        labelSize = 24.sp,
                    )

                    // "Synced lyrics" pill tucked snugly inside the artwork's bottom-left corner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = hasSyncedLyrics && !showInlineLyrics && showArtwork,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .graphicsLayer { alpha = contentAlpha },
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topEnd = 14.dp))
                                .background(Color.Black.copy(alpha = 0.54f))
                                .clickable { onToggleInlineLyrics() }
                                .padding(start = 14.dp, end = 12.dp, top = 6.dp, bottom = 7.dp),
                        ) {
                            Text(
                                text = "Synced lyrics",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Crossfaded inline centered synced lyrics directly over dimmed cover art
            AnimatedContent(
                targetState = showInlineLyrics,
                transitionSpec = {
                    (fadeIn(tween(260, easing = OneUiMotion.SineInOut80)) +
                        scaleIn(tween(260), initialScale = 0.94f)) togetherWith
                        (fadeOut(tween(200, easing = OneUiMotion.SineInOut80)) +
                            scaleOut(tween(200), targetScale = 0.96f))
                },
                label = "inlineLyricsCrossfade",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha },
            ) { showingLyrics ->
                if (showingLyrics) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LyricsPane(
                            playerState = playerState,
                            onSeekTo = onSeekTo,
                            compactInline = true,
                            onBackgroundTap = onToggleInlineLyrics,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (hasAnyLyrics) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .testTag("now_playing_close_inline_lyrics")
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilButtonScale,
                                        shape = CircleShape,
                                        onClick = onToggleInlineLyrics,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = "Show album cover",
                                    tint = colors.onSurfaceHigh.copy(alpha = 0.82f),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Centered marquee track title with soft horizontal edge fade + centered artist name
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = currentTrack.title,
                color = colors.onSurfaceHighest,
                fontSize = 23.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.08f to Color.Black,
                                0.92f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        velocity = 28.dp,
                    ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = currentTrack.artist,
                color = colors.onSurfaceHighest.copy(alpha = 0.78f),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Spacious 3-icon action bar matching screenshot: Queue | Heart | Add (or Lyrics when signed out)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .testTag("now_playing_queue_button")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onOpenQueue,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Up Next queue",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(25.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(52.dp)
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
                    tint = if (isLiked) colors.functionalRed else colors.onSurfaceHighest,
                    modifier = Modifier.size(26.dp),
                )
            }

            if (showAddToPlaylist) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("now_playing_add_to_playlist")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = onOpenPlaylistPicker,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add to playlist",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("now_playing_inline_lyrics_action")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = onToggleInlineLyrics,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Toggle synced lyrics",
                        tint = if (showInlineLyrics) colors.primaryHigh else colors.onSurfaceHighest,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Clean thin white seekbar matching Samsung Music
        val sliderState = remember { SliderState(value = playerState.progress.coerceIn(0f, 1f)) }
        LaunchedEffect(playerState.progress, isDragging) {
            if (!isDragging) {
                sliderState.value = playerState.progress.coerceIn(0f, 1f)
            }
        }
        val sliderInteraction = remember { MutableInteractionSource() }
        Slider(
            state = sliderState,
            onValueChange = { fraction ->
                isDragging = true
                dragFraction = fraction
                sliderState.value = fraction
            },
            onValueChangeFinished = {
                isDragging = false
                val targetMs = (dragFraction * playerState.durationMs).toLong()
                onSeekTo(targetMs)
            },
            interactionSource = sliderInteraction,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(colors.onSurfaceHighest, CircleShape),
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier.height(2.5.dp),
                    colors = SliderDefaults.colors(
                        activeTrackColor = colors.onSurfaceHighest,
                        inactiveTrackColor = colors.onSurfaceHighest.copy(alpha = 0.24f),
                    ),
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 4.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayPos = if (isDragging) (dragFraction * playerState.durationMs).toLong() else playerState.positionMs
            Text(
                text = formatDurationMillis(displayPos),
                color = colors.onSurfaceHighest.copy(alpha = 0.85f),
                fontSize = 12.5.sp,
            )
            Text(
                text = formatDurationMillis(playerState.durationMs),
                color = colors.onSurfaceHighest.copy(alpha = 0.85f),
                fontSize = 12.5.sp,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5 minimalist floating transport icons (no heavy solid circle behind Play/Pause!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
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
                    tint = if (playerState.shuffleEnabled) {
                        colors.primaryHigh
                    } else {
                        colors.onSurfaceHighest.copy(alpha = 0.85f)
                    },
                    modifier = Modifier.size(23.dp),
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
                    modifier = Modifier.size(34.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .testTag("now_playing_play_pause")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onTogglePlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (playerState.isBuffering) {
                    CircularProgressIndicator(
                        color = colors.onSurfaceHighest,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(44.dp),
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
                    modifier = Modifier.size(34.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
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
                    tint = if (playerState.repeatMode != RepeatMode.OFF) {
                        colors.primaryHigh
                    } else {
                        colors.onSurfaceHighest.copy(alpha = 0.85f)
                    },
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
    }
}

@Composable
private fun LyricsPane(
    playerState: PlayerUiState,
    onSeekTo: (Long) -> Unit,
    compactInline: Boolean,
    modifier: Modifier = Modifier,
    onBackgroundTap: (() -> Unit)? = null,
) {
    val colors = OneUiTheme.colors
    val lyrics = playerState.lyrics
    val bgClickModifier = if (onBackgroundTap != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onBackgroundTap,
        )
    } else {
        Modifier
    }

    when {
        lyrics.isLoading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .then(bgClickModifier),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.primaryHigh)
            }
        }
        lyrics.syncedLines.isNotEmpty() -> {
            val activeIndex = lyrics.syncedLines.indexOfLast { playerState.positionMs >= it.startMillis }
                .coerceAtLeast(0)
            val listState = rememberLazyListState()

            LaunchedEffect(activeIndex, compactInline) {
                val leadItems = if (compactInline) 2 else 3
                listState.animateScrollToItem((activeIndex - leadItems).coerceAtLeast(0))
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    horizontal = if (compactInline) 10.dp else 24.dp,
                    vertical = if (compactInline) 48.dp else 72.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(if (compactInline) 12.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = modifier
                    .fillMaxSize()
                    .then(bgClickModifier),
            ) {
                itemsIndexed(lyrics.syncedLines) { idx, line ->
                    val active = idx == activeIndex
                    val dist = abs(idx - activeIndex)
                    val targetColor = if (active) {
                        colors.primaryHigh
                    } else {
                        val alpha = when (dist) {
                            1 -> 0.85f
                            2 -> 0.65f
                            3 -> 0.48f
                            else -> 0.36f
                        }
                        colors.onSurfaceHighest.copy(alpha = alpha)
                    }
                    val animatedColor by animateColorAsState(
                        targetValue = targetColor,
                        animationSpec = tween(durationMillis = 220),
                        label = "lyricColor",
                    )
                    val animatedScale by animateFloatAsState(
                        targetValue = if (active) 1.03f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
                        label = "lyricScale",
                    )
                    Text(
                        text = line.text,
                        color = animatedColor,
                        fontSize = when {
                            active && compactInline -> 19.sp
                            active -> 21.sp
                            compactInline -> 16.sp
                            else -> 17.5.sp
                        },
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        lineHeight = when {
                            active && compactInline -> 25.sp
                            active -> 28.sp
                            compactInline -> 22.sp
                            else -> 24.sp
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = animatedScale
                                scaleY = animatedScale
                            }
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = OneUiShapes.MiniThumb,
                                onClick = { onSeekTo(line.startMillis) },
                            )
                            .padding(vertical = 3.dp, horizontal = 6.dp),
                    )
                }
            }
        }
        !lyrics.plainText.isNullOrBlank() -> {
            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = if (compactInline) 12.dp else 24.dp,
                    vertical = if (compactInline) 32.dp else 36.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = modifier
                    .fillMaxSize()
                    .then(bgClickModifier),
            ) {
                item {
                    Text(
                        text = lyrics.plainText,
                        color = colors.onSurfaceHigh.copy(alpha = 0.9f),
                        fontSize = if (compactInline) 16.sp else 17.5.sp,
                        lineHeight = if (compactInline) 24.sp else 28.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        else -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .then(bgClickModifier)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No lyrics available for this track.",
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
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    if (playerState.queue.isEmpty()) {
        Box(
            modifier = modifier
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
        modifier = modifier.fillMaxSize(),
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

@Composable
private fun OneUiCollapseChevronIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.9.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.34f)
            lineTo(size.width * 0.50f, size.height * 0.68f)
            lineTo(size.width * 0.84f, size.height * 0.34f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun OneUiLyricsLinesIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.24f),
            end = Offset(size.width * 0.86f, size.height * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.50f),
            end = Offset(size.width * 0.86f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.76f),
            end = Offset(size.width * 0.56f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = stroke * 0.9f,
            center = Offset(size.width * 0.78f, size.height * 0.76f),
        )
    }
}

@Composable
private fun OneUiEqualizerBarsIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.85.dp.toPx()
        val fractions = floatArrayOf(0.38f, 0.72f, 0.96f, 0.58f, 0.34f)
        val step = size.width * 0.20f
        val startX = size.width * 0.10f
        fractions.forEachIndexed { idx, frac ->
            val x = startX + idx * step
            val halfH = (size.height * frac * 0.44f)
            val cy = size.height / 2f
            drawLine(
                color = color,
                start = Offset(x, cy - halfH),
                end = Offset(x, cy + halfH),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun OneUiOverflowDotsIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val r = 1.65.dp.toPx()
        val positions = floatArrayOf(0.24f, 0.50f, 0.76f)
        positions.forEach { frac ->
            drawCircle(
                color = color,
                radius = r,
                center = Offset(cx, size.height * frac),
            )
        }
    }
}

