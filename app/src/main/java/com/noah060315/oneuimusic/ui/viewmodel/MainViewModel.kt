package com.noah060315.oneuimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.metrolist.innertubex.pages.SearchFilter
import com.noah060315.oneuimusic.data.FeedCacheStore
import com.noah060315.oneuimusic.data.HomeRowOrganizer
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.LocalLibraryState
import com.noah060315.oneuimusic.data.LocalMusicRepository
import com.noah060315.oneuimusic.data.MusicMapper
import com.noah060315.oneuimusic.data.NetworkMonitor
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.data.model.AccountOption
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.DetailPageData
import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.player.MusicPlayerController
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.MainTab
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val feed: HomeFeedData = HomeFeedData.empty(),
    val selectedChipId: String = "",
    val isRefreshing: Boolean = false,
)

data class DiscoverUiState(
    val feed: DiscoverFeedData = DiscoverFeedData.empty(),
    val isLoading: Boolean = false,
)

data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter? = null,
    val results: List<MediaCardItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class DetailUiState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val data: DetailPageData? = null,
    val errorMessage: String? = null,
)

class MainViewModel(
    private val repository: InnerTubeMusicRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val playerController: MusicPlayerController,
    private val feedCacheStore: FeedCacheStore,
    private val networkMonitor: NetworkMonitor,
    private val localMusicRepository: LocalMusicRepository,
) : ViewModel() {

    val playerState: StateFlow<PlayerUiState> = playerController.state
    val accountState: StateFlow<AccountState> = repository.accountState
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val localLibraryState: StateFlow<LocalLibraryState> = localMusicRepository.state

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    private fun normalizeHomeFeed(raw: HomeFeedData): HomeFeedData {
        val chips = MusicMapper.ensureForYouFirst(raw.chips)
        val hasSpotlightBanners = raw.banners.any { it.featuredItem != null && it.kicker.isNotBlank() }
        val banners = if (raw.banners.isEmpty() || !hasSpotlightBanners) {
            MusicMapper.buildHeroBanners(
                quickPicks = raw.quickPicks,
                listenAgain = raw.listenAgain,
                mixedForYou = raw.mixedForYou,
                extraSections = raw.extraSections,
            ).ifEmpty { raw.banners }
        } else {
            raw.banners
        }
        return raw.copy(chips = chips, banners = banners)
    }

    private fun defaultChipId(chips: List<MoodChip>): String =
        chips.firstOrNull { it.id == MusicMapper.FOR_YOU_CHIP_ID }?.id
            ?: chips.firstOrNull()?.id
            ?: MusicMapper.FOR_YOU_CHIP_ID

    private val initialHomeCache: HomeFeedData = normalizeHomeFeed(feedCacheStore.loadHome() ?: HomeFeedData.empty())
    private val initialDiscoverCache: DiscoverFeedData = feedCacheStore.loadDiscover() ?: DiscoverFeedData.empty()

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _isLoginOpen = MutableStateFlow(false)
    val isLoginOpen: StateFlow<Boolean> = _isLoginOpen.asStateFlow()

    private val _isNowPlayingOpen = MutableStateFlow(false)
    val isNowPlayingOpen: StateFlow<Boolean> = _isNowPlayingOpen.asStateFlow()

    private val _homeState = MutableStateFlow(
        HomeUiState(
            feed = initialHomeCache,
            selectedChipId = defaultChipId(initialHomeCache.chips),
            isRefreshing = false,
        ),
    )
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _discoverState = MutableStateFlow(
        DiscoverUiState(
            feed = initialDiscoverCache,
            isLoading = false,
        ),
    )
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _dislikedIds = MutableStateFlow<Set<String>>(emptySet())
    val dislikedIds: StateFlow<Set<String>> = _dislikedIds.asStateFlow()

    private val _isRowOrderSheetOpen = MutableStateFlow(false)
    val isRowOrderSheetOpen: StateFlow<Boolean> = _isRowOrderSheetOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private var searchJob: Job? = null
    private var statusJob: Job? = null
    private var loadMoreHomeJob: Job? = null
    private var discoverLoaded = false

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _dislikedIds.value = prefs.dislikedTrackIds
            }
        }
        if (networkMonitor.isOnline.value) {
            refreshHome()
            if (repository.accountState.value.isSignedIn) {
                viewModelScope.launch {
                    repository.refreshAccountIfSignedIn()
                }
            }
        }
        viewModelScope.launch {
            localMusicRepository.refresh()
        }
        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                if (online && !wasOnline) {
                    if (!_homeState.value.feed.hasContent || !_homeState.value.feed.isLive) {
                        refreshHome()
                    }
                    if (_selectedTab.value == MainTab.DISCOVER && !discoverLoaded) {
                        loadDiscover()
                    }
                }
                wasOnline = online
            }
        }
    }

    private fun showStatus(message: String) {
        statusJob?.cancel()
        _statusMessage.value = message
        statusJob = viewModelScope.launch {
            delay(2_600L)
            _statusMessage.value = null
        }
    }

    fun dismissStatus() {
        statusJob?.cancel()
        _statusMessage.value = null
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _isSearchOpen.value = false
        _isLoginOpen.value = false
        _isSettingsOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        if (tab == MainTab.DISCOVER && !discoverLoaded) {
            loadDiscover()
        }
    }

    fun openLogin() {
        _isNowPlayingOpen.value = false
        _isSearchOpen.value = false
        _isSettingsOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        _isLoginOpen.value = true
    }

    fun closeLogin() {
        _isLoginOpen.value = false
    }

    fun onGoogleSignedIn(
        cookie: String,
        visitorData: String?,
        dataSyncId: String?,
        authUser: String,
    ) {
        viewModelScope.launch {
            val result = repository.signInWithCookies(cookie, visitorData, dataSyncId, authUser)
            result.onSuccess { profile ->
                _isLoginOpen.value = false
                showStatus("Signed in as ${profile.name}")
                refreshHome()
                repository.loadAccountLibrary()
            }.onFailure { err ->
                showStatus(err.message ?: "Sign-in failed")
            }
        }
    }

    fun switchAccount(option: AccountOption) {
        viewModelScope.launch {
            repository.switchAccount(option)
                .onSuccess { profile ->
                    showStatus("Switched to ${profile.name}")
                    refreshHome()
                    repository.loadAccountLibrary()
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not switch account")
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            showStatus("Signed out of YouTube Music")
            refreshHome()
        }
    }

    fun refreshLibrary() {
        if (!accountState.value.isSignedIn) return
        viewModelScope.launch {
            repository.loadAccountLibrary()
                .onFailure { err ->
                    showStatus(err.message ?: "Could not refresh library")
                }
        }
    }

    fun openLikedSongsDetail() {
        val liked = accountState.value.library.likedSongs
        if (accountState.value.isSignedIn) {
            openDetail { repository.loadPlaylist("LM") }
        } else {
            val local = preferences.value.likedTracks
            _detailState.value = DetailUiState(
                isVisible = true,
                isLoading = false,
                data = DetailPageData(
                    id = "local_liked",
                    title = "Liked songs",
                    subtitle = "${local.size} saved tracks",
                    thumbnailUrl = local.firstOrNull()?.thumbnailUrl,
                    tracks = local,
                    kind = MediaKind.PLAYLIST,
                ),
            )
        }
        if (liked.isEmpty() && accountState.value.isSignedIn) {
            refreshLibrary()
        }
    }

    fun openHistoryDetail() {
        val tracks = if (accountState.value.isSignedIn) {
            accountState.value.library.history
        } else {
            preferences.value.recentTracks
        }
        _detailState.value = DetailUiState(
            isVisible = true,
            isLoading = false,
            data = DetailPageData(
                id = "history",
                title = "Listening history",
                subtitle = "${tracks.size} tracks",
                thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                tracks = tracks,
                kind = MediaKind.PLAYLIST,
            ),
        )
    }

    fun onLocalAudioPermissionResult(granted: Boolean, openLibraryAfter: Boolean = false) {
        viewModelScope.launch {
            localMusicRepository.refresh()
            if (granted) {
                if (openLibraryAfter) {
                    showOfflineLibraryDetail()
                }
            } else {
                showStatus("Audio access is needed to show music on this device")
            }
        }
    }

    fun refreshLocalLibrary() {
        viewModelScope.launch {
            localMusicRepository.refresh()
        }
    }

    fun openOfflineLibrary() {
        viewModelScope.launch {
            localMusicRepository.refresh()
            showOfflineLibraryDetail()
        }
    }

    private fun showOfflineLibraryDetail() {
        val localState = localMusicRepository.state.value
        val tracks = localState.tracks
        val subtitle = when {
            !localState.hasPermission -> "Audio permission required"
            tracks.isEmpty() -> "No audio files found on this device"
            tracks.size == 1 -> "1 song • On this device"
            else -> "${tracks.size} songs • On this device"
        }
        _isSearchOpen.value = false
        _isLoginOpen.value = false
        _detailState.value = DetailUiState(
            isVisible = true,
            isLoading = localState.isLoading,
            data = DetailPageData(
                id = "offline_local",
                title = "On this device",
                subtitle = subtitle,
                description = "Plays offline using system decoders",
                thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                tracks = tracks,
                kind = MediaKind.PLAYLIST,
            ),
            errorMessage = localState.errorMessage,
        )
    }

    fun createPlaylist(title: String, addTrackId: String? = null) {
        viewModelScope.launch {
            repository.createPlaylist(title)
                .onSuccess { playlistId ->
                    if (!addTrackId.isNullOrBlank()) {
                        repository.addTrackToPlaylist(playlistId, addTrackId)
                            .onSuccess { showStatus("Created playlist and added song") }
                            .onFailure { showStatus("Playlist created, failed to add song") }
                    } else {
                        showStatus("Playlist created")
                    }
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not create playlist")
                }
        }
    }

    fun renameCurrentPlaylist(newTitle: String) {
        val current = _detailState.value.data ?: return
        if (current.kind != MediaKind.PLAYLIST) return
        viewModelScope.launch {
            repository.renamePlaylist(current.id, newTitle)
                .onSuccess {
                    _detailState.update { state ->
                        state.copy(data = state.data?.copy(title = newTitle.trim()))
                    }
                    showStatus("Playlist renamed")
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not rename playlist")
                }
        }
    }

    fun deleteCurrentPlaylist() {
        val current = _detailState.value.data ?: return
        if (current.kind != MediaKind.PLAYLIST) return
        viewModelScope.launch {
            repository.deletePlaylist(current.id)
                .onSuccess {
                    closeDetail()
                    showStatus("Playlist deleted")
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not delete playlist")
                }
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track.id)
                .onSuccess {
                    showStatus("Added to playlist")
                    repository.loadAccountLibrary()
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not add song to playlist")
                }
        }
    }

    fun removeTrackFromCurrentPlaylist(track: Track) {
        val detail = _detailState.value.data ?: return
        val setVideoId = track.playlistSetVideoId ?: return
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(detail.id, track.id, setVideoId)
                .onSuccess {
                    _detailState.update { state ->
                        val updatedTracks = state.data?.tracks?.filterNot {
                            it.id == track.id && it.playlistSetVideoId == setVideoId
                        }.orEmpty()
                        state.copy(data = state.data?.copy(tracks = updatedTracks))
                    }
                    showStatus("Removed from playlist")
                }
                .onFailure { err ->
                    showStatus(err.message ?: "Could not remove song")
                }
        }
    }

    fun toggleSaveDetailPlaylist() {
        val detail = _detailState.value.data ?: return
        if (detail.kind != MediaKind.PLAYLIST) return
        if (!accountState.value.isSignedIn) {
            openLogin()
            return
        }
        val cleanId = detail.id.removePrefix("VL")
        val isSaved = cleanId in accountState.value.library.savedPlaylistIds
        viewModelScope.launch {
            val res = if (isSaved) {
                repository.unlikePlaylist(cleanId)
            } else {
                repository.likePlaylist(cleanId)
            }
            res.onSuccess {
                showStatus(if (isSaved) "Removed from library" else "Saved playlist to library")
            }.onFailure { err ->
                showStatus(err.message ?: "Could not update playlist")
            }
        }
    }

    fun toggleSubscribeDetailArtist() {
        val detail = _detailState.value.data ?: return
        if (detail.kind != MediaKind.ARTIST) return
        if (!accountState.value.isSignedIn) {
            openLogin()
            return
        }
        val isSubscribed = detail.id in accountState.value.library.subscribedArtistIds
        viewModelScope.launch {
            val res = if (isSubscribed) {
                repository.unsubscribeArtist(detail.id)
            } else {
                repository.subscribeArtist(detail.id)
            }
            res.onSuccess {
                showStatus(if (isSubscribed) "Unsubscribed" else "Subscribed to ${detail.title}")
            }.onFailure { err ->
                showStatus(err.message ?: "Could not update subscription")
            }
        }
    }

    fun openSearch(initialQuery: String? = null) {
        _isSearchOpen.value = true
        _isLoginOpen.value = false
        _isSettingsOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        if (!initialQuery.isNullOrBlank()) {
            _searchState.update { it.copy(query = initialQuery) }
            executeSearch(initialQuery, _searchState.value.selectedFilter)
        }
    }

    fun closeSearch() {
        _isSearchOpen.value = false
    }

    fun openNowPlaying() {
        if (playerState.value.currentTrack != null) {
            _isNowPlayingOpen.value = true
        }
    }

    fun closeNowPlaying() {
        _isNowPlayingOpen.value = false
    }

    fun closeDetail() {
        _detailState.update { it.copy(isVisible = false) }
    }

    fun refreshHome(chip: MoodChip? = null) {
        loadMoreHomeJob?.cancel()
        if (!networkMonitor.refreshNow()) {
            _homeState.update { it.copy(isRefreshing = false) }
            if (_homeState.value.feed.hasContent) {
                showStatus("No network available — showing last loaded feed")
            }
            return
        }
        viewModelScope.launch {
            _homeState.update { state ->
                state.copy(
                    isRefreshing = true,
                    selectedChipId = chip?.id ?: state.selectedChipId,
                )
            }
            val result = repository.loadHome(
                chipParams = chip?.params,
                fallbackQuery = chip?.fallbackQuery,
            )
            result.onSuccess { feed ->
                if (feed.hasContent) {
                    feedCacheStore.saveHome(feed)
                }
                _homeState.update { state ->
                    val nextFeed = if (feed.hasContent) feed else state.feed
                    state.copy(
                        feed = nextFeed,
                        isRefreshing = false,
                        selectedChipId = chip?.id ?: defaultChipId(nextFeed.chips),
                    )
                }
            }.onFailure {
                _homeState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun loadMoreHome() {
        val currentFeed = _homeState.value.feed
        if (!currentFeed.hasMore || currentFeed.isLoadingMore) return
        if (!networkMonitor.isOnline.value) return
        if (loadMoreHomeJob?.isActive == true) return
        loadMoreHomeJob = viewModelScope.launch {
            _homeState.update { state ->
                state.copy(feed = state.feed.copy(isLoadingMore = true))
            }
            repository.loadHomeContinuation(currentFeed)
                .onSuccess { updated ->
                    if (updated.hasContent) {
                        feedCacheStore.saveHome(updated)
                    }
                    _homeState.update { state ->
                        state.copy(feed = updated.copy(isLoadingMore = false))
                    }
                }
                .onFailure {
                    _homeState.update { state ->
                        state.copy(feed = state.feed.copy(isLoadingMore = false, continuationToken = null))
                    }
                }
        }
    }

    fun loadDiscover() {
        if (!networkMonitor.refreshNow()) {
            _discoverState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            _discoverState.update { it.copy(isLoading = true) }
            repository.loadDiscover()
                .onSuccess { feed ->
                    discoverLoaded = feed.hasContent
                    if (feed.hasContent) {
                        feedCacheStore.saveDiscover(feed)
                    }
                    _discoverState.update { state ->
                        state.copy(
                            feed = if (feed.hasContent) feed else state.feed,
                            isLoading = false,
                        )
                    }
                }
                .onFailure {
                    _discoverState.update { it.copy(isLoading = false) }
                }
        }
    }

    fun onBannerClick(banner: HeroBannerSlide) {
        val featured = banner.featuredItem
        when {
            featured != null && featured.kind == MediaKind.SONG -> {
                playCard(featured, banner.tracks.ifEmpty { listOf(featured) })
            }
            featured != null -> {
                onCardClick(featured)
            }
            banner.tracks.isNotEmpty() -> {
                playCard(banner.tracks.first(), banner.tracks)
            }
            else -> {
                val q = banner.query ?: banner.title
                openSearch(initialQuery = q)
            }
        }
    }

    fun onCardClick(item: MediaCardItem) {
        when (item.kind) {
            MediaKind.SONG -> playCard(item)
            MediaKind.ALBUM -> {
                if (!item.browseId.isNullOrBlank()) {
                    openDetail { repository.loadAlbum(item.browseId) }
                } else {
                    playCard(item)
                }
            }
            MediaKind.PLAYLIST -> {
                if (!item.playlistId.isNullOrBlank()) {
                    openDetail { repository.loadPlaylist(item.playlistId) }
                } else if (!item.browseId.isNullOrBlank() && item.browseId.startsWith("VL")) {
                    openDetail { repository.loadPlaylist(item.browseId) }
                } else {
                    openSearch(initialQuery = item.fallbackSearchQuery ?: item.title)
                }
            }
            MediaKind.ARTIST -> {
                if (!item.browseId.isNullOrBlank()) {
                    openDetail { repository.loadArtist(item.browseId) }
                } else {
                    openSearch(initialQuery = item.title)
                }
            }
        }
    }

    fun onSectionMoreClick(
        title: String,
        items: List<MediaCardItem>,
        moreBrowseId: String? = null,
        moreParams: String? = null,
    ) {
        if (!moreBrowseId.isNullOrBlank()) {
            openDetail { repository.loadBrowseSection(moreBrowseId, moreParams, title) }
            return
        }
        val tracks = items.mapNotNull { item ->
            item.videoId?.let { vid ->
                Track(
                    id = vid,
                    title = item.title,
                    artist = item.subtitle.substringBefore(" •").ifBlank { "YouTube Music" },
                    thumbnailUrl = item.thumbnailUrl,
                )
            }
        }
        if (tracks.isNotEmpty()) {
            _detailState.value = DetailUiState(
                isVisible = true,
                isLoading = false,
                data = DetailPageData(
                    id = "section_$title",
                    title = title,
                    subtitle = "${tracks.size} items",
                    thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                    tracks = tracks,
                    kind = MediaKind.PLAYLIST,
                ),
            )
        } else {
            openSearch(initialQuery = title)
        }
    }

    private fun openDetail(loader: suspend () -> Result<DetailPageData>) {
        viewModelScope.launch {
            _isSearchOpen.value = false
            _detailState.value = DetailUiState(isVisible = true, isLoading = true)
            loader()
                .onSuccess { data ->
                    _detailState.value = DetailUiState(isVisible = true, isLoading = false, data = data)
                }
                .onFailure { err ->
                    _detailState.value = DetailUiState(
                        isVisible = true,
                        isLoading = false,
                        errorMessage = err.message ?: "Unable to load details",
                    )
                }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchState.update { it.copy(query = newQuery, errorMessage = null) }
        searchJob?.cancel()
        if (newQuery.isBlank()) {
            _searchState.update { it.copy(results = emptyList(), isLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(420L)
            executeSearch(newQuery, _searchState.value.selectedFilter)
        }
    }

    fun submitSearch() {
        val state = _searchState.value
        if (state.query.isBlank()) return
        searchJob?.cancel()
        executeSearch(state.query, state.selectedFilter)
    }

    fun selectSearchFilter(filter: SearchFilter?) {
        _searchState.update { it.copy(selectedFilter = filter) }
        val q = _searchState.value.query
        if (q.isNotBlank()) {
            executeSearch(q, filter)
        }
    }

    private fun executeSearch(query: String, filter: SearchFilter?) {
        searchJob = viewModelScope.launch {
            _searchState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.search(
                query = query,
                filter = filter,
                songVersionsOnly = preferences.value.songVersionsOnly,
            )
                .onSuccess { items ->
                    _searchState.update { it.copy(results = items, isLoading = false) }
                }
                .onFailure { err ->
                    _searchState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Search failed. Check connection.",
                        )
                    }
                }
        }
    }

    fun playCard(item: MediaCardItem, fallbackQueue: List<MediaCardItem> = emptyList()) {
        playerController.playMediaCard(item, fallbackQueue)
    }

    fun playTrack(track: Track, queue: List<Track> = emptyList(), playlistId: String? = null) {
        playerController.playTrack(track, queue, playlistId = playlistId)
    }

    fun playShuffled(tracks: List<Track>, playlistId: String? = null) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playerController.playTrack(shuffled.first(), shuffled, playlistId = playlistId)
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun dismissError() = playerController.dismissError()

    fun toggleLikeCurrent() {
        playerController.toggleLikeCurrentTrack { likedNow, error ->
            if (error != null) {
                showStatus(error)
            } else if (accountState.value.isSignedIn) {
                showStatus(if (likedNow) "Saved to Liked songs" else "Removed from Liked songs")
            }
        }
    }

    fun dislikeCurrentTrack() {
        val current = playerState.value
        val track = current.currentTrack ?: return
        if (!accountState.value.isSignedIn) {
            openLogin()
            return
        }
        viewModelScope.launch {
            val isDisliked = track.id in _dislikedIds.value
            val res = if (isDisliked) {
                repository.unlikeTrack(track)
            } else {
                repository.dislikeTrack(track)
            }
            res.onSuccess {
                val nowDisliked = !isDisliked
                preferencesRepository.setTrackDisliked(track.id, nowDisliked)
                _dislikedIds.update { ids -> if (nowDisliked) ids + track.id else ids - track.id }
                showStatus(if (nowDisliked) "Noted — tuning your recommendations" else "Removed dislike")
            }.onFailure { err ->
                showStatus(err.message ?: "Could not send feedback")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setAudioQuality(quality: PreferredAudioQuality) {
        viewModelScope.launch {
            preferencesRepository.setAudioQuality(quality)
            playerController.reloadCurrentStreamQuality(quality)
            val label = quality.name.lowercase().replaceFirstChar { it.uppercase() }
            if (quality == PreferredAudioQuality.HIGH && !accountState.value.isPremium) {
                showStatus("Audio quality set to $label (256 kbps requires Premium)")
            } else {
                showStatus("Audio quality set to $label")
            }
        }
    }

    fun setSongVersionsOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSongVersionsOnly(enabled)
            showStatus(
                if (enabled) "Song versions only enabled" else "Song versions only disabled",
            )
            if (_isSearchOpen.value && _searchState.value.query.isNotBlank()) {
                executeSearch(_searchState.value.query, _searchState.value.selectedFilter)
            }
        }
    }

    fun openRowOrderSheet() {
        _isRowOrderSheetOpen.value = true
    }

    fun closeRowOrderSheet() {
        _isRowOrderSheetOpen.value = false
    }

    fun setHomeRowOrderMode(mode: HomeRowOrderMode) {
        viewModelScope.launch {
            preferencesRepository.setHomeRowOrderMode(mode)
            if (mode == HomeRowOrderMode.MANUAL && preferences.value.homeRowOrder.isEmpty()) {
                val normalized = HomeRowOrganizer.normalizeManualOrder(
                    feed = _homeState.value.feed,
                    savedOrder = emptyList(),
                    songVersionsOnly = preferences.value.songVersionsOnly,
                )
                preferencesRepository.setHomeRowOrder(normalized)
            }
        }
    }

    fun moveHomeRow(key: String, direction: Int) {
        viewModelScope.launch {
            val currentKeys = HomeRowOrganizer.normalizeManualOrder(
                feed = _homeState.value.feed,
                savedOrder = preferences.value.homeRowOrder,
                songVersionsOnly = preferences.value.songVersionsOnly,
            )
            val reordered = HomeRowOrganizer.moveRow(currentKeys, key, direction)
            preferencesRepository.setHomeRowOrderMode(HomeRowOrderMode.MANUAL)
            preferencesRepository.setHomeRowOrder(reordered)
        }
    }

    fun resetHomeRowOrder() {
        viewModelScope.launch {
            val defaultKeys = HomeRowOrganizer.normalizeManualOrder(
                feed = _homeState.value.feed,
                savedOrder = emptyList(),
                songVersionsOnly = preferences.value.songVersionsOnly,
            )
            preferencesRepository.setHomeRowOrder(defaultKeys)
            showStatus("Home row order reset")
        }
    }

    fun openSettings() {
        _isNowPlayingOpen.value = false
        _isSearchOpen.value = false
        _isLoginOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun setBlurConfig(config: SamsungBlurConfig) {
        viewModelScope.launch {
            preferencesRepository.setBlurConfig(config)
        }
    }

    fun resetBlurConfig() {
        viewModelScope.launch {
            preferencesRepository.setBlurConfig(SamsungBlurConfig())
            showStatus("Blur & glass reset to default")
        }
    }

    fun prewarmEngine() {
        viewModelScope.launch {
            repository.prewarm()
        }
    }

    class Factory(
        private val repository: InnerTubeMusicRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val playerController: MusicPlayerController,
        private val feedCacheStore: FeedCacheStore,
        private val networkMonitor: NetworkMonitor,
        private val localMusicRepository: LocalMusicRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(
            repository = repository,
            preferencesRepository = preferencesRepository,
            playerController = playerController,
            feedCacheStore = feedCacheStore,
            networkMonitor = networkMonitor,
            localMusicRepository = localMusicRepository,
        ) as T
    }
}
