package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.HomeRowKind
import com.noah060315.oneuimusic.data.HomeRowLayout
import com.noah060315.oneuimusic.data.HomeRowOrganizer
import com.noah060315.oneuimusic.data.SongVersionFilter
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.FeedSection
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.HomeShelfStyle
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ClickableArtistsText
import com.noah060315.oneuimusic.ui.components.HeroWaveBanner
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiLinearProgressBar
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiNoNetworkEmptyState
import com.noah060315.oneuimusic.ui.components.OneUiOfflineBanner
import com.noah060315.oneuimusic.ui.components.OneUiPillPlayButton
import com.noah060315.oneuimusic.ui.components.OneUiPullToRefreshLayout
import com.noah060315.oneuimusic.ui.components.OneUiSectionHeader
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberAdaptivePalette
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Samsung Music Home Screen combining One UI 8/9 design polish with full YouTube Music
 * algorithmic sections (Quick picks 4-row grid, Listen again, Mixed for you, Trending,
 * Forgotten favorites, Recommended albums, New releases, and infinite continuation loading).
 */
@Composable
fun HomeScreen(
    feed: HomeFeedData,
    selectedChipId: String,
    isRefreshing: Boolean,
    isOnline: Boolean = true,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    hasMiniPlayer: Boolean = false,
    songVersionsOnly: Boolean = false,
    homeRowOrderMode: HomeRowOrderMode = HomeRowOrderMode.AUTOMATIC,
    homeRowOrder: List<String> = emptyList(),
    hiddenHomeRows: Set<String> = emptySet(),
    onSearchClick: () -> Unit,
    onOpenRowOrder: () -> Unit = {},
    onOpenOfflineLibrary: () -> Unit = {},
    onBannerClick: (HeroBannerSlide) -> Unit,
    onChipClick: (MoodChip) -> Unit,
    onCardClick: (MediaCardItem) -> Unit,
    onPlayCard: (MediaCardItem, List<MediaCardItem>) -> Unit,
    onCardLongPress: (MediaCardItem) -> Unit = {},
    onArtistClick: (ArtistUiModel) -> Unit = {},
    onSectionMoreClick: (String, List<MediaCardItem>, String?, String?) -> Unit,
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = true,
        hasMiniPlayer = hasMiniPlayer,
    )

    LaunchedEffect(feed) {
        val urls = buildList {
            feed.banners.forEach { banner ->
                banner.thumbnailUrl?.let(::add)
                banner.tracks.forEach { it.thumbnailUrl?.let(::add) }
            }
            feed.quickPicks.forEach { it.thumbnailUrl?.let(::add) }
            feed.listenAgain.forEach { it.thumbnailUrl?.let(::add) }
            feed.mixedForYou.forEach { it.thumbnailUrl?.let(::add) }
            feed.extraSections.forEach { section ->
                section.items.forEach { it.thumbnailUrl?.let(::add) }
            }
        }
        ArtworkCache.prefetch(context, urls)
    }
    val orderedRows = remember(feed, homeRowOrderMode, homeRowOrder, songVersionsOnly, hiddenHomeRows) {
        HomeRowOrganizer.visibleRows(
            rows = HomeRowOrganizer.orderedRows(
                feed = feed,
                mode = homeRowOrderMode,
                manualOrder = homeRowOrder,
                songVersionsOnly = songVersionsOnly,
            ),
            hiddenKeys = hiddenHomeRows,
        )
    }
    val quickPicksFiltered = remember(feed.quickPicks, songVersionsOnly) {
        SongVersionFilter.filterCards(feed.quickPicks, songVersionsOnly, keepOriginalIfAllFiltered = true)
    }
    val listenAgainFiltered = remember(feed.listenAgain, songVersionsOnly) {
        SongVersionFilter.filterCards(feed.listenAgain, songVersionsOnly, keepOriginalIfAllFiltered = true)
    }
    val mixedFiltered = remember(feed.mixedForYou, songVersionsOnly) {
        SongVersionFilter.filterCards(feed.mixedForYou, songVersionsOnly, keepOriginalIfAllFiltered = true)
    }

    val shouldLoadMore by remember(feed.hasMore, feed.isLoadingMore, feed.extraSections.size) {
        derivedStateOf {
            if (!feed.hasMore || feed.isLoadingMore) return@derivedStateOf false
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // Pinned Header: Adaptive SAMSUNG MUSIC [UNLIMITED] logo + Search Icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding()
                .padding(
                    start = OneUiSpacing.ScreenHorizontal,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = 12.dp,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = R.drawable.samsung_music_unlimited_logo),
                contentDescription = "Samsung Music Unlimited",
                colorFilter = ColorFilter.tint(colors.onSurfaceHighest),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(22.dp)
                    .width(230.dp),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_search_button")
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

        OneUiPullToRefreshLayout(
            isRefreshing = isRefreshing && feed.isLive,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
                contentPadding = PaddingValues(top = 2.dp, bottom = bottomPadding),
            ) {
                if (!isOnline && feed.hasContent) {
                    item(key = "home_offline_banner") {
                        OneUiOfflineBanner(onOpenOfflineLibrary = onOpenOfflineLibrary)
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                if (!feed.hasContent) {
                    item(key = "home_empty_or_loading") {
                        if (isRefreshing) {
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
                                onRetry = onRefresh,
                                onOpenOfflineLibrary = onOpenOfflineLibrary,
                            )
                        }
                    }
                }

                // Hero Wave Banner Carousel (only shown when real banners exist)
                if (feed.banners.isNotEmpty()) {
                    item(key = "hero_banner") {
                        HeroWaveBanner(
                            banners = feed.banners,
                            currentPlayingTrackId = currentPlayingTrackId,
                            isPlaying = isPlaying,
                            onBannerClick = onBannerClick,
                            onPlayTrackCard = onPlayCard,
                            onLongPressCard = onCardLongPress,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }

                // Mood Filter Chips Row (only shown when real chips exist)
                if (feed.chips.isNotEmpty()) {
                    item(key = "mood_chips") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(feed.chips, key = { idx, chip -> "${idx}_${chip.id}" }) { _, chip ->
                                val isSelected = chip.id == selectedChipId
                                val bgColor by animateColorAsState(
                                    targetValue = if (isSelected) colors.surfacePill else Color.Transparent,
                                    animationSpec = tween(220, easing = OneUiMotion.AlphaEasing),
                                    label = "chipBg_${chip.id}",
                                )
                                val textColor by animateColorAsState(
                                    targetValue = if (isSelected) colors.onSurfaceHighest else colors.onSurfaceLowest,
                                    animationSpec = tween(220, easing = OneUiMotion.AlphaEasing),
                                    label = "chipText_${chip.id}",
                                )

                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = OneUiShapes.Pill,
                                            onClick = { onChipClick(chip) },
                                        )
                                        .padding(vertical = 4.dp)
                                        .background(bgColor, OneUiShapes.Pill)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OneUiText(
                                        text = chip.label,
                                        color = textColor,
                                        fontSize = 15.5.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (isRefreshing) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OneUiLinearProgressBar(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = OneUiSpacing.ScreenHorizontal)
                                    .height(2.dp)
                                    .clip(OneUiShapes.Pill),
                                color = colors.primary,
                                trackColor = colors.surfacePill,
                            )
                        } else {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                } else if (isRefreshing && feed.hasContent) {
                    item(key = "home_refresh_bar") {
                        OneUiLinearProgressBar(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OneUiSpacing.ScreenHorizontal)
                                .height(2.dp)
                                .clip(OneUiShapes.Pill),
                            color = colors.primary,
                            trackColor = colors.surfacePill,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                // Dynamic Home rows ordered either Automatically or Manually by the user
                if (feed.hasContent && orderedRows.isEmpty() && hiddenHomeRows.isNotEmpty()) {
                    item(key = "home_all_rows_hidden") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OneUiSpacing.ScreenHorizontal, vertical = 28.dp)
                                .clip(OneUiShapes.Dialog)
                                .background(colors.surfaceContainer)
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            OneUiText(
                                text = "All Home rows are hidden",
                                color = colors.onSurfaceHighest,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OneUiText(
                                text = "Turn rows back on from Home row layout.",
                                color = colors.onSurfaceLowest,
                                fontSize = 13.5.sp,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_manage_hidden_rows_button")
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilButtonScale,
                                        shape = OneUiShapes.Pill,
                                        onClick = onOpenRowOrder,
                                    )
                                    .background(colors.surfacePill, OneUiShapes.Pill)
                                    .padding(horizontal = 22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OneUiText(
                                    text = "Manage rows",
                                    color = colors.primaryHigh,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                orderedRows.forEachIndexed { index, row ->
                when (row.kind) {
                    HomeRowKind.QUICK_PICKS -> item(key = "row_${row.key}") {
                        if (index > 0) Spacer(modifier = Modifier.height(20.dp))
                        CompactTrackGridShelf(
                            title = row.title,
                            items = quickPicksFiltered,
                            currentPlayingTrackId = currentPlayingTrackId,
                            isPlaying = isPlaying,
                            onCardClick = onCardClick,
                            onPlayCard = onPlayCard,
                            onCardLongPress = onCardLongPress,
                            onArtistClick = onArtistClick,
                            onMoreClick = { onSectionMoreClick(row.title, quickPicksFiltered, null, null) },
                        )
                    }
                    HomeRowKind.LISTEN_AGAIN -> item(key = "row_${row.key}") {
                        val visibleItems = remember(listenAgainFiltered) {
                            HomeRowLayout.horizontalRowItems(listenAgainFiltered)
                        }
                        if (index > 0) Spacer(modifier = Modifier.height(20.dp))
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OneUiSectionHeader(
                                title = "Listen again",
                                onMoreClick = { onSectionMoreClick("Listen again", listenAgainFiltered, null, null) },
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AnimatedContent(
                                targetState = visibleItems,
                                transitionSpec = {
                                    fadeIn(tween(240, easing = OneUiMotion.SineInOut80)) togetherWith
                                        fadeOut(tween(180, easing = OneUiMotion.SineInOut80))
                                },
                                label = "listenAgainCrossfade",
                            ) { itemsList ->
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(itemsList, key = { idx, card -> "${idx}_${card.id}" }) { _, card ->
                                        val isCardPlaying = isPlaying && card.videoId != null && card.videoId == currentPlayingTrackId
                                        ListenAgainCard(
                                            item = card,
                                            isPlaying = isCardPlaying,
                                            onCardClick = { onCardClick(card) },
                                            onCardLongPress = { onCardLongPress(card) },
                                            onArtistClick = onArtistClick,
                                            onPlayClick = { onPlayCard(card, listenAgainFiltered) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HomeRowKind.MIXED_FOR_YOU -> item(key = "row_${row.key}") {
                        if (index > 0) Spacer(modifier = Modifier.height(20.dp))
                        if (HomeRowLayout.shouldUseCompactGrid(mixedFiltered.size)) {
                            CompactTrackGridShelf(
                                title = "Mixed for you",
                                items = mixedFiltered,
                                currentPlayingTrackId = currentPlayingTrackId,
                                isPlaying = isPlaying,
                                onCardClick = onCardClick,
                                onPlayCard = onPlayCard,
                                onCardLongPress = onCardLongPress,
                                onArtistClick = onArtistClick,
                                onMoreClick = { onSectionMoreClick("Mixed for you", mixedFiltered, null, null) },
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                OneUiSectionHeader(
                                    title = "Mixed for you",
                                    onMoreClick = { onSectionMoreClick("Mixed for you", mixedFiltered, null, null) },
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                mixedFiltered.take(HomeRowLayout.MAX_VERTICAL_ITEMS).forEach { mix ->
                                    val isMixPlaying = isPlaying && mix.videoId != null && mix.videoId == currentPlayingTrackId
                                    MixedForYouRow(
                                        item = mix,
                                        isPlaying = isMixPlaying,
                                        onRowClick = { onCardClick(mix) },
                                        onRowLongPress = { onCardLongPress(mix) },
                                        onArtistClick = onArtistClick,
                                        onPlayClick = { onPlayCard(mix, mixedFiltered) },
                                    )
                                }
                            }
                        }
                    }
                    HomeRowKind.EXTRA_SECTION -> {
                        val section = row.section
                        if (section != null) {
                            item(key = "row_${row.key}") {
                                if (index > 0) Spacer(modifier = Modifier.height(20.dp))
                                when {
                                    section.style == HomeShelfStyle.COMPACT_GRID ||
                                        (section.style == HomeShelfStyle.VERTICAL_LIST &&
                                            HomeRowLayout.shouldUseCompactGrid(section.items.size)) -> CompactTrackGridShelf(
                                        title = section.title,
                                        items = section.items,
                                        currentPlayingTrackId = currentPlayingTrackId,
                                        isPlaying = isPlaying,
                                        onCardClick = onCardClick,
                                        onPlayCard = onPlayCard,
                                        onCardLongPress = onCardLongPress,
                                        onArtistClick = onArtistClick,
                                        onMoreClick = {
                                            onSectionMoreClick(
                                                section.title,
                                                section.items,
                                                section.moreBrowseId,
                                                section.moreParams,
                                            )
                                        },
                                    )
                                    section.style == HomeShelfStyle.VERTICAL_LIST -> Column(modifier = Modifier.fillMaxWidth()) {
                                        OneUiSectionHeader(
                                            title = section.title,
                                            onMoreClick = {
                                                onSectionMoreClick(
                                                    section.title,
                                                    section.items,
                                                    section.moreBrowseId,
                                                    section.moreParams,
                                                )
                                            },
                                        )
                                        section.items.take(HomeRowLayout.MAX_VERTICAL_ITEMS).forEach { card ->
                                            val isRowPlaying = isPlaying && card.videoId != null && card.videoId == currentPlayingTrackId
                                            MixedForYouRow(
                                                item = card,
                                                isPlaying = isRowPlaying,
                                                onRowClick = { onCardClick(card) },
                                                onRowLongPress = { onCardLongPress(card) },
                                                onArtistClick = onArtistClick,
                                                onPlayClick = { onPlayCard(card, section.items) },
                                            )
                                        }
                                    }
                                    else -> ExtraHomeShelf(
                                        section = section,
                                        currentPlayingTrackId = currentPlayingTrackId,
                                        isPlaying = isPlaying,
                                        onCardClick = onCardClick,
                                        onPlayCard = onPlayCard,
                                        onCardLongPress = onCardLongPress,
                                        onArtistClick = onArtistClick,
                                        onMoreClick = {
                                            onSectionMoreClick(
                                                section.title,
                                                section.items,
                                                section.moreBrowseId,
                                                section.moreParams,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (feed.isLoadingMore) {
                item(key = "home_loading_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        OneUiLoadingIndicator(
                            color = colors.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CompactTrackGridShelf(
    title: String,
    items: List<MediaCardItem>,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    onCardClick: (MediaCardItem) -> Unit,
    onPlayCard: (MediaCardItem, List<MediaCardItem>) -> Unit,
    onCardLongPress: (MediaCardItem) -> Unit,
    onArtistClick: (ArtistUiModel) -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val columns = remember(items) { HomeRowLayout.compactGridColumns(items) }

    Column(modifier = Modifier.fillMaxWidth()) {
        OneUiSectionHeader(
            title = title,
            onMoreClick = onMoreClick,
        )
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = columns,
                key = { colIdx, col -> "${title}_col_${colIdx}_${col.firstOrNull()?.id.orEmpty()}" },
            ) { _, columnItems ->
                Column(
                    modifier = Modifier.width(292.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    columnItems.forEach { card ->
                        val isTrackPlaying = isPlaying && card.videoId != null && card.videoId == currentPlayingTrackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .oneUiDirectionalPress(
                                    scaleDown = 0.96f,
                                    shape = OneUiShapes.RowThumb,
                                    onClick = { onCardClick(card) },
                                    onLongClick = { onCardLongPress(card) },
                                )
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkCard(
                                imageUrl = card.thumbnailUrl,
                                title = card.title,
                                size = 50.dp,
                                shape = OneUiShapes.MiniThumb,
                                badgeLabel = card.title.take(10),
                                accentStart = card.accentStart,
                                accentEnd = card.accentEnd,
                                labelSize = 9.sp,
                                tier = ArtworkTier.SMALL,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OneUiText(
                                    text = card.title,
                                    color = if (isTrackPlaying) colors.primaryHigh else colors.onSurfaceHighest,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val rowArtists = remember(card) {
                                    if (card.kind == MediaKind.SONG || card.kind == MediaKind.ALBUM) {
                                        card.resolvedArtists()
                                    } else {
                                        emptyList()
                                    }
                                }
                                if (rowArtists.isNotEmpty()) {
                                    ClickableArtistsText(
                                        artists = rowArtists,
                                        onArtistClick = onArtistClick,
                                        fallbackText = card.subtitle,
                                        color = colors.onSurfaceLowest,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                    )
                                } else {
                                    OneUiText(
                                        text = card.subtitle,
                                        color = colors.onSurfaceLowest,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OneUiPillPlayButton(
                                isPlaying = isTrackPlaying,
                                width = 48.dp,
                                height = 32.dp,
                                onClick = { onPlayCard(card, items) },
                                contentDescription = if (isTrackPlaying) "Pause ${card.title}" else "Play ${card.title}",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenAgainCard(
    item: MediaCardItem,
    isPlaying: Boolean,
    onCardClick: () -> Unit,
    onCardLongPress: () -> Unit,
    onArtistClick: (ArtistUiModel) -> Unit,
    onPlayClick: () -> Unit,
) {
    val cardWidth = 156.dp
    val cardShape = RoundedCornerShape(24.dp)
    val palette = rememberAdaptivePalette(item.thumbnailUrl, animDurationMs = 450)
    val artists = remember(item) {
        if (item.kind == MediaKind.SONG || item.kind == MediaKind.ALBUM) {
            item.resolvedArtists()
        } else {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .width(cardWidth)
            .oneUiDirectionalPress(
                scaleDown = 0.96f,
                shape = cardShape,
                onClick = onCardClick,
                onLongClick = onCardLongPress,
            )
            .clip(cardShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.primaryDeep, palette.secondaryDeep),
                ),
            )
            .padding(10.dp),
    ) {
        ArtworkCard(
            imageUrl = item.thumbnailUrl,
            title = item.title,
            size = cardWidth - 20.dp,
            shape = RoundedCornerShape(16.dp),
            badgeLabel = item.badge ?: item.title,
            accentStart = item.accentStart,
            accentEnd = item.accentEnd,
            labelSize = 15.sp,
            tier = ArtworkTier.MEDIUM,
        )
        Spacer(modifier = Modifier.height(9.dp))
        OneUiText(
            text = item.title,
            color = Color.White,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (artists.isNotEmpty()) {
            ClickableArtistsText(
                artists = artists,
                onArtistClick = onArtistClick,
                fallbackText = item.subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.5.sp,
                maxLines = 1,
            )
        } else {
            OneUiText(
                text = item.subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OneUiPillPlayButton(
            isPlaying = isPlaying,
            width = cardWidth - 20.dp,
            height = 34.dp,
            onClick = onPlayClick,
            contentDescription = if (isPlaying) "Pause ${item.title}" else "Play ${item.title}",
        )
    }
}

@Composable
fun MixedForYouRow(
    item: MediaCardItem,
    isPlaying: Boolean,
    onRowClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRowLongPress: () -> Unit = {},
    onArtistClick: (ArtistUiModel) -> Unit = {},
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .oneUiDirectionalPress(
                scaleDown = 0.96f,
                shape = OneUiShapes.RowThumb,
                onClick = onRowClick,
                onLongClick = onRowLongPress,
            )
            .padding(horizontal = OneUiSpacing.ScreenHorizontal, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkCard(
            imageUrl = item.thumbnailUrl,
            title = item.title,
            size = 54.dp,
            shape = OneUiShapes.RowThumb,
            badgeLabel = item.badge ?: item.title.take(10),
            accentStart = item.accentStart,
            accentEnd = item.accentEnd,
            labelSize = 10.sp,
            tier = ArtworkTier.SMALL,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            OneUiText(
                text = item.title,
                color = colors.onSurfaceHighest,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            val rowArtists = remember(item) {
                if (item.kind == MediaKind.SONG || item.kind == MediaKind.ALBUM) {
                    item.resolvedArtists()
                } else {
                    emptyList()
                }
            }
            if (rowArtists.isNotEmpty()) {
                ClickableArtistsText(
                    artists = rowArtists,
                    onArtistClick = onArtistClick,
                    fallbackText = item.subtitle,
                    color = colors.onSurfaceLowest,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            } else {
                OneUiText(
                    text = item.subtitle,
                    color = colors.onSurfaceLowest,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        OneUiPillPlayButton(
            isPlaying = isPlaying,
            width = 54.dp,
            height = 34.dp,
            onClick = onPlayClick,
            contentDescription = if (isPlaying) "Pause ${item.title}" else "Play ${item.title}",
        )
    }
}

@Composable
private fun ExtraHomeShelf(
    section: FeedSection,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    onCardClick: (MediaCardItem) -> Unit,
    onPlayCard: (MediaCardItem, List<MediaCardItem>) -> Unit,
    onCardLongPress: (MediaCardItem) -> Unit,
    onArtistClick: (ArtistUiModel) -> Unit,
    onMoreClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OneUiSectionHeader(
            title = section.title,
            onMoreClick = onMoreClick,
        )
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val visibleItems = HomeRowLayout.horizontalRowItems(section.items)
            itemsIndexed(visibleItems, key = { idx, card -> "${section.title}_${idx}_${card.id}" }) { _, card ->
                val isCardPlaying = isPlaying && card.videoId != null && card.videoId == currentPlayingTrackId
                ListenAgainCard(
                    item = card,
                    isPlaying = isCardPlaying,
                    onCardClick = { onCardClick(card) },
                    onCardLongPress = { onCardLongPress(card) },
                    onArtistClick = onArtistClick,
                    onPlayClick = { onPlayCard(card, section.items) },
                )
            }
        }
    }
}
