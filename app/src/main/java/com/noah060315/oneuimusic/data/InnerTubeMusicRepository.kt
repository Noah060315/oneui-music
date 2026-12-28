package com.noah060315.oneuimusic.data

import android.content.Context
import android.util.Log
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.PlayableStream
import com.metrolist.innertubex.extraction.YouTubeStreams
import com.metrolist.innertubex.extraction.potoken.WebViewTokenProvider
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.albumPage
import com.metrolist.innertubex.pages.artistPage
import com.metrolist.innertubex.pages.charts
import com.metrolist.innertubex.pages.home
import com.metrolist.innertubex.pages.lyrics
import com.metrolist.innertubex.pages.moodsAndGenres
import com.metrolist.innertubex.pages.playlistPage
import com.metrolist.innertubex.pages.searchPage
import com.metrolist.innertubex.pages.syncedLyrics
import com.metrolist.innertubex.pages.watchQueue
import com.noah060315.oneuimusic.data.MusicMapper.toFeedSection
import com.noah060315.oneuimusic.data.MusicMapper.toMediaCardItem
import com.noah060315.oneuimusic.data.MusicMapper.toTrack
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Wraps `InnerTube` + `YouTubeStreams` (with `WebViewTokenProvider`) for all YouTube Music
 * browse, search, lyrics, queue, and audio stream extraction calls.
 * Never logs cookies, auth values, PO tokens, signed URLs, or media titles.
 */
class InnerTubeMusicRepository(context: Context) {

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
    }

    val innerTube: InnerTube = InnerTube(httpClient = httpClient)

    private val tokenProvider = WebViewTokenProvider(
        context = context.applicationContext,
        logger = logger,
    )

    val streams: YouTubeStreams = YouTubeStreams(
        innerTube = innerTube,
        tokenProvider = tokenProvider,
        logger = logger,
    )

    private var cachedHomeChips: List<MoodChip>? = null

    suspend fun prewarm() {
        withContext(Dispatchers.IO) {
            runCatching { streams.prewarm(ContentHints(wantVideo = false)) }
        }
    }

    suspend fun loadHome(chipParams: String? = null, fallbackQuery: String? = null): Result<HomeFeedData> =
        withContext(Dispatchers.IO) {
            runCatching {
                val page = innerTube.home(params = chipParams)
                val mapped = MusicMapper.mapHomePage(page, preservedChips = cachedHomeChips)
                if (page.chips.isNotEmpty() && chipParams == null) {
                    cachedHomeChips = mapped.chips
                }
                if (!mapped.isLive && !fallbackQuery.isNullOrBlank()) {
                    val searchRes = innerTube.searchPage(fallbackQuery, SearchFilter.SONGS)
                    val songs = searchRes.items.mapNotNull { it.toMediaCardItem(defaultBadge = "Hi-Res") }
                    mapped.copy(
                        listenAgain = songs.take(10).ifEmpty { mapped.listenAgain },
                        mixedForYou = songs.drop(2).take(6).ifEmpty { mapped.mixedForYou },
                        isLive = songs.isNotEmpty(),
                    )
                } else {
                    mapped
                }
            }
        }

    suspend fun loadDiscover(): Result<DiscoverFeedData> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val chartsDeferred = async { runCatching { innerTube.charts() }.getOrNull() }
                val moodsDeferred = async { runCatching { innerTube.moodsAndGenres() }.getOrNull() }

                val chartsPage = chartsDeferred.await()
                val moodsPage = moodsDeferred.await()

                val moods = moodsPage?.sections
                    ?.flatMap { it.items }
                    ?.mapNotNull { it.toMediaCardItem() }
                    ?.take(18)
                    .orEmpty()
                    .ifEmpty { SampleCatalog.defaultDiscoverFeed().moodsAndGenres }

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

    suspend fun search(query: String, filter: SearchFilter? = null): Result<List<MediaCardItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val page = innerTube.searchPage(query = query, filter = filter)
                page.items.mapNotNull { it.toMediaCardItem() }
            }
        }

    suspend fun resolveSearchPlayableTrack(query: String): Track? = withContext(Dispatchers.IO) {
        runCatching {
            val page = innerTube.searchPage(query = query, filter = SearchFilter.SONGS)
            page.items.filterIsInstance<SongItem>().firstOrNull()?.toTrack()
        }.getOrNull()
    }

    suspend fun loadAlbum(browseId: String): Result<DetailPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val page = innerTube.albumPage(browseId)
                ?: error("Album not found")
            val artist = page.album.artists.joinToString(", ") { it.name }.ifBlank { "Album" }
            val sub = buildString {
                append(artist)
                page.album.year?.let { append(" • $it") }
                page.type?.let { append(" • $it") }
            }
            DetailPageData(
                id = browseId,
                title = page.album.title,
                subtitle = sub,
                description = page.description,
                thumbnailUrl = MusicMapper.upgradeThumbnail(page.album.thumbnail),
                tracks = page.songs.map { it.toTrack(defaultQuality = "Lossless") },
                kind = MediaKind.ALBUM,
            )
        }
    }

    suspend fun loadPlaylist(playlistId: String): Result<DetailPageData> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val page = innerTube.playlistPage(cleanId)
                ?: error("Playlist not found")
            val tracks = page.items.items.filterIsInstance<SongItem>().map { it.toTrack() }
            val sub = page.countText
                ?: page.playlist.subtitle
                ?: page.playlist.author?.name
                ?: "${tracks.size} tracks"
            DetailPageData(
                id = cleanId,
                title = page.playlist.title,
                subtitle = sub,
                description = page.description,
                thumbnailUrl = MusicMapper.upgradeThumbnail(page.playlist.thumbnail),
                tracks = tracks,
                kind = MediaKind.PLAYLIST,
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

    suspend fun loadWatchQueue(videoId: String): List<Track> = withContext(Dispatchers.IO) {
        runCatching {
            val queue = innerTube.watchQueue(videoId = videoId)
            queue.items.items.map { it.toTrack() }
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
        val mappedQuality = when (quality) {
            PreferredAudioQuality.AUTO -> AudioQuality.AUTO
            PreferredAudioQuality.HIGH -> AudioQuality.HIGH
            PreferredAudioQuality.LOW -> AudioQuality.LOW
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
