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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.DetailPageData
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.data.model.formatDurationSeconds
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ClickableArtistsText
import com.noah060315.oneuimusic.ui.components.OneUiDialog
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.OneUiTextField
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.OneUiTokens

@Composable
fun DetailScreen(
    detail: DetailPageData?,
    isLoading: Boolean,
    errorMessage: String?,
    currentPlayingTrackId: String?,
    isSignedIn: Boolean = false,
    isSavedPlaylist: Boolean = false,
    isSubscribedArtist: Boolean = false,
    hasMiniPlayer: Boolean = false,
    onBackClick: () -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onToggleSavePlaylist: () -> Unit = {},
    onToggleSubscribeArtist: () -> Unit = {},
    onRenamePlaylist: (String) -> Unit = {},
    onDeletePlaylist: () -> Unit = {},
    onRemoveTrack: (Track) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onTrackLongPress: (Track) -> Unit = {},
    onArtistClick: (ArtistUiModel) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(detail?.title) { mutableStateOf(detail?.title.orEmpty()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = false,
        hasMiniPlayer = hasMiniPlayer,
    )

    if (showRenameDialog && detail != null) {
        OneUiDialog(
            onDismissRequest = { showRenameDialog = false },
            title = "Rename playlist",
            confirmText = "Save",
            confirmEnabled = renameText.trim().isNotEmpty(),
            onConfirm = {
                onRenamePlaylist(renameText.trim())
                showRenameDialog = false
            },
            dismissText = "Cancel",
            onDismissAction = { showRenameDialog = false },
        ) {
            OneUiTextField(
                value = renameText,
                onValueChange = { renameText = it },
                placeholder = "Playlist name",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showDeleteConfirm && detail != null) {
        OneUiDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = "Delete playlist?",
            confirmText = "Delete",
            confirmColor = colors.functionalRed,
            onConfirm = {
                showDeleteConfirm = false
                onDeletePlaylist()
            },
            dismissText = "Cancel",
            onDismissAction = { showDeleteConfirm = false },
        ) {
            OneUiText(
                text = "Remove \"${detail.title}\" from your YouTube Music account?",
                color = colors.onSurfaceLow,
                fontSize = 14.5.sp,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // Top Navigation Bar (max 3 action icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("detail_back_button")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onBackClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_back,
                    contentDescription = "Back",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            OneUiText(
                text = detail?.kind?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "",
                color = colors.onSurfaceLow,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (detail != null && detail.kind == MediaKind.PLAYLIST && detail.isUserEditablePlaylist) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_rename_playlist_button")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = {
                                renameText = detail.title
                                showRenameDialog = true
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_edit_outline,
                        contentDescription = "Rename playlist",
                        tint = colors.onSurfaceHigh,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_delete_playlist_button")
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = { showDeleteConfirm = true },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_delete_outline,
                        contentDescription = "Delete playlist",
                        tint = colors.functionalRed,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiLoadingIndicator(
                        color = colors.primary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            errorMessage != null || detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = errorMessage ?: "Unable to load page",
                        color = colors.onSurfaceLowest,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                val showSavePlaylist = detail.kind == MediaKind.PLAYLIST &&
                    !detail.id.startsWith("section_") &&
                    detail.id !in setOf("LM", "local_liked", "history", "offline_local")
                val showSubscribeArtist = detail.kind == MediaKind.ARTIST
                val detailListState = rememberLazyListState()
                val shouldLoadMore by remember(detail.hasMore, detail.isLoadingMore, detail.tracks.size) {
                    derivedStateOf {
                        if (!detail.hasMore || detail.isLoadingMore) return@derivedStateOf false
                        val total = detailListState.layoutInfo.totalItemsCount
                        val lastVisible = detailListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        total > 0 && lastVisible >= total - 5
                    }
                }
                LaunchedEffect(shouldLoadMore) {
                    if (shouldLoadMore) {
                        onLoadMore()
                    }
                }

                LazyColumn(
                    state = detailListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = OneUiSpacing.ScreenHorizontal,
                        end = OneUiSpacing.ScreenHorizontal,
                        bottom = bottomPadding,
                    ),
                ) {
                    item(key = "hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ArtworkCard(
                                imageUrl = detail.thumbnailUrl,
                                title = detail.title,
                                size = 196.dp,
                                shape = if (detail.kind == MediaKind.ARTIST) OneUiShapes.Pill else OneUiShapes.SectionCard,
                                labelSize = 18.sp,
                                tier = ArtworkTier.LARGE,
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            OneUiText(
                                text = detail.title,
                                color = colors.onSurfaceHighest,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (detail.kind == MediaKind.ALBUM && detail.artists.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                ClickableArtistsText(
                                    artists = detail.artists,
                                    onArtistClick = onArtistClick,
                                    fallbackText = detail.subtitle,
                                    color = colors.primaryHigh,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OneUiText(
                                text = detail.subtitle,
                                color = colors.onSurfaceLowest,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            detail.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                Spacer(modifier = Modifier.height(8.dp))
                                OneUiText(
                                    text = desc,
                                    color = colors.muted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Play All pill in One UI Active Playing Blue
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_play_all_button")
                                        .oneUiDirectionalPress(
                                            scaleDown = 0.96f,
                                            shape = OneUiShapes.Pill,
                                            onClick = { onPlayAll(detail.tracks) },
                                        )
                                        .background(OneUiTokens.ActivePlayingBlue, OneUiShapes.Pill),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OneUiIcon(
                                        resId = R.drawable.ic_oui_control_play,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    OneUiText(
                                        text = "Play",
                                        color = Color.White,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                // Shuffle pill in One UI SurfacePill
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_shuffle_button")
                                        .oneUiDirectionalPress(
                                            scaleDown = 0.96f,
                                            shape = OneUiShapes.Pill,
                                            onClick = { onShufflePlay(detail.tracks) },
                                        )
                                        .background(colors.surfacePill, OneUiShapes.Pill),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OneUiIcon(
                                        resId = R.drawable.ic_oui_shuffle,
                                        contentDescription = null,
                                        tint = colors.onSurfaceHighest,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    OneUiText(
                                        text = "Shuffle",
                                        color = colors.onSurfaceHighest,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            if (showSavePlaylist || showSubscribeArtist) {
                                Spacer(modifier = Modifier.height(10.dp))
                                val active = if (showSubscribeArtist) isSubscribedArtist else isSavedPlaylist
                                val label = when {
                                    showSubscribeArtist && active -> "Subscribed"
                                    showSubscribeArtist && isSignedIn -> "Subscribe"
                                    showSubscribeArtist -> "Sign in to subscribe"
                                    active -> "Saved in library"
                                    isSignedIn -> "Save to library"
                                    else -> "Sign in to save"
                                }
                                val iconRes = when {
                                    showSubscribeArtist && active -> R.drawable.ic_oui_selected
                                    showSubscribeArtist -> R.drawable.ic_oui_add
                                    active -> R.drawable.ic_oui_bookmark
                                    else -> R.drawable.ic_oui_bookmark_outline
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("detail_account_action_button")
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = OneUiShapes.Pill,
                                            onClick = {
                                                if (showSubscribeArtist) onToggleSubscribeArtist() else onToggleSavePlaylist()
                                            },
                                        )
                                        .background(
                                            if (active) colors.primary.copy(alpha = 0.16f) else colors.surfacePill,
                                            OneUiShapes.Pill,
                                        ),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OneUiIcon(
                                        resId = iconRes,
                                        contentDescription = null,
                                        tint = if (active) colors.primaryHigh else colors.onSurfaceHighest,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OneUiText(
                                        text = label,
                                        color = if (active) colors.primaryHigh else colors.onSurfaceHighest,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    if (detail.tracks.isNotEmpty()) {
                        val showTrackArt = detail.kind != MediaKind.ALBUM
                        val lastIdx = detail.tracks.lastIndex
                        itemsIndexed(
                            items = detail.tracks,
                            key = { idx, track -> "${idx}_${track.id}" },
                        ) { idx, track ->
                            val isCurrent = track.id == currentPlayingTrackId
                            val rowShape = when {
                                detail.tracks.size == 1 -> OneUiShapes.SectionCard
                                idx == 0 -> RoundedCornerShape(
                                    topStart = OneUiShapes.SectionCardCorner,
                                    topEnd = OneUiShapes.SectionCardCorner,
                                )
                                idx == lastIdx && !detail.isLoadingMore -> RoundedCornerShape(
                                    bottomStart = OneUiShapes.SectionCardCorner,
                                    bottomEnd = OneUiShapes.SectionCardCorner,
                                )
                                else -> RoundedCornerShape(0.dp)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface, shape = rowShape),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .oneUiDirectionalPress(
                                            scaleDown = 0.98f,
                                            maxTiltDegrees = 2f,
                                            shape = rowShape,
                                            onClick = { onTrackClick(track, detail.tracks) },
                                            onLongClick = { onTrackLongPress(track) },
                                        )
                                        .padding(
                                            start = 16.dp,
                                            end = 4.dp,
                                            top = 10.dp,
                                            bottom = 10.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (showTrackArt) {
                                        ArtworkCard(
                                            imageUrl = track.thumbnailUrl,
                                            title = track.title,
                                            size = 48.dp,
                                            shape = OneUiShapes.MiniThumb,
                                            labelSize = 9.sp,
                                            tier = ArtworkTier.SMALL,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    } else {
                                        OneUiText(
                                            text = "${idx + 1}",
                                            color = if (isCurrent) colors.primaryHigh else colors.muted,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.width(26.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        OneUiText(
                                            text = track.title,
                                            color = if (isCurrent) colors.primaryHigh else colors.onSurfaceHighest,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val rowArtists = remember(track) { track.resolvedArtists() }
                                        if (rowArtists.isNotEmpty()) {
                                            ClickableArtistsText(
                                                artists = rowArtists,
                                                onArtistClick = onArtistClick,
                                                fallbackText = track.artist,
                                                color = colors.onSurfaceLowest,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                            )
                                        } else {
                                            OneUiText(
                                                text = track.artist,
                                                color = colors.onSurfaceLowest,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    OneUiText(
                                        text = formatDurationSeconds(track.durationSeconds),
                                        color = colors.muted,
                                        fontSize = 13.sp,
                                    )
                                    if (detail.isUserEditablePlaylist && !track.playlistSetVideoId.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .oneUiRecoilClickable(
                                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                                    shape = OneUiShapes.Pill,
                                                    onClick = { onRemoveTrack(track) },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            OneUiIcon(
                                                resId = R.drawable.ic_oui_remove_outline,
                                                contentDescription = "Remove ${track.title} from playlist",
                                                tint = colors.muted,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .oneUiRecoilClickable(
                                                scaleDown = OneUiMotion.RecoilButtonScale,
                                                shape = OneUiShapes.Pill,
                                                onClick = { onTrackLongPress(track) },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        OneUiIcon(
                                            resId = R.drawable.ic_oui_more,
                                            contentDescription = "More options for ${track.title}",
                                            tint = colors.muted,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                if (idx < lastIdx) {
                                    OneUiInsetDivider(startInset = if (showTrackArt) 76.dp else 42.dp)
                                }
                            }
                        }

                        if (detail.isLoadingMore) {
                            item(key = "detail_loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            colors.surface,
                                            shape = RoundedCornerShape(
                                                bottomStart = OneUiShapes.SectionCardCorner,
                                                bottomEnd = OneUiShapes.SectionCardCorner,
                                            ),
                                        )
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OneUiLoadingIndicator(
                                        color = colors.primary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "empty_tracks") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OneUiText(
                                    text = if (detail.id == "offline_local") {
                                        "No audio files found on this device."
                                    } else {
                                        "No tracks in this collection yet."
                                    },
                                    color = colors.onSurfaceLowest,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
