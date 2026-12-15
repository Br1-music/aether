package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.ui.components.AetherIcons
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonBorderRest
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherButtonRest
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite

private val SearchChannelCardShape = RoundedCornerShape(16.dp)

/**
 * Pure inline unified search results shown directly inside the Home screen as the user types,
 * with ZERO popups, dialogs, or overlays.
 */
@Composable
fun HomeInlineSearchResults(
    query: String,
    channels: List<Channel>,
    movies: List<VodMovie>,
    series: List<TvSeries>,
    profileName: String?,
    onPlayChannel: (Channel) -> Unit,
    onOpenMovie: (VodMovie) -> Unit,
    onOpenSeries: (TvSeries) -> Unit,
    onToggleMovieFavorite: (VodMovie) -> Unit,
    onToggleSeriesFavorite: (TvSeries) -> Unit,
    onClearSearch: () -> Unit,
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    leftFocusRequester: FocusRequester = FocusRequester.Default,
    modifier: Modifier = Modifier
) {
    val uniqueChannels = remember(channels) { channels.distinctBy { it.id } }
    val uniqueMovies = remember(movies) { movies.distinctBy { it.id } }
    val uniqueSeries = remember(series) { series.distinctBy { it.id } }
    val totalResults = uniqueChannels.size + uniqueMovies.size + uniqueSeries.size
    val sourceLabel = profileName?.ifBlank { "Aether" } ?: "Aether"

    if (totalResults == 0) {
        EmptyStateView(
            icon = AetherIcons.search,
            title = "Nessun risultato per \"${query.trim()}\"",
            subtitle = "Prova con un altro titolo di canale, film o serie TV.",
            actionLabel = "Pulisci ricerca",
            onAction = onClearSearch,
            modifier = modifier.testTag("home_inline_search_empty")
        )
        return
    }

    var focusAssigned = false

    TvSmoothScrollContainer(pivotFraction = 0.22f) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .focusGroup()
                .testTag("home_inline_search_results"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (uniqueChannels.isNotEmpty()) {
                val assignHere = !focusAssigned
                focusAssigned = true
                item(key = "search_section_channels") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InlineSearchSectionHeader(
                            title = "Canali Live",
                            count = uniqueChannels.size
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(
                                items = uniqueChannels.take(24),
                                key = { _, ch -> "search_ch_${ch.id}" }
                            ) { idx, channel ->
                                InlineChannelResultChip(
                                    channel = channel,
                                    onClick = { onPlayChannel(channel) },
                                    modifier = Modifier
                                        .then(if (assignHere && idx == 0) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                        .focusProperties {
                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                left = leftFocusRequester
                                            }
                                        }
                                        .then(
                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                Modifier.onPreviewKeyEvent { event ->
                                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                                        runCatching { leftFocusRequester.requestFocus() }
                                                        true
                                                    } else false
                                                }
                                            } else Modifier
                                        )
                                        .testTag("home_search_channel_${channel.streamId}")
                                )
                            }
                        }
                    }
                }
            }

            if (uniqueMovies.isNotEmpty()) {
                val assignHere = !focusAssigned
                focusAssigned = true
                item(key = "search_section_movies") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InlineSearchSectionHeader(
                            title = "Film",
                            count = uniqueMovies.size
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(
                                items = uniqueMovies.take(24),
                                key = { _, m -> "search_mov_${m.id}" }
                            ) { idx, movie ->
                                CinematicPosterCard(
                                    title = movie.title,
                                    posterUrl = movie.posterUrl,
                                    sourceBadge = sourceLabel,
                                    isFavorite = movie.isFavorite,
                                    cardWidth = 130.dp,
                                    onFocused = {},
                                    onClick = { onOpenMovie(movie) },
                                    onLongClick = { onToggleMovieFavorite(movie) },
                                    modifier = Modifier
                                        .then(if (assignHere && idx == 0) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                        .focusProperties {
                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                left = leftFocusRequester
                                            }
                                        }
                                        .then(
                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                Modifier.onPreviewKeyEvent { event ->
                                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                                        runCatching { leftFocusRequester.requestFocus() }
                                                        true
                                                    } else false
                                                }
                                            } else Modifier
                                        )
                                        .testTag("home_search_movie_${movie.streamId}")
                                )
                            }
                        }
                    }
                }
            }

            if (uniqueSeries.isNotEmpty()) {
                val assignHere = !focusAssigned
                focusAssigned = true
                item(key = "search_section_series") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InlineSearchSectionHeader(
                            title = "Serie TV",
                            count = uniqueSeries.size
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(
                                items = uniqueSeries.take(24),
                                key = { _, s -> "search_ser_${s.id}" }
                            ) { idx, tvSeries ->
                                CinematicPosterCard(
                                    title = tvSeries.title,
                                    posterUrl = tvSeries.coverUrl,
                                    sourceBadge = sourceLabel,
                                    isFavorite = tvSeries.isFavorite,
                                    cardWidth = 130.dp,
                                    onFocused = {},
                                    onClick = { onOpenSeries(tvSeries) },
                                    onLongClick = { onToggleSeriesFavorite(tvSeries) },
                                    modifier = Modifier
                                        .then(if (assignHere && idx == 0) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                        .focusProperties {
                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                left = leftFocusRequester
                                            }
                                        }
                                        .then(
                                            if (idx == 0 && leftFocusRequester != FocusRequester.Default) {
                                                Modifier.onPreviewKeyEvent { event ->
                                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                                        runCatching { leftFocusRequester.requestFocus() }
                                                        true
                                                    } else false
                                                }
                                            } else Modifier
                                        )
                                        .testTag("home_search_series_${tvSeries.seriesId}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineSearchSectionHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = AetherWhite
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = AetherTeal
        )
    }
}

@Composable
private fun InlineChannelResultChip(
    channel: Channel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .width(232.dp)
            .defaultMinSize(minHeight = 60.dp)
            .clip(SearchChannelCardShape)
            .background(if (focused) AetherButtonFocused else AetherButtonRest, SearchChannelCardShape)
            .border(
                width = if (focused) 1.8.dp else 1.dp,
                color = if (focused) AetherButtonBorderFocused else AetherButtonBorderRest,
                shape = SearchChannelCardShape
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(channel.logoUrl, 120, 120),
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            } else {
                Icon(
                    imageVector = AetherIcons.liveTv(true),
                    contentDescription = null,
                    tint = AetherTeal,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.categoryName.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = channel.categoryName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focused) AetherWhite.copy(alpha = 0.86f) else AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
