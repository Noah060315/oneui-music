package com.noah060315.oneuimusic.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.HomeRowOrganizer
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.PlaylistIdNormalizer
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.HomeRowOrderSheet
import com.noah060315.oneuimusic.ui.components.LocalSamsungBlurConfig
import com.noah060315.oneuimusic.ui.components.LocalSamsungBlurStatusCallback
import com.noah060315.oneuimusic.ui.components.MainTab
import com.noah060315.oneuimusic.ui.components.MiniPlayerMetrics
import com.noah060315.oneuimusic.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.ui.components.OneUiArtistPickerSheet
import com.noah060315.oneuimusic.ui.components.OneUiDialog
import com.noah060315.oneuimusic.ui.components.OneUiFloatingBottomNav
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiMediaContextMenu
import com.noah060315.oneuimusic.ui.components.OneUiMiniPlayer
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.OneUiTextField
import com.noah060315.oneuimusic.ui.components.SamsungBlurApi
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.screens.ArtistScreen
import com.noah060315.oneuimusic.ui.screens.DetailScreen
import com.noah060315.oneuimusic.ui.screens.DiscoverScreen
import com.noah060315.oneuimusic.ui.screens.HomeScreen
import com.noah060315.oneuimusic.ui.screens.MenuScreen
import com.noah060315.oneuimusic.ui.screens.NowPlayingMetrics
import com.noah060315.oneuimusic.ui.screens.NowPlayingSheet
import com.noah060315.oneuimusic.ui.screens.SearchScreen
import com.noah060315.oneuimusic.ui.screens.SettingsScreen
import com.noah060315.oneuimusic.ui.screens.WebViewLoginScreen
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.viewmodel.MainViewModel
import com.noah060315.oneuimusic.ui.viewmodel.MediaContextTarget
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    openQueueRequested: Boolean = false,
    onOpenQueueHandled: () -> Unit = {},
) {
    val colors = OneUiTheme.colors
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isSearchOpen by viewModel.isSearchOpen.collectAsStateWithLifecycle()
    val isLoginOpen by viewModel.isLoginOpen.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val artistState by viewModel.artistState.collectAsStateWithLifecycle()
    val contextMenuTarget by viewModel.contextMenuTarget.collectAsStateWithLifecycle()
    val artistPickerArtists by viewModel.artistPickerArtists.collectAsStateWithLifecycle()
    val playlistPickerTrack by viewModel.playlistPickerTrack.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val dislikedIds by viewModel.dislikedIds.collectAsStateWithLifecycle()
    val isRowOrderSheetOpen by viewModel.isRowOrderSheetOpen.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val localLibraryState by viewModel.localLibraryState.collectAsStateWithLifecycle()
    val localIndexedTrackCount by viewModel.localIndexedTrackCount.collectAsStateWithLifecycle()
    val isRescanningLocalIndex by viewModel.isRescanningLocalIndex.collectAsStateWithLifecycle()
    var blurStatus by remember { mutableStateOf(SamsungBlurApi.initialStatus()) }
    var newGlobalPlaylistName by remember { mutableStateOf("") }

    var pendingOpenOffline by remember { mutableStateOf(false) }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val shouldOpen = pendingOpenOffline
        pendingOpenOffline = false
        viewModel.onLocalAudioPermissionResult(granted = granted, openLibraryAfter = shouldOpen)
    }
    val openOfflineLibraryWithPermission: () -> Unit = {
        if (localLibraryState.hasPermission) {
            viewModel.openOfflineLibrary()
        } else {
            pendingOpenOffline = true
            audioPermissionLauncher.launch(LocalMusicRepository.requiredPermission())
        }
    }

    BackHandler(
        enabled = contextMenuTarget != null ||
            artistPickerArtists != null ||
            playlistPickerTrack != null ||
            isNowPlayingOpen ||
            isLoginOpen ||
            artistState.isVisible ||
            detailState.isVisible ||
            isSearchOpen ||
            isSettingsOpen ||
            selectedTab != MainTab.HOME,
    ) {
        when {
            contextMenuTarget != null -> viewModel.closeContextMenu()
            artistPickerArtists != null -> viewModel.dismissArtistPicker()
            playlistPickerTrack != null -> {
                newGlobalPlaylistName = ""
                viewModel.dismissPlaylistPicker()
            }
            isNowPlayingOpen -> viewModel.closeNowPlaying()
            isLoginOpen -> viewModel.closeLogin()
            artistState.isVisible -> viewModel.closeArtist()
            detailState.isVisible -> viewModel.closeDetail()
            isSearchOpen -> viewModel.closeSearch()
            isSettingsOpen -> viewModel.closeSettings()
            selectedTab != MainTab.HOME -> viewModel.selectTab(MainTab.HOME)
        }
    }

    val isSubScreen = isLoginOpen || isSettingsOpen || artistState.isVisible || detailState.isVisible || isSearchOpen
    val showBottomNav = !isSubScreen
    val hasMiniPlayer = !isLoginOpen && playerState.currentTrack != null

    val activeDestination = when {
        isLoginOpen -> MainDestination.LOGIN
        isSettingsOpen -> MainDestination.SETTINGS
        artistState.isVisible -> MainDestination.ARTIST
        detailState.isVisible -> MainDestination.DETAIL
        isSearchOpen -> MainDestination.SEARCH
        else -> MainDestination.TABS
    }
    var lastArtistState by remember { mutableStateOf(artistState) }
    var lastDetailState by remember { mutableStateOf(detailState) }
    if (artistState.isVisible) lastArtistState = artistState
    if (detailState.isVisible) lastDetailState = detailState

    CompositionLocalProvider(
        LocalSamsungBlurConfig provides preferences.blurConfig,
        LocalSamsungBlurStatusCallback provides { blurStatus = it },
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            // Active Top-Level Screen or Overlay with One UI window push/pop & modal transitions
            AnimatedContent(
                targetState = activeDestination,
                transitionSpec = {
                    val pushSpec = tween<IntOffset>(
                        durationMillis = OneUiMotion.StandardTransitionDurationMs,
                        easing = OneUiMotion.StandardEasing,
                    )
                    val fadeInSpec = tween<Float>(240, easing = OneUiMotion.StandardEasing)
                    val fadeOutSpec = tween<Float>(190, easing = OneUiMotion.StandardEasing)
                    val scaleSpec = tween<Float>(
                        durationMillis = OneUiMotion.StandardTransitionDurationMs,
                        easing = OneUiMotion.StandardEasing,
                    )
                    val enteringModal = targetState == MainDestination.LOGIN || targetState == MainDestination.SEARCH
                    val exitingModal = initialState == MainDestination.LOGIN || initialState == MainDestination.SEARCH
                    when {
                        enteringModal -> {
                            (slideInVertically(pushSpec) { it / 12 } +
                                scaleIn(scaleSpec, initialScale = 0.97f) +
                                fadeIn(fadeInSpec)) togetherWith
                                (scaleOut(scaleSpec, targetScale = 0.96f) + fadeOut(fadeOutSpec))
                        }
                        exitingModal -> {
                            (scaleIn(scaleSpec, initialScale = 0.96f) + fadeIn(fadeInSpec)) togetherWith
                                (slideOutVertically(pushSpec) { it / 12 } +
                                    scaleOut(scaleSpec, targetScale = 0.97f) +
                                    fadeOut(fadeOutSpec))
                        }
                        targetState.rank > initialState.rank -> {
                            (slideInHorizontally(pushSpec) { it / 4 } + fadeIn(fadeInSpec)) togetherWith
                                (slideOutHorizontally(pushSpec) { -it / 8 } + fadeOut(fadeOutSpec))
                        }
                        else -> {
                            (slideInHorizontally(pushSpec) { -it / 8 } + fadeIn(fadeInSpec)) togetherWith
                                (slideOutHorizontally(pushSpec) { it / 4 } + fadeOut(fadeOutSpec))
                        }
                    }
                },
                label = "mainWindowTransition",
                modifier = Modifier.fillMaxSize(),
            ) { destination ->
                when (destination) {
                    MainDestination.LOGIN -> WebViewLoginScreen(
                        isAuthenticating = accountState.isAuthenticating,
                        errorMessage = accountState.errorMessage,
                        onSignedIn = viewModel::onGoogleSignedIn,
                        onBackClick = viewModel::closeLogin,
                    )
                    MainDestination.SETTINGS -> SettingsScreen(
                        preferences = preferences,
                        accountState = accountState,
                        currentTrack = playerState.currentTrack,
                        blurStatus = blurStatus,
                        audioEffectsStatus = playerState.audioEffectsStatus,
                        hasMiniPlayer = hasMiniPlayer,
                        localIndexedTrackCount = localIndexedTrackCount,
                        isRescanningLocalIndex = isRescanningLocalIndex,
                        onBackClick = viewModel::closeSettings,
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectAudioQuality = viewModel::setAudioQuality,
                        onToggleSongVersionsOnly = viewModel::setSongVersionsOnly,
                        onToggleAutoplay = viewModel::setAutoplayEnabled,
                        onToggleBackgroundPlayback = viewModel::setBackgroundPlaybackEnabled,
                        onToggleLockScreenPlayer = viewModel::setLockScreenPlayerEnabled,
                        onUpdateAudioEffects = viewModel::setAudioEffectsConfig,
                        onToggleLocalResolver = viewModel::setEnableLocalResolver,
                        onSelectPreferredFormatTier = viewModel::setPreferredFormatTier,
                        onSelectFallbackFormatTier = viewModel::setFallbackFormatTier,
                        onToggleSyncLocalPlays = viewModel::setSyncLocalPlaysToYouTube,
                        onRescanLocalLibrary = viewModel::rescanLocalIndex,
                        onOpenHomeRowOrder = viewModel::openRowOrderSheet,
                        onUpdateBlurConfig = viewModel::setBlurConfig,
                        onResetBlurConfig = viewModel::resetBlurConfig,
                        onPrewarmClick = viewModel::prewarmEngine,
                        onStatusFeedback = viewModel::showStatusMessage,
                    )
                    MainDestination.ARTIST -> {
                        val shownArtist = if (artistState.isVisible) artistState else lastArtistState
                        val artistBottomPadding = rememberOneUiBottomContentPadding(
                            showBottomNav = false,
                            hasMiniPlayer = hasMiniPlayer,
                        )
                        val artistBrowseId = shownArtist.data?.browseId
                        ArtistScreen(
                            state = shownArtist,
                            isSubscribed = artistBrowseId != null && artistBrowseId in accountState.library.subscribedArtistIds,
                            currentTrackId = playerState.currentTrack?.id,
                            isPlaying = playerState.isPlaying,
                            bottomPadding = artistBottomPadding,
                            onBack = viewModel::closeArtist,
                            onSearch = {
                                viewModel.closeArtist()
                                viewModel.openSearch()
                            },
                            onPlayTrack = { track, queue -> viewModel.playTrack(track, queue) },
                            onPlayShuffled = { tracks -> viewModel.playShuffled(tracks) },
                            onToggleSubscribe = { page -> viewModel.toggleSubscribeArtist(page.browseId, page.name) },
                            onCardClick = viewModel::onCardClick,
                            onCardLongPress = viewModel::openCardContextMenu,
                            onTrackLongPress = viewModel::openTrackContextMenu,
                            onArtistClick = viewModel::openArtist,
                            onSeeAllPopular = { page ->
                                val moreId = page.popularMoreBrowseId
                                if (!moreId.isNullOrBlank()) {
                                    viewModel.onSectionMoreClick(
                                        "${page.name} • Popular",
                                        emptyList(),
                                        moreId,
                                        page.popularMoreParams,
                                    )
                                } else {
                                    viewModel.showStatusMessage("Showing top tracks for ${page.name}")
                                }
                            },
                        )
                    }
                    MainDestination.DETAIL -> {
                        val shownDetail = if (detailState.isVisible) detailState else lastDetailState
                        val detailId = shownDetail.data?.id?.removePrefix("VL")
                        val playbackPlaylistId = detailId?.takeIf {
                            shownDetail.data?.kind == MediaKind.PLAYLIST &&
                                !it.startsWith("section_") &&
                                it != "local_liked" &&
                                it != "history" &&
                                it != "offline_local"
                        }
                        DetailScreen(
                            detail = shownDetail.data,
                            isLoading = shownDetail.isLoading,
                            errorMessage = shownDetail.errorMessage,
                            currentPlayingTrackId = playerState.currentTrack?.id,
                            isSignedIn = accountState.isSignedIn,
                            isSavedPlaylist = detailId != null && detailId in accountState.library.savedPlaylistIds,
                            isSubscribedArtist = detailId != null && detailId in accountState.library.subscribedArtistIds,
                            hasMiniPlayer = hasMiniPlayer,
                            onBackClick = viewModel::closeDetail,
                            onPlayAll = { tracks ->
                                if (playbackPlaylistId != null && shownDetail.data?.hasMore == true) {
                                    viewModel.playPlaylistImmediate(playbackPlaylistId, shuffle = false)
                                } else if (tracks.isNotEmpty()) {
                                    viewModel.playTrack(tracks.first(), tracks, playbackPlaylistId)
                                }
                            },
                            onShufflePlay = { tracks ->
                                if (playbackPlaylistId != null && shownDetail.data?.hasMore == true) {
                                    viewModel.playPlaylistImmediate(playbackPlaylistId, shuffle = true)
                                } else {
                                    viewModel.playShuffled(tracks, playbackPlaylistId)
                                }
                            },
                            onTrackClick = { track, queue -> viewModel.playTrack(track, queue, playbackPlaylistId) },
                            onToggleSavePlaylist = viewModel::toggleSaveDetailPlaylist,
                            onToggleSubscribeArtist = viewModel::toggleSubscribeDetailArtist,
                            onRenamePlaylist = viewModel::renameCurrentPlaylist,
                            onDeletePlaylist = viewModel::deleteCurrentPlaylist,
                            onRemoveTrack = viewModel::removeTrackFromCurrentPlaylist,
                            onLoadMore = viewModel::loadMoreDetailTracks,
                            onTrackLongPress = viewModel::openTrackContextMenu,
                            onArtistClick = viewModel::openArtist,
                        )
                    }
                    MainDestination.SEARCH -> SearchScreen(
                        query = searchState.query,
                        selectedFilter = searchState.selectedFilter,
                        results = searchState.results,
                        isLoading = searchState.isLoading,
                        errorMessage = searchState.errorMessage,
                        currentPlayingTrackId = playerState.currentTrack?.id,
                        isPlaying = playerState.isPlaying,
                        hasMiniPlayer = hasMiniPlayer,
                        onQueryChange = viewModel::onSearchQueryChange,
                        onSubmitSearch = viewModel::submitSearch,
                        onSelectFilter = viewModel::selectSearchFilter,
                        onResultClick = viewModel::onCardClick,
                        onPlayResult = viewModel::playCard,
                        onResultLongPress = viewModel::openCardContextMenu,
                        onArtistClick = viewModel::openArtist,
                        onBackClick = viewModel::closeSearch,
                    )
                    MainDestination.TABS -> AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            val slideSpec = tween<IntOffset>(240, easing = OneUiMotion.StandardEasing)
                            (slideInHorizontally(slideSpec) { dir * (it / 14) } +
                                fadeIn(tween(220, easing = OneUiMotion.StandardEasing))) togetherWith
                                (slideOutHorizontally(slideSpec) { -dir * (it / 14) } +
                                    fadeOut(tween(150, easing = OneUiMotion.StandardEasing)))
                        },
                        label = "mainTabTransition",
                    ) { tab ->
                        when (tab) {
                        MainTab.HOME -> HomeScreen(
                            feed = homeState.feed,
                            selectedChipId = homeState.selectedChipId,
                            isRefreshing = homeState.isRefreshing,
                            isOnline = isOnline,
                            currentPlayingTrackId = playerState.currentTrack?.id,
                            isPlaying = playerState.isPlaying,
                            hasMiniPlayer = hasMiniPlayer,
                            songVersionsOnly = preferences.songVersionsOnly,
                            homeRowOrderMode = preferences.homeRowOrderMode,
                            homeRowOrder = preferences.homeRowOrder,
                            hiddenHomeRows = preferences.hiddenHomeRows,
                            onSearchClick = { viewModel.openSearch() },
                            onOpenRowOrder = viewModel::openRowOrderSheet,
                            onOpenOfflineLibrary = openOfflineLibraryWithPermission,
                            onBannerClick = viewModel::onBannerClick,
                            onChipClick = { chip -> viewModel.refreshHome(chip) },
                            onCardClick = viewModel::onCardClick,
                            onPlayCard = viewModel::playCard,
                            onCardLongPress = viewModel::openCardContextMenu,
                            onArtistClick = viewModel::openArtist,
                            onSectionMoreClick = viewModel::onSectionMoreClick,
                            onRefresh = { viewModel.refreshHome(forceRefresh = true) },
                            onLoadMore = viewModel::loadMoreHome,
                        )
                        MainTab.DISCOVER -> DiscoverScreen(
                            feed = discoverState.feed,
                            isLoading = discoverState.isLoading,
                            isOnline = isOnline,
                            currentPlayingTrackId = playerState.currentTrack?.id,
                            isPlaying = playerState.isPlaying,
                            hasMiniPlayer = hasMiniPlayer,
                            onSearchClick = { viewModel.openSearch() },
                            onRetry = viewModel::loadDiscover,
                            onOpenOfflineLibrary = openOfflineLibraryWithPermission,
                            onMoodClick = { mood -> viewModel.openSearch(mood.fallbackSearchQuery ?: mood.title) },
                            onCardClick = viewModel::onCardClick,
                            onPlayCard = viewModel::playCard,
                            onCardLongPress = viewModel::openCardContextMenu,
                            onArtistClick = viewModel::openArtist,
                        )
                        MainTab.MENU -> MenuScreen(
                            preferences = preferences,
                            accountState = accountState,
                            localLibraryState = localLibraryState,
                            hasMiniPlayer = hasMiniPlayer,
                            onSignInClick = viewModel::openLogin,
                            onSignOutClick = viewModel::signOut,
                            onSwitchAccount = viewModel::switchAccount,
                            onRefreshLibrary = viewModel::refreshLibrary,
                            onOpenLikedSongs = viewModel::openLikedSongsDetail,
                            onOpenHistory = viewModel::openHistoryDetail,
                            onOpenOfflineLibrary = openOfflineLibraryWithPermission,
                            onOpenLibraryCard = viewModel::onCardClick,
                            onCardLongPress = viewModel::openCardContextMenu,
                            onCreatePlaylist = { title -> viewModel.createPlaylist(title) },
                            onOpenSettings = viewModel::openSettings,
                        )
                        }
                    }
                }
            }

            val activeTrack = playerState.currentTrack
            val expandProgress = remember { Animatable(0f) }
            val coroutineScope = rememberCoroutineScope()
            var hideOverlayArtwork by remember(activeTrack?.id) { mutableStateOf(false) }
            var openNowPlayingToQueue by remember { mutableStateOf(false) }
            var isUserDraggingSheet by remember { mutableStateOf(false) }

            LaunchedEffect(openQueueRequested, activeTrack?.id) {
                if (openQueueRequested && activeTrack != null) {
                    openNowPlayingToQueue = true
                    hideOverlayArtwork = true
                    viewModel.openNowPlaying()
                    onOpenQueueHandled()
                }
            }

            LaunchedEffect(isNowPlayingOpen, activeTrack?.id, isUserDraggingSheet) {
                if (isUserDraggingSheet) return@LaunchedEffect
                if (activeTrack == null) {
                    expandProgress.snapTo(0f)
                } else if (isNowPlayingOpen) {
                    expandProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 360,
                            easing = OneUiMotion.StandardEasing,
                        ),
                    )
                } else {
                    expandProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 360,
                            easing = OneUiMotion.StandardEasing,
                        ),
                    )
                }
            }

            if (!isLoginOpen) {
                val scrimHeight = when {
                    showBottomNav && hasMiniPlayer -> 170.dp
                    showBottomNav || hasMiniPlayer -> 96.dp
                    else -> 0.dp
                }
                if (scrimHeight > 0.dp) {
                    // Bottom subtle scrim behind floating overlays for crisp readability
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(scrimHeight)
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
                }

                // Floating status/error pills + Floating Capsule Bottom Nav (only on top-level tabs)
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
                            OneUiText(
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
                            OneUiText(
                                text = msg,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                            )
                        }
                    }

                    if (hasMiniPlayer) {
                        val miniClearance = if (showBottomNav) {
                            MiniPlayerMetrics.Height + OneUiSpacing.MiniPlayerGapAboveNav
                        } else {
                            MiniPlayerMetrics.Height + 4.dp
                        }
                        Spacer(modifier = Modifier.height(miniClearance))
                    }

                    if (showBottomNav) {
                        OneUiFloatingBottomNav(
                            selectedTab = selectedTab,
                            onSelectTab = viewModel::selectTab,
                        )
                    }
                }
            }

            // Unified expanding mini-player -> Now Playing morph overlay (rendered above nav capsule)
            if (hasMiniPlayer && activeTrack != null) {
                val density = LocalDensity.current
                val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val statusTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val trackId = activeTrack.id
                val isLiked = if (accountState.isSignedIn) {
                    trackId in accountState.library.likedSongIds
                } else {
                    preferences.likedTracks.any { it.id == trackId }
                }
                val isDisliked = trackId in dislikedIds

                var overlayCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                var miniThumbRect by remember { mutableStateOf<Rect?>(null) }
                var nowPlayingArtRect by remember { mutableStateOf<Rect?>(null) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { overlayCoords = it },
                ) {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val screenWidth = maxWidth
                    val screenHeight = maxHeight
                    val maxWidthPx = with(density) { screenWidth.toPx() }
                    val maxHeightPx = with(density) { screenHeight.toPx() }

                    val collapsedBottom = if (showBottomNav) {
                        maxHeight - navBottomInset - 12.dp -
                            OneUiSpacing.FloatingNavHeight - OneUiSpacing.MiniPlayerGapAboveNav
                    } else {
                        maxHeight - navBottomInset - 12.dp
                    }
                    val collapsedTop = collapsedBottom - MiniPlayerMetrics.Height
                    val collapsedLeft = MiniPlayerMetrics.HorizontalMargin
                    val collapsedWidth = (maxWidth - MiniPlayerMetrics.HorizontalMargin * 2).coerceAtLeast(1.dp)

                    val sheetLeft = lerp(collapsedLeft, 0.dp, p)
                    val sheetTop = lerp(collapsedTop, 0.dp, p)
                    val sheetWidth = lerp(collapsedWidth, maxWidth, p).coerceAtLeast(1.dp)
                    val sheetHeight = lerp(MiniPlayerMetrics.Height, maxHeight, p).coerceAtLeast(1.dp)
                    val sheetCorner = lerp(MiniPlayerMetrics.CornerRadius, 0.dp, p).coerceAtLeast(0.dp)
                    val sheetShape = RoundedCornerShape(sheetCorner)
                    val blurRadius = lerp(36.dp, 76.dp, p)
                    val scrimAlpha = 0.28f + (0.48f - 0.28f) * p
                    val bottomScrimExtra = -0.18f * p
                    val topScrimExtra = 0.36f * p
                    val sheetLeftPx = with(density) { sheetLeft.toPx() }
                    val sheetTopPx = with(density) { sheetTop.toPx() }

                    // Underlying dimmed scrim when expanding / expanded
                    if (p > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = p * 0.54f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { if (isNowPlayingOpen) viewModel.closeNowPlaying() },
                                ),
                        )
                    }

                    // Continuous blurred sheet container expanding from mini-player dock to edge-to-edge
                    val rimAlpha = (1f - p / 0.35f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(sheetLeftPx.roundToInt(), sheetTopPx.roundToInt()) }
                            .size(width = sheetWidth, height = sheetHeight)
                            .clip(sheetShape)
                            .then(
                                if (rimAlpha > 0.01f) {
                                    Modifier.border(
                                        width = 0.75.dp,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                colors.floatingBorderTop.copy(alpha = colors.floatingBorderTop.alpha * rimAlpha),
                                                colors.floatingBorderBottom.copy(alpha = colors.floatingBorderBottom.alpha * rimAlpha),
                                            ),
                                        ),
                                        shape = sheetShape,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        NativeBlurredCoverBackdrop(
                            imageUrl = activeTrack.thumbnailUrl,
                            title = activeTrack.title,
                            blurRadius = blurRadius,
                            scrimAlpha = scrimAlpha,
                            bottomScrimExtra = bottomScrimExtra,
                            topScrimExtra = topScrimExtra,
                            fluidBottomProgress = p,
                            fluidGlowProgress = 0.72f + 0.28f * p,
                            fluidExpandProgress = p,
                            showFrostedTexture = true,
                            blurConfig = preferences.blurConfig,
                            cornerRadius = sheetCorner,
                            useSamsungBlur = true,
                            modifier = Modifier.fillMaxSize(),
                        )

                        if (p > 0.02f) {
                            val nowPlayingAlpha = ((p - 0.24f) / 0.76f).coerceIn(0f, 1f)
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
                                onToggleAutoplay = viewModel::setAutoplayEnabled,
                                onUpdateAudioEffects = viewModel::setAudioEffectsConfig,
                                onRequestSignIn = viewModel::openLogin,
                                onStatusFeedback = viewModel::showStatusMessage,
                                onAddToPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylistWithTrack = { title, track -> viewModel.createPlaylist(title, track.id) },
                                onSelectQueueTrack = { track -> viewModel.playTrack(track, playerState.queue) },
                                onSelectQueueIndex = viewModel::playQueueIndex,
                                onArtistLineClick = viewModel::openArtistOrPicker,
                                onTrackLongPress = viewModel::openTrackContextMenu,
                                onPlayStreamOnce = viewModel::playStreamOnceForCurrent,
                                onAlwaysStreamCurrent = viewModel::alwaysStreamCurrentTrack,
                                onPinLocalTrack = viewModel::pinLocalTrackForCurrent,
                                onClearLocalOverride = viewModel::clearLocalOverrideForCurrent,
                                onLoadLocalTracks = viewModel::loadIndexedLocalTracks,
                                showBackdrop = false,
                                showArtwork = p >= 0.998f || hideOverlayArtwork,
                                contentAlpha = nowPlayingAlpha,
                                onArtworkSlotPositioned = { coords ->
                                    val root = overlayCoords
                                    if (p >= 0.98f && root != null && root.isAttached && coords.isAttached) {
                                        val box = root.localBoundingBoxOf(coords, clipBounds = false)
                                        val resting = Rect(
                                            left = box.left,
                                            top = box.top - sheetTopPx,
                                            right = box.right,
                                            bottom = box.bottom - sheetTopPx,
                                        )
                                        val prev = nowPlayingArtRect
                                        if (prev == null ||
                                            abs(prev.left - resting.left) > 1f ||
                                            abs(prev.top - resting.top) > 1f ||
                                            abs(prev.width - resting.width) > 1f
                                        ) {
                                            nowPlayingArtRect = resting
                                        }
                                    }
                                },
                                onOverlayArtworkHiddenChanged = { hidden ->
                                    hideOverlayArtwork = hidden
                                },
                                openToQueue = openNowPlayingToQueue,
                                onOpenToQueueConsumed = {
                                    openNowPlayingToQueue = false
                                },
                                onDragStart = {
                                    isUserDraggingSheet = true
                                },
                                onDragDeltaY = { dy ->
                                    val delta = -dy / maxHeightPx.coerceAtLeast(1f)
                                    coroutineScope.launch {
                                        expandProgress.snapTo((expandProgress.value + delta).coerceIn(0f, 1f))
                                    }
                                },
                                onDragEnd = { vy ->
                                    isUserDraggingSheet = false
                                    val shouldDismiss = expandProgress.value < 0.72f || vy > 950f
                                    if (shouldDismiss) {
                                        viewModel.closeNowPlaying()
                                        coroutineScope.launch {
                                            expandProgress.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
                                            )
                                        }
                                    } else {
                                        viewModel.openNowPlaying()
                                        coroutineScope.launch {
                                            expandProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .requiredSize(width = screenWidth, height = screenHeight),
                            )
                        }

                        if (p < 0.55f) {
                            val miniAlpha = (1f - p * 2.8f).coerceIn(0f, 1f)
                            OneUiMiniPlayer(
                                playerState = playerState,
                                onOpenNowPlaying = {
                                    openNowPlayingToQueue = false
                                    viewModel.openNowPlaying()
                                },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipPrevious = viewModel::skipPrevious,
                                onSkipNext = viewModel::skipNext,
                                onOpenQueue = {
                                    openNowPlayingToQueue = true
                                    hideOverlayArtwork = true
                                    viewModel.openNowPlaying()
                                },
                                showBackdrop = false,
                                showThumbnail = p <= 0.002f || hideOverlayArtwork,
                                contentAlpha = miniAlpha,
                                onThumbnailPositioned = { coords ->
                                    val root = overlayCoords
                                    if (p <= 0.01f && root != null && root.isAttached && coords.isAttached) {
                                        val box = root.localBoundingBoxOf(coords, clipBounds = false)
                                        val prev = miniThumbRect
                                        if (prev == null ||
                                            abs(prev.left - box.left) > 1f ||
                                            abs(prev.top - box.top) > 1f
                                        ) {
                                            miniThumbRect = box
                                        }
                                    }
                                },
                                onDragStart = {
                                    isUserDraggingSheet = true
                                    openNowPlayingToQueue = false
                                },
                                onDragDeltaY = { dy ->
                                    val delta = -dy / maxHeightPx.coerceAtLeast(1f)
                                    coroutineScope.launch {
                                        expandProgress.snapTo((expandProgress.value + delta).coerceIn(0f, 1f))
                                    }
                                },
                                onDragEnd = { vy ->
                                    isUserDraggingSheet = false
                                    val shouldOpen = expandProgress.value > 0.24f || vy < -850f
                                    if (shouldOpen) {
                                        viewModel.openNowPlaying()
                                        coroutineScope.launch {
                                            expandProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                                            )
                                        }
                                    } else {
                                        viewModel.closeNowPlaying()
                                        coroutineScope.launch {
                                            expandProgress.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(),
                            )
                        }
                    }

                    // Shared-element morphing artwork gliding smoothly from mini-player to Now Playing
                    if (p > 0.002f && p < 0.998f && !hideOverlayArtwork) {
                        val fallbackMiniLeftPx = with(density) {
                            (collapsedLeft + MiniPlayerMetrics.ThumbnailStartPadding).toPx()
                        }
                        val fallbackMiniTopPx = with(density) {
                            (collapsedTop + (MiniPlayerMetrics.Height - MiniPlayerMetrics.ThumbnailSize) / 2).toPx()
                        }
                        val fallbackMiniSizePx = with(density) { MiniPlayerMetrics.ThumbnailSize.toPx() }
                        val fallbackMini = Rect(
                            left = fallbackMiniLeftPx,
                            top = fallbackMiniTopPx,
                            right = fallbackMiniLeftPx + fallbackMiniSizePx,
                            bottom = fallbackMiniTopPx + fallbackMiniSizePx,
                        )

                        val fallbackArtDp = minOf(maxWidth - 64.dp, NowPlayingMetrics.ArtworkSize).coerceAtLeast(1.dp)
                        val fallbackArtSizePx = with(density) { fallbackArtDp.toPx() }
                        val fallbackArtLeftPx = (maxWidthPx - fallbackArtSizePx) / 2f
                        // Top bar + balanced top flex space + centering inside artwork slot
                        val fallbackArtTopPx = with(density) {
                            statusTopInset.toPx() + 104.dp.toPx()
                        }
                        val fallbackFull = Rect(
                            left = fallbackArtLeftPx,
                            top = fallbackArtTopPx,
                            right = fallbackArtLeftPx + fallbackArtSizePx,
                            bottom = fallbackArtTopPx + fallbackArtSizePx,
                        )

                        val startRect = miniThumbRect ?: fallbackMini
                        val endRect = nowPlayingArtRect ?: fallbackFull

                        val morphedLeft = startRect.left + (endRect.left - startRect.left) * p
                        val morphedTop = startRect.top + (endRect.top - startRect.top) * p
                        val morphedWidth = startRect.width + (endRect.width - startRect.width) * p
                        val morphedHeight = startRect.height + (endRect.height - startRect.height) * p
                        val morphedWidthDp = with(density) { morphedWidth.toDp() }.coerceAtLeast(1.dp)
                        val morphedHeightDp = with(density) { morphedHeight.toDp() }.coerceAtLeast(1.dp)
                        val morphedCorner = lerp(MiniPlayerMetrics.ThumbnailCorner, NowPlayingMetrics.ArtworkCorner, p).coerceAtLeast(0.dp)
                        val targetPlayScale = if (playerState.isPlaying) 1f else NowPlayingMetrics.PausedArtworkScale
                        val morphedScale = 1f + (targetPlayScale - 1f) * p

                        ArtworkCard(
                            imageUrl = activeTrack.thumbnailUrl,
                            title = activeTrack.title,
                            shape = RoundedCornerShape(morphedCorner),
                            labelSize = (9f + 15f * p).sp,
                            modifier = Modifier
                                .offset { IntOffset(morphedLeft.roundToInt(), morphedTop.roundToInt()) }
                                .size(width = morphedWidthDp, height = morphedHeightDp)
                                .graphicsLayer {
                                    scaleX = morphedScale
                                    scaleY = morphedScale
                                },
                        )
                    }
                }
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
                    hiddenRowKeys = preferences.hiddenHomeRows,
                    onSelectMode = viewModel::setHomeRowOrderMode,
                    onMoveRow = viewModel::moveHomeRow,
                    onToggleRowVisibility = viewModel::toggleHomeRowVisibility,
                    onResetOrder = viewModel::resetHomeRowOrder,
                    onDismiss = viewModel::closeRowOrderSheet,
                )
            }

            val menuTarget = contextMenuTarget
            val menuTrackId = when (menuTarget) {
                is MediaContextTarget.TrackTarget -> menuTarget.track.id
                is MediaContextTarget.CardTarget -> menuTarget.item.videoId
                null -> null
            }
            val menuIsLiked = menuTrackId != null && if (accountState.isSignedIn) {
                menuTrackId in accountState.library.likedSongIds
            } else {
                preferences.likedTracks.any { it.id == menuTrackId }
            }
            val menuIsDisliked = menuTrackId != null && menuTrackId in dislikedIds
            val menuPlaylistId = (menuTarget as? MediaContextTarget.CardTarget)?.item?.let { card ->
                PlaylistIdNormalizer.normalizeForBrowse(card.browseId, card.playlistId, card.title)
            }
            val menuIsSaved = menuPlaylistId != null && menuPlaylistId in accountState.library.savedPlaylistIds

            OneUiMediaContextMenu(
                target = menuTarget,
                isLiked = menuIsLiked,
                isDisliked = menuIsDisliked,
                isSavedInLibrary = menuIsSaved,
                onDismiss = viewModel::closeContextMenu,
                onGoToAlbum = viewModel::goToAlbum,
                onGoToArtist = viewModel::openArtistOrPicker,
                onPlayNext = viewModel::playNext,
                onAddToQueue = viewModel::addToQueue,
                onAddToPlaylist = viewModel::openPlaylistPicker,
                onToggleLibrary = {
                    val card = (menuTarget as? MediaContextTarget.CardTarget)?.item
                    if (card != null) {
                        viewModel.toggleSavePlaylistCard(card)
                    }
                },
                onToggleLike = viewModel::toggleLikeTrack,
                onToggleDislike = viewModel::dislikeTrack,
            )

            OneUiArtistPickerSheet(
                artists = artistPickerArtists,
                onSelect = { artist ->
                    viewModel.dismissArtistPicker()
                    viewModel.openArtist(artist)
                },
                onDismiss = viewModel::dismissArtistPicker,
            )

            val pickerTrack = playlistPickerTrack
            if (pickerTrack != null) {
                OneUiDialog(
                    onDismissRequest = {
                        newGlobalPlaylistName = ""
                        viewModel.dismissPlaylistPicker()
                    },
                    title = "Add to playlist",
                    confirmText = if (newGlobalPlaylistName.isNotBlank()) "Create & add" else "Close",
                    onConfirm = {
                        val trimmed = newGlobalPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.createPlaylist(trimmed, pickerTrack.id)
                            newGlobalPlaylistName = ""
                        }
                        viewModel.dismissPlaylistPicker()
                    },
                    dismissText = if (newGlobalPlaylistName.isNotBlank()) "Cancel" else null,
                    onDismissAction = if (newGlobalPlaylistName.isNotBlank()) {
                        {
                            newGlobalPlaylistName = ""
                            viewModel.dismissPlaylistPicker()
                        }
                    } else {
                        null
                    },
                ) {
                    Column {
                        OneUiTextField(
                            value = newGlobalPlaylistName,
                            onValueChange = { newGlobalPlaylistName = it },
                            placeholder = "New playlist name",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (accountState.library.playlists.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            accountState.library.playlists.forEachIndexed { idx, playlist ->
                                val pid = playlist.playlistId ?: playlist.browseId?.removePrefix("VL")
                                if (!pid.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .oneUiRecoilClickable(
                                                scaleDown = OneUiMotion.RecoilListScale,
                                                shape = OneUiShapes.MiniThumb,
                                                onClick = {
                                                    viewModel.addTrackToPlaylist(pid, pickerTrack)
                                                    newGlobalPlaylistName = ""
                                                    viewModel.dismissPlaylistPicker()
                                                },
                                            )
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OneUiIcon(
                                            resId = R.drawable.ic_oui_list_audio,
                                            contentDescription = null,
                                            tint = colors.onSurfaceHigh,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        OneUiText(
                                            text = playlist.title,
                                            color = colors.onSurfaceHighest,
                                            fontSize = 14.5.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    if (idx < accountState.library.playlists.lastIndex) {
                                        OneUiInsetDivider(startInset = 40.dp)
                                    }
                                }
                            }
                        } else if (!accountState.isSignedIn) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OneUiText(
                                text = "Sign in on the Menu tab to sync YouTube Music playlists.",
                                color = colors.onSurfaceLow,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class MainDestination(val rank: Int) {
    TABS(0),
    SEARCH(1),
    DETAIL(2),
    ARTIST(3),
    SETTINGS(4),
    LOGIN(5),
}
