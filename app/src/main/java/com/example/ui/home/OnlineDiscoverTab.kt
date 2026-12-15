package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.ArchiveCategoryFilter
import com.example.domain.model.OnlineDiscoverFilters
import com.example.domain.model.OnlineMediaFilter
import com.example.domain.model.OnlineSortOption
import com.example.domain.model.OnlineYearOption
import com.example.domain.model.PersonalMediaEpisode
import com.example.domain.model.PersonalMediaItem
import com.example.domain.model.PersonalMediaServerConfig
import com.example.domain.model.PersonalServerTestResult
import com.example.domain.model.PublicDomainItem
import com.example.domain.model.PublicDomainStreamInfo
import com.example.domain.model.TmdbGenreOption
import com.example.domain.model.TmdbOnlineItem
import com.example.domain.model.TmdbOnlineMatchResult
import com.example.domain.model.TmdbPersonSummary
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherLazyAnimations
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlassCard
import com.example.ui.components.ScrollToTopPill
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.components.rememberIsTv
import com.example.ui.components.smoothLazyItemReveal
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherSuccess
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.aetherFloatingSurface
import kotlinx.coroutines.launch

data class OnlineDiscoverUiState(
    val isLoading: Boolean = false,
    val isConfigured: Boolean = true,
    val items: List<TmdbOnlineItem> = emptyList(),
    val people: List<TmdbPersonSummary> = emptyList(),
    val publicDomainItems: List<PublicDomainItem> = emptyList(),
    val personalMediaItems: List<PersonalMediaItem> = emptyList(),
    val errorMessage: String? = null,
    val isSearchResult: Boolean = false,
    val activeQuery: String = ""
)

private val OnlinePosterScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, AetherVoid.copy(alpha = 0.80f)),
    startY = 200f
)

private fun Modifier.onlineLeftToSidebar(
    enabled: Boolean,
    leftFocusRequester: FocusRequester
): Modifier {
    if (!enabled || leftFocusRequester == FocusRequester.Default) return this
    return this
        .focusProperties { left = leftFocusRequester }
        .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionLeft) {
                runCatching { leftFocusRequester.requestFocus() }
                true
            } else {
                false
            }
        }
}

@Composable
fun OnlineDiscoverTab(
    uiState: OnlineDiscoverUiState,
    selectedFilter: OnlineMediaFilter,
    watchlistItems: List<TmdbOnlineItem>,
    watchlistKeys: Set<String>,
    onSelectFilter: (OnlineMediaFilter) -> Unit,
    onRefresh: () -> Unit,
    onToggleWatchlist: (TmdbOnlineItem) -> Unit,
    onLoadDetailsAndMatch: suspend (TmdbOnlineItem) -> TmdbOnlineMatchResult,
    onOpenVodDetail: (String) -> Unit,
    onOpenSeriesDetail: (String) -> Unit,
    onSearchInLocalCatalog: (title: String, isMovie: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    discoverFilters: OnlineDiscoverFilters = OnlineDiscoverFilters(),
    availableGenres: List<TmdbGenreOption> = TmdbGenreOption.DEFAULT_MOVIE_GENRES,
    archiveCategory: ArchiveCategoryFilter = ArchiveCategoryFilter.ALL,
    personalServers: List<PersonalMediaServerConfig> = emptyList(),
    onSelectGenre: (Int?) -> Unit = {},
    onSelectYear: (OnlineYearOption) -> Unit = {},
    onSelectSort: (OnlineSortOption) -> Unit = {},
    onSelectPerson: (TmdbPersonSummary) -> Unit = {},
    onClearDiscoverFilters: () -> Unit = {},
    onSelectArchiveCategory: (ArchiveCategoryFilter) -> Unit = {},
    onResolveArchiveStream: suspend (PublicDomainItem) -> Result<PublicDomainStreamInfo> = {
        Result.failure(UnsupportedOperationException())
    },
    onPlayArchiveStream: (PublicDomainItem, PublicDomainStreamInfo) -> Unit = { _, _ -> },
    onTestPersonalServer: suspend (PersonalMediaServerConfig) -> PersonalServerTestResult = {
        PersonalServerTestResult(success = false, message = "Non configurato")
    },
    onSavePersonalServer: (PersonalMediaServerConfig) -> Unit = {},
    onDeletePersonalServer: (String) -> Unit = {},
    onTogglePersonalServer: (String) -> Unit = {},
    onResolvePersonalMovieUrl: suspend (PersonalMediaItem) -> Result<String> = {
        Result.failure(UnsupportedOperationException())
    },
    onLoadPersonalSeriesEpisodes: suspend (PersonalMediaItem) -> Result<List<PersonalMediaEpisode>> = {
        Result.success(emptyList())
    },
    onPlayPersonalMovie: (PersonalMediaItem, String) -> Unit = { _, _ -> },
    onPlayPersonalEpisode: (PersonalMediaItem, PersonalMediaEpisode) -> Unit = { _, _ -> },
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    upFocusRequester: FocusRequester = FocusRequester.Default,
    leftFocusRequester: FocusRequester = FocusRequester.Default
) {
    val isTv = rememberIsTv()
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val gridFocusRequester = remember { FocusRequester() }
    var activeModalState by remember { mutableStateOf<TmdbOnlineMatchResult?>(null) }
    var activePublicDomainItem by remember { mutableStateOf<PublicDomainItem?>(null) }
    var activePersonalItem by remember { mutableStateOf<PersonalMediaItem?>(null) }
    var showServersManager by remember { mutableStateOf(false) }

    val displayedTmdbItems = remember(selectedFilter, uiState.items, uiState.activeQuery, watchlistItems) {
        if (selectedFilter == OnlineMediaFilter.WATCHLIST) {
            val q = uiState.activeQuery.trim()
            if (q.isBlank()) {
                watchlistItems
            } else {
                watchlistItems.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.originalTitle.contains(q, ignoreCase = true) ||
                        it.releaseYear.contains(q, ignoreCase = true)
                }
            }
        } else {
            uiState.items
        }
    }

    val activeItemCount = when (selectedFilter) {
        OnlineMediaFilter.ACTORS -> uiState.people.size
        OnlineMediaFilter.PUBLIC_DOMAIN -> uiState.publicDomainItems.size
        OnlineMediaFilter.PERSONAL_SERVERS -> uiState.personalMediaItems.size
        else -> displayedTmdbItems.size
    }

    val showScrollToTop by remember(gridState) {
        derivedStateOf { gridState.firstVisibleItemIndex >= 6 }
    }

    val isTmdbCatalogTab = selectedFilter == OnlineMediaFilter.ALL ||
        selectedFilter == OnlineMediaFilter.MOVIES ||
        selectedFilter == OnlineMediaFilter.SERIES

    fun openOnlineItem(item: TmdbOnlineItem) {
        activeModalState = TmdbOnlineMatchResult(item = item, isLoading = true)
        scope.launch {
            activeModalState = onLoadDetailsAndMatch(item)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Primary source & media filter row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .focusGroup(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = OnlineMediaFilter.entries,
                key = { it.name }
            ) { filter ->
                val isFirst = filter == OnlineMediaFilter.entries.first()
                val label = when {
                    filter == OnlineMediaFilter.WATCHLIST && watchlistItems.isNotEmpty() ->
                        "${filter.label} (${watchlistItems.size})"
                    filter == OnlineMediaFilter.PERSONAL_SERVERS && personalServers.any { it.enabled } ->
                        "${filter.label} (${personalServers.count { it.enabled }})"
                    else -> filter.label
                }
                val icon = when (filter) {
                    OnlineMediaFilter.ALL -> Icons.Rounded.Explore
                    OnlineMediaFilter.MOVIES -> Icons.Rounded.Movie
                    OnlineMediaFilter.SERIES -> Icons.Rounded.Tv
                    OnlineMediaFilter.ACTORS -> Icons.Rounded.Person
                    OnlineMediaFilter.PUBLIC_DOMAIN -> Icons.Rounded.Explore
                    OnlineMediaFilter.PERSONAL_SERVERS -> Icons.Rounded.NetworkCheck
                    OnlineMediaFilter.WATCHLIST -> Icons.Rounded.Bookmark
                }
                AetherTvFilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = label,
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .then(if (isFirst) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                        .focusProperties {
                            up = upFocusRequester
                            if (isFirst) left = leftFocusRequester
                        }
                        .onlineLeftToSidebar(isFirst, leftFocusRequester)
                        .testTag("online_filter_${filter.name}")
                )
            }
        }

        // Secondary contextual filter bar
        when {
            isTmdbCatalogTab && uiState.isConfigured -> {
                TmdbDiscoverFilterStrip(
                    filters = discoverFilters,
                    genres = availableGenres,
                    onSelectSort = onSelectSort,
                    onSelectYear = onSelectYear,
                    onSelectGenre = onSelectGenre,
                    onClearFilters = onClearDiscoverFilters,
                    leftFocusRequester = leftFocusRequester,
                    downFocusRequester = if (activeItemCount > 0) gridFocusRequester else FocusRequester.Default
                )
            }

            selectedFilter == OnlineMediaFilter.PUBLIC_DOMAIN -> {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .focusGroup(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ArchiveCategoryFilter.entries, key = { it.name }) { cat ->
                        val isFirst = cat == ArchiveCategoryFilter.entries.first()
                        AetherTvFilterChip(
                            selected = archiveCategory == cat,
                            onClick = { onSelectArchiveCategory(cat) },
                            label = cat.label,
                            modifier = Modifier
                                .focusProperties {
                                    if (isFirst) left = leftFocusRequester
                                    down = if (activeItemCount > 0) gridFocusRequester else FocusRequester.Default
                                }
                                .onlineLeftToSidebar(isFirst, leftFocusRequester)
                                .testTag("archive_category_${cat.name}")
                        )
                    }
                }
            }

            selectedFilter == OnlineMediaFilter.PERSONAL_SERVERS -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val activeCount = personalServers.count { it.enabled }
                    Text(
                        text = if (activeCount > 0) {
                            "$activeCount server attivi: ${personalServers.filter { it.enabled }.joinToString { it.name.ifBlank { it.type.label } }}"
                        } else {
                            "Collega Jellyfin, Emby o Plex per cercare nelle tue librerie personali"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    AetherTvFilterChip(
                        selected = false,
                        onClick = { showServersManager = true },
                        label = "Gestisci Server",
                        leadingIcon = {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .onlineLeftToSidebar(true, leftFocusRequester)
                            .testTag("manage_personal_servers_button")
                    )
                }
            }
        }

        // Context header strip
        OnlineContextHeader(
            selectedFilter = selectedFilter,
            uiState = uiState,
            discoverFilters = discoverFilters,
            archiveCategory = archiveCategory
        )

        // Main content area
        when {
            (isTmdbCatalogTab || selectedFilter == OnlineMediaFilter.ACTORS) && !uiState.isConfigured -> {
                TmdbMissingKeyCard(
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            selectedFilter == OnlineMediaFilter.PERSONAL_SERVERS && personalServers.none { it.enabled } -> {
                PersonalServersEmptyCard(
                    hasDisabledServers = personalServers.isNotEmpty(),
                    onConfigure = { showServersManager = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            selectedFilter != OnlineMediaFilter.WATCHLIST && uiState.isLoading && activeItemCount == 0 -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AetherCircularWavyProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            color = AetherTeal
                        )
                        val loadingLabel = when (selectedFilter) {
                            OnlineMediaFilter.PUBLIC_DOMAIN -> "Caricamento catalogo Internet Archive…"
                            OnlineMediaFilter.PERSONAL_SERVERS -> "Ricerca sui tuoi server personali…"
                            OnlineMediaFilter.ACTORS -> "Ricerca attori su TMDB…"
                            else -> if (uiState.activeQuery.isNotBlank()) "Ricerca su TMDB in corso…" else "Caricamento catalogo TMDB…"
                        }
                        Text(
                            text = loadingLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AetherTextSecondary
                        )
                    }
                }
            }

            selectedFilter != OnlineMediaFilter.WATCHLIST && uiState.errorMessage != null && activeItemCount == 0 -> {
                EmptyStateView(
                    icon = Icons.Rounded.Explore,
                    title = "Caricamento non riuscito",
                    subtitle = uiState.errorMessage,
                    actionLabel = "Riprova",
                    onAction = onRefresh
                )
            }

            activeItemCount == 0 -> {
                when (selectedFilter) {
                    OnlineMediaFilter.WATCHLIST -> EmptyStateView(
                        icon = Icons.Rounded.BookmarkBorder,
                        title = "Lista Da Vedere vuota",
                        subtitle = "Cerca film o serie TV su TMDB e salva i titoli nella tua raccolta.",
                        actionLabel = "Esplora tendenze",
                        onAction = { onSelectFilter(OnlineMediaFilter.ALL) }
                    )
                    OnlineMediaFilter.PERSONAL_SERVERS -> EmptyStateView(
                        icon = Icons.Rounded.NetworkCheck,
                        title = "Nessun contenuto trovato",
                        subtitle = "Nessun film o serie corrisponde alla ricerca sui tuoi server personali.",
                        actionLabel = "Gestisci Server",
                        onAction = { showServersManager = true }
                    )
                    else -> EmptyStateView(
                        icon = Icons.Rounded.Search,
                        title = "Nessun risultato trovato",
                        subtitle = "Prova a modificare la ricerca o i filtri attivi.",
                        actionLabel = "Aggiorna",
                        onAction = onRefresh
                    )
                }
            }

            else -> {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .focusGroup()
                        .focusRequester(gridFocusRequester)
                ) {
                    val minCellDp = if (isTv) 168.dp else 140.dp
                    val spacingDp = if (isTv) 16.dp else 12.dp
                    val columnCount = (((maxWidth - 32.dp) + spacingDp) / (minCellDp + spacingDp))
                        .toInt()
                        .coerceAtLeast(2)

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 16.dp,
                            end = 16.dp,
                            bottom = if (isTv) 16.dp else 104.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(spacingDp),
                        verticalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("online_tmdb_grid")
                    ) {
                        when (selectedFilter) {
                            OnlineMediaFilter.ACTORS -> {
                                itemsIndexed(
                                    items = uiState.people.distinctBy { it.personId },
                                    key = { _, p -> "person_${p.personId}" },
                                    contentType = { _, _ -> "online_actor_card" }
                                ) { idx, person ->
                                    val skipReveal = remember(person.personId) { gridState.isScrollInProgress }
                                    OnlineActorCard(
                                        person = person,
                                        onClick = { onSelectPerson(person) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onlineLeftToSidebar(idx % columnCount == 0, leftFocusRequester)
                                            .animateItem(
                                                fadeInSpec = AetherLazyAnimations.itemFadeInSpec,
                                                placementSpec = AetherLazyAnimations.itemPlacementSpec,
                                                fadeOutSpec = AetherLazyAnimations.itemFadeOutSpec
                                            )
                                            .smoothLazyItemReveal(key = person.personId, skipAnimation = skipReveal)
                                    )
                                }
                            }

                            OnlineMediaFilter.PUBLIC_DOMAIN -> {
                                itemsIndexed(
                                    items = uiState.publicDomainItems.distinctBy { it.identifier },
                                    key = { _, item -> "ia_${item.identifier}" },
                                    contentType = { _, _ -> "public_domain_card" }
                                ) { idx, item ->
                                    val skipReveal = remember(item.identifier) { gridState.isScrollInProgress }
                                    PublicDomainPosterCard(
                                        item = item,
                                        onOpen = { activePublicDomainItem = item },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onlineLeftToSidebar(idx % columnCount == 0, leftFocusRequester)
                                            .animateItem(
                                                fadeInSpec = AetherLazyAnimations.itemFadeInSpec,
                                                placementSpec = AetherLazyAnimations.itemPlacementSpec,
                                                fadeOutSpec = AetherLazyAnimations.itemFadeOutSpec
                                            )
                                            .smoothLazyItemReveal(key = item.identifier, skipAnimation = skipReveal)
                                    )
                                }
                            }

                            OnlineMediaFilter.PERSONAL_SERVERS -> {
                                itemsIndexed(
                                    items = uiState.personalMediaItems.distinctBy { it.uniqueKey },
                                    key = { _, item -> item.uniqueKey },
                                    contentType = { _, _ -> "personal_media_card" }
                                ) { idx, item ->
                                    val skipReveal = remember(item.uniqueKey) { gridState.isScrollInProgress }
                                    PersonalMediaPosterCard(
                                        item = item,
                                        onOpen = { activePersonalItem = item },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onlineLeftToSidebar(idx % columnCount == 0, leftFocusRequester)
                                            .animateItem(
                                                fadeInSpec = AetherLazyAnimations.itemFadeInSpec,
                                                placementSpec = AetherLazyAnimations.itemPlacementSpec,
                                                fadeOutSpec = AetherLazyAnimations.itemFadeOutSpec
                                            )
                                            .smoothLazyItemReveal(key = item.uniqueKey, skipAnimation = skipReveal)
                                    )
                                }
                            }

                            else -> {
                                itemsIndexed(
                                    items = displayedTmdbItems.distinctBy { it.uniqueKey },
                                    key = { _, item -> item.uniqueKey },
                                    contentType = { _, _ -> "online_poster_card" }
                                ) { idx, item ->
                                    val isSaved = item.uniqueKey in watchlistKeys
                                    val skipReveal = remember(item.uniqueKey) { gridState.isScrollInProgress }
                                    OnlinePosterCard(
                                        item = item,
                                        isSaved = isSaved,
                                        onOpen = { openOnlineItem(item) },
                                        onToggleWatchlist = { onToggleWatchlist(item) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onlineLeftToSidebar(idx % columnCount == 0, leftFocusRequester)
                                            .animateItem(
                                                fadeInSpec = AetherLazyAnimations.itemFadeInSpec,
                                                placementSpec = AetherLazyAnimations.itemPlacementSpec,
                                                fadeOutSpec = AetherLazyAnimations.itemFadeOutSpec
                                            )
                                            .smoothLazyItemReveal(
                                                key = item.uniqueKey,
                                                skipAnimation = skipReveal
                                            )
                                    )
                                }
                            }
                        }
                    }

                    ScrollToTopPill(
                        visible = showScrollToTop,
                        onClick = { scope.launch { gridState.animateScrollToItem(0) } },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                    )
                }
            }
        }
    }

    // Dialogs
    activeModalState?.let { modalState ->
        OnlineTitleDetailDialog(
            state = modalState,
            isSavedInWatchlist = modalState.item.uniqueKey in watchlistKeys,
            onDismiss = { activeModalState = null },
            onToggleWatchlist = { onToggleWatchlist(modalState.item) },
            onOpenMatchedMovie = { streamId ->
                activeModalState = null
                onOpenVodDetail(streamId)
            },
            onOpenMatchedSeries = { seriesId ->
                activeModalState = null
                onOpenSeriesDetail(seriesId)
            },
            onOpenPersonalMatch = { personalItem ->
                activeModalState = null
                activePersonalItem = personalItem
            },
            onSelectActor = { person ->
                activeModalState = null
                onSelectPerson(person)
            },
            onSearchInLocalCatalog = { title, isMovie ->
                activeModalState = null
                onSearchInLocalCatalog(title, isMovie)
            }
        )
    }

    activePublicDomainItem?.let { item ->
        PublicDomainDetailDialog(
            item = item,
            onDismiss = { activePublicDomainItem = null },
            onResolveStream = onResolveArchiveStream,
            onPlayStream = { pdItem, streamInfo ->
                activePublicDomainItem = null
                onPlayArchiveStream(pdItem, streamInfo)
            }
        )
    }

    activePersonalItem?.let { item ->
        PersonalMediaDetailDialog(
            item = item,
            onDismiss = { activePersonalItem = null },
            onResolveMovieUrl = onResolvePersonalMovieUrl,
            onLoadSeriesEpisodes = onLoadPersonalSeriesEpisodes,
            onPlayMovie = { mediaItem, streamUrl ->
                activePersonalItem = null
                onPlayPersonalMovie(mediaItem, streamUrl)
            },
            onPlayEpisode = { seriesItem, episode ->
                activePersonalItem = null
                onPlayPersonalEpisode(seriesItem, episode)
            }
        )
    }

    if (showServersManager) {
        PersonalServersManagerDialog(
            servers = personalServers,
            onDismiss = { showServersManager = false },
            onTestServer = onTestPersonalServer,
            onSaveServer = onSavePersonalServer,
            onDeleteServer = onDeletePersonalServer,
            onToggleServer = onTogglePersonalServer
        )
    }
}

@Composable
private fun TmdbDiscoverFilterStrip(
    filters: OnlineDiscoverFilters,
    genres: List<TmdbGenreOption>,
    onSelectSort: (OnlineSortOption) -> Unit,
    onSelectYear: (OnlineYearOption) -> Unit,
    onSelectGenre: (Int?) -> Unit,
    onClearFilters: () -> Unit,
    leftFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester
) {
    val nextSort = remember(filters.sortOption) {
        val all = OnlineSortOption.entries
        all[(all.indexOf(filters.sortOption) + 1) % all.size]
    }
    val nextYear = remember(filters.yearOption) {
        val all = OnlineYearOption.entries
        all[(all.indexOf(filters.yearOption) + 1) % all.size]
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .focusGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (filters.selectedPersonId != null && filters.selectedPersonName.isNotBlank()) {
            item(key = "selected_person_chip") {
                AetherTvFilterChip(
                    selected = true,
                    onClick = onClearFilters,
                    label = "Attore: ${filters.selectedPersonName}",
                    leadingIcon = {
                        Icon(Icons.Rounded.Close, contentDescription = "Rimuovi filtro attore", modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier
                        .focusProperties {
                            left = leftFocusRequester
                            down = downFocusRequester
                        }
                        .onlineLeftToSidebar(true, leftFocusRequester)
                        .testTag("online_clear_actor_chip")
                )
            }
        }

        // Cycle Sort Order chip
        item(key = "sort_chip") {
            AetherTvFilterChip(
                selected = filters.sortOption != OnlineSortOption.TRENDING,
                onClick = { onSelectSort(nextSort) },
                label = "Ordine: ${filters.sortOption.label}",
                leadingIcon = {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                },
                modifier = Modifier
                    .focusProperties {
                        if (filters.selectedPersonId == null) left = leftFocusRequester
                        down = downFocusRequester
                    }
                    .onlineLeftToSidebar(filters.selectedPersonId == null, leftFocusRequester)
                    .testTag("online_sort_chip")
            )
        }

        // Cycle Year Filter chip
        item(key = "year_chip") {
            AetherTvFilterChip(
                selected = filters.yearOption != OnlineYearOption.ALL,
                onClick = { onSelectYear(nextYear) },
                label = filters.yearOption.label,
                modifier = Modifier
                    .focusProperties { down = downFocusRequester }
                    .testTag("online_year_chip")
            )
        }

        // Genre chips
        items(items = genres, key = { "genre_${it.id}" }) { genre ->
            val isSelected = filters.genreId == genre.id
            AetherTvFilterChip(
                selected = isSelected,
                onClick = { onSelectGenre(if (isSelected) null else genre.id) },
                label = genre.name,
                modifier = Modifier
                    .focusProperties { down = downFocusRequester }
                    .testTag("online_genre_${genre.id}")
            )
        }

        if (filters.hasActiveDiscoverCriteria) {
            item(key = "reset_filters") {
                AetherTvFilterChip(
                    selected = false,
                    onClick = onClearFilters,
                    label = com.example.ui.i18n.aetherStrings().resetFilters,
                    leadingIcon = {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier
                        .focusProperties { down = downFocusRequester }
                        .testTag("online_reset_filters_chip")
                )
            }
        }
    }
}

@Composable
private fun OnlineContextHeader(
    selectedFilter: OnlineMediaFilter,
    uiState: OnlineDiscoverUiState,
    discoverFilters: OnlineDiscoverFilters,
    archiveCategory: ArchiveCategoryFilter
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val heading = when (selectedFilter) {
            OnlineMediaFilter.WATCHLIST -> "La tua lista Da Vedere"
            OnlineMediaFilter.PUBLIC_DOMAIN -> if (uiState.activeQuery.isNotBlank()) {
                "Archive.org: \"${uiState.activeQuery}\""
            } else {
                "Internet Archive • ${archiveCategory.label} gratuiti"
            }
            OnlineMediaFilter.PERSONAL_SERVERS -> if (uiState.activeQuery.isNotBlank()) {
                "Risultati dai tuoi server per \"${uiState.activeQuery}\""
            } else {
                "Aggiunti di recente sui tuoi server personali"
            }
            OnlineMediaFilter.ACTORS -> if (uiState.activeQuery.isNotBlank()) {
                "Attori e registi per \"${uiState.activeQuery}\""
            } else {
                "Attori e star popolari su TMDB"
            }
            else -> when {
                discoverFilters.selectedPersonName.isNotBlank() && uiState.activeQuery.isBlank() ->
                    "Filmografia di ${discoverFilters.selectedPersonName}"
                uiState.isSearchResult && uiState.activeQuery.isNotBlank() ->
                    "Risultati TMDB per \"${uiState.activeQuery}\""
                discoverFilters.hasActiveDiscoverCriteria ->
                    "Scoperta TMDB (${discoverFilters.sortOption.label})"
                selectedFilter == OnlineMediaFilter.MOVIES -> "Film di tendenza su TMDB"
                selectedFilter == OnlineMediaFilter.SERIES -> "Serie TV di tendenza su TMDB"
                else -> "Tendenze della settimana su TMDB"
            }
        }

        val badgeLabel = when (selectedFilter) {
            OnlineMediaFilter.PUBLIC_DOMAIN -> "ARCHIVE.ORG"
            OnlineMediaFilter.PERSONAL_SERVERS -> "JELLYFIN / PLEX / EMBY"
            else -> "TMDB"
        }
        val badgeColor = when (selectedFilter) {
            OnlineMediaFilter.PUBLIC_DOMAIN -> AetherSuccess
            OnlineMediaFilter.PERSONAL_SERVERS -> AetherIndigo
            else -> AetherTeal
        }

        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            color = AetherTextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(badgeColor.copy(alpha = 0.16f))
                .border(1.dp, badgeColor.copy(alpha = 0.42f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OnlinePosterCard(
    item: TmdbOnlineItem,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onOpen,
        onLongClick = onToggleWatchlist,
        modifier = modifier.testTag("online_card_${item.uniqueKey}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(AetherSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (item.posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(item.posterUrl, 240, 360),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.isMovie) Icons.Rounded.Movie else Icons.Rounded.Tv,
                        contentDescription = item.title,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Box(modifier = Modifier.fillMaxSize().background(OnlinePosterScrimBrush))

                if (item.voteAverage > 0.0) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(AetherVoid.copy(alpha = 0.82f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AetherIcons.star, contentDescription = null, tint = AetherStarGold, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(String.format("%.1f", item.voteAverage), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }

                val isTv = rememberIsTv()
                AetherTvIconButton(
                    onClick = onToggleWatchlist,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .focusProperties { canFocus = !isTv }
                        .testTag("online_watchlist_toggle_${item.uniqueKey}")
                ) {
                    Icon(
                        imageVector = AetherIcons.bookmark(isSaved),
                        contentDescription = if (isSaved) "Rimuovi da Da Vedere" else "Salva in Da Vedere",
                        tint = if (isSaved) AetherTeal else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (item.isMovie) AetherTeal.copy(alpha = 0.88f) else AetherIndigo.copy(alpha = 0.90f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (item.isMovie) "FILM" else "SERIE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isMovie) AetherOnTeal else Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.releaseYear.ifBlank { " " },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.80f),
                    minLines = 1,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun OnlineActorCard(
    person: TmdbPersonSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier.testTag("online_actor_card_${person.personId}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.76f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(AetherSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (person.profileUrl.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(person.profileUrl, 240, 320),
                        contentDescription = person.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Person, contentDescription = person.name, tint = AetherTeal, modifier = Modifier.size(44.dp))
                }
                Box(modifier = Modifier.fillMaxSize().background(OnlinePosterScrimBrush))
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = person.knownForTitles.joinToString(", ").ifBlank { person.knownForDepartment.ifBlank { "Artista" } },
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextSecondary,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PublicDomainPosterCard(
    item: PublicDomainItem,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onOpen,
        modifier = modifier.testTag("public_domain_card_${item.identifier}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(AetherSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (item.posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(item.posterUrl, 240, 360),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Explore, contentDescription = item.title, tint = AetherSuccess, modifier = Modifier.size(40.dp))
                }
                Box(modifier = Modifier.fillMaxSize().background(OnlinePosterScrimBrush))

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AetherSuccess.copy(alpha = 0.90f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(AetherIcons.play, contentDescription = null, tint = AetherVoid, modifier = Modifier.size(12.dp))
                        Text("FREE", style = MaterialTheme.typography.labelSmall, color = AetherVoid, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val sub = listOfNotNull(
                    item.year.takeIf { it.isNotBlank() },
                    item.collectionLabel.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                Text(
                    text = sub.ifBlank { "Pubblico Dominio" },
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PersonalMediaPosterCard(
    item: PersonalMediaItem,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onOpen,
        modifier = modifier.testTag("personal_media_card_${item.uniqueKey}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(AetherSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (item.posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(item.posterUrl, 240, 360),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.isSeries) Icons.Rounded.Tv else Icons.Rounded.Movie,
                        contentDescription = item.title,
                        tint = AetherTeal,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(OnlinePosterScrimBrush))

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AetherIndigo.copy(alpha = 0.92f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.serverType.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val sub = listOfNotNull(
                    item.releaseYear.takeIf { it.isNotBlank() },
                    item.serverName.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                Text(
                    text = sub.ifBlank { " " },
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PersonalServersEmptyCard(
    hasDisabledServers: Boolean,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val cardShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .aetherFloatingSurface(shape = cardShape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(AetherIndigo.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = AetherTeal, modifier = Modifier.size(28.dp))
            }
            Text(
                text = if (hasDisabledServers) "Nessun server attivo" else "Collega i tuoi Server Media",
                style = MaterialTheme.typography.titleMedium,
                color = AetherTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Aggiungi il tuo server personale Jellyfin, Emby o Plex per cercare film e serie TV in tutta la tua libreria domestica e riprodurli direttamente nel player di Aether.",
                style = MaterialTheme.typography.bodyMedium,
                color = AetherTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            AetherTvButton(
                onClick = onConfigure,
                modifier = Modifier.testTag("configure_personal_servers_cta")
            ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Configura Jellyfin / Plex / Emby")
            }
        }
    }
}

@Composable
private fun TmdbMissingKeyCard(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val cardShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .aetherFloatingSurface(shape = cardShape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(AetherTeal.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = AetherTeal, modifier = Modifier.size(28.dp))
            }
            Text(
                text = "Configura la chiave API TMDB",
                style = MaterialTheme.typography.titleMedium,
                color = AetherTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Inserisci la tua chiave gratuita di The Movie Database nelle Impostazioni per cercare film, serie e attori online, scoprire dove vederli sulle app ufficiali e trovare corrispondenze nelle tue playlist. Puoi comunque usare subito Free / Archive e i tuoi Server Personali.",
                style = MaterialTheme.typography.bodyMedium,
                color = AetherTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            AetherTvButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("online_configure_tmdb_button")
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Apri Impostazioni TMDB")
            }
        }
    }
}
