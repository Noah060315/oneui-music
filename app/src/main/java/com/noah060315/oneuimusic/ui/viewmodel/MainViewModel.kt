package com.noah060315.oneuimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.metrolist.innertubex.pages.SearchFilter
import com.noah060315.oneuimusic.data.InnerTubeMusicRepository
import com.noah060315.oneuimusic.data.SampleCatalog
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.UserPreferencesRepository
import com.noah060315.oneuimusic.data.model.DetailPageData
import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.HeroBannerSlide
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.player.MusicPlayerController
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.MainTab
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
    val feed: HomeFeedData = SampleCatalog.defaultHomeFeed(),
    val selectedChipId: String = SampleCatalog.defaultChips.first().id,
    val isRefreshing: Boolean = false,
)

data class DiscoverUiState(
    val feed: DiscoverFeedData = SampleCatalog.defaultDiscoverFeed(),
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
) : ViewModel() {

    val playerState: StateFlow<PlayerUiState> = playerController.state

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    private val _isNowPlayingOpen = MutableStateFlow(false)
    val isNowPlayingOpen: StateFlow<Boolean> = _isNowPlayingOpen.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _discoverState = MutableStateFlow(DiscoverUiState())
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private var searchJob: Job? = null
    private var discoverLoaded = false

    init {
        refreshHome()
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _isSearchOpen.value = false
        _detailState.update { it.copy(isVisible = false) }
        if (tab == MainTab.DISCOVER && !discoverLoaded) {
            loadDiscover()
        }
    }

    fun openSearch(initialQuery: String? = null) {
        _isSearchOpen.value = true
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
        _isNowPlayingOpen.value = true
    }

    fun closeNowPlaying() {
        _isNowPlayingOpen.value = false
    }

    fun closeDetail() {
        _detailState.update { it.copy(isVisible = false) }
    }

    fun refreshHome(chip: MoodChip? = null) {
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
                _homeState.update { state ->
                    state.copy(
                        feed = feed,
                        isRefreshing = false,
                        selectedChipId = chip?.id ?: feed.chips.firstOrNull()?.id ?: state.selectedChipId,
                    )
                }
            }.onFailure {
                _homeState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun loadDiscover() {
        viewModelScope.launch {
            _discoverState.update { it.copy(isLoading = true) }
            repository.loadDiscover()
                .onSuccess { feed ->
                    discoverLoaded = true
                    _discoverState.update { it.copy(feed = feed, isLoading = false) }
                }
                .onFailure {
                    _discoverState.update { it.copy(isLoading = false) }
                }
        }
    }

    fun onBannerClick(banner: HeroBannerSlide) {
        val q = banner.query ?: banner.title
        openSearch(initialQuery = q)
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

    fun onSectionMoreClick(title: String, items: List<MediaCardItem>) {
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
            repository.search(query, filter)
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

    fun playTrack(track: Track, queue: List<Track> = emptyList()) {
        playerController.playTrack(track, queue)
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playerController.playTrack(shuffled.first(), shuffled)
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun dismissError() = playerController.dismissError()

    fun toggleLikeCurrent() {
        val track = playerState.value.currentTrack
        viewModelScope.launch {
            preferencesRepository.toggleLiked(track)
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
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repository, preferencesRepository, playerController) as T
    }
}
