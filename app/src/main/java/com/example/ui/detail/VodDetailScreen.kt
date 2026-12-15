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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.domain.model.TmdbEnrichedDetails
import com.example.player.ExternalPlayerLauncher
import com.example.ui.theme.AetherTeal
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.home.HomeViewModel
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import kotlinx.coroutines.launch

@Composable
fun VodDetailScreen(
    streamId: String,
    viewModel: HomeViewModel,
    onBack: () -> Unit,
    onPlayMovie: (ActiveMediaDescriptor) -> Unit,
    onOpenVodDetail: (String) -> Unit = {},
    onOpenSeriesDetail: (String) -> Unit = {},
    onSelectGenre: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTv = rememberIsTv()
    val overscanPadding = rememberTvOverscanPadding()
    val movieFlow = remember(streamId) { viewModel.observeMovieDetail(streamId) }
    val movie by movieFlow.collectAsStateWithLifecycle(initialValue = null)
    val vodProgressFlow = remember(streamId) { viewModel.observeVodProgress(streamId) }
    val vodProgress by vodProgressFlow.collectAsStateWithLifecycle(initialValue = null)
    val allMovies by viewModel.filteredMovies.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playButtonFocusRequester = remember { FocusRequester() }

    var tmdbDetails by remember(streamId) { mutableStateOf<TmdbEnrichedDetails?>(null) }
    var showTrailerModal by remember { mutableStateOf(false) }
    var activeActorState by remember { mutableStateOf<ActorLibraryMatches?>(null) }
    var activeTabIndex by remember(streamId) { mutableIntStateOf(0) }

    LaunchedEffect(streamId) {
        viewModel.loadMovieDetailsIfNeeded(streamId)
    }

    LaunchedEffect(movie?.streamId, movie?.tmdbId, movie?.detailsLoaded, settings.tmdbApiKey) {
        val current = movie ?: return@LaunchedEffect
        tmdbDetails = viewModel.loadTmdbForMovie(current)
    }

    LaunchedEffect(movie?.streamId) {
        if (movie != null) {
            runCatching { playButtonFocusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherVoid)
    ) {
        val isWide = maxWidth >= 680.dp || isTv
        val horizontalPad = if (isWide) 28.dp else 18.dp
        val current = movie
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
                    Text("Caricamento dettagli film…", color = AetherTextSecondary)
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
            ?: current.backdropUrl.takeIf { it.isNotBlank() && it != current.posterUrl }
            ?: current.posterUrl
        val displayPoster = tmdb?.posterUrl?.ifBlank { current.posterUrl } ?: current.posterUrl
        val displayRating = tmdb?.voteAverage?.takeIf { it > 0.0 } ?: current.rating
        val displayYear = tmdb?.releaseYear?.ifBlank { current.releaseYear } ?: current.releaseYear
        val displayRuntime = tmdb?.runtimeMinutes?.takeIf { it > 0 } ?: current.durationMinutes
        val displayGenres = remember(tmdb?.genres, current.genre) {
            val fromTmdb = tmdb?.genres.orEmpty()
            if (fromTmdb.isNotEmpty()) fromTmdb
            else current.genre.split(",", "/", "•").map { it.trim() }.filter { it.isNotEmpty() }
        }
        val displayOverview = tmdb?.overview?.ifBlank { current.plot } ?: current.plot
        val displayDirector = tmdb?.director?.ifBlank { current.director } ?: current.director
        val trailerKey = tmdb?.trailerYoutubeKey?.ifBlank { current.trailerYoutubeId } ?: current.trailerYoutubeId
        val audioSubInfo = tmdb?.audioSubtitleInfo.orEmpty().ifBlank {
            sanitized.detectedTags.joinToString(" • ")
        }
        val castNamesInline = remember(tmdb?.cast, current.cast) {
            tmdb?.cast.orEmpty().take(4).joinToString(", ") { it.name }.ifBlank { current.cast }
        }
        val similarMovies = remember(allMovies, current.streamId, current.categoryName) {
            allMovies.filter {
                it.streamId != current.streamId &&
                    (it.categoryName.equals(current.categoryName, ignoreCase = true) || current.categoryName.isBlank())
            }.take(12)
        }

        fun playCurrentMovie() {
            onPlayMovie(
                ActiveMediaDescriptor(
                    profileId = current.profileId,
                    contentType = MediaContentType.VOD,
                    contentId = current.streamId,
                    title = displayTitle,
                    subtitle = displayGenres.joinToString(" • ").ifBlank { current.categoryName },
                    streamUrl = current.streamUrl,
                    posterUrl = displayPoster,
                    customUserAgent = current.customUserAgent,
                    categoryName = current.categoryName,
                    backdropUrl = displayBackdrop,
                    officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                    overview = displayOverview,
                    releaseYear = displayYear,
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
                // 1. Adaptive Cinema Hero Header (2-column stage on TV/tablet, compact vertical on mobile)
                item(key = "vod_hero") {
                    TmdbHeroHeader(
                        title = displayTitle,
                        officialLogoUrl = tmdb?.officialLogoUrl.orEmpty(),
                        backdropUrl = displayBackdrop,
                        tagline = tmdb?.tagline.orEmpty(),
                        rating = displayRating,
                        releaseYear = displayYear,
                        runtimeMinutes = displayRuntime,
                        numberOfSeasons = 0,
                        certification = tmdb?.certification.orEmpty(),
                        genres = displayGenres,
                        audioSubtitleInfo = audioSubInfo,
                        isTmdbEnriched = tmdb != null,
                        backTestTag = "vod_back_button",
                        onBack = onBack,
                        onGenreClick = { genre ->
                            viewModel.filterByGenreQuery(genre)
                            onSelectGenre(genre)
                        },
                        posterUrl = displayPoster,
                        isWide = isWide,
                        renderOwnBackdrop = false
                    )
                }

                // 2. Concise Synopsis + Key Credits (directly above actions on TV for instant scanning)
                item(key = "vod_synopsis") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(if (isWide) 0.74f else 1f)
                            .padding(horizontal = horizontalPad, vertical = if (isWide) 6.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayOverview.ifBlank { "Nessuna sinossi disponibile per questo titolo." },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = if (isWide) 14.sp else 14.sp,
                                lineHeight = 20.sp
                            ),
                            color = Color(0xFFE0E0EC),
                            maxLines = if (isWide) 3 else 5,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (castNamesInline.isNotBlank() || displayDirector.isNotBlank()) {
                            val creditsLine = buildAnnotatedString {
                                if (displayDirector.isNotBlank()) {
                                    withStyle(SpanStyle(color = AetherWhite, fontWeight = FontWeight.Bold)) {
                                        append("Regia ")
                                    }
                                    withStyle(SpanStyle(color = AetherTextSecondary)) {
                                        append(displayDirector)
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

                // 3. Adaptive Action Row (single horizontal pill row on TV/wide, full CTA + icons on mobile)
                item(key = "vod_actions") {
                    val savedPositionMs = vodProgress?.positionMs ?: 0L
                    val hasResumeProgress = savedPositionMs >= 1_000L
                    val playLabel = if (hasResumeProgress) {
                        "Riprendi da ${formatResumeTimestamp(savedPositionMs)}"
                    } else {
                        "Guarda ora"
                    }

                    Spacer(modifier = Modifier.height(if (isWide) 10.dp else 6.dp))
                    TmdbTranslucentActionBar(
                        playLabel = playLabel,
                        isFavorite = current.isFavorite,
                        hasTrailer = trailerKey.isNotBlank(),
                        playButtonFocusRequester = playButtonFocusRequester,
                        playTestTag = "vod_play_button",
                        trailerTestTag = "vod_trailer_button",
                        favoriteTestTag = "vod_favorite_button",
                        externalTestTag = "vod_external_button",
                        hasProgress = hasResumeProgress,
                        resetProgressTestTag = "vod_reset_progress_button",
                        onPlay = { playCurrentMovie() },
                        onWatchTrailer = { showTrailerModal = true },
                        onToggleFavorite = { viewModel.toggleVodFavorite(current) },
                        onResetProgress = { viewModel.resetVodProgress(current.streamId) },
                        onExternalPlayer = {
                            ExternalPlayerLauncher.launchSystemChooser(
                                context,
                                current.streamUrl,
                                displayTitle,
                                current.customUserAgent.ifBlank { settings.defaultUserAgent }
                            )
                        },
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

                // 4. Pill Section Switcher: Dettagli | Simili
                item(key = "vod_tabs") {
                    Spacer(modifier = Modifier.height(22.dp))
                    DetailSectionTabBar(
                        tabs = listOf("Cast e Dettagli", "Simili"),
                        selectedIndex = activeTabIndex,
                        onSelectTab = { activeTabIndex = it },
                        testTagPrefix = "vod_detail_tab",
                        onLeftBack = onBack,
                        horizontalPadding = horizontalPad
                    )
                }

                if (activeTabIndex == 0) {
                    if (tmdb != null && tmdb.cast.isNotEmpty()) {
                        item(key = "vod_cast") {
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

                    item(key = "vod_info_card") {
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
                                        append("$displayTitle · ${current.categoryName.ifBlank { "Film" }}")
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
                } else {
                    item(key = "vod_similar") {
                        Spacer(modifier = Modifier.height(16.dp))
                        if (similarMovies.isEmpty()) {
                            Text(
                                text = "Nessun film simile trovato nella playlist.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AetherTextSecondary,
                                modifier = Modifier.padding(horizontal = horizontalPad, vertical = 12.dp)
                            )
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(similarMovies, key = { _, sim -> sim.streamId }) { idx, sim ->
                                    SimilarBackdropCard(
                                        title = sim.title,
                                        imageUrl = sim.backdropUrl.ifBlank { sim.posterUrl },
                                        badge = "Film",
                                        onClick = { onOpenVodDetail(sim.streamId) },
                                        onLeftBack = if (idx == 0) onBack else null
                                    )
                                }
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
                    if (selectedStreamId != current.streamId) {
                        onOpenVodDetail(selectedStreamId)
                    }
                },
                onSelectSeries = { selectedSeriesId ->
                    activeActorState = null
                    onOpenSeriesDetail(selectedSeriesId)
                }
            )
        }
    }
}
