package com.example.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.sports.SportMatchParser
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.ParsedSportMatch
import com.example.domain.model.SportBroadcaster
import com.example.domain.model.SportCategory
import com.example.domain.model.SportMatchArtwork
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.domain.model.WatchHistoryItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherSegmentOption
import com.example.ui.components.AetherSegmentedCategoryBar
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberAetherLazyListState
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherAccent
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonBorderRest
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherButtonRest
import com.example.ui.theme.AetherButtonSelected
import com.example.ui.theme.AetherButtonSelectedFocused
import com.example.ui.theme.AetherFrostedLogoPlate
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoDeep
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIndigoSubtle
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherOnAirOrange
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherPillActiveBg
import com.example.ui.theme.AetherPillActiveInk
import com.example.ui.theme.AetherPillFocusedBg
import com.example.ui.theme.AetherPillFocusedInk
import com.example.ui.theme.AetherProgressAmber
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherIosFocusedSurfaceBrush
import com.example.ui.theme.AetherIosGlassSurfaceBrush
import com.example.ui.theme.AetherIosSpecularBorderBrush
import com.example.ui.theme.AetherLiveBadgeBg
import com.example.ui.theme.AetherLiveRowTint
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val HomeCardShape = RoundedCornerShape(18.dp)
private val HomeCarouselCardShape = RoundedCornerShape(18.dp)
private val HomePillShape = RoundedCornerShape(50)
private val HomeLogoPlateShape = RoundedCornerShape(14.dp)
private val HomeFocusSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 1300f
)
private val HomeCarouselCardGradient = Brush.verticalGradient(
    colors = listOf(
        AetherSurface,
        AetherNight
    )
)
private val LiveCardTintBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF352F8D), Color(0xFF241F68))
)
private val LiveCardFocusedBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF3C359B), Color(0xFF282274))
)

private enum class HomeFavInlineFilter(val label: String) {
    ALL("Tutti"),
    CHANNELS("Canali"),
    MOVIES("Film"),
    SERIES("Serie")
}

private fun Modifier.homeLeftToSidebar(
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
fun HomeDashboardTab(
    state: HomeDashboardState,
    viewerName: String,
    profileName: String?,
    nowNextEpg: Map<String, ChannelEpgNowNext>,
    isSyncing: Boolean,
    onPlayChannel: (Channel) -> Unit,
    onOpenMovie: (VodMovie) -> Unit,
    onOpenSeries: (TvSeries) -> Unit,
    onOpenMovieById: (String) -> Unit,
    onOpenSeriesById: (String) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit,
    onToggleChannelFavorite: (Channel) -> Unit,
    onToggleMovieFavorite: (VodMovie) -> Unit,
    onToggleSeriesFavorite: (TvSeries) -> Unit,
    onOpenTab: (HomeTab) -> Unit,
    onOpenLiveCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onSyncEpg: () -> Unit,
    onSyncProfile: () -> Unit,
    heroTmdbCache: Map<String, TmdbEnrichedDetails> = emptyMap(),
    sportMatchArtwork: Map<String, SportMatchArtwork> = emptyMap(),
    onRequestHeroMovieTmdb: (VodMovie) -> Unit = {},
    onRequestHeroSeriesTmdb: (TvSeries) -> Unit = {},
    onRequestHeroLiveProgramTmdb: (String) -> Unit = {},
    onPrefetchHeroLivePrograms: (List<String>) -> Unit = {},
    onPrefetchSportMatches: (List<Pair<String, ParsedSportMatch>>) -> Unit = {},
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    leftFocusRequester: FocusRequester = FocusRequester.Default
) {
    var selectedTvSlot by remember { mutableStateOf(HomeTvTimeSlot.NOW) }
    var selectedFavFilter by remember { mutableStateOf(HomeFavInlineFilter.ALL) }

    val greetingHeader = remember(viewerName) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val salutation = when (hour) {
            in 5..11 -> "Buongiorno"
            in 12..17 -> "Buon pomeriggio"
            else -> "Buonasera"
        }
        if (viewerName.isNotBlank() && !viewerName.equals("Principale", ignoreCase = true)) {
            "$salutation, $viewerName"
        } else {
            salutation
        }
    }

    val tr = com.example.ui.i18n.aetherStrings()
    val todayDateLabel = remember(tr.language) {
        val locale = tr.language.toJavaLocale()
        SimpleDateFormat("EEEE d MMMM", locale)
            .format(Date())
            .replaceFirstChar { it.titlecase(locale) }
    }

    fun dispatchTipAction(action: HomeTipAction) {
        when (action) {
            is HomeTipAction.ResumeWatching -> onResumeHistory(action.item)
            is HomeTipAction.PlayChannel -> onPlayChannel(action.channel)
            is HomeTipAction.OpenMovie -> onOpenMovieById(action.streamId)
            is HomeTipAction.OpenSeries -> onOpenSeriesById(action.seriesId)
            is HomeTipAction.OpenLiveCategory -> onOpenLiveCategory(action.categoryName)
            is HomeTipAction.SwitchTab -> onOpenTab(action.tab)
            HomeTipAction.SyncEpg -> onSyncEpg()
            HomeTipAction.SyncProfile -> onSyncProfile()
        }
    }

    fun openRecommendation(item: HomeRecommendationCardModel) {
        when (val target = item.target) {
            is HomeRecommendationTarget.Movie -> onOpenMovie(target.movie)
            is HomeRecommendationTarget.Series -> onOpenSeries(target.series)
            is HomeRecommendationTarget.WatchlistOnline -> onOpenTab(HomeTab.DISCOVER)
        }
    }

    val activeTvPrograms = remember(selectedTvSlot, state.tvNowItems, state.tvPrimeTimeItems, state.tvTodayItems) {
        when (selectedTvSlot) {
            HomeTvTimeSlot.NOW -> state.tvNowItems.ifEmpty { state.tvTodayItems }
            HomeTvTimeSlot.PRIME_TIME -> state.tvPrimeTimeItems.ifEmpty { state.tvTodayItems }
            HomeTvTimeSlot.TODAY -> state.tvTodayItems.ifEmpty { state.tvNowItems }
        }
    }

    val liveSportsOnly = remember(state.sportsLiveNow) {
        state.sportsLiveNow.filter { (it.isLiveNow || it.isSkyStandby) && it.channel.streamUrl.isNotBlank() }
    }

    val recommendationsCombined = remember(state.personalizedPicks, state.curatedHighlights) {
        state.allRecommendations
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .focusGroup()
            .testTag("home_dashboard_root")
    ) {
        val isWide = maxWidth >= 680.dp
        val horizontalPad = if (isWide) 24.dp else 18.dp
        val hasTopLiveCarousel = state.featuredCarouselItems.isNotEmpty()
        val hasTopLiveShelf = activeTvPrograms.isNotEmpty() || state.tvFallbackChannels.isNotEmpty()
        val listState = rememberAetherLazyListState(overscanItemCount = 5)
        val coroutineScope = rememberCoroutineScope()

        // Proactively enrich live TV program titles in the showcase carousel with TMDB imagery
        val liveCarouselProgramTitles = remember(state.featuredCarouselItems) {
            state.featuredCarouselItems
                .filterIsInstance<HomeFeaturedCarouselItem.LiveChannel>()
                .mapNotNull { it.model.program?.title?.takeIf { t -> t.isNotBlank() } }
        }
        LaunchedEffect(liveCarouselProgramTitles) {
            if (liveCarouselProgramTitles.isNotEmpty()) {
                onPrefetchHeroLivePrograms(liveCarouselProgramTitles)
            }
        }

        // Parse & prefetch TheSportsDB team crests and competition logos for live EPG sporting events (skip Sky 251-259 standby)
        val parsedSportMatchesByItemId = remember(liveSportsOnly) {
            val map = LinkedHashMap<String, Pair<String, ParsedSportMatch>>()
            liveSportsOnly.forEach { item ->
                if (item.isSkyStandby) return@forEach
                val parsed = SportMatchParser.parseMatch(
                    programTitle = item.program?.title,
                    channelName = item.channel.name,
                    categoryName = item.channel.categoryName,
                    programDescription = item.program?.description.orEmpty()
                )
                if (parsed != null) {
                    val key = SportMatchParser.buildMatchKey(item.channel.streamId, parsed)
                    map[item.id] = key to parsed
                }
            }
            map
        }

        // Also resolve official TheSportsDB competition logos for live non-match events (e.g. Serie A/Serie C/Champions/MotoGP)
        val nonMatchCompetitionRequestsByItemId = remember(liveSportsOnly, parsedSportMatchesByItemId) {
            val map = LinkedHashMap<String, Pair<String, ParsedSportMatch>>()
            liveSportsOnly.forEach { item ->
                if (item.isSkyStandby || parsedSportMatchesByItemId.containsKey(item.id)) return@forEach
                val title = item.program?.title?.trim().orEmpty()
                if (title.isBlank()) return@forEach
                val sportCat = SportMatchParser.detectSportCategory(
                    competitionLabel = "",
                    combinedContext = title
                ).let { fromTitle ->
                    if (fromTitle != SportCategory.OTHER) fromTitle
                    else SportMatchParser.detectSportCategory(
                        competitionLabel = "",
                        combinedContext = "$title ${item.channel.name} ${item.channel.categoryName}"
                    )
                }
                val comp = SportMatchParser.detectCompetition(title, sportCat)
                    .ifBlank { SportMatchParser.detectCompetition("$title ${item.channel.name}", sportCat) }
                if (comp.isNotBlank()) {
                    val broadcaster = SportMatchParser.detectBroadcaster(
                        channelName = item.channel.name,
                        categoryName = item.channel.categoryName,
                        programTitle = title
                    )
                    val key = "comp_${sportCat.name.lowercase()}_${comp.lowercase().replace(" ", "_")}"
                    map[item.id] = key to ParsedSportMatch(
                        homeTeam = "",
                        awayTeam = "",
                        homeSearchQuery = "",
                        awaySearchQuery = "",
                        competitionLabel = comp,
                        broadcaster = broadcaster,
                        sportCategory = sportCat,
                        homePrimaryColorArgb = 0xFF00145E,
                        homeSecondaryColorArgb = 0xFF023CC8,
                        awayPrimaryColorArgb = 0xFF00145E,
                        awaySecondaryColorArgb = 0xFF023CC8
                    )
                }
            }
            map
        }

        LaunchedEffect(parsedSportMatchesByItemId, nonMatchCompetitionRequestsByItemId) {
            val allRequests = parsedSportMatchesByItemId.values.toList() +
                nonMatchCompetitionRequestsByItemId.values.toList()
            if (allRequests.isNotEmpty()) {
                onPrefetchSportMatches(allRequests)
            }
        }

        TvSmoothScrollContainer(pivotFraction = 0.14f) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = if (isWide) 6.dp else 2.dp,
                    bottom = if (isWide) 36.dp else 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (isWide) 24.dp else 20.dp)
            ) {
                // 0. Portrait Mobile: Signature 3-button iOS Segmented Category Glass Squircle Bar
                //    (On TV/Tablet, Film / Serie / TV are already inside the floating tvOS top capsule bar!)
                if (!isWide) {
                    item(key = "home_segmented_categories", contentType = "home_segments") {
                        val homeSegments = remember(tr) {
                            listOf(
                                AetherSegmentOption("VOD", tr.navVod),
                                AetherSegmentOption("SERIES", tr.navSeries),
                                AetherSegmentOption("LIVE", tr.navLive)
                            )
                        }
                        AetherSegmentedCategoryBar(
                            options = homeSegments,
                            selectedId = null,
                            onSelect = { segId ->
                                when (segId) {
                                    "VOD" -> onOpenTab(HomeTab.VOD)
                                    "SERIES" -> onOpenTab(HomeTab.SERIES)
                                    "LIVE" -> onOpenTab(HomeTab.LIVE)
                                }
                            },
                            modifier = Modifier.padding(horizontal = horizontalPad)
                        )
                    }
                }

                // 1. "In diretta ora" — Signature iOS / Apple TV+ Stage Cards Shelf (first above the fold!)
                item(key = "home_tv_today", contentType = "home_tv_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeSectionHeader(
                            icon = AetherIcons.liveTv(true),
                            iconTint = AetherTeal,
                            title = tr.whatsOnTvToday,
                            subtitle = "",
                            actionLabel = tr.all,
                            onAction = { onOpenTab(HomeTab.LIVE) },
                            modifier = Modifier.padding(horizontal = horizontalPad)
                        )

                        if (activeTvPrograms.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = activeTvPrograms,
                                    key = { idx, item -> "${item.id}_$idx" },
                                    contentType = { _, _ -> "tv_program_card" }
                                ) { idx, item ->
                                    HomeTvProgramCard(
                                        item = item,
                                        isSportStyle = false,
                                        isWide = isWide,
                                        onClick = { onPlayChannel(item.channel) },
                                        onLongClick = { onToggleChannelFavorite(item.channel) },
                                        modifier = Modifier
                                            .then(if (idx == 0) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                            .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                            .testTag("home_tv_prog_${item.channel.streamId}")
                                    )
                                }
                            }
                        } else if (state.tvFallbackChannels.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = state.tvFallbackChannels,
                                    key = { idx, ch -> "home_tv_fallback_${ch.id}_$idx" },
                                    contentType = { _, _ -> "tv_fallback_channel" }
                                ) { idx, channel ->
                                    HomeCompactChannelCard(
                                        channel = channel,
                                        subtitleOverride = channel.categoryName,
                                        isSport = false,
                                        isWide = isWide,
                                        onClick = { onPlayChannel(channel) },
                                        onLongClick = { onToggleChannelFavorite(channel) },
                                        modifier = Modifier
                                            .then(if (idx == 0) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                            .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                            .testTag("home_tv_fallback_ch_${channel.streamId}")
                                    )
                                }
                            }
                        } else {
                            HomeCompactEmptyBanner(
                                icon = AetherIcons.liveTv(false),
                                title = "Nessun canale Live sincronizzato",
                                subtitle = "Sincronizza il tuo profilo IPTV per vedere i programmi e i canali in onda oggi.",
                                actionLabel = if (isSyncing) "Sincronizzazione…" else "Sincronizza ora",
                                onAction = onSyncProfile,
                                leftFocusRequester = leftFocusRequester,
                                actionFocusRequester = if (!hasTopLiveCarousel) topContentFocusRequester else FocusRequester.Default,
                                modifier = Modifier.padding(horizontal = horizontalPad)
                            )
                        }
                    }
                }

                // 2. Signature iOS / Apple TV+ Editorial Hero Showcase Carousel
                if (state.featuredCarouselItems.isNotEmpty()) {
                    item(key = "home_live_on_air_carousel", contentType = "home_live_carousel") {
                        val heroRequester = if (!hasTopLiveShelf) topContentFocusRequester else FocusRequester.Default
                        HomePrimeHeroCarousel(
                            items = state.featuredCarouselItems,
                            heroTmdbCache = heroTmdbCache,
                            isWide = isWide,
                            horizontalPad = horizontalPad,
                            onPlayChannel = onPlayChannel,
                            onOpenMovie = onOpenMovie,
                            onOpenSeries = onOpenSeries,
                            onToggleChannelFavorite = onToggleChannelFavorite,
                            onToggleMovieFavorite = onToggleMovieFavorite,
                            onToggleSeriesFavorite = onToggleSeriesFavorite,
                            onOpenAllChannels = { onOpenTab(HomeTab.LIVE) },
                            onRequestHeroMovieTmdb = onRequestHeroMovieTmdb,
                            onRequestHeroSeriesTmdb = onRequestHeroSeriesTmdb,
                            onRequestHeroLiveProgramTmdb = onRequestHeroLiveProgramTmdb,
                            firstItemFocusRequester = heroRequester,
                            leftFocusRequester = leftFocusRequester,
                            upFocusRequester = FocusRequester.Default,
                            downFocusRequester = FocusRequester.Default,
                            onHeroFocused = {
                                coroutineScope.launch {
                                    runCatching {
                                        val layoutInfo = listState.layoutInfo
                                        val heroInfo = layoutInfo.visibleItemsInfo.firstOrNull {
                                            it.key == "home_live_on_air_carousel"
                                        }
                                        val isFullyVisible = heroInfo != null &&
                                            heroInfo.offset >= layoutInfo.viewportStartOffset &&
                                            (heroInfo.offset + heroInfo.size) <= layoutInfo.viewportEndOffset
                                        if (!isFullyVisible && layoutInfo.totalItemsCount > 0) {
                                            val targetIdx = (heroInfo?.index ?: if (isWide) 1 else 2)
                                                .coerceIn(0, layoutInfo.totalItemsCount - 1)
                                            listState.animateScrollToItem(index = targetIdx, scrollOffset = 0)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }

                // 3. Continua a guardare (only titles watched for > 1 second)
                if (state.continueWatching.isNotEmpty()) {
                    item(key = "home_continue_watching", contentType = "home_continue_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeSectionHeader(
                                icon = AetherIcons.recents(true),
                                iconTint = AetherTeal,
                                title = tr.continueWatching,
                                subtitle = "",
                                actionLabel = tr.all,
                                onAction = { onOpenTab(HomeTab.RECENTS) },
                                modifier = Modifier.padding(horizontal = horizontalPad)
                            )
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = state.continueWatching,
                                    key = { idx, item -> "home_cw_${item.contentType.name}_${item.contentId}_$idx" },
                                    contentType = { _, _ -> "continue_card" }
                                ) { idx, historyItem ->
                                    ContinueWatchingHistoryCard(
                                        item = historyItem,
                                        onClick = { onResumeHistory(historyItem) },
                                        modifier = Modifier
                                            .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                            .testTag("home_continue_${historyItem.contentId}")
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. "Sport in onda" — strictly live EPG sporting events only, clean UI, zero dead links
                item(key = "home_sports_today", contentType = "home_sports_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeSectionHeader(
                            icon = AetherIcons.sport,
                            iconTint = AetherIndigoLight,
                            title = "Sport in onda",
                            subtitle = "",
                            actionLabel = tr.channels,
                            onAction = {
                                val sportCat = state.primarySportCategoryName
                                if (!sportCat.isNullOrBlank()) {
                                    onOpenLiveCategory(sportCat)
                                } else {
                                    onOpenTab(HomeTab.LIVE)
                                }
                            },
                            modifier = Modifier.padding(horizontal = horizontalPad)
                        )

                        if (liveSportsOnly.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = liveSportsOnly,
                                    key = { idx, item -> "${item.id}_$idx" },
                                    contentType = { _, _ -> "sport_event_card" }
                                ) { idx, item ->
                                    val matchEntry = parsedSportMatchesByItemId[item.id]
                                    val compEntry = nonMatchCompetitionRequestsByItemId[item.id]
                                    val matchArtwork = (matchEntry?.first ?: compEntry?.first)?.let { sportMatchArtwork[it] }
                                    HomeTvProgramCard(
                                        item = item,
                                        isSportStyle = true,
                                        parsedSportMatch = matchEntry?.second,
                                        sportMatchArtwork = matchArtwork,
                                        isWide = isWide,
                                        onClick = { onPlayChannel(item.channel) },
                                        onLongClick = { onToggleChannelFavorite(item.channel) },
                                        modifier = Modifier
                                            .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                            .testTag("home_sport_item_${item.channel.streamId}")
                                    )
                                }
                            }
                        } else {
                            HomeCompactEmptyBanner(
                                icon = AetherIcons.sport,
                                title = "Nessun evento sportivo in diretta al momento",
                                subtitle = "Gli eventi appariranno automaticamente non appena saranno in onda nella guida TV della tua playlist.",
                                actionLabel = if (!state.hasEpgData) "Aggiorna EPG" else "Esplora Canali",
                                onAction = {
                                    if (!state.hasEpgData) onSyncEpg() else onOpenTab(HomeTab.LIVE)
                                },
                                leftFocusRequester = leftFocusRequester,
                                modifier = Modifier.padding(horizontal = horizontalPad)
                            )
                        }
                    }
                }

                // 6. "I tuoi Preferiti"
                item(key = "home_favorites", contentType = "home_favorites_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeSectionHeader(
                            icon = AetherIcons.favorites(true),
                            iconTint = AetherLiveRed,
                            title = tr.yourFavorites,
                            subtitle = if (state.totalFavoritesCount > 0) {
                                "${state.totalFavoritesCount}"
                            } else {
                                ""
                            },
                            actionLabel = tr.all,
                            onAction = { onOpenTab(HomeTab.FAVORITES) },
                            modifier = Modifier.padding(horizontal = horizontalPad)
                        )

                        if (state.totalFavoritesCount == 0) {
                            HomeCompactEmptyBanner(
                                icon = AetherIcons.favorites(false),
                                title = "La tua lista Preferiti è ancora vuota",
                                subtitle = "Tieni premuto (o usa il tasto Menu) su qualsiasi canale, film o serie TV per aggiungerlo ai preferiti.",
                                actionLabel = "Esplora Canali",
                                onAction = { onOpenTab(HomeTab.LIVE) },
                                leftFocusRequester = leftFocusRequester,
                                modifier = Modifier.padding(horizontal = horizontalPad)
                            )
                        } else {
                            // Inline filter pills when user has favorites across multiple media types
                            val availableFavFilters = remember(
                                state.favoriteChannels.size,
                                state.favoriteMovies.size,
                                state.favoriteSeries.size
                            ) {
                                buildList {
                                    add(HomeFavInlineFilter.ALL)
                                    if (state.favoriteChannels.isNotEmpty()) add(HomeFavInlineFilter.CHANNELS)
                                    if (state.favoriteMovies.isNotEmpty()) add(HomeFavInlineFilter.MOVIES)
                                    if (state.favoriteSeries.isNotEmpty()) add(HomeFavInlineFilter.SERIES)
                                }
                            }
                            if (availableFavFilters.size > 2) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = horizontalPad),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(
                                        items = availableFavFilters,
                                        key = { _, f -> "home_fav_filter_${f.name}" }
                                    ) { idx, filter ->
                                        AetherTvFilterChip(
                                            selected = selectedFavFilter == filter,
                                            onClick = { selectedFavFilter = filter },
                                            label = filter.label,
                                            modifier = Modifier
                                                .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                                .testTag("home_fav_filter_${filter.name}")
                                        )
                                    }
                                }
                            }

                            val showFavChannels = (selectedFavFilter == HomeFavInlineFilter.ALL || selectedFavFilter == HomeFavInlineFilter.CHANNELS) &&
                                state.favoriteChannels.isNotEmpty()
                            val showFavMovies = (selectedFavFilter == HomeFavInlineFilter.ALL || selectedFavFilter == HomeFavInlineFilter.MOVIES) &&
                                state.favoriteMovies.isNotEmpty()
                            val showFavSeries = (selectedFavFilter == HomeFavInlineFilter.ALL || selectedFavFilter == HomeFavInlineFilter.SERIES) &&
                                state.favoriteSeries.isNotEmpty()

                            if (showFavChannels) {
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusGroup(),
                                    contentPadding = PaddingValues(horizontal = horizontalPad),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(
                                        items = state.favoriteChannels.take(16),
                                        key = { _, ch -> "home_fav_ch_${ch.id}" },
                                        contentType = { _, _ -> "fav_channel_card" }
                                    ) { idx, channel ->
                                        val liveTitle = nowNextEpg[channel.epgChannelId.lowercase()]?.now?.title
                                            ?: nowNextEpg[channel.name.lowercase()]?.now?.title
                                        HomeCompactChannelCard(
                                            channel = channel,
                                            subtitleOverride = liveTitle?.ifBlank { channel.categoryName } ?: channel.categoryName,
                                            isSport = false,
                                            onClick = { onPlayChannel(channel) },
                                            onLongClick = { onToggleChannelFavorite(channel) },
                                            modifier = Modifier
                                                .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                                .testTag("home_fav_channel_${channel.streamId}")
                                        )
                                    }
                                }
                            }

                            if (showFavMovies || showFavSeries) {
                                TvSmoothScrollContainer(pivotFraction = 0.22f) {
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusGroup(),
                                    contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    var firstRendered = false
                                    if (showFavMovies) {
                                        itemsIndexed(
                                            items = state.favoriteMovies.take(14),
                                            key = { _, m -> "home_fav_vod_${m.id}" },
                                            contentType = { _, _ -> "fav_poster_card" }
                                        ) { idx, movie ->
                                            val isFirst = !firstRendered && idx == 0
                                            if (isFirst) firstRendered = true
                                            val favTmdb = heroTmdbCache["movie:${movie.profileId}:${movie.streamId}"]
                                            CinematicPosterCard(
                                                title = movie.title,
                                                posterUrl = movie.posterUrl,
                                                sourceBadge = "Film",
                                                isFavorite = true,
                                                backdropUrl = favTmdb?.backdropUrl?.takeIf { it.isNotBlank() } ?: movie.backdropUrl,
                                                officialLogoUrl = favTmdb?.officialLogoUrl.orEmpty(),
                                                subtitle = listOf(
                                                    favTmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: movie.releaseYear,
                                                    favTmdb?.genres?.firstOrNull().orEmpty().ifBlank { movie.genre }
                                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                                rating = favTmdb?.voteAverage?.takeIf { it > 0.0 } ?: movie.rating,
                                                onClick = { onOpenMovie(movie) },
                                                onLongClick = { onToggleMovieFavorite(movie) },
                                                onFocused = { onRequestHeroMovieTmdb(movie) },
                                                cardWidth = if (isWide) 130.dp else 116.dp,
                                                modifier = Modifier
                                                    .homeLeftToSidebar(isFirst, leftFocusRequester)
                                                    .testTag("home_fav_movie_${movie.streamId}")
                                            )
                                        }
                                    }
                                    if (showFavSeries) {
                                        itemsIndexed(
                                            items = state.favoriteSeries.take(14),
                                            key = { _, s -> "home_fav_ser_${s.id}" },
                                            contentType = { _, _ -> "fav_poster_card" }
                                        ) { idx, series ->
                                            val isFirst = !firstRendered && idx == 0
                                            if (isFirst) firstRendered = true
                                            val favTmdb = heroTmdbCache["tv:${series.profileId}:${series.seriesId}"]
                                            CinematicPosterCard(
                                                title = series.title,
                                                posterUrl = series.coverUrl,
                                                sourceBadge = "Serie TV",
                                                isFavorite = true,
                                                backdropUrl = favTmdb?.backdropUrl?.takeIf { it.isNotBlank() } ?: series.backdropUrl,
                                                officialLogoUrl = favTmdb?.officialLogoUrl.orEmpty(),
                                                subtitle = listOf(
                                                    favTmdb?.releaseYear?.takeIf { it.isNotBlank() } ?: series.releaseYear,
                                                    favTmdb?.genres?.firstOrNull().orEmpty().ifBlank { series.genre }
                                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                                rating = favTmdb?.voteAverage?.takeIf { it > 0.0 } ?: series.rating,
                                                onClick = { onOpenSeries(series) },
                                                onLongClick = { onToggleSeriesFavorite(series) },
                                                onFocused = { onRequestHeroSeriesTmdb(series) },
                                                cardWidth = if (isWide) 130.dp else 116.dp,
                                                modifier = Modifier
                                                    .homeLeftToSidebar(isFirst, leftFocusRequester)
                                                    .testTag("home_fav_series_${series.seriesId}")
                                            )
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }

                // 7. "Suggerimenti e Consigli" (Recommended titles + Smart Viewing Tips)
                item(key = "home_suggestions_and_tips", contentType = "home_suggestions_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HomeSectionHeader(
                            icon = AetherIcons.tmdbSpark,
                            iconTint = AetherIndigoLight,
                            title = tr.suggestionsAndTips,
                            subtitle = if (state.personalizedPicks.isNotEmpty()) {
                                "Selezionati in base ai tuoi gusti, voti alti e consigli del giorno"
                            } else {
                                "I titoli più apprezzati, novità e consigli rapidi di visione"
                            },
                            actionLabel = tr.navDiscover,
                            onAction = { onOpenTab(HomeTab.DISCOVER) },
                            modifier = Modifier.padding(horizontal = horizontalPad)
                        )

                        if (recommendationsCombined.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = recommendationsCombined,
                                    key = { _, item -> item.id },
                                    contentType = { _, _ -> "recommendation_card" }
                                ) { idx, item ->
                                    val recTmdb = when (val target = item.target) {
                                        is HomeRecommendationTarget.Movie ->
                                            heroTmdbCache["movie:${target.movie.profileId}:${target.movie.streamId}"]
                                        is HomeRecommendationTarget.Series ->
                                            heroTmdbCache["tv:${target.series.profileId}:${target.series.seriesId}"]
                                        is HomeRecommendationTarget.WatchlistOnline -> null
                                    }
                                    HomeRecommendationCard(
                                        item = item,
                                        tmdbBackdropUrl = recTmdb?.backdropUrl.orEmpty(),
                                        tmdbLogoUrl = recTmdb?.officialLogoUrl.orEmpty(),
                                        cardWidth = if (isWide) 152.dp else 138.dp,
                                        onFocused = {
                                            when (val target = item.target) {
                                                is HomeRecommendationTarget.Movie -> onRequestHeroMovieTmdb(target.movie)
                                                is HomeRecommendationTarget.Series -> onRequestHeroSeriesTmdb(target.series)
                                                is HomeRecommendationTarget.WatchlistOnline -> Unit
                                            }
                                        },
                                        onClick = { openRecommendation(item) },
                                        modifier = Modifier
                                            .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                            .testTag("home_rec_${item.id}")
                                    )
                                }
                            }
                        }

                        if (state.smartTips.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.home_viewing_tips),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AetherTextSecondary,
                                    modifier = Modifier.padding(horizontal = horizontalPad)
                                )
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusGroup(),
                                    contentPadding = PaddingValues(horizontal = horizontalPad),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    itemsIndexed(
                                        items = state.smartTips,
                                        key = { _, tip -> tip.id },
                                        contentType = { _, _ -> "smart_tip_card" }
                                    ) { idx, tip ->
                                        HomeSmartTipCard(
                                            tip = tip,
                                            onClick = { dispatchTipAction(tip.action) },
                                            modifier = Modifier
                                                .homeLeftToSidebar(idx == 0, leftFocusRequester)
                                                .testTag("home_tip_${tip.id}")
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

@Composable
private fun HomeDashboardHeader(
    greeting: String,
    todayDate: String,
    profileName: String?,
    totalChannels: Int,
    totalMovies: Int,
    totalSeries: Int,
    isWide: Boolean,
    isSyncing: Boolean,
    onOpenSearch: () -> Unit,
    onOpenTab: (HomeTab) -> Unit,
    onSyncEpg: () -> Unit,
    attachFirstFocus: Boolean,
    topContentFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = todayDate.uppercase(Locale.ITALIAN),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherTeal
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = greeting,
                    style = if (isWide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statsLine = buildList {
                    if (!profileName.isNullOrBlank()) add(profileName)
                    if (totalChannels > 0) add("$totalChannels canali")
                    if (totalMovies > 0) add("$totalMovies film")
                    if (totalSeries > 0) add("$totalSeries serie")
                }.joinToString(" · ")
                if (statsLine.isNotBlank()) {
                    Text(
                        text = statsLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isWide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val trHeader = com.example.ui.i18n.aetherStrings()
                    GlassActionPill(
                        icon = AetherIcons.search,
                        label = trHeader.search,
                        highlighted = false,
                        compact = true,
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .then(if (attachFirstFocus) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                            .focusProperties { left = leftFocusRequester }
                            .testTag("home_header_search_btn")
                    )
                    GlassActionPill(
                        icon = AetherIcons.tvGuide(false),
                        label = trHeader.navEpg,
                        highlighted = false,
                        compact = true,
                        onClick = { onOpenTab(HomeTab.EPG) },
                        modifier = Modifier.testTag("home_header_epg_btn")
                    )
                    GlassActionPill(
                        icon = AetherIcons.sync,
                        label = if (isSyncing) "Sync…" else trHeader.syncEpg,
                        highlighted = false,
                        compact = true,
                        onClick = onSyncEpg,
                        modifier = Modifier.testTag("home_header_sync_epg_btn")
                    )
                }
            }
        }

        // Compact mobile quick-access pills for Guida TV, Preferiti, Recenti, Aggiorna EPG
        if (!isWide) {
            val trQuick = com.example.ui.i18n.aetherStrings()
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "quick_epg") {
                    GlassActionPill(
                        icon = AetherIcons.tvGuide(false),
                        label = trQuick.navEpg,
                        highlighted = false,
                        compact = true,
                        onClick = { onOpenTab(HomeTab.EPG) },
                        modifier = Modifier
                            .then(if (attachFirstFocus) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                            .testTag("home_quick_epg")
                    )
                }
                item(key = "quick_favs") {
                    GlassActionPill(
                        icon = AetherIcons.favorites(false),
                        label = trQuick.favorites,
                        highlighted = false,
                        compact = true,
                        onClick = { onOpenTab(HomeTab.FAVORITES) },
                        modifier = Modifier.testTag("home_quick_favorites")
                    )
                }
                item(key = "quick_recents") {
                    GlassActionPill(
                        icon = AetherIcons.recents(false),
                        label = trQuick.navRecents,
                        highlighted = false,
                        compact = true,
                        onClick = { onOpenTab(HomeTab.RECENTS) },
                        modifier = Modifier.testTag("home_quick_recents")
                    )
                }
                item(key = "quick_sync_epg") {
                    GlassActionPill(
                        icon = AetherIcons.sync,
                        label = if (isSyncing) "Sync…" else trQuick.syncEpg,
                        highlighted = false,
                        compact = true,
                        onClick = onSyncEpg,
                        modifier = Modifier.testTag("home_quick_sync_epg")
                    )
                }
            }
        }
    }
}



@Composable
private fun HomeSectionHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 23.sp,
                letterSpacing = (-0.45).sp
            ),
            fontWeight = FontWeight.Bold,
            color = AetherWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            SectionSeeAllPill(label = actionLabel, onClick = onAction)
        }
    }
}

@Composable
private fun SectionSeeAllPill(
    label: String,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(HomePillShape)
            .background(
                color = if (focused) AetherPillFocusedBg else Color.Transparent,
                shape = HomePillShape
            )
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = HomePillShape,
                borderWidth = 1.8.dp
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            color = if (focused) AetherPillFocusedInk else AetherTextSecondary
        )
    }
}

/**
 * Authentic iOS / Apple TV+ Live Broadcast Stage Card (matching mockup):
 * - Rounded 22.dp Liquid Glass card stage with top-lit specular border & subtle violet live tint
 * - Top-left: dark semi-transparent rounded badge (`AetherLiveBadgeBg`) with glowing red dot
 * - Center: crisp channel logo or bold white channel name on the dark glass stage
 * - Bottom inside card: full-width sleek violet → cyan progress bar (`4.dp`)
 * - BELOW the card: crisp bold program title + small light lavender-slate `Canale · orario` metadata
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeTvProgramCard(
    item: HomeTvProgramCardModel,
    isSportStyle: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isWide: Boolean = false,
    parsedSportMatch: ParsedSportMatch? = null,
    sportMatchArtwork: SportMatchArtwork? = null
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.035f else 1.0f,
        animationSpec = HomeFocusSpring,
        label = "home_tv_card_scale"
    )
    val cardWidth = if (isWide) 272.dp else 224.dp
    val stageHeight = if (isWide) 146.dp else 130.dp

    val badgeText = when {
        item.isLiveNow && isSportStyle && !item.sportDiscipline.isNullOrBlank() -> item.sportDiscipline
        item.isLiveNow -> "In diretta"
        isSportStyle && !item.sportDiscipline.isNullOrBlank() -> item.sportDiscipline
        else -> "Oggi"
    }
    val programTitle = item.program?.title?.ifBlank { item.channel.name } ?: item.channel.name
    val metaLine = buildString {
        append(item.channel.name)
        if (item.timeLabel.isNotBlank()) {
            append(" · ")
            append(item.timeLabel)
        }
    }
    val sportBroadcaster = remember(isSportStyle, parsedSportMatch, item.channel.name, item.channel.categoryName, programTitle) {
        if (!isSportStyle) {
            SportBroadcaster.OTHER
        } else {
            parsedSportMatch?.broadcaster ?: SportMatchParser.detectBroadcaster(
                channelName = item.channel.name,
                categoryName = item.channel.categoryName,
                programTitle = programTitle
            )
        }
    }
    val foreignBroadcasterLabel = remember(sportBroadcaster, parsedSportMatch, item.channel.name) {
        when {
            !parsedSportMatch?.broadcasterLabel.isNullOrBlank() -> parsedSportMatch?.broadcasterLabel.orEmpty()
            sportBroadcaster == SportBroadcaster.FOREIGN_SPORT -> SportMatchParser.extractForeignNetworkLabel(item.channel.name)
            else -> ""
        }
    }

    val detectedSky25xNum = remember(item.skyStandbyChannelNumber, item.channel.name, item.channel.categoryName) {
        item.skyStandbyChannelNumber
            ?: SportMatchParser.parseSkySport25xNumber(item.channel.name, item.channel.categoryName)
    }
    val isSkyStandbyCard = isSportStyle && (
        item.isSkyStandby ||
            (detectedSky25xNum != null && SportMatchParser.isNoProgrammingEpgTitle(item.program?.title, item.channel.name))
        )

    val displayTitle = if (isSkyStandbyCard && detectedSky25xNum != null) {
        "Sky Sport $detectedSky25xNum"
    } else {
        programTitle
    }
    val displayMetaLine = if (isSkyStandbyCard) {
        "Nessuna programmazione"
    } else {
        metaLine
    }

    val detectedSportCompetition = remember(
        isSportStyle,
        isSkyStandbyCard,
        parsedSportMatch,
        programTitle,
        item.channel.name,
        item.channel.categoryName
    ) {
        if (!isSportStyle || isSkyStandbyCard) {
            ""
        } else {
            parsedSportMatch?.competitionLabel?.ifBlank { null }
                ?: run {
                    // Strictly sport-scoped & NEVER inspect program.description promo boilerplate!
                    val sportCategory = SportMatchParser.detectSportCategory(
                        competitionLabel = "",
                        combinedContext = programTitle
                    ).let { fromTitle ->
                        if (fromTitle != SportCategory.OTHER) fromTitle
                        else SportMatchParser.detectSportCategory(
                            competitionLabel = "",
                            combinedContext = "$programTitle ${item.channel.name} ${item.channel.categoryName}"
                        )
                    }
                    SportMatchParser.detectCompetition(programTitle, sportCategory)
                        .ifBlank {
                            SportMatchParser.detectCompetition(
                                "$programTitle ${item.channel.name}",
                                sportCategory
                            )
                        }
                }
        }
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            onClick()
                            true
                        }
                        Key.Menu, Key.Bookmark -> {
                            onLongClick()
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isSkyStandbyCard) {
            SkySportStandbyStage(
                channel = item.channel,
                channelNumber = detectedSky25xNum ?: 251,
                focused = focused,
                stageHeight = stageHeight
            )
        } else if (isSportStyle && parsedSportMatch != null) {
            SportLiveMatchStage(
                channel = item.channel,
                match = parsedSportMatch,
                artwork = sportMatchArtwork,
                isLiveNow = item.isLiveNow,
                timeLabel = item.timeLabel,
                progress = item.progress,
                focused = focused,
                stageHeight = stageHeight,
                isWide = isWide
            )
        } else if (isSportStyle) {
            SportBroadcasterChannelStage(
                channel = item.channel,
                broadcaster = sportBroadcaster,
                broadcasterLabel = foreignBroadcasterLabel,
                competitionLabel = detectedSportCompetition.ifBlank { programTitle },
                badgeText = "",
                timeLabel = item.timeLabel,
                isLiveNow = item.isLiveNow,
                progress = item.progress,
                focused = focused,
                stageHeight = stageHeight,
                resolvedLightBadgeUrl = sportMatchArtwork?.competitionBadgeUrl.orEmpty(),
                resolvedDarkBadgeUrl = sportMatchArtwork?.competitionDarkBadgeUrl.orEmpty()
            )
        } else {
            // Rich royal-indigo Live Broadcast Stage Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .clip(HomeCardShape)
                    .background(
                        brush = if (focused) LiveCardFocusedBrush else LiveCardTintBrush,
                        shape = HomeCardShape
                    )
                    .aetherDynamicFocusBorder(
                        focused = focused,
                        shape = HomeCardShape,
                        borderWidth = 2.0.dp,
                        restingBorderColor = Color(0x3D8A80FF),
                        restingBorderWidth = 0.85.dp
                    )
                    .padding(12.dp)
            ) {
                // Top-left: Dark midnight-indigo Live badge with crisp coral-red dot
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(HomePillShape)
                        .background(if (item.isLiveNow) AetherLiveBadgeBg else AetherIndigoSubtle, HomePillShape)
                        .border(
                            width = 0.8.dp,
                            color = if (item.isLiveNow) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                            shape = HomePillShape
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.isLiveNow) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AetherLiveRed)
                        )
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isLiveNow || focused) AetherWhite else AetherTeal,
                        maxLines = 1
                    )
                }

                // Center: Frameless transparent channel logo (NO white box, automatic dark-logo contrast)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 8.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.channel.logoUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .height(56.dp)
                                .widthIn(min = 96.dp, max = 128.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AutoContrastTransparentLogo(
                                url = item.channel.logoUrl,
                                contentDescription = item.channel.name,
                                widthPx = 180,
                                heightPx = 100,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Text(
                            text = item.channel.name,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                letterSpacing = (-0.4).sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Bottom inside stage: Full-width sleek Violet → Cyan rounded progress bar
                if (item.isLiveNow) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        val safeProgress = if (item.progress.isFinite()) item.progress.coerceIn(0.06f, 1f) else 0.06f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(safeProgress)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(AetherWavyProgressGradient)
                        )
                    }
                }
            }
        }

        // Clean Apple TV+ / iOS captions BELOW the glass stage card
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = displayMetaLine,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = if (item.isLiveNow) AetherTextSecondary else AetherTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeCompactChannelCard(
    channel: Channel,
    subtitleOverride: String,
    isSport: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isWide: Boolean = false,
    parsedSportMatch: ParsedSportMatch? = null,
    sportMatchArtwork: SportMatchArtwork? = null
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.035f else 1.0f,
        animationSpec = HomeFocusSpring,
        label = "home_ch_scale"
    )
    val cardWidth = if (isWide) 252.dp else 212.dp
    val stageHeight = if (isWide) 136.dp else 122.dp
    val sportBroadcaster = remember(isSport, parsedSportMatch, channel.name, channel.categoryName, subtitleOverride) {
        if (!isSport) {
            SportBroadcaster.OTHER
        } else {
            parsedSportMatch?.broadcaster ?: SportMatchParser.detectBroadcaster(
                channelName = channel.name,
                categoryName = channel.categoryName,
                programTitle = subtitleOverride
            )
        }
    }
    val foreignBroadcasterLabel = remember(sportBroadcaster, parsedSportMatch, channel.name) {
        when {
            !parsedSportMatch?.broadcasterLabel.isNullOrBlank() -> parsedSportMatch?.broadcasterLabel.orEmpty()
            sportBroadcaster == SportBroadcaster.FOREIGN_SPORT -> SportMatchParser.extractForeignNetworkLabel(channel.name)
            else -> ""
        }
    }

    val detectedSportCompetition = remember(isSport, parsedSportMatch, subtitleOverride, channel.name, channel.categoryName) {
        if (!isSport) {
            ""
        } else {
            parsedSportMatch?.competitionLabel?.ifBlank { null }
                ?: SportMatchParser.detectCompetition(
                    listOf(subtitleOverride, channel.name, channel.categoryName).joinToString(" ")
                )
        }
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            onClick()
                            true
                        }
                        Key.Menu, Key.Bookmark -> {
                            onLongClick()
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isSport && parsedSportMatch != null) {
            SportLiveMatchStage(
                channel = channel,
                match = parsedSportMatch,
                artwork = sportMatchArtwork,
                isLiveNow = true,
                timeLabel = "",
                progress = 0.5f,
                focused = focused,
                stageHeight = stageHeight,
                isWide = isWide
            )
        } else if (isSport && (sportBroadcaster != SportBroadcaster.OTHER || detectedSportCompetition.isNotBlank())) {
            SportBroadcasterChannelStage(
                channel = channel,
                broadcaster = sportBroadcaster,
                broadcasterLabel = foreignBroadcasterLabel,
                competitionLabel = detectedSportCompetition,
                badgeText = "Sport",
                isLiveNow = true,
                progress = 0.5f,
                focused = focused,
                stageHeight = stageHeight
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .clip(HomeCardShape)
                    .background(
                        brush = if (focused) LiveCardFocusedBrush else LiveCardTintBrush,
                        shape = HomeCardShape
                    )
                    .aetherDynamicFocusBorder(
                        focused = focused,
                        shape = HomeCardShape,
                        borderWidth = 2.0.dp,
                        restingBorderColor = Color(0x3D8A80FF),
                        restingBorderWidth = 0.85.dp
                    )
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(HomePillShape)
                        .background(AetherLiveBadgeBg, HomePillShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), HomePillShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AetherLiveRed)
                    )
                    Text(
                        text = if (isSport) "Sport" else "Live",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = AetherWhite,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier.align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    if (channel.logoUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .height(50.dp)
                                .widthIn(min = 56.dp, max = 114.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AutoContrastTransparentLogo(
                                url = channel.logoUrl,
                                contentDescription = channel.name,
                                widthPx = 160,
                                heightPx = 100,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleOverride.ifBlank { channel.categoryName },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = AetherTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeRecommendationCard(
    item: HomeRecommendationCardModel,
    tmdbBackdropUrl: String,
    tmdbLogoUrl: String,
    cardWidth: androidx.compose.ui.unit.Dp,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val mediaHeight = remember(cardWidth) { cardWidth / 0.72f }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.055f else 1.0f,
        animationSpec = HomeFocusSpring,
        label = "home_rec_scale"
    )

    Column(
        modifier = modifier
            .zIndex(if (focused) 2f else 0f)
            .width(cardWidth)
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .aetherGlass(
                shape = RoundedCornerShape(18.dp),
                focused = focused,
                alpha = 0.94f
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isNowFocused ->
                    if (isNowFocused != focused) {
                        focused = isNowFocused
                        if (isNowFocused) onFocused()
                    }
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(mediaHeight)
                .background(AetherSurfaceElevated)
        ) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(item.posterUrl, 280, 400),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(AetherSurface, AetherNight)))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Reason badge top-left (rounded pill)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(AetherVoid.copy(alpha = 0.84f), RoundedCornerShape(50))
                    .border(0.85.dp, AetherIndigoLight.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.reasonBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherTeal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.rating > 0.0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AetherVoid.copy(alpha = 0.84f), RoundedCornerShape(50))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = AetherIcons.star,
                        contentDescription = null,
                        tint = AetherStarGold,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = String.format(Locale.ITALIAN, "%.1f", item.rating),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = AetherStarGold
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle.ifBlank { item.typeLabel },
                style = MaterialTheme.typography.labelSmall,
                color = if (focused) AetherWhite.copy(alpha = 0.85f) else AetherTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeSmartTipCard(
    tip: HomeSmartTip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.03f else 1.0f,
        animationSpec = HomeFocusSpring,
        label = "home_tip_scale"
    )
    val accent = when (tip.category) {
        HomeTipCategory.SPORT -> AetherIndigoLight
        HomeTipCategory.LIVE_TONIGHT -> AetherLiveRed
        HomeTipCategory.RESUME -> AetherTeal
        HomeTipCategory.FOR_YOU -> AetherIndigoLight
        HomeTipCategory.EXPLORE -> AetherTeal
        HomeTipCategory.SETUP -> AetherTeal
    }
    val icon = when (tip.category) {
        HomeTipCategory.SPORT -> AetherIcons.sport
        HomeTipCategory.LIVE_TONIGHT -> AetherIcons.liveTv(true)
        HomeTipCategory.RESUME -> AetherIcons.play
        HomeTipCategory.FOR_YOU -> AetherIcons.tmdbSpark
        HomeTipCategory.EXPLORE -> AetherIcons.discover(true)
        HomeTipCategory.SETUP -> AetherIcons.sync
    }

    Column(
        modifier = modifier
            .width(272.dp)
            .graphicsLayer {
                scaleX = scaleState.value
                scaleY = scaleState.value
            }
            .aetherGlass(
                shape = HomeCardShape,
                focused = focused,
                alpha = 0.88f
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) AetherWhite else accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = tip.category.badge,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                fontWeight = FontWeight.Bold,
                color = if (focused) AetherWhite else accent,
                maxLines = 1
            )
        }

        Text(
            text = tip.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = AetherWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = tip.description,
            style = MaterialTheme.typography.bodySmall,
            color = if (focused) AetherWhite.copy(alpha = 0.90f) else AetherTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.defaultMinSize(minHeight = 34.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = tip.actionLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (focused) AetherWhite else AetherTeal
            )
            Icon(
                imageVector = AetherIcons.chevronRight,
                contentDescription = null,
                tint = if (focused) AetherWhite else AetherTeal,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HomeInlineActionCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .width(248.dp)
            .aetherGlass(
                shape = HomeCardShape,
                focused = focused,
                alpha = 0.88f
            )
            .dpadActivatable(enabled = enabled, onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = AetherWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = AetherTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
    }
}

@Composable
private fun HomeCompactEmptyBanner(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
    leftFocusRequester: FocusRequester,
    actionFocusRequester: FocusRequester = FocusRequester.Default,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .aetherGlass(
                shape = HomeCardShape,
                alpha = 0.86f
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AetherTeal,
            modifier = Modifier.size(26.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AetherWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AetherTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        AetherTvOutlinedButton(
            onClick = onAction,
            modifier = Modifier
                .then(
                    if (actionFocusRequester != FocusRequester.Default) {
                        Modifier.focusRequester(actionFocusRequester)
                    } else {
                        Modifier
                    }
                )
                .focusProperties {
                    if (leftFocusRequester != FocusRequester.Default) {
                        left = leftFocusRequester
                    }
                }
        ) {
            Text(actionLabel, maxLines = 1)
        }
    }
}
