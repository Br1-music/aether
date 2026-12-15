package com.example.data.remote.xtream

import com.example.data.remote.NetworkModule
import com.example.domain.model.Channel
import com.example.domain.model.Profile
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.ResponseBody

data class XtreamStreamSyncStats(
    val authResponse: XtreamAuthResponse,
    val channelsCount: Int,
    val vodCount: Int,
    val seriesCount: Int,
    val liveSucceeded: Boolean,
    val vodSucceeded: Boolean,
    val seriesSucceeded: Boolean,
    val liveCategoryOrder: List<String> = emptyList()
)

class XtreamClient(
    private val api: XtreamApiService = NetworkModule.createRetrofit().create(XtreamApiService::class.java)
) {

    private val liveAdapter: JsonAdapter<XtreamLiveStreamDto> by lazy {
        NetworkModule.moshi.adapter(XtreamLiveStreamDto::class.java).lenient()
    }
    private val vodAdapter: JsonAdapter<XtreamVodStreamDto> by lazy {
        NetworkModule.moshi.adapter(XtreamVodStreamDto::class.java).lenient()
    }
    private val seriesAdapter: JsonAdapter<XtreamSeriesDto> by lazy {
        NetworkModule.moshi.adapter(XtreamSeriesDto::class.java).lenient()
    }

    fun normalizeServerUrl(rawUrl: String): String {
        var trimmed = rawUrl.trim().trimEnd('/')
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "http://$trimmed"
        }
        return trimmed
    }

    private fun playerApiUrl(serverUrl: String): String {
        return "${normalizeServerUrl(serverUrl)}/player_api.php"
    }

    fun buildLiveStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        extension: String = "m3u8"
    ): String {
        val base = normalizeServerUrl(serverUrl)
        return "$base/live/$username/$password/$streamId.$extension"
    }

    fun buildVodStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        extension: String
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = extension.ifBlank { "mp4" }
        return "$base/movie/$username/$password/$streamId.$ext"
    }

    fun buildEpisodeStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        episodeId: String,
        extension: String
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val ext = extension.ifBlank { "mp4" }
        return "$base/series/$username/$password/$episodeId.$ext"
    }

    fun buildXmltvEpgUrl(profile: Profile): String {
        if (profile.epgUrl.isNotBlank()) return profile.epgUrl.trim()
        val base = normalizeServerUrl(profile.serverUrl)
        return "$base/xmltv.php?username=${profile.username}&password=${profile.password}"
    }

    suspend fun authenticate(profile: Profile, defaultUserAgent: String): XtreamAuthResponse {
        val ua = profile.customUserAgent.ifBlank { defaultUserAgent }
        return api.authenticate(
            url = playerApiUrl(profile.serverUrl),
            username = profile.username,
            password = profile.password,
            userAgent = ua
        )
    }

    private suspend fun <T> withTransientRetry(block: suspend () -> T): T {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                return block()
            } catch (err: Throwable) {
                lastError = err
                if (attempt == 0) {
                    kotlinx.coroutines.delay(750L)
                }
            }
        }
        throw lastError ?: IllegalStateException("Errore di rete")
    }

    /**
     * Constant-memory streaming sync for Amazon Fire TV Stick / low-RAM Android TV:
     * Streams Live TV, VOD, and Series SEQUENTIALLY via OkHttp -> Moshi JsonReader in small
     * 400-item chunks straight into Room without ever holding all 50,000+ items in RAM at once.
     */
    suspend fun syncFullCatalogStreaming(
        profile: Profile,
        defaultUserAgent: String,
        onBeginLive: suspend () -> Unit,
        onLiveBatch: suspend (List<Channel>) -> Unit,
        onBeginVod: suspend () -> Unit,
        onVodBatch: suspend (List<VodMovie>) -> Unit,
        onBeginSeries: suspend () -> Unit,
        onSeriesBatch: suspend (List<TvSeries>) -> Unit
    ): XtreamStreamSyncStats {
        val apiUrl = playerApiUrl(profile.serverUrl)
        val ua = profile.customUserAgent.ifBlank { defaultUserAgent }

        // 1. Authenticate first so invalid credentials / offline server fail fast
        val auth = withTransientRetry {
            api.authenticate(apiUrl, profile.username, profile.password, ua)
        }
        val userInfo = auth.userInfo
        val status = userInfo?.status ?: "Unknown"
        if (status.equals("Disabled", ignoreCase = true) ||
            status.equals("Banned", ignoreCase = true)
        ) {
            throw IllegalStateException("Account Xtream: $status")
        }
        val preferredLiveExt = if (userInfo?.allowedOutputFormats?.contains("m3u8") == true) "m3u8" else "ts"

        var liveSucceeded = false
        var liveCount = 0
        var liveError: Throwable? = null
        var liveCategoryOrder: List<String> = emptyList()

        // 2. Stream Live TV sequentially (categories -> stream JSON -> 400-item batches into Room)
        runCatching {
            val liveCategories = runCatching {
                withTransientRetry { api.getLiveCategories(apiUrl, profile.username, profile.password, userAgent = ua) }
            }.getOrDefault(emptyList())
            liveCategoryOrder = liveCategories
                .map { it.categoryName.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            val liveCatMap = liveCategories.associate { it.categoryId to it.categoryName }

            val body = withTransientRetry {
                api.getLiveStreamsRaw(apiUrl, profile.username, profile.password, userAgent = ua)
            }
            var index = 0
            liveCount = streamJsonArrayBatched(
                body = body,
                adapter = liveAdapter,
                batchSize = SYNC_BATCH_SIZE,
                onArrayStart = onBeginLive
            ) { dtos ->
                val batch = ArrayList<Channel>(dtos.size)
                for (dto in dtos) {
                    val streamIdStr = dto.streamId.toString()
                    batch.add(
                        Channel(
                            profileId = profile.id,
                            streamId = streamIdStr,
                            name = dto.name.ifBlank { "Canale $streamIdStr" },
                            streamUrl = buildLiveStreamUrl(
                                profile.serverUrl,
                                profile.username,
                                profile.password,
                                streamIdStr,
                                preferredLiveExt
                            ),
                            logoUrl = dto.streamIcon,
                            categoryId = dto.categoryId,
                            categoryName = liveCatMap[dto.categoryId] ?: "Live TV",
                            epgChannelId = dto.epgChannelId.ifBlank { streamIdStr },
                            customUserAgent = profile.customUserAgent,
                            catchupDays = dto.tvArchiveDuration ?: 0,
                            channelNumber = dto.num ?: (index + 1)
                        )
                    )
                    index++
                }
                onLiveBatch(batch)
            }
            liveSucceeded = true
        }.onFailure { liveError = it }

        // 3. Stream VOD Movies sequentially (Live RAM already freed before starting VOD!)
        var vodSucceeded = false
        var vodCount = 0
        var vodError: Throwable? = null
        runCatching {
            val vodCatMap = runCatching {
                withTransientRetry { api.getVodCategories(apiUrl, profile.username, profile.password, userAgent = ua) }
            }.getOrDefault(emptyList()).associate { it.categoryId to it.categoryName }

            val body = withTransientRetry {
                api.getVodStreamsRaw(apiUrl, profile.username, profile.password, userAgent = ua)
            }
            vodCount = streamJsonArrayBatched(
                body = body,
                adapter = vodAdapter,
                batchSize = SYNC_BATCH_SIZE,
                onArrayStart = onBeginVod
            ) { dtos ->
                val batch = ArrayList<VodMovie>(dtos.size)
                for (dto in dtos) {
                    val streamIdStr = dto.streamId.toString()
                    val title = dto.name.ifBlank { "Film $streamIdStr" }
                    batch.add(
                        VodMovie(
                            profileId = profile.id,
                            streamId = streamIdStr,
                            title = title,
                            streamUrl = buildVodStreamUrl(
                                profile.serverUrl,
                                profile.username,
                                profile.password,
                                streamIdStr,
                                dto.containerExtension
                            ),
                            posterUrl = dto.streamIcon,
                            categoryId = dto.categoryId,
                            categoryName = vodCatMap[dto.categoryId] ?: "Film",
                            releaseYear = extractYearFromTitle(title),
                            rating = dto.rating5Based?.times(2.0) ?: dto.rating.toDoubleOrNull() ?: 0.0,
                            tmdbId = normalizeTmdbId(dto.tmdbId.ifBlank { dto.tmdb }),
                            containerExtension = dto.containerExtension.ifBlank { "mp4" },
                            customUserAgent = profile.customUserAgent,
                            addedAtSec = dto.added.trim().toLongOrNull() ?: dto.streamId
                        )
                    )
                }
                onVodBatch(batch)
            }
            vodSucceeded = true
        }.onFailure { vodError = it }

        // 4. Stream TV Series sequentially (VOD RAM already freed before starting Series!)
        var seriesSucceeded = false
        var seriesCount = 0
        var seriesError: Throwable? = null
        runCatching {
            val seriesCatMap = runCatching {
                withTransientRetry { api.getSeriesCategories(apiUrl, profile.username, profile.password, userAgent = ua) }
            }.getOrDefault(emptyList()).associate { it.categoryId to it.categoryName }

            val body = withTransientRetry {
                api.getSeriesRaw(apiUrl, profile.username, profile.password, userAgent = ua)
            }
            seriesCount = streamJsonArrayBatched(
                body = body,
                adapter = seriesAdapter,
                batchSize = SYNC_BATCH_SIZE,
                onArrayStart = onBeginSeries
            ) { dtos ->
                val batch = ArrayList<TvSeries>(dtos.size)
                for (dto in dtos) {
                    val sid = dto.seriesId.toString()
                    val title = dto.name.ifBlank { "Serie $sid" }
                    batch.add(
                        TvSeries(
                            profileId = profile.id,
                            seriesId = sid,
                            title = title,
                            coverUrl = dto.cover,
                            backdropUrl = dto.backdropPath.firstOrNull().orEmpty(),
                            categoryId = dto.categoryId,
                            categoryName = seriesCatMap[dto.categoryId] ?: "Serie TV",
                            plot = dto.plot.take(500),
                            cast = dto.cast.take(300),
                            director = dto.director.take(150),
                            genre = dto.genre.take(120),
                            releaseYear = dto.releaseDate.take(4).ifBlank { extractYearFromTitle(title) },
                            rating = dto.rating.toDoubleOrNull() ?: 0.0,
                            trailerYoutubeId = dto.youtubeTrailer,
                            tmdbId = normalizeTmdbId(dto.tmdbId.ifBlank { dto.tmdb }),
                            addedAtSec = dto.lastModified.trim().toLongOrNull() ?: dto.seriesId
                        )
                    )
                }
                onSeriesBatch(batch)
            }
            seriesSucceeded = true
        }.onFailure { seriesError = it }

        if (!liveSucceeded && !vodSucceeded && !seriesSucceeded) {
            throw liveError
                ?: vodError
                ?: seriesError
                ?: IllegalStateException("Impossibile scaricare le liste dal server Xtream")
        }

        return XtreamStreamSyncStats(
            authResponse = auth,
            channelsCount = liveCount,
            vodCount = vodCount,
            seriesCount = seriesCount,
            liveSucceeded = liveSucceeded,
            vodSucceeded = vodSucceeded,
            seriesSucceeded = seriesSucceeded,
            liveCategoryOrder = liveCategoryOrder
        )
    }

    private suspend fun <T> streamJsonArrayBatched(
        body: ResponseBody,
        adapter: JsonAdapter<T>,
        batchSize: Int,
        onArrayStart: suspend () -> Unit,
        onBatch: suspend (List<T>) -> Unit
    ): Int {
        var total = 0
        body.use { responseBody ->
            val reader = JsonReader.of(responseBody.source()).apply {
                isLenient = true
            }
            reader.use { jr ->
                if (jr.peek() != JsonReader.Token.BEGIN_ARRAY) {
                    return 0
                }
                onArrayStart()
                jr.beginArray()
                val buffer = ArrayList<T>(batchSize)
                while (jr.hasNext()) {
                    currentCoroutineContext().ensureActive()
                    val parsed = runCatching { adapter.fromJson(jr) }.getOrElse {
                        // Skip malformed object safely without aborting the entire sync
                        runCatching { jr.skipValue() }
                        null
                    }
                    if (parsed != null) {
                        buffer.add(parsed)
                        total++
                        if (buffer.size >= batchSize) {
                            onBatch(buffer)
                            buffer.clear()
                        }
                    }
                }
                if (buffer.isNotEmpty()) {
                    onBatch(buffer)
                    buffer.clear()
                }
                runCatching { jr.endArray() }
            }
        }
        return total
    }

    suspend fun fetchVodDetails(profile: Profile, movie: VodMovie, defaultUserAgent: String): VodMovie {
        val ua = profile.customUserAgent.ifBlank { defaultUserAgent }
        val response = api.getVodInfo(
            url = playerApiUrl(profile.serverUrl),
            username = profile.username,
            password = profile.password,
            vodId = movie.streamId,
            userAgent = ua
        )
        val info = response.info ?: return movie.copy(detailsLoaded = true)
        val ext = response.movieData?.containerExtension?.ifBlank { movie.containerExtension } ?: movie.containerExtension
        return movie.copy(
            posterUrl = info.movieImage.ifBlank { movie.posterUrl },
            backdropUrl = info.backdropPath.firstOrNull().orEmpty().ifBlank { movie.backdropUrl },
            plot = info.plot.ifBlank { movie.plot },
            cast = info.cast,
            director = info.director,
            genre = info.genre,
            releaseYear = info.releaseDate.take(4).ifBlank { movie.releaseYear },
            durationMinutes = (info.durationSecs ?: 0) / 60,
            rating = info.rating.toDoubleOrNull() ?: movie.rating,
            trailerYoutubeId = info.youtubeTrailer,
            tmdbId = normalizeTmdbId(info.tmdbId.ifBlank { info.tmdb }).ifBlank { movie.tmdbId },
            containerExtension = ext,
            streamUrl = buildVodStreamUrl(
                profile.serverUrl,
                profile.username,
                profile.password,
                movie.streamId,
                ext
            ),
            detailsLoaded = true
        )
    }

    suspend fun fetchSeriesDetails(
        profile: Profile,
        series: TvSeries,
        defaultUserAgent: String
    ): Pair<TvSeries, List<SeriesEpisode>> {
        val ua = profile.customUserAgent.ifBlank { defaultUserAgent }
        val response = api.getSeriesInfo(
            url = playerApiUrl(profile.serverUrl),
            username = profile.username,
            password = profile.password,
            seriesId = series.seriesId,
            userAgent = ua
        )
        val info = response.info
        val updatedSeries = if (info != null) {
            series.copy(
                coverUrl = info.cover.ifBlank { series.coverUrl },
                backdropUrl = info.backdropPath.firstOrNull().orEmpty().ifBlank { series.backdropUrl },
                plot = info.plot.ifBlank { series.plot },
                cast = info.cast.ifBlank { series.cast },
                director = info.director.ifBlank { series.director },
                genre = info.genre.ifBlank { series.genre },
                releaseYear = info.releaseDate.take(4).ifBlank { series.releaseYear },
                rating = info.rating.toDoubleOrNull() ?: series.rating,
                trailerYoutubeId = info.youtubeTrailer.ifBlank { series.trailerYoutubeId },
                tmdbId = normalizeTmdbId(info.tmdbId.ifBlank { info.tmdb }).ifBlank { series.tmdbId },
                detailsLoaded = true
            )
        } else {
            series.copy(detailsLoaded = true)
        }

        val episodes = response.episodes.orEmpty().flatMap { (seasonKey, epList) ->
            val fallbackSeason = seasonKey.toIntOrNull() ?: 1
            epList.map { ep ->
                val seasonNum = if (ep.season > 0) ep.season else fallbackSeason
                val ext = ep.containerExtension.ifBlank { "mp4" }
                SeriesEpisode(
                    profileId = profile.id,
                    seriesId = series.seriesId,
                    episodeId = ep.id,
                    seasonNumber = seasonNum,
                    episodeNumber = ep.episodeNum,
                    title = ep.title.ifBlank { "Episodio ${ep.episodeNum}" },
                    streamUrl = buildEpisodeStreamUrl(
                        profile.serverUrl,
                        profile.username,
                        profile.password,
                        ep.id,
                        ext
                    ),
                    plot = ep.info?.plot.orEmpty(),
                    thumbnailUrl = ep.info?.movieImage.orEmpty().ifBlank { updatedSeries.coverUrl },
                    airDate = ep.info?.airDate.orEmpty().ifBlank { ep.info?.releaseDate.orEmpty() },
                    durationMinutes = (ep.info?.durationSecs ?: 0) / 60,
                    containerExtension = ext
                )
            }
        }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))

        return updatedSeries to episodes
    }

    private fun normalizeTmdbId(raw: String): String {
        val cleaned = raw.trim()
        return if (cleaned.isNotEmpty() && cleaned != "0" && cleaned.all { it.isDigit() }) {
            cleaned
        } else {
            ""
        }
    }

    private fun extractYearFromTitle(title: String): String {
        return YEAR_REGEX.findAll(title).lastOrNull()?.value.orEmpty()
    }

    companion object {
        private const val SYNC_BATCH_SIZE = 400
        private val YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")
    }
}
