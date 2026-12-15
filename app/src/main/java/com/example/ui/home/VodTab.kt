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
import com.example.domain.model.VodMovie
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

private data class VodShelfSection(
    val key: String,
    val title: String,
    val items: List<VodMovie>
)

@Composable
fun VodTab(
    movies: List<VodMovie>,
    favoriteMovies: List<VodMovie>,
    totalCount: Int,
    selectedCategory: String,
    favoritesOnly: Boolean,
    searchQuery: String,
    profileName: String?,
    filterState: CatalogFilterState = CatalogFilterState(),
    scrollAnchor: TabScrollAnchor,
    filterResetToken: Int,
    heroTmdbCache: Map<String, TmdbEnrichedDetails> = emptyMap(),
    onRequestHeroTmdb: (VodMovie) -> Unit = {},
    onPrefetchHeroTmdb: (List<VodMovie>) -> Unit = {},
    onHighlightedBackdropChange: (String) -> Unit = {},
    onSaveScrollAnchor: (index: Int, offset: Int, focusedStreamId: String?) -> Unit,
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
    onToggleFavorite: (VodMovie) -> Unit,
    onOpenMovie: (VodMovie) -> Unit,
    onLoadMore: () -> Unit,
    onSyncRequest: () -> Unit,
    recentMovies: List<WatchHistoryItem> = emptyList(),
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

    // Highlighted movie drives the full-screen edge-to-edge TMDB backdrop + official logo Hero block
    var highlightedMovieId by remember { mutableStateOf(scrollAnchor.lastFocusedItemId) }
    val highlightedMovie = remember(movies, favoriteMovies, highlightedMovieId) {
        movies.firstOrNull { it.streamId == highlightedMovieId }
            ?: favoriteMovies.firstOrNull { it.streamId == highlightedMovieId }
            ?: movies.firstOrNull()
            ?: favoriteMovies.firstOrNull()
    }

    // Proactively warm TMDB artwork & logos for the leading visible movies (including La mia lista)
    val leadingMoviesForPrefetch = remember(favoriteMovies, movies) {
        (favoriteMovies.take(8) + movies.take(8)).distinctBy { it.streamId }
    }
    val leadingMovieIds = remember(leadingMoviesForPrefetch) { leadingMoviesForPrefetch.map { it.streamId } }
    LaunchedEffect(leadingMovieIds) {
        if (leadingMoviesForPrefetch.isNotEmpty()) {
            onPrefetchHeroTmdb(leadingMoviesForPrefetch)
        }
    }

    LaunchedEffect(highlightedMovie?.profileId, highlightedMovie?.streamId) {
        val target = highlightedMovie ?: return@LaunchedEffect
        val key = "movie:${target.profileId}:${target.streamId}"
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

    val highlightedTmdb = highlightedMovie?.let {
        heroTmdbCache["movie:${it.profileId}:${it.streamId}"]
    }

    // Genuine widescreen backdrop ONLY (never stretch vertical poster as background)
    val resolvedBackdropUrl = remember(highlightedMovie, highlightedTmdb) {
        highlightedTmdb?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: highlightedMovie?.backdropUrl?.takeIf {
                it.isNotBlank() && it != highlightedMovie.posterUrl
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
    val leadingPreloadTargets = remember(leadingMovieIds, heroTmdbCache) {
        leadingMoviesForPrefetch.take(10).mapNotNull { m ->
            val cached = heroTmdbCache["movie:${m.profileId}:${m.streamId}"] ?: return@mapNotNull null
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
            awaitingFilteredFirstId = movies.firstOrNull()?.streamId ?: ""
            runCatching { listState.scrollToItem(0) }
            highlightedMovieId = movies.firstOrNull()?.streamId
        }
    }
    val currentFirstMovieId = movies.firstOrNull()?.streamId
    LaunchedEffect(currentFirstMovieId) {
        val pendingPrev = awaitingFilteredFirstId
        if (pendingPrev != null && currentFirstMovieId != null && currentFirstMovieId != pendingPrev) {
            awaitingFilteredFirstId = null
            runCatching { listState.scrollToItem(0) }
            highlightedMovieId = currentFirstMovieId
        }
    }

    LaunchedEffect(movies.size, scrollAnchor.lastFocusedItemId) {
        val targetId = scrollAnchor.lastFocusedItemId
        if (!hasRestoredFocus && movies.isNotEmpty()) {
            if (targetId != null && movies.any { it.streamId == targetId }) {
                highlightedMovieId = targetId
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
                highlightedMovieId ?: scrollAnchor.lastFocusedItemId
            )
        }
    }

    val isFilteredSingleView = favoritesOnly ||
        !selectedCategory.equals("Tutti", ignoreCase = true) ||
        searchQuery.isNotBlank() ||
        filterState.hasActiveFilters

    val uniqueRecentMovies = remember(recentMovies) {
        recentMovies.distinctBy { "${it.id}_${it.contentId}" }
    }

    val shelves = remember(movies, favoriteMovies, isFilteredSingleView, favoritesOnly, selectedCategory, searchQuery, filterState) {
        val uniqueMovies = movies.distinctBy { it.id }
        val uniqueFavorites = favoriteMovies.distinctBy { it.id }
        val filterKeyTag = "${filterState.sortOrder.name}_${filterState.yearFilter.name}_${filterState.ratingFilter.name}"
        buildList {
            if (!isFilteredSingleView) {
                if (uniqueFavorites.isNotEmpty()) {
                    add(VodShelfSection("shelf_my_list", "La mia lista", uniqueFavorites))
                }
                val grouped = uniqueMovies.groupBy { it.categoryName.ifBlank { "Film" } }
                grouped.entries.forEachIndexed { idx, (catName, catItems) ->
                    add(VodShelfSection("shelf_cat_${idx}_${catName.hashCode()}", catName, catItems))
                }
            } else if (uniqueMovies.isNotEmpty()) {
                val heading = when {
                    searchQuery.isNotBlank() -> "Risultati per \"$searchQuery\""
                    favoritesOnly -> "La mia lista · Preferiti"
                    else -> selectedCategory
                }
                if (uniqueMovies.size <= 24) {
                    add(VodShelfSection("shelf_filtered_${filterKeyTag}_0", heading, uniqueMovies))
                } else {
                    uniqueMovies.chunked(18).forEachIndexed { chunkIdx, chunk ->
                        val title = if (chunkIdx == 0) heading else "$heading · Parte ${chunkIdx + 1}"
                        add(VodShelfSection("shelf_filtered_${filterKeyTag}_$chunkIdx", title, chunk))
                    }
                }
            }
        }
    }

    // Bind restoredCardFocusRequester to AT MOST ONE shelf to avoid duplicate FocusRequester attachment
    val restoredTargetShelfKey = remember(shelves, scrollAnchor.lastFocusedItemId) {
        val targetId = scrollAnchor.lastFocusedItemId ?: return@remember null
        shelves.firstOrNull { shelf -> shelf.items.any { it.streamId == targetId } }?.key
    }

    val showRecentsShelf = !isFilteredSingleView && uniqueRecentMovies.isNotEmpty()
    val totalShelfListItems = shelves.size + if (showRecentsShelf) 1 else 0
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)

    // Bounded, throttled shelf-aware pagination trigger:
    // Only auto-loads when the user actually scrolls down to the final shelf (never on initial entry
    // when 1-2 categories fill the initial batch, preventing infinite SQLite/CursorWindow OOM loops).
    LaunchedEffect(listState, totalShelfListItems, movies.size, totalCount) {
        if (movies.isEmpty() || movies.size >= totalCount || movies.size >= 480 || totalShelfListItems < 3) {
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

    // On touch devices (smartphones/tablets), keep the top Title Preview in sync with vertical scrolling
    LaunchedEffect(listState, shelves, showRecentsShelf, isTv) {
        if (isTv || shelves.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstIdx ->
                val shelfIdx = if (showRecentsShelf) firstIdx - 1 else firstIdx
                val leadingMovie = shelves.getOrNull(shelfIdx)?.items?.firstOrNull()
                if (leadingMovie != null && leadingMovie.streamId != highlightedMovieId) {
                    highlightedMovieId = leadingMovie.streamId
                }
            }
    }

    val sourceLabel = profileName?.ifBlank { "Aether" } ?: "Aether"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("vod_showcase_root")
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
                sectionTitle = tr.navVod,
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
                testTagPrefix = "vod"
            )

            AnimatedVisibility(
                visible = isSearchVisible || searchQuery.isNotBlank(),
                enter = fadeIn(tween(110)) + expandVertically(tween(110)),
                exit = fadeOut(tween(80))
            ) {
                AetherInlineSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Scrivi per filtrare i film…",
                    resultsCount = totalCount,
                    autoFocus = isSearchVisible,
                    onClose = {
                        onClearSearch()
                        onCloseSearch()
                    },
                    onVoiceSearchClick = onVoiceSearchClick,
                    downFocusRequester = topBarDownTarget,
                    leftFocusRequester = leftFocusRequester,
                    inputTestTag = "vod_search_input",
                    modifier = Modifier.padding(
                        horizontal = if (isCompact) 14.dp else 20.dp,
                        vertical = 4.dp
                    )
                )
            }

            ActiveCatalogFilterBar(
                filterState = filterState,
                totalMatchingCount = totalCount,
                itemLabel = "film",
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

            if (movies.isEmpty()) {
                if (filterState.hasActiveFilters || searchQuery.isNotBlank() || favoritesOnly) {
                    EmptyStateView(
                        icon = AetherIcons.movies(false),
                        title = "Nessun Film Trovato",
                        subtitle = "Modifica i filtri, la ricerca o torna a tutti i film del catalogo.",
                        actionLabel = "Mostra Tutto",
                        onAction = {
                            onResetFilters()
                            onClearSearch()
                            onSelectAll()
                        }
                    )
                } else {
                    EmptyStateView(
                        icon = AetherIcons.movies(false),
                        title = "Nessun Film Disponibile",
                        subtitle = "Sincronizza un profilo Xtream Codes o una playlist M3U con contenuti VOD.",
                        actionLabel = "Sincronizza",
                        onAction = onSyncRequest
                    )
                }
            } else {
                // Hide the tall hero metadata block while actively filtering by search text
                // so ONLY the live-filtered Film results appear immediately below the search bar.
                if (searchQuery.isBlank()) {
                    highlightedMovie?.let { movie ->
                        val tmdb = highlightedTmdb
                        val heroRating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: movie.rating
                        val heroYear = tmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: movie.releaseYear
                        val heroGenres = tmdb?.genres?.takeIf { it.isNotEmpty() }?.take(3)?.joinToString(" · ")
                            ?: movie.genre.ifBlank { movie.categoryName }
                        val heroPlot = tmdb?.overview?.takeIf { it.isNotBlank() }
                            ?: movie.plot.ifBlank {
                                "Seleziona OK per aprire dettagli, trailer e riproduzione immediata."
                            }
                        val runtimeLabel = tmdb?.runtimeMinutes?.takeIf { it > 0 }?.let { mins ->
                            val h = mins / 60
                            val m = mins % 60
                            if (h > 0) "${h}h ${m}m" else "${m}m"
                        } ?: tmdb?.certification.orEmpty()
                        val castLine = buildList {
                            tmdb?.director?.takeIf { it.isNotBlank() }?.let { add("Regia: $it") }
                            tmdb?.cast?.take(3)?.map { it.name }?.takeIf { it.isNotEmpty() }?.let {
                                add("Cast: ${it.joinToString(", ")}")
                            }
                        }.joinToString("  ·  ")

                        CinematicHeroMetadataBlock(
                            hero = CinematicHeroContent(
                                title = movie.title,
                                officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                                backdropUrl = resolvedBackdropUrl,
                                rating = heroRating,
                                releaseYear = heroYear,
                                genreOrCategory = heroGenres,
                                sourceLine = "$sourceLabel · ${movie.categoryName}",
                                plot = heroPlot,
                                posterUrl = tmdb?.posterUrl?.takeIf { it.isNotBlank() } ?: movie.posterUrl,
                                runtimeLabel = runtimeLabel,
                                castLine = castLine,
                                isFavorite = movie.isFavorite
                            ),
                            isCompact = isCompact,
                            tightVertical = isTightVertical,
                            extraCompact = extraCompactHero,
                            onOpenPreview = {
                                onSaveScrollAnchor(
                                    listState.firstVisibleItemIndex,
                                    listState.firstVisibleItemScrollOffset,
                                    movie.streamId
                                )
                                onOpenMovie(movie)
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
                            .testTag("vod_movies_grid"),
                        contentPadding = PaddingValues(top = 4.dp, bottom = if (isCompact) 104.dp else 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (showRecentsShelf) {
                            item(key = "vod_shelf_continue_watching", contentType = "vod_continue_shelf") {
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
                                            text = "${uniqueRecentMovies.size}",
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
                                                .testTag("vod_recents_row"),
                                            contentPadding = PaddingValues(
                                                horizontal = if (isCompact) 16.dp else 20.dp,
                                                vertical = 8.dp
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            itemsIndexed(
                                                items = uniqueRecentMovies,
                                                key = { _, h -> "vod_recent_${h.id}_${h.contentId}" },
                                                contentType = { _, _ -> "vod_continue_card" }
                                            ) { idx, historyItem ->
                                                ContinueWatchingHistoryCard(
                                                    item = historyItem,
                                                    cardWidth = continueCardWidth,
                                                    onFocused = {
                                                        if (movies.any { it.streamId == historyItem.contentId }) {
                                                            highlightedMovieId = historyItem.contentId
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
                                                        .testTag("vod_recent_card_${historyItem.contentId}")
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
                            contentType = { _, _ -> "vod_poster_shelf" }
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
                                            key = { _, movie -> "${shelf.key}_${movie.id}" },
                                            contentType = { _, _ -> "vod_poster_card" }
                                        ) { itemIndex, movie ->
                                            val isRestoredTarget =
                                                shelf.key == restoredTargetShelfKey && movie.streamId == scrollAnchor.lastFocusedItemId
                                            val cardTmdb = heroTmdbCache["movie:${movie.profileId}:${movie.streamId}"]
                                            val cardBackdrop = cardTmdb?.backdropUrl?.takeIf { it.isNotBlank() }
                                                ?: movie.backdropUrl
                                            val cardRating = cardTmdb?.voteAverage?.takeIf { it > 0.0 } ?: movie.rating
                                            val cardYear = cardTmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: movie.releaseYear
                                            val cardSubtitle = listOf(
                                                cardYear,
                                                cardTmdb?.genres?.firstOrNull().orEmpty().ifBlank { movie.genre.ifBlank { movie.categoryName } }
                                            ).filter { it.isNotBlank() }.joinToString(" · ")
                                            CinematicPosterCard(
                                                title = movie.title,
                                                posterUrl = movie.posterUrl,
                                                sourceBadge = sourceLabel,
                                                isFavorite = movie.isFavorite,
                                                cardWidth = cardWidth,
                                                cardHeight = cardHeight,
                                                backdropUrl = cardBackdrop,
                                                officialLogoUrl = cardTmdb?.officialLogoUrl.orEmpty(),
                                                subtitle = cardSubtitle,
                                                rating = cardRating,
                                                expandOnFocus = true,
                                                onFocused = {
                                                    highlightedMovieId = movie.streamId
                                                    onRequestHeroTmdb(movie)
                                                },
                                                onClick = {
                                                    highlightedMovieId = movie.streamId
                                                    onSaveScrollAnchor(
                                                        listState.firstVisibleItemIndex,
                                                        listState.firstVisibleItemScrollOffset,
                                                        movie.streamId
                                                    )
                                                    onOpenMovie(movie)
                                                },
                                                onLongClick = { onToggleFavorite(movie) },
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
                                                    .testTag("vod_card_${movie.streamId}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (totalCount > movies.size) {
                            item(key = "vod_pagination_footer", contentType = "pagination_footer") {
                                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                    LazyPaginationFooter(
                                        loadedCount = movies.size,
                                        totalCount = totalCount,
                                        itemLabel = "film",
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
