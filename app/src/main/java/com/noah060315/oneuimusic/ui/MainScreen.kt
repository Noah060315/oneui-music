package com.noah060315.oneuimusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noah060315.oneuimusic.data.HomeRowOrganizer
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.ui.components.HomeRowOrderSheet
import com.noah060315.oneuimusic.ui.components.MainTab
import com.noah060315.oneuimusic.ui.components.OneUiFloatingBottomNav
import com.noah060315.oneuimusic.ui.components.OneUiMiniPlayer
import com.noah060315.oneuimusic.ui.screens.DetailScreen
import com.noah060315.oneuimusic.ui.screens.DiscoverScreen
import com.noah060315.oneuimusic.ui.screens.HomeScreen
import com.noah060315.oneuimusic.ui.screens.MenuScreen
import com.noah060315.oneuimusic.ui.screens.NowPlayingSheet
import com.noah060315.oneuimusic.ui.screens.SearchScreen
import com.noah060315.oneuimusic.ui.screens.WebViewLoginScreen
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.viewmodel.MainViewModel

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isSearchOpen by viewModel.isSearchOpen.collectAsStateWithLifecycle()
    val isLoginOpen by viewModel.isLoginOpen.collectAsStateWithLifecycle()
    val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val dislikedIds by viewModel.dislikedIds.collectAsStateWithLifecycle()
    val isRowOrderSheetOpen by viewModel.isRowOrderSheetOpen.collectAsStateWithLifecycle()

    BackHandler(
        enabled = isNowPlayingOpen || isLoginOpen || detailState.isVisible || isSearchOpen || selectedTab != MainTab.HOME,
    ) {
        when {
            isNowPlayingOpen -> viewModel.closeNowPlaying()
            isLoginOpen -> viewModel.closeLogin()
            detailState.isVisible -> viewModel.closeDetail()
            isSearchOpen -> viewModel.closeSearch()
            selectedTab != MainTab.HOME -> viewModel.selectTab(MainTab.HOME)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // Active Top-Level Screen or Overlay
        when {
            isLoginOpen -> WebViewLoginScreen(
                isAuthenticating = accountState.isAuthenticating,
                errorMessage = accountState.errorMessage,
                onSignedIn = viewModel::onGoogleSignedIn,
                onBackClick = viewModel::closeLogin,
            )
            detailState.isVisible -> {
                val detailId = detailState.data?.id?.removePrefix("VL")
                val playbackPlaylistId = detailId?.takeIf {
                    detailState.data?.kind == MediaKind.PLAYLIST &&
                        !it.startsWith("section_") &&
                        it != "local_liked" &&
                        it != "history"
                }
                DetailScreen(
                    detail = detailState.data,
                    isLoading = detailState.isLoading,
                    errorMessage = detailState.errorMessage,
                    currentPlayingTrackId = playerState.currentTrack.id.takeIf { !playerState.isPreviewTrack },
                    isSignedIn = accountState.isSignedIn,
                    isSavedPlaylist = detailId != null && detailId in accountState.library.savedPlaylistIds,
                    isSubscribedArtist = detailId != null && detailId in accountState.library.subscribedArtistIds,
                    onBackClick = viewModel::closeDetail,
                    onPlayAll = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playTrack(tracks.first(), tracks, playbackPlaylistId)
                    },
                    onShufflePlay = { tracks -> viewModel.playShuffled(tracks, playbackPlaylistId) },
                    onTrackClick = { track, queue -> viewModel.playTrack(track, queue, playbackPlaylistId) },
                    onToggleSavePlaylist = viewModel::toggleSaveDetailPlaylist,
                    onToggleSubscribeArtist = viewModel::toggleSubscribeDetailArtist,
                    onRenamePlaylist = viewModel::renameCurrentPlaylist,
                    onDeletePlaylist = viewModel::deleteCurrentPlaylist,
                    onRemoveTrack = viewModel::removeTrackFromCurrentPlaylist,
                )
            }
            isSearchOpen -> SearchScreen(
                query = searchState.query,
                selectedFilter = searchState.selectedFilter,
                results = searchState.results,
                isLoading = searchState.isLoading,
                errorMessage = searchState.errorMessage,
                currentPlayingTrackId = playerState.currentTrack.id.takeIf { !playerState.isPreviewTrack },
                isPlaying = playerState.isPlaying,
                onQueryChange = viewModel::onSearchQueryChange,
                onSubmitSearch = viewModel::submitSearch,
                onSelectFilter = viewModel::selectSearchFilter,
                onResultClick = viewModel::onCardClick,
                onPlayResult = viewModel::playCard,
                onBackClick = viewModel::closeSearch,
            )
            else -> AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(220, easing = OneUiMotion.SineInOut80)) togetherWith
                        fadeOut(tween(160, easing = OneUiMotion.SineInOut80))
                },
                label = "mainTabTransition",
            ) { tab ->
                when (tab) {
                    MainTab.HOME -> HomeScreen(
                        feed = homeState.feed,
                        selectedChipId = homeState.selectedChipId,
                        isRefreshing = homeState.isRefreshing,
                        currentPlayingTrackId = playerState.currentTrack.id.takeIf { !playerState.isPreviewTrack },
                        isPlaying = playerState.isPlaying,
                        songVersionsOnly = preferences.songVersionsOnly,
                        homeRowOrderMode = preferences.homeRowOrderMode,
                        homeRowOrder = preferences.homeRowOrder,
                        onSearchClick = { viewModel.openSearch() },
                        onOpenRowOrder = viewModel::openRowOrderSheet,
                        onBannerClick = viewModel::onBannerClick,
                        onChipClick = { chip -> viewModel.refreshHome(chip) },
                        onCardClick = viewModel::onCardClick,
                        onPlayCard = viewModel::playCard,
                        onSectionMoreClick = viewModel::onSectionMoreClick,
                        onRefresh = { viewModel.refreshHome() },
                        onLoadMore = viewModel::loadMoreHome,
                    )
                    MainTab.DISCOVER -> DiscoverScreen(
                        feed = discoverState.feed,
                        isLoading = discoverState.isLoading,
                        currentPlayingTrackId = playerState.currentTrack.id.takeIf { !playerState.isPreviewTrack },
                        isPlaying = playerState.isPlaying,
                        onSearchClick = { viewModel.openSearch() },
                        onMoodClick = { mood -> viewModel.openSearch(mood.fallbackSearchQuery ?: mood.title) },
                        onCardClick = viewModel::onCardClick,
                        onPlayCard = viewModel::playCard,
                    )
                    MainTab.MENU -> MenuScreen(
                        preferences = preferences,
                        accountState = accountState,
                        onSignInClick = viewModel::openLogin,
                        onSignOutClick = viewModel::signOut,
                        onSwitchAccount = viewModel::switchAccount,
                        onRefreshLibrary = viewModel::refreshLibrary,
                        onOpenLikedSongs = viewModel::openLikedSongsDetail,
                        onOpenHistory = viewModel::openHistoryDetail,
                        onOpenLibraryCard = viewModel::onCardClick,
                        onCreatePlaylist = { title -> viewModel.createPlaylist(title) },
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectAudioQuality = viewModel::setAudioQuality,
                        onToggleSongVersionsOnly = viewModel::setSongVersionsOnly,
                        onOpenHomeRowOrder = viewModel::openRowOrderSheet,
                        onPrewarmClick = viewModel::prewarmEngine,
                        onPlayTrack = viewModel::playTrack,
                    )
                }
            }
        }

        if (!isLoginOpen) {
            // Bottom subtle scrim behind floating overlays for crisp readability
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(170.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.background.copy(alpha = 0.72f),
                                colors.background.copy(alpha = 0.94f),
                            ),
                        ),
                    ),
            )

            // Floating Mini-Player + Floating Capsule Bottom Nav
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                statusMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(OneUiShapes.Pill)
                            .background(colors.primary.copy(alpha = 0.94f))
                            .clickable { viewModel.dismissStatus() }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                        )
                    }
                }

                playerState.errorMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .clip(OneUiShapes.Pill)
                            .background(colors.functionalRed.copy(alpha = 0.92f))
                            .clickable { viewModel.dismissError() }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                        )
                    }
                }

                OneUiMiniPlayer(
                    playerState = playerState,
                    onOpenNowPlaying = viewModel::openNowPlaying,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                )

                Spacer(modifier = Modifier.height(OneUiSpacing.MiniPlayerGapAboveNav))

                OneUiFloatingBottomNav(
                    selectedTab = selectedTab,
                    onSelectTab = viewModel::selectTab,
                )
            }
        }

        // Full-screen animated Now Playing Sheet
        AnimatedVisibility(
            visible = isNowPlayingOpen,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 360, easing = OneUiMotion.SineInOut90),
            ) + fadeIn(tween(220)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 300, easing = OneUiMotion.SineInOut90),
            ) + fadeOut(tween(180)),
        ) {
            val isLiked = if (accountState.isSignedIn && !playerState.isPreviewTrack) {
                playerState.currentTrack.id in accountState.library.likedSongIds
            } else {
                preferences.likedTracks.any { it.id == playerState.currentTrack.id }
            }
            val isDisliked = playerState.currentTrack.id in dislikedIds
            NowPlayingSheet(
                playerState = playerState,
                isLiked = isLiked,
                isDisliked = isDisliked,
                isSignedIn = accountState.isSignedIn,
                playlists = accountState.library.playlists,
                onDismiss = viewModel::closeNowPlaying,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onSeekTo = viewModel::seekTo,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleLike = viewModel::toggleLikeCurrent,
                onToggleDislike = viewModel::dislikeCurrentTrack,
                onAddToPlaylist = viewModel::addTrackToPlaylist,
                onCreatePlaylistWithTrack = { title, track -> viewModel.createPlaylist(title, track.id) },
                onSelectQueueTrack = { track -> viewModel.playTrack(track, playerState.queue) },
            )
        }

        if (isRowOrderSheetOpen) {
            val orderedRows = HomeRowOrganizer.orderedRows(
                feed = homeState.feed,
                mode = preferences.homeRowOrderMode,
                manualOrder = preferences.homeRowOrder,
                songVersionsOnly = preferences.songVersionsOnly,
            )
            HomeRowOrderSheet(
                mode = preferences.homeRowOrderMode,
                rows = orderedRows,
                onSelectMode = viewModel::setHomeRowOrderMode,
                onMoveRow = viewModel::moveHomeRow,
                onResetOrder = viewModel::resetHomeRowOrder,
                onDismiss = viewModel::closeRowOrderSheet,
            )
        }
    }
}
