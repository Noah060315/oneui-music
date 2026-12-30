package com.noah060315.oneuimusic.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import com.noah060315.oneuimusic.data.HomeRowOrganizer
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.HomeRowOrderSheet
import com.noah060315.oneuimusic.ui.components.LocalSamsungBlurConfig
import com.noah060315.oneuimusic.ui.components.LocalSamsungBlurStatusCallback
import com.noah060315.oneuimusic.ui.components.MainTab
import com.noah060315.oneuimusic.ui.components.MiniPlayerMetrics
import com.noah060315.oneuimusic.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.ui.components.OneUiFloatingBottomNav
import com.noah060315.oneuimusic.ui.components.OneUiMiniPlayer
import com.noah060315.oneuimusic.ui.components.SamsungBlurApi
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
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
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
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val dislikedIds by viewModel.dislikedIds.collectAsStateWithLifecycle()
    val isRowOrderSheetOpen by viewModel.isRowOrderSheetOpen.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val localLibraryState by viewModel.localLibraryState.collectAsStateWithLifecycle()
    var blurStatus by remember { mutableStateOf(SamsungBlurApi.initialStatus()) }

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
        enabled = isNowPlayingOpen || isLoginOpen || detailState.isVisible || isSearchOpen || isSettingsOpen || selectedTab != MainTab.HOME,
    ) {
        when {
            isNowPlayingOpen -> viewModel.closeNowPlaying()
            isLoginOpen -> viewModel.closeLogin()
            detailState.isVisible -> viewModel.closeDetail()
            isSearchOpen -> viewModel.closeSearch()
            isSettingsOpen -> viewModel.closeSettings()
            selectedTab != MainTab.HOME -> viewModel.selectTab(MainTab.HOME)
        }
    }

    CompositionLocalProvider(
        LocalSamsungBlurConfig provides preferences.blurConfig,
        LocalSamsungBlurStatusCallback provides { blurStatus = it },
    ) {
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
                isSettingsOpen -> SettingsScreen(
                    preferences = preferences,
                    accountState = accountState,
                    currentTrack = playerState.currentTrack,
                    blurStatus = blurStatus,
                    onBackClick = viewModel::closeSettings,
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectAudioQuality = viewModel::setAudioQuality,
                    onToggleSongVersionsOnly = viewModel::setSongVersionsOnly,
                    onOpenHomeRowOrder = viewModel::openRowOrderSheet,
                    onUpdateBlurConfig = viewModel::setBlurConfig,
                    onResetBlurConfig = viewModel::resetBlurConfig,
                    onPrewarmClick = viewModel::prewarmEngine,
                )
                detailState.isVisible -> {
                val detailId = detailState.data?.id?.removePrefix("VL")
                val playbackPlaylistId = detailId?.takeIf {
                    detailState.data?.kind == MediaKind.PLAYLIST &&
                        !it.startsWith("section_") &&
                        it != "local_liked" &&
                        it != "history" &&
                        it != "offline_local"
                }
                DetailScreen(
                    detail = detailState.data,
                    isLoading = detailState.isLoading,
                    errorMessage = detailState.errorMessage,
                    currentPlayingTrackId = playerState.currentTrack?.id,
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
                currentPlayingTrackId = playerState.currentTrack?.id,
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
                        isOnline = isOnline,
                        currentPlayingTrackId = playerState.currentTrack?.id,
                        isPlaying = playerState.isPlaying,
                        songVersionsOnly = preferences.songVersionsOnly,
                        homeRowOrderMode = preferences.homeRowOrderMode,
                        homeRowOrder = preferences.homeRowOrder,
                        onSearchClick = { viewModel.openSearch() },
                        onOpenRowOrder = viewModel::openRowOrderSheet,
                        onOpenOfflineLibrary = openOfflineLibraryWithPermission,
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
                        isOnline = isOnline,
                        currentPlayingTrackId = playerState.currentTrack?.id,
                        isPlaying = playerState.isPlaying,
                        onSearchClick = { viewModel.openSearch() },
                        onRetry = viewModel::loadDiscover,
                        onOpenOfflineLibrary = openOfflineLibraryWithPermission,
                        onMoodClick = { mood -> viewModel.openSearch(mood.fallbackSearchQuery ?: mood.title) },
                        onCardClick = viewModel::onCardClick,
                        onPlayCard = viewModel::playCard,
                    )
                    MainTab.MENU -> MenuScreen(
                        preferences = preferences,
                        accountState = accountState,
                        localLibraryState = localLibraryState,
                        onSignInClick = viewModel::openLogin,
                        onSignOutClick = viewModel::signOut,
                        onSwitchAccount = viewModel::switchAccount,
                        onRefreshLibrary = viewModel::refreshLibrary,
                        onOpenLikedSongs = viewModel::openLikedSongsDetail,
                        onOpenHistory = viewModel::openHistoryDetail,
                        onOpenOfflineLibrary = openOfflineLibraryWithPermission,
                        onOpenLibraryCard = viewModel::onCardClick,
                        onCreatePlaylist = { title -> viewModel.createPlaylist(title) },
                        onOpenSettings = viewModel::openSettings,
                    )
                }
            }
        }

        val activeTrack = playerState.currentTrack
        val expandProgress = remember { Animatable(0f) }
        val coroutineScope = rememberCoroutineScope()
        var hideOverlayArtwork by remember(activeTrack?.id) { mutableStateOf(false) }
        var openNowPlayingToQueue by remember { mutableStateOf(false) }

        LaunchedEffect(isNowPlayingOpen, activeTrack?.id) {
            if (activeTrack == null) {
                expandProgress.snapTo(0f)
            } else if (isNowPlayingOpen) {
                expandProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 420,
                        easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f),
                    ),
                )
            } else {
                expandProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 360,
                        easing = CubicBezierEasing(0.32f, 0.0f, 0.2f, 1.0f),
                    ),
                )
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

            // Floating status/error pills + Floating Capsule Bottom Nav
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

                if (activeTrack != null) {
                    Spacer(modifier = Modifier.height(MiniPlayerMetrics.Height + OneUiSpacing.MiniPlayerGapAboveNav))
                }

                OneUiFloatingBottomNav(
                    selectedTab = selectedTab,
                    onSelectTab = viewModel::selectTab,
                )
            }
        }

        // Unified expanding mini-player -> Now Playing morph overlay (rendered above nav capsule)
        if (!isLoginOpen && activeTrack != null) {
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

                val collapsedBottom = maxHeight - navBottomInset - 12.dp -
                    OneUiSpacing.FloatingNavHeight - OneUiSpacing.MiniPlayerGapAboveNav
                val collapsedTop = collapsedBottom - MiniPlayerMetrics.Height
                val collapsedLeft = MiniPlayerMetrics.HorizontalMargin
                val collapsedWidth = (maxWidth - MiniPlayerMetrics.HorizontalMargin * 2).coerceAtLeast(1.dp)

                val sheetLeft = lerp(collapsedLeft, 0.dp, p)
                val sheetTop = lerp(collapsedTop, 0.dp, p)
                val sheetWidth = lerp(collapsedWidth, maxWidth, p)
                val sheetHeight = lerp(MiniPlayerMetrics.Height, maxHeight, p)
                val sheetCorner = lerp(MiniPlayerMetrics.CornerRadius, 0.dp, p)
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
                Box(
                    modifier = Modifier
                        .offset { IntOffset(sheetLeftPx.roundToInt(), sheetTopPx.roundToInt()) }
                        .size(width = sheetWidth, height = sheetHeight)
                        .clip(sheetShape)
                        .then(
                            if (p < 0.98f) {
                                Modifier.border(
                                    width = 0.6.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            colors.floatingBorderTop.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                                            colors.floatingBorderBottom.copy(alpha = (1f - p).coerceIn(0f, 1f)),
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
                        showFrostedTexture = true,
                        blurConfig = preferences.blurConfig,
                        cornerRadius = sheetCorner,
                        useSamsungBlur = true,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (p > 0.02f) {
                        val nowPlayingAlpha = ((p - 0.28f) / 0.72f).coerceIn(0f, 1f)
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
                            showBackdrop = false,
                            showArtwork = p >= 0.995f || hideOverlayArtwork,
                            contentAlpha = nowPlayingAlpha,
                            onArtworkSlotPositioned = { coords ->
                                val root = overlayCoords
                                if (root != null && root.isAttached && coords.isAttached) {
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
                            onDragDeltaY = { dy ->
                                val delta = -dy / maxHeightPx.coerceAtLeast(1f)
                                coroutineScope.launch {
                                    expandProgress.snapTo((expandProgress.value + delta).coerceIn(0f, 1f))
                                }
                            },
                            onDragEnd = { vy ->
                                val shouldDismiss = expandProgress.value < 0.65f || vy > 1100f
                                if (shouldDismiss) {
                                    if (isNowPlayingOpen) {
                                        viewModel.closeNowPlaying()
                                    } else {
                                        coroutineScope.launch {
                                            expandProgress.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 360f))
                                        }
                                    }
                                } else {
                                    coroutineScope.launch {
                                        expandProgress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 320f))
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
                            showThumbnail = p <= 0.005f || hideOverlayArtwork,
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
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(),
                        )
                    }
                }

                // Shared-element morphing artwork gliding smoothly from mini-player to Now Playing
                if (p > 0.005f && p < 0.995f && !hideOverlayArtwork) {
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

                    val fallbackArtDp = minOf(maxWidth - 44.dp, NowPlayingMetrics.ArtworkSize)
                    val fallbackArtSizePx = with(density) { fallbackArtDp.toPx() }
                    val fallbackArtLeftPx = (maxWidthPx - fallbackArtSizePx) / 2f
                    val fallbackArtTopPx = with(density) {
                        statusTopInset.toPx() + 92.dp.toPx()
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
                    val morphedWidthDp = with(density) { morphedWidth.toDp() }
                    val morphedHeightDp = with(density) { morphedHeight.toDp() }
                    val morphedCorner = lerp(MiniPlayerMetrics.ThumbnailCorner, NowPlayingMetrics.ArtworkCorner, p)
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
                onSelectMode = viewModel::setHomeRowOrderMode,
                onMoveRow = viewModel::moveHomeRow,
                onResetOrder = viewModel::resetHomeRowOrder,
                onDismiss = viewModel::closeRowOrderSheet,
            )
        }
        }
    }
}
