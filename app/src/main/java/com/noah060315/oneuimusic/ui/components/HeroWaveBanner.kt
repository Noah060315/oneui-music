package com.noah060315.oneuimusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Top featured Home carousel:
 * - Renders blurred song-art cards with **3 song rows** and direct play buttons when `slide.tracks`
 *   is populated, auto-advancing smoothly every **5 seconds**.
 * - Falls back to the luminous wave banner when a slide has no track rows.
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

    val hasWaveOnlySlide = banners.any { it.tracks.isEmpty() }
    val phase = if (hasWaveOnlySlide) {
        val infiniteTransition = rememberInfiniteTransition(label = "heroWavePhase")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        )
        animated
    } else {
        0f
    }

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal),
        pageSpacing = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) { pageIndex ->
        val slide = banners[pageIndex]
        val c0 = Color(slide.accentColors.getOrElse(0) { 0xFF151428L })
        val c1 = Color(slide.accentColors.getOrElse(1) { 0xFF221D52L })
        val c2 = Color(slide.accentColors.getOrElse(2) { 0xFF332570L })
        val waveTint = Color(slide.accentColors.getOrElse(3) { 0xFF8B7CFFL })

        if (slide.tracks.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .clip(OneUiShapes.Banner)
                    .border(
                        width = 0.75.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.05f),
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
                NativeBlurredCoverBackdrop(
                    imageUrl = slide.thumbnailUrl ?: slide.tracks.firstOrNull()?.thumbnailUrl,
                    title = slide.title,
                    blurRadius = 38.dp,
                    scrimAlpha = 0.44f,
                    bottomScrimExtra = 0.14f,
                    showFrostedTexture = true,
                    modifier = Modifier.fillMaxSize(),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = slide.title,
                            color = Color(0xFFFCFCFF),
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(OneUiShapes.Pill)
                                .background(Color(0x7814141E))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), OneUiShapes.Pill)
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "${pageIndex + 1}/${banners.size}",
                                color = Color(0xFFE9E9EC),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        slide.tracks.take(3).forEach { card ->
                            val isCardPlaying = isPlaying &&
                                card.videoId != null &&
                                card.videoId == currentPlayingTrackId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilListScale,
                                        shape = OneUiShapes.RowThumb,
                                        onClick = { onPlayTrackCard(card, slide.tracks) },
                                    )
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ArtworkCard(
                                    imageUrl = card.thumbnailUrl,
                                    title = card.title,
                                    size = 44.dp,
                                    shape = OneUiShapes.MiniThumb,
                                    labelSize = 9.sp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.title,
                                        color = if (isCardPlaying) Color(0xFF9AC0FF) else Color(0xFFFCFCFF),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(1.dp))
                                    Text(
                                        text = card.subtitle,
                                        color = Color(0xFFD6D5E2),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OneUiPillPlayButton(
                                    isPlaying = isCardPlaying,
                                    width = 46.dp,
                                    height = 30.dp,
                                    onClick = { onPlayTrackCard(card, slide.tracks) },
                                    contentDescription = if (isCardPlaying) "Pause ${card.title}" else "Play ${card.title}",
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilCardScale,
                        shape = OneUiShapes.Banner,
                        onClick = { onBannerClick(slide) },
                    )
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(c0, c1, c2),
                            start = Offset(0f, 0f),
                            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                        ),
                        shape = OneUiShapes.Banner,
                    )
                    .border(
                        width = 0.75.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.04f),
                            ),
                        ),
                        shape = OneUiShapes.Banner,
                    ),
            ) {
                // Soft radial ambient glow behind the wave mesh
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                waveTint.copy(alpha = 0.34f),
                                Color.Transparent,
                            ),
                            center = Offset(w * 0.76f, h * 0.5f),
                            radius = h * 0.95f,
                        ),
                        radius = h * 0.95f,
                        center = Offset(w * 0.76f, h * 0.5f),
                    )

                    val ribbonCount = 12
                    val startX = w * 0.36f
                    val spanX = w - startX + 20f
                    val centerY = h * 0.52f
                    val steps = 64

                    for (i in 0 until ribbonCount) {
                        val norm = i.toFloat() / (ribbonCount - 1).coerceAtLeast(1)
                        val path = Path()
                        val freq = 2.65f + norm * 0.22f
                        val ribbonPhase = phase * 0.45f + norm * 1.15f + pageIndex * 0.8f
                        val amplitudeScale = 0.52f + 0.58f * sin(norm * PI.toFloat())
                        val strokeAlpha = 0.12f + 0.48f * sin(norm * PI.toFloat())

                        var prevX = startX
                        var prevY = centerY
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps
                            val x = startX + t * spanX
                            val env = exp(-((t - 0.62f) * (t - 0.62f)) / 0.14f) * t.coerceIn(0f, 1f)
                            val wave = sin(t * freq * 2f * PI.toFloat() - ribbonPhase)
                            val y = centerY + wave * (h * 0.44f) * amplitudeScale * env

                            if (s == 0) {
                                path.moveTo(x, y)
                            } else {
                                val midX = (prevX + x) * 0.5f
                                val midY = (prevY + y) * 0.5f
                                path.quadraticTo(prevX, prevY, midX, midY)
                            }
                            prevX = x
                            prevY = y
                        }

                        drawPath(
                            path = path,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    waveTint.copy(alpha = 0f),
                                    waveTint.copy(alpha = strokeAlpha * 0.7f),
                                    Color(0xFFB39DFF).copy(alpha = strokeAlpha),
                                    waveTint.copy(alpha = strokeAlpha * 0.65f),
                                ),
                                startX = startX,
                                endX = w,
                            ),
                            style = Stroke(
                                width = if (i == 5 || i == 6) 1.7.dp.toPx() else 1.0.dp.toPx(),
                                cap = StrokeCap.Round,
                            ),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.68f)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = slide.title,
                        color = Color(0xFFFCFCFF),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = slide.subtitle,
                        color = Color(0xFFB9B7D1),
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .clip(OneUiShapes.Pill)
                        .background(Color(0x88161622))
                        .border(0.6.dp, Color.White.copy(alpha = 0.12f), OneUiShapes.Pill)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${pageIndex + 1}/${banners.size}",
                        color = Color(0xFFE9E9EC),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
