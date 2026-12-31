package com.noah060315.oneuimusic.ui.screens

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.local.LocalTrackEntity
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.data.model.formatDurationMillis
import com.noah060315.oneuimusic.data.model.formatDurationSeconds
import com.noah060315.oneuimusic.player.AudioEffectsConfig
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ArtworkUrlOptimizer
import com.noah060315.oneuimusic.ui.components.OneUiDialog
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiPopupMenu
import com.noah060315.oneuimusic.ui.components.OneUiPopupMenuItem
import com.noah060315.oneuimusic.ui.components.OneUiSlider
import com.noah060315.oneuimusic.ui.components.OneUiSwitch
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.OneUiTextField
import com.noah060315.oneuimusic.ui.components.SamsungSmartViewHelper
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberAdaptivePalette
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.OneUiTokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

object NowPlayingMetrics {
    val ArtworkSize = 316.dp
    val ArtworkCorner = 28.dp
    val ArtworkShape = RoundedCornerShape(ArtworkCorner)
    val PagerContentPadding = PaddingValues(0.dp)
    val PagerPageSpacing = 0.dp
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
    onToggleAutoplay: (Boolean) -> Unit = {},
    onUpdateAudioEffects: (AudioEffectsConfig) -> Unit = {},
    onRequestSignIn: () -> Unit = {},
    onStatusFeedback: (String) -> Unit = {},
    onAddToPlaylist: (String, Track) -> Unit = { _, _ -> },
    onCreatePlaylistWithTrack: (String, Track) -> Unit = { _, _ -> },
    onSelectQueueTrack: (Track) -> Unit,
    onSelectQueueIndex: (Int) -> Unit = {},
    onArtistLineClick: (List<ArtistUiModel>) -> Unit = {},
    onTrackLongPress: (Track) -> Unit = {},
    onPlayStreamOnce: () -> Unit = {},
    onAlwaysStreamCurrent: () -> Unit = {},
    onPinLocalTrack: (LocalTrackEntity) -> Unit = {},
    onClearLocalOverride: () -> Unit = {},
    onLoadLocalTracks: suspend () -> List<LocalTrackEntity> = { emptyList() },
    modifier: Modifier = Modifier,
    showBackdrop: Boolean = true,
    showArtwork: Boolean = true,
    contentAlpha: Float = 1f,
    onArtworkSlotPositioned: ((LayoutCoordinates) -> Unit)? = null,
    onOverlayArtworkHiddenChanged: ((Boolean) -> Unit)? = null,
    openToQueue: Boolean = false,
    onOpenToQueueConsumed: (() -> Unit)? = null,
    onDragStart: (() -> Unit)? = null,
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
    var showSourceOverrideDialog by remember { mutableStateOf(false) }
    var showLocalFilePicker by remember { mutableStateOf(false) }
    var localTrackOptions by remember { mutableStateOf<List<LocalTrackEntity>>(emptyList()) }
    var newPlaylistName by remember { mutableStateOf("") }
    var isQueueAtTop by remember { mutableStateOf(true) }

    val activeTrack = playerState.currentTrack ?: return
    val coroutineScope = rememberCoroutineScope()

    // Inner BackHandler nested inside MainScreen's outer sheet BackHandler so Back from Lyrics/Queue
    // always returns to Cover Art instead of minimizing the player sheet.
    BackHandler(enabled = selectedTab != NowPlayingTab.PLAYER) {
        selectedTab = NowPlayingTab.PLAYER
    }

    LaunchedEffect(openToQueue) {
        if (openToQueue) {
            selectedTab = NowPlayingTab.QUEUE
            onOpenToQueueConsumed?.invoke()
        }
    }

    LaunchedEffect(selectedTab) {
        onOverlayArtworkHiddenChanged?.invoke(selectedTab != NowPlayingTab.PLAYER)
    }

    if (showSourceOverrideDialog) {
        val sourceState = playerState.playbackSourceState
        OneUiDialog(
            onDismissRequest = { showSourceOverrideDialog = false },
            title = "Audio source (${sourceState.badgeLabel})",
            confirmText = "Close",
            onConfirm = { showSourceOverrideDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OverrideOptionRow("Play Stream Once") {
                    showSourceOverrideDialog = false
                    onPlayStreamOnce()
                }
                OneUiInsetDivider(startInset = 4.dp, endInset = 4.dp)
                OverrideOptionRow("Always Stream This Track") {
                    showSourceOverrideDialog = false
                    onAlwaysStreamCurrent()
                }
                OneUiInsetDivider(startInset = 4.dp, endInset = 4.dp)
                OverrideOptionRow("Pick Local File Manually") {
                    showSourceOverrideDialog = false
                    showLocalFilePicker = true
                    coroutineScope.launch {
                        localTrackOptions = onLoadLocalTracks()
                    }
                }
                if (sourceState.isPinned) {
                    OneUiInsetDivider(startInset = 4.dp, endInset = 4.dp)
                    OverrideOptionRow("Reset Manual Override") {
                        showSourceOverrideDialog = false
                        onClearLocalOverride()
                    }
                }
            }
        }
    }

    if (showLocalFilePicker) {
        OneUiDialog(
            onDismissRequest = { showLocalFilePicker = false },
            title = "Pick local audio file",
            confirmText = "Close",
            onConfirm = { showLocalFilePicker = false },
        ) {
            if (localTrackOptions.isEmpty()) {
                OneUiText(
                    text = "No indexed local files found. Run a rescan in Settings → Local playback.",
                    color = colors.onSurfaceLow,
                    fontSize = 13.5.sp,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(
                        items = localTrackOptions,
                        key = { idx, item -> "${idx}_${item.mediaStoreId}" },
                    ) { idx, local ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilListScale,
                                    shape = OneUiShapes.MiniThumb,
                                    onClick = {
                                        showLocalFilePicker = false
                                        onPinLocalTrack(local)
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            OneUiText(
                                text = local.rawTitle,
                                color = colors.onSurfaceHighest,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = "${local.rawArtist} • ${local.codecLabel}",
                                color = colors.onSurfaceLow,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (idx < localTrackOptions.lastIndex) {
                            OneUiInsetDivider(startInset = 8.dp, endInset = 8.dp)
                        }
                    }
                }
            }
        }
    }

    if (showAudioInfoDialog) {
        val streamInfo = playerState.audioStreamInfo
        val route = playerState.audioRoute
        val sampleRateLabel = streamInfo.sampleRateHz?.let { hz ->
            String.format(java.util.Locale.US, "%.1f kHz", hz / 1000.0)
        }
        val channelLabel = when (val ch = streamInfo.channelCount) {
            null -> null
            1 -> "Mono (1 ch)"
            2 -> "Stereo (2 ch)"
            6 -> "5.1 (6 ch)"
            8 -> "7.1 (8 ch)"
            else -> "$ch channels"
        }
        val sizeLabel = streamInfo.contentLengthBytes?.let { bytes ->
            String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
        val loudnessLabel = streamInfo.loudnessDb?.let { db ->
            String.format(java.util.Locale.US, "%.1f dB", db)
        }

        OneUiDialog(
            onDismissRequest = { showAudioInfoDialog = false },
            title = "Song info",
            confirmText = "Done",
            onConfirm = { showAudioInfoDialog = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Clean plain-text source/format header (zero legacy branding/debug strings)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OneUiTokens.ActivePlayingBlue.copy(alpha = 0.16f), OneUiShapes.MiniThumb)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    OneUiText(
                        text = playerState.playbackSourceState.badgeLabel,
                        color = OneUiTokens.ActivePlayingBlue,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                SongInfoSectionHeader("Track metadata")
                SongInfoRow("Title", activeTrack.title)
                SongInfoRow("Artist", activeTrack.artist)
                activeTrack.album?.takeIf { it.isNotBlank() }?.let { SongInfoRow("Album", it) }
                if (playerState.durationMs > 0L) {
                    SongInfoRow("Duration", formatDurationMillis(playerState.durationMs))
                } else {
                    activeTrack.durationSeconds?.takeIf { it > 0 }?.let {
                        SongInfoRow("Duration", formatDurationSeconds(it))
                    }
                }
                SongInfoRow(
                    "Source",
                    if (playerState.playbackSourceState.isLocal) "On this device" else "YouTube Music",
                )

                SongInfoSectionHeader("Format")
                streamInfo.container?.let { SongInfoRow("Container", it) }
                streamInfo.codec?.let { SongInfoRow("Codec", it) }
                streamInfo.bitrateKbps?.let { SongInfoRow("Bitrate", "$it kbps") }
                sampleRateLabel?.let { SongInfoRow("Sample rate", it) }
                channelLabel?.let { SongInfoRow("Channels", it) }
                streamInfo.protocol?.let { SongInfoRow("Protocol", it) }
                loudnessLabel?.let { SongInfoRow("Loudness", it) }
                sizeLabel?.let { SongInfoRow("Size", it) }
                streamInfo.itag?.let { SongInfoRow("Stream itag", "$it") }
                streamInfo.mimeType?.let { SongInfoRow("MIME type", it) }
                streamInfo.clientName?.let { SongInfoRow("Client", it) }

                SongInfoSectionHeader("Output")
                SongInfoRow("Device", route.deviceLabel)
                // Final required row at the very end of Song Info
                SongInfoRow("Direct multi-channel audio", playerState.directMultichannelStatus.displayText)
            }
        }
    }

    if (showPlaylistPicker) {
        val currentTrack = activeTrack
        val selectablePlaylists = playlists.filter {
            val pid = it.playlistId ?: it.browseId?.removePrefix("VL")
            !pid.isNullOrBlank() && pid != "LM"
        }
        OneUiDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = "Add to playlist",
            confirmText = "Close",
            onConfirm = { showPlaylistPicker = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OneUiTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = "New playlist",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .oneUiDirectionalPress(
                                scaleDown = 0.94f,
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
                            .background(OneUiTokens.ActivePlayingBlue, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        OneUiIcon(
                            resId = R.drawable.ic_oui_add,
                            contentDescription = "Create playlist and add song",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                if (selectablePlaylists.isEmpty()) {
                    OneUiText(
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
                                    tier = ArtworkTier.SMALL,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    OneUiText(
                                        text = item.title,
                                        color = colors.onSurfaceHighest,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    OneUiText(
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
        }
    }

    // Animate state-driven AdaptivePalette (extracted in MusicPlayerController) so track changes never flash black.
    val paletteSpec = tween<Color>(durationMillis = 450, easing = OneUiMotion.StandardEasing)
    val animatedPrimaryDeep by animateColorAsState(
        targetValue = playerState.adaptivePalette.primaryDeep,
        animationSpec = paletteSpec,
        label = "npPrimaryDeep",
    )
    val animatedSecondaryDeep by animateColorAsState(
        targetValue = playerState.adaptivePalette.secondaryDeep,
        animationSpec = paletteSpec,
        label = "npSecondaryDeep",
    )
    val driftTransition = rememberInfiniteTransition(label = "npAmbientDrift")
    val driftPhase by driftTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Reverse,
        ),
        label = "driftPhase",
    )

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 24.dp.toPx() }
    val allowSheetDrag = selectedTab != NowPlayingTab.QUEUE || isQueueAtTop

    val dragModifier = if (allowSheetDrag && (onDragStart != null || onDragDeltaY != null || onDragEnd != null)) {
        Modifier.pointerInput(allowSheetDrag, dismissThresholdPx) {
            val velocityTracker = VelocityTracker()
            var totalDx = 0f
            var totalDy = 0f
            var verticalCommitted = false
            detectVerticalDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                    totalDx = 0f
                    totalDy = 0f
                    verticalCommitted = false
                },
                onVerticalDrag = { change, dragAmount ->
                    totalDy += dragAmount
                    totalDx += abs(change.position.x - change.previousPosition.x)
                    if (!verticalCommitted) {
                        if (totalDy > dismissThresholdPx && abs(totalDy) > abs(totalDx) * 1.5f) {
                            verticalCommitted = true
                            onDragStart?.invoke()
                        }
                    }
                    if (verticalCommitted) {
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        onDragDeltaY?.invoke(dragAmount)
                    }
                },
                onDragEnd = {
                    if (verticalCommitted) {
                        val vy = velocityTracker.calculateVelocity().y
                        onDragEnd?.invoke(vy)
                    }
                    verticalCommitted = false
                },
                onDragCancel = {
                    if (verticalCommitted) {
                        onDragEnd?.invoke(0f)
                    }
                    verticalCommitted = false
                },
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (showBackdrop) Modifier.background(Color.Black) else Modifier),
    ) {
        if (showBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to animatedPrimaryDeep,
                            0.55f to animatedSecondaryDeep,
                            1f to Color.Black,
                        ),
                    )
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                animatedPrimaryDeep.copy(alpha = 0.55f),
                                Color.Transparent,
                            ),
                            center = Offset(x = 240f + driftPhase * 320f, y = 420f + driftPhase * 180f),
                            radius = 950f,
                        ),
                    ),
            )
        }

        val context = LocalContext.current

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Minimal One UI top bar: collapse/back left + Smart View & More right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = contentAlpha }
                    .then(dragModifier)
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val collapseLabel = if (selectedTab != NowPlayingTab.PLAYER) "Back to player" else "Collapse player"
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 44.dp)
                        .testTag("now_playing_collapse")
                        .semantics { contentDescription = collapseLabel }
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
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
                    OneUiIcon(
                        resId = if (selectedTab != NowPlayingTab.PLAYER) {
                            R.drawable.ic_oui_back
                        } else {
                            R.drawable.ic_oui_arrow_down
                        },
                        contentDescription = collapseLabel,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selectedTab != NowPlayingTab.PLAYER) {
                        OneUiText(
                            text = selectedTab.label,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 44.dp)
                        .testTag("now_playing_smart_view_button")
                        .semantics { contentDescription = "Smart View" }
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
                            shape = CircleShape,
                            onClick = {
                                if (!SamsungSmartViewHelper.openSmartView(context)) {
                                    onStatusFeedback("Smart View not available on this device")
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_smart_view,
                        contentDescription = "Smart View",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 44.dp)
                        .testTag("now_playing_eq_button")
                        .semantics { contentDescription = "Equalizer" }
                        .oneUiDirectionalPress(
                            scaleDown = 0.94f,
                            shape = CircleShape,
                            onClick = {
                                val eqIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                    putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                    putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                                }
                                val resolved = eqIntent.resolveActivity(context.packageManager)
                                if (resolved != null) {
                                    runCatching { context.startActivity(eqIntent) }
                                        .onFailure { onStatusFeedback("System equalizer unavailable") }
                                } else {
                                    onStatusFeedback("System equalizer unavailable")
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_equalizer_2,
                        contentDescription = "Equalizer",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 44.dp)
                            .testTag("now_playing_more_button")
                            .semantics { contentDescription = "More options" }
                            .oneUiDirectionalPress(
                                scaleDown = 0.94f,
                                shape = CircleShape,
                                onClick = { showOverflowMenu = true },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        OneUiIcon(
                            resId = R.drawable.ic_oui_more,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    OneUiPopupMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        val artists = activeTrack.resolvedArtists()
                        if (artists.isNotEmpty()) {
                            OneUiPopupMenuItem(
                                text = if (artists.size > 1) "Go to artist..." else "Go to artist",
                                iconRes = R.drawable.ic_oui_contact_outline,
                                onClick = {
                                    showOverflowMenu = false
                                    onArtistLineClick(artists)
                                },
                            )
                        }
                        OneUiPopupMenuItem(
                            text = "Full lyrics",
                            iconRes = R.drawable.ic_oui_live_caption,
                            onClick = {
                                showOverflowMenu = false
                                selectedTab = NowPlayingTab.LYRICS
                            },
                        )
                        OneUiPopupMenuItem(
                            text = "Up Next queue",
                            iconRes = R.drawable.ic_oui_list_audio,
                            onClick = {
                                showOverflowMenu = false
                                selectedTab = NowPlayingTab.QUEUE
                            },
                        )
                        OneUiPopupMenuItem(
                            text = "Add to playlist",
                            iconRes = R.drawable.ic_oui_list_add,
                            onClick = {
                                showOverflowMenu = false
                                if (isSignedIn) {
                                    showPlaylistPicker = true
                                } else {
                                    onRequestSignIn()
                                }
                            },
                        )
                        if (isSignedIn) {
                            OneUiPopupMenuItem(
                                text = if (isDisliked) "Remove dislike" else "Dislike song",
                                iconRes = R.drawable.ic_oui_dislike,
                                onClick = {
                                    showOverflowMenu = false
                                    onToggleDislike()
                                },
                            )
                        }
                        OneUiPopupMenuItem(
                            text = "Song info",
                            iconRes = R.drawable.ic_oui_info_outline,
                            onClick = {
                                showOverflowMenu = false
                                showAudioInfoDialog = true
                            },
                        )
                    }
                }
            }

            // Mutually exclusive AnimatedContent switching between Player / Lyrics / Queue
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val enteringSubPage = targetState != NowPlayingTab.PLAYER
                    if (enteringSubPage) {
                        (slideInVertically(
                            animationSpec = tween(260, easing = OneUiMotion.StandardEasing),
                        ) { it / 12 } + fadeIn(tween(240, easing = OneUiMotion.StandardEasing))) togetherWith
                            fadeOut(tween(180, easing = OneUiMotion.StandardEasing))
                    } else {
                        fadeIn(tween(260, easing = OneUiMotion.StandardEasing)) togetherWith
                            fadeOut(tween(180, easing = OneUiMotion.StandardEasing))
                    }
                },
                label = "nowPlayingTab",
                modifier = Modifier.weight(1f),
            ) { tab ->
                when (tab) {
                    NowPlayingTab.PLAYER -> PlayerControlPane(
                        playerState = playerState,
                        isLiked = isLiked,
                        isSignedIn = isSignedIn,
                        showArtwork = showArtwork,
                        contentAlpha = contentAlpha,
                        dragModifier = dragModifier,
                        onOpenFullLyrics = { selectedTab = NowPlayingTab.LYRICS },
                        onOpenQueue = { selectedTab = NowPlayingTab.QUEUE },
                        onOpenSourceOverride = { showSourceOverrideDialog = true },
                        onArtistLineClick = onArtistLineClick,
                        onArtworkSlotPositioned = onArtworkSlotPositioned,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSelectQueueIndex = onSelectQueueIndex,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onToggleLike = onToggleLike,
                        onOpenPlaylistPicker = {
                            if (isSignedIn) showPlaylistPicker = true else onRequestSignIn()
                        },
                    )
                    NowPlayingTab.LYRICS -> LyricsPane(
                        playerState = playerState,
                        onSeekTo = onSeekTo,
                        modifier = Modifier.graphicsLayer { alpha = contentAlpha },
                    )
                    NowPlayingTab.QUEUE -> QueuePane(
                        playerState = playerState,
                        onToggleAutoplay = onToggleAutoplay,
                        onSelectQueueTrack = onSelectQueueTrack,
                        onTrackLongPress = onTrackLongPress,
                        onAtTopChanged = { isQueueAtTop = it },
                        modifier = Modifier.graphicsLayer { alpha = contentAlpha },
                    )
                }
            }
        }
    }
}

@Composable
private fun OverrideOptionRow(
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = OneUiShapes.MiniThumb,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiText(
            text = label,
            color = OneUiTheme.colors.onSurfaceHighest,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun PlayerControlPane(
    playerState: PlayerUiState,
    isLiked: Boolean,
    isSignedIn: Boolean,
    showArtwork: Boolean,
    contentAlpha: Float,
    dragModifier: Modifier,
    onOpenFullLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSourceOverride: () -> Unit,
    onArtistLineClick: (List<ArtistUiModel>) -> Unit,
    onArtworkSlotPositioned: ((LayoutCoordinates) -> Unit)?,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
) {
    val currentTrack = playerState.currentTrack ?: return
    val colors = OneUiTheme.colors
    val queue = remember(playerState.queue, currentTrack) {
        playerState.queue.ifEmpty { listOf(currentTrack) }
    }
    val safeIndex = playerState.currentIndex.coerceIn(0, queue.lastIndex)

    val pagerState = rememberPagerState(
        initialPage = safeIndex,
        pageCount = { queue.size },
    )

    val latestSafeIndex by rememberUpdatedState(safeIndex)
    val latestQueueSize by rememberUpdatedState(queue.size)
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // Keep pager synced when track changes via Next/Prev buttons or auto-advance
    LaunchedEffect(safeIndex, queue.size) {
        if (pagerState.currentPage != safeIndex && !pagerState.isScrollInProgress) {
            isProgrammaticScroll = true
            try {
                pagerState.animateScrollToPage(
                    page = safeIndex,
                    animationSpec = tween(durationMillis = 300, easing = OneUiMotion.StandardEasing),
                )
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Trigger queue skip when user finishes swiping cover art left/right
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (!isProgrammaticScroll && settled != latestSafeIndex && settled in 0 until latestQueueSize) {
                    onSelectQueueIndex(settled)
                }
            }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val artworkScale by animateFloatAsState(
        targetValue = if (playerState.isPlaying) 1f else NowPlayingMetrics.PausedArtworkScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "artworkScale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(0.28f))

        // Interactive 1:1 HorizontalPager bound directly to the active playback queue.
        // Zero peeking of adjacent covers: full-width pages with 24.dp inner margins.
        // Zero lyrics badge/pill and zero horizontal scrub-to-seek on cover art.
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(0.dp),
            pageSpacing = 0.dp,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = tween(durationMillis = 300, easing = OneUiMotion.StandardEasing),
            ),
            key = { page -> queue.getOrNull(page)?.id?.let { "${page}_$it" } ?: "page_$page" },
            modifier = Modifier
                .fillMaxWidth()
                .then(dragModifier),
        ) { page ->
            val pageTrack = queue.getOrNull(page) ?: currentTrack
            val isCurrentPage = page == safeIndex
            val thumbPlaceholderKey = remember(pageTrack.thumbnailUrl) {
                pageTrack.thumbnailUrl?.let { ArtworkUrlOptimizer.cacheKey(it, ArtworkTier.SMALL) }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(326.dp)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = NowPlayingMetrics.ArtworkSize)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .then(
                            if (isCurrentPage) {
                                Modifier.onGloballyPositioned { coords -> onArtworkSlotPositioned?.invoke(coords) }
                            } else {
                                Modifier
                            },
                        )
                        .alpha(if (isCurrentPage && !showArtwork) 0f else 1f)
                        .graphicsLayer {
                            val s = if (isCurrentPage) artworkScale else 0.94f
                            scaleX = s
                            scaleY = s
                        }
                        .oneUiDirectionalPress(
                            scaleDown = 0.97f,
                            maxTiltDegrees = 2.8f,
                            shape = NowPlayingMetrics.ArtworkShape,
                            onClick = onOpenFullLyrics,
                        )
                        .testTag(if (isCurrentPage) "now_playing_artwork" else "now_playing_artwork_$page"),
                ) {
                    ArtworkCard(
                        imageUrl = pageTrack.thumbnailUrl,
                        title = pageTrack.title,
                        shape = NowPlayingMetrics.ArtworkShape,
                        tier = ArtworkTier.LARGE,
                        placeholderMemoryCacheKey = thumbPlaceholderKey,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Anchored metadata with matching-speed right-to-left marquee (28.dp) on both title and artist
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer { alpha = contentAlpha }
                .then(dragModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OneUiText(
                text = currentTrack.title,
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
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
                        initialDelayMillis = 1500,
                        repeatDelayMillis = 1800,
                        velocity = 28.dp,
                    ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            // Single tap target on the scrolling artist line (never inline per-word spans while sliding)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(OneUiShapes.Pill)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onArtistLineClick(currentTrack.resolvedArtists()) },
                    )
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                OneUiText(
                    text = currentTrack.artist,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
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
                            initialDelayMillis = 1500,
                            repeatDelayMillis = 1800,
                            velocity = 28.dp,
                        ),
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.45f))

        // 3-icon action bar (Queue | Like | Add to playlist) with Like centered
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .graphicsLayer { alpha = contentAlpha },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_queue_button")
                    .semantics { contentDescription = "Up Next queue" }
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onOpenQueue,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_list_audio,
                    contentDescription = "Up Next queue",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_like_button")
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onToggleLike,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = if (isLiked) R.drawable.ic_oui_heart else R.drawable.ic_oui_heart_outline,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) colors.functionalRed else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_add_to_playlist")
                    .semantics {
                        contentDescription = if (isSignedIn) "Add to playlist" else "Sign in to add to playlist"
                    }
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onOpenPlaylistPicker,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_add,
                    contentDescription = if (isSignedIn) "Add to playlist" else "Sign in to add to playlist",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val displayedFraction = if (isDragging) dragFraction else playerState.progress.coerceIn(0f, 1f)
        OneUiSlider(
            value = displayedFraction,
            onValueChange = { fraction ->
                isDragging = true
                dragFraction = fraction.coerceIn(0f, 1f)
            },
            onValueChangeFinished = {
                val targetMs = (dragFraction * playerState.durationMs).toLong()
                isDragging = false
                onSeekTo(targetMs)
            },
            valueRange = 0f..1f,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            thumbColor = Color.White,
            trackHeight = 2.5.dp,
            thumbRadius = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 24.dp),
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha }
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayPos = if (isDragging) (dragFraction * playerState.durationMs).toLong() else playerState.positionMs
            OneUiText(
                text = formatDurationMillis(displayPos),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
            )
            OneUiText(
                text = formatDurationMillis(playerState.durationMs),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // 5 minimalist transport controls with One UI Blue active states
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .graphicsLayer { alpha = contentAlpha },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onToggleShuffle,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_shuffle,
                    contentDescription = if (playerState.shuffleEnabled) "Shuffle on" else "Shuffle off",
                    tint = if (playerState.shuffleEnabled) OneUiTokens.ActivePlayingBlue else Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(21.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onSkipPrevious,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_skip_previous,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .testTag("now_playing_play_pause")
                    .oneUiDirectionalPress(
                        scaleDown = 0.90f,
                        maxTiltDegrees = 0f,
                        shape = CircleShape,
                        onClick = onTogglePlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (playerState.isBuffering) {
                    OneUiLoadingIndicator(
                        monochrome = true,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    OneUiIcon(
                        resId = if (playerState.isPlaying) {
                            R.drawable.ic_oui_control_pause
                        } else {
                            R.drawable.ic_oui_control_play
                        },
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onSkipNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_skip_next,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .oneUiDirectionalPress(
                        scaleDown = 0.94f,
                        shape = CircleShape,
                        onClick = onCycleRepeat,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = if (playerState.repeatMode == RepeatMode.ONE) {
                        R.drawable.ic_oui_repeat_1
                    } else {
                        R.drawable.ic_oui_repeat
                    },
                    contentDescription = when (playerState.repeatMode) {
                        RepeatMode.OFF -> "Repeat off"
                        RepeatMode.ALL -> "Repeat all"
                        RepeatMode.ONE -> "Repeat one"
                    },
                    tint = if (playerState.repeatMode != RepeatMode.OFF) {
                        OneUiTokens.ActivePlayingBlue
                    } else {
                        Color.White.copy(alpha = 0.92f)
                    },
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))
        Spacer(modifier = Modifier.weight(0.14f))
    }
}

@Composable
private fun LyricsPane(
    playerState: PlayerUiState,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val lyrics = playerState.lyrics
    val drifted = playerState.isLyricsTimingDrifted

    when {
        lyrics.isLoading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                OneUiLoadingIndicator(
                    color = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        lyrics.syncedLines.isNotEmpty() && !drifted -> {
            val activeIndex = lyrics.syncedLines.indexOfLast { playerState.positionMs >= it.startMillis }
                .coerceAtLeast(0)
            val listState = rememberLazyListState()

            LaunchedEffect(activeIndex) {
                listState.animateScrollToItem((activeIndex - 3).coerceAtLeast(0))
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 72.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = modifier.fillMaxSize(),
            ) {
                itemsIndexed(lyrics.syncedLines) { idx, line ->
                    val active = idx == activeIndex
                    val dist = abs(idx - activeIndex)
                    val targetColor = if (active) {
                        Color.White
                    } else {
                        val alpha = when (dist) {
                            1 -> 0.78f
                            2 -> 0.56f
                            else -> 0.36f
                        }
                        Color.White.copy(alpha = alpha)
                    }
                    val animatedColor by animateColorAsState(
                        targetValue = targetColor,
                        animationSpec = tween(durationMillis = 220, easing = OneUiMotion.StandardEasing),
                        label = "lyricColor",
                    )
                    val animatedScale by animateFloatAsState(
                        targetValue = if (active) 1.03f else 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
                        label = "lyricScale",
                    )
                    OneUiText(
                        text = line.text,
                        color = animatedColor,
                        fontSize = if (active) 21.sp else 17.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        lineHeight = if (active) 28.sp else 24.sp,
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
        lyrics.syncedLines.isNotEmpty() && drifted || !lyrics.plainText.isNullOrBlank() -> {
            val staticText = lyrics.plainText?.takeIf { it.isNotBlank() }
                ?: lyrics.syncedLines.joinToString("\n") { it.text }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = modifier.fillMaxSize(),
            ) {
                if (drifted) {
                    item(key = "drift_notice") {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 18.dp)
                                .clip(OneUiShapes.Pill)
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            OneUiText(
                                text = "Local audio timing differs from stream lyrics",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                item(key = "plain_lyrics") {
                    OneUiText(
                        text = staticText,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 17.5.sp,
                        lineHeight = 28.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        else -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                OneUiText(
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
    onToggleAutoplay: (Boolean) -> Unit,
    onSelectQueueTrack: (Track) -> Unit,
    onTrackLongPress: (Track) -> Unit,
    onAtTopChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val listState = rememberLazyListState()
    val currentIndex = playerState.currentIndex

    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    LaunchedEffect(isAtTop) {
        onAtTopChanged(isAtTop)
    }

    // Fast Queue Auto-Scroll: jump to currentIndex - 6 if far away, then smooth animateScrollToItem
    LaunchedEffect(currentIndex, playerState.queue.size) {
        if (playerState.queue.isEmpty()) return@LaunchedEffect
        val targetItemIdx = (currentIndex + 1).coerceIn(0, playerState.queue.size)
        if (abs(listState.firstVisibleItemIndex - targetItemIdx) > 12) {
            listState.scrollToItem((targetItemIdx - 6).coerceAtLeast(0))
        }
        listState.animateScrollToItem(targetItemIdx)
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "queue_autoplay_card", contentType = "queue_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoplay(!playerState.autoplayEnabled) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OneUiText(
                            text = "Autoplay",
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OneUiText(
                            text = "Play similar songs from YouTube Music",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.5.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OneUiSwitch(
                        checked = playerState.autoplayEnabled,
                        onCheckedChange = onToggleAutoplay,
                    )
                }
                OneUiInsetDivider(startInset = 12.dp, endInset = 12.dp)
            }
        }

        if (playerState.queue.isEmpty()) {
            item(key = "queue_empty", contentType = "queue_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = "Your Up Next queue will populate automatically when you play a song.",
                        color = colors.onSurfaceLowest,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            itemsIndexed(
                items = playerState.queue,
                key = { idx, track -> "${idx}_${track.id}" },
                contentType = { _, _ -> "queue_track" },
            ) { idx, track ->
                val isCurrent = idx == currentIndex
                val isAutoplayTrack = track.id in playerState.autoplayTrackIds
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiDirectionalPress(
                                scaleDown = 0.98f,
                                maxTiltDegrees = 2f,
                                shape = RoundedCornerShape(14.dp),
                                onClick = { onSelectQueueTrack(track) },
                                onLongClick = { onTrackLongPress(track) },
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkCard(
                            imageUrl = track.thumbnailUrl,
                            title = track.title,
                            size = 46.dp,
                            shape = OneUiShapes.MiniThumb,
                            tier = ArtworkTier.SMALL,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = track.title,
                                color = if (isCurrent) OneUiTokens.ActivePlayingBlue else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = track.artist,
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isAutoplayTrack && !isCurrent) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(OneUiShapes.Pill)
                                    .background(OneUiTokens.ActivePlayingBlue.copy(alpha = 0.22f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                OneUiText(
                                    text = "Autoplay",
                                    color = OneUiTokens.ActivePlayingBlue,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (idx < playerState.queue.lastIndex) {
                        OneUiInsetDivider(startInset = 70.dp, endInset = 12.dp)
                    }
                }
            }

            if (playerState.isLoadingAutoplay) {
                item(key = "queue_autoplay_loading", contentType = "queue_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OneUiLoadingIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiText(
                            text = "Finding similar songs...",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongInfoSectionHeader(text: String) {
    OneUiText(
        text = text.uppercase(java.util.Locale.US),
        color = OneUiTokens.ActivePlayingBlue,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun SongInfoRow(
    label: String,
    value: String,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        OneUiText(
            text = label,
            color = colors.onSurfaceLowest,
            fontSize = 13.sp,
            modifier = Modifier.padding(end = 12.dp),
        )
        OneUiText(
            text = value,
            color = colors.onSurfaceHighest,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
