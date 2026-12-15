package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.dao.SeriesDao
import com.example.data.local.dao.TmdbCacheDao
import com.example.data.local.dao.VodDao
import com.example.data.local.dao.WatchlistDao
import com.example.data.local.entity.TmdbCacheEntity
import com.example.data.local.entity.WatchlistEntity
import com.example.data.local.preferences.AetherPreferences
import com.example.data.remote.NetworkModule
import com.example.data.remote.tmdb.TmdbApiService
import com.example.data.remote.tmdb.TmdbContentRatingsResponseDto
import com.example.data.remote.tmdb.TmdbImageAssetDto
import com.example.data.remote.tmdb.TmdbMovieDetailsDto
import com.example.data.remote.tmdb.TmdbPersonDetailsDto
import com.example.data.remote.tmdb.TmdbReleaseDatesResponseDto
import com.example.data.remote.tmdb.TmdbSearchResultDto
import com.example.data.remote.tmdb.TmdbTvDetailsDto
import com.example.data.remote.tmdb.TmdbVideoDto
import com.example.data.remote.tmdb.TmdbWatchProvidersResponseDto
import com.example.data.remote.tmdb.XtreamTitleSanitizer
import com.example.domain.model.ActorLibraryMatches
import com.example.domain.model.AmbientWallpaperSlide
import com.example.domain.model.OnlineDiscoverFilters
import com.example.domain.model.OnlineMediaFilter
import com.example.domain.model.OnlineSortOption
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TmdbCastMember
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TmdbEpisodeMetadata
import com.example.domain.model.TmdbGenreOption
import com.example.domain.model.TmdbOnlineItem
import com.example.domain.model.TmdbOnlineMatchResult
import com.example.domain.model.TmdbPersonDetails
import com.example.domain.model.TmdbPersonSummary
import com.example.domain.model.TmdbSeasonCachePayload
import com.example.domain.model.TmdbSimilarItem
import com.example.domain.model.TmdbWatchProvider
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale

class TmdbRepository(
    private val tmdbCacheDao: TmdbCacheDao,
    private val vodDao: VodDao,
    private val seriesDao: SeriesDao,
    private val watchlistDao: WatchlistDao,
    private val preferences: AetherPreferences,
    private val api: TmdbApiService = NetworkModule.createRetrofit(TmdbApiService.BASE_URL)
        .create(TmdbApiService::class.java),
    private val moshi: Moshi = NetworkModule.moshi
) {

    companion object {
        const val CACHE_TTL_MS: Long = 7L * 24L * 60L * 60L * 1000L // 7 days
        private const val PLACEHOLDER_KEY = "TMDB_API_KEY_DEFAULT_VALUE"
        private const val MEDIA_MOVIE = "movie"
        private const val MEDIA_TV = "tv"
    }

    private data class TmdbAuth(
        val apiKeyQuery: String?,
        val authHeader: String?
    )

    private val detailsAdapter by lazy { moshi.adapter(TmdbEnrichedDetails::class.java) }
    private val seasonAdapter by lazy { moshi.adapter(TmdbSeasonCachePayload::class.java) }
    private val personAdapter by lazy { moshi.adapter(TmdbPersonDetails::class.java) }

    fun hasBuildConfigKey(): Boolean {
        val buildKey = runCatching { BuildConfig.TMDB_API_KEY }.getOrDefault("").trim()
        return buildKey.isNotBlank() && buildKey != PLACEHOLDER_KEY
    }

    suspend fun isConfigured(): Boolean = withContext(Dispatchers.IO) {
        resolveAuth() != null
    }

    fun observeWatchlist(): Flow<List<TmdbOnlineItem>> =
        watchlistDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    fun observeWatchlistKeys(): Flow<Set<String>> =
        watchlistDao.observeKeys().map { it.toSet() }

    suspend fun toggleWatchlist(item: TmdbOnlineItem): Boolean = withContext(Dispatchers.IO) {
        val existing = watchlistDao.getByKey(item.uniqueKey)
        if (existing != null) {
            watchlistDao.deleteByKey(item.uniqueKey)
            false
        } else {
            watchlistDao.upsert(WatchlistEntity.fromDomain(item))
            true
        }
    }

    suspend fun fetchTrending(filter: OnlineMediaFilter): Result<List<TmdbOnlineItem>> =
        withContext(Dispatchers.IO) {
            val auth = resolveAuth()
                ?: return@withContext Result.failure(IllegalStateException("Chiave API TMDB non configurata"))
            val langTag = preferredLocaleTag()
            val mediaPath = when (filter) {
                OnlineMediaFilter.MOVIES -> MEDIA_MOVIE
                OnlineMediaFilter.SERIES -> MEDIA_TV
                else -> "all"
            }
            runCatching {
                val response = api.getTrending(
                    mediaType = mediaPath,
                    language = langTag,
                    apiKey = auth.apiKeyQuery,
                    authHeader = auth.authHeader
                )
                mapOnlineSearchResults(response.results, forcedMediaType = mediaPath.takeIf { it != "all" })
            }
        }

    suspend fun searchOnline(query: String, filter: OnlineMediaFilter): Result<List<TmdbOnlineItem>> =
        withContext(Dispatchers.IO) {
            val cleaned = query.trim()
            if (cleaned.isBlank()) return@withContext fetchTrending(filter)
            val auth = resolveAuth()
                ?: return@withContext Result.failure(IllegalStateException("Chiave API TMDB non configurata"))
            val langTag = preferredLocaleTag()
            runCatching {
                when (filter) {
                    OnlineMediaFilter.MOVIES -> {
                        val response = api.searchMovie(
                            query = cleaned,
                            language = langTag,
                            apiKey = auth.apiKeyQuery,
                            authHeader = auth.authHeader
                        )
                        mapOnlineSearchResults(response.results, forcedMediaType = MEDIA_MOVIE)
                    }
                    OnlineMediaFilter.SERIES -> {
                        val response = api.searchTv(
                            query = cleaned,
                            language = langTag,
                            apiKey = auth.apiKeyQuery,
                            authHeader = auth.authHeader
                        )
                        mapOnlineSearchResults(response.results, forcedMediaType = MEDIA_TV)
                    }
                    else -> {
                        val response = api.searchMulti(
                            query = cleaned,
                            language = langTag,
                            apiKey = auth.apiKeyQuery,
                            authHeader = auth.authHeader
                        )
                        mapOnlineSearchResults(response.results, forcedMediaType = null)
                    }
                }
            }
        }

    suspend fun discoverOnline(
        query: String,
        filter: OnlineMediaFilter,
        discoverFilters: OnlineDiscoverFilters
    ): Result<List<TmdbOnlineItem>> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        // If user selected a specific actor/person, show their filmography
        if (discoverFilters.selectedPersonId != null && cleaned.isBlank()) {
            return@withContext fetchPersonFilmography(
                personId = discoverFilters.selectedPersonId,
                mediaFilter = filter
            )
        }
        // If user typed a query, run standard TMDB text search (then filter locally by year if selected)
        if (cleaned.isNotBlank()) {
            val base = searchOnline(cleaned, filter)
            return@withContext base.map { list ->
                applyLocalFiltersAndSort(list, discoverFilters)
            }
        }
        // If no advanced discover filters are active, use Trending
        if (!discoverFilters.hasActiveDiscoverCriteria) {
            return@withContext fetchTrending(filter)
        }

        val auth = resolveAuth()
            ?: return@withContext Result.failure(IllegalStateException("Chiave API TMDB non configurata"))
        val langTag = preferredLocaleTag()
        val genreParam = discoverFilters.genreId?.toString()
        val yearOpt = discoverFilters.yearOption
        val minVotes = if (discoverFilters.sortOption == OnlineSortOption.TOP_RATED) 200 else null

        runCatching {
            when (filter) {
                OnlineMediaFilter.MOVIES -> {
                    val response = api.discoverMovie(
                        language = langTag,
                        sortBy = discoverFilters.sortOption.movieSortParam,
                        withGenres = genreParam,
                        primaryReleaseYear = yearOpt.exactYear,
                        releaseDateGte = yearOpt.minDate,
                        releaseDateLte = yearOpt.maxDate,
                        voteCountGte = minVotes,
                        apiKey = auth.apiKeyQuery,
                        authHeader = auth.authHeader
                    )
                    mapOnlineSearchResults(response.results, forcedMediaType = MEDIA_MOVIE)
                }
                OnlineMediaFilter.SERIES -> {
                    val response = api.discoverTv(
                        language = langTag,
                        sortBy = discoverFilters.sortOption.tvSortParam,
                        withGenres = genreParam,
                        firstAirDateYear = yearOpt.exactYear,
                        airDateGte = yearOpt.minDate,
                        airDateLte = yearOpt.maxDate,
                        voteCountGte = minVotes,
                        apiKey = auth.apiKeyQuery,
                        authHeader = auth.authHeader
                    )
                    mapOnlineSearchResults(response.results, forcedMediaType = MEDIA_TV)
                }
                else -> {
                    val movieRes = runCatching {
                        api.discoverMovie(
                            language = langTag,
                            sortBy = discoverFilters.sortOption.movieSortParam,
                            withGenres = genreParam,
                            primaryReleaseYear = yearOpt.exactYear,
                            releaseDateGte = yearOpt.minDate,
                            releaseDateLte = yearOpt.maxDate,
                            voteCountGte = minVotes,
                            apiKey = auth.apiKeyQuery,
                            authHeader = auth.authHeader
                        ).results
                    }.getOrDefault(emptyList())
                    val tvRes = runCatching {
                        api.discoverTv(
                            language = langTag,
                            sortBy = discoverFilters.sortOption.tvSortParam,
                            withGenres = genreParam,
                            firstAirDateYear = yearOpt.exactYear,
                            airDateGte = yearOpt.minDate,
                            airDateLte = yearOpt.maxDate,
                            voteCountGte = minVotes,
                            apiKey = auth.apiKeyQuery,
                            authHeader = auth.authHeader
                        ).results
                    }.getOrDefault(emptyList())

                    val combined = mapOnlineSearchResults(movieRes, MEDIA_MOVIE) +
                        mapOnlineSearchResults(tvRes, MEDIA_TV)
                    when (discoverFilters.sortOption) {
                        OnlineSortOption.TOP_RATED -> combined.sortedByDescending { it.voteAverage }
                        OnlineSortOption.NEWEST -> combined.sortedByDescending { it.releaseYear }
                        else -> combined.sortedByDescending { it.popularity }
                    }
                }
            }
        }
    }

    private fun applyLocalFiltersAndSort(
        items: List<TmdbOnlineItem>,
        filters: OnlineDiscoverFilters
    ): List<TmdbOnlineItem> {
        val yearOpt = filters.yearOption
        val yearFiltered = items.filter { item ->
            val y = item.releaseYear.toIntOrNull()
            when {
                yearOpt.exactYear != null -> y == yearOpt.exactYear
                yearOpt.minDate != null || yearOpt.maxDate != null -> {
                    val minY = yearOpt.minDate?.take(4)?.toIntOrNull() ?: Int.MIN_VALUE
                    val maxY = yearOpt.maxDate?.take(4)?.toIntOrNull() ?: Int.MAX_VALUE
                    y != null && y in minY..maxY
                }
                else -> true
            }
        }
        return when (filters.sortOption) {
            OnlineSortOption.TOP_RATED -> yearFiltered.sortedByDescending { it.voteAverage }
            OnlineSortOption.NEWEST -> yearFiltered.sortedByDescending { it.releaseYear }
            OnlineSortOption.POPULAR -> yearFiltered.sortedByDescending { it.popularity }
            OnlineSortOption.TRENDING -> yearFiltered
        }
    }

    suspend fun searchPeople(query: String): Result<List<TmdbPersonSummary>> =
        withContext(Dispatchers.IO) {
            val auth = resolveAuth()
                ?: return@withContext Result.failure(IllegalStateException("Chiave API TMDB non configurata"))
            val langTag = preferredLocaleTag()
            val cleaned = query.trim()
            runCatching {
                val response = if (cleaned.isBlank()) {
                    api.getPopularPeople(
                        language = langTag,
                        apiKey = auth.apiKeyQuery,
                        authHeader = auth.authHeader
                    )
                } else {
                    api.searchPerson(
                        query = cleaned,
                        language = langTag,
                        apiKey = auth.apiKeyQuery,
                        authHeader = auth.authHeader
                    )
                }
                response.results
                    .filter { it.id > 0 && it.name.isNotBlank() }
                    .map { dto ->
                        TmdbPersonSummary(
                            personId = dto.id,
                            name = dto.name.trim(),
                            profileUrl = buildImageUrl(dto.profilePath, "w300"),
                            knownForDepartment = dto.knownForDepartment.trim(),
                            knownForTitles = dto.knownFor.mapNotNull { credit ->
                                credit.title.ifBlank { credit.name }.trim().takeIf { it.isNotEmpty() }
                            }.take(3),
                            popularity = dto.popularity
                        )
                    }
            }
        }

    suspend fun fetchPersonFilmography(
        personId: Int,
        mediaFilter: OnlineMediaFilter = OnlineMediaFilter.ALL
    ): Result<List<TmdbOnlineItem>> = withContext(Dispatchers.IO) {
        val auth = resolveAuth()
            ?: return@withContext Result.failure(IllegalStateException("Chiave API TMDB non configurata"))
        val langTag = preferredLocaleTag()
        runCatching {
            val dto = api.getPersonDetails(
                personId = personId,
                language = langTag,
                apiKey = auth.apiKeyQuery,
                authHeader = auth.authHeader
            )
            val seen = mutableSetOf<String>()
            dto.combinedCredits?.cast.orEmpty()
                .sortedByDescending { it.popularity }
                .mapNotNull { credit ->
                    val type = credit.mediaType.lowercase(Locale.ROOT)
                    if (type != MEDIA_MOVIE && type != MEDIA_TV) return@mapNotNull null
                    if (mediaFilter == OnlineMediaFilter.MOVIES && type != MEDIA_MOVIE) return@mapNotNull null
                    if (mediaFilter == OnlineMediaFilter.SERIES && type != MEDIA_TV) return@mapNotNull null
                    if (credit.id <= 0) return@mapNotNull null
                    val key = "${type}_${credit.id}"
                    if (!seen.add(key)) return@mapNotNull null
                    val title = (if (type == MEDIA_MOVIE) credit.title.ifBlank { credit.originalTitle }
                    else credit.name.ifBlank { credit.originalName }).trim()
                    if (title.isBlank()) return@mapNotNull null
                    TmdbOnlineItem(
                        tmdbId = credit.id,
                        mediaType = type,
                        title = title,
                        originalTitle = (if (type == MEDIA_MOVIE) credit.originalTitle else credit.originalName).trim(),
                        overview = credit.overview.trim(),
                        posterUrl = buildImageUrl(credit.posterPath, "w500"),
                        backdropUrl = buildImageUrl(credit.backdropPath, "w1280"),
                        releaseYear = (if (type == MEDIA_MOVIE) credit.releaseDate else credit.firstAirDate).take(4),
                        voteAverage = credit.voteAverage,
                        popularity = credit.popularity
                    )
                }
                .take(40)
        }
    }

    suspend fun fetchGenres(isMovie: Boolean): List<TmdbGenreOption> = withContext(Dispatchers.IO) {
        val fallback = if (isMovie) TmdbGenreOption.DEFAULT_MOVIE_GENRES else TmdbGenreOption.DEFAULT_TV_GENRES
        val auth = resolveAuth() ?: return@withContext fallback
        val langTag = preferredLocaleTag()
        runCatching {
            val res = if (isMovie) {
                api.getMovieGenres(language = langTag, apiKey = auth.apiKeyQuery, authHeader = auth.authHeader)
            } else {
                api.getTvGenres(language = langTag, apiKey = auth.apiKeyQuery, authHeader = auth.authHeader)
            }
            res.genres
                .filter { it.id > 0 && it.name.isNotBlank() }
                .map { TmdbGenreOption(it.id, it.name.trim()) }
                .ifEmpty { fallback }
        }.getOrDefault(fallback)
    }

    suspend fun loadOnlineItemDetailsAndLibraryMatch(
        profileId: Long?,
        item: TmdbOnlineItem
    ): TmdbOnlineMatchResult = withContext(Dispatchers.IO) {
        val details = fetchDirectDetails(item.tmdbId, item.mediaType)
        val matchedMovie = if (profileId != null && item.isMovie) {
            findMatchingVodInLibrary(profileId, item, details)
        } else {
            null
        }
        val matchedSeries = if (profileId != null && !item.isMovie) {
            findMatchingSeriesInLibrary(profileId, item, details)
        } else {
            null
        }
        TmdbOnlineMatchResult(
            item = item,
            details = details,
            matchedMovie = matchedMovie,
            matchedSeries = matchedSeries,
            isLoading = false
        )
    }

    private suspend fun fetchDirectDetails(tmdbId: Int, mediaType: String): TmdbEnrichedDetails? {
        if (tmdbId <= 0) return null
        val cacheKey = "online_v2:$mediaType:$tmdbId"
        val now = System.currentTimeMillis()
        readCachedDetails(cacheKey, now)?.let { return it }

        val auth = resolveAuth() ?: return null
        val langTag = preferredLocaleTag()
        val langCode = preferredLanguageCode()

        return runCatching {
            val enriched = if (mediaType == MEDIA_MOVIE) {
                val dto = api.getMovieDetails(
                    movieId = tmdbId,
                    language = langTag,
                    includeImageLanguage = "$langCode,en,null",
                    includeVideoLanguage = "$langCode,en",
                    apiKey = auth.apiKeyQuery,
                    authHeader = auth.authHeader
                )
                mapMovieDto(dto, emptyList(), langCode, now)
            } else {
                val dto = api.getTvDetails(
                    tvId = tmdbId,
                    language = langTag,
                    includeImageLanguage = "$langCode,en,null",
                    includeVideoLanguage = "$langCode,en",
                    apiKey = auth.apiKeyQuery,
                    authHeader = auth.authHeader
                )
                mapTvDto(dto, emptyList(), langCode, now)
            }
            writeCache(cacheKey, mediaType, tmdbId, detailsAdapter.toJson(enriched), now)
            enriched
        }.getOrNull()
    }

    private suspend fun findMatchingVodInLibrary(
        profileId: Long,
        item: TmdbOnlineItem,
        details: TmdbEnrichedDetails?
    ): VodMovie? {
        if (item.tmdbId > 0) {
            vodDao.findByTmdbIds(profileId, listOf(item.tmdbId.toString()), limit = 1)
                .firstOrNull()?.let { return it.toDomain() }
        }
        val candidateTitles = listOfNotNull(
            item.title.trim().takeIf { it.length >= 2 },
            details?.title?.trim()?.takeIf { it.length >= 2 },
            item.originalTitle.trim().takeIf { it.length >= 2 }
        ).distinct()

        for (title in candidateTitles) {
            val hits = vodDao.findByTitleFragment(profileId, title, limit = 10)
            if (hits.isNotEmpty()) {
                val best = hits.maxByOrNull { entity ->
                    scoreTitleMatch(entity.title, entity.releaseYear, title, item.releaseYear)
                }
                if (best != null) return best.toDomain()
            }
        }
        return null
    }

    private suspend fun findMatchingSeriesInLibrary(
        profileId: Long,
        item: TmdbOnlineItem,
        details: TmdbEnrichedDetails?
    ): TvSeries? {
        if (item.tmdbId > 0) {
            seriesDao.findByTmdbIds(profileId, listOf(item.tmdbId.toString()), limit = 1)
                .firstOrNull()?.let { return it.toDomain() }
        }
        val candidateTitles = listOfNotNull(
            item.title.trim().takeIf { it.length >= 2 },
            details?.title?.trim()?.takeIf { it.length >= 2 },
            item.originalTitle.trim().takeIf { it.length >= 2 }
        ).distinct()

        for (title in candidateTitles) {
            val hits = seriesDao.findByTitleFragment(profileId, title, limit = 10)
            if (hits.isNotEmpty()) {
                val best = hits.maxByOrNull { entity ->
                    scoreTitleMatch(entity.title, entity.releaseYear, title, item.releaseYear)
                }
                if (best != null) return best.toDomain()
            }
        }
        return null
    }

    private fun scoreTitleMatch(
        libraryTitle: String,
        libraryYear: String,
        targetTitle: String,
        targetYear: String
    ): Int {
        val cleanLib = XtreamTitleSanitizer.sanitize(libraryTitle, libraryYear).cleanTitle.lowercase(Locale.ROOT)
        val cleanTarget = targetTitle.lowercase(Locale.ROOT).trim()
        var score = 0
        if (cleanLib == cleanTarget) score += 100
        else if (cleanLib.startsWith(cleanTarget) || cleanTarget.startsWith(cleanLib)) score += 50
        if (targetYear.isNotBlank() && (libraryYear == targetYear || libraryTitle.contains(targetYear))) {
            score += 40
        }
        return score
    }

    private fun mapOnlineSearchResults(
        results: List<TmdbSearchResultDto>,
        forcedMediaType: String?
    ): List<TmdbOnlineItem> {
        return results.mapNotNull { dto ->
            val resolvedType = forcedMediaType ?: dto.mediaType.lowercase(Locale.ROOT)
            if (resolvedType != MEDIA_MOVIE && resolvedType != MEDIA_TV) return@mapNotNull null
            if (dto.id <= 0) return@mapNotNull null
            val title = if (resolvedType == MEDIA_MOVIE) {
                dto.title.ifBlank { dto.originalTitle }
            } else {
                dto.name.ifBlank { dto.originalName }
            }.trim()
            if (title.isBlank()) return@mapNotNull null
            val original = if (resolvedType == MEDIA_MOVIE) dto.originalTitle else dto.originalName
            val year = (if (resolvedType == MEDIA_MOVIE) dto.releaseDate else dto.firstAirDate).take(4)
            TmdbOnlineItem(
                tmdbId = dto.id,
                mediaType = resolvedType,
                title = title,
                originalTitle = original.trim(),
                overview = dto.overview.trim(),
                posterUrl = buildImageUrl(dto.posterPath, "w500"),
                backdropUrl = buildImageUrl(dto.backdropPath, "w1280"),
                releaseYear = year,
                voteAverage = dto.voteAverage,
                popularity = dto.popularity
            )
        }
    }

    private suspend fun resolveAuth(): TmdbAuth? {
        val buildKey = runCatching { BuildConfig.TMDB_API_KEY }.getOrDefault("").trim()
        val raw = if (buildKey.isNotBlank() && buildKey != PLACEHOLDER_KEY) {
            buildKey
        } else {
            runCatching { preferences.settingsFlow.first().tmdbApiKey }.getOrDefault("").trim()
        }
        if (raw.isBlank()) return null

        return if (raw.startsWith("Bearer ", ignoreCase = true)) {
            TmdbAuth(apiKeyQuery = null, authHeader = raw)
        } else if (raw.startsWith("eyJ") || raw.length > 48) {
            // TMDB v4 Read Access Token (JWT)
            TmdbAuth(apiKeyQuery = null, authHeader = "Bearer $raw")
        } else {
            // TMDB v3 API Key
            TmdbAuth(apiKeyQuery = raw, authHeader = null)
        }
    }

    private fun preferredLocaleTag(): String {
        val lang = Locale.getDefault().language.ifBlank { "it" }
        val country = Locale.getDefault().country.ifBlank { if (lang == "it") "IT" else "US" }
        return "$lang-$country"
    }

    private fun preferredLanguageCode(): String = Locale.getDefault().language.ifBlank { "it" }

    suspend fun enrichMovie(movie: VodMovie, forceRefresh: Boolean = false): TmdbEnrichedDetails? =
        withContext(Dispatchers.IO) {
            val cacheKey = "movie:${movie.profileId}:${movie.streamId}"
            val now = System.currentTimeMillis()

            if (!forceRefresh) {
                readCachedDetails(cacheKey, now)?.let { return@withContext it }
            }

            val auth = resolveAuth() ?: return@withContext null
            val langTag = preferredLocaleTag()
            val langCode = preferredLanguageCode()
            val sanitized = XtreamTitleSanitizer.sanitize(movie.title, movie.releaseYear)

            runCatching {
                // Priority 1: Direct TMDB ID lookup from Xtream Codes response
                val directId = movie.tmdbId.trim().toIntOrNull()?.takeIf { it > 0 }

                // Priority 2: Title cleaning & fallback search
                val resolvedId = directId ?: searchBestMovieId(
                    cleanTitle = sanitized.cleanTitle,
                    year = sanitized.year,
                    language = langTag,
                    auth = auth
                ) ?: return@runCatching null

                val dto = api.getMovieDetails(
                    movieId = resolvedId,
                    language = langTag,
                    includeImageLanguage = "$langCode,en,null",
                    includeVideoLanguage = "$langCode,en",
                    apiKey = auth.apiKeyQuery,
                    authHeader = auth.authHeader
                )

                val enriched = mapMovieDto(dto, sanitized.detectedTags, langCode, now)
                writeCache(cacheKey, MEDIA_MOVIE, enriched.tmdbId, detailsAdapter.toJson(enriched), now)
                enriched
            }.getOrNull()
        }

    suspend fun enrichSeries(series: TvSeries, forceRefresh: Boolean = false): TmdbEnrichedDetails? =
        withContext(Dispatchers.IO) {
            val cacheKey = "tv:${series.profileId}:${series.seriesId}"
            val now = System.currentTimeMillis()

            if (!forceRefresh) {
                readCachedDetails(cacheKey, now)?.let { return@withContext it }
            }

            val auth = resolveAuth() ?: return@withContext null
            val langTag = preferredLocaleTag()
            val langCode = preferredLanguageCode()
            val sanitized = XtreamTitleSanitizer.sanitize(series.title, series.releaseYear)

            runCatching {
                val directId = series.tmdbId.trim().toIntOrNull()?.takeIf { it > 0 }
                val resolvedId = directId ?: searchBestTvId(
                    cleanTitle = sanitized.cleanTitle,
                    year = sanitized.year,
                    language = langTag,
                    auth = auth
                ) ?: return@runCatching null

                val dto = api.getTvDetails(
                    tvId = resolvedId,
                    language = langTag,
                    includeImageLanguage = "$langCode,en,null",
                    includeVideoLanguage = "$langCode,en",
                    apiKey = auth.apiKeyQuery,
                    authHeader = auth.authHeader
                )

                val enriched = mapTvDto(dto, sanitized.detectedTags, langCode, now)
                writeCache(cacheKey, MEDIA_TV, enriched.tmdbId, detailsAdapter.toJson(enriched), now)
                enriched
            }.getOrNull()
        }

    private val programArtworkMisses = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * Resolves widescreen TMDB artwork (backdrop / poster / overview) for a Live TV EPG program title
     * so on-air movies, series, and shows in the Home showcase carousel display rich imagery
     * alongside the program title.
     */
    suspend fun enrichProgramTitle(programTitle: String): TmdbEnrichedDetails? =
        withContext(Dispatchers.IO) {
            val cleanedRaw = programTitle
                .replace(Regex("\\s*[-–:|•]\\s*(Stagione|Ep\\.?|Episodio|Parte|Pt\\.?|S\\d+E\\d+).*$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\((Replica|1a\\s*TV|Prima\\s*TV|Live|Diretta|HD|4K|R)\\)", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\b(1a\\s*TV|Prima\\s*visione|Diretta|Live)\\b", RegexOption.IGNORE_CASE), "")
                .trim()
                .trim('-', '–', ':', '|', '•', ' ')
            if (cleanedRaw.length < 3) return@withContext null

            val normalizedKey = cleanedRaw.lowercase(Locale.ROOT)
            val cacheKey = "live_prog:$normalizedKey"
            val now = System.currentTimeMillis()
            readCachedDetails(cacheKey, now)?.let { return@withContext it }
            if (programArtworkMisses.contains(normalizedKey)) return@withContext null

            val auth = resolveAuth() ?: return@withContext null
            val langTag = preferredLocaleTag()
            val sanitized = XtreamTitleSanitizer.sanitize(cleanedRaw, "")
            val query = sanitized.cleanTitle.ifBlank { cleanedRaw }
            if (query.length < 3) return@withContext null

            val resolved = runCatching {
                val response = api.searchMulti(
                    query = query,
                    language = langTag,
                    apiKey = auth.apiKeyQuery,
                    authHeader = auth.authHeader
                )
                val best = response.results
                    .filter { (it.mediaType == MEDIA_MOVIE || it.mediaType == MEDIA_TV) && (!it.backdropPath.isNullOrBlank() || !it.posterPath.isNullOrBlank()) }
                    .maxByOrNull { item ->
                        val hasBackdrop = if (!item.backdropPath.isNullOrBlank()) 20.0 else 0.0
                        val titleText = (item.title ?: item.name ?: item.originalTitle ?: item.originalName).orEmpty()
                        val exactBonus = if (titleText.equals(query, ignoreCase = true)) 40.0 else 0.0
                        val containsBonus = if (titleText.contains(query, ignoreCase = true) || query.contains(titleText, ignoreCase = true)) 15.0 else 0.0
                        hasBackdrop + exactBonus + containsBonus + (item.popularity ?: 0.0).coerceAtMost(30.0)
                    } ?: return@runCatching null

                val backdropUrl = buildImageUrl(best.backdropPath, "w1280")
                val posterUrl = buildImageUrl(best.posterPath, "w500")
                if (backdropUrl.isBlank() && posterUrl.isBlank()) return@runCatching null

                val year = (best.releaseDate ?: best.firstAirDate).orEmpty().take(4)
                val details = TmdbEnrichedDetails(
                    tmdbId = best.id,
                    mediaType = best.mediaType ?: MEDIA_MOVIE,
                    title = (best.title ?: best.name ?: cleanedRaw).ifBlank { cleanedRaw },
                    overview = best.overview.orEmpty(),
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl.ifBlank { posterUrl },
                    voteAverage = best.voteAverage ?: 0.0,
                    releaseYear = year
                )
                writeCache(cacheKey, details.mediaType, details.tmdbId, detailsAdapter.toJson(details), now)
                details
            }.getOrNull()

            if (resolved == null) {
                programArtworkMisses.add(normalizedKey)
            }
            resolved
        }

    suspend fun getSeasonEpisodesMetadata(
        tmdbId: Int,
        seasonNumber: Int
    ): Map<Int, TmdbEpisodeMetadata> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0 || seasonNumber < 0) return@withContext emptyMap()

        val cacheKey = "season:$tmdbId:$seasonNumber"
        val now = System.currentTimeMillis()
        val cached = tmdbCacheDao.getByKey(cacheKey)
        if (cached != null && now - cached.cachedAtMs < CACHE_TTL_MS) {
            runCatching { seasonAdapter.fromJson(cached.payloadJson) }
                .getOrNull()
                ?.let { payload ->
                    return@withContext payload.episodes.associateBy { it.episodeNumber }
                }
        }

        val auth = resolveAuth() ?: return@withContext emptyMap()
        val langTag = preferredLocaleTag()

        runCatching {
            val dto = api.getTvSeasonDetails(
                tvId = tmdbId,
                seasonNumber = seasonNumber,
                language = langTag,
                apiKey = auth.apiKeyQuery,
                authHeader = auth.authHeader
            )
            val episodes = dto.episodes.map { ep ->
                TmdbEpisodeMetadata(
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    title = ep.name,
                    overview = ep.overview,
                    stillUrl = buildImageUrl(ep.stillPath, "w500"),
                    airDate = ep.airDate,
                    runtimeMinutes = ep.runtime ?: 0,
                    voteAverage = ep.voteAverage
                )
            }
            val payload = TmdbSeasonCachePayload(tmdbId = tmdbId, seasonNumber = seasonNumber, episodes = episodes)
            writeCache(cacheKey, "season", tmdbId, seasonAdapter.toJson(payload), now)
            episodes.associateBy { it.episodeNumber }
        }.getOrDefault(emptyMap())
    }

    /**
     * Merges TMDB episode stills, titles, air dates, and descriptions with playable Xtream episode streams.
     */
    fun mergeEpisodesWithTmdb(
        xtreamEpisodes: List<SeriesEpisode>,
        tmdbByEpisodeNumber: Map<Int, TmdbEpisodeMetadata>
    ): List<SeriesEpisode> {
        if (tmdbByEpisodeNumber.isEmpty()) return xtreamEpisodes
        return xtreamEpisodes.map { ep ->
            val meta = tmdbByEpisodeNumber[ep.episodeNumber] ?: return@map ep
            ep.copy(
                title = meta.title.ifBlank { ep.title },
                plot = meta.overview.ifBlank { ep.plot },
                thumbnailUrl = meta.stillUrl.ifBlank { ep.thumbnailUrl },
                airDate = meta.airDate.ifBlank { ep.airDate },
                durationMinutes = if (meta.runtimeMinutes > 0) meta.runtimeMinutes else ep.durationMinutes
            )
        }
    }

    suspend fun loadActorAndLibraryMatches(
        profileId: Long?,
        member: TmdbCastMember
    ): ActorLibraryMatches = withContext(Dispatchers.IO) {
        val personDetails = fetchPersonDetails(member.personId)
        if (profileId == null) {
            return@withContext ActorLibraryMatches(
                member = member,
                personDetails = personDetails,
                isLoading = false
            )
        }

        val matchedMovies = LinkedHashMap<String, VodMovie>()
        val matchedSeries = LinkedHashMap<String, TvSeries>()

        // 1. Direct match by TMDB IDs in user's Xtream library
        val creditMovieIds = personDetails?.creditMovieTmdbIds.orEmpty().take(60)
        if (creditMovieIds.isNotEmpty()) {
            vodDao.findByTmdbIds(profileId, creditMovieIds, limit = 20).forEach { entity ->
                matchedMovies.putIfAbsent(entity.streamId, entity.toDomain())
            }
        }
        val creditTvIds = personDetails?.creditTvTmdbIds.orEmpty().take(60)
        if (creditTvIds.isNotEmpty()) {
            seriesDao.findByTmdbIds(profileId, creditTvIds, limit = 20).forEach { entity ->
                matchedSeries.putIfAbsent(entity.seriesId, entity.toDomain())
            }
        }

        // 2. Match by actor name in Xtream cast metadata
        if (member.name.isNotBlank()) {
            vodDao.findByCastOrTitle(profileId, member.name, limit = 15).forEach { entity ->
                matchedMovies.putIfAbsent(entity.streamId, entity.toDomain())
            }
            seriesDao.findByCastOrTitle(profileId, member.name, limit = 15).forEach { entity ->
                matchedSeries.putIfAbsent(entity.seriesId, entity.toDomain())
            }
        }

        // 3. Match top TMDB credit titles against user's Xtream catalog (fallback when server omits tmdb_id/cast)
        val topTitles = personDetails?.creditTitles.orEmpty()
            .filter { it.length >= 4 }
            .distinct()
            .take(12)
        for (title in topTitles) {
            if (matchedMovies.size < 12) {
                vodDao.findByTitleFragment(profileId, title, limit = 3).forEach { entity ->
                    matchedMovies.putIfAbsent(entity.streamId, entity.toDomain())
                }
            }
            if (matchedSeries.size < 12) {
                seriesDao.findByTitleFragment(profileId, title, limit = 3).forEach { entity ->
                    matchedSeries.putIfAbsent(entity.seriesId, entity.toDomain())
                }
            }
        }

        ActorLibraryMatches(
            member = member,
            personDetails = personDetails,
            matchingMovies = matchedMovies.values.toList(),
            matchingSeries = matchedSeries.values.toList(),
            isLoading = false
        )
    }

    private suspend fun fetchPersonDetails(personId: Int): TmdbPersonDetails? {
        if (personId <= 0) return null
        val cacheKey = "person:$personId"
        val now = System.currentTimeMillis()
        val cached = tmdbCacheDao.getByKey(cacheKey)
        if (cached != null && now - cached.cachedAtMs < CACHE_TTL_MS) {
            runCatching { personAdapter.fromJson(cached.payloadJson) }.getOrNull()?.let { return it }
        }

        val auth = resolveAuth() ?: return null
        val langTag = preferredLocaleTag()
        return runCatching {
            val dto = api.getPersonDetails(
                personId = personId,
                language = langTag,
                apiKey = auth.apiKeyQuery,
                authHeader = auth.authHeader
            )
            // Fallback to English bio if localized biography is empty
            val bio = if (dto.biography.isNotBlank() || langTag.startsWith("en")) {
                dto.biography
            } else {
                runCatching {
                    api.getPersonDetails(
                        personId = personId,
                        language = "en-US",
                        apiKey = auth.apiKeyQuery,
                        authHeader = auth.authHeader
                    ).biography
                }.getOrDefault("")
            }
            val person = mapPersonDto(dto, bio)
            writeCache(cacheKey, "person", personId, personAdapter.toJson(person), now)
            person
        }.getOrNull()
    }

    suspend fun getCachedLibraryWallpapers(limit: Int = 40): List<AmbientWallpaperSlide> =
        withContext(Dispatchers.IO) {
            val rows = tmdbCacheDao.getRecentMediaDetails(limit * 2)
            val seen = HashSet<String>()
            val slides = ArrayList<AmbientWallpaperSlide>(limit)
            for (row in rows) {
                val details = runCatching { detailsAdapter.fromJson(row.payloadJson) }.getOrNull() ?: continue
                val backdrop = details.backdropUrl.trim()
                if (backdrop.isBlank() || !seen.add(backdrop)) continue
                val label = if (details.mediaType.equals(MEDIA_TV, ignoreCase = true)) "SERIE TV" else "FILM"
                val rating = if (details.voteAverage > 0.1) String.format(Locale.US, "%.1f", details.voteAverage) else ""
                slides.add(
                    AmbientWallpaperSlide(
                        id = "${details.mediaType}:${details.tmdbId}",
                        title = details.title.trim(),
                        backdropUrl = backdrop,
                        logoUrl = details.officialLogoUrl.trim(),
                        mediaTypeLabel = label,
                        releaseYear = details.releaseYear.trim(),
                        ratingText = rating,
                        tagline = details.tagline.trim()
                    )
                )
                if (slides.size >= limit) break
            }
            slides
        }

    /**
     * Pre-hydrates recent non-expired TMDB details from Room into an in-memory lookup map
     * keyed by cacheKey (`movie:<profileId>:<streamId>` / `tv:<profileId>:<seriesId>`)
     * so Movies & Series hero backdrops and official logos appear immediately on section entry.
     */
    suspend fun getRecentMediaDetailsMap(limit: Int = 240): Map<String, TmdbEnrichedDetails> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val rows = tmdbCacheDao.getRecentMediaDetails(limit)
            val result = LinkedHashMap<String, TmdbEnrichedDetails>(rows.size)
            for (row in rows) {
                if (now - row.cachedAtMs >= CACHE_TTL_MS) continue
                val details = runCatching { detailsAdapter.fromJson(row.payloadJson) }.getOrNull() ?: continue
                if (details.backdropUrl.isNotBlank() || details.officialLogoUrl.isNotBlank()) {
                    result[row.cacheKey] = details
                }
            }
            result
        }

    /**
     * Fetches trending TMDB movies & TV series enriched with official logos and widescreen
     * backdrops (cached in Room) so the 25-second pause screensaver always has a deep,
     * reliable pool of high-res TMDB wallpapers and logos.
     */
    suspend fun fetchTrendingAmbientWallpapers(limit: Int = 20): List<AmbientWallpaperSlide> =
        withContext(Dispatchers.IO) {
            val trending = fetchTrending(OnlineMediaFilter.ALL).getOrNull().orEmpty()
            if (trending.isEmpty()) return@withContext emptyList()
            val slides = ArrayList<AmbientWallpaperSlide>(limit)
            val seenBackdrops = HashSet<String>()
            for (item in trending) {
                if (slides.size >= limit) break
                val details = runCatching { fetchDirectDetails(item.tmdbId, item.mediaType) }.getOrNull()
                val backdrop = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: item.backdropUrl.trim()
                if (backdrop.isBlank() || !seenBackdrops.add(backdrop)) continue
                val label = if (item.mediaType.equals(MEDIA_TV, ignoreCase = true)) "SERIE TV" else "FILM"
                val vote = details?.voteAverage?.takeIf { it > 0.1 } ?: item.voteAverage
                val rating = if (vote > 0.1) String.format(Locale.US, "%.1f", vote) else ""
                slides.add(
                    AmbientWallpaperSlide(
                        id = "${item.mediaType}:${item.tmdbId}",
                        title = details?.title?.ifBlank { item.title }?.trim() ?: item.title.trim(),
                        backdropUrl = backdrop,
                        logoUrl = details?.officialLogoUrl.orEmpty().trim(),
                        mediaTypeLabel = label,
                        releaseYear = details?.releaseYear?.ifBlank { item.releaseYear }?.trim() ?: item.releaseYear.trim(),
                        ratingText = rating,
                        tagline = details?.tagline.orEmpty().trim()
                    )
                )
            }
            slides
        }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        tmdbCacheDao.clearAll()
    }

    suspend fun getCacheCount(): Int = withContext(Dispatchers.IO) {
        tmdbCacheDao.countEntries()
    }

    suspend fun pruneExpiredCache() = withContext(Dispatchers.IO) {
        tmdbCacheDao.deleteExpired(System.currentTimeMillis() - CACHE_TTL_MS)
    }

    private suspend fun readCachedDetails(cacheKey: String, now: Long): TmdbEnrichedDetails? {
        val entry = tmdbCacheDao.getByKey(cacheKey) ?: return null
        if (now - entry.cachedAtMs >= CACHE_TTL_MS) return null
        return runCatching { detailsAdapter.fromJson(entry.payloadJson) }.getOrNull()
    }

    private suspend fun writeCache(
        cacheKey: String,
        mediaType: String,
        tmdbId: Int,
        json: String,
        now: Long
    ) {
        tmdbCacheDao.upsert(
            TmdbCacheEntity(
                cacheKey = cacheKey,
                mediaType = mediaType,
                tmdbId = tmdbId,
                payloadJson = json,
                cachedAtMs = now
            )
        )
    }

    private suspend fun searchBestMovieId(
        cleanTitle: String,
        year: Int?,
        language: String,
        auth: TmdbAuth
    ): Int? {
        if (cleanTitle.isBlank()) return null
        val withYear = api.searchMovie(
            query = cleanTitle,
            year = year,
            language = language,
            apiKey = auth.apiKeyQuery,
            authHeader = auth.authHeader
        ).results
        val candidates = if (withYear.isNotEmpty() || year == null) {
            withYear
        } else {
            api.searchMovie(
                query = cleanTitle,
                year = null,
                language = language,
                apiKey = auth.apiKeyQuery,
                authHeader = auth.authHeader
            ).results
        }
        return pickBestSearchCandidate(candidates, cleanTitle, year)?.id
    }

    private suspend fun searchBestTvId(
        cleanTitle: String,
        year: Int?,
        language: String,
        auth: TmdbAuth
    ): Int? {
        if (cleanTitle.isBlank()) return null
        val withYear = api.searchTv(
            query = cleanTitle,
            firstAirDateYear = year,
            language = language,
            apiKey = auth.apiKeyQuery,
            authHeader = auth.authHeader
        ).results
        val candidates = if (withYear.isNotEmpty() || year == null) {
            withYear
        } else {
            api.searchTv(
                query = cleanTitle,
                firstAirDateYear = null,
                language = language,
                apiKey = auth.apiKeyQuery,
                authHeader = auth.authHeader
            ).results
        }
        return pickBestSearchCandidate(candidates, cleanTitle, year)?.id
    }

    private fun pickBestSearchCandidate(
        results: List<TmdbSearchResultDto>,
        cleanTitle: String,
        year: Int?
    ): TmdbSearchResultDto? {
        if (results.isEmpty()) return null
        val normalizedQuery = cleanTitle.lowercase(Locale.ROOT).trim()
        return results.maxByOrNull { item ->
            val candidateTitle = item.title.ifBlank { item.name }.lowercase(Locale.ROOT).trim()
            val candidateOriginal = item.originalTitle.ifBlank { item.originalName }.lowercase(Locale.ROOT).trim()
            val candidateYear = item.releaseDate.ifBlank { item.firstAirDate }.take(4).toIntOrNull()

            var score = item.popularity.coerceAtMost(100.0)
            if (candidateTitle == normalizedQuery || candidateOriginal == normalizedQuery) {
                score += 200.0
            } else if (candidateTitle.startsWith(normalizedQuery) || normalizedQuery.startsWith(candidateTitle)) {
                score += 80.0
            }
            if (year != null && candidateYear == year) {
                score += 120.0
            }
            if (item.backdropPath.isNotBlank()) score += 10.0
            score
        }
    }

    private fun mapMovieDto(
        dto: TmdbMovieDetailsDto,
        detectedTags: List<String>,
        langCode: String,
        now: Long
    ): TmdbEnrichedDetails {
        val logoUrl = selectBestLogoUrl(dto.images?.logos.orEmpty(), langCode)
        val backdropPath = dto.backdropPath.ifBlank {
            dto.images?.backdrops?.firstOrNull()?.filePath.orEmpty()
        }
        val director = dto.credits?.crew
            ?.filter { it.job.equals("Director", ignoreCase = true) }
            ?.joinToString(", ") { it.name }
            .orEmpty()
        val spoken = dto.spokenLanguages.mapNotNull { it.englishName.ifBlank { it.name }.takeIf(String::isNotBlank) }
            .distinct()
            .take(3)
        val audioSubtitleSummary = buildAudioSubtitleSummary(detectedTags, spoken)

        val (providers, providersLink) = extractWatchProviders(dto.watchProviders)
        return TmdbEnrichedDetails(
            tmdbId = dto.id,
            mediaType = MEDIA_MOVIE,
            title = dto.title.ifBlank { dto.originalTitle },
            tagline = dto.tagline.trim(),
            overview = dto.overview.trim(),
            officialLogoUrl = logoUrl,
            backdropUrl = buildImageUrl(backdropPath, "w1280"),
            posterUrl = buildImageUrl(dto.posterPath, "w500"),
            voteAverage = dto.voteAverage,
            voteCount = dto.voteCount,
            releaseYear = dto.releaseDate.take(4),
            runtimeMinutes = dto.runtime ?: 0,
            numberOfSeasons = 0,
            certification = extractMovieCertification(dto.releaseDates),
            genres = dto.genres.map { it.name }.filter { it.isNotBlank() },
            cast = dto.credits?.cast.orEmpty()
                .sortedBy { it.order }
                .take(16)
                .map { cast ->
                    TmdbCastMember(
                        personId = cast.id,
                        name = cast.name,
                        character = cast.character,
                        profileUrl = buildImageUrl(cast.profilePath, "w185"),
                        department = cast.knownForDepartment
                    )
                },
            director = director,
            trailerYoutubeKey = selectBestTrailerKey(dto.videos?.results.orEmpty(), langCode),
            audioSubtitleInfo = audioSubtitleSummary,
            similarTitles = dto.similar?.results.orEmpty()
                .take(10)
                .map { sim ->
                    TmdbSimilarItem(
                        tmdbId = sim.id,
                        title = sim.title.ifBlank { sim.originalTitle },
                        posterUrl = buildImageUrl(sim.posterPath, "w500"),
                        releaseYear = sim.releaseDate.take(4),
                        voteAverage = sim.voteAverage
                    )
                },
            watchProviders = providers,
            watchProvidersLink = providersLink,
            fetchedAtMs = now
        )
    }

    private fun mapTvDto(
        dto: TmdbTvDetailsDto,
        detectedTags: List<String>,
        langCode: String,
        now: Long
    ): TmdbEnrichedDetails {
        val logoUrl = selectBestLogoUrl(dto.images?.logos.orEmpty(), langCode)
        val backdropPath = dto.backdropPath.ifBlank {
            dto.images?.backdrops?.firstOrNull()?.filePath.orEmpty()
        }
        val creator = dto.createdBy.joinToString(", ") { it.name }.ifBlank {
            dto.credits?.crew
                ?.filter { it.job.equals("Executive Producer", ignoreCase = true) || it.job.equals("Director", ignoreCase = true) }
                ?.take(2)
                ?.joinToString(", ") { it.name }
                .orEmpty()
        }
        val spoken = dto.spokenLanguages.mapNotNull { it.englishName.ifBlank { it.name }.takeIf(String::isNotBlank) }
            .distinct()
            .take(3)
        val audioSubtitleSummary = buildAudioSubtitleSummary(detectedTags, spoken)

        val (providers, providersLink) = extractWatchProviders(dto.watchProviders)
        return TmdbEnrichedDetails(
            tmdbId = dto.id,
            mediaType = MEDIA_TV,
            title = dto.name.ifBlank { dto.originalName },
            tagline = dto.tagline.trim(),
            overview = dto.overview.trim(),
            officialLogoUrl = logoUrl,
            backdropUrl = buildImageUrl(backdropPath, "w1280"),
            posterUrl = buildImageUrl(dto.posterPath, "w500"),
            voteAverage = dto.voteAverage,
            voteCount = dto.voteCount,
            releaseYear = dto.firstAirDate.take(4),
            runtimeMinutes = dto.episodeRunTime.firstOrNull() ?: 0,
            numberOfSeasons = dto.numberOfSeasons,
            certification = extractTvCertification(dto.contentRatings),
            genres = dto.genres.map { it.name }.filter { it.isNotBlank() },
            cast = dto.credits?.cast.orEmpty()
                .sortedBy { it.order }
                .take(16)
                .map { cast ->
                    TmdbCastMember(
                        personId = cast.id,
                        name = cast.name,
                        character = cast.character,
                        profileUrl = buildImageUrl(cast.profilePath, "w185"),
                        department = cast.knownForDepartment
                    )
                },
            director = creator,
            trailerYoutubeKey = selectBestTrailerKey(dto.videos?.results.orEmpty(), langCode),
            audioSubtitleInfo = audioSubtitleSummary,
            similarTitles = dto.similar?.results.orEmpty()
                .take(10)
                .map { sim ->
                    TmdbSimilarItem(
                        tmdbId = sim.id,
                        title = sim.name.ifBlank { sim.originalName },
                        posterUrl = buildImageUrl(sim.posterPath, "w500"),
                        releaseYear = sim.firstAirDate.take(4),
                        voteAverage = sim.voteAverage
                    )
                },
            watchProviders = providers,
            watchProvidersLink = providersLink,
            fetchedAtMs = now
        )
    }

    private fun mapPersonDto(dto: TmdbPersonDetailsDto, biography: String): TmdbPersonDetails {
        val sortedCredits = dto.combinedCredits?.cast.orEmpty()
            .sortedByDescending { it.popularity }
        val movieIds = sortedCredits
            .filter { it.mediaType.equals("movie", ignoreCase = true) && it.id > 0 }
            .map { it.id.toString() }
            .distinct()
        val tvIds = sortedCredits
            .filter { it.mediaType.equals("tv", ignoreCase = true) && it.id > 0 }
            .map { it.id.toString() }
            .distinct()
        val titles = sortedCredits
            .flatMap { listOf(it.title, it.name, it.originalTitle, it.originalName) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(30)

        return TmdbPersonDetails(
            personId = dto.id,
            name = dto.name,
            biography = biography.trim(),
            birthday = dto.birthday,
            placeOfBirth = dto.placeOfBirth,
            profileUrl = buildImageUrl(dto.profilePath, "w300"),
            knownForDepartment = dto.knownForDepartment,
            creditMovieTmdbIds = movieIds,
            creditTvTmdbIds = tvIds,
            creditTitles = titles
        )
    }

    private fun selectBestLogoUrl(logos: List<TmdbImageAssetDto>, preferredLang: String): String {
        // Prefer transparent PNG logos (native Coil decoding without extra SVG dependency)
        val rasterLogos = logos.filter {
            it.filePath.isNotBlank() && !it.filePath.endsWith(".svg", ignoreCase = true)
        }
        if (rasterLogos.isEmpty()) return ""

        val picked = rasterLogos
            .sortedWith(
                compareByDescending<TmdbImageAssetDto> {
                    when {
                        it.iso6391.equals(preferredLang, ignoreCase = true) -> 3
                        it.iso6391.equals("en", ignoreCase = true) -> 2
                        it.iso6391.isBlank() -> 1
                        else -> 0
                    }
                }.thenByDescending { it.voteAverage }
                    .thenByDescending { it.width }
            )
            .firstOrNull() ?: return ""

        return buildImageUrl(picked.filePath, "w500")
    }

    private fun selectBestTrailerKey(videos: List<TmdbVideoDto>, preferredLang: String): String {
        val youtubeVideos = videos.filter {
            it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank()
        }
        if (youtubeVideos.isEmpty()) return ""

        return youtubeVideos.maxByOrNull { video ->
            var score = 0
            if (video.type.equals("Trailer", ignoreCase = true)) score += 100
            else if (video.type.equals("Teaser", ignoreCase = true)) score += 50
            if (video.official) score += 30
            if (video.iso6391.equals(preferredLang, ignoreCase = true)) score += 20
            else if (video.iso6391.equals("en", ignoreCase = true)) score += 10
            score
        }?.key.orEmpty()
    }

    private fun extractMovieCertification(response: TmdbReleaseDatesResponseDto?): String {
        val list = response?.results.orEmpty()
        val preferredCountries = listOf("IT", "US", "GB")
        for (country in preferredCountries) {
            val cert = list.firstOrNull { it.iso31661.equals(country, ignoreCase = true) }
                ?.releaseDates
                ?.firstOrNull { it.certification.isNotBlank() }
                ?.certification
            if (!cert.isNullOrBlank()) return cert
        }
        return list.firstNotNullOfOrNull { country ->
            country.releaseDates.firstOrNull { it.certification.isNotBlank() }?.certification
        }.orEmpty()
    }

    private fun extractTvCertification(response: TmdbContentRatingsResponseDto?): String {
        val list = response?.results.orEmpty()
        val preferredCountries = listOf("IT", "US", "GB")
        for (country in preferredCountries) {
            val rating = list.firstOrNull { it.iso31661.equals(country, ignoreCase = true) }
                ?.rating
            if (!rating.isNullOrBlank()) return rating
        }
        return list.firstOrNull { it.rating.isNotBlank() }?.rating.orEmpty()
    }

    private fun buildAudioSubtitleSummary(tags: List<String>, spokenLanguages: List<String>): String {
        val parts = mutableListOf<String>()
        parts.addAll(tags.take(3))
        if (spokenLanguages.isNotEmpty()) {
            parts.add(spokenLanguages.joinToString(", "))
        }
        return parts.distinct().joinToString(" • ")
    }

    private fun extractWatchProviders(
        response: TmdbWatchProvidersResponseDto?
    ): Pair<List<TmdbWatchProvider>, String> {
        val byCountry = response?.results.orEmpty()
        if (byCountry.isEmpty()) return emptyList<TmdbWatchProvider>() to ""

        val deviceCountry = Locale.getDefault().country.uppercase(Locale.ROOT)
        val candidateCountries = listOf(deviceCountry, "IT", "US", "GB")
            .filter { it.isNotBlank() }
            .distinct()

        val countryData = candidateCountries.firstNotNullOfOrNull { code -> byCountry[code] }
            ?: byCountry.values.firstOrNull()
            ?: return emptyList<TmdbWatchProvider>() to ""

        val seenIds = mutableSetOf<Int>()
        val collected = mutableListOf<TmdbWatchProvider>()

        fun addAll(items: List<com.example.data.remote.tmdb.TmdbWatchProviderDto>, label: String) {
            items.sortedBy { it.displayPriority }.forEach { dto ->
                if (dto.providerId > 0 && dto.providerName.isNotBlank() && seenIds.add(dto.providerId)) {
                    collected.add(
                        TmdbWatchProvider(
                            providerId = dto.providerId,
                            providerName = dto.providerName.trim(),
                            logoUrl = buildImageUrl(dto.logoPath, "w92"),
                            availabilityType = label
                        )
                    )
                }
            }
        }

        addAll(countryData.flatrate, "Abbonamento")
        addAll(countryData.free, "Gratis")
        addAll(countryData.ads, "Gratis con pubb.")
        addAll(countryData.rent, "Noleggio")
        addAll(countryData.buy, "Acquisto")

        return collected.take(10) to countryData.link.trim()
    }

    private fun buildImageUrl(path: String, size: String): String {
        val clean = path.trim()
        if (clean.isBlank()) return ""
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val normalizedPath = if (clean.startsWith("/")) clean else "/$clean"
        return "${TmdbApiService.IMAGE_BASE_URL}$size$normalizedPath"
    }
}
