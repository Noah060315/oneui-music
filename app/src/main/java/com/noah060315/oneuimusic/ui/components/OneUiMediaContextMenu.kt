package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.PlaylistIdNormalizer
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.viewmodel.MediaContextTarget

/**
 * Universal bottom-anchored One UI context menu (`26dp`–`28dp` corner radius, `#80000000` scrim,
 * `ic_oui_*` icons, zero Material 3) invoked by long-pressing any song, album, or playlist.
 */
@Composable
fun OneUiMediaContextMenu(
    target: MediaContextTarget?,
    isLiked: Boolean,
    isDisliked: Boolean,
    isSavedInLibrary: Boolean,
    onDismiss: () -> Unit,
    onGoToAlbum: (String) -> Unit,
    onGoToArtist: (List<ArtistUiModel>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleLibrary: () -> Unit,
    onToggleLike: (Track) -> Unit,
    onToggleDislike: (Track) -> Unit,
) {
    val colors = OneUiTheme.colors
    val visible = target != null

    val asTrack: Track? = remember(target) {
        when (target) {
            is MediaContextTarget.TrackTarget -> target.track
            is MediaContextTarget.CardTarget -> {
                val item = target.item
                item.videoId?.let { vid ->
                    Track(
                        id = vid,
                        title = item.title,
                        artist = item.subtitle.substringBefore(" •").ifBlank { "YouTube Music" },
                        album = item.albumTitle,
                        albumId = item.albumId,
                        thumbnailUrl = item.thumbnailUrl,
                        musicVideoType = item.musicVideoType,
                        artists = item.resolvedArtists(),
                    )
                }
            }
            null -> null
        }
    }

    val isPlaylistCard = target is MediaContextTarget.CardTarget &&
        target.item.kind == MediaKind.PLAYLIST &&
        !PlaylistIdNormalizer.normalizeForBrowse(target.item.browseId, target.item.playlistId, target.item.title).isNullOrBlank()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180, easing = OneUiMotion.StandardEasing)),
        exit = fadeOut(tween(160, easing = OneUiMotion.StandardEasing)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x80000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(tween(240, easing = OneUiMotion.StandardEasing)) { it },
                exit = slideOutVertically(tween(200, easing = OneUiMotion.StandardEasing)) { it },
            ) {
                val current = target ?: return@AnimatedVisibility
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(colors.surfaceContainerHigh)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(vertical = 16.dp),
                ) {
                    // Header thumbnail + metadata
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkCard(
                            imageUrl = current.thumbnailUrl,
                            title = current.title,
                            size = 48.dp,
                            shape = OneUiShapes.RowThumb,
                            tier = ArtworkTier.SMALL,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = current.title,
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = current.subtitle,
                                color = colors.onSurfaceLow,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OneUiInsetDivider(startInset = 20.dp, endInset = 20.dp)
                    Spacer(modifier = Modifier.height(4.dp))

                    if (!current.albumId.isNullOrBlank()) {
                        ContextMenuActionRow(
                            iconRes = R.drawable.ic_oui_audio_2_outline,
                            label = "Go to album",
                            onClick = {
                                onDismiss()
                                onGoToAlbum(current.albumId!!)
                            },
                        )
                    }

                    if (current.artists.isNotEmpty()) {
                        ContextMenuActionRow(
                            iconRes = R.drawable.ic_oui_contact_outline,
                            label = if (current.artists.size > 1) "Go to artist..." else "Go to artist",
                            onClick = {
                                onDismiss()
                                onGoToArtist(current.artists)
                            },
                        )
                    }

                    if (asTrack != null) {
                        ContextMenuActionRow(
                            iconRes = R.drawable.ic_oui_list_audio,
                            label = "Play next",
                            onClick = {
                                onDismiss()
                                onPlayNext(asTrack)
                            },
                        )
                        ContextMenuActionRow(
                            iconRes = R.drawable.ic_oui_list_add,
                            label = "Add to queue",
                            onClick = {
                                onDismiss()
                                onAddToQueue(asTrack)
                            },
                        )
                        ContextMenuActionRow(
                            iconRes = R.drawable.ic_oui_add,
                            label = "Add to playlist",
                            onClick = {
                                onDismiss()
                                onAddToPlaylist(asTrack)
                            },
                        )
                        ContextMenuActionRow(
                            iconRes = if (isLiked) R.drawable.ic_oui_heart else R.drawable.ic_oui_heart_outline,
                            label = if (isLiked) "Remove from library / Unlike" else "Add to library / Like",
                            onClick = {
                                onDismiss()
                                onToggleLike(asTrack)
                            },
                        )
                        ContextMenuActionRow(
                            iconRes = R.drawable.ic_oui_dislike,
                            label = if (isDisliked) "Remove dislike" else "Dislike",
                            onClick = {
                                onDismiss()
                                onToggleDislike(asTrack)
                            },
                        )
                    } else if (isPlaylistCard) {
                        ContextMenuActionRow(
                            iconRes = if (isSavedInLibrary) R.drawable.ic_oui_bookmark else R.drawable.ic_oui_bookmark_outline,
                            label = if (isSavedInLibrary) "Remove from library" else "Add to library",
                            onClick = {
                                onDismiss()
                                onToggleLibrary()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuActionRow(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = OneUiShapes.MiniThumb,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiIcon(
            resId = iconRes,
            contentDescription = null,
            tint = colors.onSurfaceHighest,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        OneUiText(
            text = label,
            color = colors.onSurfaceHighest,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
