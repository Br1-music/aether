package com.example.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AetherApplication
import com.example.data.local.dao.CategoryCount
import com.example.domain.model.ActorLibraryMatches
import com.example.domain.model.ArchiveCategoryFilter
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.domain.model.MediaContentType
import com.example.domain.model.OnlineDiscoverFilters
import com.example.domain.model.OnlineMediaFilter
import com.example.domain.model.OnlineSortOption
import com.example.domain.model.OnlineYearOption
import com.example.domain.model.PersonalMediaEpisode
import com.example.domain.model.PersonalMediaItem
import com.example.domain.model.PersonalMediaServerConfig
import com.example.domain.model.PersonalServerTestResult
import com.example.domain.model.PlayerSettings
import com.example.domain.model.Profile
import com.example.domain.model.PublicDomainItem
import com.example.domain.model.PublicDomainStreamInfo
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TmdbCastMember
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TmdbEpisodeMetadata
import com.example.domain.model.TmdbGenreOption
import com.example.domain.model.TmdbOnlineItem
import com.example.domain.model.TmdbOnlineMatchResult
import com.example.domain.model.TmdbPersonSummary
import com.example.domain.model.TvSeries
import com.example.domain.model.ViewerProfile
import com.example.domain.model.VodMovie
import com.example.domain.model.WatchHistoryItem
import com.example.data.remote.sports.SportsMatchArtworkClient
import com.example.domain.model.ParsedSportMatch
import com.example.domain.model.SportMatchArtwork
import com.example.sync.AutoSyncCoordinator
import com.example.ui.components.VoiceCommandResult
import com.example.update.AppUpdateCheckState
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateInstallState
import com.example.update.AppUpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    HOME("Home"),
    LIVE("Canali"),
    VOD("Film"),
    SERIES("Serie TV"),
    DISCOVER("Cerca online"),
    EPG("Guida TV"),
    FAVORITES("Preferiti"),
    RECENTS("Recenti");

    val supportsCategoryBrowser: Boolean
        get() = this == LIVE || this == VOD || this == SERIES
}

data class TabScrollAnchor(
    val firstVisibleIndex: Int = 0,
    val firstVisibleOffset: Int = 0,
    val lastFocusedItemId: String? = null
)

private data class PagedFilterParams(
    val profileId: Long,
    val category: String,
    val favoritesOnly: Boolean,
    val query: String,
    val limit: Int
)

private data class CatalogPagedFilterParams(
    val profileId: Long,
    val category: String,
    val favoritesOnly: Boolean,
    val query: String,
    val filterState: CatalogFilterState,
    val limit: Int
)

private data class CountFilterParams(
    val profileId: Long,
    val category: String,
    val favoritesOnly: Boolean,
    val query: String
)

private data class CatalogCountFilterParams(
    val profileId: Long,
    val category: String,
    val favoritesOnly: Boolean,
    val query: String,
    val filterState: CatalogFilterState
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val INITIAL_PAGE_SIZE = 80
        const val PAGE_INCREMENT = 60
        const val MAX_IN_MEMORY_PAGE_SIZE = 1_200
        internal const val SEARCH_DEBOUNCE_MS = 300L
        private const val ONLINE_SEARCH_DEBOUNCE_MS = 300L
    }

    private val app = application as AetherApplication
    private val profileRepo = app.profileRepository
    private val playlistRepo = app.playlistRepository
    private val epgRepo = app.epgRepository
    private val tmdbRepo = app.tmdbRepository
    private val archiveClient = app.internetArchiveClient
    private val personalServerClient = app.personalMediaServerClient
    private val prefs = app.preferences

    val activeProfile: StateFlow<Profile?> = profileRepo.activeProfile
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val viewerProfiles: StateFlow<List<ViewerProfile>> = prefs.viewerProfilesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, listOf(ViewerProfile.createDefault()))

    val activeViewerProfile: StateFlow<ViewerProfile> = prefs.activeViewerProfileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ViewerProfile.createDefault())

    private val activeViewerId: StateFlow<String> = prefs.activeViewerProfileIdFlow
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, ViewerProfile.DEFAULT_PROFILE_ID)

    val settings: StateFlow<PlayerSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerSettings())

    val searchHistory: StateFlow<List<String>> = prefs.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val debouncedSearchQuery: StateFlow<String> = _searchQuery
        .debounce { if (it.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
        .map { it.trim() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val debouncedOnlineSearchQuery: StateFlow<String> = _searchQuery
        .debounce { if (it.isBlank()) 0L else ONLINE_SEARCH_DEBOUNCE_MS }
        .map { it.trim() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private data class TabFilterSnapshot(
        val category: String = "Tutti",
        val favoritesOnly: Boolean = false,
        val searchQuery: String = "",
        val catalogFilterState: CatalogFilterState = CatalogFilterState()
    )

    private val _tabBackStack = MutableStateFlow(listOf(HomeTab.HOME))
    val currentTab: StateFlow<HomeTab> = _tabBackStack
        .map { it.lastOrNull() ?: HomeTab.HOME }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeTab.HOME)

    val canNavigateBackTab: StateFlow<Boolean> = _tabBackStack
        .map { it.size > 1 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val perTabFilters = mutableMapOf<HomeTab, TabFilterSnapshot>()

    private val _selectedCategory = MutableStateFlow("Tutti")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _isCategoryBrowserOpen = MutableStateFlow(false)
    val isCategoryBrowserOpen: StateFlow<Boolean> = _isCategoryBrowserOpen.asStateFlow()

    // Tracks which catalog tabs (LIVE / VOD / SERIES) entered their current view from the Category Picker
    // so pressing Back returns to the Category Picker with cursor focus on the exact entered category.
    private val _openedFromCategoryPickerTabs = MutableStateFlow<Set<HomeTab>>(emptySet())
    val openedFromCategoryPickerTabs: StateFlow<Set<HomeTab>> = _openedFromCategoryPickerTabs.asStateFlow()

    private val _favoritesOnly = MutableStateFlow(false)
    val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

    private val _catalogFilterState = MutableStateFlow(CatalogFilterState())
    val catalogFilterState: StateFlow<CatalogFilterState> = _catalogFilterState.asStateFlow()

    private val _channelViewMode = MutableStateFlow(ChannelViewMode.GRID)
    val channelViewMode: StateFlow<ChannelViewMode> = _channelViewMode.asStateFlow()

    private val _unlockedCategories = MutableStateFlow<Set<String>>(emptySet())
    val unlockedCategories: StateFlow<Set<String>> = _unlockedCategories.asStateFlow()

    // Incremental SQLite pagination limits (low-RAM Android TV optimization)
    private val _channelsLimit = MutableStateFlow(INITIAL_PAGE_SIZE)
    private val _moviesLimit = MutableStateFlow(INITIAL_PAGE_SIZE)
    private val _seriesLimit = MutableStateFlow(INITIAL_PAGE_SIZE)

    // Scroll & cursor focus restoration anchors (survive navigation to Detail/Player screens)
    private val _vodScrollAnchor = MutableStateFlow(TabScrollAnchor())
    val vodScrollAnchor: StateFlow<TabScrollAnchor> = _vodScrollAnchor.asStateFlow()

    private val _seriesScrollAnchor = MutableStateFlow(TabScrollAnchor())
    val seriesScrollAnchor: StateFlow<TabScrollAnchor> = _seriesScrollAnchor.asStateFlow()

    private val _vodFilterResetToken = MutableStateFlow(0)
    val vodFilterResetToken: StateFlow<Int> = _vodFilterResetToken.asStateFlow()

    private val _seriesFilterResetToken = MutableStateFlow(0)
    val seriesFilterResetToken: StateFlow<Int> = _seriesFilterResetToken.asStateFlow()

    private val _heroTmdbCache = MutableStateFlow<Map<String, TmdbEnrichedDetails>>(emptyMap())
    val heroTmdbCache: StateFlow<Map<String, TmdbEnrichedDetails>> = _heroTmdbCache.asStateFlow()
    private var heroTmdbJob: Job? = null
    private var heroPrefetchJob: Job? = null

    private val sportArtworkClient = SportsMatchArtworkClient()
    private val _sportMatchArtwork = MutableStateFlow<Map<String, SportMatchArtwork>>(emptyMap())
    val sportMatchArtwork: StateFlow<Map<String, SportMatchArtwork>> = _sportMatchArtwork.asStateFlow()
    private val inFlightSportMatchKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val _manualSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = combine(_manualSyncing, app.isAutoSyncRunning) { manual, auto ->
        manual || auto
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateInstallState = MutableStateFlow<AppUpdateInstallState>(AppUpdateInstallState.Idle)
    val updateInstallState: StateFlow<AppUpdateInstallState> = _updateInstallState.asStateFlow()

    private var updateInstallJob: Job? = null

    private val _epgSelectedCategory = MutableStateFlow("Tutti")
    val epgSelectedCategory: StateFlow<String> = _epgSelectedCategory.asStateFlow()

    @Volatile
    private var hasUserMutatedUiPrefs = false

    // Online TMDB Search, Discover, Actors, Internet Archive, Personal Servers & Watchlist state
    private val _onlineMediaFilter = MutableStateFlow(OnlineMediaFilter.ALL)
    val onlineMediaFilter: StateFlow<OnlineMediaFilter> = _onlineMediaFilter.asStateFlow()

    private val _onlineDiscoverFilters = MutableStateFlow(OnlineDiscoverFilters())
    val onlineDiscoverFilters: StateFlow<OnlineDiscoverFilters> = _onlineDiscoverFilters.asStateFlow()

    private val _onlineMovieGenres = MutableStateFlow(TmdbGenreOption.DEFAULT_MOVIE_GENRES)
    val onlineMovieGenres: StateFlow<List<TmdbGenreOption>> = _onlineMovieGenres.asStateFlow()

    private val _onlineTvGenres = MutableStateFlow(TmdbGenreOption.DEFAULT_TV_GENRES)
    val onlineTvGenres: StateFlow<List<TmdbGenreOption>> = _onlineTvGenres.asStateFlow()

    private val _archiveCategoryFilter = MutableStateFlow(ArchiveCategoryFilter.ALL)
    val archiveCategoryFilter: StateFlow<ArchiveCategoryFilter> = _archiveCategoryFilter.asStateFlow()

    val personalServers: StateFlow<List<PersonalMediaServerConfig>> = prefs.personalMediaServersFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _onlineRefreshToken = MutableStateFlow(0)

    private val _onlineUiState = MutableStateFlow(OnlineDiscoverUiState())
    val onlineUiState: StateFlow<OnlineDiscoverUiState> = _onlineUiState.asStateFlow()

    val watchlistItems: StateFlow<List<TmdbOnlineItem>> = tmdbRepo.observeWatchlist()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchlistKeys: StateFlow<Set<String>> = tmdbRepo.observeWatchlistKeys()
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    init {
        // Defer TMDB cache hydration slightly past initial Home frame render so SQLite & UI thread
        // stay completely free during app open and Home dashboard display.
        viewModelScope.launch(Dispatchers.IO) {
            delay(850L)
            val prehydrated = runCatching { tmdbRepo.getRecentMediaDetailsMap(limit = 80) }
                .getOrDefault(emptyMap())
            if (prehydrated.isNotEmpty()) {
                val merged = LinkedHashMap<String, TmdbEnrichedDetails>(prehydrated.size + _heroTmdbCache.value.size)
                merged.putAll(prehydrated)
                merged.putAll(_heroTmdbCache.value)
                _heroTmdbCache.value = merged
            }
        }

        // Restore ALL persisted browsing preferences for the active ViewerProfile on startup AND
        // whenever the user switches to another ViewerProfile in "Chi sta guardando?".
        viewModelScope.launch {
            var lastLoadedViewerId: String? = null
            prefs.activeViewerProfileIdFlow
                .distinctUntilChanged()
                .collectLatest { viewerId ->
                    val isViewerSwitch = lastLoadedViewerId != null && lastLoadedViewerId != viewerId
                    lastLoadedViewerId = viewerId
                    if (isViewerSwitch) {
                        hasUserMutatedUiPrefs = false
                        _unlockedCategories.value = emptySet()
                    }
                    val uiPrefs = runCatching { prefs.uiPreferencesFlow.first() }.getOrNull() ?: return@collectLatest
                    if (!isViewerSwitch && hasUserMutatedUiPrefs) return@collectLatest

                    val restoredViewMode = runCatching { ChannelViewMode.valueOf(uiPrefs.channelViewModeName) }
                        .getOrDefault(ChannelViewMode.GRID)
                    val restoredOnlineFilter = runCatching { OnlineMediaFilter.valueOf(uiPrefs.onlineMediaFilterName) }
                        .getOrDefault(OnlineMediaFilter.ALL)
                    val restoredVodFilter = CatalogFilterState(
                        sortOrder = runCatching { MediaSortOrder.valueOf(uiPrefs.vodSortOrderName) }
                            .getOrDefault(MediaSortOrder.TITLE_ASC),
                        yearFilter = runCatching { MediaYearFilter.valueOf(uiPrefs.vodYearFilterName) }
                            .getOrDefault(MediaYearFilter.ALL),
                        ratingFilter = runCatching { MediaRatingFilter.valueOf(uiPrefs.vodRatingFilterName) }
                            .getOrDefault(MediaRatingFilter.ALL)
                    )
                    val restoredSeriesFilter = CatalogFilterState(
                        sortOrder = runCatching { MediaSortOrder.valueOf(uiPrefs.seriesSortOrderName) }
                            .getOrDefault(MediaSortOrder.TITLE_ASC),
                        yearFilter = runCatching { MediaYearFilter.valueOf(uiPrefs.seriesYearFilterName) }
                            .getOrDefault(MediaYearFilter.ALL),
                        ratingFilter = runCatching { MediaRatingFilter.valueOf(uiPrefs.seriesRatingFilterName) }
                            .getOrDefault(MediaRatingFilter.ALL)
                    )

                    _channelViewMode.value = restoredViewMode
                    _onlineMediaFilter.value = restoredOnlineFilter
                    _epgSelectedCategory.value = uiPrefs.epgCategory.ifBlank { "Tutti" }

                    perTabFilters[HomeTab.LIVE] = TabFilterSnapshot(
                        category = uiPrefs.liveCategory.ifBlank { "Tutti" },
                        favoritesOnly = uiPrefs.liveFavoritesOnly
                    )
                    perTabFilters[HomeTab.VOD] = TabFilterSnapshot(
                        category = uiPrefs.vodCategory.ifBlank { "Tutti" },
                        favoritesOnly = uiPrefs.vodFavoritesOnly,
                        catalogFilterState = restoredVodFilter
                    )
                    perTabFilters[HomeTab.SERIES] = TabFilterSnapshot(
                        category = uiPrefs.seriesCategory.ifBlank { "Tutti" },
                        favoritesOnly = uiPrefs.seriesFavoritesOnly,
                        catalogFilterState = restoredSeriesFilter
                    )

                    val activeTab = _tabBackStack.value.lastOrNull() ?: HomeTab.HOME
                    val activeSnapshot = perTabFilters[activeTab] ?: TabFilterSnapshot()
                    _selectedCategory.value = activeSnapshot.category
                    _favoritesOnly.value = activeSnapshot.favoritesOnly
                    _catalogFilterState.value = activeSnapshot.catalogFilterState
                    if (isViewerSwitch) {
                        resetAllPaginationAndAnchors()
                    }
                }
        }

        // Reactively load Online sources (TMDB Discover/Search/Actors, Internet Archive, Personal Media Servers)
        // ONLY when the Online tab is active.
        viewModelScope.launch {
            val baseParams = combine(
                currentTab,
                onlineMediaFilter,
                debouncedOnlineSearchQuery,
                onlineDiscoverFilters,
                archiveCategoryFilter
            ) { tab, filter, query, discoverFilters, archiveCat ->
                listOf(tab, filter, query, discoverFilters, archiveCat)
            }
            combine(
                baseParams,
                settings.map { it.tmdbApiKey }.distinctUntilChanged(),
                personalServers,
                _onlineRefreshToken
            ) { params, _, servers, _ ->
                Triple(params, servers, Unit)
            }.collectLatest { (params, servers, _) ->
                val tab = params[0] as HomeTab
                val filter = params[1] as OnlineMediaFilter
                val query = params[2] as String
                val discoverFilters = params[3] as OnlineDiscoverFilters
                val archiveCat = params[4] as ArchiveCategoryFilter
                if (tab != HomeTab.DISCOVER) return@collectLatest

                when (filter) {
                    OnlineMediaFilter.WATCHLIST -> {
                        val configured = tmdbRepo.isConfigured()
                        _onlineUiState.value = _onlineUiState.value.copy(
                            isLoading = false,
                            isConfigured = configured,
                            errorMessage = null,
                            activeQuery = query,
                            isSearchResult = query.isNotBlank()
                        )
                    }

                    OnlineMediaFilter.PUBLIC_DOMAIN -> {
                        _onlineUiState.value = _onlineUiState.value.copy(
                            isLoading = true,
                            isConfigured = true,
                            errorMessage = null,
                            activeQuery = query,
                            isSearchResult = query.isNotBlank()
                        )
                        archiveClient.searchCatalog(query = query, category = archiveCat).fold(
                            onSuccess = { items ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    publicDomainItems = items,
                                    errorMessage = null,
                                    activeQuery = query,
                                    isSearchResult = query.isNotBlank()
                                )
                            },
                            onFailure = { err ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    publicDomainItems = emptyList(),
                                    errorMessage = err.localizedMessage
                                        ?: "Impossibile caricare il catalogo Internet Archive.",
                                    activeQuery = query,
                                    isSearchResult = query.isNotBlank()
                                )
                            }
                        )
                    }

                    OnlineMediaFilter.PERSONAL_SERVERS -> {
                        val activeServers = servers.filter { it.enabled }
                        if (activeServers.isEmpty()) {
                            _onlineUiState.value = _onlineUiState.value.copy(
                                isLoading = false,
                                isConfigured = true,
                                personalMediaItems = emptyList(),
                                errorMessage = null,
                                activeQuery = query,
                                isSearchResult = query.isNotBlank()
                            )
                            return@collectLatest
                        }
                        _onlineUiState.value = _onlineUiState.value.copy(
                            isLoading = true,
                            isConfigured = true,
                            errorMessage = null,
                            activeQuery = query,
                            isSearchResult = query.isNotBlank()
                        )
                        personalServerClient.searchAcrossServers(activeServers, query).fold(
                            onSuccess = { items ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    personalMediaItems = items,
                                    errorMessage = null,
                                    activeQuery = query,
                                    isSearchResult = query.isNotBlank()
                                )
                            },
                            onFailure = { err ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    personalMediaItems = emptyList(),
                                    errorMessage = err.localizedMessage
                                        ?: "Impossibile contattare il server personale. Verifica URL e token.",
                                    activeQuery = query,
                                    isSearchResult = query.isNotBlank()
                                )
                            }
                        )
                    }

                    OnlineMediaFilter.ACTORS -> {
                        val configured = tmdbRepo.isConfigured()
                        if (!configured) {
                            _onlineUiState.value = OnlineDiscoverUiState(
                                isLoading = false,
                                isConfigured = false,
                                activeQuery = query,
                                isSearchResult = query.isNotBlank()
                            )
                            return@collectLatest
                        }
                        _onlineUiState.value = _onlineUiState.value.copy(
                            isLoading = true,
                            isConfigured = true,
                            errorMessage = null,
                            activeQuery = query,
                            isSearchResult = query.isNotBlank()
                        )
                        tmdbRepo.searchPeople(query).fold(
                            onSuccess = { people ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    people = people,
                                    errorMessage = null,
                                    activeQuery = query,
                                    isSearchResult = query.isNotBlank()
                                )
                            },
                            onFailure = { err ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    people = emptyList(),
                                    errorMessage = err.localizedMessage
                                        ?: "Impossibile cercare attori su TMDB.",
                                    activeQuery = query,
                                    isSearchResult = query.isNotBlank()
                                )
                            }
                        )
                    }

                    OnlineMediaFilter.ALL, OnlineMediaFilter.MOVIES, OnlineMediaFilter.SERIES -> {
                        val configured = tmdbRepo.isConfigured()
                        if (!configured) {
                            _onlineUiState.value = OnlineDiscoverUiState(
                                isLoading = false,
                                isConfigured = false,
                                items = emptyList(),
                                errorMessage = null,
                                isSearchResult = query.isNotBlank(),
                                activeQuery = query
                            )
                            return@collectLatest
                        }
                        // Lazily refresh localized TMDB genres once configured
                        viewModelScope.launch {
                            _onlineMovieGenres.value = tmdbRepo.fetchGenres(isMovie = true)
                            _onlineTvGenres.value = tmdbRepo.fetchGenres(isMovie = false)
                        }
                        _onlineUiState.value = _onlineUiState.value.copy(
                            isLoading = true,
                            isConfigured = true,
                            errorMessage = null,
                            isSearchResult = query.isNotBlank(),
                            activeQuery = query
                        )
                        val result = tmdbRepo.discoverOnline(query, filter, discoverFilters)
                        result.fold(
                            onSuccess = { list ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    items = list,
                                    errorMessage = null,
                                    isSearchResult = query.isNotBlank(),
                                    activeQuery = query
                                )
                            },
                            onFailure = { err ->
                                _onlineUiState.value = _onlineUiState.value.copy(
                                    isLoading = false,
                                    isConfigured = true,
                                    items = emptyList(),
                                    errorMessage = err.localizedMessage
                                        ?: "Impossibile contattare TMDB. Controlla la connessione o la chiave API.",
                                    isSearchResult = query.isNotBlank(),
                                    activeQuery = query
                                )
                            }
                        )
                    }
                }
            }
        }
        // Silently check for app updates well after cold start so HomeScreen renders immediately
        viewModelScope.launch {
            kotlinx.coroutines.delay(4500L)
            val currentSettings = runCatching { prefs.settingsFlow.first() }.getOrNull()
            val url = currentSettings?.updateCheckUrl.orEmpty().trim()
            if (url.isNotBlank()) {
                val acknowledgedKey = runCatching { prefs.getAcknowledgedUpdateKey() }.getOrDefault("")
                val res = app.appUpdateChecker.checkForUpdates(url)
                if (res is AppUpdateCheckState.UpdateAvailable &&
                    com.example.update.AppUpdateChecker.shouldPromptStartupUpdate(res.info, acknowledgedKey)
                ) {
                    _availableUpdate.value = res.info
                }
            }
        }
        // Reset pagination windows and scroll anchors whenever the active profile changes,
        // and immediately sync if the profile has never been synced yet.
        viewModelScope.launch {
            activeProfile.map { it?.id }.distinctUntilChanged().collect { profileId ->
                resetAllPaginationAndAnchors()
                val profile = activeProfile.value
                if (profile != null && profile.lastSyncedAt == 0L) {
                    app.applicationScope.launch {
                        val outcome = AutoSyncCoordinator.syncProfileNow(
                            app = app,
                            profile = profile,
                            retryOnTransientError = true
                        )
                        if (outcome.errorMessage != null) {
                            app.postAutoSyncNotice("Errore sync: ${outcome.errorMessage}")
                        }
                    }
                } else if (profileId != null && profileId > 0L) {
                    // Warm TMDB artwork & logos well after initial frame so cold start stays instant
                    viewModelScope.launch(Dispatchers.IO) {
                        delay(2200L)
                        val leadingMovies = runCatching {
                            playlistRepo.observeVodMoviesPaged(
                                profileId = profileId,
                                category = "Tutti",
                                favoritesOnly = false,
                                query = "",
                                sortOrder = MediaSortOrder.TITLE_ASC.name,
                                minYear = 0,
                                maxYear = 0,
                                minRating = 0.0,
                                limit = 4
                            ).first()
                        }.getOrDefault(emptyList())
                        if (leadingMovies.isNotEmpty()) {
                            prefetchTopHeroMovies(leadingMovies)
                        }
                        val leadingSeries = runCatching {
                            playlistRepo.observeSeriesPaged(
                                profileId = profileId,
                                category = "Tutti",
                                favoritesOnly = false,
                                query = "",
                                sortOrder = MediaSortOrder.TITLE_ASC.name,
                                minYear = 0,
                                maxYear = 0,
                                minRating = 0.0,
                                limit = 4
                            ).first()
                        }.getOrDefault(emptyList())
                        if (leadingSeries.isNotEmpty()) {
                            prefetchTopHeroSeries(leadingSeries)
                        }
                    }
                }
            }
        }
        // Surface background/startup sync notices cleanly in HomeScreen
        viewModelScope.launch {
            app.autoSyncNotice.collect { notice ->
                if (!notice.isNullOrBlank()) {
                    _statusMessage.value = notice
                    app.clearAutoSyncNotice()
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        cancelDirectUpdateInstall()
        _availableUpdate.value = null
    }

    fun startDirectUpdateInstall(info: AppUpdateInfo) {
        updateInstallJob?.cancel()
        updateInstallJob = viewModelScope.launch {
            AppUpdateInstaller.downloadAndInstall(
                context = app,
                apkUrl = info.updateUrl,
                onState = { _updateInstallState.value = it }
            )
            if (_updateInstallState.value is AppUpdateInstallState.Idle) {
                prefs.setAcknowledgedUpdateKey(info.versionKey())
                _availableUpdate.value = null
            }
        }
    }

    fun cancelDirectUpdateInstall() {
        updateInstallJob?.cancel()
        updateInstallJob = null
        AppUpdateInstaller.cleanupCachedApks(app)
        _updateInstallState.value = AppUpdateInstallState.Idle
    }

    fun acknowledgeAndDismissUpdate(info: AppUpdateInfo) {
        cancelDirectUpdateInstall()
        _availableUpdate.value = null
        viewModelScope.launch {
            prefs.setAcknowledgedUpdateKey(info.versionKey())
        }
    }

    /**
     * Bounded SQL-filtered channel slice for the EPG Guide tab (max 300 rows per category/query)
     * so entering Guida TV on 10k-50k channel playlists never triggers SQLite CursorWindow or OOM crashes.
     */
    val epgTabChannels: StateFlow<List<Channel>> = combine(
        activeProfile,
        _epgSelectedCategory,
        debouncedSearchQuery
    ) { profile, category, query ->
        Triple(profile?.id, category.ifBlank { "Tutti" }, query.trim())
    }.flatMapLatest { (profileId, category, query) ->
        if (profileId == null) {
            flowOf(emptyList())
        } else {
            playlistRepo.observeChannelsPaged(
                profileId = profileId,
                category = category,
                favoritesOnly = false,
                query = query,
                limit = 300
            )
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Bounded channel sample for the Home dashboard ("Cosa c'è in TV oggi" / "Sport in onda oggi")
     * without ever hydrating the entire channels table in RAM.
     */
    private val homeDashboardChannels: StateFlow<List<Channel>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) {
            flowOf(emptyList())
        } else {
            playlistRepo.observeChannelsPaged(
                profileId = profile.id,
                category = "Tutti",
                favoritesOnly = false,
                query = "",
                limit = 300
            )
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryItem>> = combine(activeProfile, activeViewerId) { profile, viewerId ->
        profile to viewerId
    }.flatMapLatest { (profile, viewerId) ->
        if (profile == null) flowOf(emptyList()) else playlistRepo.observeWatchHistory(profile.id, viewerId)
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    /**
     * Started movies (>= 1s played, not completed) in reverse chronological order for the
     * "Continua a guardare" carousel shelf at the top of the Movies catalog.
     */
    val recentMovies: StateFlow<List<WatchHistoryItem>> = watchHistory
        .map { history ->
            history
                .filter {
                    it.contentType == MediaContentType.VOD &&
                        it.positionMs >= 1_000L &&
                        !(it.durationMs > 0L && it.progressFraction >= 0.96f)
                }
                .take(20)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    /**
     * Started TV series episodes (>= 1s played, not completed, deduplicated to latest per series)
     * for the "Continua a guardare" carousel shelf at the top of the Series catalog.
     */
    val recentSeriesEpisodes: StateFlow<List<WatchHistoryItem>> = watchHistory
        .map { history ->
            val seenSeries = LinkedHashSet<String>()
            val result = ArrayList<WatchHistoryItem>()
            for (item in history) {
                if (item.contentType != MediaContentType.EPISODE) continue
                if (item.positionMs < 1_000L) continue
                if (item.durationMs > 0L && item.progressFraction >= 0.96f) continue
                val key = item.parentSeriesId.ifBlank { item.contentId }
                if (seenSeries.add(key)) {
                    result.add(item)
                    if (result.size >= 20) break
                }
            }
            result
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    val epgProgramsByChannel: StateFlow<Map<String, List<EpgProgram>>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyMap()) else epgRepo.observeUpcomingByChannel(profile.id)
    }.catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyMap())

    val nowNextEpg: StateFlow<Map<String, ChannelEpgNowNext>> = epgProgramsByChannel
        .map { map -> epgRepo.buildNowNextMap(map) }
        .flowOn(Dispatchers.Default)
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyMap())

    // SQL-backed distinct category lists (avoids loading entire tables to collect categories)
    val liveCategories: StateFlow<List<String>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(listOf("Tutti")) else playlistRepo.observeChannelCategories(profile.id)
    }.catch { emit(listOf("Tutti")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), listOf("Tutti"))

    val vodCategories: StateFlow<List<String>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(listOf("Tutti")) else playlistRepo.observeVodCategories(profile.id)
    }.catch { emit(listOf("Tutti")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), listOf("Tutti"))

    val seriesCategories: StateFlow<List<String>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(listOf("Tutti")) else playlistRepo.observeSeriesCategories(profile.id)
    }.catch { emit(listOf("Tutti")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), listOf("Tutti"))

    val liveCategoryCounts: StateFlow<List<CategoryCount>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else playlistRepo.observeChannelCategoryCounts(profile.id)
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val vodCategoryCounts: StateFlow<List<CategoryCount>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else playlistRepo.observeVodCategoryCounts(profile.id)
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val seriesCategoryCounts: StateFlow<List<CategoryCount>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else playlistRepo.observeSeriesCategoryCounts(profile.id)
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), emptyList())

    val totalProfileChannelsCount: StateFlow<Int> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(0) else playlistRepo.observeChannelsCount(profile.id, "Tutti", false, "")
    }.catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), 0)

    val totalProfileMoviesCount: StateFlow<Int> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(0) else playlistRepo.observeVodMoviesCount(profile.id, "Tutti", false, "")
    }.catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), 0)

    val totalProfileSeriesCount: StateFlow<Int> = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(0) else playlistRepo.observeSeriesCount(profile.id, "Tutti", false, "")
    }.catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(30_000), 0)

    private val viewerFavChannelIds: StateFlow<Set<String>> = combine(activeProfile, activeViewerId) { p, v -> p to v }
        .flatMapLatest { (profile, viewerId) ->
            if (profile == null || viewerId == ViewerProfile.DEFAULT_PROFILE_ID) flowOf(emptySet())
            else prefs.observeViewerFavoriteIds(viewerId, profile.id, com.example.data.local.preferences.AetherPreferences.FAVORITE_KIND_LIVE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val viewerFavVodIds: StateFlow<Set<String>> = combine(activeProfile, activeViewerId) { p, v -> p to v }
        .flatMapLatest { (profile, viewerId) ->
            if (profile == null || viewerId == ViewerProfile.DEFAULT_PROFILE_ID) flowOf(emptySet())
            else prefs.observeViewerFavoriteIds(viewerId, profile.id, com.example.data.local.preferences.AetherPreferences.FAVORITE_KIND_VOD)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val viewerFavSeriesIds: StateFlow<Set<String>> = combine(activeProfile, activeViewerId) { p, v -> p to v }
        .flatMapLatest { (profile, viewerId) ->
            if (profile == null || viewerId == ViewerProfile.DEFAULT_PROFILE_ID) flowOf(emptySet())
            else prefs.observeViewerFavoriteIds(viewerId, profile.id, com.example.data.local.preferences.AetherPreferences.FAVORITE_KIND_SERIES)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val favoriteChannels: StateFlow<List<Channel>> = combine(activeProfile, activeViewerId, viewerFavChannelIds) { profile, viewerId, customFavs ->
        Triple(profile, viewerId, customFavs)
    }.flatMapLatest { (profile, viewerId, customFavs) ->
        when {
            profile == null -> flowOf(emptyList())
            viewerId == ViewerProfile.DEFAULT_PROFILE_ID -> playlistRepo.observeFavoriteChannels(profile.id)
            customFavs.isEmpty() -> flowOf(emptyList())
            else -> playlistRepo.observeChannelsByStreamIds(profile.id, customFavs).map { list ->
                list.map { it.copy(isFavorite = true) }
            }
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteMovies: StateFlow<List<VodMovie>> = combine(activeProfile, activeViewerId, viewerFavVodIds) { profile, viewerId, customFavs ->
        Triple(profile, viewerId, customFavs)
    }.flatMapLatest { (profile, viewerId, customFavs) ->
        when {
            profile == null -> flowOf(emptyList())
            viewerId == ViewerProfile.DEFAULT_PROFILE_ID -> playlistRepo.observeFavoriteMovies(profile.id)
            customFavs.isEmpty() -> flowOf(emptyList())
            else -> playlistRepo.observeMoviesByStreamIds(profile.id, customFavs).map { list ->
                list.map { it.copy(isFavorite = true) }
            }
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteSeries: StateFlow<List<TvSeries>> = combine(activeProfile, activeViewerId, viewerFavSeriesIds) { profile, viewerId, customFavs ->
        Triple(profile, viewerId, customFavs)
    }.flatMapLatest { (profile, viewerId, customFavs) ->
        when {
            profile == null -> flowOf(emptyList())
            viewerId == ViewerProfile.DEFAULT_PROFILE_ID -> playlistRepo.observeFavoriteSeries(profile.id)
            customFavs.isEmpty() -> flowOf(emptyList())
            else -> playlistRepo.observeSeriesByStreamIds(profile.id, customFavs).map { list ->
                list.map { it.copy(isFavorite = true) }
            }
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Bounded candidate pools for the Home dashboard ("Suggerimenti e Consigli"),
    // kept strictly WhileSubscribed so zero extra SQLite queries run outside Home.
    private val homeCandidateMovies: StateFlow<List<VodMovie>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) {
            flowOf(emptyList())
        } else {
            combine(
                playlistRepo.observeVodMoviesPaged(
                    profileId = profile.id,
                    category = "Tutti",
                    favoritesOnly = false,
                    query = "",
                    sortOrder = MediaSortOrder.RATING_DESC.name,
                    minYear = 0,
                    maxYear = 9999,
                    minRating = 0.0,
                    limit = 24
                ),
                playlistRepo.observeVodMoviesPaged(
                    profileId = profile.id,
                    category = "Tutti",
                    favoritesOnly = false,
                    query = "",
                    sortOrder = MediaSortOrder.RECENTLY_ADDED.name,
                    minYear = 0,
                    maxYear = 9999,
                    minRating = 0.0,
                    limit = 24
                )
            ) { topRated, recent ->
                (topRated + recent).distinctBy { it.streamId }
            }
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val homeCandidateSeries: StateFlow<List<TvSeries>> = activeProfile.flatMapLatest { profile ->
        if (profile == null) {
            flowOf(emptyList())
        } else {
            combine(
                playlistRepo.observeSeriesPaged(
                    profileId = profile.id,
                    category = "Tutti",
                    favoritesOnly = false,
                    query = "",
                    sortOrder = MediaSortOrder.RATING_DESC.name,
                    minYear = 0,
                    maxYear = 9999,
                    minRating = 0.0,
                    limit = 20
                ),
                playlistRepo.observeSeriesPaged(
                    profileId = profile.id,
                    category = "Tutti",
                    favoritesOnly = false,
                    query = "",
                    sortOrder = MediaSortOrder.RECENTLY_ADDED.name,
                    minYear = 0,
                    maxYear = 9999,
                    minRating = 0.0,
                    limit = 20
                )
            ) { topRated, recent ->
                (topRated + recent).distinctBy { it.seriesId }
            }
        }
    }.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Aggregated state for the Home dashboard ("Cosa c'è in TV oggi", "Sport in onda oggi",
     * "I tuoi Preferiti", "Suggerimenti e Consigli"). Computed off the main thread on
     * [Dispatchers.Default] and only active while the Home tab is visible.
     */
    val homeDashboardState: StateFlow<HomeDashboardState> = combine(
        combine(
            homeDashboardChannels,
            epgProgramsByChannel,
            nowNextEpg
        ) { channels, epgMap, nowNext -> Triple(channels, epgMap, nowNext) },
        combine(
            favoriteChannels,
            favoriteMovies,
            favoriteSeries,
            watchHistory
        ) { favCh, favMov, favSer, history -> listOf(favCh, favMov, favSer, history) },
        combine(
            homeCandidateMovies,
            homeCandidateSeries,
            watchlistItems,
            heroTmdbCache.debounce(150L)
        ) { candMov, candSer, wl, tmdb -> listOf(candMov, candSer, wl, tmdb) },
        combine(
            totalProfileChannelsCount,
            totalProfileMoviesCount,
            totalProfileSeriesCount
        ) { chCount, movCount, serCount -> Triple(chCount, movCount, serCount) }
    ) { liveBundle, favBundle, recBundle, counts ->
        @Suppress("UNCHECKED_CAST")
        HomeDashboardAggregator.build(
            channels = liveBundle.first,
            epgProgramsByChannel = liveBundle.second,
            nowNextEpg = liveBundle.third,
            favoriteChannels = favBundle[0] as List<Channel>,
            favoriteMovies = favBundle[1] as List<VodMovie>,
            favoriteSeries = favBundle[2] as List<TvSeries>,
            watchHistory = favBundle[3] as List<WatchHistoryItem>,
            candidateMovies = recBundle[0] as List<VodMovie>,
            candidateSeries = recBundle[1] as List<TvSeries>,
            watchlistItems = recBundle[2] as List<TmdbOnlineItem>,
            heroTmdbCache = recBundle[3] as Map<String, TmdbEnrichedDetails>,
            totalChannelsCount = counts.first,
            totalMoviesCount = counts.second,
            totalSeriesCount = counts.third
        )
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .catch { emit(HomeDashboardState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeDashboardState())

    // Total counts for pagination indicators and load-more guards
    val totalChannelsCount: StateFlow<Int> = combine(
        activeProfile,
        selectedCategory,
        favoritesOnly,
        debouncedSearchQuery
    ) { profile, category, favOnly, query ->
        profile?.let { CountFilterParams(it.id, category, favOnly, query) }
    }.flatMapLatest { params ->
        if (params == null) {
            flowOf(0)
        } else {
            playlistRepo.observeChannelsCount(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = params.favoritesOnly,
                query = params.query
            )
        }
    }.catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), 0)

    val totalMoviesCount: StateFlow<Int> = combine(
        activeProfile,
        selectedCategory,
        favoritesOnly,
        debouncedSearchQuery,
        catalogFilterState
    ) { profile, category, favOnly, query, catalogFilter ->
        profile?.let { CatalogCountFilterParams(it.id, category, favOnly, query, catalogFilter) }
    }.flatMapLatest { params ->
        if (params == null) {
            flowOf(0)
        } else {
            playlistRepo.observeVodMoviesCount(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = params.favoritesOnly,
                query = params.query,
                minYear = params.filterState.yearFilter.minYear,
                maxYear = params.filterState.yearFilter.maxYear,
                minRating = params.filterState.ratingFilter.minRating
            )
        }
    }.catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), 0)

    val totalSeriesCount: StateFlow<Int> = combine(
        activeProfile,
        selectedCategory,
        favoritesOnly,
        debouncedSearchQuery,
        catalogFilterState
    ) { profile, category, favOnly, query, catalogFilter ->
        profile?.let { CatalogCountFilterParams(it.id, category, favOnly, query, catalogFilter) }
    }.flatMapLatest { params ->
        if (params == null) {
            flowOf(0)
        } else {
            playlistRepo.observeSeriesCount(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = params.favoritesOnly,
                query = params.query,
                minYear = params.filterState.yearFilter.minYear,
                maxYear = params.filterState.yearFilter.maxYear,
                minRating = params.filterState.ratingFilter.minRating
            )
        }
    }.catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), 0)

    // SQL-paginated Live Channels, VOD Movies, and Series (with per-viewer favorite overlay)
    val filteredChannels: StateFlow<List<Channel>> = combine(
        combine(activeProfile, selectedCategory, favoritesOnly, debouncedSearchQuery, _channelsLimit) { profile, category, favOnly, query, limit ->
            profile?.let { PagedFilterParams(it.id, category, favOnly, query, limit) }
        },
        activeViewerId,
        viewerFavChannelIds
    ) { params, viewerId, customFavs ->
        Triple(params, viewerId, customFavs)
    }.distinctUntilChanged().flatMapLatest { (params, viewerId, customFavs) ->
        if (params == null) {
            flowOf(emptyList())
        } else if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) {
            playlistRepo.observeChannelsPaged(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = params.favoritesOnly,
                query = params.query,
                limit = params.limit
            )
        } else if (params.favoritesOnly) {
            playlistRepo.observeChannelsByStreamIds(params.profileId, customFavs).map { list ->
                val q = params.query.trim()
                list.asSequence()
                    .filter { params.category == "Tutti" || it.categoryName == params.category }
                    .filter { q.isBlank() || it.name.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true) }
                    .map { it.copy(isFavorite = true) }
                    .take(params.limit)
                    .toList()
            }
        } else {
            playlistRepo.observeChannelsPaged(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = false,
                query = params.query,
                limit = params.limit
            ).map { list ->
                list.map { ch -> ch.copy(isFavorite = ch.streamId in customFavs) }
            }
        }
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    val filteredMovies: StateFlow<List<VodMovie>> = combine(
        combine(
            combine(activeProfile, selectedCategory, favoritesOnly, debouncedSearchQuery) { profile, category, favOnly, query ->
                profile?.let { CountFilterParams(it.id, category, favOnly, query) }
            },
            catalogFilterState,
            _moviesLimit
        ) { base, catalogFilter, limit ->
            base?.let {
                CatalogPagedFilterParams(
                    profileId = it.profileId,
                    category = it.category,
                    favoritesOnly = it.favoritesOnly,
                    query = it.query,
                    filterState = catalogFilter,
                    limit = limit
                )
            }
        },
        activeViewerId,
        viewerFavVodIds
    ) { params, viewerId, customFavs ->
        Triple(params, viewerId, customFavs)
    }.distinctUntilChanged().flatMapLatest { (params, viewerId, customFavs) ->
        if (params == null) {
            flowOf(emptyList())
        } else if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) {
            playlistRepo.observeVodMoviesPaged(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = params.favoritesOnly,
                query = params.query,
                sortOrder = params.filterState.sortOrder.name,
                minYear = params.filterState.yearFilter.minYear,
                maxYear = params.filterState.yearFilter.maxYear,
                minRating = params.filterState.ratingFilter.minRating,
                limit = params.limit
            )
        } else if (params.favoritesOnly) {
            playlistRepo.observeMoviesByStreamIds(params.profileId, customFavs).map { list ->
                val q = params.query.trim()
                val minYear = params.filterState.yearFilter.minYear
                val maxYear = params.filterState.yearFilter.maxYear
                val minRating = params.filterState.ratingFilter.minRating
                list.asSequence()
                    .filter { params.category == "Tutti" || it.categoryName == params.category }
                    .filter { q.isBlank() || it.title.contains(q, ignoreCase = true) || it.genre.contains(q, ignoreCase = true) }
                    .filter { m ->
                        val yr = m.releaseYear.trim().take(4).toIntOrNull() ?: 0
                        (minYear == 0 || yr >= minYear) && (maxYear == 9999 || (yr in 1..maxYear))
                    }
                    .filter { minRating <= 0.0 || it.rating >= minRating }
                    .map { it.copy(isFavorite = true) }
                    .take(params.limit)
                    .toList()
            }
        } else {
            playlistRepo.observeVodMoviesPaged(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = false,
                query = params.query,
                sortOrder = params.filterState.sortOrder.name,
                minYear = params.filterState.yearFilter.minYear,
                maxYear = params.filterState.yearFilter.maxYear,
                minRating = params.filterState.ratingFilter.minRating,
                limit = params.limit
            ).map { list ->
                list.map { m -> m.copy(isFavorite = m.streamId in customFavs) }
            }
        }
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    val filteredSeries: StateFlow<List<TvSeries>> = combine(
        combine(
            combine(activeProfile, selectedCategory, favoritesOnly, debouncedSearchQuery) { profile, category, favOnly, query ->
                profile?.let { CountFilterParams(it.id, category, favOnly, query) }
            },
            catalogFilterState,
            _seriesLimit
        ) { base, catalogFilter, limit ->
            base?.let {
                CatalogPagedFilterParams(
                    profileId = it.profileId,
                    category = it.category,
                    favoritesOnly = it.favoritesOnly,
                    query = it.query,
                    filterState = catalogFilter,
                    limit = limit
                )
            }
        },
        activeViewerId,
        viewerFavSeriesIds
    ) { params, viewerId, customFavs ->
        Triple(params, viewerId, customFavs)
    }.distinctUntilChanged().flatMapLatest { (params, viewerId, customFavs) ->
        if (params == null) {
            flowOf(emptyList())
        } else if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) {
            playlistRepo.observeSeriesPaged(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = params.favoritesOnly,
                query = params.query,
                sortOrder = params.filterState.sortOrder.name,
                minYear = params.filterState.yearFilter.minYear,
                maxYear = params.filterState.yearFilter.maxYear,
                minRating = params.filterState.ratingFilter.minRating,
                limit = params.limit
            )
        } else if (params.favoritesOnly) {
            playlistRepo.observeSeriesByStreamIds(params.profileId, customFavs).map { list ->
                val q = params.query.trim()
                val minYear = params.filterState.yearFilter.minYear
                val maxYear = params.filterState.yearFilter.maxYear
                val minRating = params.filterState.ratingFilter.minRating
                list.asSequence()
                    .filter { params.category == "Tutti" || it.categoryName == params.category }
                    .filter { q.isBlank() || it.title.contains(q, ignoreCase = true) || it.genre.contains(q, ignoreCase = true) }
                    .filter { s ->
                        val yr = s.releaseYear.trim().take(4).toIntOrNull() ?: 0
                        (minYear == 0 || yr >= minYear) && (maxYear == 9999 || (yr in 1..maxYear))
                    }
                    .filter { minRating <= 0.0 || it.rating >= minRating }
                    .map { it.copy(isFavorite = true) }
                    .take(params.limit)
                    .toList()
            }
        } else {
            playlistRepo.observeSeriesPaged(
                profileId = params.profileId,
                category = params.category,
                favoritesOnly = false,
                query = params.query,
                sortOrder = params.filterState.sortOrder.name,
                minYear = params.filterState.yearFilter.minYear,
                maxYear = params.filterState.yearFilter.maxYear,
                minRating = params.filterState.ratingFilter.minRating,
                limit = params.limit
            ).map { list ->
                list.map { s -> s.copy(isFavorite = s.seriesId in customFavs) }
            }
        }
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(60_000), emptyList())

    private fun resetAllPaginationAndAnchors() {
        _channelsLimit.value = INITIAL_PAGE_SIZE
        _moviesLimit.value = INITIAL_PAGE_SIZE
        _seriesLimit.value = INITIAL_PAGE_SIZE
        _vodScrollAnchor.value = TabScrollAnchor()
        _seriesScrollAnchor.value = TabScrollAnchor()
        _vodFilterResetToken.value += 1
        _seriesFilterResetToken.value += 1
        heroTmdbJob?.cancel()
        heroPrefetchJob?.cancel()
    }

    private fun resetActiveTabPaginationAndAnchor() {
        when (currentTab.value) {
            HomeTab.LIVE, HomeTab.EPG -> {
                _channelsLimit.value = INITIAL_PAGE_SIZE
            }
            HomeTab.VOD -> {
                _moviesLimit.value = INITIAL_PAGE_SIZE
                _vodScrollAnchor.value = TabScrollAnchor()
                _vodFilterResetToken.value += 1
            }
            HomeTab.SERIES -> {
                _seriesLimit.value = INITIAL_PAGE_SIZE
                _seriesScrollAnchor.value = TabScrollAnchor()
                _seriesFilterResetToken.value += 1
            }
            HomeTab.HOME, HomeTab.DISCOVER, HomeTab.FAVORITES, HomeTab.RECENTS -> Unit
        }
    }

    fun saveVodScrollAnchor(index: Int, offset: Int, focusedStreamId: String?) {
        _vodScrollAnchor.value = TabScrollAnchor(
            firstVisibleIndex = index.coerceAtLeast(0),
            firstVisibleOffset = offset.coerceAtLeast(0),
            lastFocusedItemId = focusedStreamId ?: _vodScrollAnchor.value.lastFocusedItemId
        )
    }

    fun saveSeriesScrollAnchor(index: Int, offset: Int, focusedSeriesId: String?) {
        _seriesScrollAnchor.value = TabScrollAnchor(
            firstVisibleIndex = index.coerceAtLeast(0),
            firstVisibleOffset = offset.coerceAtLeast(0),
            lastFocusedItemId = focusedSeriesId ?: _seriesScrollAnchor.value.lastFocusedItemId
        )
    }

    fun loadMoreChannels() {
        val total = totalChannelsCount.value.coerceAtMost(MAX_IN_MEMORY_PAGE_SIZE)
        val current = _channelsLimit.value
        if (current < total) {
            _channelsLimit.value = (current + PAGE_INCREMENT).coerceAtMost(total)
        }
    }

    fun loadMoreMovies() {
        val total = totalMoviesCount.value.coerceAtMost(MAX_IN_MEMORY_PAGE_SIZE)
        val current = _moviesLimit.value
        if (current < total) {
            _moviesLimit.value = (current + PAGE_INCREMENT).coerceAtMost(total)
        }
    }

    fun loadMoreSeries() {
        val total = totalSeriesCount.value.coerceAtMost(MAX_IN_MEMORY_PAGE_SIZE)
        val current = _seriesLimit.value
        if (current < total) {
            _seriesLimit.value = (current + PAGE_INCREMENT).coerceAtMost(total)
        }
    }

    fun setSearchQuery(query: String) {
        if (_searchQuery.value != query) {
            _searchQuery.value = query
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun submitSearchQuery(query: String) {
        val trimmed = query.trim()
        setSearchQuery(trimmed)
        if (trimmed.isNotEmpty()) {
            if (currentTab.value.supportsCategoryBrowser) {
                _isCategoryBrowserOpen.value = false
            }
            viewModelScope.launch {
                prefs.addSearchHistory(trimmed)
            }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch {
            prefs.removeSearchHistoryItem(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            prefs.clearSearchHistory()
        }
    }

    private fun persistCurrentTabFilters() {
        hasUserMutatedUiPrefs = true
        val tab = _tabBackStack.value.lastOrNull() ?: HomeTab.LIVE
        val category = _selectedCategory.value
        val favOnly = _favoritesOnly.value
        val catalogFilter = _catalogFilterState.value
        perTabFilters[tab] = TabFilterSnapshot(
            category = category,
            favoritesOnly = favOnly,
            searchQuery = _searchQuery.value,
            catalogFilterState = catalogFilter
        )
        when (tab) {
            HomeTab.LIVE -> app.applicationScope.launch {
                runCatching { prefs.setLiveFilters(category, favOnly) }
            }
            HomeTab.VOD -> app.applicationScope.launch {
                runCatching {
                    prefs.setVodFilters(
                        category = category,
                        favoritesOnly = favOnly,
                        sortOrderName = catalogFilter.sortOrder.name,
                        yearFilterName = catalogFilter.yearFilter.name,
                        ratingFilterName = catalogFilter.ratingFilter.name
                    )
                }
            }
            HomeTab.SERIES -> app.applicationScope.launch {
                runCatching {
                    prefs.setSeriesFilters(
                        category = category,
                        favoritesOnly = favOnly,
                        sortOrderName = catalogFilter.sortOrder.name,
                        yearFilterName = catalogFilter.yearFilter.name,
                        ratingFilterName = catalogFilter.ratingFilter.name
                    )
                }
            }
            HomeTab.HOME, HomeTab.DISCOVER, HomeTab.EPG, HomeTab.FAVORITES, HomeTab.RECENTS -> Unit
        }
    }

    fun selectCategory(category: String) {
        if (_selectedCategory.value != category) {
            _selectedCategory.value = category
            persistCurrentTabFilters()
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun openCategory(category: String) {
        val activeTab = _tabBackStack.value.lastOrNull() ?: HomeTab.LIVE
        _favoritesOnly.value = false
        if (_selectedCategory.value != category) {
            _selectedCategory.value = category
            resetActiveTabPaginationAndAnchor()
        }
        if (activeTab.supportsCategoryBrowser) {
            _openedFromCategoryPickerTabs.value = _openedFromCategoryPickerTabs.value + activeTab
        }
        persistCurrentTabFilters()
        _isCategoryBrowserOpen.value = false
    }

    fun openCategoryPicker() {
        if (currentTab.value.supportsCategoryBrowser) {
            _isCategoryBrowserOpen.value = true
        }
    }

    fun openSearchFromCategoryPicker() {
        if (currentTab.value.supportsCategoryBrowser) {
            _favoritesOnly.value = false
            if (_selectedCategory.value != "Tutti") {
                _selectedCategory.value = "Tutti"
                resetActiveTabPaginationAndAnchor()
            }
            _isCategoryBrowserOpen.value = false
        }
    }

    fun openLiveCategoryFromHome(category: String) {
        val targetCategory = category.ifBlank { "Tutti" }
        selectTab(HomeTab.LIVE)
        _favoritesOnly.value = false
        _searchQuery.value = ""
        _selectedCategory.value = targetCategory
        _isCategoryBrowserOpen.value = false
        persistCurrentTabFilters()
        resetActiveTabPaginationAndAnchor()
    }

    fun closeOpenedCategory() {
        if (_searchQuery.value.isNotBlank()) {
            _searchQuery.value = ""
        }
        // Keep _selectedCategory intact so HomeCategoryPickerPanel restores focus to the exact category left!
        val activeTab = currentTab.value
        _isCategoryBrowserOpen.value = activeTab.supportsCategoryBrowser
    }

    fun closeCategoryPickerOverlay() {
        val activeTab = currentTab.value
        _openedFromCategoryPickerTabs.value = _openedFromCategoryPickerTabs.value - activeTab
        _isCategoryBrowserOpen.value = false
    }

    fun selectTab(tab: HomeTab) {
        val stack = _tabBackStack.value
        val active = stack.lastOrNull() ?: HomeTab.HOME
        if (active == tab) {
            if (tab == HomeTab.LIVE && !_isCategoryBrowserOpen.value) {
                _isCategoryBrowserOpen.value = true
            } else if ((tab == HomeTab.VOD || tab == HomeTab.SERIES) && _isCategoryBrowserOpen.value) {
                _isCategoryBrowserOpen.value = false
            }
            return
        }

        // Save current tab's filter state before leaving it
        perTabFilters[active] = TabFilterSnapshot(
            category = _selectedCategory.value,
            favoritesOnly = _favoritesOnly.value,
            searchQuery = _searchQuery.value,
            catalogFilterState = _catalogFilterState.value
        )

        // Push the new tab onto the history stack (capped to prevent unbounded growth)
        val updatedStack = (stack + tab).takeLast(20)
        _tabBackStack.value = updatedStack

        // Restore destination tab's previous filter state (or defaults) while preserving its scroll & loaded pages
        val restored = perTabFilters[tab] ?: TabFilterSnapshot()
        _selectedCategory.value = restored.category
        _favoritesOnly.value = restored.favoritesOnly
        _searchQuery.value = restored.searchQuery
        _catalogFilterState.value = restored.catalogFilterState
        _isCategoryBrowserOpen.value = (tab == HomeTab.LIVE)
    }

    fun navigateBackTab(): Boolean {
        val stack = _tabBackStack.value
        if (stack.size <= 1) return false

        val leaving = stack.lastOrNull() ?: return false
        perTabFilters[leaving] = TabFilterSnapshot(
            category = _selectedCategory.value,
            favoritesOnly = _favoritesOnly.value,
            searchQuery = _searchQuery.value,
            catalogFilterState = _catalogFilterState.value
        )

        val poppedStack = stack.dropLast(1)
        val previousTab = poppedStack.lastOrNull() ?: return false
        _tabBackStack.value = poppedStack

        val restored = perTabFilters[previousTab] ?: TabFilterSnapshot()
        _selectedCategory.value = restored.category
        _favoritesOnly.value = restored.favoritesOnly
        _searchQuery.value = restored.searchQuery
        _catalogFilterState.value = restored.catalogFilterState
        _isCategoryBrowserOpen.value = (previousTab == HomeTab.LIVE)
        return true
    }

    fun resetFiltersForTab() {
        _selectedCategory.value = "Tutti"
        _searchQuery.value = ""
        _catalogFilterState.value = CatalogFilterState()
        persistCurrentTabFilters()
        resetActiveTabPaginationAndAnchor()
    }

    fun setCatalogSortOrder(order: MediaSortOrder) {
        if (_catalogFilterState.value.sortOrder != order) {
            _catalogFilterState.value = _catalogFilterState.value.copy(sortOrder = order)
            persistCurrentTabFilters()
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun setCatalogYearFilter(yearFilter: MediaYearFilter) {
        if (_catalogFilterState.value.yearFilter != yearFilter) {
            _catalogFilterState.value = _catalogFilterState.value.copy(yearFilter = yearFilter)
            persistCurrentTabFilters()
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun setCatalogRatingFilter(ratingFilter: MediaRatingFilter) {
        if (_catalogFilterState.value.ratingFilter != ratingFilter) {
            _catalogFilterState.value = _catalogFilterState.value.copy(ratingFilter = ratingFilter)
            persistCurrentTabFilters()
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun resetCatalogFilters() {
        if (_catalogFilterState.value.hasActiveFilters) {
            _catalogFilterState.value = CatalogFilterState()
            persistCurrentTabFilters()
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun toggleFavoritesOnly() {
        setFavoritesOnly(!_favoritesOnly.value)
    }

    fun setFavoritesOnly(enabled: Boolean) {
        if (_favoritesOnly.value != enabled) {
            _favoritesOnly.value = enabled
            persistCurrentTabFilters()
            resetActiveTabPaginationAndAnchor()
        }
    }

    fun setChannelViewMode(mode: ChannelViewMode) {
        hasUserMutatedUiPrefs = true
        _channelViewMode.value = mode
        app.applicationScope.launch {
            runCatching { prefs.setChannelViewModeName(mode.name) }
        }
    }

    fun cycleChannelViewMode() {
        setChannelViewMode(_channelViewMode.value.next())
    }

    fun selectEpgCategory(category: String) {
        val clean = category.ifBlank { "Tutti" }
        if (_epgSelectedCategory.value != clean) {
            hasUserMutatedUiPrefs = true
            _epgSelectedCategory.value = clean
            app.applicationScope.launch {
                runCatching { prefs.setEpgCategory(clean) }
            }
        }
    }

    fun toggleChannelFavorite(channel: Channel) {
        viewModelScope.launch {
            val viewerId = activeViewerId.value
            if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) {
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

    fun toggleVodFavorite(movie: VodMovie) {
        viewModelScope.launch {
            val viewerId = activeViewerId.value
            if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) {
                playlistRepo.toggleVodFavorite(movie)
            } else {
                prefs.toggleViewerFavoriteId(
                    viewerId = viewerId,
                    profileId = movie.profileId,
                    kind = com.example.data.local.preferences.AetherPreferences.FAVORITE_KIND_VOD,
                    itemId = movie.streamId
                )
            }
        }
    }

    fun toggleSeriesFavorite(series: TvSeries) {
        viewModelScope.launch {
            val viewerId = activeViewerId.value
            if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) {
                playlistRepo.toggleSeriesFavorite(series)
            } else {
                prefs.toggleViewerFavoriteId(
                    viewerId = viewerId,
                    profileId = series.profileId,
                    kind = com.example.data.local.preferences.AetherPreferences.FAVORITE_KIND_SERIES,
                    itemId = series.seriesId
                )
            }
        }
    }

    fun isCategoryLocked(category: String): Boolean {
        val currentSettings = settings.value
        return currentSettings.hasParentalPin &&
            category in currentSettings.lockedCategories &&
            category !in _unlockedCategories.value
    }

    suspend fun verifyAndUnlockCategory(category: String, pin: String): Boolean {
        val ok = prefs.verifyParentalPin(pin)
        if (ok) {
            _unlockedCategories.value = _unlockedCategories.value + category
        }
        return ok
    }

    suspend fun verifyPin(pin: String): Boolean = prefs.verifyParentalPin(pin)

    fun syncCurrentProfile() {
        viewModelScope.launch {
            _manualSyncing.value = true
            val outcome = AutoSyncCoordinator.syncActiveProfileAndEpg(
                app = app,
                retryOnTransientError = true
            )
            _statusMessage.value = when {
                outcome.alreadyRunning -> "Sincronizzazione già in corso…"
                outcome.errorMessage != null -> "Errore sync: ${outcome.errorMessage}"
                outcome.synced -> "Sincronizzati ${outcome.channelsCount} canali, ${outcome.vodCount} film, ${outcome.seriesCount} serie"
                else -> null
            }
            _manualSyncing.value = false
        }
    }

    fun syncEpgManual() {
        val profile = activeProfile.value ?: return
        val epgUrl = if (profile.epgUrl.isNotBlank()) {
            profile.epgUrl
        } else if (profile.serverUrl.isNotBlank() && profile.username.isNotBlank()) {
            app.xtreamClient.buildXmltvEpgUrl(profile)
        } else {
            ""
        }
        if (epgUrl.isBlank()) {
            _statusMessage.value = "Nessun URL EPG configurato per questo profilo"
            return
        }
        viewModelScope.launch {
            _manualSyncing.value = true
            val ua = profile.customUserAgent.ifBlank { settings.value.defaultUserAgent }
            epgRepo.syncEpg(profile.id, epgUrl, ua).fold(
                onSuccess = { count ->
                    prefs.setLastAutoSyncAtMs(System.currentTimeMillis())
                    _statusMessage.value = "Guida TV aggiornata ($count programmi)"
                },
                onFailure = { err ->
                    _statusMessage.value = "Errore EPG: ${err.localizedMessage ?: "fallito"}"
                }
            )
            _manualSyncing.value = false
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun observeMovieDetail(streamId: String) = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(null) else playlistRepo.observeVodMovie(profile.id, streamId)
    }

    fun loadMovieDetailsIfNeeded(streamId: String) {
        viewModelScope.launch {
            val profile = activeProfile.first() ?: return@launch
            val movie = playlistRepo.getVodMovie(profile.id, streamId) ?: return@launch
            playlistRepo.loadVodDetails(profile, movie, settings.value.defaultUserAgent)
        }
    }

    fun observeSeriesDetail(seriesId: String) = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(null) else playlistRepo.observeSeries(profile.id, seriesId)
    }

    fun observeEpisodes(seriesId: String) = activeProfile.flatMapLatest { profile ->
        if (profile == null) flowOf(emptyList()) else playlistRepo.observeEpisodes(profile.id, seriesId)
    }

    fun loadSeriesDetails(seriesId: String) {
        viewModelScope.launch {
            val profile = activeProfile.first() ?: return@launch
            val series = playlistRepo.getSeriesById(profile.id, seriesId) ?: return@launch
            playlistRepo.loadSeriesDetails(profile, series, settings.value.defaultUserAgent)
        }
    }

    fun toggleEpisodeWatched(episode: SeriesEpisode) {
        viewModelScope.launch {
            playlistRepo.toggleEpisodeWatched(episode.profileId, episode.episodeId, !episode.isWatched)
        }
    }

    fun observeVodProgress(streamId: String) = combine(activeProfile, activeViewerId) { p, v -> p to v }
        .flatMapLatest { (profile, viewerId) ->
            if (profile == null) flowOf(null) else playlistRepo.observeVodProgress(profile.id, streamId, viewerId)
        }

    fun observeLatestSeriesHistory(seriesId: String) = combine(activeProfile, activeViewerId) { p, v -> p to v }
        .flatMapLatest { (profile, viewerId) ->
            if (profile == null) flowOf(null) else playlistRepo.observeLatestSeriesHistory(profile.id, seriesId, viewerId)
        }

    fun resetVodProgress(streamId: String) {
        viewModelScope.launch {
            val profileId = activeProfile.value?.id ?: return@launch
            playlistRepo.resetVodProgress(profileId, streamId, activeViewerId.value)
            _statusMessage.value = "Progresso del film azzerato"
        }
    }

    fun resetSeriesProgress(seriesId: String) {
        viewModelScope.launch {
            val profileId = activeProfile.value?.id ?: return@launch
            playlistRepo.resetSeriesProgress(profileId, seriesId, activeViewerId.value)
            _statusMessage.value = "Progresso della serie azzerato"
        }
    }

    fun removeWatchHistoryItem(item: WatchHistoryItem) {
        viewModelScope.launch {
            playlistRepo.deleteWatchHistoryItem(item.id)
        }
    }

    suspend fun loadTmdbForMovie(movie: VodMovie): TmdbEnrichedDetails? {
        return tmdbRepo.enrichMovie(movie)
    }

    suspend fun loadTmdbForSeries(series: TvSeries): TmdbEnrichedDetails? {
        return tmdbRepo.enrichSeries(series)
    }

    fun requestHeroMovieTmdb(movie: VodMovie) {
        val key = "movie:${movie.profileId}:${movie.streamId}"
        if (_heroTmdbCache.value.containsKey(key)) return
        heroTmdbJob?.cancel()
        heroTmdbJob = viewModelScope.launch(Dispatchers.IO) {
            val details = runCatching { tmdbRepo.enrichMovie(movie) }.getOrNull() ?: return@launch
            putHeroTmdbCache(key, details)
        }
    }

    fun requestHeroSeriesTmdb(series: TvSeries) {
        val key = "tv:${series.profileId}:${series.seriesId}"
        if (_heroTmdbCache.value.containsKey(key)) return
        heroTmdbJob?.cancel()
        heroTmdbJob = viewModelScope.launch(Dispatchers.IO) {
            val details = runCatching { tmdbRepo.enrichSeries(series) }.getOrNull() ?: return@launch
            putHeroTmdbCache(key, details)
        }
    }

    private var liveProgramPrefetchJob: Job? = null

    fun requestHeroLiveProgramTmdb(programTitle: String) {
        val clean = programTitle.trim()
        if (clean.length < 3) return
        val key = "live_prog:${clean.lowercase()}"
        if (_heroTmdbCache.value.containsKey(key)) return
        viewModelScope.launch(Dispatchers.IO) {
            val details = runCatching { tmdbRepo.enrichProgramTitle(clean) }.getOrNull() ?: return@launch
            putHeroTmdbCache(key, details)
        }
    }

    fun prefetchHeroLivePrograms(programTitles: List<String>) {
        val candidates = programTitles
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinctBy { it.lowercase() }
            .take(8)
            .filterNot { _heroTmdbCache.value.containsKey("live_prog:${it.lowercase()}") }
        if (candidates.isEmpty()) return
        liveProgramPrefetchJob?.cancel()
        liveProgramPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val batch = LinkedHashMap<String, TmdbEnrichedDetails>(candidates.size)
            for (title in candidates) {
                val key = "live_prog:${title.lowercase()}"
                if (_heroTmdbCache.value.containsKey(key)) continue
                val details = runCatching { tmdbRepo.enrichProgramTitle(title) }.getOrNull()
                if (details != null) {
                    batch[key] = details
                }
            }
            if (batch.isNotEmpty()) {
                putHeroTmdbCacheBatch(batch)
            }
        }
    }

    /**
     * Proactively resolves official team crests, club colors, and competition logos across all
     * API-Sports multi-sport APIs (Football, Basketball, Volleyball, Rugby, Hockey, NFL, Baseball,
     * Handball) + ESPN Official CDN for live and scheduled sports matches on the Home Sports shelf
     * without ever cancelling in-flight fetches on EPG/UI recompositions.
     */
    fun prefetchSportMatches(matches: List<Pair<String, ParsedSportMatch>>) {
        val currentArtwork = _sportMatchArtwork.value
        val pending = matches
            .distinctBy { it.first }
            .filterNot { (key, _) ->
                if (inFlightSportMatchKeys.contains(key)) return@filterNot true
                val existing = currentArtwork[key]
                existing != null &&
                    existing.homeBadgeUrl.isNotBlank() &&
                    existing.awayBadgeUrl.isNotBlank() &&
                    (existing.competitionBadgeUrl.isNotBlank() || existing.competitionDarkBadgeUrl.isNotBlank())
            }
            .take(80)
        if (pending.isEmpty()) return

        pending.forEach { (key, _) -> inFlightSportMatchKeys.add(key) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                pending.chunked(6).forEach { batch ->
                    val resolvedBatch = coroutineScope {
                        batch.map { (matchKey, parsedMatch) ->
                            async(Dispatchers.IO) {
                                try {
                                    runCatching {
                                        sportArtworkClient.resolveMatchArtwork(matchKey, parsedMatch)
                                    }.getOrNull()
                                } finally {
                                    inFlightSportMatchKeys.remove(matchKey)
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                    if (resolvedBatch.isNotEmpty()) {
                        synchronized(this@HomeViewModel) {
                            val updated = LinkedHashMap(_sportMatchArtwork.value)
                            resolvedBatch.forEach { art ->
                                val prev = updated[art.matchKey]
                                updated[art.matchKey] = if (prev == null) {
                                    art
                                } else {
                                    art.copy(
                                        homeBadgeUrl = art.homeBadgeUrl.ifBlank { prev.homeBadgeUrl },
                                        awayBadgeUrl = art.awayBadgeUrl.ifBlank { prev.awayBadgeUrl },
                                        competitionBadgeUrl = art.competitionBadgeUrl.ifBlank { prev.competitionBadgeUrl },
                                        competitionDarkBadgeUrl = art.competitionDarkBadgeUrl.ifBlank { prev.competitionDarkBadgeUrl }
                                    )
                                }
                            }
                            while (updated.size > 240) {
                                val eldest = updated.keys.firstOrNull() ?: break
                                updated.remove(eldest)
                            }
                            _sportMatchArtwork.value = updated
                        }
                    }
                }
            } finally {
                pending.forEach { (key, _) -> inFlightSportMatchKeys.remove(key) }
            }
        }
    }

    /**
     * Proactively enriches up to 6 leading Movies with TMDB logos & backdrops on Dispatchers.IO
     * so entering Movies or switching categories shows crisp artwork immediately.
     */
    fun prefetchTopHeroMovies(movies: List<VodMovie>) {
        val candidates = movies
            .take(6)
            .filterNot { _heroTmdbCache.value.containsKey("movie:${it.profileId}:${it.streamId}") }
        if (candidates.isEmpty()) return
        heroPrefetchJob?.cancel()
        heroPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val batch = LinkedHashMap<String, TmdbEnrichedDetails>(candidates.size)
            for (movie in candidates) {
                val key = "movie:${movie.profileId}:${movie.streamId}"
                if (_heroTmdbCache.value.containsKey(key)) continue
                val details = runCatching { tmdbRepo.enrichMovie(movie) }.getOrNull()
                if (details != null) {
                    batch[key] = details
                }
            }
            if (batch.isNotEmpty()) {
                putHeroTmdbCacheBatch(batch)
            }
        }
    }

    /**
     * Proactively enriches up to 6 leading TV Series with TMDB logos & backdrops on Dispatchers.IO
     * so entering Series or switching categories shows crisp artwork immediately.
     */
    fun prefetchTopHeroSeries(seriesList: List<TvSeries>) {
        val candidates = seriesList
            .take(6)
            .filterNot { _heroTmdbCache.value.containsKey("tv:${it.profileId}:${it.seriesId}") }
        if (candidates.isEmpty()) return
        heroPrefetchJob?.cancel()
        heroPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val batch = LinkedHashMap<String, TmdbEnrichedDetails>(candidates.size)
            for (series in candidates) {
                val key = "tv:${series.profileId}:${series.seriesId}"
                if (_heroTmdbCache.value.containsKey(key)) continue
                val details = runCatching { tmdbRepo.enrichSeries(series) }.getOrNull()
                if (details != null) {
                    batch[key] = details
                }
            }
            if (batch.isNotEmpty()) {
                putHeroTmdbCacheBatch(batch)
            }
        }
    }

    private fun putHeroTmdbCache(key: String, details: TmdbEnrichedDetails) {
        putHeroTmdbCacheBatch(mapOf(key to details))
    }

    private fun putHeroTmdbCacheBatch(entries: Map<String, TmdbEnrichedDetails>) {
        if (entries.isEmpty()) return
        synchronized(this) {
            val updated = LinkedHashMap(_heroTmdbCache.value)
            entries.forEach { (key, details) ->
                updated.remove(key)
                updated[key] = details
            }
            while (updated.size > 260) {
                val eldest = updated.keys.firstOrNull() ?: break
                updated.remove(eldest)
            }
            _heroTmdbCache.value = updated
        }
    }

    suspend fun loadTmdbSeasonMetadata(tmdbId: Int, seasonNumber: Int): Map<Int, TmdbEpisodeMetadata> {
        return tmdbRepo.getSeasonEpisodesMetadata(tmdbId, seasonNumber)
    }

    fun mergeEpisodesWithTmdb(
        episodes: List<SeriesEpisode>,
        tmdbMap: Map<Int, TmdbEpisodeMetadata>
    ): List<SeriesEpisode> = tmdbRepo.mergeEpisodesWithTmdb(episodes, tmdbMap)

    suspend fun loadActorLibraryMatches(member: TmdbCastMember): ActorLibraryMatches {
        val profileId = activeProfile.value?.id
        return tmdbRepo.loadActorAndLibraryMatches(profileId, member)
    }

    fun filterByGenreQuery(genre: String) {
        _selectedCategory.value = "Tutti"
        _favoritesOnly.value = false
        persistCurrentTabFilters()
        submitSearchQuery(genre)
    }

    fun selectOnlineMediaFilter(filter: OnlineMediaFilter) {
        hasUserMutatedUiPrefs = true
        _onlineMediaFilter.value = filter
        // Clear genre id when switching between Movie and TV if it's incompatible
        if (filter == OnlineMediaFilter.MOVIES || filter == OnlineMediaFilter.SERIES) {
            val validIds = (if (filter == OnlineMediaFilter.MOVIES) _onlineMovieGenres.value else _onlineTvGenres.value)
                .map { it.id }
                .toSet()
            val curGenre = _onlineDiscoverFilters.value.genreId
            if (curGenre != null && curGenre !in validIds) {
                _onlineDiscoverFilters.value = _onlineDiscoverFilters.value.copy(genreId = null)
            }
        }
        app.applicationScope.launch {
            runCatching { prefs.setOnlineMediaFilterName(filter.name) }
        }
    }

    fun setOnlineGenreFilter(genreId: Int?) {
        _onlineDiscoverFilters.value = _onlineDiscoverFilters.value.copy(
            genreId = genreId,
            selectedPersonId = null,
            selectedPersonName = ""
        )
    }

    fun setOnlineYearFilter(yearOption: OnlineYearOption) {
        _onlineDiscoverFilters.value = _onlineDiscoverFilters.value.copy(
            yearOption = yearOption,
            selectedPersonId = null,
            selectedPersonName = ""
        )
    }

    fun setOnlineSortOption(sortOption: OnlineSortOption) {
        _onlineDiscoverFilters.value = _onlineDiscoverFilters.value.copy(
            sortOption = sortOption,
            selectedPersonId = null,
            selectedPersonName = ""
        )
    }

    fun selectOnlinePersonForFilmography(person: TmdbPersonSummary) {
        _searchQuery.value = ""
        _onlineDiscoverFilters.value = OnlineDiscoverFilters(
            selectedPersonId = person.personId,
            selectedPersonName = person.name
        )
        _onlineMediaFilter.value = OnlineMediaFilter.ALL
    }

    fun clearOnlineDiscoverFilters() {
        _onlineDiscoverFilters.value = OnlineDiscoverFilters()
    }

    fun selectArchiveCategoryFilter(category: ArchiveCategoryFilter) {
        _archiveCategoryFilter.value = category
    }

    suspend fun resolveArchiveStream(item: PublicDomainItem): Result<PublicDomainStreamInfo> {
        return archiveClient.resolvePlayableStream(item)
    }

    suspend fun testPersonalMediaServer(config: PersonalMediaServerConfig): PersonalServerTestResult {
        return personalServerClient.testConnection(config)
    }

    fun savePersonalMediaServer(config: PersonalMediaServerConfig) {
        viewModelScope.launch {
            prefs.savePersonalMediaServer(config)
            _onlineRefreshToken.value += 1
            _statusMessage.value = "Server \"${config.name.ifBlank { config.type.label }}\" salvato"
        }
    }

    fun deletePersonalMediaServer(serverId: String) {
        viewModelScope.launch {
            prefs.deletePersonalMediaServer(serverId)
            _onlineRefreshToken.value += 1
            _statusMessage.value = "Server rimosso"
        }
    }

    fun togglePersonalMediaServer(serverId: String) {
        viewModelScope.launch {
            prefs.togglePersonalMediaServer(serverId)
            _onlineRefreshToken.value += 1
        }
    }

    suspend fun loadPersonalSeriesEpisodes(item: PersonalMediaItem): Result<List<PersonalMediaEpisode>> {
        val server = personalServers.value.firstOrNull { it.id == item.serverId }
            ?: return Result.failure(IllegalStateException("Server non trovato nella configurazione."))
        return personalServerClient.loadSeriesEpisodes(server, item.id)
    }

    suspend fun resolvePersonalMediaStreamUrl(item: PersonalMediaItem): Result<String> {
        if (item.streamUrl.isNotBlank()) return Result.success(item.streamUrl)
        val server = personalServers.value.firstOrNull { it.id == item.serverId }
            ?: return Result.failure(IllegalStateException("Server non trovato nella configurazione."))
        return personalServerClient.resolvePlayableStreamUrl(server, item)
    }

    fun refreshOnlineDiscover() {
        _onlineRefreshToken.value += 1
    }

    fun toggleOnlineWatchlist(item: TmdbOnlineItem) {
        viewModelScope.launch {
            val added = tmdbRepo.toggleWatchlist(item)
            _statusMessage.value = if (added) {
                "\"${item.title}\" aggiunto a Da Vedere"
            } else {
                "\"${item.title}\" rimosso da Da Vedere"
            }
        }
    }

    suspend fun loadOnlineTitleDetails(item: TmdbOnlineItem): TmdbOnlineMatchResult {
        val profileId = activeProfile.value?.id
        val base = tmdbRepo.loadOnlineItemDetailsAndLibraryMatch(profileId, item)
        val configuredServers = personalServers.value.filter { it.enabled }
        val serverMatches = if (configuredServers.isNotEmpty()) {
            runCatching {
                personalServerClient.findTitleMatchesAcrossServers(
                    servers = configuredServers,
                    title = base.details?.title?.ifBlank { item.title } ?: item.title,
                    originalTitle = item.originalTitle,
                    releaseYear = base.details?.releaseYear?.ifBlank { item.releaseYear } ?: item.releaseYear,
                    isMovie = item.isMovie
                )
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return base.copy(personalServerMatches = serverMatches)
    }

    fun searchTitleInLocalCatalog(title: String, isMovie: Boolean) {
        val targetTab = if (isMovie) HomeTab.VOD else HomeTab.SERIES
        selectTab(targetTab)
        _selectedCategory.value = "Tutti"
        _favoritesOnly.value = false
        _catalogFilterState.value = CatalogFilterState()
        _isCategoryBrowserOpen.value = false
        submitSearchQuery(title)
    }

    fun applyVoiceCommand(command: VoiceCommandResult) {
        val cleanQuery = command.query.trim()
        if (cleanQuery.isBlank()) return

        val destinationTab = command.targetTab ?: if (currentTab.value == HomeTab.HOME) {
            HomeTab.LIVE
        } else {
            currentTab.value
        }
        if (destinationTab != currentTab.value) {
            selectTab(destinationTab)
        }
        if (destinationTab == HomeTab.DISCOVER && _onlineMediaFilter.value == OnlineMediaFilter.WATCHLIST) {
            _onlineMediaFilter.value = OnlineMediaFilter.ALL
        }
        _selectedCategory.value = "Tutti"
        _favoritesOnly.value = false
        _catalogFilterState.value = CatalogFilterState()
        if (destinationTab.supportsCategoryBrowser) {
            _isCategoryBrowserOpen.value = false
        }
        submitSearchQuery(cleanQuery)
        _statusMessage.value = "Ricerca vocale (${destinationTab.label}): \"$cleanQuery\""
    }
}
