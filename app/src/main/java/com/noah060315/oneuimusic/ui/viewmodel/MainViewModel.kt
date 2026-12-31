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
import com.noah060315.oneuimusic.data.PlaylistIdNormalizer
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.data.local.LocalLibraryIndexer
import com.noah060315.oneuimusic.data.local.LocalResolverDao
import com.noah060315.oneuimusic.data.local.LocalTrackEntity
import com.noah060315.oneuimusic.data.model.AccountOption
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.ArtistPageData
import com.noah060315.oneuimusic.data.model.ArtistUiModel
import com.noah060315.oneuimusic.data.model.DetailPageData
import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.LocalFormatTier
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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

data class ArtistUiState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val data: ArtistPageData? = null,
    val errorMessage: String? = null,
)

sealed interface MediaContextTarget {
    val title: String
    val subtitle: String
    val thumbnailUrl: String?
    val artists: List<ArtistUiModel>
    val albumId: String?

    data class TrackTarget(val track: Track) : MediaContextTarget {
        override val title: String get() = track.title
        override val subtitle: String get() = track.artist
        override val thumbnailUrl: String? get() = track.thumbnailUrl
        override val artists: List<ArtistUiModel> get() = track.resolvedArtists()
        override val albumId: String? get() = track.albumId?.takeIf { it.isNotBlank() }
    }

    data class CardTarget(val item: MediaCardItem) : MediaContextTarget {
        override val title: String get() = item.title
        override val subtitle: String get() = item.subtitle
        override val thumbnailUrl: String? get() = item.thumbnailUrl
        override val artists: List<ArtistUiModel> get() = item.resolvedArtists()
        override val albumId: String? get() = (item.albumId ?: item.browseId.takeIf { item.kind == MediaKind.ALBUM })?.takeIf { it.isNotBlank() }
    }
}

class MainViewModel(
    private val repository: InnerTubeMusicRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val playerController: MusicPlayerController,
    private val feedCacheStore: FeedCacheStore,
    private val networkMonitor: NetworkMonitor,
    private val localMusicRepository: LocalMusicRepository,
    private val localLibraryIndexer: LocalLibraryIndexer? = null,
    private val localResolverDao: LocalResolverDao? = null,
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

    val localIndexedTrackCount: StateFlow<Int> = localResolverDao?.observeTrackCount()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
        ?: MutableStateFlow(0).asStateFlow()

    private val _isRescanningLocalIndex = MutableStateFlow(false)
    val isRescanningLocalIndex: StateFlow<Boolean> = _isRescanningLocalIndex.asStateFlow()

    private fun normalizeHomeFeed(raw: HomeFeedData): HomeFeedData {
        val chips = MusicMapper.ensureForYouFirst(raw.chips)
        val hasSpotlightBanners = raw.banners.any { it.featuredItem != null && it.kicker.isNotBlank() }
        val hasStaleBannerMeta = raw.banners.any {
            it.kicker.length > 14 ||
                (it.footerTitle.isNotBlank() && it.footerTitle.equals(it.subtitle, ignoreCase = true))
        }
        val banners = if (raw.banners.isEmpty() || !hasSpotlightBanners || hasStaleBannerMeta) {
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

    private fun matchPreservedChipId(previousChip: MoodChip?, nextChips: List<MoodChip>): String {
        if (previousChip == null) return defaultChipId(nextChips)
        if (!previousChip.params.isNullOrBlank()) {
            nextChips.firstOrNull { it.params == previousChip.params }?.let { return it.id }
        }
        nextChips.firstOrNull { it.label.equals(previousChip.label, ignoreCase = true) }?.let { return it.id }
        nextChips.firstOrNull { it.id == previousChip.id }?.let { return it.id }
        return defaultChipId(nextChips)
    }

    private val initialHomeCache: HomeFeedData = normalizeHomeFeed(feedCacheStore.loadHome() ?: HomeFeedData.empty())
    private val initialDiscoverCache: DiscoverFeedData = (feedCacheStore.loadDiscover() ?: DiscoverFeedData.empty()).let { cached ->
        cached.copy(moodsAndGenres = MusicMapper.deduplicateMoodTiles(cached.moodsAndGenres))
    }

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

    private val _artistState = MutableStateFlow(ArtistUiState())
    val artistState: StateFlow<ArtistUiState> = _artistState.asStateFlow()

    private val _contextMenuTarget = MutableStateFlow<MediaContextTarget?>(null)
    val contextMenuTarget: StateFlow<MediaContextTarget?> = _contextMenuTarget.asStateFlow()

    private val _artistPickerArtists = MutableStateFlow<List<ArtistUiModel>?>(null)
    val artistPickerArtists: StateFlow<List<ArtistUiModel>?> = _artistPickerArtists.asStateFlow()

    private val _playlistPickerTrack = MutableStateFlow<Track?>(null)
    val playlistPickerTrack: StateFlow<Track?> = _playlistPickerTrack.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _dislikedIds = MutableStateFlow<Set<String>>(emptySet())
    val dislikedIds: StateFlow<Set<String>> = _dislikedIds.asStateFlow()

    private val _isRowOrderSheetOpen = MutableStateFlow(false)
    val isRowOrderSheetOpen: StateFlow<Boolean> = _isRowOrderSheetOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private var pendingOpenNowPlaying = false
    private var searchJob: Job? = null
    private var statusJob: Job? = null
    private var loadMoreHomeJob: Job? = null
    private var loadMoreDetailJob: Job? = null
    private var discoverLoaded = false

    init {
        playerController.onNotice = { msg -> showStatus(msg) }
        viewModelScope.launch {
            playerState.map { it.currentTrack != null }.distinctUntilChanged().collect { hasTrack ->
                if (hasTrack && pendingOpenNowPlaying) {
                    pendingOpenNowPlaying = false
                    _isNowPlayingOpen.value = true
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _dislikedIds.value = prefs.dislikedTrackIds
            }
        }
        if (networkMonitor.isOnline.value) {
            refreshHome()
            if (repository.accountState.value.isSignedIn) {
                viewModelScope.launch { repository.refreshAccountIfSignedIn() }
            }
        }
        viewModelScope.launch { localMusicRepository.refresh() }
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

    fun requestOpenNowPlayingOnLaunch() {
        if (playerState.value.currentTrack != null) {
            _isNowPlayingOpen.value = true
        } else {
            pendingOpenNowPlaying = true
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _isSearchOpen.value = false
        _isLoginOpen.value = false
        _isSettingsOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        _artistState.update { it.copy(isVisible = false) }
        if (tab == MainTab.DISCOVER && !discoverLoaded) {
            loadDiscover()
        }
    }

    fun openLogin() {
        _isNowPlayingOpen.value = false
        _isSearchOpen.value = false
        _isSettingsOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        _artistState.update { it.copy(isVisible = false) }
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
                refreshHome(forceRefresh = true)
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
                    refreshHome(forceRefresh = true)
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
            refreshHome(forceRefresh = true)
        }
    }

    fun refreshLibrary() {
        if (!accountState.value.isSignedIn) return
        viewModelScope.launch {
            repository.loadAccountLibrary()
                .onFailure { err -> showStatus(err.message ?: "Could not refresh library") }
        }
    }

    fun openLikedSongsDetail() {
        val liked = accountState.value.library.likedSongs
        if (accountState.value.isSignedIn) {
            openDetail { repository.loadPlaylistFirstPage(PlaylistIdNormalizer.LIKED_MUSIC_PLAYLIST_ID) }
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
                rescanLocalIndex()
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
            rescanLocalIndex()
        }
    }

    fun rescanLocalIndex() {
        val indexer = localLibraryIndexer ?: return
        if (_isRescanningLocalIndex.value) return
        viewModelScope.launch {
            _isRescanningLocalIndex.value = true
            runCatching {
                val stats = indexer.syncIncremental().getOrThrow()
                if (localMusicRepository.state.value.hasPermission) {
                    showStatus("Local index ready ($stats tracks)")
                } else {
                    showStatus("Grant audio permission to index local files")
                }
            }.onFailure {
                showStatus("Local scan failed")
            }
            _isRescanningLocalIndex.value = false
        }
    }

    suspend fun loadIndexedLocalTracks(): List<LocalTrackEntity> {
        return localResolverDao?.getAllTracks().orEmpty()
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
        _artistState.update { it.copy(isVisible = false) }
        _detailState.value = DetailUiState(
            isVisible = true,
            isLoading = localState.isLoading,
            data = DetailPageData(
                id = "offline_local",
                title = "On this device",
                subtitle = subtitle,
                description = "Plays offline from device storage",
                thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                tracks = tracks,
                kind = MediaKind.PLAYLIST,
            ),
            errorMessage = localState.errorMessage,
        )
    }

    // --- Artist Page & Universal Context Menu Actions ---

    fun openArtist(artist: ArtistUiModel) {
        _artistPickerArtists.value = null
        _isNowPlayingOpen.value = false
        val cleanId = artist.normalizedBrowseId
        if (cleanId != null) {
            openArtistById(cleanId)
        } else {
            openSearch(initialQuery = artist.name)
        }
    }

    fun openArtistById(browseId: String) {
        val cleanId = browseId.trim()
        if (cleanId.isEmpty()) return
        _isNowPlayingOpen.value = false
        _isSearchOpen.value = false
        _isLoginOpen.value = false
        _isSettingsOpen.value = false
        _artistState.value = ArtistUiState(isVisible = true, isLoading = true)
        viewModelScope.launch {
            repository.loadArtistPage(cleanId)
                .onSuccess { page ->
                    _artistState.value = ArtistUiState(isVisible = true, isLoading = false, data = page)
                }
                .onFailure { err ->
                    _artistState.value = ArtistUiState(
                        isVisible = true,
                        isLoading = false,
                        errorMessage = err.message ?: "Unable to load artist page",
                    )
                }
        }
    }

    fun closeArtist() {
        _artistState.update { it.copy(isVisible = false) }
    }

    fun openArtistOrPicker(artists: List<ArtistUiModel>) {
        val clean = artists.filter { it.name.isNotBlank() }
        when {
            clean.isEmpty() -> Unit
            clean.size == 1 -> openArtist(clean.first())
            else -> _artistPickerArtists.value = clean
        }
    }

    fun dismissArtistPicker() {
        _artistPickerArtists.value = null
    }

    fun openTrackContextMenu(track: Track) {
        _contextMenuTarget.value = MediaContextTarget.TrackTarget(track)
    }

    fun openCardContextMenu(item: MediaCardItem) {
        _contextMenuTarget.value = MediaContextTarget.CardTarget(item)
    }

    fun closeContextMenu() {
        _contextMenuTarget.value = null
    }

    fun openPlaylistPicker(track: Track) {
        _playlistPickerTrack.value = track
    }

    fun dismissPlaylistPicker() {
        _playlistPickerTrack.value = null
    }

    fun goToAlbum(albumId: String) {
        if (albumId.isBlank()) return
        _isNowPlayingOpen.value = false
        _artistState.update { it.copy(isVisible = false) }
        openDetail { repository.loadAlbum(albumId) }
    }

    fun playNext(track: Track) = playerController.playNext(track)
    fun addToQueue(track: Track) = playerController.addToQueue(track)

    fun toggleLikeTrack(track: Track) {
        val account = accountState.value
        viewModelScope.launch {
            if (account.isSignedIn) {
                val isLiked = track.id in account.library.likedSongIds
                val res = if (isLiked) repository.unlikeTrack(track) else repository.likeTrack(track)
                res.onSuccess {
                    val nowLiked = !isLiked
                    if (nowLiked) {
                        preferencesRepository.setTrackDisliked(track.id, false)
                        _dislikedIds.update { it - track.id }
                    }
                    showStatus(if (nowLiked) "Saved to Liked songs" else "Removed from Liked songs")
                }.onFailure { err ->
                    showStatus(err.message ?: "Could not update like")
                }
            } else {
                val alreadyLiked = preferences.value.likedTracks.any { it.id == track.id }
                preferencesRepository.toggleLiked(track)
                showStatus(if (alreadyLiked) "Removed from Liked songs" else "Saved to Liked songs")
            }
        }
    }

    fun dislikeTrack(track: Track) {
        if (!accountState.value.isSignedIn) {
            openLogin()
            return
        }
        viewModelScope.launch {
            val isDisliked = track.id in _dislikedIds.value
            val res = if (isDisliked) repository.unlikeTrack(track) else repository.dislikeTrack(track)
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

    fun toggleSavePlaylistCard(item: MediaCardItem) {
        if (!accountState.value.isSignedIn) {
            openLogin()
            return
        }
        val cleanId = PlaylistIdNormalizer.normalizeForBrowse(item.browseId, item.playlistId, item.title) ?: return
        val isSaved = cleanId in accountState.value.library.savedPlaylistIds
        viewModelScope.launch {
            val res = if (isSaved) repository.unlikePlaylist(cleanId) else repository.likePlaylist(cleanId)
            res.onSuccess {
                showStatus(if (isSaved) "Removed from library" else "Saved to library")
            }.onFailure { err ->
                showStatus(err.message ?: "Could not update library")
            }
        }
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
                .onFailure { err -> showStatus(err.message ?: "Could not rename playlist") }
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
                .onFailure { err -> showStatus(err.message ?: "Could not delete playlist") }
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track.id)
                .onSuccess {
                    showStatus("Added to playlist")
                    repository.loadAccountLibrary()
                }
                .onFailure { err -> showStatus(err.message ?: "Could not add song to playlist") }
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
                .onFailure { err -> showStatus(err.message ?: "Could not remove song") }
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
            val res = if (isSaved) repository.unlikePlaylist(cleanId) else repository.likePlaylist(cleanId)
            res.onSuccess {
                showStatus(if (isSaved) "Removed from library" else "Saved playlist to library")
            }.onFailure { err -> showStatus(err.message ?: "Could not update playlist") }
        }
    }

    fun toggleSubscribeArtist(browseId: String, artistName: String) {
        if (!accountState.value.isSignedIn) {
            openLogin()
            return
        }
        val isSubscribed = browseId in accountState.value.library.subscribedArtistIds
        viewModelScope.launch {
            val res = if (isSubscribed) {
                repository.unsubscribeArtist(browseId)
            } else {
                repository.subscribeArtist(browseId)
            }
            res.onSuccess {
                showStatus(if (isSubscribed) "Unsubscribed" else "Subscribed to $artistName")
            }.onFailure { err -> showStatus(err.message ?: "Could not update subscription") }
        }
    }

    fun toggleSubscribeDetailArtist() {
        val detail = _detailState.value.data ?: return
        if (detail.kind != MediaKind.ARTIST) return
        toggleSubscribeArtist(detail.id, detail.title)
    }

    fun openSearch(initialQuery: String? = null) {
        _isSearchOpen.value = true
        _isLoginOpen.value = false
        _isSettingsOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        _artistState.update { it.copy(isVisible = false) }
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
        loadMoreDetailJob?.cancel()
        _detailState.update { it.copy(isVisible = false) }
    }

    fun refreshHome(chip: MoodChip? = null, forceRefresh: Boolean = false) {
        loadMoreHomeJob?.cancel()
        if (!networkMonitor.refreshNow()) {
            _homeState.update { it.copy(isRefreshing = false) }
            if (_homeState.value.feed.hasContent) {
                showStatus("No network available — showing last loaded feed")
            }
            return
        }
        val currentHome = _homeState.value
        val activeChip = chip ?: currentHome.feed.chips.firstOrNull { it.id == currentHome.selectedChipId }
        val targetChipParams = activeChip?.params
        val targetFallbackQuery = activeChip?.fallbackQuery
        val prevTrackIds = if (forceRefresh) {
            (currentHome.feed.quickPicks + currentHome.feed.listenAgain + currentHome.feed.extraSections.flatMap { it.items })
                .mapNotNull { it.videoId }
                .toSet()
        } else {
            emptySet()
        }

        viewModelScope.launch {
            _homeState.update { state ->
                state.copy(
                    isRefreshing = true,
                    selectedChipId = activeChip?.id ?: state.selectedChipId,
                )
            }
            val result = repository.loadHome(
                chipParams = targetChipParams,
                fallbackQuery = targetFallbackQuery,
                forceRefresh = forceRefresh,
                previousTrackIds = prevTrackIds,
            )
            result.onSuccess { feed ->
                if (feed.hasContent && targetChipParams == null) {
                    feedCacheStore.saveHome(feed)
                }
                _homeState.update { state ->
                    val nextFeed = if (feed.hasContent) feed else state.feed
                    val preservedChipId = matchPreservedChipId(activeChip, nextFeed.chips)
                    state.copy(
                        feed = nextFeed,
                        isRefreshing = false,
                        selectedChipId = preservedChipId,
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

    fun loadMoreDetailTracks() {
        val detail = _detailState.value.data ?: return
        val token = detail.continuationToken ?: return
        if (detail.isLoadingMore || detail.kind != MediaKind.PLAYLIST) return
        if (loadMoreDetailJob?.isActive == true) return
        loadMoreDetailJob = viewModelScope.launch {
            _detailState.update { state ->
                state.copy(data = state.data?.copy(isLoadingMore = true))
            }
            repository.loadPlaylistContinuationPage(token, detail.continuationVisitorData)
                .onSuccess { batch ->
                    _detailState.update { state ->
                        val current = state.data ?: return@update state
                        if (current.id != detail.id) return@update state
                        val existingIds = current.tracks.mapTo(mutableSetOf()) { it.id }
                        val uniqueNew = batch.tracks.filter { it.id !in existingIds }
                        val combined = current.tracks + uniqueNew
                        val countLabel = "${combined.size}${if (!batch.nextToken.isNullOrBlank()) "+" else ""} ${if (combined.size == 1) "song" else "songs"}"
                        val updatedSub = if (current.subtitle.contains(" • ")) {
                            "${current.subtitle.substringBeforeLast(" • ")} • $countLabel"
                        } else {
                            countLabel
                        }
                        state.copy(
                            data = current.copy(
                                tracks = combined,
                                subtitle = updatedSub,
                                continuationToken = batch.nextToken.takeIf { uniqueNew.isNotEmpty() },
                                continuationVisitorData = batch.nextVisitorData,
                                isLoadingMore = false,
                            ),
                        )
                    }
                }
                .onFailure {
                    _detailState.update { state ->
                        state.copy(data = state.data?.copy(isLoadingMore = false, continuationToken = null))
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
            featured != null -> onCardClick(featured)
            banner.tracks.isNotEmpty() -> playCard(banner.tracks.first(), banner.tracks)
            else -> openSearch(initialQuery = banner.query ?: banner.title)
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
                val normalizedId = PlaylistIdNormalizer.normalizeForBrowse(item.browseId, item.playlistId, item.title)
                if (!normalizedId.isNullOrBlank() &&
                    (PlaylistIdNormalizer.isLikedMusicId(item.browseId, item.playlistId, item.title) ||
                        !item.playlistId.isNullOrBlank() ||
                        item.browseId?.startsWith("VL") == true)
                ) {
                    openDetail { repository.loadPlaylistFirstPage(normalizedId) }
                } else {
                    openSearch(initialQuery = item.fallbackSearchQuery ?: item.title)
                }
            }
            MediaKind.ARTIST -> {
                if (!item.browseId.isNullOrBlank()) {
                    openArtistById(item.browseId)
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
                    artists = item.resolvedArtists(),
                    albumId = item.albumId,
                    album = item.albumTitle,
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
        loadMoreDetailJob?.cancel()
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

    fun playPlaylistImmediate(playlistId: String, shuffle: Boolean = false) {
        playerController.playPlaylistImmediate(playlistId, shuffle = shuffle)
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
    fun playQueueIndex(index: Int) = playerController.playQueueIndex(index)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun dismissError() = playerController.dismissError()

    fun playStreamOnceForCurrent() = playerController.playStreamOnceForCurrent()
    fun alwaysStreamCurrentTrack() = playerController.alwaysStreamCurrentTrack()
    fun pinLocalTrackForCurrent(localTrack: LocalTrackEntity) = playerController.pinLocalTrackForCurrent(localTrack)
    fun clearLocalOverrideForCurrent() = playerController.clearLocalOverrideForCurrent()
    suspend fun getAvailableLocalTracks(): List<LocalTrackEntity> = playerController.getAvailableLocalTracks()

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
        val track = playerState.value.currentTrack ?: return
        dislikeTrack(track)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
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
                if (enabled) "Prefer official song versions enabled" else "Prefer official song versions disabled",
            )
        }
    }

    fun setEnableLocalResolver(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setEnableLocalResolver(enabled)
            showStatus(if (enabled) "Local-first playback enabled" else "Local-first playback disabled")
        }
    }

    fun setPreferredFormatTier(tier: LocalFormatTier) {
        viewModelScope.launch {
            preferencesRepository.setPreferredFormatTier(tier)
        }
    }

    fun setFallbackFormatTier(tier: LocalFormatTier) {
        viewModelScope.launch {
            preferencesRepository.setFallbackFormatTier(tier)
        }
    }

    fun setSyncLocalPlaysToYouTube(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSyncLocalPlaysToYouTube(enabled)
        }
    }

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBackgroundPlaybackEnabled(enabled)
            showStatus(
                if (enabled) "Background playback enabled" else "Playback pauses when you leave the app",
            )
        }
    }

    fun setLockScreenPlayerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setLockScreenPlayerEnabled(enabled)
            showStatus(
                if (enabled) "Lock screen player enabled" else "Lock screen player disabled",
            )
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

    fun toggleHomeRowVisibility(key: String) {
        viewModelScope.launch {
            val current = preferences.value.hiddenHomeRows
            val updated = if (key in current) current - key else current + key
            preferencesRepository.setHiddenHomeRows(updated)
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
            preferencesRepository.setHiddenHomeRows(emptySet())
            showStatus("Home row layout reset")
        }
    }

    fun openSettings() {
        _isNowPlayingOpen.value = false
        _isSearchOpen.value = false
        _isLoginOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        _artistState.update { it.copy(isVisible = false) }
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun setBlurConfig(config: SamsungBlurConfig) {
        viewModelScope.launch { preferencesRepository.setBlurConfig(config) }
    }

    fun resetBlurConfig() {
        viewModelScope.launch {
            preferencesRepository.setBlurConfig(SamsungBlurConfig())
            showStatus("Blur & glass reset to default")
        }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoplayEnabled(enabled)
            if (enabled) {
                playerController.maybeExtendDynamicQueue(force = true)
            }
        }
    }

    fun setAudioEffectsConfig(config: com.noah060315.oneuimusic.player.AudioEffectsConfig) {
        playerController.applyAudioEffectsConfig(config)
        viewModelScope.launch { preferencesRepository.setAudioEffectsConfig(config) }
    }

    fun showStatusMessage(message: String) {
        showStatus(message)
    }

    fun prewarmEngine() {
        viewModelScope.launch { repository.prewarm() }
    }

    class Factory(
        private val repository: InnerTubeMusicRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val playerController: MusicPlayerController,
        private val feedCacheStore: FeedCacheStore,
        private val networkMonitor: NetworkMonitor,
        private val localMusicRepository: LocalMusicRepository,
        private val localLibraryIndexer: LocalLibraryIndexer? = null,
        private val localResolverDao: LocalResolverDao? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(
            repository = repository,
            preferencesRepository = preferencesRepository,
            playerController = playerController,
            feedCacheStore = feedCacheStore,
            networkMonitor = networkMonitor,
            localMusicRepository = localMusicRepository,
            localLibraryIndexer = localLibraryIndexer,
            localResolverDao = localResolverDao,
        ) as T
    }
}
