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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.HomeRowLayout
import com.noah060315.oneuimusic.data.MusicMapper
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ClickableArtistsText
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiLinearProgressBar
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiNoNetworkEmptyState
import com.noah060315.oneuimusic.ui.components.OneUiOfflineBanner
import com.noah060315.oneuimusic.ui.components.OneUiPillPlayButton
import com.noah060315.oneuimusic.ui.components.OneUiSectionHeader
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

@Composable
fun DiscoverScreen(
    feed: DiscoverFeedData,
    isLoading: Boolean,
    isOnline: Boolean = true,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    hasMiniPlayer: Boolean = false,
    onSearchClick: () -> Unit,
    onRetry: () -> Unit = {},
    onOpenOfflineLibrary: () -> Unit = {},
    onMoodClick: (MediaCardItem) -> Unit,
    onCardClick: (MediaCardItem) -> Unit,
    onPlayCard: (MediaCardItem, List<MediaCardItem>) -> Unit,
    onCardLongPress: (MediaCardItem) -> Unit = {},
    onArtistClick: (ArtistUiModel) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = true,
        hasMiniPlayer = hasMiniPlayer,
    )
    val moods = remember(feed.moodsAndGenres) {
        MusicMapper.deduplicateMoodTiles(feed.moodsAndGenres)
    }

    LaunchedEffect(feed) {
        val urls = buildList {
            feed.chartSections.forEach { section ->
                section.items.forEach { item ->
                    item.thumbnailUrl?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            moods.forEach { item ->
                item.thumbnailUrl?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        ArtworkCache.prefetch(context, urls)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // Pinned Discover Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = OneUiSpacing.ScreenHorizontal,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = 12.dp,
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OneUiText(
                    text = "Discover",
                    style = OneUiTheme.typography.headlineLarge,
                    color = colors.onSurfaceHighest,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onSearchClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_search,
                        contentDescription = "Search music",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (isLoading) {
                OneUiLinearProgressBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OneUiSpacing.ScreenHorizontal)
                        .height(2.dp)
                        .clip(OneUiShapes.Pill),
                    color = colors.primary,
                    trackColor = colors.surfacePill,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.background),
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
        ) {
            if (!isOnline && feed.hasContent) {
                item(key = "discover_offline_banner") {
                    OneUiOfflineBanner(onOpenOfflineLibrary = onOpenOfflineLibrary)
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            if (!feed.hasContent) {
                item(key = "discover_empty_or_loading") {
                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 84.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OneUiLoadingIndicator(
                                color = colors.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    } else {
                        OneUiNoNetworkEmptyState(
                            isOnline = isOnline,
                            onRetry = onRetry,
                            onOpenOfflineLibrary = onOpenOfflineLibrary,
                        )
                    }
                }
            }

            // Moods & Genres rounded pill grid
            if (moods.isNotEmpty()) {
                item(key = "moods_header") {
                    OneUiSectionHeader(title = "Moods & genres")
                    Spacer(modifier = Modifier.height(4.dp))
                }

                item(key = "moods_grid") {
                    val rows = moods.chunked(2)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OneUiSpacing.ScreenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { item ->
                                    MoodTileCard(
                                        item = item,
                                        onClick = { onMoodClick(item) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                }
            }

            // Live YouTube Music Charts
            feed.chartSections.forEachIndexed { idx, section ->
                item(key = "chart_${idx}_${section.title}") {
                    OneUiSectionHeader(title = section.title)
                    Spacer(modifier = Modifier.height(6.dp))

                    if (idx == 0) {
                        val columns = HomeRowLayout.compactGridColumns(section.items)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(
                                items = columns,
                                key = { colIdx, col -> "chart_col_${colIdx}_${col.firstOrNull()?.id.orEmpty()}" },
                            ) { colIdx, columnItems ->
                                OneUiGroupedCard(
                                    modifier = Modifier.width(292.dp),
                                ) {
                                    columnItems.forEachIndexed { rowIndex, trackItem ->
                                        val rank = colIdx * HomeRowLayout.MAX_VERTICAL_ITEMS + rowIndex + 1
                                        val isRowPlaying = isPlaying && trackItem.videoId != null && trackItem.videoId == currentPlayingTrackId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .oneUiDirectionalPress(
                                                    scaleDown = 0.98f,
                                                    maxTiltDegrees = 2f,
                                                    shape = RoundedCornerShape(0.dp),
                                                    onClick = { onCardClick(trackItem) },
                                                    onLongClick = { onCardLongPress(trackItem) },
                                                )
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            OneUiText(
                                                text = "$rank",
                                                color = if (rank <= 3) colors.primaryHigh else colors.onSurfaceLowest,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.width(26.dp),
                                            )
                                            ArtworkCard(
                                                imageUrl = trackItem.thumbnailUrl,
                                                title = trackItem.title,
                                                size = 48.dp,
                                                shape = OneUiShapes.MiniThumb,
                                                labelSize = 10.sp,
                                                tier = ArtworkTier.SMALL,
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                OneUiText(
                                                    text = trackItem.title,
                                                    color = colors.onSurfaceHighest,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val chartArtists = remember(trackItem) {
                                                    if (trackItem.kind == MediaKind.SONG || trackItem.kind == MediaKind.ALBUM) {
                                                        trackItem.resolvedArtists()
                                                    } else {
                                                        emptyList()
                                                    }
                                                }
                                                if (chartArtists.isNotEmpty()) {
                                                    ClickableArtistsText(
                                                        artists = chartArtists,
                                                        onArtistClick = onArtistClick,
                                                        fallbackText = trackItem.subtitle,
                                                        color = colors.onSurfaceLowest,
                                                        fontSize = 12.5.sp,
                                                        maxLines = 1,
                                                    )
                                                } else {
                                                    OneUiText(
                                                        text = trackItem.subtitle,
                                                        color = colors.onSurfaceLowest,
                                                        fontSize = 12.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OneUiPillPlayButton(
                                                isPlaying = isRowPlaying,
                                                width = 48.dp,
                                                height = 32.dp,
                                                onClick = { onPlayCard(trackItem, section.items) },
                                            )
                                        }
                                        if (rowIndex < columnItems.lastIndex) {
                                            OneUiInsetDivider(startInset = 100.dp)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val visibleItems = HomeRowLayout.horizontalRowItems(section.items)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(visibleItems, key = { cardIdx, card -> "${section.title}_${cardIdx}_${card.id}" }) { _, card ->
                                Column(
                                    modifier = Modifier
                                        .width(136.dp)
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
                                        size = 136.dp,
                                        shape = OneUiShapes.AlbumCard,
                                        tier = ArtworkTier.MEDIUM,
                                    )
                                    Spacer(modifier = Modifier.height(7.dp))
                                    OneUiText(
                                        text = card.title,
                                        color = colors.onSurfaceHighest,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val cardArtists = remember(card) {
                                        if (card.kind == MediaKind.SONG || card.kind == MediaKind.ALBUM) {
                                            card.resolvedArtists()
                                        } else {
                                            emptyList()
                                        }
                                    }
                                    if (cardArtists.isNotEmpty()) {
                                        ClickableArtistsText(
                                            artists = cardArtists,
                                            onArtistClick = onArtistClick,
                                            fallbackText = card.subtitle,
                                            color = colors.onSurfaceLowest,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                        )
                                    } else {
                                        OneUiText(
                                            text = card.subtitle,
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
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun MoodTileCard(
    item: MediaCardItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = item.accentStart?.let { Color(it) } ?: moodPaletteColor(item.title)
    val end = item.accentEnd?.let { Color(it) } ?: start.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .height(64.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilCardScale,
                shape = OneUiShapes.AlbumCard,
                onClick = onClick,
            )
            .background(
                Brush.linearGradient(listOf(start, end)),
                shape = OneUiShapes.AlbumCard,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        OneUiText(
            text = item.title,
            color = Color(0xFFFCFCFF),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun moodPaletteColor(title: String): Color {
    val palette = listOf(
        Color(0xFF3E4EB8),
        Color(0xFF6B3AA6),
        Color(0xFF1F7A70),
        Color(0xFFAD405E),
        Color(0xFF28609A),
        Color(0xFFB55D28),
    )
    return palette[(title.hashCode() and Int.MAX_VALUE) % palette.size]
}
