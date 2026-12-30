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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.innertubex.pages.SearchFilter
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.ClickableArtistsText
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiPillPlayButton
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.SamsungSansFontFamily

data class SearchFilterOption(
    val label: String,
    val filter: SearchFilter?,
)

private val searchFilterOptions = listOf(
    SearchFilterOption("All", null),
    SearchFilterOption("Songs", SearchFilter.SONGS),
    SearchFilterOption("Albums", SearchFilter.ALBUMS),
    SearchFilterOption("Playlists", SearchFilter.COMMUNITY_PLAYLISTS),
    SearchFilterOption("Artists", SearchFilter.ARTISTS),
)

@Composable
fun SearchScreen(
    query: String,
    selectedFilter: SearchFilter?,
    results: List<MediaCardItem>,
    isLoading: Boolean,
    errorMessage: String?,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    hasMiniPlayer: Boolean = false,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectFilter: (SearchFilter?) -> Unit,
    onResultClick: (MediaCardItem) -> Unit,
    onPlayResult: (MediaCardItem, List<MediaCardItem>) -> Unit,
    onResultLongPress: (MediaCardItem) -> Unit = {},
    onArtistClick: (ArtistUiModel) -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val focusRequester = remember { FocusRequester() }
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = false,
        hasMiniPlayer = hasMiniPlayer,
    )

    LaunchedEffect(Unit) {
        if (query.isEmpty()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // One UI rounded pill search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .height(50.dp)
                .background(colors.surfacePill, OneUiShapes.Pill)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onBackClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                OneUiIcon(
                    resId = R.drawable.ic_oui_back,
                    contentDescription = "Back",
                    tint = colors.onSurfaceHighest,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    OneUiText(
                        text = "Search songs, artists, albums",
                        color = colors.onSurfaceLowest,
                        fontSize = 15.5.sp,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.onSurfaceHighest,
                        fontSize = 16.sp,
                        fontFamily = SamsungSansFontFamily,
                        fontWeight = FontWeight.Normal,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = { onQueryChange("") },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_close,
                        contentDescription = "Clear search",
                        tint = colors.onSurfaceLow,
                        modifier = Modifier.size(19.dp),
                    )
                }
            } else {
                OneUiIcon(
                    resId = R.drawable.ic_oui_search,
                    contentDescription = null,
                    tint = colors.onSurfaceLowest,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(20.dp),
                )
            }
        }

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = OneUiSpacing.ScreenHorizontal, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(searchFilterOptions, key = { it.label }) { option ->
                val isSelected = option.filter == selectedFilter
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = { onSelectFilter(option.filter) },
                        )
                        .background(
                            color = if (isSelected) colors.primary else colors.surfacePill,
                            shape = OneUiShapes.Pill,
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = option.label,
                        color = if (isSelected) Color.White else colors.onSurfaceLow,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiLoadingIndicator(
                        color = colors.primary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = errorMessage,
                        color = colors.onSurfaceLowest,
                        fontSize = 14.sp,
                    )
                }
            }
            results.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = if (query.isBlank()) "Search YouTube Music via InnerTubeX" else "No results found",
                        color = colors.onSurfaceLowest,
                        fontSize = 15.sp,
                    )
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = OneUiSpacing.ScreenHorizontal,
                        end = OneUiSpacing.ScreenHorizontal,
                        top = 6.dp,
                        bottom = bottomPadding,
                    ),
                ) {
                    item(key = "results_card") {
                        OneUiGroupedCard {
                            results.forEachIndexed { idx, item ->
                                val isRowPlaying = isPlaying && item.videoId != null && item.videoId == currentPlayingTrackId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .oneUiDirectionalPress(
                                            scaleDown = 0.98f,
                                            maxTiltDegrees = 2f,
                                            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
                                            onClick = { onResultClick(item) },
                                            onLongClick = { onResultLongPress(item) },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ArtworkCard(
                                        imageUrl = item.thumbnailUrl,
                                        title = item.title,
                                        size = 50.dp,
                                        shape = OneUiShapes.MiniThumb,
                                        tier = ArtworkTier.SMALL,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OneUiText(
                                            text = item.title,
                                            color = colors.onSurfaceHighest,
                                            fontSize = 15.sp,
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
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OneUiPillPlayButton(
                                        isPlaying = isRowPlaying,
                                        width = 48.dp,
                                        height = 32.dp,
                                        onClick = { onPlayResult(item, results) },
                                    )
                                }
                                if (idx < results.lastIndex) {
                                    OneUiInsetDivider(startInset = 76.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
