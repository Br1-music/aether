package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.MediaServerType
import com.example.domain.model.PersonalMediaEpisode
import com.example.domain.model.PersonalMediaItem
import com.example.domain.model.PersonalMediaServerConfig
import com.example.domain.model.PersonalServerTestResult
import com.example.domain.model.PublicDomainItem
import com.example.domain.model.PublicDomainStreamInfo
import com.example.domain.model.TmdbCastMember
import com.example.domain.model.TmdbOnlineMatchResult
import com.example.domain.model.TmdbPersonSummary
import com.example.domain.model.TmdbWatchProvider
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.detail.EmbeddedTrailerModal
import com.example.ui.theme.AetherError
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherPillFocusedBg
import com.example.ui.theme.AetherPillFocusedInk
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherSuccess
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineTitleDetailDialog(
    state: TmdbOnlineMatchResult,
    isSavedInWatchlist: Boolean,
    onDismiss: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onOpenMatchedMovie: (String) -> Unit,
    onOpenMatchedSeries: (String) -> Unit,
    onOpenPersonalMatch: (PersonalMediaItem) -> Unit,
    onSelectActor: (TmdbPersonSummary) -> Unit,
    onSearchInLocalCatalog: (title: String, isMovie: Boolean) -> Unit
) {
    val context = LocalContext.current
    val item = state.item
    val details = state.details
    val displayTitle = details?.title?.ifBlank { item.title } ?: item.title
    val displayOverview = details?.overview?.ifBlank { item.overview } ?: item.overview
    val displayBackdrop = details?.backdropUrl?.ifBlank { item.backdropUrl } ?: item.backdropUrl
    val displayPoster = details?.posterUrl?.ifBlank { item.posterUrl } ?: item.posterUrl
    val displayYear = details?.releaseYear?.ifBlank { item.releaseYear } ?: item.releaseYear
    val displayVote = (details?.voteAverage ?: 0.0).takeIf { it > 0.0 } ?: item.voteAverage
    val trailerKey = details?.trailerYoutubeKey.orEmpty()
    val watchProviders = details?.watchProviders.orEmpty()
    val watchProvidersLink = details?.watchProvidersLink.orEmpty()
    var showTrailer by remember(item.uniqueKey) { mutableStateOf(false) }

    val fallbackWatchUrl = watchProvidersLink.ifBlank {
        "https://www.themoviedb.org/${item.mediaType}/${item.tmdbId}/watch"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 740.dp)
                .heightIn(max = 650.dp)
                .fillMaxWidth()
                .aetherFloatingSurface(shape = dialogShape)
                .verticalScroll(rememberScrollState())
                .testTag("online_detail_dialog")
        ) {
            // Backdrop Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(AetherSurfaceElevated)
            ) {
                if (displayBackdrop.isNotBlank() || displayPoster.isNotBlank()) {
                    AsyncImage(
                        model = displayBackdrop.ifBlank { displayPoster },
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    AetherGlassPanelStrong
                                )
                            )
                        )
                )

                AetherTvIconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .testTag("online_detail_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Chiudi"
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (displayPoster.isNotBlank()) {
                        AsyncImage(
                            model = displayPoster,
                            contentDescription = displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(84.dp)
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (item.isMovie) AetherTeal else AetherIndigo)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (item.isMovie) "FILM" else "SERIE TV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isMovie) AetherOnTeal else Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (displayYear.isNotBlank()) {
                                Text(
                                    text = displayYear,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AetherTextSecondary
                                )
                            }
                            if (displayVote > 0.0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = AetherStarGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = String.format("%.1f", displayVote),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = buildList {
                            if (details != null && details.runtimeMinutes > 0) {
                                add("${details.runtimeMinutes} min")
                            }
                            if (details != null && details.numberOfSeasons > 0) {
                                val s = details.numberOfSeasons
                                add(if (s == 1) "1 stagione" else "$s stagioni")
                            }
                            details?.certification?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }.joinToString(" • ")
                        if (metaLine.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherTextSecondary
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (state.isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AetherCircularWavyProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = AetherTeal,
                            strokeWidth = 2.2.dp,
                            amplitude = 1.1.dp,
                            waveCount = 6
                        )
                        Text(
                            text = "Controllo disponibilità nel catalogo, server personali e servizi ufficiali…",
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherTextSecondary
                        )
                    }
                }

                // Action buttons
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val matchedMovie = state.matchedMovie
                    val matchedSeries = state.matchedSeries
                    if (matchedMovie != null) {
                        AetherTvButton(
                            onClick = { onOpenMatchedMovie(matchedMovie.streamId) },
                            modifier = Modifier.testTag("online_open_in_library_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apri nei tuoi Film")
                        }
                    } else if (matchedSeries != null) {
                        AetherTvButton(
                            onClick = { onOpenMatchedSeries(matchedSeries.seriesId) },
                            modifier = Modifier.testTag("online_open_in_library_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apri nelle tue Serie TV")
                        }
                    }

                    // Direct play matches from user's configured Jellyfin / Emby / Plex servers
                    state.personalServerMatches.take(2).forEach { personalMatch ->
                        AetherTvButton(
                            onClick = { onOpenPersonalMatch(personalMatch) },
                            modifier = Modifier.testTag("online_open_personal_match_${personalMatch.uniqueKey}")
                        ) {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Riproduci su ${personalMatch.serverName}")
                        }
                    }

                    if (matchedMovie == null && matchedSeries == null && !state.isLoading) {
                        AetherTvOutlinedButton(
                            onClick = { onSearchInLocalCatalog(displayTitle, item.isMovie) },
                            modifier = Modifier.testTag("online_search_in_playlist_button")
                        ) {
                            val btnInk = LocalContentColor.current
                            val isDarkFocusedInk = btnInk == AetherPillFocusedInk
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (isDarkFocusedInk) AetherPillFocusedInk else AetherTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val trModal = com.example.ui.i18n.aetherStrings()
                            Text(
                                text = if (item.isMovie) trModal.searchInMovies else trModal.searchInSeries,
                                color = btnInk
                            )
                        }
                    }

                    if (trailerKey.isNotBlank()) {
                        AetherTvOutlinedButton(
                            onClick = { showTrailer = true },
                            modifier = Modifier.testTag("online_watch_trailer_button")
                        ) {
                            val trTrailer = com.example.ui.i18n.aetherStrings()
                            val btnInk = LocalContentColor.current
                            val isDarkFocusedInk = btnInk == AetherPillFocusedInk
                            Icon(
                                Icons.Rounded.Theaters,
                                contentDescription = null,
                                tint = if (isDarkFocusedInk) AetherPillFocusedInk else AetherTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(trTrailer.watchTrailer, color = btnInk)
                        }
                    }

                    AetherTvOutlinedButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier.testTag("online_detail_watchlist_button")
                    ) {
                        val trWatchlist = com.example.ui.i18n.aetherStrings()
                        val btnInk = LocalContentColor.current
                        val isDarkFocusedInk = btnInk == AetherPillFocusedInk
                        Icon(
                            imageVector = if (isSavedInWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = when {
                                isDarkFocusedInk -> AetherPillFocusedInk
                                isSavedInWatchlist -> AetherTeal
                                else -> btnInk
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSavedInWatchlist) trWatchlist.savedInCollection else trWatchlist.saveToCollection,
                            color = when {
                                isDarkFocusedInk -> AetherPillFocusedInk
                                isSavedInWatchlist -> AetherTeal
                                else -> btnInk
                            }
                        )
                    }
                }

                // Official TMDB / JustWatch streaming platforms with direct TV app launch
                if (watchProviders.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("online_watch_providers_section")
                    ) {
                        Text(
                            text = "Apri sui servizi ufficiali (TMDB / JustWatch)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(
                                items = watchProviders,
                                key = { it.providerId }
                            ) { provider ->
                                val isInstalled = remember(provider.providerId) {
                                    OfficialStreamingAppLauncher.isOfficialAppInstalled(context, provider)
                                }
                                OnlineWatchProviderCard(
                                    provider = provider,
                                    isInstalled = isInstalled,
                                    onClick = {
                                        OfficialStreamingAppLauncher.launchProvider(
                                            context = context,
                                            provider = provider,
                                            title = displayTitle,
                                            fallbackWebUrl = fallbackWatchUrl
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Genres
                if (details != null && details.genres.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        details.genres.take(6).forEach { genre ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, AetherGlassBorder.copy(alpha = 0.6f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AetherTextPrimary
                                )
                            }
                        }
                    }
                }

                // Synopsis
                if (displayOverview.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Sinossi",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = displayOverview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AetherTextPrimary.copy(alpha = 0.90f)
                        )
                    }
                }

                // Director / Creator
                if (details != null && details.director.isNotBlank()) {
                    Text(
                        text = if (item.isMovie) "Regia: ${details.director}" else "Creato da: ${details.director}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherTextSecondary
                    )
                }

                // Interactive Cast strip -> click an actor to browse their filmography
                if (details != null && details.cast.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Cast principale (seleziona per vedere i titoli)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(
                                items = details.cast.take(10),
                                key = { it.personId }
                            ) { member ->
                                OnlineCastMiniCard(
                                    member = member,
                                    onClick = {
                                        onSelectActor(
                                            TmdbPersonSummary(
                                                personId = member.personId,
                                                name = member.name,
                                                profileUrl = member.profileUrl,
                                                knownForDepartment = member.department
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTrailer && trailerKey.isNotBlank()) {
        EmbeddedTrailerModal(
            title = displayTitle,
            youtubeKey = trailerKey,
            onDismiss = { showTrailer = false }
        )
    }
}

@Composable
private fun OnlineCastMiniCard(
    member: TmdbCastMember,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .width(184.dp)
            .clip(shape)
            .background(
                if (isFocused) AetherPillFocusedBg else Color.White.copy(alpha = 0.06f),
                shape
            )
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.dp,
                restingBorderColor = AetherGlassBorder.copy(alpha = 0.5f),
                restingBorderWidth = 1.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = AetherTeal),
                role = Role.Button,
                onClick = onClick
            )
            .padding(8.dp)
            .testTag("online_cast_${member.personId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(AetherSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (member.profileUrl.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(member.profileUrl, 96, 96),
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = member.name.take(1).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTeal,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isFocused) AetherPillFocusedInk else Color.White,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (member.character.isNotBlank()) {
                Text(
                    text = member.character,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFocused) AetherPillFocusedInk.copy(alpha = 0.72f) else AetherTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OnlineWatchProviderCard(
    provider: TmdbWatchProvider,
    isInstalled: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (isFocused) AetherPillFocusedBg else Color.White.copy(alpha = 0.07f),
                shape
            )
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.dp,
                restingBorderColor = AetherGlassBorder.copy(alpha = 0.65f),
                restingBorderWidth = 1.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = AetherTeal),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("watch_provider_${provider.providerId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (provider.logoUrl.isNotBlank()) {
            AsyncImage(
                model = rememberBoundedImageRequest(provider.logoUrl, 92, 92),
                contentDescription = provider.providerName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = provider.providerName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFocused) AetherPillFocusedInk else Color.White,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = when {
                        isFocused -> AetherPillFocusedInk
                        isInstalled -> AetherTeal
                        else -> AetherTextMuted
                    },
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = if (isInstalled) "${provider.availabilityType} • Apri app" else provider.availabilityType,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isFocused -> AetherPillFocusedInk.copy(alpha = 0.78f)
                    isInstalled -> AetherTeal
                    else -> AetherTextMuted
                },
                maxLines = 1
            )
        }
    }
}

/**
 * Detail & direct playback dialog for Internet Archive Public Domain movies/documentaries.
 */
@Composable
fun PublicDomainDetailDialog(
    item: PublicDomainItem,
    onDismiss: () -> Unit,
    onResolveStream: suspend (PublicDomainItem) -> Result<PublicDomainStreamInfo>,
    onPlayStream: (PublicDomainItem, PublicDomainStreamInfo) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isResolving by remember(item.identifier) { mutableStateOf(false) }
    var resolvedStream by remember(item.identifier) { mutableStateOf<PublicDomainStreamInfo?>(null) }
    var errorMessage by remember(item.identifier) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.identifier) {
        isResolving = true
        errorMessage = null
        onResolveStream(item).fold(
            onSuccess = { resolvedStream = it },
            onFailure = { errorMessage = it.localizedMessage ?: "Flusso video non disponibile" }
        )
        isResolving = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 660.dp)
                .heightIn(max = 600.dp)
                .fillMaxWidth()
                .aetherFloatingSurface(shape = dialogShape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("public_domain_detail_dialog"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AetherSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.posterUrl.isNotBlank()) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(item.posterUrl, 240, 340),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = AetherTeal,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AetherSuccess.copy(alpha = 0.22f))
                                .border(1.dp, AetherSuccess.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ARCHIVE.ORG • ${item.collectionLabel.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherSuccess,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (item.year.isNotBlank()) add(item.year)
                        if (item.creator.isNotBlank()) add(item.creator)
                        val dur = resolvedStream?.durationLabel?.ifBlank { item.runtime } ?: item.runtime
                        if (dur.isNotBlank()) add(dur)
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherTextSecondary
                        )
                    }
                }
                AetherTvIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("public_domain_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Chiudi")
                }
            }

            if (isResolving) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AetherCircularWavyProgressIndicator(modifier = Modifier.size(20.dp), color = AetherTeal, strokeWidth = 2.2.dp, amplitude = 1.1.dp, waveCount = 6)
                    Text(
                        text = "Preparazione flusso video da Internet Archive…",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherTextSecondary
                    )
                }
            } else if (errorMessage != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = AetherError)
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherError
                    )
                }
            } else {
                resolvedStream?.let { stream ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AetherTvButton(
                            onClick = { onPlayStream(item, stream) },
                            modifier = Modifier.testTag("public_domain_play_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Riproduci gratis nel Player")
                        }
                        val spec = buildList {
                            if (stream.formatLabel.isNotBlank()) add(stream.formatLabel)
                            if (stream.fileSizeMb > 0) add("${stream.fileSizeMb} MB")
                        }.joinToString(" • ")
                        if (spec.isNotBlank()) {
                            Text(
                                text = spec,
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherTextMuted
                            )
                        }
                    }
                }
            }

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AetherTextPrimary.copy(alpha = 0.90f),
                    maxLines = 10,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (errorMessage != null) {
                AetherTvOutlinedButton(
                    onClick = {
                        scope.launch {
                            isResolving = true
                            errorMessage = null
                            onResolveStream(item).fold(
                                onSuccess = { resolvedStream = it },
                                onFailure = { errorMessage = it.localizedMessage ?: "Errore caricamento stream" }
                            )
                            isResolving = false
                        }
                    }
                ) {
                    Text("Riprova")
                }
            }
        }
    }
}

/**
 * Detail & playback dialog for items on user's personal Jellyfin / Emby / Plex servers.
 */
@Composable
fun PersonalMediaDetailDialog(
    item: PersonalMediaItem,
    onDismiss: () -> Unit,
    onResolveMovieUrl: suspend (PersonalMediaItem) -> Result<String>,
    onLoadSeriesEpisodes: suspend (PersonalMediaItem) -> Result<List<PersonalMediaEpisode>>,
    onPlayMovie: (PersonalMediaItem, String) -> Unit,
    onPlayEpisode: (PersonalMediaItem, PersonalMediaEpisode) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isLoading by remember(item.uniqueKey) { mutableStateOf(false) }
    var errorMessage by remember(item.uniqueKey) { mutableStateOf<String?>(null) }
    var episodes by remember(item.uniqueKey) { mutableStateOf<List<PersonalMediaEpisode>>(emptyList()) }
    var selectedSeason by remember(item.uniqueKey) { mutableStateOf<Int?>(null) }

    LaunchedEffect(item.uniqueKey) {
        if (item.isSeries) {
            isLoading = true
            errorMessage = null
            onLoadSeriesEpisodes(item).fold(
                onSuccess = { list ->
                    episodes = list
                    selectedSeason = list.firstOrNull()?.seasonNumber
                },
                onFailure = { errorMessage = it.localizedMessage ?: "Impossibile caricare gli episodi" }
            )
            isLoading = false
        }
    }

    val seasons = remember(episodes) { episodes.map { it.seasonNumber }.distinct().sorted() }
    val seasonEpisodes = remember(episodes, selectedSeason) {
        val s = selectedSeason
        if (s == null) episodes else episodes.filter { it.seasonNumber == s }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 700.dp)
                .heightIn(max = 620.dp)
                .fillMaxWidth()
                .aetherFloatingSurface(shape = dialogShape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("personal_media_detail_dialog"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(92.dp)
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(14.dp))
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
                            contentDescription = null,
                            tint = AetherTeal,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AetherTeal.copy(alpha = 0.18f))
                            .border(1.dp, AetherTeal.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${item.serverType.label.uppercase()} • ${item.serverName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (item.releaseYear.isNotBlank()) add(item.releaseYear)
                        if (item.runtimeMinutes > 0) add("${item.runtimeMinutes} min")
                        if (item.rating > 0.0) add("★ ${String.format("%.1f", item.rating)}")
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(text = meta, style = MaterialTheme.typography.bodySmall, color = AetherTextSecondary)
                    }
                }
                AetherTvIconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Chiudi")
                }
            }

            if (item.overview.isNotBlank()) {
                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AetherTextPrimary.copy(alpha = 0.90f),
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!item.isSeries) {
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AetherCircularWavyProgressIndicator(modifier = Modifier.size(20.dp), color = AetherTeal, strokeWidth = 2.2.dp, amplitude = 1.1.dp, waveCount = 6)
                        Text("Risoluzione stream…", style = MaterialTheme.typography.bodySmall, color = AetherTextSecondary)
                    }
                } else {
                    AetherTvButton(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                errorMessage = null
                                onResolveMovieUrl(item).fold(
                                    onSuccess = { url -> onPlayMovie(item, url) },
                                    onFailure = { err -> errorMessage = err.localizedMessage ?: "Stream non disponibile" }
                                )
                                isLoading = false
                            }
                        },
                        modifier = Modifier.testTag("personal_media_play_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Riproduci dal server")
                    }
                }
            } else {
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AetherCircularWavyProgressIndicator(modifier = Modifier.size(20.dp), color = AetherTeal, strokeWidth = 2.2.dp, amplitude = 1.1.dp, waveCount = 6)
                        Text("Caricamento episodi…", style = MaterialTheme.typography.bodySmall, color = AetherTextSecondary)
                    }
                } else if (seasons.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasons, key = { it }) { season ->
                            AetherTvFilterChip(
                                selected = selectedSeason == season,
                                onClick = { selectedSeason = season },
                                label = "Stagione $season"
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        seasonEpisodes.forEach { ep ->
                            PersonalEpisodeRow(
                                episode = ep,
                                onClick = { onPlayEpisode(item, ep) }
                            )
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                Text(text = err, style = MaterialTheme.typography.bodySmall, color = AetherError)
            }
        }
    }
}

@Composable
private fun PersonalEpisodeRow(
    episode: PersonalMediaEpisode,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .aetherGlass(
                shape = shape,
                focused = isFocused,
                alpha = 0.86f
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { isFocused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = AetherTeal),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("personal_episode_${episode.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = AetherTeal,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.title}",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.overview.isNotBlank()) {
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (episode.runtimeMinutes > 0) {
            Text(
                text = "${episode.runtimeMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = AetherTextMuted
            )
        }
    }
}

/**
 * Manager dialog to add, test, enable/disable, and delete personal Jellyfin, Emby, and Plex servers.
 */
@Composable
fun PersonalServersManagerDialog(
    servers: List<PersonalMediaServerConfig>,
    onDismiss: () -> Unit,
    onTestServer: suspend (PersonalMediaServerConfig) -> PersonalServerTestResult,
    onSaveServer: (PersonalMediaServerConfig) -> Unit,
    onDeleteServer: (String) -> Unit,
    onToggleServer: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedType by remember { mutableStateOf(MediaServerType.JELLYFIN) }
    var serverName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var apiToken by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf("") }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<PersonalServerTestResult?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = AetherTeal,
        unfocusedBorderColor = AetherGlassBorder,
        focusedLabelColor = AetherTeal,
        unfocusedLabelColor = AetherTextSecondary,
        cursorColor = AetherTeal
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(max = 680.dp)
                .heightIn(max = 640.dp)
                .fillMaxWidth()
                .aetherFloatingSurface(shape = dialogShape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("personal_servers_manager_dialog"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = AetherTeal)
                    Text(
                        text = "Server Media Personali",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                AetherTvIconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Chiudi")
                }
            }

            Text(
                text = "Collega i tuoi server domestici Jellyfin, Emby o Plex per cercare e riprodurre direttamente film e serie dalla sezione Cerca online.",
                style = MaterialTheme.typography.bodySmall,
                color = AetherTextSecondary
            )

            // Existing configured servers
            if (servers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Server configurati (${servers.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    servers.forEach { srv ->
                        val rowShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, AetherGlassBorder.copy(alpha = 0.6f), rowShape)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${srv.name.ifBlank { srv.type.label }} (${srv.type.label})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (srv.enabled) Color.White else AetherTextMuted,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = srv.serverUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AetherTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AetherTvFilterChip(
                                selected = srv.enabled,
                                onClick = { onToggleServer(srv.id) },
                                label = if (srv.enabled) "Attivo" else "Disattivo"
                            )
                            AetherTvIconButton(
                                onClick = { onDeleteServer(srv.id) },
                                modifier = Modifier.testTag("delete_server_${srv.id}")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Rimuovi server", tint = AetherError)
                            }
                        }
                    }
                }
            }

            // Add new server form
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Aggiungi nuovo server",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaServerType.entries.forEach { type ->
                        AetherTvFilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                testResult = null
                            },
                            label = type.label,
                            modifier = Modifier.testTag("server_type_${type.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = serverName,
                    onValueChange = { serverName = it },
                    label = { Text("Nome (es. Casa ${selectedType.label})") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("server_name_input")
                )

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it; testResult = null },
                    label = { Text("URL Server (es. ${selectedType.defaultPortHint})") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("server_url_input")
                )

                OutlinedTextField(
                    value = apiToken,
                    onValueChange = { apiToken = it; testResult = null },
                    label = {
                        Text(if (selectedType == MediaServerType.PLEX) "X-Plex-Token" else "API Key")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("server_token_input")
                )

                if (selectedType != MediaServerType.PLEX) {
                    OutlinedTextField(
                        value = userId,
                        onValueChange = { userId = it },
                        label = { Text("User ID (opzionale, rilevato automaticamente col test)") },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                testResult?.let { res ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (res.success) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                            contentDescription = null,
                            tint = if (res.success) AetherSuccess else AetherError,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = res.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (res.success) AetherSuccess else AetherError
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AetherTvOutlinedButton(
                        onClick = {
                            if (isTesting) return@AetherTvOutlinedButton
                            scope.launch {
                                isTesting = true
                                val draft = PersonalMediaServerConfig(
                                    id = UUID.randomUUID().toString(),
                                    name = serverName.trim().ifBlank { selectedType.label },
                                    type = selectedType,
                                    serverUrl = serverUrl.trim(),
                                    apiToken = apiToken.trim(),
                                    userId = userId.trim()
                                )
                                val result = onTestServer(draft)
                                testResult = result
                                if (result.success) {
                                    if (serverName.isBlank() && result.serverName.isNotBlank()) {
                                        serverName = result.serverName
                                    }
                                    if (userId.isBlank() && result.resolvedUserId.isNotBlank()) {
                                        userId = result.resolvedUserId
                                    }
                                }
                                isTesting = false
                            }
                        },
                        modifier = Modifier.testTag("test_personal_server_button")
                    ) {
                        val btnInk = LocalContentColor.current
                        if (isTesting) {
                            AetherCircularWavyProgressIndicator(modifier = Modifier.size(18.dp), color = if (btnInk == AetherPillFocusedInk) AetherPillFocusedInk else AetherTeal, strokeWidth = 2.dp, amplitude = 1.dp, waveCount = 6)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Testa connessione", color = btnInk)
                    }

                    AetherTvButton(
                        onClick = {
                            val cleanUrl = serverUrl.trim()
                            val cleanToken = apiToken.trim()
                            if (cleanUrl.isBlank() || cleanToken.isBlank()) {
                                testResult = PersonalServerTestResult(
                                    success = false,
                                    message = "Compila URL del server e API Key/Token"
                                )
                                return@AetherTvButton
                            }
                            onSaveServer(
                                PersonalMediaServerConfig(
                                    id = UUID.randomUUID().toString(),
                                    name = serverName.trim().ifBlank { selectedType.label },
                                    type = selectedType,
                                    serverUrl = cleanUrl,
                                    apiToken = cleanToken,
                                    userId = userId.trim(),
                                    enabled = true
                                )
                            )
                            serverName = ""
                            serverUrl = ""
                            apiToken = ""
                            userId = ""
                            testResult = null
                        },
                        modifier = Modifier.testTag("save_personal_server_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salva server")
                    }
                }
            }
        }
    }
}
