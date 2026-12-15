package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AetherDatabase
import com.example.data.local.dao.CategoryCount
import com.example.data.local.dao.ChannelDao
import com.example.data.local.dao.ProfileDao
import com.example.data.local.dao.SeriesDao
import com.example.data.local.dao.VodDao
import com.example.data.local.dao.WatchHistoryDao
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.EpisodeEntity
import com.example.data.local.entity.SeriesEntity
import com.example.data.local.entity.VodEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.data.local.preferences.AetherPreferences
import com.example.data.remote.NetworkModule
import com.example.data.remote.parser.M3uParser
import com.example.data.remote.xtream.XtreamClient
import com.example.domain.model.Channel
import com.example.domain.model.MediaContentType
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TvSeries
import com.example.domain.model.ViewerProfile
import com.example.domain.model.VodMovie
import com.example.domain.model.WatchHistoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request

data class SyncResult(
    val channelsCount: Int,
    val vodCount: Int,
    val seriesCount: Int,
    val detectedEpgUrl: String = ""
)

class PlaylistRepository(
    private val context: Context,
    private val profileDao: ProfileDao,
    private val channelDao: ChannelDao,
    private val vodDao: VodDao,
    private val seriesDao: SeriesDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val xtreamClient: XtreamClient = XtreamClient(),
    private val m3uParser: M3uParser = M3uParser(),
    private val preferences: AetherPreferences? = null,
    private val database: AetherDatabase? = null
) {

    private suspend inline fun <T> runInTransactionIfAvailable(crossinline block: suspend () -> T): T {
        val db = database
        return if (db != null) {
            db.withTransaction { block() }
        } else {
            block()
        }
    }

    fun observeChannels(profileId: Long): Flow<List<Channel>> =
        channelDao.observeChannels(profileId).map { list -> list.map { it.toDomain() } }

    fun observeChannelsPaged(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<Channel>> =
        channelDao.observeChannelsPaged(profileId, category, favoritesOnly, query.trim(), limit)
            .map { list -> list.map { it.toDomain() } }

    fun observeChannelsCount(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String
    ): Flow<Int> = channelDao.observeChannelsCount(profileId, category, favoritesOnly, query.trim())

    fun observeChannelCategories(profileId: Long): Flow<List<String>> {
        val providerOrderFlow = preferences?.observeLiveCategoryOrder(profileId) ?: flowOf(emptyList())
        return combine(channelDao.observeCategories(profileId), providerOrderFlow) { raw, providerOrder ->
            val cleaned = raw.map { it.trim() }
                .filter { it.isNotBlank() && !it.equals("Tutti", ignoreCase = true) }
                .distinct()
            val ordered = applyProviderOrder(cleaned, providerOrder) { it }
            listOf("Tutti") + ordered
        }
    }

    fun observeChannelCategoryCounts(profileId: Long): Flow<List<CategoryCount>> {
        val providerOrderFlow = preferences?.observeLiveCategoryOrder(profileId) ?: flowOf(emptyList())
        return combine(channelDao.observeCategoryCounts(profileId), providerOrderFlow) { raw, providerOrder ->
            normalizeChannelCategoryCountsInPlaylistOrder(raw, providerOrder)
        }
    }

    fun observeFavoriteChannels(profileId: Long): Flow<List<Channel>> =
        channelDao.observeFavoriteChannels(profileId).map { list -> list.map { it.toDomain() } }

    fun observeChannelsByStreamIds(profileId: Long, streamIds: Collection<String>): Flow<List<Channel>> {
        val bounded = streamIds.asSequence().filter { it.isNotBlank() }.distinct().take(500).toList()
        if (bounded.isEmpty()) return flowOf(emptyList())
        return channelDao.observeChannelsByStreamIds(profileId, bounded, 500)
            .map { list -> list.map { it.toDomain() } }
    }

    fun observeVodMovies(profileId: Long): Flow<List<VodMovie>> =
        vodDao.observeMovies(profileId).map { list -> list.map { it.toDomain() } }

    fun observeVodMoviesPaged(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        sortOrder: String = "TITLE_ASC",
        minYear: Int = 0,
        maxYear: Int = 9999,
        minRating: Double = 0.0,
        limit: Int
    ): Flow<List<VodMovie>> =
        vodDao.observeMoviesPaged(
            profileId = profileId,
            category = category,
            favoritesOnly = favoritesOnly,
            query = query.trim(),
            sortOrder = sortOrder,
            minYear = minYear,
            maxYear = maxYear,
            minRating = minRating,
            limit = limit
        ).map { list -> list.map { it.toDomain() } }

    fun observeVodMoviesCount(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        minYear: Int = 0,
        maxYear: Int = 9999,
        minRating: Double = 0.0
    ): Flow<Int> = vodDao.observeMoviesCount(
        profileId = profileId,
        category = category,
        favoritesOnly = favoritesOnly,
        query = query.trim(),
        minYear = minYear,
        maxYear = maxYear,
        minRating = minRating
    )

    fun observeVodCategories(profileId: Long): Flow<List<String>> =
        vodDao.observeCategories(profileId).map { raw ->
            (listOf("Tutti") + raw.map { it.trim() }.filter { it.isNotBlank() && !it.equals("Tutti", ignoreCase = true) }).distinct()
        }

    fun observeVodCategoryCounts(profileId: Long): Flow<List<CategoryCount>> =
        vodDao.observeCategoryCounts(profileId).map(::normalizeCategoryCounts)

    fun observeFavoriteMovies(profileId: Long): Flow<List<VodMovie>> =
        vodDao.observeFavoriteMovies(profileId).map { list -> list.map { it.toDomain() } }

    fun observeMoviesByStreamIds(profileId: Long, streamIds: Collection<String>): Flow<List<VodMovie>> {
        val bounded = streamIds.asSequence().filter { it.isNotBlank() }.distinct().take(500).toList()
        if (bounded.isEmpty()) return flowOf(emptyList())
        return vodDao.observeMoviesByStreamIds(profileId, bounded, 500)
            .map { list -> list.map { it.toDomain() } }
    }

    fun observeVodMovie(profileId: Long, streamId: String): Flow<VodMovie?> =
        vodDao.observeMovie(profileId, streamId).map { it?.toDomain() }

    suspend fun getVodMovie(profileId: Long, streamId: String): VodMovie? =
        vodDao.getMovie(profileId, streamId)?.toDomain()

    fun observeSeriesList(profileId: Long): Flow<List<TvSeries>> =
        seriesDao.observeSeries(profileId).map { list -> list.map { it.toDomain() } }

    fun observeSeriesPaged(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        sortOrder: String = "TITLE_ASC",
        minYear: Int = 0,
        maxYear: Int = 9999,
        minRating: Double = 0.0,
        limit: Int
    ): Flow<List<TvSeries>> =
        seriesDao.observeSeriesPaged(
            profileId = profileId,
            category = category,
            favoritesOnly = favoritesOnly,
            query = query.trim(),
            sortOrder = sortOrder,
            minYear = minYear,
            maxYear = maxYear,
            minRating = minRating,
            limit = limit
        ).map { list -> list.map { it.toDomain() } }

    fun observeSeriesCount(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        minYear: Int = 0,
        maxYear: Int = 9999,
        minRating: Double = 0.0
    ): Flow<Int> = seriesDao.observeSeriesCount(
        profileId = profileId,
        category = category,
        favoritesOnly = favoritesOnly,
        query = query.trim(),
        minYear = minYear,
        maxYear = maxYear,
        minRating = minRating
    )

    fun observeSeriesCategories(profileId: Long): Flow<List<String>> =
        seriesDao.observeCategories(profileId).map { raw ->
            (listOf("Tutti") + raw.map { it.trim() }.filter { it.isNotBlank() && !it.equals("Tutti", ignoreCase = true) }).distinct()
        }

    fun observeSeriesCategoryCounts(profileId: Long): Flow<List<CategoryCount>> =
        seriesDao.observeCategoryCounts(profileId).map(::normalizeCategoryCounts)

    fun observeFavoriteSeries(profileId: Long): Flow<List<TvSeries>> =
        seriesDao.observeFavoriteSeries(profileId).map { list -> list.map { it.toDomain() } }

    fun observeSeriesByStreamIds(profileId: Long, seriesIds: Collection<String>): Flow<List<TvSeries>> {
        val bounded = seriesIds.asSequence().filter { it.isNotBlank() }.distinct().take(500).toList()
        if (bounded.isEmpty()) return flowOf(emptyList())
        return seriesDao.observeSeriesByStreamIds(profileId, bounded, 500)
            .map { list -> list.map { it.toDomain() } }
    }

    private fun normalizeCategoryCounts(raw: List<CategoryCount>): List<CategoryCount> {
        val merged = linkedMapOf<String, Int>()
        raw.forEach { entry ->
            val trimmed = entry.categoryName.trim()
            if (trimmed.isNotBlank() && !trimmed.equals("Tutti", ignoreCase = true) && entry.itemCount > 0) {
                merged[trimmed] = (merged[trimmed] ?: 0) + entry.itemCount
            }
        }
        return merged.entries
            .sortedBy { it.key.lowercase() }
            .map { (name, count) -> CategoryCount(categoryName = name, itemCount = count) }
    }

    private fun normalizeChannelCategoryCountsInPlaylistOrder(
        raw: List<CategoryCount>,
        providerOrder: List<String>
    ): List<CategoryCount> {
        val merged = linkedMapOf<String, Int>()
        raw.forEach { entry ->
            val trimmed = entry.categoryName.trim()
            if (trimmed.isNotBlank() && !trimmed.equals("Tutti", ignoreCase = true) && entry.itemCount > 0) {
                merged[trimmed] = (merged[trimmed] ?: 0) + entry.itemCount
            }
        }
        val listInDaoOrder = merged.entries.map { (name, count) ->
            CategoryCount(categoryName = name, itemCount = count)
        }
        return applyProviderOrder(listInDaoOrder, providerOrder) { it.categoryName }
    }

    private fun <T> applyProviderOrder(
        items: List<T>,
        providerOrder: List<String>,
        nameSelector: (T) -> String
    ): List<T> {
        if (providerOrder.isEmpty() || items.size <= 1) return items
        val rankByName = HashMap<String, Int>(providerOrder.size * 2)
        providerOrder.forEachIndexed { idx, name ->
            val key = name.trim().lowercase()
            if (key.isNotEmpty() && !rankByName.containsKey(key)) {
                rankByName[key] = idx
            }
        }
        return items.withIndex()
            .sortedWith(
                compareBy<IndexedValue<T>> {
                    rankByName[nameSelector(it.value).trim().lowercase()] ?: Int.MAX_VALUE
                }.thenBy { it.index }
            )
            .map { it.value }
    }

    fun observeSeries(profileId: Long, seriesId: String): Flow<TvSeries?> =
        seriesDao.observeSeriesById(profileId, seriesId).map { it?.toDomain() }

    suspend fun getSeriesById(profileId: Long, seriesId: String): TvSeries? =
        seriesDao.getSeriesById(profileId, seriesId)?.toDomain()

    fun observeEpisodes(profileId: Long, seriesId: String): Flow<List<SeriesEpisode>> =
        seriesDao.observeEpisodes(profileId, seriesId).map { list -> list.map { it.toDomain() } }

    fun observeWatchHistory(
        profileId: Long,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ): Flow<List<WatchHistoryItem>> =
        watchHistoryDao.observeHistory(profileId, viewerProfileId).map { list -> list.map { it.toDomain() } }

    suspend fun toggleChannelFavorite(channel: Channel) {
        channelDao.setFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun toggleChannelLocked(channel: Channel) {
        channelDao.setLocked(channel.id, !channel.isLocked)
    }

    suspend fun toggleVodFavorite(movie: VodMovie) {
        vodDao.setFavorite(movie.id, !movie.isFavorite)
    }

    suspend fun toggleSeriesFavorite(series: TvSeries) {
        seriesDao.setFavorite(series.id, !series.isFavorite)
    }

    suspend fun toggleEpisodeWatched(profileId: Long, episodeId: String, watched: Boolean) {
        seriesDao.setEpisodeWatched(profileId, episodeId, watched)
    }

    suspend fun saveWatchProgress(
        profileId: Long,
        contentType: MediaContentType,
        contentId: String,
        parentSeriesId: String = "",
        title: String,
        subtitle: String = "",
        streamUrl: String,
        posterUrl: String = "",
        customUserAgent: String = "",
        positionMs: Long,
        durationMs: Long,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ) {
        val existing = watchHistoryDao.getHistoryItem(profileId, contentType.name, contentId, viewerProfileId)
        val effectiveDuration = if (durationMs > 0L) durationMs else (existing?.durationMs ?: 0L)
        watchHistoryDao.upsertHistory(
            WatchHistoryEntity(
                id = existing?.id ?: 0L,
                profileId = profileId,
                viewerProfileId = viewerProfileId,
                contentType = contentType.name,
                contentId = contentId,
                parentSeriesId = parentSeriesId.ifBlank { existing?.parentSeriesId.orEmpty() },
                title = title.ifBlank { existing?.title.orEmpty() },
                subtitle = subtitle.ifBlank { existing?.subtitle.orEmpty() },
                streamUrl = streamUrl.ifBlank { existing?.streamUrl.orEmpty() },
                posterUrl = posterUrl.ifBlank { existing?.posterUrl.orEmpty() },
                customUserAgent = customUserAgent.ifBlank { existing?.customUserAgent.orEmpty() },
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = effectiveDuration,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        if (viewerProfileId == ViewerProfile.DEFAULT_PROFILE_ID &&
            contentType == MediaContentType.EPISODE &&
            effectiveDuration > 0L
        ) {
            val markWatched = positionMs.toFloat() / effectiveDuration.toFloat() >= 0.90f
            seriesDao.updateEpisodeProgress(profileId, contentId, positionMs, markWatched)
        }
    }

    suspend fun getSavedPositionMs(
        profileId: Long,
        contentType: MediaContentType,
        contentId: String,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ): Long {
        return watchHistoryDao.getHistoryItem(profileId, contentType.name, contentId, viewerProfileId)?.positionMs ?: 0L
    }

    fun observeVodProgress(
        profileId: Long,
        streamId: String,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ): Flow<WatchHistoryItem?> =
        watchHistoryDao.observeHistoryItem(profileId, MediaContentType.VOD.name, streamId, viewerProfileId)
            .map { it?.toDomain() }

    fun observeLatestSeriesHistory(
        profileId: Long,
        seriesId: String,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ): Flow<WatchHistoryItem?> =
        watchHistoryDao.observeLatestEpisodeForSeries(profileId, seriesId, viewerProfileId)
            .map { it?.toDomain() }

    suspend fun resetVodProgress(
        profileId: Long,
        streamId: String,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ) {
        watchHistoryDao.deleteHistoryByContent(profileId, MediaContentType.VOD.name, streamId, viewerProfileId)
    }

    suspend fun resetSeriesProgress(
        profileId: Long,
        seriesId: String,
        viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID
    ) {
        if (viewerProfileId == ViewerProfile.DEFAULT_PROFILE_ID) {
            seriesDao.resetSeriesProgress(profileId, seriesId)
        }
        watchHistoryDao.deleteHistoryForSeries(profileId, seriesId, viewerProfileId)
    }

    suspend fun deleteWatchHistoryItem(id: Long) {
        watchHistoryDao.deleteHistoryItem(id)
    }

    suspend fun clearViewerWatchHistory(viewerProfileId: String) {
        watchHistoryDao.clearViewerHistory(viewerProfileId)
    }

    suspend fun syncProfile(profile: Profile, defaultUserAgent: String): Result<SyncResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (profile.type) {
                    ProfileType.XTREAM -> {
                        val favChannelIds = channelDao.getFavoriteStreamIds(profile.id).toHashSet()
                        val lockedChannelIds = channelDao.getLockedStreamIds(profile.id).toHashSet()
                        val favVodIds = vodDao.getFavoriteStreamIds(profile.id).toHashSet()
                        val favSeriesIds = seriesDao.getFavoriteSeriesIds(profile.id).toHashSet()

                        val stats = xtreamClient.syncFullCatalogStreaming(
                            profile = profile,
                            defaultUserAgent = defaultUserAgent,
                            onBeginLive = { channelDao.deleteByProfile(profile.id) },
                            onLiveBatch = { batch ->
                                val entities = batch.map { ch ->
                                    ChannelEntity.fromDomain(
                                        ch.copy(
                                            isFavorite = ch.streamId in favChannelIds || ch.isFavorite,
                                            isLocked = ch.streamId in lockedChannelIds || ch.isLocked
                                        )
                                    )
                                }
                                channelDao.insertChannels(entities)
                            },
                            onBeginVod = { vodDao.deleteByProfile(profile.id) },
                            onVodBatch = { batch ->
                                val entities = batch.map { movie ->
                                    VodEntity.fromDomain(
                                        movie.copy(isFavorite = movie.streamId in favVodIds || movie.isFavorite)
                                    )
                                }
                                vodDao.insertMovies(entities)
                            },
                            onBeginSeries = { seriesDao.deleteSeriesByProfile(profile.id) },
                            onSeriesBatch = { batch ->
                                val entities = batch.map { series ->
                                    SeriesEntity.fromDomain(
                                        series.copy(isFavorite = series.seriesId in favSeriesIds || series.isFavorite)
                                    )
                                }
                                seriesDao.insertSeries(entities)
                            }
                        )

                        val userInfo = stats.authResponse.userInfo
                        val status = userInfo?.status ?: "Unknown"
                        val epgUrl = xtreamClient.buildXmltvEpgUrl(profile)
                        val updatedEntity = profileDao.getProfileById(profile.id)?.copy(
                            lastSyncedAt = System.currentTimeMillis(),
                            accountStatus = status,
                            expirationTimestamp = userInfo?.expDate?.toLongOrNull()?.times(1000L),
                            activeConnections = userInfo?.activeCons?.toIntOrNull(),
                            maxConnections = userInfo?.maxConnections?.toIntOrNull()
                        )
                        if (stats.liveSucceeded && stats.liveCategoryOrder.isNotEmpty()) {
                            runCatching { preferences?.setLiveCategoryOrder(profile.id, stats.liveCategoryOrder) }
                        }
                        if (updatedEntity != null) profileDao.updateProfile(updatedEntity)

                        SyncResult(
                            channelsCount = stats.channelsCount,
                            vodCount = stats.vodCount,
                            seriesCount = stats.seriesCount,
                            detectedEpgUrl = epgUrl
                        )
                    }

                    ProfileType.M3U_URL -> {
                        val ua = profile.customUserAgent.ifBlank { defaultUserAgent }
                        val favChannelIds = channelDao.getFavoriteStreamIds(profile.id).toHashSet()
                        val lockedChannelIds = channelDao.getLockedStreamIds(profile.id).toHashSet()
                        val favVodIds = vodDao.getFavoriteStreamIds(profile.id).toHashSet()

                        val request = Request.Builder()
                            .url(profile.m3uSource.trim())
                            .header("User-Agent", ua)
                            .build()

                        var clearedLive = false
                        var clearedVod = false
                        val summary = run {
                            var lastErr: Throwable? = null
                            var result: com.example.data.remote.parser.M3uStreamSummary? = null
                            for (attempt in 0..1) {
                                try {
                                    result = NetworkModule.okHttpClient.newCall(request).execute().use { response ->
                                        if (!response.isSuccessful) {
                                            throw IllegalStateException("Errore download M3U (HTTP ${response.code})")
                                        }
                                        val body = response.body ?: throw IllegalStateException("Playlist M3U vuota")
                                        m3uParser.parseStreamingSuspend(
                                            inputStream = body.byteStream(),
                                            profileId = profile.id,
                                            defaultUserAgent = ua,
                                            batchSize = 800,
                                            onChannelsBatch = { batch ->
                                                withContext(Dispatchers.IO) {
                                                    runInTransactionIfAvailable {
                                                        if (!clearedLive) {
                                                            channelDao.deleteByProfile(profile.id)
                                                            clearedLive = true
                                                        }
                                                        channelDao.insertChannels(
                                                            batch.map { ch ->
                                                                ChannelEntity.fromDomain(
                                                                    ch.copy(
                                                                        isFavorite = ch.streamId in favChannelIds || ch.isFavorite,
                                                                        isLocked = ch.streamId in lockedChannelIds || ch.isLocked
                                                                    )
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            },
                                            onVodBatch = { batch ->
                                                withContext(Dispatchers.IO) {
                                                    runInTransactionIfAvailable {
                                                        if (!clearedVod) {
                                                            vodDao.deleteByProfile(profile.id)
                                                            clearedVod = true
                                                        }
                                                        vodDao.insertMovies(
                                                            batch.map { movie ->
                                                                VodEntity.fromDomain(
                                                                    movie.copy(isFavorite = movie.streamId in favVodIds || movie.isFavorite)
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    break
                                } catch (err: Throwable) {
                                    lastErr = err
                                    if (attempt == 0) kotlinx.coroutines.delay(900L)
                                }
                            }
                            result ?: throw (lastErr ?: IllegalStateException("Download M3U non riuscito"))
                        }

                        if (summary.channelsCount == 0 && summary.vodCount == 0) {
                            throw IllegalStateException("La playlist M3U non contiene canali validi")
                        }

                        val effectiveEpg = profile.epgUrl.ifBlank { summary.detectedEpgUrl }
                        profileDao.getProfileById(profile.id)?.let { entity ->
                            profileDao.updateProfile(
                                entity.copy(
                                    lastSyncedAt = System.currentTimeMillis(),
                                    epgUrl = effectiveEpg,
                                    accountStatus = "Attivo (M3U)"
                                )
                            )
                        }

                        runCatching { preferences?.setLiveCategoryOrder(profile.id, emptyList()) }
                        SyncResult(
                            channelsCount = summary.channelsCount,
                            vodCount = summary.vodCount,
                            seriesCount = 0,
                            detectedEpgUrl = effectiveEpg
                        )
                    }

                    ProfileType.M3U_FILE -> {
                        val ua = profile.customUserAgent.ifBlank { defaultUserAgent }
                        val favChannelIds = channelDao.getFavoriteStreamIds(profile.id).toHashSet()
                        val lockedChannelIds = channelDao.getLockedStreamIds(profile.id).toHashSet()
                        val favVodIds = vodDao.getFavoriteStreamIds(profile.id).toHashSet()
                        val uri = Uri.parse(profile.m3uSource)
                        var clearedLive = false
                        var clearedVod = false

                        val summary = context.contentResolver.openInputStream(uri)?.use { stream ->
                            m3uParser.parseStreamingSuspend(
                                inputStream = stream,
                                profileId = profile.id,
                                defaultUserAgent = ua,
                                batchSize = 800,
                                onChannelsBatch = { batch ->
                                    withContext(Dispatchers.IO) {
                                        runInTransactionIfAvailable {
                                            if (!clearedLive) {
                                                channelDao.deleteByProfile(profile.id)
                                                clearedLive = true
                                            }
                                            channelDao.insertChannels(
                                                batch.map { ch ->
                                                    ChannelEntity.fromDomain(
                                                        ch.copy(
                                                            isFavorite = ch.streamId in favChannelIds || ch.isFavorite,
                                                            isLocked = ch.streamId in lockedChannelIds || ch.isLocked
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    }
                                },
                                onVodBatch = { batch ->
                                    withContext(Dispatchers.IO) {
                                        runInTransactionIfAvailable {
                                            if (!clearedVod) {
                                                vodDao.deleteByProfile(profile.id)
                                                clearedVod = true
                                            }
                                            vodDao.insertMovies(
                                                batch.map { movie ->
                                                    VodEntity.fromDomain(
                                                        movie.copy(isFavorite = movie.streamId in favVodIds || movie.isFavorite)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            )
                        } ?: throw IllegalStateException("Impossibile aprire il file M3U selezionato")

                        val effectiveEpg = profile.epgUrl.ifBlank { summary.detectedEpgUrl }
                        profileDao.getProfileById(profile.id)?.let { entity ->
                            profileDao.updateProfile(
                                entity.copy(
                                    lastSyncedAt = System.currentTimeMillis(),
                                    epgUrl = effectiveEpg,
                                    accountStatus = "Locale (M3U)"
                                )
                            )
                        }

                        runCatching { preferences?.setLiveCategoryOrder(profile.id, emptyList()) }
                        SyncResult(
                            channelsCount = summary.channelsCount,
                            vodCount = summary.vodCount,
                            seriesCount = 0,
                            detectedEpgUrl = effectiveEpg
                        )
                    }
                }
            }
        }

    suspend fun loadVodDetails(profile: Profile, movie: VodMovie, defaultUserAgent: String): VodMovie =
        withContext(Dispatchers.IO) {
            if (profile.type != ProfileType.XTREAM || movie.detailsLoaded) return@withContext movie
            runCatching {
                val enriched = xtreamClient.fetchVodDetails(profile, movie, defaultUserAgent)
                vodDao.updateMovie(VodEntity.fromDomain(enriched))
                enriched
            }.getOrDefault(movie)
        }

    suspend fun loadSeriesDetails(
        profile: Profile,
        series: TvSeries,
        defaultUserAgent: String
    ): Pair<TvSeries, List<SeriesEpisode>> = withContext(Dispatchers.IO) {
        if (profile.type != ProfileType.XTREAM) return@withContext (series to emptyList())
        runCatching {
            val (enrichedSeries, episodes) = xtreamClient.fetchSeriesDetails(profile, series, defaultUserAgent)
            seriesDao.updateSeries(SeriesEntity.fromDomain(enrichedSeries))
            seriesDao.replaceEpisodesForSeries(
                profile.id,
                series.seriesId,
                episodes.map { EpisodeEntity.fromDomain(it) }
            )
            enrichedSeries to episodes
        }.getOrElse { series to emptyList() }
    }
}
