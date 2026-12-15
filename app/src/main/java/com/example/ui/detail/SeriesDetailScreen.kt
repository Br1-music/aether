package com.example.ui.detail

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.tmdb.XtreamTitleSanitizer
import com.example.domain.model.ActorLibraryMatches
import com.example.domain.model.MediaContentType
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TmdbEpisodeMetadata
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.home.HomeViewModel
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import kotlinx.coroutines.launch

@Composable
fun SeriesDetailScreen(
    seriesId: String,
    viewModel: HomeViewModel,
    onBack: () -> Unit,
    onPlayEpisode: (ActiveMediaDescriptor) -> Unit,
    onOpenVodDetail: (String) -> Unit = {},
    onOpenSeriesDetail: (String) -> Unit = {},
    onSelectGenre: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTv = rememberIsTv()
    val overscanPadding = rememberTvOverscanPadding()
    val seriesFlow = remember(seriesId) { viewModel.observeSeriesDetail(seriesId) }
    val episodesFlow = remember(seriesId) { viewModel.observeEpisodes(seriesId) }
    val latestHistoryFlow = remember(seriesId) { viewModel.observeLatestSeriesHistory(seriesId) }

    val series by seriesFlow.collectAsStateWithLifecycle(initialValue = null)
    val episodes by episodesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val latestHistory by latestHistoryFlow.collectAsStateWithLifecycle(initialValue = null)
    val allSeries by viewModel.filteredSeries.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playButtonFocusRequester = remember { FocusRequester() }

    var tmdbDetails by remember(seriesId) { mutableStateOf<TmdbEnrichedDetails?>(null) }
    var tmdbSeasonEpisodes by remember(seriesId) { mutableStateOf<Map<Int, TmdbEpisodeMetadata>>(emptyMap()) }
    var showTrailerModal by remember { mutableStateOf(false) }
    var activeActorState by remember { mutableStateOf<ActorLibraryMatches?>(null) }
    var activeTabIndex by remember(seriesId) { mutableIntStateOf(0) }

    LaunchedEffect(seriesId) {
        viewModel.loadSeriesDetails(seriesId)
    }

    LaunchedEffect(series?.seriesId, series?.tmdbId, series?.detailsLoaded, settings.tmdbApiKey) {
        val current = series ?: return@LaunchedEffect
        tmdbDetails = viewModel.loadTmdbForSeries(current)
    }

    LaunchedEffect(series?.seriesId) {
        if (series != null) {
            runCatching { playButtonFocusRequester.requestFocus() }
        }
    }

    val seasons = remember(episodes) {
        episodes.map { it.seasonNumber }.distinct().sorted()
    }
    var selectedSeason by remember { mutableIntStateOf(1) }

    LaunchedEffect(seasons) {
        if (seasons.isNotEmpty() && selectedSeason !in seasons) {
            selectedSeason = seasons.first()
        }
    }

    LaunchedEffect(tmdbDetails?.tmdbId, selectedSeason) {
        val tmdbId = tmdbDetails?.tmdbId ?: 0
        tmdbSeasonEpisodes = if (tmdbId > 0) {
            viewModel.loadTmdbSeasonMetadata(tmdbId, selectedSeason)
        } else {
            emptyMap()
        }
    }

    val seasonEpisodes = remember(episodes, selectedSeason, tmdbSeasonEpisodes) {
        val rawSeason = episodes.filter { it.seasonNumber == selectedSeason }
        viewModel.mergeEpisodesWithTmdb(rawSeason, tmdbSeasonEpisodes)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherVoid)
    ) {
        val isWide = maxWidth >= 680.dp || isTv
        val horizontalPad = if (isWide) 28.dp else 18.dp
        val current = series
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(overscanPadding)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    com.example.ui.components.AetherCircularWavyProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        color = AetherTeal
                    )
                    Text("Caricamento serie TV…", color = AetherTextSecondary)
                }
            }
            return@BoxWithConstraints
        }

        val tmdb = tmdbDetails
        val sanitized = remember(current.title, current.releaseYear) {
            XtreamTitleSanitizer.sanitize(current.title, current.releaseYear)
        }
        val displayTitle = tmdb?.title?.ifBlank { sanitized.cleanTitle } ?: current.title
        val displayBackdrop = tmdb?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: current.backdropUrl.takeIf { it.isNotBlank() && it != current.coverUrl }
            ?: current.coverUrl
        val displayCover = tmdb?.posterUrl?.ifBlank { current.coverUrl } ?: current.coverUrl
        val displayRating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: current.rating
        val displayYear = tmdb?.releaseYear?.ifBlank { current.releaseYear } ?: current.releaseYear
        val displaySeasonsCount = tmdb?.numberOfSeasons?.takeIf { it > 0 } ?: seasons.size
        val displayGenres = remember(tmdb?.genres, current.genre) {
            val fromTmdb = tmdb?.genres.orEmpty()
            if (fromTmdb.isNotEmpty()) fromTmdb
            else current.genre.split(",", "/", "•").map { it.trim() }.filter { it.isNotEmpty() }
        }
        val displayOverview = tmdb?.overview?.ifBlank { current.plot } ?: current.plot
        val displayCreator = tmdb?.director?.ifBlank { current.director } ?: current.director
        val trailerKey = tmdb?.trailerYoutubeKey?.ifBlank { current.trailerYoutubeId } ?: current.trailerYoutubeId
        val audioSubInfo = tmdb?.audioSubtitleInfo.orEmpty().ifBlank {
            sanitized.detectedTags.joinToString(" • ")
        }
        val castNamesInline = remember(tmdb?.cast) {
            tmdb?.cast.orEmpty().take(4).joinToString(", ") { it.name }
        }

        val similarSeries = remember(allSeries, current.seriesId, current.categoryName) {
            allSeries.filter {
                it.seriesId != current.seriesId &&
                    (it.categoryName.equals(current.categoryName, ignoreCase = true) || current.categoryName.isBlank())
            }.take(12)
        }

        val resumeEpisodeAndPosition = remember(episodes, latestHistory) {
            val hist = latestHistory
            val fromHistory = if (hist != null && hist.positionMs >= 1_000L) {
                val ep = episodes.firstOrNull { it.episodeId == hist.contentId }
                val completed = hist.durationMs > 0L && hist.positionMs.toFloat() / hist.durationMs.toFloat() >= 0.94f
                if (ep != null && !ep.isWatched && !completed) ep to hist.positionMs else null
            } else null

            fromHistory ?: episodes.firstOrNull { !it.isWatched && it.watchedPositionMs >= 1_000L }?.let { ep ->
                ep to ep.watchedPositionMs
            }
        }

        val nextPlayableEpisode = remember(episodes, seasonEpisodes, resumeEpisodeAndPosition) {
            resumeEpisodeAndPosition?.first
                ?: episodes.firstOrNull { !it.isWatched }
                ?: seasonEpisodes.firstOrNull()
                ?: episodes.firstOrNull()
        }

        val hasAnySeriesProgress = remember(episodes, latestHistory) {
            ((latestHistory?.positionMs ?: 0L) >= 1_000L) ||
                episodes.any { it.isWatched || it.watchedPositionMs >= 1_000L }
        }

        fun launchEpisode(episode: SeriesEpisode) {
            val epBadge = "S${episode.seasonNumber}E${episode.episodeNumber}"
            onPlayEpisode(
                ActiveMediaDescriptor(
                    profileId = episode.profileId,
                    contentType = MediaContentType.EPISODE,
                    contentId = episode.episodeId,
                    parentSeriesId = current.seriesId,
                    title = "$displayTitle • $epBadge",
                    subtitle = episode.title,
                    streamUrl = episode.streamUrl,
                    posterUrl = episode.thumbnailUrl.ifBlank { displayCover },
                    categoryName = displayGenres.joinToString(" • ").ifBlank { current.categoryName },
                    backdropUrl = displayBackdrop.ifBlank { episode.thumbnailUrl },
                    officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                    overview = episode.plot.ifBlank { displayOverview },
                    releaseYear = displayYear,
                    episodeBadge = epBadge,
                    seriesTitle = displayTitle,
                    tmdbId = tmdb?.tmdbId?.takeIf { it > 0 }?.toString() ?: current.tmdbId
                )
            )
        }

        // 100% Full-screen edge-to-edge ambient TMDB widescreen wallpaper behind scrollable content
        DetailAmbientBackdrop(
            backdropUrl = displayBackdrop,
            isWide = isWide,
            modifier = Modifier.fillMaxSize()
        )

        TvSmoothScrollContainer(pivotFraction = 0.22f) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(overscanPadding)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 44.dp)
            ) {
                // 1. Adaptive Cinema Hero Header (2-column stage on TV/wide, compact vertical on mobile)
                item(key = "hero_header") {
                    TmdbHeroHeader(
                        title = displayTitle,
                        officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                        backdropUrl = displayBackdrop,
                        tagline = tmdb?.tagline.orEmpty(),
                        rating = displayRating,
                        releaseYear = displayYear,
                        runtimeMinutes = tmdb?.runtimeMinutes ?: 0,
                        numberOfSeasons = displaySeasonsCount,
                        certification = tmdb?.certification.orEmpty(),
                        genres = displayGenres,
                        audioSubtitleInfo = audioSubInfo,
                        isTmdbEnriched = tmdb != null,
                        backTestTag = "series_back_button",
                        onBack = onBack,
                        onGenreClick = { genre ->
                            viewModel.filterByGenreQuery(genre)
                            onSelectGenre(genre)
                        },
                        posterUrl = displayCover,
                        isWide = isWide,
                        renderOwnBackdrop = false
                    )
                }

                // 2. Concise Synopsis + Key Credits
                if (displayOverview.isNotBlank() || castNamesInline.isNotBlank() || displayCreator.isNotBlank()) {
                    item(key = "synopsis") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(if (isWide) 0.74f else 1f)
                                .padding(horizontal = horizontalPad, vertical = if (isWide) 6.dp else 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (displayOverview.isNotBlank()) {
                                Text(
                                    text = displayOverview,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = Color(0xFFE0E0EC),
                                    maxLines = if (isWide) 3 else 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (castNamesInline.isNotBlank() || displayCreator.isNotBlank()) {
                                val creditsLine = buildAnnotatedString {
                                    if (displayCreator.isNotBlank()) {
                                        withStyle(SpanStyle(color = AetherWhite, fontWeight = FontWeight.Bold)) {
                                            append("Creata da ")
                                        }
                                        withStyle(SpanStyle(color = AetherTextSecondary)) {
                                            append(displayCreator)
                                        }
                                        if (castNamesInline.isNotBlank()) {
                                            withStyle(SpanStyle(color = AetherTextMuted)) {
                                                append("   •   ")
                                            }
                                        }
                                    }
                                    if (castNamesInline.isNotBlank()) {
                                        withStyle(SpanStyle(color = AetherWhite, fontWeight = FontWeight.Bold)) {
                                            append("Con ")
                                        }
                                        withStyle(SpanStyle(color = AetherTextSecondary)) {
                                            append(castNamesInline)
                                        }
                                    }
                                }
                                Text(
                                    text = creditsLine,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 3. Adaptive Action Row (single horizontal row on TV/wide, full CTA + icons on mobile)
                item(key = "action_bar") {
                    val playLabel = when {
                        resumeEpisodeAndPosition != null -> {
                            val (ep, posMs) = resumeEpisodeAndPosition
                            "Riprendi S${ep.seasonNumber}E${ep.episodeNumber} · ${formatResumeTimestamp(posMs)}"
                        }
                        nextPlayableEpisode != null -> {
                            "Guarda S${nextPlayableEpisode.seasonNumber} E${nextPlayableEpisode.episodeNumber}"
                        }
                        else -> "Guarda ora"
                    }

                    Spacer(modifier = Modifier.height(if (isWide) 10.dp else 6.dp))
                    TmdbTranslucentActionBar(
                        playLabel = playLabel,
                        isFavorite = current.isFavorite,
                        hasTrailer = trailerKey.isNotBlank(),
                        playButtonFocusRequester = playButtonFocusRequester,
                        playTestTag = "series_play_button",
                        trailerTestTag = "series_trailer_button",
                        favoriteTestTag = "series_favorite_button",
                        hasProgress = hasAnySeriesProgress,
                        resetProgressTestTag = "series_reset_progress_button",
                        onPlay = { nextPlayableEpisode?.let { launchEpisode(it) } },
                        onWatchTrailer = { showTrailerModal = true },
                        onToggleFavorite = { viewModel.toggleSeriesFavorite(current) },
                        onResetProgress = { viewModel.resetSeriesProgress(current.seriesId) },
                        onShare = if (!isTv) {
                            {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, displayTitle)
                                }
                                runCatching { context.startActivity(Intent.createChooser(sendIntent, displayTitle)) }
                            }
                        } else null,
                        onLeftBack = onBack,
                        compactHorizontalRow = isWide,
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )
                }

                // 4. Pill Section Switcher: Episodi | Simili | Dettagli
                item(key = "detail_tabs") {
                    Spacer(modifier = Modifier.height(22.dp))
                    DetailSectionTabBar(
                        tabs = listOf("Episodi", "Simili", "Cast e Dettagli"),
                        selectedIndex = activeTabIndex,
                        onSelectTab = { activeTabIndex = it },
                        testTagPrefix = "series_detail_tab",
                        onLeftBack = onBack,
                        horizontalPadding = horizontalPad
                    )
                }

                when (activeTabIndex) {
                    0 -> {
                        // Season selector pills + episode count badge
                        if (seasons.isNotEmpty()) {
                            item(key = "season_pills") {
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPad),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    LazyRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        itemsIndexed(seasons, key = { _, num -> num }) { idx, seasonNum ->
                                            AetherTvFilterChip(
                                                selected = selectedSeason == seasonNum,
                                                onClick = { selectedSeason = seasonNum },
                                                label = "Stagione $seasonNum",
                                                modifier = Modifier
                                                    .then(
                                                        if (idx == 0) {
                                                            Modifier.onPreviewKeyEvent { event ->
                                                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                                                    onBack()
                                                                    true
                                                                } else false
                                                            }
                                                        } else Modifier
                                                    )
                                                    .testTag("season_chip_$seasonNum")
                                            )
                                        }
                                    }
                                    if (seasonEpisodes.isNotEmpty()) {
                                        Text(
                                            text = "${seasonEpisodes.size} ep.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AetherTeal,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(start = 12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (seasonEpisodes.isEmpty()) {
                            item(key = "empty_episodes") {
                                Text(
                                    text = "Caricamento episodi in corso o nessun episodio disponibile.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AetherTextSecondary,
                                    modifier = Modifier.padding(horizontal = horizontalPad, vertical = 18.dp)
                                )
                            }
                        } else if (isWide) {
                            // TV / Tablet: sleek horizontal 16:9 Episode Carousel (effortless Left/Right remote navigation!)
                            item(key = "tv_episodes_shelf") {
                                Spacer(modifier = Modifier.height(14.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = horizontalPad),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(
                                        items = seasonEpisodes,
                                        key = { _, ep -> ep.episodeId }
                                    ) { idx, episode ->
                                        TmdbTvEpisodeCard(
                                            episode = episode,
                                            fallbackThumbnailUrl = displayBackdrop.ifBlank { displayCover },
                                            onPlay = { launchEpisode(episode) },
                                            onToggleWatched = { viewModel.toggleEpisodeWatched(episode) },
                                            onLeftBack = if (idx == 0) onBack else null
                                        )
                                    }
                                }
                            }
                        } else {
                            // Portrait Mobile: crisp vertical episode cards
                            item(key = "mobile_episodes_spacer") {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            items(seasonEpisodes, key = { it.episodeId }) { episode: SeriesEpisode ->
                                TmdbEnrichedEpisodeCard(
                                    episode = episode,
                                    fallbackThumbnailUrl = displayBackdrop.ifBlank { displayCover },
                                    onPlay = { launchEpisode(episode) },
                                    onToggleWatched = { viewModel.toggleEpisodeWatched(episode) },
                                    onLeftBack = onBack,
                                    modifier = Modifier.padding(horizontal = horizontalPad)
                                )
                            }
                        }
                    }

                    1 -> {
                        item(key = "similar_series") {
                            Spacer(modifier = Modifier.height(16.dp))
                            if (similarSeries.isEmpty()) {
                                Text(
                                    text = "Nessuna serie simile trovata nella playlist.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AetherTextSecondary,
                                    modifier = Modifier.padding(horizontal = horizontalPad, vertical = 12.dp)
                                )
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = horizontalPad),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(similarSeries, key = { _, sim -> sim.seriesId }) { idx, sim ->
                                        SimilarBackdropCard(
                                            title = sim.title,
                                            imageUrl = sim.backdropUrl.ifBlank { sim.coverUrl },
                                            badge = "Serie",
                                            onClick = { onOpenSeriesDetail(sim.seriesId) },
                                            onLeftBack = if (idx == 0) onBack else null
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (tmdb != null && tmdb.cast.isNotEmpty()) {
                            item(key = "cast_carousel") {
                                Spacer(modifier = Modifier.height(18.dp))
                                CastAndCrewCarousel(
                                    cast = tmdb.cast,
                                    onActorClick = { member ->
                                        activeActorState = ActorLibraryMatches(member = member, isLoading = true)
                                        scope.launch {
                                            activeActorState = viewModel.loadActorLibraryMatches(member)
                                        }
                                    },
                                    onLeftBack = onBack,
                                    horizontalPadding = horizontalPad
                                )
                            }
                        }

                        item(key = "details_metadata") {
                            Spacer(modifier = Modifier.height(18.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPad, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (displayGenres.isNotEmpty()) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(color = AetherWhite, fontWeight = FontWeight.Bold)) {
                                                append("Generi  ")
                                            }
                                            withStyle(SpanStyle(color = AetherTextSecondary)) {
                                                append(displayGenres.joinToString(", "))
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
                                    )
                                }
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = AetherWhite, fontWeight = FontWeight.Bold)) {
                                            append("Nella playlist  ")
                                        }
                                        withStyle(SpanStyle(color = AetherTextSecondary)) {
                                            append("$displayTitle · ${current.categoryName.ifBlank { "Serie TV" }}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
                                )
                                Text(
                                    text = "Dati e immagini da TMDB. Questo prodotto usa le API di TMDB ma non è approvato né certificato da TMDB.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = AetherTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTrailerModal && trailerKey.isNotBlank()) {
            EmbeddedTrailerModal(
                title = displayTitle,
                youtubeKey = trailerKey,
                onDismiss = { showTrailerModal = false }
            )
        }

        activeActorState?.let { actorState ->
            ActorDetailModal(
                state = actorState,
                onDismiss = { activeActorState = null },
                onSelectMovie = { selectedStreamId ->
                    activeActorState = null
                    onOpenVodDetail(selectedStreamId)
                },
                onSelectSeries = { selectedSeriesId ->
                    activeActorState = null
                    if (selectedSeriesId != current.seriesId) {
                        onOpenSeriesDetail(selectedSeriesId)
                    }
                }
            )
        }
    }
}
