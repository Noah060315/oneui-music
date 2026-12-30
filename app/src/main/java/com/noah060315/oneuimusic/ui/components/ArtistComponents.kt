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
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.SamsungSansFontFamily

/**
 * Renders comma-separated artists where each artist name is independently clickable via
 * `AnnotatedString` + `LinkAnnotation.Clickable` (for static non-scrolling screens).
 */
@Composable
fun ClickableArtistsText(
    artists: List<ArtistUiModel>,
    onArtistClick: (ArtistUiModel) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = OneUiTheme.colors.onSurfaceLow,
    fontSize: TextUnit = 13.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    fallbackText: String = "",
) {
    val cleanArtists = remember(artists) {
        artists.filter { it.name.isNotBlank() }
    }
    if (cleanArtists.isEmpty()) {
        if (fallbackText.isNotBlank()) {
            OneUiText(
                text = fallbackText,
                color = color,
                fontSize = fontSize,
                fontWeight = fontWeight,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier,
            )
        }
        return
    }

    val annotated = remember(cleanArtists, color, fontSize, fontWeight, onArtistClick) {
        buildAnnotatedString {
            cleanArtists.forEachIndexed { index, artist ->
                if (index > 0) {
                    append(", ")
                }
                val link = LinkAnnotation.Clickable(
                    tag = "artist_$index",
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = color,
                            fontSize = fontSize,
                            fontWeight = fontWeight,
                            fontFamily = SamsungSansFontFamily,
                        ),
                    ),
                    linkInteractionListener = {
                        onArtistClick(artist)
                    },
                )
                withLink(link) {
                    append(artist.name)
                }
            }
        }
    }

    BasicText(
        text = annotated,
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = SamsungSansFontFamily,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Bottom-anchored One UI Artist Picker focus block (`26dp`–`28dp` corner radius, `#80000000` scrim,
 * zero Material 3) displayed when tapping a multi-artist credit.
 */
@Composable
fun OneUiArtistPickerSheet(
    artists: List<ArtistUiModel>?,
    onSelect: (ArtistUiModel) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val visible = !artists.isNullOrEmpty()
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
                        .padding(vertical = 18.dp),
                ) {
                    OneUiText(
                        text = "Choose artist",
                        color = colors.onSurfaceHighest,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 22.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    artists.orEmpty().forEachIndexed { index, artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilListScale,
                                    shape = OneUiShapes.MiniThumb,
                                    onClick = { onSelect(artist) },
                                )
                                .padding(horizontal = 22.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OneUiIcon(
                                resId = R.drawable.ic_oui_contact_outline,
                                contentDescription = null,
                                tint = colors.onSurfaceHigh,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            OneUiText(
                                text = artist.name,
                                color = colors.onSurfaceHighest,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiIcon(
                                resId = R.drawable.ic_oui_arrow_right,
                                contentDescription = null,
                                tint = colors.onSurfaceLow,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (index < artists.orEmpty().lastIndex) {
                            OneUiInsetDivider(startInset = 58.dp, endInset = 22.dp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(OneUiShapes.Pill)
                                .background(colors.surfacePill)
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = OneUiShapes.Pill,
                                    onClick = onDismiss,
                                )
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OneUiText(
                                text = "Cancel",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
