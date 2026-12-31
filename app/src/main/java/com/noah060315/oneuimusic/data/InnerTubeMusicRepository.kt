package com.noah060315.oneuimusic.data

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PlayableStream
import com.metrolist.innertubex.extraction.StreamDiagnostics
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.YouTubeStreams
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.potoken.WebViewTokenProvider
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.AccountMenuResponse
import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.innertubex.models.response.CreatePlaylistResponse
import com.metrolist.innertubex.models.response.PlayerResponse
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
import com.metrolist.innertubex.pages.moreQueue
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
import com.noah060315.oneuimusic.data.model.ArtistPageData
import com.noah060315.oneuimusic.data.model.ArtistUiModel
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
import com.noah060315.oneuimusic.player.LightweightPlaybackTracking
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Wraps `InnerTube` + `InnerTubeExtractor` / `YouTubeStreams` (with `WebViewTokenProvider`) for all
 * YouTube Music browse, search, lyrics, queue, authenticated library, account mutations, and audio
 * stream calls. Never logs cookies, auth values, PO tokens, signed URLs, or media titles.
 */
data class ResolvedPlayableStream(
    val playable: PlayableStream,
    val qualityMode: String,
    val resolutionNote: String? = null,
)

data class PlaylistContinuationBatch(
    val tracks: List<Track>,
    val nextToken: String?,
    val nextVisitorData: String?,
)

class InnerTubeMusicRepository(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
    private val sessionStore = AccountSessionStore(appContext)
    private val repositoryExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("InnerTubeMusicRepo", "Unhandled repository coroutine exception", throwable)
    }
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + repositoryExceptionHandler)

    private val logger = InnerTubeLogger { event ->
        when (event.level) {
            InnerTubeLogLevel.WARN -> Log.w("InnerTubeX/${event.tag}", event.message)
            InnerTubeLogLevel.ERROR -> Log.e("InnerTubeX/${event.tag}", event.message)
            else -> Unit
        }
    }

    private val sharedConnectionPool = ConnectionPool(10, 5, TimeUnit.MINUTES)

    private val baseOkHttpClient = OkHttpClient.Builder()
        .dns(Ipv4PreferredDns())
        .connectionPool(sharedConnectionPool)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val apiOkHttpClient = baseOkHttpClient.newBuilder()
        .cache(Cache(File(appContext.cacheDir, "innertube_http_cache"), 25L * 1024L * 1024L))
        .build()

    private val freshApiOkHttpClient = baseOkHttpClient.newBuilder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .build()
            chain.proceed(request)
        }
        .build()

    val mediaOkHttpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val httpClient = HttpClient(OkHttp) {
        expectSuccess = false
        engine { preconfigured = apiOkHttpClient }
        install(ContentNegotiation) { json(json) }
        install(ContentEncoding) {
            gzip(0.9f)
            deflate(0.8f)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000L
            connectTimeoutMillis = 15_000L
            socketTimeoutMillis = 30_000L
        }
    }

    private val freshHttpClient = HttpClient(OkHttp) {
        expectSuccess = false
        engine { preconfigured = freshApiOkHttpClient }
        install(ContentNegotiation) { json(json) }
        install(ContentEncoding) {
            gzip(0.9f)
            deflate(0.8f)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000L
            connectTimeoutMillis = 15_000L
            socketTimeoutMillis = 30_000L
        }
    }

    val innerTube: InnerTube = InnerTube(httpClient = httpClient)
    private val freshInnerTube: InnerTube = InnerTube(httpClient = freshHttpClient)

    private val tokenProvider = WebViewTokenProvider(
        context = appContext,
        logger = logger,
        serviceClass = OneUiPoTokenService::class.java,
    )

    private val playerConfigRepository = PersistentPlayerConfigRepository(appContext)
    private val remotePlayerConfigStore = RemotePlayerConfigStore(httpClient, playerConfigRepository, logger)
    private val cipherService = YouTubeCipherService(httpClient, remotePlayerConfigStore, logger)
    private val configParser = YtConfigParserImpl(httpClient, innerTube, remotePlayerConfigStore, logger, cipherService)
    private val extractor = InnerTubeExtractor(
        configParser = configParser,
        cipherService = cipherService,
        innerTube = innerTube,
        tokenProvider = tokenProvider,
        logger = logger,
    )

    val streams: YouTubeStreams = YouTubeStreams(
        innerTube = innerTube,
        tokenProvider = tokenProvider,
        logger = logger,
        playerConfigs = PlayerConfigRepository.disabled(),
    )

    private val bootstrapInstalled = AtomicBoolean(false)
    private val prewarmInProgress = AtomicBoolean(false)
    private val streamCache = StreamResolutionCache<ResolvedPlayableStream>(scope = repositoryScope)
    private val poTokenCooldown = PoTokenCooldownTracker()

    @Volatile
    private var lastWarmedSessionKey: String? = null

    private var activeSession: AccountSession? = null
    private var cachedHomeChips: List<MoodChip>? = null

    @Volatile
    private var musicMembership: MusicMembership = MusicMembership.UNKNOWN

    private val _accountState = MutableStateFlow(AccountState())
    val accountState: StateFlow<AccountState> = _accountState.asStateFlow()

    init {
        val restored = sessionStore.load()
        if (restored != null) {
            activeSession = restored
            musicMembership = if (restored.isPremium) MusicMembership.PREMIUM else MusicMembership.UNKNOWN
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

    private suspend fun ensureBootstrapCacheInstalled() {
        if (bootstrapInstalled.compareAndSet(false, true)) {
            runCatching {
                extractor.setPlayerBootstrapCache(
                    read = { playerConfigRepository.readPlayerBootstrap() },
                    write = { playerConfigRepository.writePlayerBootstrap(it) },
                )
            }.onFailure {
                bootstrapInstalled.set(false)
            }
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
        freshInnerTube.replaceSession(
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
        freshInnerTube.replaceSession(null, null, null, "0", false, null)
    }

    private fun isDynamicMixId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        val upper = id.trim().uppercase()
        return upper == "LM" ||
            upper == "VLLM" ||
            upper.startsWith("RDAMPL") ||
            upper.startsWith("RDTMAK") ||
            upper.startsWith("RDAMVM") ||
            upper.startsWith("VLM")
    }

    fun triggerPrewarmAsync(force: Boolean = false) {
        repositoryScope.launch {
            prewarm(force = force)
        }
    }

    suspend fun prewarm(force: Boolean = false) {
        if (!prewarmInProgress.compareAndSet(false, true)) return
        try {
            withContext(Dispatchers.IO) {
                ensureBootstrapCacheInstalled()
                val shouldWarmWebAuth = activeSession?.hasValidAuthCookie == true &&
                    innerTube.hasSapCookieAuth()
                val warmKey = "${innerTube.sessionSnapshot().generation}:$shouldWarmWebAuth"
                if (!force && lastWarmedSessionKey == warmKey) return@withContext
                lastWarmedSessionKey = warmKey
                runCatching {
                    if (shouldWarmWebAuth) {
                        // Full prewarm (watch config + player cipher + PO token process), never passing withPremium(true).
                        extractor.prewarm()
                    } else {
                        extractor.prewarm(ContentHints(wantVideo = false))
                    }
                }.onFailure {
                    if (lastWarmedSessionKey == warmKey) lastWarmedSessionKey = null
                }
            }
        } finally {
            prewarmInProgress.set(false)
        }
    }

    suspend fun onNetworkReconnected() {
        withContext(Dispatchers.IO) {
            streamCache.invalidateAll()
            prewarm(force = false)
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
            musicMembership = MusicMembership.UNKNOWN
            val resolvedMembership = resolveMembership(menuRawText, fallback = MusicMembership.UNKNOWN)
            musicMembership = resolvedMembership
            val isPremium = resolvedMembership == MusicMembership.PREMIUM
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
            poTokenCooldown.reset()
            streamCache.invalidateAll()
            _accountState.value = AccountState(
                isSignedIn = true,
                isAuthenticating = false,
                profile = profile,
                availableAccounts = accounts,
            )
            triggerPrewarmAsync(force = true)
            profile
        }.onFailure { err ->
            clearInnerTubeSession()
            activeSession = null
            musicMembership = MusicMembership.UNKNOWN
            poTokenCooldown.reset()
            lastWarmedSessionKey = null
            streamCache.invalidateAll()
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
        val previousMembership = musicMembership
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
                    val resolvedMembership = resolveMembership(menuRawText, fallback = musicMembership)
                    musicMembership = resolvedMembership
                    if (resolvedMembership != previousMembership) {
                        streamCache.invalidateAll()
                    }
                    val isPremium = resolvedMembership == MusicMembership.PREMIUM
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
        triggerPrewarmAsync(force = false)
        loadAccountLibrary()
    }

    private suspend fun resolveMembership(menuRawJson: String, fallback: MusicMembership): MusicMembership {
        val fromMenu = PremiumAccountDetector.parseMembershipFromAccountMenuJson(menuRawJson)
        if (fromMenu != MusicMembership.UNKNOWN) return fromMenu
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
        return when (PremiumAccountDetector.detectFromHomeJson(homeRawJson)) {
            true -> MusicMembership.PREMIUM
            false, null -> fallback
        }
    }

    suspend fun markAccountPremiumConfirmed() {
        musicMembership = MusicMembership.PREMIUM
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
            musicMembership = MusicMembership.UNKNOWN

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
            val resolvedMembership = if (menuRawText != null) {
                resolveMembership(menuRawText, fallback = MusicMembership.UNKNOWN)
            } else {
                MusicMembership.UNKNOWN
            }
            musicMembership = resolvedMembership
            val isPremium = resolvedMembership == MusicMembership.PREMIUM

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
            poTokenCooldown.reset()
            streamCache.invalidateAll()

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
            triggerPrewarmAsync(force = true)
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
            musicMembership = MusicMembership.UNKNOWN
            cachedHomeChips = null
            poTokenCooldown.reset()
            lastWarmedSessionKey = null
            streamCache.invalidateAll()
            runCatching { tokenProvider.invalidateAttestation() }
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
        val previousSongs = _accountState.value.library.likedSongs
        _accountState.update { state ->
            val updated = listOf(track) + state.library.likedSongs.filterNot { it.id == track.id }
            state.copy(library = state.library.copy(likedSongs = updated))
        }
        runCatching {
            val response = innerTube.likeVideo(YouTubeClient.WEB_REMIX, track.id)
            ensureSuccess(response, "Could not like song")
        }.onFailure {
            _accountState.update { state ->
                state.copy(library = state.library.copy(likedSongs = previousSongs))
            }
        }
    }

    suspend fun unlikeTrack(track: Track): Result<Unit> = withContext(Dispatchers.IO) {
        ensureSignedIn() ?: return@withContext Result.failure(IllegalStateException("Sign in to update likes"))
        val previousSongs = _accountState.value.library.likedSongs
        _accountState.update { state ->
            val updated = state.library.likedSongs.filterNot { it.id == track.id }
            state.copy(library = state.library.copy(likedSongs = updated))
        }
        runCatching {
            val response = innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, track.id)
            ensureSuccess(response, "Could not remove like")
        }.onFailure {
            _accountState.update { state ->
                state.copy(library = state.library.copy(likedSongs = previousSongs))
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

    suspend fun loadHome(
        chipParams: String? = null,
        fallbackQuery: String? = null,
        forceRefresh: Boolean = false,
        previousTrackIds: Set<String> = emptySet(),
    ): Result<HomeFeedData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val isSignedIn = activeSession?.hasValidAuthCookie == true
                val client = if (forceRefresh) freshInnerTube else innerTube
                if (forceRefresh && (!isSignedIn || activeSession?.visitorData.isNullOrBlank())) {
                    runCatching { client.fetchFreshVisitorData() }.getOrNull()?.let { freshVisitor ->
                        if (activeSession != null) {
                            val updated = activeSession!!.copy(visitorData = freshVisitor)
                            activeSession = updated
                            applySessionToInnerTube(updated)
                        }
                    }
                }
                val page = client.browsePage("FEmusic_home", params = chipParams, setLogin = isSignedIn)
                var mapped = MusicMapper.mapHomePage(page, preservedChips = cachedHomeChips)
                if (page.chips.isNotEmpty() && chipParams == null) {
                    cachedHomeChips = mapped.chips
                }
                if (!mapped.isLive && !fallbackQuery.isNullOrBlank()) {
                    val searchRes = client.searchPage(fallbackQuery, SearchFilter.SONGS)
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
                    // Always fetch first continuation batch immediately (up to 2 pages on refresh).
                    var fetches = 0
                    val maxAutoFetches = if (forceRefresh) 2 else 2
                    while (fetches < maxAutoFetches && mapped.hasMore) {
                        val token = mapped.continuationToken ?: break
                        val nextPage = runCatching {
                            client.moreSections(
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
                    // If pull-to-refresh returned identical top-level track IDs, rotate/shuffle non-pinned
                    // shelves or fetch one more continuation page so fresh songs surface immediately.
                    if (forceRefresh && previousTrackIds.isNotEmpty()) {
                        val newTrackIds = (mapped.quickPicks + mapped.listenAgain + mapped.extraSections.flatMap { it.items })
                            .mapNotNull { it.videoId }
                            .toSet()
                        if (newTrackIds == previousTrackIds) {
                            if (mapped.hasMore) {
                                val token = mapped.continuationToken
                                if (!token.isNullOrBlank()) {
                                    val extraCont = runCatching {
                                        client.moreSections(
                                            PageContinuation(token = token, visitorData = mapped.continuationVisitorData),
                                            setLogin = isSignedIn,
                                        )
                                    }.getOrNull()
                                    if (extraCont != null) {
                                        val merged = MusicMapper.mergeHomeContinuation(mapped, extraCont)
                                        mapped = if (merged.continuationToken == token) {
                                            merged.copy(continuationToken = null)
                                        } else {
                                            merged
                                        }
                                    }
                                }
                            }
                            mapped = mapped.copy(
                                quickPicks = mapped.quickPicks.shuffled(),
                                extraSections = mapped.extraSections.shuffled(),
                                banners = MusicMapper.buildHeroBanners(
                                    quickPicks = mapped.quickPicks.shuffled(),
                                    listenAgain = mapped.listenAgain,
                                    mixedForYou = mapped.mixedForYou.shuffled(),
                                    extraSections = mapped.extraSections.shuffled(),
                                ).ifEmpty { mapped.banners },
                            )
                        }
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
                val client = if (isDynamicMixId(browseId)) freshInnerTube else innerTube
                val page = client.browsePage(browseId, params = params, setLogin = isSignedIn)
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
                    ?.let { MusicMapper.deduplicateMoodTiles(it) }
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
                val page = innerTube.searchPage(query = query, filter = filter)
                page.items.mapNotNull { it.toMediaCardItem() }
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

    /**
     * Resolves an official `MUSIC_VIDEO_TYPE_ATV` song counterpart without ever skipping videos:
     * 1. Inspects raw `innerTube.next(WEB_REMIX, videoId)` `singleColumnMusicWatchNextResultsRenderer`
     *    `playlistPanelVideoWrapperRenderer.counterpart` for an `ATV` counterpart.
     * 2. Falls back to `resolveSongVersion` search lookup.
     * Returns `null` if no official song counterpart exists (caller plays original video audio).
     */
    suspend fun resolveOfficialSongVersion(track: Track): Track? = withContext(Dispatchers.IO) {
        if (SongVersionFilter.isStrictSongVersion(track.musicVideoType)) {
            return@withContext track
        }
        val counterpart = runCatching {
            val response = innerTube.next(YouTubeClient.WEB_REMIX, videoId = track.id)
            if (!response.status.isSuccess()) return@runCatching null
            parseAtvCounterpartFromNextJson(response.bodyAsText(), fallbackTrack = track)
        }.getOrNull()
        if (counterpart != null && counterpart.id != track.id) {
            return@withContext counterpart
        }
        resolveSongVersion(track)
    }

    private fun parseAtvCounterpartFromNextJson(rawJson: String, fallbackTrack: Track): Track? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val results = root["contents"]
            ?.asObjectOrNull()
            ?.get("singleColumnMusicWatchNextResultsRenderer")
            ?.asObjectOrNull()
            ?: return null
        val items = results["tabbedRenderer"]
            ?.asObjectOrNull()
            ?.get("watchNextTabbedResultsRenderer")
            ?.asObjectOrNull()
            ?.get("tabs")
            ?.asArrayOrNull()
            ?.firstOrNull()
            ?.asObjectOrNull()
            ?.get("tabRenderer")
            ?.asObjectOrNull()
            ?.get("content")
            ?.asObjectOrNull()
            ?.get("musicQueueRenderer")
            ?.asObjectOrNull()
            ?.get("content")
            ?.asObjectOrNull()
            ?.get("playlistPanelRenderer")
            ?.asObjectOrNull()
            ?.get("contents")
            ?.asArrayOrNull()
            ?: return null

        for (entry in items) {
            val wrapper = entry.asObjectOrNull()?.get("playlistPanelVideoWrapperRenderer")?.asObjectOrNull() ?: continue
            val primaryVideoId = wrapper["primaryRenderer"]
                ?.asObjectOrNull()
                ?.get("playlistPanelVideoRenderer")
                ?.asObjectOrNull()
                ?.get("videoId")
                ?.asStringOrNull()
            if (primaryVideoId != null && primaryVideoId != fallbackTrack.id) continue

            val counterparts = wrapper["counterpart"]?.asArrayOrNull() ?: continue
            for (cp in counterparts) {
                val renderer = cp.asObjectOrNull()
                    ?.get("counterpartRenderer")
                    ?.asObjectOrNull()
                    ?.get("playlistPanelVideoRenderer")
                    ?.asObjectOrNull()
                    ?: continue
                val cpVideoId = renderer["videoId"]?.asStringOrNull() ?: continue
                val mvType = renderer["navigationEndpoint"]
                    ?.asObjectOrNull()
                    ?.get("watchEndpoint")
                    ?.asObjectOrNull()
                    ?.get("watchEndpointMusicSupportedConfigs")
                    ?.asObjectOrNull()
                    ?.get("watchEndpointMusicConfig")
                    ?.asObjectOrNull()
                    ?.get("musicVideoType")
                    ?.asStringOrNull()
                if (mvType == "MUSIC_VIDEO_TYPE_ATV") {
                    val title = renderer["title"]?.extractRunsText() ?: fallbackTrack.title
                    val thumb = renderer["thumbnail"]
                        ?.asObjectOrNull()
                        ?.get("thumbnails")
                        ?.asArrayOrNull()
                        ?.lastOrNull()
                        ?.asObjectOrNull()
                        ?.get("url")
                        ?.asStringOrNull()
                        ?.let(MusicMapper::upgradeThumbnail)
                        ?: fallbackTrack.thumbnailUrl
                    val artistRuns = renderer["longBylineText"]
                        ?.asObjectOrNull()
                        ?.get("runs")
                        ?.asArrayOrNull()
                        .orEmpty()
                    val parsedArtists = artistRuns.mapNotNull { run ->
                        val runObj = run.asObjectOrNull() ?: return@mapNotNull null
                        val browseEndpoint = runObj["navigationEndpoint"]?.asObjectOrNull()?.get("browseEndpoint")?.asObjectOrNull()
                        val browseId = browseEndpoint?.get("browseId")?.asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                        val text = runObj["text"]?.asStringOrNull()?.trim().orEmpty()
                        if (browseId != null && browseId.startsWith("UC") && text.isNotEmpty()) {
                            ArtistUiModel(name = text, browseId = browseId)
                        } else {
                            null
                        }
                    }.ifEmpty { fallbackTrack.resolvedArtists() }
                    return fallbackTrack.copy(
                        id = cpVideoId,
                        title = title,
                        thumbnailUrl = thumb,
                        musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
                        artists = parsedArtists,
                        artist = parsedArtists.joinToString(", ") { it.name }.ifBlank { fallbackTrack.artist },
                    )
                }
            }
        }
        return null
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

    /**
     * Fetches ONLY lightweight `playbackTracking` URLs and metadata duration for local-file
     * `videostats` sync, discarding `streamingData` without downloading any audio stream bytes.
     */
    suspend fun fetchLightweightPlaybackTracking(videoId: String): LightweightPlaybackTracking? =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = innerTube.player(YouTubeClient.WEB_REMIX, videoId = videoId)
                if (!response.status.isSuccess()) return@runCatching null
                val parsed = json.decodeFromString<PlayerResponse>(response.bodyAsText())
                val tracking = parsed.playbackTracking ?: return@runCatching null
                val ytDurationMs = parsed.videoDetails?.lengthSeconds?.toLongOrNull()?.times(1000L) ?: 0L
                LightweightPlaybackTracking(
                    playbackUrl = tracking.videostatsPlaybackUrl?.baseUrl,
                    watchtimeUrl = tracking.videostatsWatchtimeUrl?.baseUrl,
                    ytDurationMs = ytDurationMs,
                )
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
            val structuredArtists = with(MusicMapper) { page.album.artists.toArtistUiModels() }
            val tracks = allSongs.map { song ->
                val base = song.toTrack()
                if (base.thumbnailUrl.isNullOrBlank()) base.copy(thumbnailUrl = albumThumb) else base
            }
            val artist = structuredArtists.joinToString(", ") { it.name }.ifBlank { "Album" }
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
                artists = structuredArtists,
            )
        }
    }

    /**
     * Fetches ONLY page 1 of a playlist (including 1,500+ Liked Songs / `VLLM` / `LM`) so playback
     * and UI render immediately, returning `continuationToken` for lazy background pagination.
     */
    suspend fun loadPlaylistFirstPage(playlistId: String): Result<DetailPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = PlaylistIdNormalizer.normalizeForBrowse(playlistId, playlistId)
                ?: playlistId.removePrefix("VL")
            val isSignedIn = activeSession?.hasValidAuthCookie == true
            val client = if (isDynamicMixId(cleanId)) freshInnerTube else innerTube
            val page = client.playlistPage(cleanId, setLogin = isSignedIn)
                ?: error("Playlist not found")
            val tracks = page.items.items.filterIsInstance<SongItem>().map { it.toTrack() }
            val cont = page.items.continuation
            val countLabel = "${tracks.size}${if (cont != null) "+" else ""} ${if (tracks.size == 1) "song" else "songs"}"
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
                continuationToken = cont?.token,
                continuationVisitorData = cont?.visitorData,
                isLoadingMore = false,
            )
        }
    }

    suspend fun loadPlaylistContinuationPage(
        token: String,
        visitorData: String?,
    ): Result<PlaylistContinuationBatch> = withContext(Dispatchers.IO) {
        runCatching {
            val isSignedIn = activeSession?.hasValidAuthCookie == true
            val nextPage = innerTube.moreItems(
                PageContinuation(token = token, visitorData = visitorData),
                setLogin = isSignedIn,
            )
            PlaylistContinuationBatch(
                tracks = nextPage.items.filterIsInstance<SongItem>().map { it.toTrack() },
                nextToken = nextPage.continuation?.token,
                nextVisitorData = nextPage.continuation?.visitorData,
            )
        }
    }

    suspend fun loadPlaylist(playlistId: String): Result<DetailPageData> =
        loadPlaylistFirstPage(playlistId)

    suspend fun loadArtistPage(browseId: String): Result<ArtistPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = browseId.trim()
            val page = innerTube.artistPage(cleanId) ?: error("Artist not found")
            MusicMapper.mapArtistPage(page, cleanId)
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

    data class WatchQueueBatch(
        val tracks: List<Track>,
        val radioPlaylistId: String? = null,
        val continuation: PageContinuation? = null,
    )

    suspend fun loadAutoplayQueue(
        videoId: String,
        playlistId: String? = null,
        continuation: PageContinuation? = null,
        songVersionsOnly: Boolean = false,
    ): WatchQueueBatch = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPlaylistId = playlistId?.removePrefix("VL")?.takeIf { it.isNotBlank() }
            val client = if (isDynamicMixId(cleanPlaylistId)) freshInnerTube else innerTube
            if (continuation != null) {
                val page = client.moreQueue(
                    continuation = continuation,
                    playlistId = cleanPlaylistId,
                )
                return@runCatching WatchQueueBatch(
                    tracks = page.items.map { it.toTrack() },
                    radioPlaylistId = cleanPlaylistId,
                    continuation = page.continuation,
                )
            }

            val radioId = cleanPlaylistId ?: "RDAMVM$videoId"
            var queue = client.watchQueue(videoId = videoId, playlistId = radioId)
            var rawTracks = queue.items.items.map { it.toTrack() }
            var effectivePlaylistId: String? = radioId
            if (rawTracks.none { it.id != videoId }) {
                queue = client.watchQueue(videoId = videoId)
                rawTracks = queue.items.items.map { it.toTrack() }
                effectivePlaylistId = cleanPlaylistId
            }
            WatchQueueBatch(
                tracks = rawTracks,
                radioPlaylistId = effectivePlaylistId,
                continuation = queue.items.continuation,
            )
        }.getOrDefault(WatchQueueBatch(emptyList()))
    }

    private fun JsonElement.asObjectOrNull(): JsonObject? = this as? JsonObject
    private fun JsonElement.asArrayOrNull(): JsonArray? = this as? JsonArray
    private fun JsonElement.asStringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement.extractRunsText(): String? =
        asObjectOrNull()?.get("runs")?.asArrayOrNull()
            ?.mapNotNull { it.asObjectOrNull()?.get("text")?.asStringOrNull() }
            ?.joinToString("")
            ?.takeIf { it.isNotBlank() }

    suspend fun loadWatchQueue(
        videoId: String,
        playlistId: String? = null,
        songVersionsOnly: Boolean = false,
    ): List<Track> = loadAutoplayQueue(
        videoId = videoId,
        playlistId = playlistId,
        songVersionsOnly = songVersionsOnly,
    ).tracks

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

    private fun shouldStartTokenless(quality: PreferredAudioQuality): Boolean {
        val isSignedIn = activeSession?.hasValidAuthCookie == true && innerTube.hasSapCookieAuth()
        if (!isSignedIn) return true
        if (quality == PreferredAudioQuality.LOW) return true
        if (poTokenCooldown.isCoolingDown()) return true
        // In AUTO mode, known FREE accounts use fast tokenless VISIONOS_0_1.
        // In explicit HIGH mode, always try authenticated web clients first so a
        // misclassified or newly upgraded Premium account still gets 256 kbps audio.
        return quality == PreferredAudioQuality.AUTO && musicMembership == MusicMembership.FREE
    }

    private fun describeQualityMode(
        quality: PreferredAudioQuality,
        isSignedIn: Boolean,
    ): String {
        val qualityLabel = quality.name.lowercase().replaceFirstChar { it.uppercase() }
        val membershipLabel = when {
            !isSignedIn -> "Signed out"
            musicMembership == MusicMembership.PREMIUM -> "Premium"
            musicMembership == MusicMembership.FREE -> "Free"
            else -> "Unknown"
        }
        return "$qualityLabel • $membershipLabel"
    }

    private fun summarizeAttempts(diagnostics: StreamDiagnostics?): String? {
        val summary = diagnostics?.attempts
            ?.filterNot { it.outcome.startsWith("selection:") }
            ?.takeLast(4)
            ?.joinToString(", ") { "${it.clientName}(${it.outcome})" }
            ?.take(140)
        return summary?.takeIf { it.isNotBlank() }
    }

    private fun isTokenlessFallbackStream(playable: PlayableStream): Boolean =
        playable.stream.profileId in TOKENLESS_AUDIO_PROFILES ||
            playable.stream.profileId.substringBefore("__") == "VISIONOS_0_1"

    private fun currentStreamSessionKey(): String =
        "${innerTube.sessionSnapshot().generation}:${musicMembership.name}:${poTokenCooldown.isCoolingDown()}"

    suspend fun prepareForQualityReload(
        videoId: String,
        quality: PreferredAudioQuality,
    ) {
        streamCache.invalidateVideo(videoId)
        if (quality != PreferredAudioQuality.LOW) {
            val wasCoolingDown = poTokenCooldown.isCoolingDown()
            poTokenCooldown.reset()
            if (wasCoolingDown) {
                runCatching { tokenProvider.invalidateAttestation() }
                lastWarmedSessionKey = null
                triggerPrewarmAsync(force = true)
            }
        }
    }

    suspend fun resolveStream(
        videoId: String,
        quality: PreferredAudioQuality,
        excludedClients: Set<String> = emptySet(),
    ): ResolvedPlayableStream = withContext(Dispatchers.IO) {
        ensureBootstrapCacheInstalled()
        val wantsAuthenticated = !shouldStartTokenless(quality)
        val key = StreamCacheKey(
            videoId = videoId,
            quality = quality,
            sessionKey = currentStreamSessionKey(),
            excludedClients = excludedClients,
        )
        streamCache.getOrResolve(
            key = key,
            isPreload = false,
            expiresAtMs = { it.playable.stream.expiresAt?.toEpochMilliseconds() },
            shouldCache = { !wantsAuthenticated || !isTokenlessFallbackStream(it.playable) },
            resolve = { resolveStreamUncached(videoId, quality, excludedClients) },
        )
    }

    suspend fun preResolveStream(
        videoId: String,
        quality: PreferredAudioQuality,
    ) {
        withContext(Dispatchers.IO) {
            try {
                ensureBootstrapCacheInstalled()
                val wantsAuthenticated = !shouldStartTokenless(quality)
                val key = StreamCacheKey(
                    videoId = videoId,
                    quality = quality,
                    sessionKey = currentStreamSessionKey(),
                    excludedClients = emptySet(),
                )
                streamCache.getOrResolve(
                    key = key,
                    isPreload = true,
                    expiresAtMs = { it.playable.stream.expiresAt?.toEpochMilliseconds() },
                    shouldCache = { !wantsAuthenticated || !isTokenlessFallbackStream(it.playable) },
                    resolve = { resolveStreamUncached(videoId, quality, emptySet()) },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Best-effort preload; foreground resolve will handle errors if the user actually plays it.
            }
        }
    }

    suspend fun reportStreamFailure(
        videoId: String,
        playable: PlayableStream,
        httpStatusCode: Int?,
    ) {
        streamCache.invalidateVideo(videoId)
        val isTokenizedRejection = httpStatusCode == 403 &&
            playable.stream.profileId.endsWith("__po")
        if (isTokenizedRejection) {
            poTokenCooldown.recordFailure()
            runCatching { tokenProvider.invalidateAttestation() }
            repositoryScope.launch {
                runCatching { cipherService.refreshAfterStreamRejection() }
            }
        }
    }

    private suspend fun runExtract(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        audioQuality: AudioQuality,
    ): Result<ExtractedStream?> = try {
        Result.success(
            extractor.extract(
                videoId = videoId,
                hints = hints,
                excludedClients = excludedClients,
                audioQuality = audioQuality,
            ),
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (err: Exception) {
        Result.failure(err)
    }

    private suspend fun resolveStreamUncached(
        videoId: String,
        quality: PreferredAudioQuality,
        excludedClients: Set<String>,
    ): ResolvedPlayableStream {
        val isSignedIn = activeSession?.hasValidAuthCookie == true && innerTube.hasSapCookieAuth()
        val startsTokenless = shouldStartTokenless(quality)
        val qualityMode = describeQualityMode(quality, isSignedIn)
        val mappedQuality = when (quality) {
            PreferredAudioQuality.LOW -> AudioQuality.LOW
            PreferredAudioQuality.HIGH -> AudioQuality.HIGH
            PreferredAudioQuality.AUTO -> if (!startsTokenless) AudioQuality.HIGH else AudioQuality.AUTO
        }

        var fallbackNote: String? = null
        if (!startsTokenless) {
            val preferredExclusions = excludedClients + CUTOFF_PROFILES + TOKENLESS_AUDIO_PROFILES
            var preferredTimedOut = true
            var lastPreferredError: Throwable? = null
            val preferredExtracted = withTimeoutOrNull(PREFERRED_CLIENT_TIMEOUT_MS) {
                val result = coroutineScope {
                    val direct: Deferred<Result<ExtractedStream?>> = async {
                        runExtract(videoId, ContentHints(wantVideo = false), preferredExclusions, mappedQuality)
                    }
                    var sabr: Deferred<Result<ExtractedStream?>>? = null
                    try {
                        val fastDirect = withTimeoutOrNull(DIRECT_AUDIO_TIMEOUT_MS) { direct.await() }
                        if (fastDirect != null) {
                            if (fastDirect.isSuccess) {
                                fastDirect.getOrNull()?.let { return@coroutineScope it }
                            } else {
                                lastPreferredError = fastDirect.exceptionOrNull()
                            }
                        }
                        sabr = async {
                            runExtract(
                                videoId,
                                ContentHints(wantVideo = false, sabrFirst = true),
                                preferredExclusions,
                                mappedQuality,
                            )
                        }
                        val pending = mutableListOf<Deferred<Result<ExtractedStream?>>>()
                        if (fastDirect == null) pending.add(direct)
                        pending.add(sabr)
                        while (pending.isNotEmpty()) {
                            val (done, outcome) = select {
                                pending.forEach { candidate ->
                                    candidate.onAwait { candidate to it }
                                }
                            }
                            pending.remove(done)
                            if (outcome.isSuccess) {
                                outcome.getOrNull()?.let { return@coroutineScope it }
                            } else {
                                outcome.exceptionOrNull()?.let { lastPreferredError = it }
                            }
                        }
                        null
                    } finally {
                        direct.cancel()
                        sabr?.cancel()
                    }
                }
                preferredTimedOut = false
                result
            }
            if (preferredExtracted != null) {
                poTokenCooldown.recordSuccess()
                val playable = streams.playable(preferredExtracted)
                val bitrateKbps = playable.stream.bitrate?.div(1000)?.takeIf { it > 0 }
                if (PremiumAccountDetector.isPremiumStreamFormat(playable.stream.itag, bitrateKbps)) {
                    markAccountPremiumConfirmed()
                }
                return ResolvedPlayableStream(
                    playable = playable,
                    qualityMode = qualityMode,
                    resolutionNote = null,
                )
            }
            fallbackNote = if (preferredTimedOut) {
                "Preferred timed out (20s)"
            } else {
                val err = lastPreferredError
                val summary = (err as? StreamResolveException)?.diagnostics?.let(::summarizeAttempts)
                    ?: err?.let { it::class.simpleName }
                if (!summary.isNullOrBlank()) {
                    "Preferred failed: $summary"
                } else {
                    "Preferred returned no stream"
                }
            }
            // Preferred clients timed out or returned no stream; force PO token warm-up in the background.
            triggerPrewarmAsync(force = true)
        } else {
            fallbackNote = when {
                !isSignedIn -> "Signed out (tokenless)"
                quality == PreferredAudioQuality.LOW -> "Low quality (tokenless)"
                poTokenCooldown.isCoolingDown() -> "PO token cooldown active"
                else -> "Free account in Auto (tokenless)"
            }
        }

        val fallbackExclusions = excludedClients + CUTOFF_PROFILES
        var primaryFailure: StreamResolveException? = null
        val fallbackExtracted = try {
            extractor.extract(
                videoId = videoId,
                hints = ContentHints(wantVideo = false),
                excludedClients = fallbackExclusions,
                audioQuality = mappedQuality,
            )
        } catch (err: StreamResolveException) {
            primaryFailure = err
            null
        }

        val resolvedExtracted = fallbackExtracted ?: run {
            val failure = primaryFailure
            val worthRetrying = failure == null ||
                failure.reason == StreamResolveException.Reason.UNAVAILABLE ||
                failure.reason == StreamResolveException.Reason.NO_PLAYABLE_STREAM
            val lastResortExcluded = fallbackExclusions.any { it.substringBefore("__") == LAST_RESORT_CLIENT }
            if (worthRetrying && !lastResortExcluded) {
                runCatching {
                    extractor.extract(
                        videoId = videoId,
                        hints = ContentHints(wantVideo = false, playbackClientOverrideId = LAST_RESORT_CLIENT),
                        excludedClients = fallbackExclusions,
                        audioQuality = mappedQuality,
                    )
                }.getOrNull()
            } else {
                null
            }
        } ?: throw (
            primaryFailure ?: StreamResolveException(
                StreamResolveException.Reason.NO_PLAYABLE_STREAM,
                "No playable stream",
            )
        )

        val fallbackResult = streams.playable(resolvedExtracted)
        val fallbackBitrateKbps = fallbackResult.stream.bitrate?.div(1000)?.takeIf { it > 0 }
        if (isSignedIn && PremiumAccountDetector.isPremiumStreamFormat(fallbackResult.stream.itag, fallbackBitrateKbps)) {
            markAccountPremiumConfirmed()
        }
        return ResolvedPlayableStream(
            playable = fallbackResult,
            qualityMode = qualityMode,
            resolutionNote = fallbackNote,
        )
    }

    suspend fun close() {
        runCatching { streamCache.invalidateAll() }
        repositoryScope.cancel()
        runCatching { cipherService.dispose() }
        runCatching { streams.close() }
        runCatching { freshInnerTube.close() }
        runCatching { freshHttpClient.close() }
        runCatching { innerTube.close() }
        runCatching { httpClient.close() }
    }

    private companion object {
        val CUTOFF_PROFILES = setOf("VISIONOS_SABR__nopo")
        val TOKENLESS_AUDIO_PROFILES = setOf("VISIONOS_0_1__nopo", "VISIONOS_0_1")
        const val LAST_RESORT_CLIENT = "MWEB_SABR"
        const val DIRECT_AUDIO_TIMEOUT_MS = 5_000L
        const val PREFERRED_CLIENT_TIMEOUT_MS = 20_000L
    }
}
