package com.noah060315.oneuimusic.data

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.PlayableStream
import com.metrolist.innertubex.extraction.YouTubeStreams
import com.metrolist.innertubex.extraction.potoken.WebViewTokenProvider
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.AccountMenuResponse
import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.innertubex.models.response.CreatePlaylistResponse
import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.ItemsPage
import com.metrolist.innertubex.pages.PageContinuation
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.YTItem
import com.metrolist.innertubex.pages.albumPage
import com.metrolist.innertubex.pages.artistPage
import com.metrolist.innertubex.pages.browsePage
import com.metrolist.innertubex.pages.lyrics
import com.metrolist.innertubex.pages.moreItems
import com.metrolist.innertubex.pages.moreSections
import com.metrolist.innertubex.pages.playlistPage
import com.metrolist.innertubex.pages.searchPage
import com.metrolist.innertubex.pages.syncedLyrics
import com.metrolist.innertubex.pages.watchQueue
import com.noah060315.oneuimusic.data.MusicMapper.toFeedSection
import com.noah060315.oneuimusic.data.MusicMapper.toMediaCardItem
import com.noah060315.oneuimusic.data.MusicMapper.toTrack
import com.noah060315.oneuimusic.data.model.AccountLibraryData
import com.noah060315.oneuimusic.data.model.AccountOption
import com.noah060315.oneuimusic.data.model.AccountProfile
import com.noah060315.oneuimusic.data.model.AccountSession
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.AuthValidation
import com.noah060315.oneuimusic.data.model.DetailPageData
import com.noah060315.oneuimusic.data.model.DiscoverFeedData
import com.noah060315.oneuimusic.data.model.HomeFeedData
import com.noah060315.oneuimusic.data.model.LyricsState
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.MediaKind
import com.noah060315.oneuimusic.data.model.MoodChip
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.TimedLyricLine
import com.noah060315.oneuimusic.data.model.Track
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Wraps `InnerTube` + `YouTubeStreams` (with `WebViewTokenProvider`) for all YouTube Music
 * browse, search, lyrics, queue, authenticated library, account mutations, and audio stream calls.
 * Never logs cookies, auth values, PO tokens, signed URLs, or media titles.
 */
class InnerTubeMusicRepository(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
    private val sessionStore = AccountSessionStore(appContext)

    private val logger = InnerTubeLogger { event ->
        // Suppress verbose payload logs; keep only non-sensitive warnings/errors.
        when (event.level) {
            InnerTubeLogLevel.WARN -> Log.w("InnerTubeX/${event.tag}", event.message)
            InnerTubeLogLevel.ERROR -> Log.e("InnerTubeX/${event.tag}", event.message)
            else -> Unit
        }
    }

    private val httpClient = HttpClient(OkHttp) {
        expectSuccess = false
        install(ContentNegotiation) {
            json(json)
        }
    }

    val innerTube: InnerTube = InnerTube(httpClient = httpClient)

    private val tokenProvider = WebViewTokenProvider(
        context = appContext,
        logger = logger,
    )

    val streams: YouTubeStreams = YouTubeStreams(
        innerTube = innerTube,
        tokenProvider = tokenProvider,
        logger = logger,
    )

    private var activeSession: AccountSession? = null
    private var cachedHomeChips: List<MoodChip>? = null
    private var premiumDetectionConclusive: Boolean = false

    private val _accountState = MutableStateFlow(AccountState())
    val accountState: StateFlow<AccountState> = _accountState.asStateFlow()

    init {
        val restored = sessionStore.load()
        if (restored != null) {
            activeSession = restored
            applySessionToInnerTube(restored)
            _accountState.value = AccountState(
                isSignedIn = true,
                profile = AccountProfile(
                    name = restored.accountName ?: "YouTube Music",
                    email = restored.email,
                    channelHandle = restored.channelHandle,
                    avatarUrl = restored.avatarUrl,
                    authUser = restored.authUser,
                    pageId = restored.pageId,
                    isPremium = restored.isPremium,
                ),
            )
        }
    }

    private fun applySessionToInnerTube(session: AccountSession) {
        innerTube.replaceSession(
            session.cookie,
            session.visitorData,
            session.dataSyncId,
            session.authUser.ifBlank { "0" },
            true,
            session.pageId,
        )
    }

    private fun clearInnerTubeSession() {
        innerTube.replaceSession(null, null, null, "0", false, null)
    }

    suspend fun prewarm() {
        withContext(Dispatchers.IO) {
            runCatching {
                streams.prewarm(
                    ContentHints(wantVideo = false).withPremium(activeSession?.isPremium == true),
                )
            }
        }
    }

    suspend fun signInWithCookies(
        cookie: String,
        visitorData: String? = null,
        dataSyncId: String? = null,
        authUser: String = "0",
    ): Result<AccountProfile> = withContext(Dispatchers.IO) {
        _accountState.update { it.copy(isAuthenticating = true, errorMessage = null) }
        runCatching {
            require(AuthValidation.hasAuthCookie(cookie)) {
                "Sign-in did not provide valid YouTube authentication cookies."
            }
            val safeAuthUser = authUser.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) } ?: "0"
            val normalizedDataSyncId = AuthValidation.normalizeDataSyncId(dataSyncId)

            // Verify account without onBehalfOfUser/dataSyncId first because YouTube rejects
            // malformed or composite `||` DATASYNC_ID values with HTTP 400 on account_menu.
            val verificationSession = AccountSession(
                cookie = cookie,
                visitorData = visitorData?.takeIf { it.isNotBlank() },
                dataSyncId = null,
                authUser = safeAuthUser,
            )
            applySessionToInnerTube(verificationSession)

            val resolvedVisitorData = visitorData?.takeIf { it.isNotBlank() }
                ?: runCatching { innerTube.fetchFreshVisitorData() }.getOrNull()

            var menuResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
            if (!menuResponse.status.isSuccess()) {
                val remixError = extractSafeApiError(menuResponse)
                val webFallback = runCatching { innerTube.accountMenu(YouTubeClient.WEB) }.getOrNull()
                if (webFallback != null && webFallback.status.isSuccess()) {
                    menuResponse = webFallback
                } else {
                    val detail = remixError ?: webFallback?.let { extractSafeApiError(it) }
                    val suffix = if (!detail.isNullOrBlank()) ": $detail" else ""
                    error("Could not verify YouTube account (${menuResponse.status.value})$suffix.")
                }
            }
            val menuRawText = menuResponse.bodyAsText()
            val menuBody = json.decodeFromString<AccountMenuResponse>(menuRawText)
            val accountInfo = menuBody.actions
                .firstOrNull()
                ?.openPopupAction
                ?.popup
                ?.multiPageMenuRenderer
                ?.header
                ?.activeAccountHeaderRenderer
                ?.toAccountInfo()
                ?: error("Signed-in account details were not returned. Please try again.")

            val accounts = fetchAvailableAccounts()
            val selectedAccount = accounts.firstOrNull { it.isSelected }
            val resolvedDataSyncId = AuthValidation.normalizeDataSyncId(selectedAccount?.dataSyncId)
                ?: normalizedDataSyncId
            val resolvedPageId = selectedAccount?.pageId

            val baseFinalSession = AccountSession(
                cookie = cookie,
                visitorData = resolvedVisitorData,
                dataSyncId = resolvedDataSyncId,
                authUser = safeAuthUser,
                pageId = resolvedPageId,
                accountName = accountInfo.name,
                email = accountInfo.email,
                channelHandle = accountInfo.channelHandle,
                avatarUrl = MusicMapper.upgradeThumbnail(accountInfo.thumbnailUrl),
                isPremium = false,
            )
            applySessionToInnerTube(baseFinalSession)
            premiumDetectionConclusive = false
            val isPremium = resolvePremiumStatus(menuRawText, fallback = false)
            val finalSession = baseFinalSession.copy(isPremium = isPremium)
            activeSession = finalSession
            sessionStore.save(finalSession)

            val profile = AccountProfile(
                name = accountInfo.name,
                email = accountInfo.email,
                channelHandle = accountInfo.channelHandle,
                avatarUrl = MusicMapper.upgradeThumbnail(accountInfo.thumbnailUrl),
                authUser = safeAuthUser,
                pageId = resolvedPageId,
                isPremium = isPremium,
            )
            cachedHomeChips = null
            _accountState.value = AccountState(
                isSignedIn = true,
                isAuthenticating = false,
                profile = profile,
                availableAccounts = accounts,
            )
            profile
        }.onFailure { err ->
            clearInnerTubeSession()
            activeSession = null
            premiumDetectionConclusive = false
            _accountState.value = AccountState(
                isSignedIn = false,
                isAuthenticating = false,
                errorMessage = err.message ?: "Sign-in failed",
            )
        }
    }

    private suspend fun extractSafeApiError(response: HttpResponse): String? = runCatching {
        val text = response.bodyAsText()
        if (text.isBlank()) return@runCatching null
        val root = json.parseToJsonElement(text)
        val errorObj = (root as? kotlinx.serialization.json.JsonObject)?.get("error")
            as? kotlinx.serialization.json.JsonObject
        val status = (errorObj?.get("status") as? kotlinx.serialization.json.JsonPrimitive)?.content
        val msg = (errorObj?.get("message") as? kotlinx.serialization.json.JsonPrimitive)?.content
        val combined = listOfNotNull(status, msg).joinToString(" - ").take(120)
        combined.takeIf { it.isNotBlank() }
    }.getOrNull()

    suspend fun refreshAccountIfSignedIn() = withContext(Dispatchers.IO) {
        val current = activeSession ?: return@withContext
        if (!current.hasValidAuthCookie) {
            signOut()
            return@withContext
        }
        runCatching {
            val menuResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
            if (menuResponse.status.isSuccess()) {
                val menuRawText = menuResponse.bodyAsText()
                val menuBody = json.decodeFromString<AccountMenuResponse>(menuRawText)
                val accountInfo = menuBody.actions
                    .firstOrNull()
                    ?.openPopupAction
                    ?.popup
                    ?.multiPageMenuRenderer
                    ?.header
                    ?.activeAccountHeaderRenderer
                    ?.toAccountInfo()
                if (accountInfo != null) {
                    val isPremium = resolvePremiumStatus(menuRawText, fallback = current.isPremium)
                    val accounts = fetchAvailableAccounts()
                    val updated = current.copy(
                        accountName = accountInfo.name,
                        email = accountInfo.email,
                        channelHandle = accountInfo.channelHandle,
                        avatarUrl = MusicMapper.upgradeThumbnail(accountInfo.thumbnailUrl),
                        isPremium = isPremium,
                    )
                    activeSession = updated
                    sessionStore.save(updated)
                    _accountState.update { state ->
                        state.copy(
                            isSignedIn = true,
                            profile = AccountProfile(
                                name = accountInfo.name,
                                email = accountInfo.email,
                                channelHandle = accountInfo.channelHandle,
                                avatarUrl = MusicMapper.upgradeThumbnail(accountInfo.thumbnailUrl),
                                authUser = updated.authUser,
                                pageId = updated.pageId,
                                isPremium = isPremium,
                            ),
                            availableAccounts = accounts.ifEmpty { state.availableAccounts },
                        )
                    }
                }
            }
        }
        loadAccountLibrary()
    }

    private suspend fun resolvePremiumStatus(menuRawJson: String, fallback: Boolean): Boolean {
        PremiumAccountDetector.detectFromAccountMenuJson(menuRawJson)?.let {
            premiumDetectionConclusive = true
            return it
        }
        val homeRawJson = runCatching {
            val homeResponse = innerTube.browse(
                YouTubeClient.WEB_REMIX,
                "FEmusic_home",
                null,
                null,
                true,
            )
            if (homeResponse.status.isSuccess()) homeResponse.bodyAsText() else null
        }.getOrNull()
        PremiumAccountDetector.detectFromHomeJson(homeRawJson)?.let {
            premiumDetectionConclusive = true
            return it
        }
        premiumDetectionConclusive = false
        return fallback
    }

    suspend fun markAccountPremiumConfirmed() {
        premiumDetectionConclusive = true
        val current = activeSession ?: return
        if (current.isPremium) return
        val updated = current.copy(isPremium = true)
        activeSession = updated
        withContext(Dispatchers.IO) {
            sessionStore.save(updated)
        }
        _accountState.update { state ->
            state.copy(
                profile = state.profile?.copy(isPremium = true),
            )
        }
    }

    suspend fun switchAccount(option: AccountOption): Result<AccountProfile> = withContext(Dispatchers.IO) {
        val current = activeSession ?: return@withContext Result.failure(IllegalStateException("Not signed in"))
        _accountState.update { it.copy(isAuthenticating = true, errorMessage = null) }
        runCatching {
            val updated = current.copy(
                dataSyncId = AuthValidation.normalizeDataSyncId(option.dataSyncId) ?: current.dataSyncId,
                pageId = option.pageId,
                accountName = option.name,
                channelHandle = option.channelHandle,
                avatarUrl = MusicMapper.upgradeThumbnail(option.avatarUrl) ?: current.avatarUrl,
            )
            applySessionToInnerTube(updated)
            premiumDetectionConclusive = false

            val menuResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
            val menuRawText = if (menuResponse.status.isSuccess()) menuResponse.bodyAsText() else null
            val info = if (menuRawText != null) {
                runCatching {
                    json.decodeFromString<AccountMenuResponse>(menuRawText)
                        .actions.firstOrNull()?.openPopupAction?.popup?.multiPageMenuRenderer
                        ?.header?.activeAccountHeaderRenderer?.toAccountInfo()
                }.getOrNull()
            } else {
                null
            }
            val isPremium = if (menuRawText != null) {
                resolvePremiumStatus(menuRawText, fallback = false)
            } else {
                false
            }

            val saved = updated.copy(
                accountName = info?.name ?: updated.accountName,
                email = info?.email ?: updated.email,
                channelHandle = info?.channelHandle ?: updated.channelHandle,
                avatarUrl = MusicMapper.upgradeThumbnail(info?.thumbnailUrl) ?: updated.avatarUrl,
                isPremium = isPremium,
            )
            activeSession = saved
            sessionStore.save(saved)
            cachedHomeChips = null

            val refreshedAccounts = _accountState.value.availableAccounts.map { acct ->
                acct.copy(isSelected = acct.id == option.id)
            }
            val profile = AccountProfile(
                name = saved.accountName ?: option.name,
                email = saved.email,
                channelHandle = saved.channelHandle,
                avatarUrl = saved.avatarUrl,
                authUser = saved.authUser,
                pageId = saved.pageId,
                isPremium = isPremium,
            )
            _accountState.update {
                it.copy(
                    isSignedIn = true,
                    isAuthenticating = false,
                    profile = profile,
                    availableAccounts = refreshedAccounts,
                )
            }
            profile
        }.onFailure { err ->
            applySessionToInnerTube(current)
            _accountState.update {
                it.copy(isAuthenticating = false, errorMessage = err.message ?: "Could not switch account")
            }
        }
    }

    suspend fun signOut() {
        withContext(Dispatchers.IO) {
            clearInnerTubeSession()
            activeSession = null
            premiumDetectionConclusive = false
            cachedHomeChips = null
            sessionStore.clear()
        }
        withContext(Dispatchers.Main.immediate) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
        }
        _accountState.value = AccountState()
    }

    private suspend fun fetchAvailableAccounts(): List<AccountOption> = runCatching {
        val response = innerTube.accountsList(YouTubeClient.WEB_REMIX)
        if (!response.status.isSuccess()) return@runCatching emptyList()
        val parsed = json.decodeFromString<AccountsListResponse>(response.bodyAsText())
        parsed.extractAccounts().mapIndexed { index, account ->
            val uniqueId = account.pageId?.takeIf { it.isNotBlank() }
                ?: account.dataSyncId?.takeIf { it.isNotBlank() }
                ?: "${account.name}_$index"
            AccountOption(
                id = uniqueId,
                name = account.displayName.ifBlank { account.name },
                byline = account.byline,
                channelHandle = account.channelHandle,
                avatarUrl = MusicMapper.upgradeThumbnail(account.thumbnailUrl),
                isSelected = account.isSelected,
                pageId = account.pageId,
                dataSyncId = account.dataSyncId,
            )
        }
    }.getOrDefault(emptyList())

    private suspend fun collectAllItems(
        first: ItemsPage<YTItem>,
        setLogin: Boolean,
        maxPages: Int = 40,
    ): Pair<List<YTItem>, Boolean> {
        val collected = ArrayList<YTItem>(first.items.size)
        collected.addAll(first.items)
        val seenTokens = mutableSetOf<String>()
        var continuation = first.continuation
        var pagesFetched = 1
        while (continuation != null && pagesFetched < maxPages) {
            val token = continuation.token
            if (token.isBlank() || !seenTokens.add(token)) break
            val nextPage = runCatching {
                innerTube.moreItems(continuation, setLogin = setLogin)
            }.getOrNull() ?: break
            if (nextPage.items.isEmpty()) break
            collected.addAll(nextPage.items)
            continuation = nextPage.continuation
            pagesFetched++
        }
        return collected to (continuation != null)
    }

    private suspend fun collectAllSectionItems(
        firstPage: BrowsePage,
        setLogin: Boolean,
        maxPages: Int = 15,
    ): List<YTItem> {
        val collected = mutableListOf<YTItem>()
        val seenTokens = mutableSetOf<String>()
        var pagesFetched = 1

        suspend fun drainSectionContinuation(initial: PageContinuation?) {
            var cont = initial
            while (cont != null && pagesFetched < maxPages) {
                val token = cont.token
                if (token.isBlank() || !seenTokens.add(token)) break
                val nextItems = runCatching {
                    innerTube.moreItems(cont, setLogin = setLogin)
                }.getOrNull() ?: break
                if (nextItems.items.isEmpty()) break
                collected.addAll(nextItems.items)
                cont = nextItems.continuation
                pagesFetched++
            }
        }

        for (section in firstPage.sections) {
            collected.addAll(section.items)
            drainSectionContinuation(section.continuation)
        }

        var pageCont = firstPage.continuation
        while (pageCont != null && pagesFetched < maxPages) {
            val token = pageCont.token
            if (token.isBlank() || !seenTokens.add(token)) break
            val nextPage = runCatching {
                innerTube.moreSections(pageCont, setLogin = setLogin)
            }.getOrNull() ?: break
            pagesFetched++
            var addedAny = false
            for (section in nextPage.sections) {
                if (section.items.isNotEmpty()) {
                    collected.addAll(section.items)
                    addedAny = true
                }
                drainSectionContinuation(section.continuation)
            }
            if (!addedAny) break
            pageCont = nextPage.continuation
        }
        return collected
    }

    suspend fun loadAccountLibrary(): Result<AccountLibraryData> = withContext(Dispatchers.IO) {
        if (activeSession?.hasValidAuthCookie != true) {
            return@withContext Result.failure(IllegalStateException("Not signed in"))
        }
        _accountState.update { it.copy(library = it.library.copy(isLoading = true, errorMessage = null)) }
        runCatching {
            coroutineScope {
                val likedDeferred = async {
                    runCatching {
                        val page = innerTube.playlistPage("LM", setLogin = true)
                        if (page != null) {
                            val (allItems, _) = collectAllItems(page.items, setLogin = true, maxPages = 40)
                            allItems
                                .filterIsInstance<SongItem>()
                                .map { it.toTrack() }
                                .distinctBy { it.id }
                        } else {
                            emptyList()
                        }
                    }.getOrNull()
                }
                val playlistsDeferred = async {
                    runCatching {
                        val page = innerTube.browsePage("FEmusic_liked_playlists", setLogin = true)
                        collectAllSectionItems(page, setLogin = true, maxPages = 15)
                            .filterIsInstance<PlaylistItem>()
                            .mapNotNull { it.toMediaCardItem() }
                            .distinctBy { it.id }
                    }.getOrNull()
                }
                val albumsDeferred = async {
                    runCatching {
                        val page = innerTube.browsePage("FEmusic_liked_albums", setLogin = true)
                        collectAllSectionItems(page, setLogin = true, maxPages = 15)
                            .filterIsInstance<AlbumItem>()
                            .mapNotNull { it.toMediaCardItem() }
                            .distinctBy { it.id }
                    }.getOrNull()
                }
                val artistsDeferred = async {
                    runCatching {
                        val page = innerTube.browsePage("FEmusic_library_corpus_track_artists", setLogin = true)
                        collectAllSectionItems(page, setLogin = true, maxPages = 15)
                            .filterIsInstance<ArtistItem>()
                            .mapNotNull { it.toMediaCardItem() }
                            .distinctBy { it.id }
                    }.getOrNull()
                }
                val historyDeferred = async {
                    runCatching {
                        val page = innerTube.browsePage("FEmusic_history", setLogin = true)
                        collectAllSectionItems(page, setLogin = true, maxPages = 15)
                            .filterIsInstance<SongItem>()
                            .map { it.toTrack() }
                            .distinctBy { it.id }
                    }.getOrNull()
                }

                val prev = _accountState.value.library
                val liked = likedDeferred.await()
                val playlists = playlistsDeferred.await()
                val albums = albumsDeferred.await()
                val artists = artistsDeferred.await()
                val history = historyDeferred.await()

                val allFailed = liked == null && playlists == null && albums == null && artists == null && history == null
                val data = AccountLibraryData(
                    likedSongs = liked ?: prev.likedSongs,
                    playlists = playlists ?: prev.playlists,
                    albums = albums ?: prev.albums,
                    artists = artists ?: prev.artists,
                    history = history ?: prev.history,
                    isLoading = false,
                    errorMessage = if (allFailed) "Could not refresh library. Check connection." else null,
                )
                _accountState.update { it.copy(library = data) }
                data
            }
        }.onFailure { err ->
            _accountState.update {
                it.copy(
                    library = it.library.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Failed to load library",
                    ),
                )
            }
        }
    }

    suspend fun likeTrack(track: Track): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to like songs"))
        runCatching {
            val response = innerTube.likeVideo(YouTubeClient.WEB_REMIX, track.id)
            ensureSuccess(response, "Could not like song")
            _accountState.update { state ->
                val updated = (listOf(track) + state.library.likedSongs.filterNot { it.id == track.id })
                state.copy(library = state.library.copy(likedSongs = updated))
            }
        }
    }

    suspend fun unlikeTrack(track: Track): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to update likes"))
        runCatching {
            val response = innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, track.id)
            ensureSuccess(response, "Could not remove like")
            _accountState.update { state ->
                val updated = state.library.likedSongs.filterNot { it.id == track.id }
                state.copy(library = state.library.copy(likedSongs = updated))
            }
        }
    }

    suspend fun likePlaylist(playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to save playlists"))
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val response = innerTube.likePlaylist(YouTubeClient.WEB_REMIX, cleanId)
            ensureSuccess(response, "Could not save playlist")
            loadAccountLibrary()
            Unit
        }
    }

    suspend fun unlikePlaylist(playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to update playlists"))
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val response = innerTube.unlikePlaylist(YouTubeClient.WEB_REMIX, cleanId)
            ensureSuccess(response, "Could not remove saved playlist")
            _accountState.update { state ->
                val updated = state.library.playlists.filterNot {
                    it.playlistId?.removePrefix("VL") == cleanId || it.browseId?.removePrefix("VL") == cleanId
                }
                state.copy(library = state.library.copy(playlists = updated))
            }
        }
    }

    suspend fun createPlaylist(title: String): Result<String> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to create playlists"))
        val cleanTitle = AuthValidation.sanitizePlaylistTitle(title)
            ?: return@withContext Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
        runCatching {
            val response = innerTube.createPlaylist(YouTubeClient.WEB_REMIX, cleanTitle)
            ensureSuccess(response, "Could not create playlist")
            val created = json.decodeFromString<CreatePlaylistResponse>(response.bodyAsText())
            loadAccountLibrary()
            created.playlistId
        }
    }

    suspend fun renamePlaylist(playlistId: String, newTitle: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to rename playlists"))
        val cleanTitle = AuthValidation.sanitizePlaylistTitle(newTitle)
            ?: return@withContext Result.failure(IllegalArgumentException("Playlist name cannot be empty"))
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val response = innerTube.renamePlaylist(YouTubeClient.WEB_REMIX, cleanId, cleanTitle)
            ensureSuccess(response, "Could not rename playlist")
            loadAccountLibrary()
            Unit
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to delete playlists"))
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val response = innerTube.deletePlaylist(YouTubeClient.WEB_REMIX, cleanId)
            ensureSuccess(response, "Could not delete playlist")
            _accountState.update { state ->
                val updated = state.library.playlists.filterNot {
                    it.playlistId?.removePrefix("VL") == cleanId || it.browseId?.removePrefix("VL") == cleanId
                }
                state.copy(library = state.library.copy(playlists = updated))
            }
        }
    }

    suspend fun addTrackToPlaylist(playlistId: String, videoId: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to edit playlists"))
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val response = innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, cleanId, videoId)
            ensureSuccess(response, "Could not add song to playlist")
        }
    }

    suspend fun removeTrackFromPlaylist(
        playlistId: String,
        videoId: String,
        setVideoId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to edit playlists"))
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val response = innerTube.removePlaylistSong(YouTubeClient.WEB_REMIX, cleanId, videoId, setVideoId)
            ensureSuccess(response, "Could not remove song from playlist")
        }
    }

    suspend fun subscribeArtist(channelId: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to subscribe"))
        runCatching {
            val response = innerTube.subscribeChannel(YouTubeClient.WEB_REMIX, channelId, null)
            ensureSuccess(response, "Could not subscribe to artist")
            loadAccountLibrary()
            Unit
        }
    }

    suspend fun unsubscribeArtist(channelId: String): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to update subscriptions"))
        runCatching {
            val response = innerTube.unsubscribeChannel(YouTubeClient.WEB_REMIX, channelId, null)
            ensureSuccess(response, "Could not unsubscribe from artist")
            _accountState.update { state ->
                val updated = state.library.artists.filterNot { it.browseId == channelId }
                state.copy(library = state.library.copy(artists = updated))
            }
        }
    }

    private fun ensureSignedIn(): AccountSession? = activeSession?.takeIf { it.hasValidAuthCookie }

    private fun ensureSuccess(response: HttpResponse, fallbackMessage: String) {
        if (!response.status.isSuccess()) {
            error("$fallbackMessage (${response.status.value})")
        }
    }

    fun captureSessionSnapshot(): InnerTube.SessionSnapshot? {
        if (activeSession?.hasValidAuthCookie != true) return null
        return runCatching { innerTube.sessionSnapshot() }.getOrNull()
    }

    suspend fun reportPlaybackStart(
        playbackUrl: String,
        cpn: String,
        playlistId: String?,
        session: InnerTube.SessionSnapshot,
        positionMs: Long,
        itag: Int?,
    ): Int = withContext(Dispatchers.IO) {
        runCatching {
            innerTube.registerPlaybackWithSession(
                YouTubeClient.WEB_REMIX,
                playbackUrl,
                cpn,
                playlistId?.removePrefix("VL"),
                session,
                com.noah060315.oneuimusic.player.WatchtimeSchedule.formatSeconds(positionMs),
                false,
                itag,
            ).status.value
        }.getOrDefault(-1)
    }

    suspend fun reportWatchtime(
        watchtimeUrl: String,
        cpn: String,
        startPositionMs: Long,
        endPositionMs: Long,
        currentPositionMs: Long,
        realElapsedMs: Long,
        isFinal: Boolean,
        itag: Int?,
        session: InnerTube.SessionSnapshot,
    ): Int = withContext(Dispatchers.IO) {
        runCatching {
            innerTube.registerWatchtimeWithSession(
                YouTubeClient.WEB_REMIX,
                watchtimeUrl,
                cpn,
                com.noah060315.oneuimusic.player.WatchtimeSchedule.formatSeconds(startPositionMs),
                com.noah060315.oneuimusic.player.WatchtimeSchedule.formatSeconds(endPositionMs),
                com.noah060315.oneuimusic.player.WatchtimeSchedule.formatSeconds(currentPositionMs),
                com.noah060315.oneuimusic.player.WatchtimeSchedule.formatSeconds(realElapsedMs),
                isFinal,
                itag,
                session,
            ).status.value
        }.getOrDefault(-1)
    }

    suspend fun dislikeTrack(track: Track): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to send dislikes"))
        runCatching {
            val response = innerTube.dislikeVideo(YouTubeClient.WEB_REMIX, track.id)
            ensureSuccess(response, "Could not dislike song")
            _accountState.update { state ->
                val updatedLikes = state.library.likedSongs.filterNot { it.id == track.id }
                state.copy(library = state.library.copy(likedSongs = updatedLikes))
            }
        }
    }

    suspend fun loadHome(chipParams: String? = null, fallbackQuery: String? = null): Result<HomeFeedData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val isSignedIn = activeSession?.hasValidAuthCookie == true
                val page = innerTube.browsePage("FEmusic_home", params = chipParams, setLogin = isSignedIn)
                var mapped = MusicMapper.mapHomePage(page, preservedChips = cachedHomeChips)
                if (page.chips.isNotEmpty() && chipParams == null) {
                    cachedHomeChips = mapped.chips
                }
                if (!mapped.isLive && !fallbackQuery.isNullOrBlank()) {
                    val searchRes = innerTube.searchPage(fallbackQuery, SearchFilter.SONGS)
                    val songs = searchRes.items.mapNotNull { it.toMediaCardItem(defaultBadge = null) }
                    mapped = mapped.copy(
                        banners = MusicMapper.buildHeroBanners(
                            quickPicks = emptyList(),
                            listenAgain = songs.take(10),
                            mixedForYou = songs.drop(2).take(6),
                            extraSections = emptyList(),
                        ),
                        listenAgain = songs.take(10).ifEmpty { mapped.listenAgain },
                        mixedForYou = songs.drop(2).take(6).ifEmpty { mapped.mixedForYou },
                        isLive = songs.isNotEmpty(),
                    )
                } else if (mapped.isLive) {
                    // Auto-fetch the first 2 algorithmic continuation pages so Quick picks & full YTM shelves show immediately.
                    var fetches = 0
                    while (fetches < 2 && mapped.hasMore) {
                        val token = mapped.continuationToken ?: break
                        val nextPage = runCatching {
                            innerTube.moreSections(
                                PageContinuation(token = token, visitorData = mapped.continuationVisitorData),
                                setLogin = isSignedIn,
                            )
                        }.getOrNull() ?: break
                        val merged = MusicMapper.mergeHomeContinuation(mapped, nextPage)
                        if (merged.continuationToken == token) {
                            mapped = merged.copy(continuationToken = null)
                            break
                        }
                        mapped = merged
                        fetches++
                    }
                }
                mapped
            }
        }

    suspend fun loadHomeContinuation(current: HomeFeedData): Result<HomeFeedData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = current.continuationToken ?: return@runCatching current
                val isSignedIn = activeSession?.hasValidAuthCookie == true
                val nextPage = innerTube.moreSections(
                    PageContinuation(token = token, visitorData = current.continuationVisitorData),
                    setLogin = isSignedIn,
                )
                val merged = MusicMapper.mergeHomeContinuation(current, nextPage)
                if (merged.continuationToken == token) merged.copy(continuationToken = null) else merged
            }
        }

    suspend fun loadBrowseSection(browseId: String, params: String?, fallbackTitle: String): Result<DetailPageData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val isSignedIn = activeSession?.hasValidAuthCookie == true
                val page = innerTube.browsePage(browseId, params = params, setLogin = isSignedIn)
                val tracks = collectAllSectionItems(page, setLogin = isSignedIn, maxPages = 10)
                    .filterIsInstance<SongItem>()
                    .distinctBy { it.id }
                    .map { it.toTrack() }
                DetailPageData(
                    id = browseId,
                    title = page.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                    subtitle = if (tracks.size == 1) "1 song" else "${tracks.size} songs",
                    thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                    tracks = tracks,
                    kind = MediaKind.PLAYLIST,
                )
            }
        }

    suspend fun loadDiscover(): Result<DiscoverFeedData> = withContext(Dispatchers.IO) {
        runCatching {
            val isSignedIn = activeSession?.hasValidAuthCookie == true
            coroutineScope {
                val chartsDeferred = async {
                    runCatching { innerTube.browsePage("FEmusic_charts", setLogin = isSignedIn) }.getOrNull()
                }
                val moodsDeferred = async {
                    runCatching { innerTube.browsePage("FEmusic_moods_and_genres", setLogin = isSignedIn) }.getOrNull()
                }

                val chartsPage = chartsDeferred.await()
                val moodsPage = moodsDeferred.await()

                val moods = moodsPage?.sections
                    ?.flatMap { it.items }
                    ?.mapNotNull { it.toMediaCardItem() }
                    ?.take(18)
                    .orEmpty()

                val chartSections = chartsPage?.sections
                    ?.mapNotNull { it.toFeedSection() }
                    .orEmpty()

                DiscoverFeedData(
                    moodsAndGenres = moods,
                    chartSections = chartSections,
                    isLive = chartsSectionsNotEmpty(chartSections) || moodsPage != null,
                )
            }
        }
    }

    private fun chartsSectionsNotEmpty(sections: List<com.noah060315.oneuimusic.data.model.FeedSection>): Boolean =
        sections.any { it.items.isNotEmpty() }

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
        songVersionsOnly: Boolean = false,
    ): Result<List<MediaCardItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val effectiveFilter = if (songVersionsOnly && filter == null) SearchFilter.SONGS else filter
                val page = innerTube.searchPage(query = query, filter = effectiveFilter)
                val mapped = page.items.mapNotNull { it.toMediaCardItem() }
                if (songVersionsOnly && filter != SearchFilter.VIDEOS) {
                    SongVersionFilter.filterCards(
                        items = mapped,
                        songVersionsOnly = true,
                        keepOriginalIfAllFiltered = false,
                    )
                } else {
                    mapped
                }
            }
        }

    suspend fun resolveSearchPlayableTrack(
        query: String,
        songVersionsOnly: Boolean = false,
    ): Track? = withContext(Dispatchers.IO) {
        runCatching {
            val page = innerTube.searchPage(query = query, filter = SearchFilter.SONGS)
            val songs = page.items.filterIsInstance<SongItem>()
            val chosen = if (songVersionsOnly) {
                songs.firstOrNull { SongVersionFilter.isStrictSongVersion(it.musicVideoType) }
                    ?: songs.firstOrNull { !SongVersionFilter.isVideoVersion(it.musicVideoType, it.title) }
                    ?: songs.firstOrNull()
            } else {
                songs.firstOrNull()
            }
            chosen?.toTrack()
        }.getOrNull()
    }

    suspend fun resolveSongVersion(track: Track): Track? = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = SongVersionFilter.cleanTitleForSongLookup(track.title)
            val artist = track.artist.substringBefore(",").substringBefore("•").trim()
            val query = listOf(cleanTitle, artist).filter { it.isNotBlank() }.joinToString(" ")
            if (query.isBlank()) return@runCatching null
            val page = innerTube.searchPage(query = query, filter = SearchFilter.SONGS)
            val songs = page.items.filterIsInstance<SongItem>()
            SongVersionFilter.pickBestSongMatch(track, songs)?.toTrack()
        }.getOrNull()
    }

    suspend fun loadAlbum(browseId: String): Result<DetailPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val isSignedIn = activeSession?.hasValidAuthCookie == true
            val page = innerTube.albumPage(browseId)
                ?: error("Album not found")
            val albumThumb = MusicMapper.upgradeThumbnail(page.album.thumbnail)
            val allSongs = page.songs.toMutableList()
            val seenTokens = mutableSetOf<String>()
            var continuation = page.songsContinuation
            var pagesFetched = 1
            while (continuation != null && pagesFetched < 20) {
                val token = continuation.token
                if (token.isBlank() || !seenTokens.add(token)) break
                val nextPage = runCatching {
                    innerTube.moreItems(continuation, setLogin = isSignedIn)
                }.getOrNull() ?: break
                val moreSongs = nextPage.items.filterIsInstance<SongItem>()
                if (moreSongs.isEmpty()) break
                moreSongs.forEach { song ->
                    allSongs.add(
                        song.copy(
                            thumbnail = song.thumbnail ?: page.album.thumbnail,
                            artists = song.artists.ifEmpty { page.album.artists },
                            album = song.album ?: com.metrolist.innertubex.pages.AlbumRef(page.album.title, browseId),
                        ),
                    )
                }
                continuation = nextPage.continuation
                pagesFetched++
            }
            val tracks = allSongs.map { song ->
                val base = song.toTrack()
                if (base.thumbnailUrl.isNullOrBlank()) base.copy(thumbnailUrl = albumThumb) else base
            }
            val artist = page.album.artists.joinToString(", ") { it.name }.ifBlank { "Album" }
            val countLabel = if (tracks.size == 1) "1 song" else "${tracks.size} songs"
            val sub = buildString {
                append(artist)
                page.album.year?.let { append(" • $it") }
                append(" • $countLabel")
            }
            DetailPageData(
                id = browseId,
                title = page.album.title,
                subtitle = sub,
                description = page.description,
                thumbnailUrl = albumThumb,
                tracks = tracks,
                kind = MediaKind.ALBUM,
            )
        }
    }

    suspend fun loadPlaylist(playlistId: String): Result<DetailPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val isSignedIn = activeSession?.hasValidAuthCookie == true
            val page = innerTube.playlistPage(cleanId, setLogin = isSignedIn)
                ?: error("Playlist not found")
            val (allItems, hasMore) = collectAllItems(page.items, setLogin = isSignedIn, maxPages = 40)
            val tracks = allItems.filterIsInstance<SongItem>().map { it.toTrack() }
            val countLabel = "${tracks.size}${if (hasMore) "+" else ""} ${if (tracks.size == 1) "song" else "songs"}"
            val authorName = page.playlist.author?.name?.takeIf { it.isNotBlank() && cleanId != "LM" }
            val sub = if (authorName != null) "$authorName • $countLabel" else countLabel
            val canEdit = isSignedIn &&
                cleanId != "LM" &&
                tracks.any { !it.playlistSetVideoId.isNullOrBlank() }
            DetailPageData(
                id = cleanId,
                title = page.playlist.title,
                subtitle = sub,
                description = page.description,
                thumbnailUrl = MusicMapper.upgradeThumbnail(page.playlist.thumbnail)
                    ?: tracks.firstOrNull()?.thumbnailUrl,
                tracks = tracks,
                kind = MediaKind.PLAYLIST,
                isUserEditablePlaylist = canEdit,
            )
        }
    }

    suspend fun loadArtist(browseId: String): Result<DetailPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val page = innerTube.artistPage(browseId)
                ?: error("Artist not found")
            val tracks = page.sections
                .flatMap { it.items }
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
                .map { it.toTrack() }
            DetailPageData(
                id = browseId,
                title = page.artist.title,
                subtitle = page.subscriberCountText ?: "Artist",
                description = page.description,
                thumbnailUrl = MusicMapper.upgradeThumbnail(page.artist.thumbnail),
                tracks = tracks,
                kind = MediaKind.ARTIST,
            )
        }
    }

    suspend fun loadWatchQueue(
        videoId: String,
        playlistId: String? = null,
        songVersionsOnly: Boolean = false,
    ): List<Track> = withContext(Dispatchers.IO) {
        runCatching {
            val queue = innerTube.watchQueue(videoId = videoId, playlistId = playlistId?.removePrefix("VL"))
            val tracks = queue.items.items.map { it.toTrack() }
            SongVersionFilter.filterTracks(
                tracks = tracks,
                songVersionsOnly = songVersionsOnly,
                keepOriginalIfAllFiltered = true,
            )
        }.getOrDefault(emptyList())
    }

    suspend fun loadLyrics(videoId: String): LyricsState = withContext(Dispatchers.IO) {
        runCatching {
            val queue = innerTube.watchQueue(videoId = videoId)
            val browseId = queue.lyricsBrowseId ?: return@runCatching LyricsState()
            val synced = runCatching { innerTube.syncedLyrics(browseId) }.getOrNull()
            if (synced != null && synced.lines.isNotEmpty()) {
                LyricsState(
                    isLoading = false,
                    syncedLines = synced.lines.map { line ->
                        TimedLyricLine(
                            text = line.text,
                            startMillis = line.startMillis,
                            endMillis = line.endMillis,
                        )
                    },
                )
            } else {
                val plain = runCatching { innerTube.lyrics(browseId) }.getOrNull()
                LyricsState(isLoading = false, plainText = plain?.text)
            }
        }.getOrDefault(LyricsState())
    }

    suspend fun resolveStream(
        videoId: String,
        quality: PreferredAudioQuality,
        excludedClients: Set<String> = emptySet(),
    ): PlayableStream = withContext(Dispatchers.IO) {
        val isSignedIn = activeSession?.hasValidAuthCookie == true
        val isPremiumAccount = activeSession?.isPremium == true
        val mappedQuality = when (quality) {
            PreferredAudioQuality.AUTO -> if (isPremiumAccount) AudioQuality.HIGH else AudioQuality.AUTO
            PreferredAudioQuality.HIGH -> AudioQuality.HIGH
            PreferredAudioQuality.LOW -> AudioQuality.LOW
        }
        val shouldTryPremium = isSignedIn &&
            mappedQuality == AudioQuality.HIGH &&
            (isPremiumAccount || !premiumDetectionConclusive)

        if (shouldTryPremium) {
            val premiumResult = runCatching {
                streams.resolve(
                    videoId = videoId,
                    hints = ContentHints(wantVideo = false).withPremium(true),
                    audioQuality = AudioQuality.HIGH,
                    excludedClients = excludedClients,
                )
            }.getOrNull()
            if (premiumResult != null) {
                val bitrateKbps = premiumResult.stream.bitrate?.div(1000)?.takeIf { it > 0 }
                if (PremiumAccountDetector.isPremiumStreamFormat(premiumResult.stream.itag, bitrateKbps)) {
                    markAccountPremiumConfirmed()
                } else if (!isPremiumAccount) {
                    premiumDetectionConclusive = true
                }
                return@withContext premiumResult
            }
            if (!isPremiumAccount) {
                premiumDetectionConclusive = true
            }
        }
        streams.resolve(
            videoId = videoId,
            hints = ContentHints(wantVideo = false),
            audioQuality = mappedQuality,
            excludedClients = excludedClients,
        )
    }

    suspend fun close() {
        runCatching { streams.close() }
        runCatching { innerTube.close() }
        runCatching { httpClient.close() }
    }
}
