package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.ArtistPageData
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.data.model.formatDurationSeconds
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ClickableArtistsText
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiPillPlayButton
import com.noah060315.oneuimusic.ui.components.OneUiSectionHeader
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.OneUiTokens
import com.noah060315.oneuimusic.ui.viewmodel.ArtistUiState

/**
 * Full One UI Artist Page (`artist/{browseId}`) with edge-to-edge hero fading into `#000000`,
 * Play/Shuffle/Follow pills, Popular 1–5 focus block, Latest release card, and Discography carousels.
 */
@Composable
fun ArtistScreen(
    state: ArtistUiState,
    isSubscribed: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayShuffled: (List<Track>) -> Unit,
    onToggleSubscribe: (ArtistPageData) -> Unit,
    onCardClick: (MediaCardItem) -> Unit,
    onCardLongPress: (MediaCardItem) -> Unit,
    onTrackLongPress: (Track) -> Unit,
    onArtistClick: (ArtistUiModel) -> Unit,
    onSeeAllPopular: (ArtistPageData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val data = state.data

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            state.isLoading && data == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OneUiLoadingIndicator(modifier = Modifier.size(34.dp))
                }
            }
            state.errorMessage != null && data == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    OneUiText(
                        text = state.errorMessage,
                        color = colors.onSurfaceLow,
                        fontSize = 15.sp,
                    )
                }
            }
            data != null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                ) {
                    // Edge-to-edge hero banner fading smoothly to #000000
                    item(key = "artist_hero") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp),
                        ) {
                            ArtworkCard(
                                imageUrl = data.bannerUrl,
                                title = data.name,
                                shape = RoundedCornerShape(0.dp),
                                tier = ArtworkTier.LARGE,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Black.copy(alpha = 0.30f),
                                            0.45f to Color.Transparent,
                                            0.78f to Color.Black.copy(alpha = 0.72f),
                                            1f to Color.Black,
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = OneUiSpacing.ScreenHorizontal, vertical = 16.dp),
                            ) {
                                OneUiText(
                                    text = data.name,
                                    color = Color.White,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.6).sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!data.subscriberOrListenerText.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (data.isVerified) {
                                            OneUiIcon(
                                                resId = R.drawable.ic_oui_selected,
                                                contentDescription = "Verified",
                                                tint = OneUiTokens.ActivePlayingBlue,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                        }
                                        OneUiText(
                                            text = data.subscriberOrListenerText,
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                // Pill actions: Play | Shuffle | Follow
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val followBg by animateColorAsState(
                                        targetValue = if (isSubscribed) OneUiTokens.ActivePlayingBlue else Color.White.copy(alpha = 0.16f),
                                        animationSpec = tween(220, easing = OneUiMotion.StandardEasing),
                                        label = "artistFollowBg",
                                    )
                                    if (data.popularSongs.isNotEmpty()) {
                                        ArtistPillAction(
                                            label = "Play",
                                            iconRes = R.drawable.ic_oui_control_play,
                                            background = OneUiTokens.ActivePlayingBlue,
                                            contentColor = Color.White,
                                            onClick = { onPlayTrack(data.popularSongs.first(), data.popularSongs) },
                                        )
                                        ArtistPillAction(
                                            label = "Shuffle",
                                            iconRes = R.drawable.ic_oui_shuffle,
                                            background = Color.White.copy(alpha = 0.16f),
                                            contentColor = Color.White,
                                            onClick = { onPlayShuffled(data.popularSongs) },
                                        )
                                    }
                                    ArtistPillAction(
                                        label = if (isSubscribed) "Subscribed" else "Follow",
                                        iconRes = if (isSubscribed) R.drawable.ic_oui_selected else R.drawable.ic_oui_add,
                                        background = followBg,
                                        contentColor = Color.White,
                                        onClick = { onToggleSubscribe(data) },
                                    )
                                }
                            }
                        }
                    }

                    // 1. Popular Songs (1–5) Focus Block
                    if (data.popularSongs.isNotEmpty()) {
                        item(key = "artist_popular_header") {
                            Spacer(modifier = Modifier.height(8.dp))
                            OneUiSectionHeader(
                                title = "Popular",
                                onMoreClick = if (data.popularSongs.size > 5 || !data.popularMoreBrowseId.isNullOrBlank()) {
                                    { onSeeAllPopular(data) }
                                } else {
                                    null
                                },
                            )
                        }
                        item(key = "artist_popular_card") {
                            val topFive = data.popularSongs.take(5)
                            OneUiGroupedCard(
                                modifier = Modifier.padding(horizontal = OneUiSpacing.ScreenHorizontal),
                            ) {
                                topFive.forEachIndexed { idx, track ->
                                    val isCurrent = track.id == currentTrackId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .oneUiDirectionalPress(
                                                scaleDown = 0.98f,
                                                maxTiltDegrees = 2f,
                                                shape = OneUiShapes.MiniThumb,
                                                onClick = { onPlayTrack(track, data.popularSongs) },
                                                onLongClick = { onTrackLongPress(track) },
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OneUiText(
                                            text = "${idx + 1}",
                                            color = if (isCurrent) OneUiTokens.ActivePlayingBlue else colors.onSurfaceLow,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.width(22.dp),
                                        )
                                        ArtworkCard(
                                            imageUrl = track.thumbnailUrl,
                                            title = track.title,
                                            size = 46.dp,
                                            shape = OneUiShapes.RowThumb,
                                            tier = ArtworkTier.SMALL,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            OneUiText(
                                                text = track.title,
                                                color = if (isCurrent) OneUiTokens.ActivePlayingBlue else colors.onSurfaceHighest,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                ClickableArtistsText(
                                                    artists = track.resolvedArtists(),
                                                    onArtistClick = onArtistClick,
                                                    color = colors.onSurfaceLow,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    fallbackText = track.artist,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                track.durationSeconds?.let { sec ->
                                                    OneUiText(
                                                        text = " • ${formatDurationSeconds(sec)}",
                                                        color = colors.onSurfaceLow,
                                                        fontSize = 12.5.sp,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .oneUiRecoilClickable(
                                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                                    shape = CircleShape,
                                                    onClick = { onTrackLongPress(track) },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            OneUiIcon(
                                                resId = R.drawable.ic_oui_more,
                                                contentDescription = "More options",
                                                tint = colors.onSurfaceLow,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (idx < topFive.lastIndex) {
                                        OneUiInsetDivider(startInset = 94.dp, endInset = 14.dp)
                                    }
                                }
                            }
                        }
                    }

                    // 2. Latest Release Highlighted Card
                    data.latestRelease?.let { latest ->
                        item(key = "artist_latest_release") {
                            Spacer(modifier = Modifier.height(16.dp))
                            OneUiSectionHeader(title = "Latest release")
                            OneUiGroupedCard(
                                modifier = Modifier.padding(horizontal = OneUiSpacing.ScreenHorizontal),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .oneUiDirectionalPress(
                                            scaleDown = 0.97f,
                                            shape = OneUiShapes.SectionCard,
                                            onClick = { onCardClick(latest) },
                                            onLongClick = { onCardLongPress(latest) },
                                        )
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ArtworkCard(
                                        imageUrl = latest.thumbnailUrl,
                                        title = latest.title,
                                        size = 76.dp,
                                        shape = RoundedCornerShape(14.dp),
                                        tier = ArtworkTier.MEDIUM,
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OneUiText(
                                            text = latest.title,
                                            color = colors.onSurfaceHighest,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        OneUiText(
                                            text = latest.subtitle,
                                            color = colors.onSurfaceLow,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    OneUiPillPlayButton(
                                        isPlaying = isPlaying && latest.videoId != null && latest.videoId == currentTrackId,
                                        width = 50.dp,
                                        height = 36.dp,
                                        onClick = { onCardClick(latest) },
                                    )
                                }
                            }
                        }
                    }

                    // 3. Albums / Singles / Similar Artists carousels
                    itemsIndexed(
                        items = data.sections,
                        key = { idx, section -> "artist_section_${idx}_${section.title}" },
                    ) { _, section ->
                        Spacer(modifier = Modifier.height(16.dp))
                        OneUiSectionHeader(title = section.title)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(section.items, key = { idx, card -> "${idx}_${card.id}" }) { _, card ->
                                Column(
                                    modifier = Modifier
                                        .width(142.dp)
                                        .oneUiDirectionalPress(
                                            scaleDown = 0.96f,
                                            shape = OneUiShapes.AlbumCard,
                                            onClick = { onCardClick(card) },
                                            onLongClick = { onCardLongPress(card) },
                                        ),
                                ) {
                                    ArtworkCard(
                                        imageUrl = card.thumbnailUrl,
                                        title = card.title,
                                        size = 142.dp,
                                        shape = if (section.title.contains("artist", ignoreCase = true)) {
                                            CircleShape
                                        } else {
                                            OneUiShapes.AlbumCard
                                        },
                                        tier = ArtworkTier.MEDIUM,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OneUiText(
                                        text = card.title,
                                        color = colors.onSurfaceHighest,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    OneUiText(
                                        text = card.subtitle,
                                        color = colors.onSurfaceLow,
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

        // Top translucent bar: back arrow + search + overflow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onBack,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_back,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = CircleShape,
                        onClick = onSearch,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_search,
                    contentDescription = "Search",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ArtistPillAction(
    label: String,
    iconRes: Int,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(OneUiShapes.Pill)
            .oneUiDirectionalPress(
                scaleDown = 0.96f,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(background, OneUiShapes.Pill)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiIcon(
            resId = iconRes,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        OneUiText(
            text = label,
            color = contentColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
