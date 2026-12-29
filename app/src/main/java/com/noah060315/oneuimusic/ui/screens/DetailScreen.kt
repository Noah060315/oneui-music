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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.noah060315.oneuimusic.data.model.DetailPageData
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.data.model.formatDurationSeconds
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

@Composable
fun DetailScreen(
    detail: DetailPageData?,
    isLoading: Boolean,
    errorMessage: String?,
    currentPlayingTrackId: String?,
    isSignedIn: Boolean = false,
    isSavedPlaylist: Boolean = false,
    isSubscribedArtist: Boolean = false,
    onBackClick: () -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onShufflePlay: (List<Track>) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onToggleSavePlaylist: () -> Unit = {},
    onToggleSubscribeArtist: () -> Unit = {},
    onRenamePlaylist: (String) -> Unit = {},
    onDeletePlaylist: () -> Unit = {},
    onRemoveTrack: (Track) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(detail?.title) { mutableStateOf(detail?.title.orEmpty()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showRenameDialog && detail != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.surface,
            title = { Text("Rename playlist", color = colors.onSurfaceHighest) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Playlist name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.trim().isNotEmpty(),
                    onClick = {
                        onRenamePlaylist(renameText.trim())
                        showRenameDialog = false
                    },
                ) { Text("Save", color = colors.primaryHigh) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceLow)
                }
            },
        )
    }

    if (showDeleteConfirm && detail != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surface,
            title = { Text("Delete playlist?", color = colors.onSurfaceHighest) },
            text = {
                Text(
                    "Remove \"${detail.title}\" from your YouTube Music account?",
                    color = colors.onSurfaceLow,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePlaylist()
                    },
                ) { Text("Delete", color = colors.functionalRed) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colors.onSurfaceLow)
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // Top Navigation Bar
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
                Icon(
                    imageVector = Icons.Rounded.ArrowBackIosNew,
                    contentDescription = "Back",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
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
                    Icon(
                        imageVector = Icons.Rounded.Edit,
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
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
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
                    CircularProgressIndicator(color = colors.primary)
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
                    Text(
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

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = OneUiSpacing.ScreenHorizontal,
                        end = OneUiSpacing.ScreenHorizontal,
                        bottom = OneUiSpacing.BottomListClearance,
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
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = detail.title,
                                color = colors.onSurfaceHighest,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = detail.subtitle,
                                color = colors.onSurfaceLowest,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            detail.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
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
                                // Play All pill in One UI Primary Blue
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_play_all_button")
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = OneUiShapes.Pill,
                                            onClick = { onPlayAll(detail.tracks) },
                                        )
                                        .background(colors.primary, OneUiShapes.Pill),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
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
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = OneUiShapes.Pill,
                                            onClick = { onShufflePlay(detail.tracks) },
                                        )
                                        .background(colors.surfacePill, OneUiShapes.Pill),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = null,
                                        tint = colors.onSurfaceHighest,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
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
                                val icon = when {
                                    showSubscribeArtist && active -> Icons.Rounded.PersonRemove
                                    showSubscribeArtist -> Icons.Rounded.PersonAdd
                                    active -> Icons.Rounded.Bookmark
                                    else -> Icons.Rounded.BookmarkBorder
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
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (active) colors.primaryHigh else colors.onSurfaceHighest,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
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
                                idx == lastIdx -> RoundedCornerShape(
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
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilListScale,
                                            shape = rowShape,
                                            onClick = { onTrackClick(track, detail.tracks) },
                                        )
                                        .padding(
                                            start = 16.dp,
                                            end = if (detail.isUserEditablePlaylist) 4.dp else 16.dp,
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
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    } else {
                                        Text(
                                            text = "${idx + 1}",
                                            color = if (isCurrent) colors.primaryHigh else colors.muted,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.width(26.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            color = if (isCurrent) colors.primaryHigh else colors.onSurfaceHighest,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = track.artist,
                                            color = colors.onSurfaceLowest,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatDurationSeconds(track.durationSeconds),
                                        color = colors.muted,
                                        fontSize = 13.sp,
                                    )
                                    if (detail.isUserEditablePlaylist && !track.playlistSetVideoId.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .oneUiRecoilClickable(
                                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                                    shape = OneUiShapes.Pill,
                                                    onClick = { onRemoveTrack(track) },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.RemoveCircleOutline,
                                                contentDescription = "Remove ${track.title} from playlist",
                                                tint = colors.muted,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                                if (idx < lastIdx) {
                                    OneUiInsetDivider(startInset = if (showTrackArt) 76.dp else 42.dp)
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
                                Text(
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
