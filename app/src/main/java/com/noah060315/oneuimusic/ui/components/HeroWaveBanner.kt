package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Top featured Home carousel using the same frosted glass & live moving fluid color backdrop
 * as Now Playing and the Mini Player: blurred cover art with two-color fluid diffusion,
 * active frosted texture tier (Lite / Efficient / Crystal with light-cast grain shadows),
 * inset rounded cover on the left, category kicker / title / subtitle / footer metadata on
 * the right, translucent play pill, and automatic 5-second scrolling.
 */
@Composable
fun HeroWaveBanner(
    banners: List<HeroBannerSlide>,
    onBannerClick: (HeroBannerSlide) -> Unit,
    modifier: Modifier = Modifier,
    currentPlayingTrackId: String? = null,
    isPlaying: Boolean = false,
    onPlayTrackCard: (MediaCardItem, List<MediaCardItem>) -> Unit = { _, _ -> },
    onLongPressCard: (MediaCardItem) -> Unit = {},
) {
    if (banners.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { banners.size })

    LaunchedEffect(pagerState, banners.size) {
        if (banners.size <= 1) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            val count = banners.size
            if (count > 1 && !pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % count
                runCatching {
                    pagerState.animateScrollToPage(
                        page = next,
                        animationSpec = tween(durationMillis = 480, easing = OneUiMotion.StandardEasing),
                    )
                }
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
        pageSpacing = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) { pageIndex ->
        val slide = banners.getOrNull(pageIndex) ?: return@HorizontalPager
        val targetItem = slide.featuredItem ?: slide.tracks.firstOrNull()
        val artUrl = slide.thumbnailUrl ?: targetItem?.thumbnailUrl
        val isSlidePlaying = isPlaying &&
            targetItem?.videoId != null &&
            targetItem.videoId == currentPlayingTrackId

        val displayFooterTitle = slide.footerTitle.trim().takeIf { footer ->
            footer.isNotBlank() &&
                !footer.equals(slide.subtitle.trim(), ignoreCase = true) &&
                !footer.equals(slide.title.trim(), ignoreCase = true)
        }.orEmpty()
        val displayFooterSubtitle = slide.footerSubtitle.trim().takeIf { footerSub ->
            footerSub.isNotBlank() &&
                !footerSub.equals(slide.subtitle.trim(), ignoreCase = true) &&
                !footerSub.equals(slide.title.trim(), ignoreCase = true) &&
                !footerSub.equals(displayFooterTitle, ignoreCase = true)
        }.orEmpty()

        val palette = rememberAdaptivePalette(artUrl, animDurationMs = 450)
        val playBg = if (isSlidePlaying) {
            com.noah060315.oneuimusic.ui.theme.OneUiTokens.ActivePlayingBlue
        } else {
            Color.White.copy(alpha = 0.24f)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
                .clip(OneUiShapes.Banner)
                .oneUiDirectionalPress(
                    scaleDown = 0.96f,
                    shape = OneUiShapes.Banner,
                    onClick = { onBannerClick(slide) },
                    onLongClick = { targetItem?.let(onLongPressCard) },
                ),
        ) {
            // Live two-color moving fluid backdrop + frosted glass texture matching Now Playing / Mini Player
            val isNearCurrent = abs(pageIndex - pagerState.currentPage) <= 1
            NativeBlurredCoverBackdrop(
                imageUrl = artUrl,
                title = slide.title,
                blurRadius = 38.dp,
                scrimAlpha = 0.24f,
                bottomScrimExtra = 0.14f,
                fluidBottomProgress = 0f,
                fluidGlowProgress = if (isNearCurrent) 0.85f else 0f,
                fluidExpandProgress = 0f,
                showFrostedTexture = true,
                frostedTextureStrength = 1.0f,
                forceDarkScrim = true,
                cornerRadius = OneUiShapes.BannerCorner,
                useSamsungBlur = true,
                modifier = Modifier.fillMaxSize(),
            )

            // Light directional tint preserving frosted grain clarity while keeping text crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.primaryDeep.copy(alpha = 0.18f),
                                palette.secondaryDeep.copy(alpha = 0.30f),
                            ),
                        ),
                    ),
            )

            // Subtle diagonal glass edge sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.14f),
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
                    modifier = Modifier.size(126.dp),
                ) {
                    ArtworkCard(
                        imageUrl = artUrl,
                        title = slide.title,
                        size = 126.dp,
                        shape = RoundedCornerShape(18.dp),
                        tier = ArtworkTier.LARGE,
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
                        OneUiText(
                            text = slide.kicker.ifBlank { "FEATURED" }.uppercase(),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.55.sp,
                            softWrap = false,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (banners.size > 1) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(OneUiShapes.Pill)
                                    .background(Color(0x52000000))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                OneUiText(
                                    text = "${pageIndex + 1}/${banners.size}",
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    softWrap = false,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    OneUiText(
                        text = slide.title,
                        color = Color.White,
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    OneUiText(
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
                            if (displayFooterTitle.isNotEmpty()) {
                                OneUiText(
                                    text = displayFooterTitle,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (displayFooterSubtitle.isNotEmpty()) {
                                OneUiText(
                                    text = displayFooterSubtitle,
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
                                .oneUiDirectionalPress(
                                    scaleDown = 0.94f,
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
                                .background(playBg, OneUiShapes.Pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            OneUiIcon(
                                resId = if (isSlidePlaying) {
                                    R.drawable.ic_oui_control_pause
                                } else {
                                    R.drawable.ic_oui_control_play
                                },
                                contentDescription = if (isSlidePlaying) "Pause ${slide.title}" else "Play ${slide.title}",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
