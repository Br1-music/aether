package com.example.ui.home

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.imageLoader
import coil.request.ImageRequest
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TvSeries
import com.example.domain.model.WatchHistoryItem
import com.example.ui.components.AetherIcons
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LazyPaginationFooter
import com.example.ui.components.TvShelfAlignedScrollContainer
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.rememberAetherLazyListState
import com.example.ui.components.rememberIsTv
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.example.ui.components.AetherInlineSearchBar
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private data class SeriesShelfSection(
    val key: String,
    val title: String,
    val items: List<TvSeries>
)

@Composable
fun SeriesTab(
    seriesList: List<TvSeries>,
    favoriteSeries: List<TvSeries>,
    totalCount: Int,
    selectedCategory: String,
    favoritesOnly: Boolean,
    searchQuery: String,
    profileName: String?,
    filterState: CatalogFilterState = CatalogFilterState(),
    scrollAnchor: TabScrollAnchor,
    filterResetToken: Int,
    heroTmdbCache: Map<String, TmdbEnrichedDetails> = emptyMap(),
    onRequestHeroTmdb: (TvSeries) -> Unit = {},
    onPrefetchHeroTmdb: (List<TvSeries>) -> Unit = {},
    onHighlightedBackdropChange: (String) -> Unit = {},
    onSaveScrollAnchor: (index: Int, offset: Int, focusedSeriesId: String?) -> Unit,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onOpenCategories: () -> Unit,
    onSwitchProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectSortOrder: (MediaSortOrder) -> Unit,
    onSelectYearFilter: (MediaYearFilter) -> Unit,
    onSelectRatingFilter: (MediaRatingFilter) -> Unit,
    onResetFilters: () -> Unit = {},
    onToggleFavorite: (TvSeries) -> Unit,
    onOpenSeries: (TvSeries) -> Unit,
    onLoadMore: () -> Unit,
    onSyncRequest: () -> Unit,
    recentEpisodes: List<WatchHistoryItem> = emptyList(),
    onResumeHistory: (WatchHistoryItem) -> Unit = {},
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    leftFocusRequester: FocusRequester = FocusRequester.Default,
    isSearchVisible: Boolean = false,
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onVoiceSearchClick: (() -> Unit)? = null
) {
    val isTv = rememberIsTv()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberAetherLazyListState(
        initialFirstVisibleItemIndex = scrollAnchor.firstVisibleIndex,
        initialFirstVisibleItemScrollOffset = scrollAnchor.firstVisibleOffset
    )
    var lastHandledResetToken by remember { mutableIntStateOf(filterResetToken) }
    var hasRestoredFocus by remember { mutableStateOf(false) }
    val restoredCardFocusRequester = remember { FocusRequester() }
    val shelvesFocusRequester = remember { FocusRequester() }
    val filterResetFocusRequester = remember { FocusRequester() }

    val context = LocalContext.current
    var hasRequestedInitialHero by remember { mutableStateOf(false) }

    // Highlighted series drives the full-screen edge-to-edge TMDB backdrop + official logo Hero block
    var highlightedSeriesId by remember { mutableStateOf(scrollAnchor.lastFocusedItemId) }
    val highlightedSeries = remember(seriesList, favoriteSeries, highlightedSeriesId) {
        seriesList.firstOrNull { it.seriesId == highlightedSeriesId }
            ?: favoriteSeries.firstOrNull { it.seriesId == highlightedSeriesId }
            ?: seriesList.firstOrNull()
            ?: favoriteSeries.firstOrNull()
    }

    // Proactively warm TMDB artwork & logos for the leading visible TV series (including La mia lista)
    val leadingSeriesForPrefetch = remember(favoriteSeries, seriesList) {
        (favoriteSeries.take(8) + seriesList.take(8)).distinctBy { it.seriesId }
    }
    val leadingSeriesIds = remember(leadingSeriesForPrefetch) { leadingSeriesForPrefetch.map { it.seriesId } }
    LaunchedEffect(leadingSeriesIds) {
        if (leadingSeriesForPrefetch.isNotEmpty()) {
            onPrefetchHeroTmdb(leadingSeriesForPrefetch)
        }
    }

    LaunchedEffect(highlightedSeries?.profileId, highlightedSeries?.seriesId) {
        val target = highlightedSeries ?: return@LaunchedEffect
        val key = "tv:${target.profileId}:${target.seriesId}"
        if (heroTmdbCache.containsKey(key)) {
            hasRequestedInitialHero = true
            return@LaunchedEffect
        }
        if (!hasRequestedInitialHero) {
            hasRequestedInitialHero = true
            onRequestHeroTmdb(target)
        } else {
            delay(75L)
            onRequestHeroTmdb(target)
        }
    }

    val highlightedTmdb = highlightedSeries?.let {
        heroTmdbCache["tv:${it.profileId}:${it.seriesId}"]
    }

    // Genuine widescreen backdrop ONLY (never stretch vertical cover art as background)
    val resolvedBackdropUrl = remember(highlightedSeries, highlightedTmdb) {
        highlightedTmdb?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: highlightedSeries?.backdropUrl?.takeIf {
                it.isNotBlank() && it != highlightedSeries.coverUrl
            }
            ?: ""
    }

    // Emit initial backdrop immediately; debounce rapid scroll hops to prevent bitmap churn
    var hasEmittedBackdrop by remember { mutableStateOf(false) }
    LaunchedEffect(resolvedBackdropUrl) {
        if (!hasEmittedBackdrop) {
            hasEmittedBackdrop = true
            onHighlightedBackdropChange(resolvedBackdropUrl)
        } else {
            delay(95L)
            onHighlightedBackdropChange(resolvedBackdropUrl)
        }
    }

    // Preload Coil memory/disk cache for leading cached backdrops & logos once per URL
    val preloadedHeroUrls = remember { HashSet<String>(32) }
    val leadingPreloadTargets = remember(leadingSeriesIds, heroTmdbCache) {
        leadingSeriesForPrefetch.take(10).mapNotNull { s ->
            val cached = heroTmdbCache["tv:${s.profileId}:${s.seriesId}"] ?: return@mapNotNull null
            cached.backdropUrl to cached.officialLogoUrl
        }
    }
    LaunchedEffect(leadingPreloadTargets) {
        val loader = context.imageLoader
        leadingPreloadTargets.forEach { (backdrop, logo) ->
            if (backdrop.isNotBlank() && preloadedHeroUrls.add(backdrop)) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(backdrop)
                        .size(640, 360)
                        .build()
                )
            }
            if (logo.isNotBlank() && preloadedHeroUrls.add(logo)) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(logo)
                        .size(480, 160)
                        .build()
                )
            }
        }
    }

    var awaitingFilteredFirstId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(filterResetToken) {
        if (filterResetToken != lastHandledResetToken) {
            lastHandledResetToken = filterResetToken
            hasRestoredFocus = true
            awaitingFilteredFirstId = seriesList.firstOrNull()?.seriesId ?: ""
            runCatching { listState.scrollToItem(0) }
            highlightedSeriesId = seriesList.firstOrNull()?.seriesId
        }
    }
    val currentFirstSeriesId = seriesList.firstOrNull()?.seriesId
    LaunchedEffect(currentFirstSeriesId) {
        val pendingPrev = awaitingFilteredFirstId
        if (pendingPrev != null && currentFirstSeriesId != null && currentFirstSeriesId != pendingPrev) {
            awaitingFilteredFirstId = null
            runCatching { listState.scrollToItem(0) }
            highlightedSeriesId = currentFirstSeriesId
        }
    }

    LaunchedEffect(seriesList.size, scrollAnchor.lastFocusedItemId) {
        val targetId = scrollAnchor.lastFocusedItemId
        if (!hasRestoredFocus && seriesList.isNotEmpty()) {
            if (targetId != null && seriesList.any { it.seriesId == targetId }) {
                highlightedSeriesId = targetId
                withFrameNanos { }
                runCatching { restoredCardFocusRequester.requestFocus() }
                hasRestoredFocus = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onSaveScrollAnchor(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                highlightedSeriesId ?: scrollAnchor.lastFocusedItemId
            )
        }
    }

    val isFilteredSingleView = favoritesOnly ||
        !selectedCategory.equals("Tutti", ignoreCase = true) ||
        searchQuery.isNotBlank() ||
        filterState.hasActiveFilters

    val uniqueRecentEpisodes = remember(recentEpisodes) {
        recentEpisodes.distinctBy { "${it.id}_${it.contentId}" }
    }

    val shelves = remember(seriesList, favoriteSeries, isFilteredSingleView, favoritesOnly, selectedCategory, searchQuery, filterState) {
        val uniqueSeries = seriesList.distinctBy { it.id }
        val uniqueFavorites = favoriteSeries.distinctBy { it.id }
        val filterKeyTag = "${filterState.sortOrder.name}_${filterState.yearFilter.name}_${filterState.ratingFilter.name}"
        buildList {
            if (!isFilteredSingleView) {
                if (uniqueFavorites.isNotEmpty()) {
                    add(SeriesShelfSection("series_shelf_my_list", "La mia lista", uniqueFavorites))
                }
                val grouped = uniqueSeries.groupBy { it.categoryName.ifBlank { "Serie TV" } }
                grouped.entries.forEachIndexed { idx, (catName, catItems) ->
                    add(SeriesShelfSection("series_shelf_cat_${idx}_${catName.hashCode()}", catName, catItems))
                }
            } else if (uniqueSeries.isNotEmpty()) {
                val heading = when {
                    searchQuery.isNotBlank() -> "Risultati per \"$searchQuery\""
                    favoritesOnly -> "La mia lista · Preferiti"
                    else -> selectedCategory
                }
                if (uniqueSeries.size <= 24) {
                    add(SeriesShelfSection("series_shelf_filtered_${filterKeyTag}_0", heading, uniqueSeries))
                } else {
                    uniqueSeries.chunked(18).forEachIndexed { chunkIdx, chunk ->
                        val title = if (chunkIdx == 0) heading else "$heading · Parte ${chunkIdx + 1}"
                        add(SeriesShelfSection("series_shelf_filtered_${filterKeyTag}_$chunkIdx", title, chunk))
                    }
                }
            }
        }
    }

    val restoredTargetShelfKey = remember(shelves, scrollAnchor.lastFocusedItemId) {
        val targetId = scrollAnchor.lastFocusedItemId ?: return@remember null
        shelves.firstOrNull { shelf -> shelf.items.any { it.seriesId == targetId } }?.key
    }

    val showRecentsShelf = !isFilteredSingleView && uniqueRecentEpisodes.isNotEmpty()
    val totalShelfListItems = shelves.size + if (showRecentsShelf) 1 else 0
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)

    // Bounded, throttled shelf-aware pagination trigger:
    // Only auto-loads when the user actually scrolls down to the final shelf (never on initial entry).
    LaunchedEffect(listState, totalShelfListItems, seriesList.size, totalCount) {
        if (seriesList.isEmpty() || seriesList.size >= totalCount || seriesList.size >= 480 || totalShelfListItems < 3) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val firstVisible = listState.firstVisibleItemIndex
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            firstVisible > 0 && lastVisible >= totalShelfListItems - 1
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                delay(400L)
                currentOnLoadMore()
            }
    }

    LaunchedEffect(listState, shelves, showRecentsShelf, isTv) {
        if (isTv || shelves.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstIdx ->
                val shelfIdx = if (showRecentsShelf) firstIdx - 1 else firstIdx
                val leadingSeries = shelves.getOrNull(shelfIdx)?.items?.firstOrNull()
                if (leadingSeries != null && leadingSeries.seriesId != highlightedSeriesId) {
                    highlightedSeriesId = leadingSeries.seriesId
                }
            }
    }

    val sourceLabel = profileName?.ifBlank { "Aether" } ?: "Aether"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("series_showcase_root")
    ) {
        val isCompact = maxWidth < 640.dp
        val isTightVertical = !isCompact && maxHeight <= 560.dp
        val showHeroBlock = searchQuery.isBlank()
        val hasActiveFilterBar = filterState.hasActiveFilters
        val hasInlineSearchBar = isSearchVisible || searchQuery.isNotBlank()
        val extraCompactHero = isTightVertical && (hasActiveFilterBar || hasInlineSearchBar)
        // Compute poster height dynamically from available viewport height + active filter/search
        // bars so 100% of every miniature is always completely visible (even when sorted/filtered).
        val cardHeight = if (isCompact) {
            174.dp
        } else {
            val baseReserve = when {
                !showHeroBlock -> 148.dp
                extraCompactHero -> 222.dp
                isTightVertical -> 262.dp
                else -> 280.dp
            }
            val filterReserve = if (hasActiveFilterBar) 36.dp else 0.dp
            val searchReserve = if (hasInlineSearchBar && showHeroBlock) 54.dp else 0.dp
            val reservedAboveCards = baseReserve + filterReserve + searchReserve
            (maxHeight - reservedAboveCards).coerceIn(118.dp, 186.dp)
        }
        val cardWidth = if (isCompact) 118.dp else cardHeight * 0.68f
        val continueCardWidth = if (isTv) 240.dp else if (isCompact) 216.dp else 252.dp

        val topBarDownTarget = if (hasActiveFilterBar) filterResetFocusRequester else FocusRequester.Default
        val topShelfUpTarget = if (hasActiveFilterBar) filterResetFocusRequester else topContentFocusRequester

        Column(modifier = Modifier.fillMaxSize()) {
            val tr = com.example.ui.i18n.aetherStrings()
            CinematicCatalogTopBar(
                sectionTitle = tr.navSeries,
                totalCount = totalCount,
                selectedCategory = selectedCategory,
                favoritesOnly = favoritesOnly,
                searchQuery = searchQuery,
                profileName = profileName,
                filterState = filterState,
                onSelectAll = onSelectAll,
                onSelectFavorites = onSelectFavorites,
                onOpenCategories = onOpenCategories,
                onSwitchProfile = onSwitchProfile,
                onOpenSearch = {
                    if (isSearchVisible) {
                        onCloseSearch()
                    } else {
                        onOpenSearch()
                    }
                },
                onClearSearch = {
                    onClearSearch()
                    onCloseSearch()
                },
                onSelectSortOrder = onSelectSortOrder,
                onSelectYearFilter = onSelectYearFilter,
                onSelectRatingFilter = onSelectRatingFilter,
                onResetFilters = onResetFilters,
                topBarFocusRequester = topContentFocusRequester,
                downFocusRequester = topBarDownTarget,
                leftFocusRequester = leftFocusRequester,
                testTagPrefix = "series"
            )

            AnimatedVisibility(
                visible = isSearchVisible || searchQuery.isNotBlank(),
                enter = fadeIn(tween(110)) + expandVertically(tween(110)),
                exit = fadeOut(tween(80))
            ) {
                AetherInlineSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Scrivi per filtrare le serie TV…",
                    resultsCount = totalCount,
                    autoFocus = isSearchVisible,
                    onClose = {
                        onClearSearch()
                        onCloseSearch()
                    },
                    onVoiceSearchClick = onVoiceSearchClick,
                    downFocusRequester = topBarDownTarget,
                    leftFocusRequester = leftFocusRequester,
                    inputTestTag = "series_search_input",
                    modifier = Modifier.padding(
                        horizontal = if (isCompact) 14.dp else 20.dp,
                        vertical = 4.dp
                    )
                )
            }

            ActiveCatalogFilterBar(
                filterState = filterState,
                totalMatchingCount = totalCount,
                itemLabel = "serie",
                onReset = {
                    onResetFilters()
                    coroutineScope.launch {
                        withFrameNanos { }
                        runCatching { topContentFocusRequester.requestFocus() }
                    }
                },
                resetFocusRequester = filterResetFocusRequester,
                leftFocusRequester = leftFocusRequester,
                upFocusRequester = topContentFocusRequester
            )

            if (seriesList.isEmpty()) {
                if (filterState.hasActiveFilters || searchQuery.isNotBlank() || favoritesOnly) {
                    EmptyStateView(
                        icon = AetherIcons.series(false),
                        title = "Nessuna Serie Trovata",
                        subtitle = "Modifica i filtri, la ricerca o torna a tutte le serie TV del catalogo.",
                        actionLabel = "Mostra Tutto",
                        onAction = {
                            onResetFilters()
                            onClearSearch()
                            onSelectAll()
                        }
                    )
                } else {
                    EmptyStateView(
                        icon = AetherIcons.series(false),
                        title = "Nessuna Serie TV",
                        subtitle = "Le serie TV vengono caricate automaticamente dai profili Xtream Codes API.",
                        actionLabel = "Sincronizza",
                        onAction = onSyncRequest
                    )
                }
            } else {
                // Hide the tall hero metadata block while actively filtering by search text
                // so ONLY the live-filtered TV Series results appear immediately below the search bar.
                if (searchQuery.isBlank()) {
                    highlightedSeries?.let { series ->
                        val tmdb = highlightedTmdb
                        val heroRating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: series.rating
                        val heroYear = tmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: series.releaseYear
                        val heroGenres = tmdb?.genres?.takeIf { it.isNotEmpty() }?.take(3)?.joinToString(" · ")
                            ?: series.genre.ifBlank { series.categoryName }
                        val heroPlot = tmdb?.overview?.takeIf { it.isNotBlank() }
                            ?: series.plot.ifBlank {
                                "Seleziona OK per esplorare stagioni, episodi e riproduzione immediata."
                            }
                        val seasonLabel = tmdb?.numberOfSeasons?.takeIf { it > 0 }?.let { seasons ->
                            if (seasons == 1) "1 stagione" else "$seasons stagioni"
                        } ?: tmdb?.certification.orEmpty()
                        val castLine = tmdb?.cast?.take(3)?.map { it.name }?.takeIf { it.isNotEmpty() }
                            ?.let { "Cast: ${it.joinToString(", ")}" }
                            .orEmpty()

                        CinematicHeroMetadataBlock(
                            hero = CinematicHeroContent(
                                title = series.title,
                                officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                                backdropUrl = resolvedBackdropUrl,
                                rating = heroRating,
                                releaseYear = heroYear,
                                genreOrCategory = heroGenres,
                                sourceLine = "$sourceLabel · ${series.categoryName}",
                                plot = heroPlot,
                                posterUrl = tmdb?.posterUrl?.takeIf { it.isNotBlank() } ?: series.coverUrl,
                                runtimeLabel = seasonLabel,
                                castLine = castLine,
                                isFavorite = series.isFavorite
                            ),
                            isCompact = isCompact,
                            tightVertical = isTightVertical,
                            extraCompact = extraCompactHero,
                            onOpenPreview = {
                                onSaveScrollAnchor(
                                    listState.firstVisibleItemIndex,
                                    listState.firstVisibleItemScrollOffset,
                                    series.seriesId
                                )
                                onOpenSeries(series)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompact) 6.dp else 4.dp))

                // Unified silky-smooth vertical + horizontal TV scroll engine (single critically-damped
                // spring, natural 2D column-preserving Up/Down navigation, zero competing scroll coroutines).
                TvSmoothScrollContainer(pivotFraction = 0.18f) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .focusGroup()
                            .focusRequester(shelvesFocusRequester)
                            .testTag("series_grid"),
                        contentPadding = PaddingValues(top = 4.dp, bottom = if (isCompact) 104.dp else 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (showRecentsShelf) {
                            item(key = "series_shelf_continue_watching", contentType = "series_continue_shelf") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = if (isCompact) 16.dp else 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = tr.continueWatching,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = AetherWhite
                                        )
                                        Text(
                                            text = "${uniqueRecentEpisodes.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AetherTeal,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    TvSmoothScrollContainer(pivotFraction = 0.16f) {
                                        LazyRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusGroup()
                                                .testTag("series_recents_row"),
                                            contentPadding = PaddingValues(
                                                horizontal = if (isCompact) 16.dp else 20.dp,
                                                vertical = 8.dp
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            itemsIndexed(
                                                items = uniqueRecentEpisodes,
                                                key = { _, h -> "series_recent_${h.id}_${h.contentId}" },
                                                contentType = { _, _ -> "series_continue_card" }
                                            ) { idx, historyItem ->
                                                ContinueWatchingHistoryCard(
                                                    item = historyItem,
                                                    cardWidth = continueCardWidth,
                                                    onFocused = {
                                                        val matchId = historyItem.parentSeriesId.ifBlank { historyItem.contentId }
                                                        if (seriesList.any { it.seriesId == matchId }) {
                                                            highlightedSeriesId = matchId
                                                        }
                                                    },
                                                    onClick = { onResumeHistory(historyItem) },
                                                    modifier = Modifier
                                                        .focusProperties {
                                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                                left = leftFocusRequester
                                                            }
                                                            up = topShelfUpTarget
                                                        }
                                                        .onPreviewKeyEvent { event ->
                                                            if (event.type == KeyEventType.KeyDown &&
                                                                idx == 0 &&
                                                                event.key == Key.DirectionLeft &&
                                                                leftFocusRequester != FocusRequester.Default
                                                            ) {
                                                                runCatching { leftFocusRequester.requestFocus() }
                                                                true
                                                            } else false
                                                        }
                                                        .testTag("series_recent_card_${historyItem.contentId}")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        itemsIndexed(
                            items = shelves,
                            key = { _, shelf -> shelf.key },
                            contentType = { _, _ -> "series_poster_shelf" }
                        ) { shelfIndex, shelf ->
                            val rowState = rememberAetherLazyListState(overscanItemCount = 5)
                            val leadingShelfItemId = shelf.items.firstOrNull()?.id
                            LaunchedEffect(filterResetToken, leadingShelfItemId) {
                                if (isFilteredSingleView) {
                                    runCatching { rowState.scrollToItem(0) }
                                }
                            }
                            val isTopMostShelf = shelfIndex == 0 && !showRecentsShelf
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isCompact) 16.dp else 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = shelf.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = AetherWhite
                                    )
                                    Text(
                                        text = "${shelf.items.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AetherTextSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                TvSmoothScrollContainer(pivotFraction = 0.18f) {
                                    LazyRow(
                                        state = rowState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusGroup(),
                                        contentPadding = PaddingValues(
                                            horizontal = if (isCompact) 16.dp else 20.dp,
                                            vertical = 8.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        itemsIndexed(
                                            items = shelf.items,
                                            key = { _, series -> "${shelf.key}_${series.id}" },
                                            contentType = { _, _ -> "series_poster_card" }
                                        ) { itemIndex, series ->
                                            val isRestoredTarget =
                                                shelf.key == restoredTargetShelfKey && series.seriesId == scrollAnchor.lastFocusedItemId
                                            val cardTmdb = heroTmdbCache["tv:${series.profileId}:${series.seriesId}"]
                                            val cardBackdrop = cardTmdb?.backdropUrl?.takeIf { it.isNotBlank() }
                                                ?: series.backdropUrl
                                            val cardRating = cardTmdb?.voteAverage?.takeIf { it > 0.0 } ?: series.rating
                                            val cardYear = cardTmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: series.releaseYear
                                            val cardSubtitle = listOf(
                                                cardYear,
                                                cardTmdb?.genres?.firstOrNull().orEmpty().ifBlank { series.genre.ifBlank { series.categoryName } }
                                            ).filter { it.isNotBlank() }.joinToString(" · ")
                                            CinematicPosterCard(
                                                title = series.title,
                                                posterUrl = series.coverUrl,
                                                sourceBadge = sourceLabel,
                                                isFavorite = series.isFavorite,
                                                cardWidth = cardWidth,
                                                cardHeight = cardHeight,
                                                backdropUrl = cardBackdrop,
                                                officialLogoUrl = cardTmdb?.officialLogoUrl.orEmpty(),
                                                subtitle = cardSubtitle,
                                                rating = cardRating,
                                                expandOnFocus = true,
                                                onFocused = {
                                                    highlightedSeriesId = series.seriesId
                                                    onRequestHeroTmdb(series)
                                                },
                                                onClick = {
                                                    highlightedSeriesId = series.seriesId
                                                    onSaveScrollAnchor(
                                                        listState.firstVisibleItemIndex,
                                                        listState.firstVisibleItemScrollOffset,
                                                        series.seriesId
                                                    )
                                                    onOpenSeries(series)
                                                },
                                                onLongClick = { onToggleFavorite(series) },
                                                modifier = Modifier
                                                    .then(if (isRestoredTarget) Modifier.focusRequester(restoredCardFocusRequester) else Modifier)
                                                    .focusProperties {
                                                        if (itemIndex == 0 && leftFocusRequester != FocusRequester.Default) {
                                                            left = leftFocusRequester
                                                        }
                                                        if (isTopMostShelf) up = topShelfUpTarget
                                                    }
                                                    .onPreviewKeyEvent { event ->
                                                        if (event.type == KeyEventType.KeyDown &&
                                                            itemIndex == 0 &&
                                                            event.key == Key.DirectionLeft &&
                                                            leftFocusRequester != FocusRequester.Default
                                                        ) {
                                                            runCatching { leftFocusRequester.requestFocus() }
                                                            true
                                                        } else false
                                                    }
                                                    .testTag("series_card_${series.seriesId}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (totalCount > seriesList.size) {
                            item(key = "series_pagination_footer", contentType = "pagination_footer") {
                                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                    LazyPaginationFooter(
                                        loadedCount = seriesList.size,
                                        totalCount = totalCount,
                                        itemLabel = "serie",
                                        onLoadMore = onLoadMore
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
