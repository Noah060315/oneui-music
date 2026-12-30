package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import kotlinx.coroutines.delay

/**
 * Top featured Home carousel using one unified frosted spotlight card design:
 * blurred cover art background with visible frosted-glass texture, inset rounded cover on the
 * left, category kicker / title / subtitle / footer metadata on the right, translucent play pill,
 * and automatic 5-second scrolling.
 */
@Composable
fun HeroWaveBanner(
    banners: List<HeroBannerSlide>,
    onBannerClick: (HeroBannerSlide) -> Unit,
    modifier: Modifier = Modifier,
    currentPlayingTrackId: String? = null,
    isPlaying: Boolean = false,
    onPlayTrackCard: (MediaCardItem, List<MediaCardItem>) -> Unit = { _, _ -> },
) {
    if (banners.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { banners.size })

    LaunchedEffect(pagerState, banners.size) {
        if (banners.size <= 1) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 480, easing = OneUiMotion.SineInOut80),
                )
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
        pageSpacing = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) { pageIndex ->
        val slide = banners[pageIndex]
        val targetItem = slide.featuredItem ?: slide.tracks.firstOrNull()
        val artUrl = slide.thumbnailUrl ?: targetItem?.thumbnailUrl
        val isSlidePlaying = isPlaying &&
            targetItem?.videoId != null &&
            targetItem.videoId == currentPlayingTrackId

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
                .clip(OneUiShapes.Banner)
                .border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.08f),
                        ),
                    ),
                    shape = OneUiShapes.Banner,
                )
                .oneUiRecoilClickable(
                    scaleDown = OneUiMotion.RecoilCardScale,
                    shape = OneUiShapes.Banner,
                    onClick = { onBannerClick(slide) },
                ),
        ) {
            // Heavily blurred cover art + clearly visible frosted-glass grain texture
            NativeBlurredCoverBackdrop(
                imageUrl = artUrl,
                title = slide.title,
                blurRadius = 38.dp,
                scrimAlpha = 0.22f,
                bottomScrimExtra = 0.16f,
                fluidBottomProgress = 0f,
                showFrostedTexture = true,
                frostedTextureStrength = 1.0f,
                forceDarkScrim = true,
                modifier = Modifier.fillMaxSize(),
            )

            // Soft diagonal frosted glass sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.18f),
                            ),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .border(
                            width = 0.6.dp,
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(18.dp),
                        ),
                ) {
                    ArtworkCard(
                        imageUrl = artUrl,
                        title = slide.title,
                        size = 126.dp,
                        shape = RoundedCornerShape(18.dp),
                        labelSize = 14.sp,
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = slide.kicker.ifBlank { "FEATURED" }.uppercase(),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (banners.size > 1) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(OneUiShapes.Pill)
                                    .background(Color(0x52000000))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), OneUiShapes.Pill)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "${pageIndex + 1}/${banners.size}",
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = slide.title,
                        color = Color.White,
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = slide.subtitle,
                        color = Color.White.copy(alpha = 0.84f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slide.footerTitle.ifBlank { slide.subtitle },
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (slide.footerSubtitle.isNotBlank()) {
                                Text(
                                    text = slide.footerSubtitle,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 34.dp)
                                .clip(OneUiShapes.Pill)
                                .border(0.8.dp, Color.White.copy(alpha = 0.34f), OneUiShapes.Pill)
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = OneUiShapes.Pill,
                                    onClick = {
                                        if (targetItem != null) {
                                            onPlayTrackCard(
                                                targetItem,
                                                slide.tracks.ifEmpty { listOf(targetItem) },
                                            )
                                        } else {
                                            onBannerClick(slide)
                                        }
                                    },
                                )
                                .background(Color.White.copy(alpha = 0.24f), OneUiShapes.Pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSlidePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isSlidePlaying) "Pause ${slide.title}" else "Play ${slide.title}",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
