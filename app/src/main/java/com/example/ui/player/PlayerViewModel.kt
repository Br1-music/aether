package com.example.ui.player

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AetherApplication
import com.example.domain.model.AmbientWallpaperSlide
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.domain.model.MediaContentType
import com.example.domain.model.PlayerSettings
import com.example.domain.model.Profile
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.VideoAspectMode
import com.example.domain.model.ViewerProfile
import com.example.player.AetherPlayerManager
import com.example.player.LiveTimeshiftDiskBuffer
import com.example.player.LiveTimeshiftState
import com.example.player.LiveTimeshiftUrlBuilder
import com.example.player.MediaTrackInfo
import com.example.player.PlayerPlaybackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class ActiveMediaDescriptor(
    val profileId: Long,
    val contentType: MediaContentType,
    val contentId: String,
    val parentSeriesId: String = "",
    val title: String,
    val subtitle: String = "",
    val streamUrl: String,
    val posterUrl: String = "",
    val customUserAgent: String = "",
    val customReferer: String = "",
    val categoryName: String = "",
    /**
     * Optional category filter for Live TV channel zapping.
     * Blank (or "Tutti") means zapping cycles across ALL channels of every category in the profile.
     */
    val zapCategoryFilter: String = "",
    /**
     * When true, Live TV channel zapping cycles across all favorite channels in the profile.
     */
    val zapFavoritesOnly: Boolean = false,
    /**
     * Optional TMDB / rich metadata fields used for the cinematic Pause Screensaver.
     */
    val backdropUrl: String = "",
    val officialLogoUrl: String = "",
    val overview: String = "",
    val releaseYear: String = "",
    val episodeBadge: String = "",
    val seriesTitle: String = "",
    val tmdbId: String = ""
)

data class PauseScreensaverInfo(
    val isEpisode: Boolean,
    val title: String,
    val seriesTitle: String = "",
    val episodeBadge: String = "",
    val subtitle: String = "",
    val releaseYear: String = "",
    val overview: String = "",
    val backdropUrl: String = "",
    val officialLogoUrl: String = ""
)

object AmbientWallpaperHelper {
    fun mergeUniqueSlides(
        existing: List<AmbientWallpaperSlide>,
        incoming: List<AmbientWallpaperSlide>,
        maxCount: Int = 40
    ): List<AmbientWallpaperSlide> {
        val seenUrls = HashSet<String>(existing.size + incoming.size)
        val merged = ArrayList<AmbientWallpaperSlide>((existing.size + incoming.size).coerceAtMost(maxCount))
        for (slide in existing) {
            val url = slide.backdropUrl.trim()
            if (url.isNotBlank() && seenUrls.add(url)) {
                merged.add(slide)
                if (merged.size >= maxCount) return merged
            }
        }
        for (slide in incoming) {
            val url = slide.backdropUrl.trim()
            if (url.isNotBlank() && seenUrls.add(url)) {
                merged.add(slide)
                if (merged.size >= maxCount) return merged
            }
        }
        return merged
    }

    fun nextSlideIndex(currentIndex: Int, totalCount: Int, delta: Int): Int {
        if (totalCount <= 0) return 0
        return ((currentIndex + delta) % totalCount + totalCount) % totalCount
    }
}

object ChannelZapScopeLogic {
    fun resolveZapList(
        allChannels: List<Channel>,
        zapCategoryFilter: String,
        zapFavoritesOnly: Boolean
    ): List<Channel> {
        if (allChannels.isEmpty()) return emptyList()
        val normalizedCategory = zapCategoryFilter.trim()
        val scoped = when {
            zapFavoritesOnly -> allChannels.filter { it.isFavorite }
            normalizedCategory.isBlank() || normalizedCategory.equals("Tutti", ignoreCase = true) -> allChannels
            else -> allChannels.filter { it.categoryName == normalizedCategory }
        }
        return scoped.ifEmpty { allChannels }
    }

    fun nextChannelIndex(
        channels: List<Channel>,
        currentStreamId: String,
        delta: Int
    ): Int {
        if (channels.isEmpty()) return -1
        val idx = channels.indexOfFirst { it.streamId == currentStreamId }
        if (idx < 0) return 0
        val size = channels.size
        return ((idx + delta) % size + size) % size
    }
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AetherApplication
    private val playlistRepo = app.playlistRepository
    private val epgRepo = app.epgRepository
    private val tmdbRepo = app.tmdbRepository
    private val prefs = app.preferences

    val playerManager = AetherPlayerManager(application)
    val playbackState: StateFlow<PlayerPlaybackState> = playerManager.state

    val settings: StateFlow<PlayerSettings> = prefs.settingsFlow
        .catch { emit(PlayerSettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerSettings())

    private val _activeViewerProfileId = MutableStateFlow(ViewerProfile.DEFAULT_PROFILE_ID)

    private val _currentMedia = MutableStateFlow<ActiveMediaDescriptor?>(null)
    val currentMedia: StateFlow<ActiveMediaDescriptor?> = _currentMedia.asStateFlow()

    private val _pauseScreensaverInfo = MutableStateFlow<PauseScreensaverInfo?>(null)
    val pauseScreensaverInfo: StateFlow<PauseScreensaverInfo?> = _pauseScreensaverInfo.asStateFlow()

    private val _ambientWallpapers = MutableStateFlow<List<AmbientWallpaperSlide>>(emptyList())
    val ambientWallpapers: StateFlow<List<AmbientWallpaperSlide>> = _ambientWallpapers.asStateFlow()

    private val _aspectMode = MutableStateFlow(VideoAspectMode.FIT)
    val aspectMode: StateFlow<VideoAspectMode> = _aspectMode.asStateFlow()

    private val _zapChannels = MutableStateFlow<List<Channel>>(emptyList())
    val zapChannels: StateFlow<List<Channel>> = _zapChannels.asStateFlow()

    private val _allProfileChannels = MutableStateFlow<List<Channel>>(emptyList())
    val allProfileChannels: StateFlow<List<Channel>> = _allProfileChannels.asStateFlow()

    private val _epgProgramsByChannel = MutableStateFlow<Map<String, List<EpgProgram>>>(emptyMap())
    val epgProgramsByChannel: StateFlow<Map<String, List<EpgProgram>>> = _epgProgramsByChannel.asStateFlow()

    private val _zapEpg = MutableStateFlow<Map<String, ChannelEpgNowNext>>(emptyMap())
    val zapEpg: StateFlow<Map<String, ChannelEpgNowNext>> = _zapEpg.asStateFlow()

    val currentChannelEpg: StateFlow<ChannelEpgNowNext?> = combine(
        _currentMedia,
        _allProfileChannels,
        _zapEpg
    ) { media, channels, epgMap ->
        if (media == null || media.contentType != MediaContentType.LIVE) return@combine null
        val ch = channels.firstOrNull { it.streamId == media.contentId } ?: return@combine null
        epgMap[ch.epgChannelId.lowercase()]
    }.catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Sleep Timer state
    private val _sleepTimerPreset = MutableStateFlow(SleepTimerPreset.OFF)
    val sleepTimerPreset: StateFlow<SleepTimerPreset> = _sleepTimerPreset.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    private val _sleepTimerNotification = MutableStateFlow<String?>(null)
    val sleepTimerNotification: StateFlow<String?> = _sleepTimerNotification.asStateFlow()

    // TV Series Skip Intro & Next Episode state
    private val _seriesEpisodes = MutableStateFlow<List<SeriesEpisode>>(emptyList())
    private val _introDismissed = MutableStateFlow(false)
    val introDismissed: StateFlow<Boolean> = _introDismissed.asStateFlow()

    private val _nextEpisodeDismissed = MutableStateFlow(false)
    val nextEpisodeDismissed: StateFlow<Boolean> = _nextEpisodeDismissed.asStateFlow()

    private val _playerToast = MutableStateFlow<String?>(null)
    val playerToast: StateFlow<String?> = _playerToast.asStateFlow()

    // Live TV Timeshift (Pause/Resume, Rewind/Forward, Sky-style Restart)
    private val timeshiftBuffer = LiveTimeshiftDiskBuffer(application)
    private val _liveTimeshiftState = MutableStateFlow(LiveTimeshiftState())
    val liveTimeshiftState: StateFlow<LiveTimeshiftState> = _liveTimeshiftState.asStateFlow()

    private var activeProfileSnapshot: Profile? = null
    private var liveOriginalStreamUrl: String = ""
    private var livePausedSinceWallMs: Long = 0L
    private var liveAccumulatedPauseOffsetMs: Long = 0L
    private var hasManualTimeshift: Boolean = false
    private var isPlayingDiskTimeshift: Boolean = false
    private var isPlayingServerRestart: Boolean = false
    private var serverRestartFallbackTriggered: Boolean = false

    val nextEpisode: StateFlow<SeriesEpisode?> = combine(
        _currentMedia,
        _seriesEpisodes
    ) { media, episodes ->
        if (media == null || media.contentType != MediaContentType.EPISODE) {
            null
        } else {
            SeriesOverlayLogic.findNextEpisode(episodes, media.contentId)
        }
    }.catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var startPlaybackJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var seriesEpisodesJob: Job? = null
    private var overlayCatalogJob: Job? = null
    private var screensaverEnrichJob: Job? = null
    private var ambientGalleryJob: Job? = null
    private var loadedOverlayProfileId: Long? = null
    private var lastPersistedMediaKey: String? = null
    private var lastPersistedPositionMs: Long = -1L
    private var lastPersistedDurationMs: Long = -1L

    init {
        viewModelScope.launch {
            prefs.activeViewerProfileIdFlow
                .catch { emit(ViewerProfile.DEFAULT_PROFILE_ID) }
                .collect { viewerId ->
                    _activeViewerProfileId.value = viewerId.ifBlank { ViewerProfile.DEFAULT_PROFILE_ID }
                }
        }
        viewModelScope.launch {
            val defaultAspect = runCatching { prefs.settingsFlow.first().defaultAspectMode }
                .getOrDefault(VideoAspectMode.FIT)
            _aspectMode.value = defaultAspect
        }
        // Automatically recover to the live broadcast if an Xtream catch-up server rejects restart
        viewModelScope.launch {
            playbackState.collect { st ->
                if (isPlayingServerRestart && !serverRestartFallbackTriggered && st.errorMessage != null) {
                    serverRestartFallbackTriggered = true
                    isPlayingServerRestart = false
                    hasManualTimeshift = false
                    val liveUrl = liveOriginalStreamUrl
                    val media = _currentMedia.value
                    if (liveUrl.isNotBlank() && media != null) {
                        val currentSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(PlayerSettings())
                        val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
                        playerManager.playMedia(
                            streamUrl = liveUrl,
                            userAgent = ua,
                            referer = media.customReferer,
                            bufferPreset = currentSettings.bufferPreset,
                            startPositionMs = 0L,
                            engine = currentSettings.externalPlayer
                        )
                        _playerToast.value = "Archivio catch-up non attivo sul server · Ritorno in diretta"
                        refreshLiveTimeshiftState()
                    }
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                playerManager.refreshProgress()
                refreshLiveTimeshiftState()
                runCatching { persistProgressIfNeeded() }
                delay(1000L)
            }
        }
    }

    fun startPlayback(descriptor: ActiveMediaDescriptor, resumeFromSaved: Boolean = true) {
        startPlaybackJob?.cancel()
        // Immediately stop & flush previous stream so rapid channel zapping never overlaps audio
        // and the loading skeleton appears on the very first frame.
        playerManager.prepareForChannelSwitch()
        _currentMedia.value = descriptor
        startPlaybackJob = viewModelScope.launch {
            val resolvedDescriptor = if (
                descriptor.contentType == MediaContentType.EPISODE &&
                descriptor.parentSeriesId.isBlank() &&
                !descriptor.contentId.startsWith("pms_")
            ) {
                val resolvedSeriesId = withContext(Dispatchers.IO) {
                    runCatching {
                        val dao = app.database.seriesDao()
                        dao.findSeriesIdByEpisodeId(descriptor.profileId, descriptor.contentId)
                            ?.takeIf { it.isNotBlank() }
                            ?: run {
                                val candidateTitle = descriptor.seriesTitle.ifBlank {
                                    descriptor.title
                                        .substringBefore(" • ")
                                        .substringBefore(" — ")
                                        .substringBefore(" - ")
                                        .trim()
                                }
                                if (candidateTitle.length >= 2) {
                                    dao.findByTitleFragment(descriptor.profileId, candidateTitle, 5)
                                        .firstOrNull { it.title.equals(candidateTitle, ignoreCase = true) }
                                        ?.seriesId
                                        ?: dao.findByTitleFragment(descriptor.profileId, candidateTitle, 1)
                                            .firstOrNull()
                                            ?.seriesId
                                } else null
                            }
                    }.getOrNull().orEmpty()
                }
                if (resolvedSeriesId.isNotBlank()) {
                    descriptor.copy(parentSeriesId = resolvedSeriesId)
                } else {
                    descriptor
                }
            } else {
                descriptor
            }

            resetLiveTimeshiftInternal(
                isLive = descriptor.contentType == MediaContentType.LIVE,
                originalUrl = if (descriptor.contentType == MediaContentType.LIVE) descriptor.streamUrl else ""
            )

            _currentMedia.value = resolvedDescriptor
            _introDismissed.value = false
            _nextEpisodeDismissed.value = false
            _playerToast.value = null
            lastPersistedMediaKey = null
            lastPersistedPositionMs = -1L
            lastPersistedDurationMs = -1L

            if (descriptor.contentType == MediaContentType.LIVE && descriptor.profileId > 0L) {
                viewModelScope.launch(Dispatchers.IO) {
                    activeProfileSnapshot = runCatching {
                        app.profileRepository.getProfileById(descriptor.profileId)
                    }.getOrNull()
                    refreshLiveTimeshiftState()
                }
            } else {
                activeProfileSnapshot = null
            }

            updateInitialScreensaverInfo(resolvedDescriptor)

            val viewerId = runCatching { prefs.activeViewerProfileIdFlow.first() }
                .getOrDefault(_activeViewerProfileId.value)
                .ifBlank { ViewerProfile.DEFAULT_PROFILE_ID }
            _activeViewerProfileId.value = viewerId

            val currentSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(PlayerSettings())
            val ua = descriptor.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
            val startPos = if (resumeFromSaved && descriptor.contentType != MediaContentType.LIVE) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        playlistRepo.getSavedPositionMs(
                            profileId = descriptor.profileId,
                            contentType = descriptor.contentType,
                            contentId = descriptor.contentId,
                            viewerProfileId = viewerId
                        )
                    }.getOrDefault(0L)
                }
            } else {
                0L
            }

            playerManager.playMedia(
                streamUrl = descriptor.streamUrl,
                userAgent = ua,
                referer = descriptor.customReferer,
                bufferPreset = currentSettings.bufferPreset,
                startPositionMs = startPos,
                engine = currentSettings.externalPlayer
            )

            // Do NOT record movies/episodes on playback open before at least 1 second has elapsed;
            // progress is persisted by persistProgressIfNeeded() / flushProgressNow() once >= 1000ms.

            loadSeriesEpisodesIfNeeded(resolvedDescriptor)
            enrichScreensaverFromTmdbIfNeeded(resolvedDescriptor)
            loadAmbientWallpapersIfNeeded(resolvedDescriptor)

            // Only preload Live channels + EPG when watching Live TV so Movies/Series never
            // stall the UI or waste RAM hydrating thousands of EPG entries on playback start.
            if (descriptor.contentType == MediaContentType.LIVE) {
                loadOverlayCatalog(
                    profileId = descriptor.profileId,
                    zapCategoryFilter = descriptor.zapCategoryFilter,
                    zapFavoritesOnly = descriptor.zapFavoritesOnly
                )
            }
        }
    }

    private fun updateInitialScreensaverInfo(descriptor: ActiveMediaDescriptor) {
        if (descriptor.contentType == MediaContentType.LIVE) {
            _pauseScreensaverInfo.value = null
            return
        }
        val isEpisode = descriptor.contentType == MediaContentType.EPISODE
        val inferredSeries = descriptor.seriesTitle.ifBlank {
            if (isEpisode) descriptor.title.substringBefore(" • S").trim() else ""
        }
        val inferredBadge = descriptor.episodeBadge.ifBlank {
            if (isEpisode && descriptor.title.contains(" • ")) {
                descriptor.title.substringAfter(" • ").trim()
            } else ""
        }
        val primaryTitle = if (isEpisode) {
            descriptor.subtitle.ifBlank { descriptor.title }
        } else {
            descriptor.title
        }
        _pauseScreensaverInfo.value = PauseScreensaverInfo(
            isEpisode = isEpisode,
            title = primaryTitle,
            seriesTitle = inferredSeries,
            episodeBadge = inferredBadge,
            subtitle = if (isEpisode) descriptor.categoryName else descriptor.subtitle,
            releaseYear = descriptor.releaseYear,
            overview = descriptor.overview,
            backdropUrl = descriptor.backdropUrl.ifBlank { descriptor.posterUrl },
            officialLogoUrl = descriptor.officialLogoUrl
        )
    }

    private fun enrichScreensaverFromTmdbIfNeeded(descriptor: ActiveMediaDescriptor) {
        screensaverEnrichJob?.cancel()
        if (descriptor.contentType == MediaContentType.LIVE) return

        val needsEnrichment = descriptor.backdropUrl.isBlank() ||
            descriptor.officialLogoUrl.isBlank() ||
            descriptor.overview.isBlank()
        if (!needsEnrichment) return

        screensaverEnrichJob = viewModelScope.launch {
            val enriched = withContext(Dispatchers.IO) {
                runCatching {
                    when (descriptor.contentType) {
                        MediaContentType.VOD -> {
                            val movie = playlistRepo.getVodMovie(descriptor.profileId, descriptor.contentId)
                                ?: return@runCatching null
                            val tmdb = tmdbRepo.enrichMovie(movie)
                            val current = _pauseScreensaverInfo.value
                            PauseScreensaverInfo(
                                isEpisode = false,
                                title = tmdb?.title?.ifBlank { descriptor.title } ?: descriptor.title,
                                subtitle = tmdb?.genres?.take(3)?.joinToString(" • ").orEmpty()
                                    .ifBlank { current?.subtitle.orEmpty().ifBlank { movie.categoryName } },
                                releaseYear = tmdb?.releaseYear?.ifBlank { movie.releaseYear }
                                    ?: descriptor.releaseYear.ifBlank { movie.releaseYear },
                                overview = tmdb?.overview?.ifBlank { movie.plot }
                                    ?: descriptor.overview.ifBlank { movie.plot },
                                backdropUrl = tmdb?.backdropUrl?.ifBlank {
                                    movie.backdropUrl.ifBlank { descriptor.backdropUrl.ifBlank { movie.posterUrl } }
                                } ?: descriptor.backdropUrl.ifBlank { movie.backdropUrl.ifBlank { movie.posterUrl } },
                                officialLogoUrl = tmdb?.officialLogoUrl.orEmpty()
                                    .ifBlank { descriptor.officialLogoUrl }
                            )
                        }

                        MediaContentType.EPISODE -> {
                            val seriesId = descriptor.parentSeriesId
                            val series = if (seriesId.isNotBlank()) {
                                playlistRepo.getSeriesById(descriptor.profileId, seriesId)
                            } else null
                            val tmdb = series?.let { tmdbRepo.enrichSeries(it) }
                            val epList = if (seriesId.isNotBlank()) {
                                runCatching { playlistRepo.observeEpisodes(descriptor.profileId, seriesId).first() }
                                    .getOrDefault(emptyList())
                            } else emptyList()
                            val currentEp = epList.firstOrNull { it.episodeId == descriptor.contentId }
                            val tmdbEpMeta = if (tmdb != null && tmdb.tmdbId > 0 && currentEp != null) {
                                runCatching {
                                    tmdbRepo.getSeasonEpisodesMetadata(tmdb.tmdbId, currentEp.seasonNumber)[currentEp.episodeNumber]
                                }.getOrNull()
                            } else null

                            val badge = descriptor.episodeBadge.ifBlank {
                                currentEp?.let { SeriesOverlayLogic.formatEpisodeBadge(it) }.orEmpty()
                            }
                            val epTitle = tmdbEpMeta?.title?.takeIf { it.isNotBlank() }
                                ?: currentEp?.title?.takeIf { it.isNotBlank() }
                                ?: descriptor.subtitle.ifBlank { descriptor.title }
                            val epOverview = tmdbEpMeta?.overview?.takeIf { it.isNotBlank() }
                                ?: currentEp?.plot?.takeIf { it.isNotBlank() }
                                ?: descriptor.overview.takeIf { it.isNotBlank() }
                                ?: tmdb?.overview?.takeIf { it.isNotBlank() }
                                ?: series?.plot.orEmpty()
                            val backdrop = tmdb?.backdropUrl?.takeIf { it.isNotBlank() }
                                ?: series?.backdropUrl?.takeIf { it.isNotBlank() }
                                ?: tmdbEpMeta?.stillUrl?.takeIf { it.isNotBlank() }
                                ?: descriptor.backdropUrl.takeIf { it.isNotBlank() }
                                ?: series?.coverUrl.orEmpty().ifBlank { descriptor.posterUrl }

                            PauseScreensaverInfo(
                                isEpisode = true,
                                title = epTitle,
                                seriesTitle = tmdb?.title?.takeIf { it.isNotBlank() }
                                    ?: series?.title?.takeIf { it.isNotBlank() }
                                    ?: descriptor.seriesTitle.ifBlank { descriptor.title.substringBefore(" • S").trim() },
                                episodeBadge = badge,
                                subtitle = tmdb?.genres?.take(2)?.joinToString(" • ").orEmpty()
                                    .ifBlank { series?.categoryName.orEmpty() },
                                releaseYear = tmdb?.releaseYear?.takeIf { it.isNotBlank() }
                                    ?: series?.releaseYear.orEmpty(),
                                overview = epOverview,
                                backdropUrl = backdrop,
                                officialLogoUrl = tmdb?.officialLogoUrl.orEmpty()
                                    .ifBlank { descriptor.officialLogoUrl }
                            )
                        }

                        MediaContentType.LIVE -> null
                    }
                }.getOrNull()
            }
            if (enriched != null && _currentMedia.value?.contentId == descriptor.contentId) {
                _pauseScreensaverInfo.value = enriched
            }
        }
    }

    fun markAmbientSlideFailed(slideId: String) {
        if (slideId.isBlank()) return
        val current = _ambientWallpapers.value
        if (current.size <= 1) return
        val filtered = current.filterNot { it.id == slideId }
        if (filtered.size != current.size && filtered.isNotEmpty()) {
            _ambientWallpapers.value = filtered
        }
    }

    /**
     * Builds the Stage 2 extended-pause TMDB wallpaper gallery:
     * 1. Immediately loads cached TMDB widescreen wallpapers & official logos (zero latency).
     * 2. Lazily enriches a balanced sample of the user's library movies & series via TMDB so
     *    they get genuine TMDB backdrops + official logos.
     * 3. Supplements with trending TMDB wallpapers + official logos whenever fewer than 20
     *    TMDB slides exist, guaranteeing the slideshow never stalls or loses logos/backdrops.
     * 4. Only falls back to raw IPTV provider backdrops if TMDB is completely unreachable.
     */
    private fun loadAmbientWallpapersIfNeeded(descriptor: ActiveMediaDescriptor) {
        ambientGalleryJob?.cancel()
        if (descriptor.contentType == MediaContentType.LIVE) {
            _ambientWallpapers.value = emptyList()
            return
        }

        ambientGalleryJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val cached = tmdbRepo.getCachedLibraryWallpapers(limit = 60)
                val (withLogos, withoutLogos) = cached.partition { it.logoUrl.isNotBlank() }
                var slides = AmbientWallpaperHelper.mergeUniqueSlides(
                    existing = emptyList(),
                    incoming = withLogos.shuffled() + withoutLogos.shuffled(),
                    maxCount = 50
                )
                if (slides.isNotEmpty()) {
                    _ambientWallpapers.value = slides
                }

                val profileId = descriptor.profileId
                val movies = if (profileId > 0L) {
                    runCatching {
                        app.database.vodDao().observeMoviesPaged(
                            profileId = profileId,
                            category = "Tutti",
                            favoritesOnly = false,
                            query = "",
                            sortOrder = "RATING_DESC",
                            minYear = 0,
                            maxYear = 9999,
                            minRating = 0.0,
                            limit = 24
                        ).first()
                    }.getOrDefault(emptyList())
                } else emptyList()
                val seriesList = if (profileId > 0L) {
                    runCatching {
                        app.database.seriesDao().observeSeriesPaged(
                            profileId = profileId,
                            category = "Tutti",
                            favoritesOnly = false,
                            query = "",
                            sortOrder = "RATING_DESC",
                            minYear = 0,
                            maxYear = 9999,
                            minRating = 0.0,
                            limit = 24
                        ).first()
                    }.getOrDefault(emptyList())
                } else emptyList()

                // Enrich a balanced sample of library movies & TV series via TMDB for official backdrops & logos
                if (slides.size < 24 && (movies.isNotEmpty() || seriesList.isNotEmpty())) {
                    val sampleMovies = movies.shuffled().take(8).map { it.toDomain() }
                    val sampleSeries = seriesList.shuffled().take(8).map { it.toDomain() }
                    val maxSteps = maxOf(sampleMovies.size, sampleSeries.size)
                    for (idx in 0 until maxSteps) {
                        if (!isActive || slides.size >= 30) break
                        sampleMovies.getOrNull(idx)?.let { movie ->
                            val tmdb = runCatching { tmdbRepo.enrichMovie(movie) }.getOrNull()
                            if (tmdb != null && tmdb.backdropUrl.isNotBlank()) {
                                val slide = AmbientWallpaperSlide(
                                    id = "movie:${tmdb.tmdbId}",
                                    title = tmdb.title.ifBlank { movie.title }.trim(),
                                    backdropUrl = tmdb.backdropUrl.trim(),
                                    logoUrl = tmdb.officialLogoUrl.trim(),
                                    mediaTypeLabel = "FILM",
                                    releaseYear = tmdb.releaseYear.trim(),
                                    ratingText = if (tmdb.voteAverage > 0.1) String.format(Locale.US, "%.1f", tmdb.voteAverage) else "",
                                    tagline = tmdb.tagline.trim()
                                )
                                slides = AmbientWallpaperHelper.mergeUniqueSlides(slides, listOf(slide), maxCount = 50)
                                _ambientWallpapers.value = slides
                            }
                        }
                        if (!isActive || slides.size >= 30) break
                        sampleSeries.getOrNull(idx)?.let { tv ->
                            val tmdb = runCatching { tmdbRepo.enrichSeries(tv) }.getOrNull()
                            if (tmdb != null && tmdb.backdropUrl.isNotBlank()) {
                                val slide = AmbientWallpaperSlide(
                                    id = "tv:${tmdb.tmdbId}",
                                    title = tmdb.title.ifBlank { tv.title }.trim(),
                                    backdropUrl = tmdb.backdropUrl.trim(),
                                    logoUrl = tmdb.officialLogoUrl.trim(),
                                    mediaTypeLabel = "SERIE TV",
                                    releaseYear = tmdb.releaseYear.trim(),
                                    ratingText = if (tmdb.voteAverage > 0.1) String.format(Locale.US, "%.1f", tmdb.voteAverage) else "",
                                    tagline = tmdb.tagline.trim()
                                )
                                slides = AmbientWallpaperHelper.mergeUniqueSlides(slides, listOf(slide), maxCount = 50)
                                _ambientWallpapers.value = slides
                            }
                        }
                    }
                }

                // Always guarantee a rich, reliable pool of TMDB wallpapers + official logos via Trending fallback
                if (isActive && slides.size < 20) {
                    val trendingSlides = runCatching {
                        tmdbRepo.fetchTrendingAmbientWallpapers(limit = 20)
                    }.getOrDefault(emptyList())
                    if (trendingSlides.isNotEmpty()) {
                        slides = AmbientWallpaperHelper.mergeUniqueSlides(
                            existing = slides,
                            incoming = trendingSlides.shuffled(),
                            maxCount = 50
                        )
                        _ambientWallpapers.value = slides
                    }
                }

                // Pure offline fallback: only use raw IPTV backdrops if TMDB returned zero slides
                if (isActive && slides.isEmpty() && (movies.isNotEmpty() || seriesList.isNotEmpty())) {
                    val libraryBackdrops = buildList {
                        movies.asSequence()
                            .filter { it.backdropUrl.isNotBlank() && it.backdropUrl != it.posterUrl }
                            .take(12)
                            .forEach { m ->
                                add(
                                    AmbientWallpaperSlide(
                                        id = "vod:${m.streamId}",
                                        title = m.title.trim(),
                                        backdropUrl = m.backdropUrl.trim(),
                                        mediaTypeLabel = "FILM",
                                        releaseYear = m.releaseYear.trim(),
                                        ratingText = if (m.rating > 0.1) String.format(Locale.US, "%.1f", m.rating) else ""
                                    )
                                )
                            }
                        seriesList.asSequence()
                            .filter { it.backdropUrl.isNotBlank() && it.backdropUrl != it.coverUrl }
                            .take(12)
                            .forEach { s ->
                                add(
                                    AmbientWallpaperSlide(
                                        id = "tv:${s.seriesId}",
                                        title = s.title.trim(),
                                        backdropUrl = s.backdropUrl.trim(),
                                        mediaTypeLabel = "SERIE TV",
                                        releaseYear = s.releaseYear.trim(),
                                        ratingText = if (s.rating > 0.1) String.format(Locale.US, "%.1f", s.rating) else ""
                                    )
                                )
                            }
                    }
                    if (libraryBackdrops.isNotEmpty()) {
                        slides = AmbientWallpaperHelper.mergeUniqueSlides(slides, libraryBackdrops.shuffled(), maxCount = 30)
                        _ambientWallpapers.value = slides
                    }
                }
            }
        }
    }

    private fun loadSeriesEpisodesIfNeeded(descriptor: ActiveMediaDescriptor) {
        seriesEpisodesJob?.cancel()
        if (descriptor.contentType != MediaContentType.EPISODE || descriptor.parentSeriesId.isBlank()) {
            _seriesEpisodes.value = emptyList()
            return
        }
        seriesEpisodesJob = viewModelScope.launch {
            playlistRepo.observeEpisodes(descriptor.profileId, descriptor.parentSeriesId)
                .catch { emit(emptyList()) }
                .collect { episodes ->
                    _seriesEpisodes.value = episodes
                }
        }
    }

    fun skipIntro() {
        val media = _currentMedia.value ?: return
        if (media.contentType != MediaContentType.EPISODE) return
        val st = playbackState.value
        val targetMs = SeriesOverlayLogic.computeSkipIntroTargetMs(
            positionMs = st.currentPositionMs,
            durationMs = st.durationMs
        )
        playerManager.seekTo(targetMs)
        _introDismissed.value = true
        _playerToast.value = "Intro saltata (+1m 25s)"
    }

    fun dismissSkipIntro() {
        _introDismissed.value = true
    }

    fun dismissNextEpisode() {
        _nextEpisodeDismissed.value = true
    }

    fun clearPlayerToast() {
        _playerToast.value = null
    }

    fun playNextEpisode() {
        val current = _currentMedia.value ?: return
        val next = nextEpisode.value ?: return
        val seriesPrefix = current.seriesTitle.ifBlank {
            current.title.substringBefore(" • S").trim().ifBlank { current.title }
        }
        val badge = SeriesOverlayLogic.formatEpisodeBadge(next)
        val nextDescriptor = ActiveMediaDescriptor(
            profileId = next.profileId,
            contentType = MediaContentType.EPISODE,
            contentId = next.episodeId,
            parentSeriesId = current.parentSeriesId.ifBlank { next.seriesId },
            title = "$seriesPrefix • $badge",
            subtitle = next.title,
            streamUrl = next.streamUrl,
            posterUrl = next.thumbnailUrl.ifBlank { current.posterUrl },
            customUserAgent = current.customUserAgent,
            customReferer = current.customReferer,
            categoryName = current.categoryName,
            backdropUrl = current.backdropUrl,
            officialLogoUrl = current.officialLogoUrl,
            overview = next.plot,
            releaseYear = current.releaseYear,
            episodeBadge = badge,
            seriesTitle = seriesPrefix,
            tmdbId = current.tmdbId
        )
        startPlayback(nextDescriptor, resumeFromSaved = false)
    }

    fun ensureOverlayCatalogLoaded() {
        val media = _currentMedia.value ?: return
        if (loadedOverlayProfileId == media.profileId && _allProfileChannels.value.isNotEmpty()) return
        loadOverlayCatalog(
            profileId = media.profileId,
            zapCategoryFilter = media.zapCategoryFilter,
            zapFavoritesOnly = media.zapFavoritesOnly
        )
    }

    private fun loadOverlayCatalog(
        profileId: Long,
        zapCategoryFilter: String,
        zapFavoritesOnly: Boolean
    ) {
        overlayCatalogJob?.cancel()
        overlayCatalogJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val all = if (loadedOverlayProfileId == profileId && _allProfileChannels.value.isNotEmpty()) {
                        _allProfileChannels.value
                    } else {
                        playlistRepo.observeChannels(profileId).first()
                    }
                    val epgMap = if (loadedOverlayProfileId == profileId && _epgProgramsByChannel.value.isNotEmpty()) {
                        _epgProgramsByChannel.value
                    } else {
                        epgRepo.observeUpcomingByChannel(profileId).first()
                    }
                    val nowNext = epgRepo.buildNowNextMap(epgMap)
                    val zap = ChannelZapScopeLogic.resolveZapList(
                        allChannels = all,
                        zapCategoryFilter = zapCategoryFilter,
                        zapFavoritesOnly = zapFavoritesOnly
                    )
                    OverlayCatalogSnapshot(all, epgMap, nowNext, zap)
                }.getOrNull()
            }
            if (result != null) {
                _allProfileChannels.value = result.allChannels
                _epgProgramsByChannel.value = result.epgMap
                _zapEpg.value = result.nowNext
                _zapChannels.value = result.zapChannels
                loadedOverlayProfileId = profileId
            }
        }
    }

    private data class OverlayCatalogSnapshot(
        val allChannels: List<Channel>,
        val epgMap: Map<String, List<EpgProgram>>,
        val nowNext: Map<String, ChannelEpgNowNext>,
        val zapChannels: List<Channel>
    )

    fun zapToChannel(channel: Channel) {
        val previous = _currentMedia.value
        val previousCategoryFilter = previous?.zapCategoryFilter.orEmpty()
        val previousFavoritesOnly = previous?.zapFavoritesOnly ?: false

        val keepCategoryFilter = if (
            previousCategoryFilter.isNotBlank() &&
            !previousCategoryFilter.equals(channel.categoryName, ignoreCase = false)
        ) {
            ""
        } else {
            previousCategoryFilter
        }
        val keepFavoritesOnly = previousFavoritesOnly && channel.isFavorite

        startPlayback(
            ActiveMediaDescriptor(
                profileId = channel.profileId,
                contentType = MediaContentType.LIVE,
                contentId = channel.streamId,
                title = channel.name,
                subtitle = channel.categoryName,
                streamUrl = channel.streamUrl,
                posterUrl = channel.logoUrl,
                customUserAgent = channel.customUserAgent,
                customReferer = channel.customReferer,
                categoryName = channel.categoryName,
                zapCategoryFilter = keepCategoryFilter,
                zapFavoritesOnly = keepFavoritesOnly
            ),
            resumeFromSaved = false
        )
    }

    fun zapRelative(delta: Int) {
        val list = _zapChannels.value.ifEmpty { _allProfileChannels.value }
        val currentId = _currentMedia.value?.contentId ?: return
        val targetIdx = ChannelZapScopeLogic.nextChannelIndex(list, currentId, delta)
        if (targetIdx < 0) return
        zapToChannel(list[targetIdx])
    }

    fun toggleChannelFavorite(channel: Channel) {
        val updatedFavorite = !channel.isFavorite
        _allProfileChannels.value = _allProfileChannels.value.map { ch ->
            if (ch.id == channel.id) ch.copy(isFavorite = updatedFavorite) else ch
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val viewerId = prefs.activeViewerProfileIdFlow.first()
                if (viewerId == com.example.domain.model.ViewerProfile.DEFAULT_PROFILE_ID) {
                    playlistRepo.toggleChannelFavorite(channel)
                } else {
                    prefs.toggleViewerFavoriteId(
                        viewerId = viewerId,
                        profileId = channel.profileId,
                        kind = com.example.data.local.preferences.AetherPreferences.FAVORITE_KIND_LIVE,
                        itemId = channel.streamId
                    )
                }
            }
        }
    }

    private fun resetLiveTimeshiftInternal(isLive: Boolean, originalUrl: String) {
        timeshiftBuffer.stopAndDelete()
        liveOriginalStreamUrl = originalUrl
        livePausedSinceWallMs = 0L
        liveAccumulatedPauseOffsetMs = 0L
        hasManualTimeshift = false
        isPlayingDiskTimeshift = false
        isPlayingServerRestart = false
        serverRestartFallbackTriggered = false
        _liveTimeshiftState.value = LiveTimeshiftState(isLiveChannel = isLive)
    }

    private fun refreshLiveTimeshiftState() {
        val media = _currentMedia.value
        if (media == null || media.contentType != MediaContentType.LIVE) {
            if (_liveTimeshiftState.value.isLiveChannel) {
                _liveTimeshiftState.value = LiveTimeshiftState()
            }
            return
        }
        val st = playbackState.value
        val nowMs = System.currentTimeMillis()
        val currentChannel = _allProfileChannels.value.firstOrNull { it.streamId == media.contentId }
        val nowProgram = currentChannelEpg.value?.now
        val hasServerRestart = nowProgram != null && LiveTimeshiftUrlBuilder.buildXtreamRestartUrl(
            profile = activeProfileSnapshot,
            channel = currentChannel,
            programStartMs = nowProgram.startTimeMs,
            programEndMs = nowProgram.endTimeMs,
            nowMs = nowMs
        ) != null

        val diskBufDurMs = timeshiftBuffer.bufferedDurationMs(nowMs)
        val isDiskActive = timeshiftBuffer.isCapturing.value || isPlayingDiskTimeshift

        val bufferedWindowMs: Long = when {
            isPlayingDiskTimeshift -> maxOf(st.durationMs, diskBufDurMs)
            isPlayingServerRestart -> st.durationMs.coerceAtLeast(st.currentPositionMs)
            else -> maxOf(st.liveWindowDurationMs, diskBufDurMs)
        }

        val windowPositionMs: Long = when {
            bufferedWindowMs > 0L -> st.currentPositionMs.coerceIn(0L, bufferedWindowMs)
            else -> st.currentPositionMs.coerceAtLeast(0L)
        }

        // Normal live viewing: never flag natural HLS/broadcast latency as timeshifted.
        // Only manual user actions (Pause, Rewind, Scrub back, Restart) activate delayed state.
        if (!hasManualTimeshift && !isPlayingDiskTimeshift && !isPlayingServerRestart && livePausedSinceWallMs == 0L) {
            _liveTimeshiftState.value = LiveTimeshiftState(
                isLiveChannel = true,
                isPaused = false,
                isTimeshifted = false,
                isRestartFromBeginning = false,
                isDiskBufferActive = isDiskActive,
                liveOffsetMs = 0L,
                bufferedWindowMs = bufferedWindowMs,
                windowPositionMs = windowPositionMs,
                hasServerRestart = hasServerRestart
            )
            return
        }

        val isPaused = livePausedSinceWallMs > 0L
        val liveOffsetMs: Long = when {
            isPaused -> {
                (liveAccumulatedPauseOffsetMs + (nowMs - livePausedSinceWallMs)).coerceAtLeast(0L)
            }
            isPlayingDiskTimeshift -> {
                val totalWindow = maxOf(st.durationMs, diskBufDurMs)
                (totalWindow - st.currentPositionMs).coerceAtLeast(0L)
            }
            isPlayingServerRestart && nowProgram != null -> {
                ((nowMs - nowProgram.startTimeMs) - st.currentPositionMs).coerceAtLeast(0L)
            }
            else -> {
                liveAccumulatedPauseOffsetMs.coerceAtLeast(0L)
            }
        }

        val stillTimeshifted = isPaused || isPlayingDiskTimeshift || isPlayingServerRestart || liveOffsetMs > 3_000L
        if (!stillTimeshifted) {
            hasManualTimeshift = false
            liveAccumulatedPauseOffsetMs = 0L
        }

        _liveTimeshiftState.value = LiveTimeshiftState(
            isLiveChannel = true,
            isPaused = isPaused,
            isTimeshifted = stillTimeshifted,
            isRestartFromBeginning = isPlayingServerRestart,
            isDiskBufferActive = isDiskActive,
            liveOffsetMs = if (stillTimeshifted) liveOffsetMs else 0L,
            bufferedWindowMs = bufferedWindowMs,
            windowPositionMs = windowPositionMs,
            hasServerRestart = hasServerRestart
        )
    }

    fun togglePlayPause() {
        val media = _currentMedia.value
        if (media?.contentType != MediaContentType.LIVE) {
            playerManager.togglePlayPause()
            flushProgressNow()
            return
        }

        val st = playbackState.value
        val nowMs = System.currentTimeMillis()
        if (st.isPlaying) {
            // Pause live TV right where it is and start local disk timeshift if needed so the
            // user can resume whenever they want without losing a single second of the broadcast.
            playerManager.pause()
            livePausedSinceWallMs = nowMs
            hasManualTimeshift = true
            val needsDiskBuffer = !isPlayingDiskTimeshift &&
                !isPlayingServerRestart &&
                !timeshiftBuffer.isCapturing.value &&
                st.liveWindowDurationMs < 20_000L &&
                LiveTimeshiftUrlBuilder.isHttpStreamUrl(liveOriginalStreamUrl)
            if (needsDiskBuffer) {
                val currentSettings = settings.value
                val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
                timeshiftBuffer.startCapturing(
                    streamUrl = liveOriginalStreamUrl,
                    userAgent = ua,
                    referer = media.customReferer
                )
            }
            _liveTimeshiftState.value = _liveTimeshiftState.value.copy(
                isLiveChannel = true,
                isPaused = true,
                isTimeshifted = true,
                isDiskBufferActive = timeshiftBuffer.isCapturing.value || isPlayingDiskTimeshift
            )
            _playerToast.value = "Diretta in pausa · Premi Play per riprendere quando vuoi"
        } else {
            // Resume live TV right from the paused moment
            val pauseDelta = if (livePausedSinceWallMs > 0L) (nowMs - livePausedSinceWallMs).coerceAtLeast(0L) else 0L
            liveAccumulatedPauseOffsetMs += pauseDelta
            livePausedSinceWallMs = 0L

            val bufferFile = timeshiftBuffer.bufferFile
            val canSwitchToDiskBuffer = !isPlayingDiskTimeshift &&
                !isPlayingServerRestart &&
                bufferFile != null &&
                bufferFile.exists() &&
                bufferFile.length() > 32 * 1024L

            if (canSwitchToDiskBuffer && bufferFile != null) {
                val currentSettings = settings.value
                val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
                isPlayingDiskTimeshift = true
                hasManualTimeshift = true
                playerManager.playLocalFile(
                    filePath = bufferFile.absolutePath,
                    startPositionMs = 0L,
                    userAgent = ua,
                    bufferPreset = currentSettings.bufferPreset,
                    engine = currentSettings.externalPlayer
                )
            } else {
                playerManager.play()
            }
            val delayedNow = isPlayingDiskTimeshift || isPlayingServerRestart || liveAccumulatedPauseOffsetMs > 3_000L
            hasManualTimeshift = delayedNow
            if (!delayedNow) {
                liveAccumulatedPauseOffsetMs = 0L
            }
            _liveTimeshiftState.value = _liveTimeshiftState.value.copy(
                isPaused = false,
                isTimeshifted = delayedNow,
                liveOffsetMs = if (delayedNow) liveAccumulatedPauseOffsetMs else 0L
            )
            _playerToast.value = if (delayedNow) {
                "Ripresa in differita dal punto di pausa"
            } else {
                "Riproduzione ripresa"
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val media = _currentMedia.value
        if (media?.contentType != MediaContentType.LIVE) {
            playerManager.seekTo(positionMs)
            flushProgressNow(explicitPositionMs = positionMs)
            return
        }

        val clamped = positionMs.coerceAtLeast(0L)
        if (isPlayingDiskTimeshift || isPlayingServerRestart) {
            hasManualTimeshift = true
            playerManager.seekTo(clamped)
            refreshLiveTimeshiftState()
            return
        }

        val dur = playbackState.value.durationMs
        if (dur > 4_000L && playbackState.value.isCurrentMediaItemSeekable) {
            val target = clamped.coerceIn(0L, dur)
            playerManager.seekTo(target)
            val delay = (dur - target).coerceAtLeast(0L)
            liveAccumulatedPauseOffsetMs = delay
            hasManualTimeshift = delay > 3_000L
            refreshLiveTimeshiftState()
        }
    }

    fun seekBy(deltaMs: Long) {
        val media = _currentMedia.value
        if (media?.contentType != MediaContentType.LIVE) {
            playerManager.seekBy(deltaMs)
            val estimated = (playbackState.value.currentPositionMs + deltaMs).coerceAtLeast(0L)
            flushProgressNow(explicitPositionMs = estimated)
            return
        }

        val secLabel = if (deltaMs < 0L) "${deltaMs / 1000L}s" else "+${deltaMs / 1000L}s"
        if (isPlayingDiskTimeshift || isPlayingServerRestart) {
            hasManualTimeshift = true
            playerManager.seekBy(deltaMs)
            if (!playbackState.value.isPlaying && livePausedSinceWallMs == 0L) {
                playerManager.play()
            }
            _playerToast.value = "$secLabel · In differita"
            refreshLiveTimeshiftState()
            return
        }

        if (playerManager.seekWithinCurrentWindowBy(deltaMs)) {
            val updatedOffset = (liveAccumulatedPauseOffsetMs - deltaMs).coerceAtLeast(0L)
            liveAccumulatedPauseOffsetMs = updatedOffset
            hasManualTimeshift = updatedOffset > 3_000L
            _playerToast.value = if (deltaMs < 0L) "$secLabel · In differita" else secLabel
            refreshLiveTimeshiftState()
            return
        }

        // Continuous non-seekable TS live stream: engage local disk timeshift buffer seamlessly
        val bufferFile = timeshiftBuffer.bufferFile
        if (deltaMs < 0L) {
            if (bufferFile != null && bufferFile.exists() && bufferFile.length() > 64 * 1024L) {
                val currentSettings = settings.value
                val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
                val approxDur = timeshiftBuffer.bufferedDurationMs()
                val targetStart = (approxDur + deltaMs).coerceAtLeast(0L)
                isPlayingDiskTimeshift = true
                hasManualTimeshift = true
                playerManager.playLocalFile(
                    filePath = bufferFile.absolutePath,
                    startPositionMs = targetStart,
                    userAgent = ua,
                    bufferPreset = currentSettings.bufferPreset,
                    engine = currentSettings.externalPlayer
                )
                _playerToast.value = "$secLabel · Timeshift locale"
            } else if (!timeshiftBuffer.isCapturing.value && LiveTimeshiftUrlBuilder.isHttpStreamUrl(liveOriginalStreamUrl)) {
                val currentSettings = settings.value
                val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
                timeshiftBuffer.startCapturing(
                    streamUrl = liveOriginalStreamUrl,
                    userAgent = ua,
                    referer = media.customReferer
                )
                _playerToast.value = "Buffer timeshift avviato · Riavvolgimento pronto tra pochi secondi"
            } else {
                _playerToast.value = "Buffer timeshift in accumulo..."
            }
            refreshLiveTimeshiftState()
        } else {
            _playerToast.value = "Sei già al punto più recente della diretta"
        }
    }

    fun toggleMute() {
        playerManager.toggleMute()
    }

    /**
     * Sky-Style Restart from Beginning ("Ricomincia dall'inizio"):
     * 1. On Xtream catch-up channels with active EPG, switches seamlessly to the Xtream
     *    `/timeshift/...` stream starting at minute 00:00 of the current program.
     * 2. Otherwise rewinds to 00:00 of the local disk timeshift buffer (if active).
     * 3. Otherwise rewinds to 00:00 of ExoPlayer's live window / back-buffer.
     */
    fun restartCurrentProgram() {
        val media = _currentMedia.value
        if (media?.contentType != MediaContentType.LIVE) {
            seekTo(0L)
            return
        }

        val currentSettings = settings.value
        val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
        val currentChannel = _allProfileChannels.value.firstOrNull { it.streamId == media.contentId }
        val nowProgram = currentChannelEpg.value?.now

        val catchupUrl = if (nowProgram != null) {
            LiveTimeshiftUrlBuilder.buildXtreamRestartUrl(
                profile = activeProfileSnapshot,
                channel = currentChannel,
                programStartMs = nowProgram.startTimeMs,
                programEndMs = nowProgram.endTimeMs
            )
        } else null

        if (catchupUrl != null) {
            timeshiftBuffer.stopAndDelete()
            isPlayingDiskTimeshift = false
            isPlayingServerRestart = true
            hasManualTimeshift = true
            serverRestartFallbackTriggered = false
            livePausedSinceWallMs = 0L
            liveAccumulatedPauseOffsetMs = 0L
            playerManager.playMedia(
                streamUrl = catchupUrl,
                userAgent = ua,
                referer = media.customReferer,
                bufferPreset = currentSettings.bufferPreset,
                startPositionMs = 0L,
                engine = currentSettings.externalPlayer
            )
            _liveTimeshiftState.value = _liveTimeshiftState.value.copy(
                isPaused = false,
                isTimeshifted = true,
                isRestartFromBeginning = true
            )
            val progLabel = nowProgram?.title?.takeIf { it.isNotBlank() } ?: media.title
            _playerToast.value = "Ricominciato dall'inizio · $progLabel"
            return
        }

        val bufferFile = timeshiftBuffer.bufferFile
        if (bufferFile != null && bufferFile.exists() && bufferFile.length() > 32 * 1024L) {
            livePausedSinceWallMs = 0L
            hasManualTimeshift = true
            if (isPlayingDiskTimeshift) {
                playerManager.seekTo(0L)
                playerManager.play()
            } else {
                isPlayingDiskTimeshift = true
                playerManager.playLocalFile(
                    filePath = bufferFile.absolutePath,
                    startPositionMs = 0L,
                    userAgent = ua,
                    bufferPreset = currentSettings.bufferPreset,
                    engine = currentSettings.externalPlayer
                )
            }
            _liveTimeshiftState.value = _liveTimeshiftState.value.copy(
                isPaused = false,
                isTimeshifted = true,
                isDiskBufferActive = true
            )
            _playerToast.value = "Riavvolto all'inizio del buffer locale"
            return
        }

        livePausedSinceWallMs = 0L
        val canSeekWindow = playbackState.value.isCurrentMediaItemSeekable && playbackState.value.durationMs > 4_000L
        if (canSeekWindow) {
            playerManager.restartCurrentProgram()
            hasManualTimeshift = true
            liveAccumulatedPauseOffsetMs = playbackState.value.durationMs
            _liveTimeshiftState.value = _liveTimeshiftState.value.copy(
                isPaused = false,
                isTimeshifted = true,
                liveOffsetMs = playbackState.value.durationMs
            )
            _playerToast.value = "Riavvolto all'inizio della diretta disponibile"
        } else {
            // Still watching live right now; start local timeshift buffer for future rewinds
            if (!timeshiftBuffer.isCapturing.value && LiveTimeshiftUrlBuilder.isHttpStreamUrl(liveOriginalStreamUrl)) {
                timeshiftBuffer.startCapturing(
                    streamUrl = liveOriginalStreamUrl,
                    userAgent = ua,
                    referer = media.customReferer
                )
            }
            _playerToast.value = "Canale senza archivio server · Buffer riavvolgimento attivato da ora"
        }
    }

    fun jumpToLiveEdge() {
        val media = _currentMedia.value
        if (media?.contentType != MediaContentType.LIVE) {
            playerManager.seekToLiveEdge()
            return
        }

        val wasSwitchedSource = isPlayingDiskTimeshift || isPlayingServerRestart
        val liveUrl = liveOriginalStreamUrl.ifBlank { media.streamUrl }
        timeshiftBuffer.stopAndDelete()
        livePausedSinceWallMs = 0L
        liveAccumulatedPauseOffsetMs = 0L
        hasManualTimeshift = false
        isPlayingDiskTimeshift = false
        isPlayingServerRestart = false
        serverRestartFallbackTriggered = false

        if (wasSwitchedSource && liveUrl.isNotBlank()) {
            val currentSettings = settings.value
            val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
            playerManager.playMedia(
                streamUrl = liveUrl,
                userAgent = ua,
                referer = media.customReferer,
                bufferPreset = currentSettings.bufferPreset,
                startPositionMs = 0L,
                engine = currentSettings.externalPlayer
            )
        } else {
            playerManager.seekToLiveEdge()
        }
        _liveTimeshiftState.value = _liveTimeshiftState.value.copy(
            isLiveChannel = true,
            isPaused = false,
            isTimeshifted = false,
            isRestartFromBeginning = false,
            isDiskBufferActive = false,
            liveOffsetMs = 0L
        )
        _playerToast.value = "Tornato in diretta"
    }

    fun selectSleepTimer(preset: SleepTimerPreset) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerPreset.value = preset
        _sleepTimerNotification.value = null

        if (preset == SleepTimerPreset.OFF) {
            _sleepTimerRemainingMs.value = null
            return
        }

        val targetDurationMs: Long = when (preset) {
            SleepTimerPreset.END_OF_PROGRAM -> computeEndOfProgramRemainingMs()
            else -> (preset.durationMinutes ?: 30) * 60_000L
        }

        val endAtMs = System.currentTimeMillis() + targetDurationMs
        _sleepTimerRemainingMs.value = targetDurationMs

        sleepTimerJob = viewModelScope.launch {
            while (isActive) {
                val remaining = (endAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _sleepTimerRemainingMs.value = remaining
                if (remaining <= 0L) {
                    playerManager.pause()
                    _sleepTimerPreset.value = SleepTimerPreset.OFF
                    _sleepTimerRemainingMs.value = null
                    _sleepTimerNotification.value = "Timer di spegnimento scaduto • Riproduzione in pausa"
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun computeEndOfProgramRemainingMs(): Long {
        val now = System.currentTimeMillis()
        val liveProgramEnd = currentChannelEpg.value?.now?.endTimeMs
        if (liveProgramEnd != null && liveProgramEnd > now + 5_000L) {
            return liveProgramEnd - now
        }
        val st = playbackState.value
        if (st.durationMs > st.currentPositionMs + 5_000L) {
            return st.durationMs - st.currentPositionMs
        }
        return 30 * 60_000L
    }

    fun dismissSleepTimerNotification() {
        _sleepTimerNotification.value = null
    }

    fun cycleAspectMode() {
        val values = VideoAspectMode.entries
        val next = values[(values.indexOf(_aspectMode.value) + 1) % values.size]
        setAspectMode(next)
    }

    fun toggleFullscreenAspect() {
        val next = if (_aspectMode.value == VideoAspectMode.FILL) {
            VideoAspectMode.FIT
        } else {
            VideoAspectMode.FILL
        }
        setAspectMode(next)
    }

    fun setAspectMode(mode: VideoAspectMode) {
        _aspectMode.value = mode
        app.applicationScope.launch {
            runCatching { prefs.setDefaultAspectMode(mode) }
        }
    }

    fun selectTrack(track: MediaTrackInfo) {
        playerManager.selectTrack(track)
    }

    fun disableSubtitles() {
        playerManager.disableSubtitles()
    }

    fun setPlaybackSpeed(speed: Float) {
        playerManager.setPlaybackSpeed(speed)
    }

    fun attachExternalSubtitle(uri: Uri) {
        val media = _currentMedia.value ?: return
        viewModelScope.launch {
            val currentSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(PlayerSettings())
            val ua = media.customUserAgent.ifBlank { currentSettings.defaultUserAgent }
            playerManager.attachExternalSubtitle(
                streamUrl = media.streamUrl,
                subtitleUri = uri,
                userAgent = ua,
                referer = media.customReferer,
                bufferPreset = currentSettings.bufferPreset,
                engine = currentSettings.externalPlayer
            )
        }
    }

    /**
     * Immediately persists current movie / episode watch position for the active viewer profile
     * (used on pause, seek, and exit so progress is never lost even after a brief watch).
     */
    fun flushProgressNow(explicitPositionMs: Long? = null) {
        playerManager.refreshProgress()
        val media = _currentMedia.value ?: return
        if (media.contentType == MediaContentType.LIVE || media.contentId.isBlank()) return
        val st = playbackState.value
        val viewerId = _activeViewerProfileId.value.ifBlank { ViewerProfile.DEFAULT_PROFILE_ID }
        val posMs = (explicitPositionMs ?: st.currentPositionMs).coerceAtLeast(0L)
        // Only record into "Continua a guardare" once at least 1 full second of playback has elapsed
        if (posMs < 1_000L) return
        val durMs = st.durationMs.coerceAtLeast(0L)
        val mediaKey = "${viewerId}:${media.profileId}:${media.contentType.name}:${media.contentId}"
        lastPersistedMediaKey = mediaKey
        lastPersistedPositionMs = posMs
        lastPersistedDurationMs = durMs
        app.applicationScope.launch(Dispatchers.IO) {
            runCatching {
                playlistRepo.saveWatchProgress(
                    profileId = media.profileId,
                    contentType = media.contentType,
                    contentId = media.contentId,
                    parentSeriesId = media.parentSeriesId,
                    title = media.title,
                    subtitle = media.subtitle,
                    streamUrl = media.streamUrl,
                    posterUrl = media.posterUrl,
                    customUserAgent = media.customUserAgent,
                    positionMs = posMs,
                    durationMs = durMs,
                    viewerProfileId = viewerId
                )
            }
        }
    }

    /**
     * Called immediately before popping PlayerScreen.
     * Flushes final VOD/Episode watch progress off-thread on applicationScope (surviving
     * ViewModel disposal) and tears down the active stream cleanly so exiting a paused movie
     * or episode NEVER freezes or deadlocks the Main Thread.
     */
    fun prepareForExit(keepPlayingInBackground: Boolean) {
        flushProgressNow()
        if (!keepPlayingInBackground) {
            timeshiftBuffer.stopAndDelete()
            playerManager.stopForExit()
        }
    }

    private suspend fun persistProgressIfNeeded() {
        val media = _currentMedia.value ?: return
        val st = playbackState.value
        if (!st.isPlaying) return

        val viewerId = _activeViewerProfileId.value.ifBlank { ViewerProfile.DEFAULT_PROFILE_ID }
        val mediaKey = "${viewerId}:${media.profileId}:${media.contentType.name}:${media.contentId}"
        val isLive = media.contentType == MediaContentType.LIVE

        if (isLive) {
            if (lastPersistedMediaKey == mediaKey) return
        } else {
            val posMs = st.currentPositionMs.coerceAtLeast(0L)
            // Require at least 1 full second of actual playback before adding to Continue Watching
            if (posMs < 1_000L) return
            val durationJustResolved = st.durationMs > 0L && lastPersistedDurationMs <= 0L
            val positionDeltaOk = kotlin.math.abs(posMs - lastPersistedPositionMs) >= 2000L
            if (lastPersistedMediaKey == mediaKey && !durationJustResolved && !positionDeltaOk) {
                return
            }
        }

        lastPersistedMediaKey = mediaKey
        lastPersistedPositionMs = if (isLive) 0L else st.currentPositionMs.coerceAtLeast(0L)
        lastPersistedDurationMs = st.durationMs.coerceAtLeast(0L)

        withContext(Dispatchers.IO) {
            playlistRepo.saveWatchProgress(
                profileId = media.profileId,
                contentType = media.contentType,
                contentId = media.contentId,
                parentSeriesId = media.parentSeriesId,
                title = media.title,
                subtitle = media.subtitle,
                streamUrl = media.streamUrl,
                posterUrl = media.posterUrl,
                customUserAgent = media.customUserAgent,
                positionMs = if (isLive) 0L else st.currentPositionMs.coerceAtLeast(0L),
                durationMs = st.durationMs.coerceAtLeast(0L),
                viewerProfileId = viewerId
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        sleepTimerJob?.cancel()
        seriesEpisodesJob?.cancel()
        overlayCatalogJob?.cancel()
        screensaverEnrichJob?.cancel()
        ambientGalleryJob?.cancel()
        timeshiftBuffer.stopAndDelete()
        playerManager.release()
    }
}
