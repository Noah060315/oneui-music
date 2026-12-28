package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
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
    val ArtworkSize = 296.dp
    val ArtworkCorner = 22.dp
    val ArtworkShape = RoundedCornerShape(ArtworkCorner)
    const val PausedArtworkScale = 0.78f
}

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

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        if (showBackdrop) {
            NativeBlurredCoverBackdrop(
                imageUrl = activeTrack.thumbnailUrl,
                title = activeTrack.title,
                blurRadius = 56.dp,
                scrimAlpha = 0.56f,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar with drag-to-collapse gesture, collapse chevron & One UI segmented toggle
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = contentAlpha }
                    .then(dragModifier)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("now_playing_collapse")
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
                        .background(colors.surfacePill.copy(alpha = 0.72f))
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
                Spacer(modifier = Modifier.width(48.dp))
            }

            // Tab content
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
                        isDisliked = isDisliked,
                        showAddToPlaylist = isSignedIn,
                        showArtwork = showArtwork,
                        showInlineLyrics = showInlineLyrics,
                        contentAlpha = contentAlpha,
                        onToggleInlineLyrics = { showInlineLyrics = !showInlineLyrics },
                        onArtworkSlotPositioned = onArtworkSlotPositioned,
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

@Composable
private fun PlayerControlPane(
    playerState: PlayerUiState,
    isLiked: Boolean,
    isDisliked: Boolean,
    showAddToPlaylist: Boolean,
    showArtwork: Boolean,
    showInlineLyrics: Boolean,
    contentAlpha: Float,
    onToggleInlineLyrics: () -> Unit,
    onArtworkSlotPositioned: ((LayoutCoordinates) -> Unit)?,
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
            .padding(horizontal = 26.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(0.6f))

        // Artwork & inline synced lyrics crossfade stage
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(318.dp),
            contentAlignment = Alignment.Center,
        ) {
            val targetArtworkSize = minOf(maxWidth, NowPlayingMetrics.ArtworkSize)

            // Invisible/positioned anchor box reporting exact unscaled slot coordinates for morph
            Box(
                modifier = Modifier
                    .size(targetArtworkSize)
                    .onGloballyPositioned { coords -> onArtworkSlotPositioned?.invoke(coords) },
                contentAlignment = Alignment.Center,
            ) {
                ArtworkCard(
                    imageUrl = currentTrack.thumbnailUrl,
                    title = currentTrack.title,
                    size = targetArtworkSize,
                    shape = NowPlayingMetrics.ArtworkShape,
                    labelSize = 24.sp,
                    modifier = Modifier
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
                )
            }

            // "Synced lyrics" badge tucked softly under the cover edge when paused/playing
            androidx.compose.animation.AnimatedVisibility(
                visible = hasSyncedLyrics && !showInlineLyrics && showArtwork,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 0.dp)
                    .graphicsLayer { alpha = contentAlpha },
            ) {
                Text(
                    text = "Synced lyrics",
                    color = colors.onSurfaceHigh.copy(alpha = 0.84f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(OneUiShapes.Pill)
                        .clickable { onToggleInlineLyrics() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            // Crossfaded inline centered synced lyrics directly over the dimmed cover art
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

        Spacer(modifier = Modifier.weight(0.9f))

        // Track Title + Artist + Like Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentTrack.title,
                    color = colors.onSurfaceHighest,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = currentTrack.artist,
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
                .graphicsLayer { alpha = contentAlpha }
                .clip(OneUiShapes.Pill)
                .background(colors.surfacePill.copy(alpha = 0.72f))
                .border(0.6.dp, colors.artRimStroke, OneUiShapes.Pill)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playerState.audioFormatBadge.contains("Dolby", ignoreCase = true) ||
                currentTrack.isDolbyAtmos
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
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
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
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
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
