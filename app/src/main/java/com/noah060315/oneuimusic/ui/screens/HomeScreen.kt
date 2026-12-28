package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.data.model.FeedSection
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.HeroWaveBanner
import com.noah060315.oneuimusic.ui.components.OneUiPillPlayButton
import com.noah060315.oneuimusic.ui.components.OneUiSectionHeader
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

/**
 * Samsung Music Home Screen matching the attached reference screenshot:
 * - Bold `"Samsung Music"` header + right Search icon
 * - Animated 5-slide `HeroWaveBanner` (`"Your 2026 in Music"` + `1/5` pill)
 * - Mood filter chip row (`Energise` selected `#2D2D30` pill, `For you`, `Relax`, `Sleep`, ...)
 * - `"Listen again >"` horizontal carousel with full-width `148dp × 36dp` pill Play buttons
 * - `"Mixed for you >"` vertical rows with trailing `54dp × 34dp` pill Play buttons
 * - Additional live YouTube Music shelves below with bottom floating overlay clearance
 */
@Composable
fun HomeScreen(
    feed: HomeFeedData,
    selectedChipId: String,
    isRefreshing: Boolean,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    onSearchClick: () -> Unit,
    onBannerClick: (HeroBannerSlide) -> Unit,
    onChipClick: (MoodChip) -> Unit,
    onCardClick: (MediaCardItem) -> Unit,
    onPlayCard: (MediaCardItem, List<MediaCardItem>) -> Unit,
    onSectionMoreClick: (String, List<MediaCardItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = OneUiSpacing.BottomListClearance),
    ) {
        // Top Header: "Samsung Music" + Search Icon
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        start = OneUiSpacing.ScreenHorizontal,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = 14.dp,
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Samsung Music",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onSurfaceHighest,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = onSearchClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search music",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        // Hero Wave Banner Carousel
        item(key = "hero_banner") {
            HeroWaveBanner(
                banners = feed.banners,
                onBannerClick = onBannerClick,
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        // Mood Filter Chips Row ("Energise", "For you", "Relax", "Sleep", ...)
        item(key = "mood_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(feed.chips, key = { idx, chip -> "${idx}_${chip.id}" }) { _, chip ->
                    val isSelected = chip.id == selectedChipId
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) colors.surfacePill else Color.Transparent,
                        animationSpec = tween(220, easing = OneUiMotion.SineInOut80),
                        label = "chipBg_${chip.id}",
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) colors.onSurfaceHighest else colors.onSurfaceLowest,
                        animationSpec = tween(220, easing = OneUiMotion.SineInOut80),
                        label = "chipText_${chip.id}",
                    )

                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilButtonScale,
                                shape = OneUiShapes.Pill,
                                onClick = { onChipClick(chip) },
                            )
                            .background(bgColor, OneUiShapes.Pill)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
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
                LinearProgressIndicator(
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

        // "Listen again >" Horizontal Carousel with full-width pill Play buttons
        item(key = "listen_again_header") {
            OneUiSectionHeader(
                title = "Listen again",
                onMoreClick = { onSectionMoreClick("Listen again", feed.listenAgain) },
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        item(key = "listen_again_row") {
            AnimatedContent(
                targetState = feed.listenAgain,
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
                            onPlayClick = { onPlayCard(card, itemsList) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // "Mixed for you >" Vertical List Rows with trailing pill Play buttons
        item(key = "mixed_header") {
            OneUiSectionHeader(
                title = "Mixed for you",
                onMoreClick = { onSectionMoreClick("Mixed for you", feed.mixedForYou) },
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        itemsIndexed(feed.mixedForYou, key = { idx, mix -> "mixed_${idx}_${mix.id}" }) { _, mix ->
            val isMixPlaying = isPlaying && mix.videoId != null && mix.videoId == currentPlayingTrackId
            MixedForYouRow(
                item = mix,
                isPlaying = isMixPlaying,
                onRowClick = { onCardClick(mix) },
                onPlayClick = { onPlayCard(mix, feed.mixedForYou) },
            )
        }

        // Extra live YouTube Music sections below the fold
        feed.extraSections.forEachIndexed { index, section ->
            item(key = "extra_section_${index}_${section.title}") {
                Spacer(modifier = Modifier.height(18.dp))
                ExtraHomeShelf(
                    section = section,
                    currentPlayingTrackId = currentPlayingTrackId,
                    isPlaying = isPlaying,
                    onCardClick = onCardClick,
                    onPlayCard = onPlayCard,
                    onMoreClick = { onSectionMoreClick(section.title, section.items) },
                )
            }
        }
    }
}

@Composable
private fun ListenAgainCard(
    item: MediaCardItem,
    isPlaying: Boolean,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val cardWidth = 148.dp

    Column(
        modifier = Modifier.width(cardWidth),
    ) {
        ArtworkCard(
            imageUrl = item.thumbnailUrl,
            title = item.title,
            size = cardWidth,
            shape = OneUiShapes.AlbumCard,
            badgeLabel = item.badge ?: item.title,
            accentStart = item.accentStart,
            accentEnd = item.accentEnd,
            labelSize = 15.sp,
            modifier = Modifier.oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilCardScale,
                shape = OneUiShapes.AlbumCard,
                onClick = onCardClick,
            ),
        )
        Spacer(modifier = Modifier.height(9.dp))
        Text(
            text = item.title,
            color = colors.onSurfaceHighest,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.subtitle,
            color = colors.onSurfaceLowest,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OneUiPillPlayButton(
            isPlaying = isPlaying,
            width = cardWidth,
            height = 36.dp,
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
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = OneUiShapes.RowThumb,
                onClick = onRowClick,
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
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = colors.onSurfaceHighest,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                color = colors.onSurfaceLowest,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
            itemsIndexed(section.items, key = { idx, card -> "${section.title}_${idx}_${card.id}" }) { _, card ->
                val isCardPlaying = isPlaying && card.videoId != null && card.videoId == currentPlayingTrackId
                ListenAgainCard(
                    item = card,
                    isPlaying = isCardPlaying,
                    onCardClick = { onCardClick(card) },
                    onPlayClick = { onPlayCard(card, section.items) },
                )
            }
        }
    }
}
