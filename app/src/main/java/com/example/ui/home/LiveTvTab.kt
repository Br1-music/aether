package com.example.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.ui.components.AetherAsyncImage
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LazyListPaginationEffect
import com.example.ui.components.LazyPaginationFooter
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberAetherLazyListState
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.components.rememberIsTv
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonBorderRest
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherButtonRest
import com.example.ui.theme.AetherButtonSelected
import com.example.ui.theme.AetherButtonSelectedFocused
import com.example.ui.theme.AetherFrostedLogoPlate
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherLiveBadgeBg
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherLiveRowFocusedTint
import com.example.ui.theme.AetherLiveRowTint
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherSoftVerticalFade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.withFrameNanos
import com.example.ui.components.AetherInlineSearchBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Ultra-transparent frosted-glass "TV in diretta" schedule table with FULL scrollable TV guide (48h)
 * matching the airy, borderless aesthetic of the Live TV & Cinema players:
 * - Header: "TV in diretta", category + channel count, live date/clock, frosted Categorie/Preferiti/Cerca pills
 * - 3-column translucent schedule rows: CANALE | IN ONDA | DOPO (horizontally scrollable full schedule via D-Pad →/← or touch)
 * - Pinned bottom frosted Preview Strip dynamically updating with whichever live or future program is inspected
 */
private val LiveRowShape = RoundedCornerShape(18.dp)
private val LiveOnAirPillShape = RoundedCornerShape(14.dp)
private val LiveEpgSlotShape = RoundedCornerShape(12.dp)
private val LiveActionPillShape = RoundedCornerShape(50)

// Translucent Midnight-Indigo & Electric-Cyan Live Schedule Tokens (matches Screenshot 4)
private val LiveGridRowRest = Color(0xE816133D)
private val LiveGridRowSelected = Color(0xEC1E1A50)
private val LiveGridRowFocused = Color(0xF2231E5C)
private val LiveGridRowBorderRest = Color(0x337A72D9)
private val LiveGridFocusRim = Color(0xFF2CE0F7)
private val LiveGridOnAirRest = Color(0xFF282370)
private val LiveGridOnAirFocused = Color(0xFF322C8C)
private val LiveGridSlotRest = Color(0xCC262260)
private val LiveGridSlotInspected = Color(0xEE393390)
private val LiveGridSlotBorder = Color(0x36837BE6)
private val LiveGridFrostedLogoPlate = Color.Transparent
private val LiveGridPillRest = Color(0xEB1A1745)
private val LiveGridPillBorderRest = Color(0x3D8A80FF)
private val LiveGridPillSelected = Color(0x525D50FF)
private val LiveGridPillFocusBg = Color(0xFFFFFFFF)
private val LiveGridPillFocusInk = Color(0xFF0E0B28)

@Composable
fun LiveTvTab(
    channels: List<Channel>,
    totalCount: Int,
    selectedCategory: String,
    favoritesOnly: Boolean,
    searchQuery: String,
    nowNextEpg: Map<String, ChannelEpgNowNext>,
    epgProgramsByChannel: Map<String, List<EpgProgram>> = emptyMap(),
    onOpenCategories: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onPlayChannel: (Channel) -> Unit,
    onLoadMore: () -> Unit,
    onSyncRequest: () -> Unit,
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    leftFocusRequester: FocusRequester = FocusRequester.Default,
    initialSelectedStreamId: String? = null,
    onCloseOverlay: (() -> Unit)? = null,
    isSearchVisible: Boolean = false,
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onVoiceSearchClick: (() -> Unit)? = null,
    autoRequestFocusOnContentReady: Boolean = false
) {
    val isTv = rememberIsTv()
    val scope = rememberCoroutineScope()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val categoriesPillFocusRequester = remember { FocusRequester() }
    val searchInputFocusRequester = remember { FocusRequester() }
    val initialFocusIdx = remember(channels, initialSelectedStreamId) {
        if (!initialSelectedStreamId.isNullOrBlank()) {
            channels.indexOfFirst { it.streamId == initialSelectedStreamId }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
    }
    val safeInitialFocusIdx = if (channels.isEmpty()) 0 else initialFocusIdx.coerceIn(0, channels.lastIndex)
    val distinctChannels = remember(channels) { channels.distinctBy { it.id } }
    val listState = rememberAetherLazyListState(
        initialFirstVisibleItemIndex = (safeInitialFocusIdx - 1).coerceAtLeast(0)
    )
    var highlightedChannelId by remember {
        mutableStateOf<Long?>(channels.getOrNull(safeInitialFocusIdx)?.id)
    }
    var debouncedPreviewChannelId by remember {
        mutableStateOf<Long?>(channels.getOrNull(safeInitialFocusIdx)?.id)
    }
    // 0 = In onda, 1..N = upcoming program slots for the currently highlighted channel
    var inspectedProgramIndex by remember(highlightedChannelId) { mutableIntStateOf(0) }

    LaunchedEffect(highlightedChannelId) {
        if (debouncedPreviewChannelId == null) {
            debouncedPreviewChannelId = highlightedChannelId
        } else {
            delay(90L)
            debouncedPreviewChannelId = highlightedChannelId
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    // Track whether we already anchored scroll & initial D-Pad focus for the current filter/category.
    // Keying on `channels.isEmpty()` (NOT `channels.size`) ensures infinite pagination (80 -> 140 -> 200)
    // NEVER snaps the user back to channel 0 or steals focus mid-scroll!
    var didInitialAnchorFocus by remember(selectedCategory, favoritesOnly, searchQuery, initialSelectedStreamId) {
        mutableStateOf(false)
    }

    LaunchedEffect(
        selectedCategory,
        favoritesOnly,
        searchQuery,
        initialSelectedStreamId,
        channels.isEmpty(),
        autoRequestFocusOnContentReady,
        isSearchVisible
    ) {
        if (didInitialAnchorFocus && channels.isNotEmpty()) return@LaunchedEffect

        if (channels.isNotEmpty() && !isSearchVisible) {
            val targetScrollIdx = (safeInitialFocusIdx - 1).coerceAtLeast(0)
            if (safeInitialFocusIdx > 0 || listState.firstVisibleItemIndex > 0) {
                runCatching { listState.scrollToItem(targetScrollIdx) }
            }
        }
        val targetId = channels.getOrNull(safeInitialFocusIdx)?.id
        highlightedChannelId = targetId
        debouncedPreviewChannelId = targetId
        inspectedProgramIndex = 0

        if (channels.isNotEmpty()) {
            didInitialAnchorFocus = true
        }

        if (autoRequestFocusOnContentReady && !isSearchVisible) {
            var focused = false
            repeat(4) {
                withFrameNanos { }
                val targetRequester = if (channels.isNotEmpty()) {
                    topContentFocusRequester
                } else {
                    categoriesPillFocusRequester
                }
                val ok = runCatching {
                    targetRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) {
                    focused = true
                    return@repeat
                }
            }
            if (!focused) {
                runCatching { categoriesPillFocusRequester.requestFocus() }
            }
        }
    }

    val highlightedChannel = remember(channels, highlightedChannelId) {
        channels.firstOrNull { it.id == highlightedChannelId } ?: channels.firstOrNull()
    }
    val previewChannel = remember(channels, debouncedPreviewChannelId) {
        channels.firstOrNull { it.id == debouncedPreviewChannelId } ?: channels.firstOrNull()
    }

    LazyListPaginationEffect(
        listState = listState,
        loadedCount = channels.size,
        totalCount = totalCount,
        prefetchBuffer = 12,
        onLoadMore = onLoadMore
    )

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.ITALIAN) }
    val dateHeaderFormatter = remember { SimpleDateFormat("EEE d MMM · HH:mm", Locale.ITALIAN) }
    val shortDateFormatter = remember { SimpleDateFormat("EEE d MMM", Locale.ITALIAN) }
    val formattedClock = remember(nowMs) { dateHeaderFormatter.format(Date(nowMs)) }
    val formattedDate = remember(nowMs) { shortDateFormatter.format(Date(nowMs)) }

    // Precompute upcoming EPG slices off the main thread ONLY for currently loaded channels
    val upcomingByChannel by produceState<Map<String, List<EpgProgram>>>(
        initialValue = emptyMap(),
        channels,
        epgProgramsByChannel,
        nowNextEpg,
        nowMs
    ) {
        value = withContext(Dispatchers.Default) {
            val result = HashMap<String, List<EpgProgram>>(channels.size * 2)
            for (ch in channels) {
                val epgKey = ch.epgChannelId.lowercase()
                val nameKey = ch.name.lowercase()
                if (epgKey.isNotBlank() && !result.containsKey(epgKey)) {
                    val progs = epgProgramsByChannel[epgKey]?.filter { it.startTimeMs > nowMs }
                    if (!progs.isNullOrEmpty()) {
                        result[epgKey] = progs
                    } else {
                        val fallback = nowNextEpg[epgKey]?.let { listOfNotNull(it.next, it.following) }
                        if (!fallback.isNullOrEmpty()) result[epgKey] = fallback
                    }
                }
                if (nameKey.isNotBlank() && nameKey != epgKey && !result.containsKey(nameKey)) {
                    val progs = epgProgramsByChannel[nameKey]?.filter { it.startTimeMs > nowMs }
                    if (!progs.isNullOrEmpty()) {
                        result[nameKey] = progs
                    } else {
                        val fallback = nowNextEpg[nameKey]?.let { listOfNotNull(it.next, it.following) }
                        if (!fallback.isNullOrEmpty()) result[nameKey] = fallback
                    }
                }
            }
            result
        }
    }

    val activeSubtitleLabel = when {
        searchQuery.isNotBlank() -> "Ricerca \"$searchQuery\""
        favoritesOnly -> "Preferiti"
        selectedCategory.equals("Tutti", ignoreCase = true) -> "Tutti i canali"
        else -> selectedCategory
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("live_tv_schedule_root")
    ) {
        val isWideTable = maxWidth >= 640.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isWideTable) 20.dp else 12.dp,
                    end = if (isWideTable) 20.dp else 12.dp,
                    top = 10.dp,
                    bottom = if (isWideTable) 8.dp else 6.dp
                )
        ) {
            // Top Header Row ("TV in diretta" + subtitle + actions + live clock)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val tr = com.example.ui.i18n.aetherStrings()
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr.navLive,
                        style = if (isWideTable) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$activeSubtitleLabel · $totalCount canali",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiveFrostedActionPill(
                        icon = AetherIcons.categories,
                        label = if (isWideTable) tr.categories else "",
                        highlighted = false,
                        compact = isWideTable,
                        onClick = onOpenCategories,
                        modifier = Modifier
                            .focusRequester(categoriesPillFocusRequester)
                            .then(if (channels.isEmpty()) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                            .focusProperties {
                                if (leftFocusRequester != FocusRequester.Default) {
                                    left = leftFocusRequester
                                }
                            }
                            .onPreviewKeyEvent { event ->
                                if (
                                    event.type == KeyEventType.KeyDown &&
                                    event.key == Key.DirectionLeft &&
                                    leftFocusRequester != FocusRequester.Default
                                ) {
                                    runCatching { leftFocusRequester.requestFocus() }
                                    true
                                } else false
                            }
                            .testTag("live_open_categories_button")
                    )

                    LiveFrostedActionPill(
                        icon = AetherIcons.favorites(favoritesOnly),
                        label = if (isWideTable) tr.favorites else "",
                        highlighted = favoritesOnly,
                        compact = isWideTable,
                        onClick = onToggleFavoritesOnly,
                        modifier = Modifier.testTag("live_favorites_toggle")
                    )

                    LiveFrostedActionPill(
                        icon = if (isSearchVisible || searchQuery.isNotBlank()) AetherIcons.close else AetherIcons.search,
                        label = if (searchQuery.isNotBlank()) "\"$searchQuery\"" else if (isWideTable) tr.search else "",
                        highlighted = isSearchVisible || searchQuery.isNotBlank(),
                        compact = isWideTable,
                        onClick = {
                            if (isSearchVisible || searchQuery.isNotBlank()) {
                                onClearSearch()
                                onCloseSearch()
                            } else {
                                onOpenSearch()
                            }
                        },
                        modifier = Modifier.testTag("live_search_button")
                    )

                    if (isWideTable) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formattedClock,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = AetherTextPrimary
                        )
                    }

                    if (onCloseOverlay != null) {
                        LiveFrostedActionPill(
                            icon = AetherIcons.close,
                            label = "",
                            highlighted = false,
                            compact = isWideTable,
                            onClick = onCloseOverlay,
                            modifier = Modifier.testTag("player_epg_overlay_close")
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isSearchVisible || searchQuery.isNotBlank(),
                enter = fadeIn(tween(110)) + expandVertically(tween(110)),
                exit = fadeOut(tween(80))
            ) {
                AetherInlineSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Scrivi per filtrare i canali…",
                    resultsCount = totalCount,
                    autoFocus = isSearchVisible,
                    onClose = {
                        onClearSearch()
                        onCloseSearch()
                    },
                    onVoiceSearchClick = onVoiceSearchClick,
                    focusRequester = searchInputFocusRequester,
                    downFocusRequester = if (channels.isNotEmpty()) topContentFocusRequester else categoriesPillFocusRequester,
                    leftFocusRequester = leftFocusRequester,
                    inputTestTag = if (onCloseOverlay != null) "player_overlay_search_input" else "live_search_input",
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (channels.isEmpty()) {
                EmptyStateView(
                    icon = AetherIcons.liveTv(false),
                    title = "Nessun Canale Live",
                    subtitle = "Sincronizza la tua playlist o scegli un'altra categoria per visualizzare i canali in diretta.",
                    actionLabel = "Sincronizza Ora",
                    onAction = onSyncRequest
                )
            } else {
                // Schedule Table Header Row (CANALE | IN ONDA | GUIDA SUCCESSIVA ↔)
                if (isWideTable) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CANALE",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherTextMuted,
                            modifier = Modifier.weight(0.23f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "IN ONDA",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherTeal,
                            modifier = Modifier.weight(0.32f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "DOPO · GUIDA COMPLETA ↔",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherTextMuted,
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                }

                // Channel Broadcast Schedule Rows with silky-smooth TV focus pivot scrolling
                TvSmoothScrollContainer(pivotFraction = 0.28f) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .focusGroup()
                            .testTag("live_channels_list"),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = distinctChannels,
                            key = { _, ch -> ch.id },
                            contentType = { _, _ -> "live_schedule_row" }
                        ) { index, channel ->
                            val epgKey = channel.epgChannelId.lowercase()
                            val epg = nowNextEpg[epgKey]
                            val upcomingPrograms = upcomingByChannel[epgKey].orEmpty()
                            val isHighlighted = highlightedChannel?.id == channel.id
                            val rowInspectedIndex = if (isHighlighted) {
                                inspectedProgramIndex.coerceIn(0, upcomingPrograms.size)
                            } else {
                                0
                            }

                            LiveBroadcastScheduleRow(
                                channel = channel,
                                epg = epg,
                                upcomingPrograms = upcomingPrograms,
                                nowMs = nowMs,
                                timeFormatter = timeFormatter,
                                shortDateFormatter = shortDateFormatter,
                                isWideTable = isWideTable,
                                isHighlighted = isHighlighted,
                                inspectedProgramIndex = rowInspectedIndex,
                                onSelectProgramIndex = { newIdx ->
                                    highlightedChannelId = channel.id
                                    inspectedProgramIndex = newIdx.coerceIn(0, upcomingPrograms.size)
                                },
                                onFocused = {
                                    if (highlightedChannelId != channel.id) {
                                        highlightedChannelId = channel.id
                                        inspectedProgramIndex = 0
                                    }
                                },
                                onPlay = {
                                    highlightedChannelId = channel.id
                                    onPlayChannel(channel)
                                },
                                onToggleFavorite = { onToggleFavorite(channel) },
                                onLeftCategories = onOpenCategories,
                                modifier = Modifier
                                    .then(if (index == safeInitialFocusIdx) Modifier.focusRequester(topContentFocusRequester) else Modifier)
                                    .focusProperties {
                                        if (leftFocusRequester != FocusRequester.Default) {
                                            left = leftFocusRequester
                                        }
                                    }
                                    .testTag("live_row_${channel.streamId}")
                            )
                        }

                        if (totalCount > channels.size) {
                            item(key = "live_schedule_pagination", contentType = "pagination_footer") {
                                LazyPaginationFooter(
                                    loadedCount = channels.size,
                                    totalCount = totalCount,
                                    itemLabel = "canali",
                                    onLoadMore = onLoadMore
                                )
                            }
                        }
                    }
                }

                // Pinned Bottom Glass Preview Card for the debounced focused/inspected program
                previewChannel?.let { activePreview ->
                    val previewKey = activePreview.epgChannelId.lowercase()
                    val previewEpg = nowNextEpg[previewKey]
                    val previewUpcoming = upcomingByChannel[previewKey].orEmpty()
                    val safeInspectIdx = if (activePreview.id == highlightedChannel?.id) {
                        inspectedProgramIndex.coerceIn(0, previewUpcoming.size)
                    } else {
                        0
                    }
                    val inspectedProgram = if (safeInspectIdx == 0) {
                        previewEpg?.now
                    } else {
                        previewUpcoming.getOrNull(safeInspectIdx - 1)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LiveFocusedChannelPreviewCard(
                        channel = activePreview,
                        inspectedProgram = inspectedProgram,
                        isLiveOnAir = safeInspectIdx == 0,
                        inspectedIndex = safeInspectIdx,
                        totalUpcomingCount = previewUpcoming.size,
                        nextFallbackProgram = previewUpcoming.firstOrNull(),
                        nowMs = nowMs,
                        formattedDate = formattedDate,
                        timeFormatter = timeFormatter,
                        shortDateFormatter = shortDateFormatter,
                        isTv = isTv,
                        onPlay = { onPlayChannel(activePreview) },
                        onToggleFavorite = { onToggleFavorite(activePreview) }
                    )
                }

                // Bottom clearance on compact smartphones so the floating bottom nav dock never overlaps the preview card
                if (!isWideTable && onCloseOverlay == null) {
                    Spacer(modifier = Modifier.height(92.dp))
                }

                // Bottom D-Pad Hint Footer (wide/TV)
                if (isWideTable) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (onCloseOverlay != null) {
                                "↕ canali   ·   ↔ guida completa   ·   OK guarda   ·   ← categorie   ·   Indietro chiudi"
                            } else {
                                "↕ canali   ·   ↔ guida completa   ·   OK guarda   ·   ← categorie   ·   Menu preferito"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextMuted,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Canali e guida TV 48h",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveBroadcastScheduleRow(
    channel: Channel,
    epg: ChannelEpgNowNext?,
    upcomingPrograms: List<EpgProgram>,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    shortDateFormatter: SimpleDateFormat,
    isWideTable: Boolean,
    isHighlighted: Boolean,
    inspectedProgramIndex: Int,
    onSelectProgramIndex: (Int) -> Unit,
    onFocused: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLeftCategories: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = LiveRowShape
    val rowBg = when {
        focused -> LiveGridRowFocused
        isHighlighted -> LiveGridRowSelected
        else -> LiveGridRowRest
    }

    val nowProgram = epg?.now

    val interactionModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(rowBg, shape)
        .border(
            width = if (focused) 1.6.dp else 0.9.dp,
            color = if (focused) LiveGridFocusRim else LiveGridRowBorderRest,
            shape = shape
        )
        .onFocusChanged { state ->
            val nowFocused = state.isFocused || state.hasFocus
            focused = nowFocused
            if (nowFocused) onFocused()
        }
        .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown) {
                when (event.key) {
                    Key.DirectionRight -> {
                        if (upcomingPrograms.isNotEmpty()) {
                            onSelectProgramIndex((inspectedProgramIndex + 1).coerceAtMost(upcomingPrograms.size))
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionLeft -> {
                        if (inspectedProgramIndex > 0) {
                            onSelectProgramIndex(inspectedProgramIndex - 1)
                            true
                        } else {
                            onLeftCategories()
                            true
                        }
                    }
                    else -> false
                }
            } else {
                false
            }
        }
        .onKeyEvent { event ->
            if (event.type == KeyEventType.KeyUp) {
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        onPlay()
                        true
                    }
                    Key.Menu, Key.Bookmark -> {
                        onToggleFavorite()
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        }
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onPlay,
            onLongClick = onToggleFavorite
        )

    if (isWideTable) {
        Row(
            modifier = interactionModifier
                .defaultMinSize(minHeight = 76.dp)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // COLUMN 1: CANALE (Logo plate + bold channel name)
            Row(
                modifier = Modifier.weight(0.23f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChannelLogoPlate(channel = channel, sizeDp = 42)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (channel.isFavorite) {
                            Icon(
                                imageVector = AetherIcons.favorites(true),
                                contentDescription = "Preferito",
                                tint = AetherLiveRed,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    if (channel.categoryName.isNotBlank()) {
                        Text(
                            text = channel.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (focused) AetherWhite.copy(alpha = 0.85f) else AetherTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // COLUMN 2: IN ONDA (Live program pill + remaining min + progress)
            OnAirProgramPill(
                program = nowProgram,
                fallbackLabel = "In diretta · ${channel.categoryName.ifBlank { "Live TV" }}",
                nowMs = nowMs,
                timeFormatter = timeFormatter,
                highlighted = focused && inspectedProgramIndex == 0,
                onClick = {
                    if (inspectedProgramIndex != 0) onSelectProgramIndex(0) else onPlay()
                },
                modifier = Modifier.weight(0.32f)
            )

            Spacer(modifier = Modifier.width(12.dp))

            // COLUMN 3: DOPO — Lightweight Row when unfocused; full scrollable 48h LazyRow on active row
            UpcomingScrollableGuideCell(
                upcomingPrograms = upcomingPrograms,
                isInteractiveRow = isHighlighted,
                inspectedUpcomingIndex = if (isHighlighted) inspectedProgramIndex - 1 else -1,
                nowMs = nowMs,
                timeFormatter = timeFormatter,
                shortDateFormatter = shortDateFormatter,
                onSelectUpcoming = { upcomingIdx -> onSelectProgramIndex(upcomingIdx + 1) },
                modifier = Modifier.weight(0.45f)
            )
        }
    } else {
        // Responsive Compact Phone Layout with touch-scrollable full TV guide strip
        Column(
            modifier = interactionModifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChannelLogoPlate(channel = channel, sizeDp = 42)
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
                AetherTvIconButton(
                    onClick = onToggleFavorite,
                    containerColor = Color.Transparent,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = AetherIcons.favorites(channel.isFavorite),
                        contentDescription = "Preferito",
                        tint = if (channel.isFavorite) AetherLiveRed else AetherTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OnAirProgramPill(
                program = nowProgram,
                fallbackLabel = "In diretta · ${channel.categoryName.ifBlank { "Live TV" }}",
                nowMs = nowMs,
                timeFormatter = timeFormatter,
                highlighted = focused && inspectedProgramIndex == 0,
                onClick = onPlay,
                modifier = Modifier.fillMaxWidth()
            )

            if (upcomingPrograms.isNotEmpty()) {
                UpcomingScrollableGuideCell(
                    upcomingPrograms = upcomingPrograms,
                    isInteractiveRow = isHighlighted,
                    inspectedUpcomingIndex = if (isHighlighted) inspectedProgramIndex - 1 else -1,
                    nowMs = nowMs,
                    timeFormatter = timeFormatter,
                    shortDateFormatter = shortDateFormatter,
                    onSelectUpcoming = { upcomingIdx -> onSelectProgramIndex(upcomingIdx + 1) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ChannelLogoPlate(
    channel: Channel,
    sizeDp: Int
) {
    var loadFailed by remember(channel.logoUrl) { mutableStateOf(false) }
    Box(
        modifier = Modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        if (channel.logoUrl.isNotBlank() && !loadFailed) {
            AutoContrastTransparentLogo(
                url = channel.logoUrl,
                contentDescription = channel.name,
                widthPx = sizeDp * 3,
                heightPx = sizeDp * 3,
                onError = { loadFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        } else {
            Icon(
                imageVector = AetherIcons.liveTv(true),
                contentDescription = channel.name,
                tint = AetherTeal,
                modifier = Modifier.size((sizeDp * 0.46f).dp)
            )
        }
    }
}

@Composable
private fun OnAirProgramPill(
    program: EpgProgram?,
    fallbackLabel: String,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = LiveOnAirPillShape
    val bgColor = if (highlighted) LiveGridOnAirFocused else LiveGridOnAirRest

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor, shape)
            .border(
                width = if (highlighted) 1.3.dp else 0.85.dp,
                color = if (highlighted) LiveGridFocusRim.copy(alpha = 0.85f) else AetherIndigoLight.copy(alpha = 0.36f),
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (program != null) {
            val formattedRange = remember(program.startTimeMs, program.endTimeMs) {
                "${timeFormatter.format(Date(program.startTimeMs))}–${timeFormatter.format(Date(program.endTimeMs))}"
            }
            val remainingMin = ((program.endTimeMs - nowMs) / 60_000L).coerceAtLeast(0L)
            val progress = program.progressAt(nowMs)

            Text(
                text = program.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(AetherLiveRed)
                )
                Text(
                    text = "$formattedRange · ancora $remainingMin min",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTeal,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(AetherWhite.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(AetherWavyProgressGradient)
                )
            }
        } else {
            Text(
                text = fallbackLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(AetherLiveRed)
                )
                Text(
                    text = "Trasmissione live in corso",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTeal,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Horizontally scrollable TV guide strip rendering ALL upcoming EPG programs for the active row
 * (no 2-program cap) with D-Pad `→`/`←` auto-scrolling and touch horizontal swipe.
 *
 * Performance optimization: Unfocused rows render a lightweight zero-SubcomposeLayout static [Row]
 * of the next 2 slots so vertical scrolling stays locked at 60fps with zero nested LazyRow churn.
 */
@Composable
private fun UpcomingScrollableGuideCell(
    upcomingPrograms: List<EpgProgram>,
    isInteractiveRow: Boolean,
    inspectedUpcomingIndex: Int,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    shortDateFormatter: SimpleDateFormat,
    onSelectUpcoming: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (upcomingPrograms.isEmpty()) {
        Text(
            text = "Nessun programma successivo in guida",
            style = MaterialTheme.typography.labelMedium,
            color = AetherTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    if (!isInteractiveRow) {
        Row(
            modifier = modifier
                .clip(LiveEpgSlotShape)
                .testTag("live_upcoming_epg_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewCount = minOf(2, upcomingPrograms.size)
            for (idx in 0 until previewCount) {
                UpcomingEpgSlotChip(
                    prog = upcomingPrograms[idx],
                    idx = idx,
                    isInspected = false,
                    nowMs = nowMs,
                    timeFormatter = timeFormatter,
                    shortDateFormatter = shortDateFormatter,
                    onSelect = { onSelectUpcoming(idx) }
                )
            }
        }
        return
    }

    val rowState = rememberLazyListState()
    LaunchedEffect(inspectedUpcomingIndex) {
        if (inspectedUpcomingIndex in upcomingPrograms.indices) {
            runCatching {
                rowState.animateScrollToItem(index = inspectedUpcomingIndex)
            }
        } else if (inspectedUpcomingIndex < 0 && rowState.firstVisibleItemIndex > 0) {
            runCatching { rowState.animateScrollToItem(0) }
        }
    }

    LazyRow(
        state = rowState,
        modifier = modifier.testTag("live_upcoming_epg_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(
            items = upcomingPrograms,
            key = { idx, prog -> "${prog.channelEpgId}_${prog.startTimeMs}_$idx" },
            contentType = { _, _ -> "live_upcoming_epg_slot" }
        ) { idx, prog ->
            UpcomingEpgSlotChip(
                prog = prog,
                idx = idx,
                isInspected = idx == inspectedUpcomingIndex,
                nowMs = nowMs,
                timeFormatter = timeFormatter,
                shortDateFormatter = shortDateFormatter,
                onSelect = { onSelectUpcoming(idx) }
            )
        }
    }
}

@Composable
private fun UpcomingEpgSlotChip(
    prog: EpgProgram,
    idx: Int,
    isInspected: Boolean,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    shortDateFormatter: SimpleDateFormat,
    onSelect: () -> Unit
) {
    val slotShape = LiveEpgSlotShape
    val slotBg = if (isInspected) LiveGridSlotInspected else LiveGridSlotRest
    val dayPrefix = remember(prog.startTimeMs, nowMs) {
        formatRelativeDayTag(prog.startTimeMs, nowMs, shortDateFormatter)
    }
    val timeLabel = remember(prog.startTimeMs) {
        timeFormatter.format(Date(prog.startTimeMs))
    }

    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(slotShape)
            .background(slotBg, slotShape)
            .border(
                width = if (isInspected) 1.1.dp else 0.75.dp,
                color = if (isInspected) LiveGridFocusRim.copy(alpha = 0.85f) else LiveGridSlotBorder,
                shape = slotShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect
            )
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("live_epg_slot_$idx")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (isInspected) AetherWhite else AetherTeal,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (dayPrefix.isNotEmpty()) {
                Text(
                    text = "· $dayPrefix",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isInspected) AetherWhite.copy(alpha = 0.85f) else AetherTextMuted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = prog.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (isInspected) AetherWhite else AetherTextPrimary.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatRelativeDayTag(
    programStartMs: Long,
    nowMs: Long,
    shortDateFormatter: SimpleDateFormat
): String {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val progCal = Calendar.getInstance().apply { timeInMillis = programStartMs }
    val nowDay = nowCal.get(Calendar.YEAR) * 1000 + nowCal.get(Calendar.DAY_OF_YEAR)
    val progDay = progCal.get(Calendar.YEAR) * 1000 + progCal.get(Calendar.DAY_OF_YEAR)
    return when (progDay - nowDay) {
        0 -> ""
        1 -> "Domani"
        else -> shortDateFormatter.format(Date(programStartMs))
    }
}

@Composable
private fun LiveFocusedChannelPreviewCard(
    channel: Channel,
    inspectedProgram: EpgProgram?,
    isLiveOnAir: Boolean,
    inspectedIndex: Int,
    totalUpcomingCount: Int,
    nextFallbackProgram: EpgProgram?,
    nowMs: Long,
    formattedDate: String,
    timeFormatter: SimpleDateFormat,
    shortDateFormatter: SimpleDateFormat,
    isTv: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)

    val titleText = inspectedProgram?.title?.ifBlank { channel.name } ?: channel.name
    val programDayLabel = inspectedProgram?.let {
        val rel = formatRelativeDayTag(it.startTimeMs, nowMs, shortDateFormatter)
        if (rel.isEmpty()) formattedDate else rel
    } ?: formattedDate

    val metaLine = if (inspectedProgram != null) {
        val start = timeFormatter.format(Date(inspectedProgram.startTimeMs))
        val end = timeFormatter.format(Date(inspectedProgram.endTimeMs))
        "${channel.name} · $programDayLabel · $start – $end"
    } else {
        "${channel.name} · ${channel.categoryName.ifBlank { "TV in diretta" }} · $formattedDate"
    }

    val synopsisText = when {
        !inspectedProgram?.description.isNullOrBlank() -> inspectedProgram.description
        isLiveOnAir && nextFallbackProgram != null ->
            "A seguire (${timeFormatter.format(Date(nextFallbackProgram.startTimeMs))}): ${nextFallbackProgram.title}"
        !isLiveOnAir -> "Programma futuro in guida TV · Premi OK per guardare subito la diretta su ${channel.name}."
        else -> "Seleziona OK per avviare subito la diretta su ${channel.name}."
    }

    val statusBadgeText = if (isLiveOnAir) {
        "IN ONDA"
    } else {
        "GUIDA $inspectedIndex/$totalUpcomingCount"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xF215123A), shape)
            .border(1.dp, Color(0x458A80FF), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("live_bottom_preview_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ChannelLogoPlate(channel = channel, sizeDp = 54)

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isLiveOnAir) AetherLiveBadgeBg else Color(0x36FFFFFF),
                            RoundedCornerShape(50)
                        )
                        .border(0.8.dp, AetherGlassBorderSubtle, RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isLiveOnAir) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(AetherLiveRed)
                        )
                    }
                    Text(
                        text = statusBadgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AetherTeal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = synopsisText,
                style = MaterialTheme.typography.bodySmall,
                color = AetherWhite.copy(alpha = 0.84f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!isTv) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AetherTvIconButton(
                    onClick = onToggleFavorite,
                    containerColor = LiveGridPillRest
                ) {
                    Icon(
                        imageVector = AetherIcons.favorites(channel.isFavorite),
                        contentDescription = "Preferito",
                        tint = if (channel.isFavorite) AetherLiveRed else androidx.compose.material3.LocalContentColor.current,
                        modifier = Modifier.size(19.dp)
                    )
                }
                AetherTvIconButton(
                    onClick = onPlay,
                    useGradientContainer = true
                ) {
                    Icon(
                        imageVector = AetherIcons.play,
                        contentDescription = "Guarda in diretta",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveFrostedActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor = when {
        focused -> LiveGridPillFocusBg
        highlighted -> LiveGridPillSelected
        else -> LiveGridPillRest
    }
    val contentColor = when {
        focused -> LiveGridPillFocusInk
        highlighted -> AetherTeal
        else -> AetherWhite
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = if (compact) 36.dp else 44.dp)
            .clip(LiveActionPillShape)
            .background(bgColor, LiveActionPillShape)
            .border(
                width = if (focused) 1.2.dp else 0.9.dp,
                color = if (focused) AetherWhite else LiveGridPillBorderRest,
                shape = LiveActionPillShape
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .dpadActivatable(onActivate = onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = if (label.isNotBlank()) 14.dp else 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { "Azione" },
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
