package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.MediaContentType
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.WatchHistoryItem
import com.example.ui.components.AetherAsyncImage
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EpgProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.rememberAetherLazyListState
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.components.rememberIsTv
import com.example.ui.theme.AetherFrostedLogoPlate
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoSubtle
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite

private enum class FavoritesFilter(val label: String) {
    ALL("Tutti"),
    CHANNELS("Canali"),
    MOVIES("Film"),
    SERIES("Serie TV")
}

private fun Modifier.edgeLeftToSidebar(
    enabled: Boolean,
    leftFocusRequester: FocusRequester
): Modifier {
    if (!enabled || leftFocusRequester == FocusRequester.Default) return this
    return this
        .focusProperties { left = leftFocusRequester }
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                runCatching { leftFocusRequester.requestFocus() }
                true
            } else {
                false
            }
        }
}

@Composable
fun FavoritesTab(
    favoriteChannels: List<Channel>,
    favoriteMovies: List<VodMovie>,
    favoriteSeries: List<TvSeries>,
    profileName: String?,
    onPlayChannel: (Channel) -> Unit,
    onOpenMovie: (VodMovie) -> Unit,
    onOpenSeries: (TvSeries) -> Unit,
    onToggleChannelFavorite: (Channel) -> Unit,
    onToggleMovieFavorite: (VodMovie) -> Unit,
    onToggleSeriesFavorite: (TvSeries) -> Unit,
    heroTmdbCache: Map<String, TmdbEnrichedDetails> = emptyMap(),
    onRequestHeroMovieTmdb: (VodMovie) -> Unit = {},
    onRequestHeroSeriesTmdb: (TvSeries) -> Unit = {},
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    leftFocusRequester: FocusRequester = FocusRequester.Default
) {
    var selectedFilter by remember { mutableStateOf(FavoritesFilter.ALL) }
    val totalFavorites = favoriteChannels.size + favoriteMovies.size + favoriteSeries.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .focusGroup()
            .testTag("favorites_tab_root")
    ) {
        Text(
            text = "La mia lista",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = AetherWhite
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "$totalFavorites elementi salvati",
            style = MaterialTheme.typography.bodyMedium,
            color = AetherTextSecondary
        )
        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(FavoritesFilter.entries) { filter ->
                AetherTvFilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = filter.label,
                    modifier = Modifier
                        .then(if (filter == FavoritesFilter.ALL) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                        .edgeLeftToSidebar(filter == FavoritesFilter.ALL, leftFocusRequester)
                        .testTag("favorites_filter_${filter.name}")
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val showChannels = (selectedFilter == FavoritesFilter.ALL || selectedFilter == FavoritesFilter.CHANNELS) && favoriteChannels.isNotEmpty()
        val showMovies = (selectedFilter == FavoritesFilter.ALL || selectedFilter == FavoritesFilter.MOVIES) && favoriteMovies.isNotEmpty()
        val showSeries = (selectedFilter == FavoritesFilter.ALL || selectedFilter == FavoritesFilter.SERIES) && favoriteSeries.isNotEmpty()

        if (!showChannels && !showMovies && !showSeries) {
            EmptyStateView(
                icon = AetherIcons.favorites(false),
                title = "Nessun Preferito",
                subtitle = "Aggiungi canali, film o serie TV ai preferiti per ritrovarli subito in questa sezione."
            )
        } else {
            val isTvFav = rememberIsTv()
            val favListState = rememberAetherLazyListState()
            val distinctFavoriteChannels = remember(favoriteChannels) { favoriteChannels.distinctBy { it.id } }
            TvSmoothScrollContainer(pivotFraction = 0.16f) {
                LazyColumn(
                    state = favListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    contentPadding = PaddingValues(bottom = if (isTvFav) 28.dp else 104.dp)
                ) {
                if (showChannels) {
                    item(key = "fav_channels_shelf", contentType = "favorites_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Canali preferiti · ${favoriteChannels.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
                            )
                            LazyRow(
                                state = rememberAetherLazyListState(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(
                                    items = distinctFavoriteChannels,
                                    key = { _, ch -> "fav_ch_${ch.id}" },
                                    contentType = { _, _ -> "fav_channel_card" }
                                ) { idx, channel ->
                                    GlassCard(
                                        onClick = { onPlayChannel(channel) },
                                        onLongClick = { onToggleChannelFavorite(channel) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .width(232.dp)
                                            .edgeLeftToSidebar(idx == 0, leftFocusRequester)
                                            .testTag("fav_channel_${channel.streamId}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AetherAsyncImage(
                                                url = channel.logoUrl,
                                                contentDescription = channel.name,
                                                widthPx = 120,
                                                heightPx = 120,
                                                fallbackIcon = AetherIcons.liveTv(true),
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(AetherSurfaceElevated),
                                                imageModifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(6.dp),
                                                fallbackTint = AetherTeal,
                                                fallbackIconSize = 22.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = channel.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AetherWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = channel.categoryName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AetherTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = AetherIcons.favorites(true),
                                                contentDescription = "Preferito",
                                                tint = AetherTeal,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showMovies) {
                    item(key = "fav_movies_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Film preferiti · ${favoriteMovies.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
                            )
                            TvSmoothScrollContainer(pivotFraction = 0.22f) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(
                                        items = favoriteMovies.distinctBy { it.id },
                                        key = { _, m -> "fav_vod_${m.id}" }
                                    ) { idx, movie ->
                                        val cardTmdb = heroTmdbCache["movie:${movie.profileId}:${movie.streamId}"]
                                        CinematicPosterCard(
                                            title = movie.title,
                                            posterUrl = movie.posterUrl,
                                            sourceBadge = profileName ?: "Aether",
                                            isFavorite = movie.isFavorite,
                                            backdropUrl = cardTmdb?.backdropUrl?.takeIf { it.isNotBlank() } ?: movie.backdropUrl,
                                            officialLogoUrl = cardTmdb?.officialLogoUrl.orEmpty(),
                                            subtitle = listOf(
                                                cardTmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: movie.releaseYear,
                                                cardTmdb?.genres?.firstOrNull().orEmpty().ifBlank { movie.genre }
                                            ).filter { it.isNotBlank() }.joinToString(" · "),
                                            rating = cardTmdb?.voteAverage?.takeIf { it > 0.0 } ?: movie.rating,
                                            onClick = { onOpenMovie(movie) },
                                            onLongClick = { onToggleMovieFavorite(movie) },
                                            onFocused = { onRequestHeroMovieTmdb(movie) },
                                            modifier = Modifier
                                                .edgeLeftToSidebar(idx == 0, leftFocusRequester)
                                                .testTag("fav_movie_${movie.streamId}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showSeries) {
                    item(key = "fav_series_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Serie TV preferite · ${favoriteSeries.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
                            )
                            TvSmoothScrollContainer(pivotFraction = 0.22f) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(
                                        items = favoriteSeries.distinctBy { it.id },
                                        key = { _, s -> "fav_ser_${s.id}" }
                                    ) { idx, series ->
                                        val cardTmdb = heroTmdbCache["tv:${series.profileId}:${series.seriesId}"]
                                        CinematicPosterCard(
                                            title = series.title,
                                            posterUrl = series.coverUrl,
                                            sourceBadge = profileName ?: "Aether",
                                            isFavorite = series.isFavorite,
                                            backdropUrl = cardTmdb?.backdropUrl?.takeIf { it.isNotBlank() } ?: series.backdropUrl,
                                            officialLogoUrl = cardTmdb?.officialLogoUrl.orEmpty(),
                                            subtitle = listOf(
                                                cardTmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: series.releaseYear,
                                                cardTmdb?.genres?.firstOrNull().orEmpty().ifBlank { series.genre }
                                            ).filter { it.isNotBlank() }.joinToString(" · "),
                                            rating = cardTmdb?.voteAverage?.takeIf { it > 0.0 } ?: series.rating,
                                            onClick = { onOpenSeries(series) },
                                            onLongClick = { onToggleSeriesFavorite(series) },
                                            onFocused = { onRequestHeroSeriesTmdb(series) },
                                            modifier = Modifier
                                                .edgeLeftToSidebar(idx == 0, leftFocusRequester)
                                                .testTag("fav_series_${series.seriesId}")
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
    }
}

private enum class RecentsFilter(val label: String) {
    ALL("Tutti"),
    MOVIES("Film"),
    SERIES("Serie TV"),
    LIVE("Canali Live")
}

@Composable
fun RecentsTab(
    watchHistory: List<WatchHistoryItem>,
    onResumeHistory: (WatchHistoryItem) -> Unit,
    onRemoveHistoryItem: ((WatchHistoryItem) -> Unit)? = null,
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    leftFocusRequester: FocusRequester = FocusRequester.Default
) {
    var selectedFilter by remember { mutableStateOf(RecentsFilter.ALL) }
    val filteredHistory = remember(watchHistory, selectedFilter) {
        when (selectedFilter) {
            RecentsFilter.ALL -> watchHistory
            RecentsFilter.MOVIES -> watchHistory.filter { it.contentType == MediaContentType.VOD }
            RecentsFilter.SERIES -> watchHistory.filter { it.contentType == MediaContentType.EPISODE }
            RecentsFilter.LIVE -> watchHistory.filter { it.contentType == MediaContentType.LIVE }
        }
    }
    val totalVisibleCount = filteredHistory.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .focusGroup()
            .testTag("recents_tab_root")
    ) {
        Text(
            text = "Visti di recente",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = AetherWhite
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (watchHistory.isEmpty()) {
                "La tua cronologia di visione apparirà qui"
            } else {
                "Riprendi film, serie TV e canali live · $totalVisibleCount elementi"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = AetherTextSecondary
        )
        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(RecentsFilter.entries) { filter ->
                AetherTvFilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = filter.label,
                    modifier = Modifier
                        .then(if (filter == RecentsFilter.ALL && totalVisibleCount == 0) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                        .edgeLeftToSidebar(filter == RecentsFilter.ALL, leftFocusRequester)
                        .testTag("recents_filter_${filter.name}")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (totalVisibleCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .edgeLeftToSidebar(true, leftFocusRequester)
                    .focusable()
            ) {
                EmptyStateView(
                    icon = AetherIcons.recents(false),
                    title = "Nessuna visione recente",
                    subtitle = "Appena inizi un film, una puntata o un canale live, il progresso verrà salvato automaticamente qui."
                )
            }
        } else {
            val isTvRecents = rememberIsTv()
            TvSmoothScrollContainer(pivotFraction = 0.22f) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = if (isTvRecents) 28.dp else 104.dp)
                ) {
                    items(
                        items = filteredHistory.distinctBy { "${it.profileId}_${it.viewerProfileId}_${it.contentType.name}_${it.contentId}" },
                        key = { "${it.profileId}_${it.viewerProfileId}_${it.contentType.name}_${it.contentId}" }
                    ) { item ->
                        val isFirst = filteredHistory.firstOrNull() == item
                        val badgeLabel = when (item.contentType) {
                            MediaContentType.LIVE -> "LIVE"
                            MediaContentType.VOD -> "FILM"
                            MediaContentType.EPISODE -> "SERIE TV"
                        }
                        val progressSummary = remember(item.positionMs, item.durationMs, item.contentType) {
                            formatWatchProgressSummary(item)
                        }
                        GlassCard(
                            onClick = { onResumeHistory(item) },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isFirst) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                .edgeLeftToSidebar(true, leftFocusRequester)
                                .testTag("recent_item_${item.contentId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AetherSurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item.posterUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = rememberBoundedImageRequest(item.posterUrl, 200, 140),
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = AetherIcons.play,
                                            contentDescription = null,
                                            tint = AetherTeal,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (item.contentType == MediaContentType.LIVE) AetherLiveRed.copy(alpha = 0.22f) else AetherSurfaceElevated)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (item.contentType == MediaContentType.LIVE) AetherLiveRed else AetherTeal
                                            )
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AetherWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (item.subtitle.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AetherTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (item.contentType != MediaContentType.LIVE) {
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = progressSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AetherTeal
                                            )
                                            if (item.durationMs > 0L) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    EpgProgressBar(progress = item.progressFraction.coerceIn(0.03f, 1f))
                                                }
                                            }
                                        }
                                    }
                                }

                                if (onRemoveHistoryItem != null) {
                                    AetherTvIconButton(
                                        onClick = { onRemoveHistoryItem(item) },
                                        containerColor = Color.Transparent,
                                        modifier = Modifier.testTag("recent_remove_${item.contentId}")
                                    ) {
                                        Icon(
                                            imageVector = AetherIcons.delete,
                                            contentDescription = "Rimuovi dai recenti",
                                            tint = AetherTextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(AetherTealSubtle)
                                        .border(1.dp, AetherTeal.copy(alpha = 0.55f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AetherIcons.play,
                                        contentDescription = "Riprendi",
                                        tint = AetherTeal,
                                        modifier = Modifier.size(18.dp)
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
