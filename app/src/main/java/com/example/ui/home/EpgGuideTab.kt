package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherInlineSearchBar
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherFrostedLogoPlate
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIosFloatingCapsuleBrush
import com.example.ui.theme.AetherIosGlassSurfaceBrush
import com.example.ui.theme.AetherIosSpecularBorderBrush
import com.example.ui.theme.AetherLiveBadgeBg
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherLiveRowTint
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EpgRowShape = RoundedCornerShape(14.dp)
private val EpgLogoShape = RoundedCornerShape(10.dp)
private val EpgPillShape = RoundedCornerShape(50)
private val EpgPreviewShape = RoundedCornerShape(16.dp)

/**
 * Unified iOS / tvOS Liquid Glass Guida TV matching the exact 3-column aesthetic of [LiveTvTab]:
 * - Translucent floating top bar with Guida TV title, inline Search trigger, & Aggiorna EPG pill
 * - Category filter pill strip
 * - Clean 3-column schedule table (`CANALE | IN ONDA | DOPO · GUIDA 48h`) with pulsing crimson
 *   live indicator, soft violet on-air row tint, cyan timestamps, and violet-to-cyan progress bar
 * - Fire TV / Android TV D-Pad Left/Right guarantee:
 *     - Pressing `→` on a focused channel steps forward through upcoming 48h programs (`inspectedProgramIndex++`)
 *     - Pressing `←` steps backward, and when at index 0 ALWAYS jumps cleanly back to [leftFocusRequester]
 *       (top main menu capsule), fixing the old timeline focus trap!
 * - Pinned bottom Liquid Glass preview card for the currently inspected program.
 */
@Composable
fun EpgGuideTab(
    channels: List<Channel>,
    epgProgramsByChannel: Map<String, List<EpgProgram>>,
    nowNextEpg: Map<String, ChannelEpgNowNext>,
    availableCategories: List<String> = emptyList(),
    selectedCategory: String = "Tutti",
    searchQuery: String = "",
    isSearchVisible: Boolean = false,
    onSearchQueryChange: (String) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onClearSearch: () -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    onPlayChannel: (Channel) -> Unit,
    onSyncEpg: () -> Unit,
    topContentFocusRequester: FocusRequester = remember { FocusRequester() },
    upFocusRequester: FocusRequester = FocusRequester.Default,
    leftFocusRequester: FocusRequester = FocusRequester.Default
) {
    val listState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.ITALIAN) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    // Deduplicate categories case-insensitively and exclude literal "Tutti" before prepending "Tutti"
    // so LazyRow keys can NEVER collide with IllegalArgumentException.
    val categories = remember(availableCategories, channels) {
        val raw = if (availableCategories.isNotEmpty()) {
            availableCategories
        } else {
            channels.map { it.categoryName.ifBlank { "Generale" } }.sorted()
        }
        val cleaned = raw
            .map { it.trim().ifBlank { "Generale" } }
            .filterNot { it.equals("Tutti", ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
        listOf("Tutti") + cleaned
    }

    val visibleChannels = remember(channels, selectedCategory) {
        val base = if (selectedCategory.equals("Tutti", ignoreCase = true) || selectedCategory.isBlank()) {
            channels
        } else {
            channels.filter { it.categoryName.equals(selectedCategory, ignoreCase = true) }
        }
        base.distinctBy { it.id }
    }

    var focusedChannelId by remember { mutableStateOf<String?>(null) }
    var inspectedProgramIndex by remember { mutableIntStateOf(0) }

    val focusedChannel = remember(visibleChannels, focusedChannelId) {
        visibleChannels.firstOrNull { it.streamId == focusedChannelId } ?: visibleChannels.firstOrNull()
    }

    fun resolveChannelTimeline(ch: Channel): List<EpgProgram> {
        val key = ch.epgChannelId.trim().lowercase(Locale.ROOT)
        val nameKey = ch.name.trim().lowercase(Locale.ROOT)
        val raw = (if (key.isNotEmpty()) epgProgramsByChannel[key] else null)?.takeIf { it.isNotEmpty() }
            ?: (if (nameKey.isNotEmpty()) epgProgramsByChannel[nameKey] else null)?.takeIf { it.isNotEmpty() }
            ?: run {
                val nn = (if (key.isNotEmpty()) nowNextEpg[key] else null)
                    ?: (if (nameKey.isNotEmpty()) nowNextEpg[nameKey] else null)
                listOfNotNull(nn?.now, nn?.next, nn?.following)
            }
        return raw
            .filter { it.endTimeMs > nowMs }
            .sortedBy { it.startTimeMs }
            .distinctBy { it.startTimeMs to it.title }
            .take(16)
    }

    val focusedTimeline = remember(focusedChannel, epgProgramsByChannel, nowNextEpg, nowMs) {
        focusedChannel?.let { resolveChannelTimeline(it) }.orEmpty()
    }
    val inspectedProgram = focusedTimeline.getOrNull(
        inspectedProgramIndex.coerceIn(0, (focusedTimeline.size - 1).coerceAtLeast(0))
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("epg_guide_root")
    ) {
        val isWide = maxWidth >= 680.dp
        val isCompactTv = maxWidth in 680.dp..1040.dp
        val horizontalPad = if (isCompactTv) 14.dp else if (isWide) 22.dp else 14.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Floating iOS / tvOS Liquid Glass Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 6.dp)
                    .focusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tr = com.example.ui.i18n.aetherStrings()
                        Text(
                            text = tr.navEpg,
                            style = if (isCompactTv) {
                                MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
                            } else {
                                MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp)
                            },
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier
                                .aetherLiquidGlassPill(shape = EpgPillShape, alpha = 0.88f)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AetherLiveRed)
                            )
                            Text(
                                text = "${visibleChannels.size} canali",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
                            )
                        }
                    }
                    if (isWide) {
                        Text(
                            text = "Usa ← / → sui canali per scorrere il palinsesto · ← all'inizio torna al menu",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val tr = com.example.ui.i18n.aetherStrings()
                // Inline search toggle pill
                GlassActionPill(
                    icon = if (searchQuery.isNotBlank()) AetherIcons.close else AetherIcons.search,
                    label = if (searchQuery.isNotBlank()) "\"$searchQuery\"" else tr.search,
                    highlighted = searchQuery.isNotBlank() || isSearchVisible,
                    compact = true,
                    onClick = {
                        if (searchQuery.isNotBlank()) {
                            onClearSearch()
                            onCloseSearch()
                        } else if (isSearchVisible) {
                            onCloseSearch()
                        } else {
                            onOpenSearch()
                        }
                    },
                    modifier = Modifier
                        .focusRequester(topContentFocusRequester)
                        .focusProperties {
                            if (upFocusRequester != FocusRequester.Default) up = upFocusRequester
                            if (leftFocusRequester != FocusRequester.Default) left = leftFocusRequester
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                event.key == Key.DirectionLeft &&
                                leftFocusRequester != FocusRequester.Default
                            ) {
                                runCatching { leftFocusRequester.requestFocus() }
                                true
                            } else false
                        }
                        .testTag("epg_search_button")
                )

                // Aggiorna EPG pill
                GlassActionPill(
                    icon = AetherIcons.sync,
                    label = if (isCompactTv) tr.sync else tr.syncEpg,
                    highlighted = false,
                    compact = true,
                    onClick = onSyncEpg,
                    modifier = Modifier
                        .focusProperties {
                            if (upFocusRequester != FocusRequester.Default) up = upFocusRequester
                        }
                        .testTag("epg_sync_button")
                )
            }

            // 2. Collapsible Inline Search Bar
            AnimatedVisibility(
                visible = isSearchVisible || searchQuery.isNotBlank(),
                enter = fadeIn(tween(110)) + expandVertically(tween(110)),
                exit = fadeOut(tween(80))
            ) {
                AetherInlineSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Cerca canale o programma nella Guida TV…",
                    resultsCount = visibleChannels.size,
                    autoFocus = isSearchVisible,
                    onClose = {
                        onClearSearch()
                        onCloseSearch()
                    },
                    onVoiceSearchClick = onVoiceSearchClick,
                    downFocusRequester = FocusRequester.Default,
                    leftFocusRequester = leftFocusRequester,
                    inputTestTag = "epg_search_input",
                    modifier = Modifier.padding(horizontal = horizontalPad, vertical = 4.dp)
                )
            }

            // 3. Category Filter Pills Strip
            if (categories.size > 1) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusGroup(),
                    contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = categories,
                        key = { idx, cat -> "epg_cat_${idx}_${cat.lowercase(Locale.ROOT)}" }
                    ) { idx, cat ->
                        AetherTvFilterChip(
                            selected = selectedCategory.equals(cat, ignoreCase = true),
                            onClick = { onSelectCategory(cat) },
                            label = cat,
                            modifier = Modifier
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
                                .testTag("epg_cat_chip_$idx")
                        )
                    }
                }
            }

            if (visibleChannels.isEmpty()) {
                EmptyStateView(
                    icon = AetherIcons.tvGuide(false),
                    title = "Nessun Canale nella Guida",
                    subtitle = "Sincronizza la tua playlist o premi Aggiorna EPG per scaricare la guida programmi.",
                    actionLabel = "Aggiorna Guida TV",
                    onAction = onSyncEpg
                )
            } else {
                // 4. Column Headers (exact same 3-column visual language as Griglia Canali!)
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad + 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CANALE",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherTextMuted,
                            modifier = Modifier.weight(0.28f)
                        )
                        Text(
                            text = "IN ONDA ADESSO",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherTeal,
                            modifier = Modifier.weight(0.38f)
                        )
                        Text(
                            text = "A SEGUIRE · PALINSESTO",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherTextMuted,
                            modifier = Modifier.weight(0.34f)
                        )
                    }
                }

                // 5. Scrollable Liquid Glass Channel Schedule Rows
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    TvSmoothScrollContainer(pivotFraction = 0.24f) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .focusGroup()
                                .testTag("epg_channels_list"),
                            contentPadding = PaddingValues(
                                start = horizontalPad,
                                end = horizontalPad,
                                top = 4.dp,
                                bottom = if (isWide) 12.dp else 104.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = visibleChannels,
                                key = { _, ch -> "epg_row_${ch.id}" },
                                contentType = { _, _ -> "epg_schedule_row" }
                            ) { _, channel ->
                                val timeline = remember(channel, epgProgramsByChannel, nowNextEpg, nowMs) {
                                    resolveChannelTimeline(channel)
                                }
                                val isSelectedRow = focusedChannel?.streamId == channel.streamId
                                val activeProgOffset = if (isSelectedRow) {
                                    inspectedProgramIndex.coerceIn(0, (timeline.size - 1).coerceAtLeast(0))
                                } else 0

                                EpgGlassScheduleRow(
                                    channel = channel,
                                    timeline = timeline,
                                    activeProgIndex = activeProgOffset,
                                    isSelectedRow = isSelectedRow,
                                    isWide = isWide,
                                    nowMs = nowMs,
                                    timeFormatter = timeFormatter,
                                    onFocused = {
                                        if (focusedChannelId != channel.streamId) {
                                            focusedChannelId = channel.streamId
                                            inspectedProgramIndex = 0
                                        }
                                    },
                                    onStepProgram = { delta ->
                                        if (delta < 0) {
                                            if (inspectedProgramIndex > 0) {
                                                inspectedProgramIndex -= 1
                                                true
                                            } else {
                                                if (leftFocusRequester != FocusRequester.Default) {
                                                    runCatching { leftFocusRequester.requestFocus() }
                                                    true
                                                } else false
                                            }
                                        } else {
                                            if (inspectedProgramIndex < timeline.lastIndex) {
                                                inspectedProgramIndex += 1
                                                true
                                            } else false
                                        }
                                    },
                                    onClick = { onPlayChannel(channel) },
                                    modifier = Modifier.testTag("epg_channel_row_${channel.streamId}")
                                )
                            }
                        }
                    }
                }

                // 6. Pinned Bottom Frosted Liquid Glass Program Preview Bar (wide / TV)
                if (isWide && focusedChannel != null) {
                    EpgBottomPreviewCard(
                        channel = focusedChannel,
                        program = inspectedProgram,
                        programIndex = inspectedProgramIndex,
                        totalPrograms = focusedTimeline.size,
                        nowMs = nowMs,
                        timeFormatter = timeFormatter,
                        modifier = Modifier.padding(horizontal = horizontalPad, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EpgGlassScheduleRow(
    channel: Channel,
    timeline: List<EpgProgram>,
    activeProgIndex: Int,
    isSelectedRow: Boolean,
    isWide: Boolean,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    onFocused: () -> Unit,
    onStepProgram: (Int) -> Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val primaryProg = timeline.getOrNull(activeProgIndex) ?: timeline.firstOrNull()
    val nextProg = timeline.getOrNull(activeProgIndex + 1)
    val isLiveProg = primaryProg != null && primaryProg.isLiveAt(nowMs)
    val progress = if (isLiveProg && primaryProg != null) primaryProg.progressAt(nowMs) else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (isWide) 74.dp else 82.dp)
            .aetherGlass(
                shape = EpgRowShape,
                focused = focused,
                alpha = 0.88f,
                accentBorder = isSelectedRow
            )
            .then(
                if (isLiveProg && !focused) {
                    Modifier.background(
                        AetherLiveRowTint.copy(alpha = 0.14f),
                        EpgRowShape
                    )
                } else Modifier
            )
            .onFocusChanged { state ->
                val nowFocused = state.isFocused || state.hasFocus
                focused = nowFocused
                if (nowFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> onStepProgram(-1)
                        Key.DirectionRight -> onStepProgram(1)
                        else -> false
                    }
                } else false
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Column 1: Channel logo + number + name
                Row(
                    modifier = Modifier.weight(0.28f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(46.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (channel.logoUrl.isNotBlank()) {
                            AutoContrastTransparentLogo(
                                url = channel.logoUrl,
                                contentDescription = channel.name,
                                widthPx = 128,
                                heightPx = 128,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                            )
                        } else {
                            Text(
                                text = channel.name.take(2).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = channel.categoryName.ifBlank { "TV" },
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Column 2: Active / Inspected Program + Live Dot + Cyan Time + Violet-Cyan Progress Bar
                Column(
                    modifier = Modifier.weight(0.38f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isLiveProg) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(AetherLiveRed)
                            )
                        }
                        Text(
                            text = primaryProg?.title ?: "Diretta live",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (primaryProg != null) {
                        val timeRange = "${timeFormatter.format(Date(primaryProg.startTimeMs))} – ${timeFormatter.format(Date(primaryProg.endTimeMs))}"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = timeRange,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isLiveProg) AetherTeal else AetherIndigoLight
                            )
                            if (activeProgIndex > 0) {
                                Text(
                                    text = "+$activeProgIndex in palinsesto",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = AetherTextSecondary
                                )
                            }
                        }
                        if (isLiveProg) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(AetherWhite.copy(alpha = 0.14f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(AetherWavyProgressGradient)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Nessuna programmazione EPG disponibile",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextMuted,
                            maxLines = 1
                        )
                    }
                }

                // Column 3: Next Program in Schedule
                Column(
                    modifier = Modifier.weight(0.34f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (nextProg != null) {
                        Text(
                            text = nextProg.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = AetherWhite.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val nextTime = "${timeFormatter.format(Date(nextProg.startTimeMs))} – ${timeFormatter.format(Date(nextProg.endTimeMs))}"
                        Text(
                            text = "Dopo · $nextTime",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextSecondary,
                            maxLines = 1
                        )
                    } else {
                        Text(
                            text = "Programmazione continua",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextMuted
                        )
                    }
                }
            }
        } else {
            // Compact smartphone schedule card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (channel.logoUrl.isNotBlank()) {
                            AutoContrastTransparentLogo(
                                url = channel.logoUrl,
                                contentDescription = channel.name,
                                widthPx = 128,
                                heightPx = 128,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                            )
                        } else {
                            Text(
                                text = channel.name.take(2).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isLiveProg) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AetherLiveRed)
                                )
                            }
                            Text(
                                text = primaryProg?.title ?: "Diretta live",
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (primaryProg != null) {
                        Text(
                            text = timeFormatter.format(Date(primaryProg.startTimeMs)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AetherTeal
                        )
                    }
                }
                if (isLiveProg) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(AetherWhite.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(AetherWavyProgressGradient)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpgBottomPreviewCard(
    channel: Channel,
    program: EpgProgram?,
    programIndex: Int,
    totalPrograms: Int,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    modifier: Modifier = Modifier
) {
    val isLive = program != null && program.isLiveAt(nowMs)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = EpgPreviewShape,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .aetherFloatingSurface(shape = EpgPreviewShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    AutoContrastTransparentLogo(
                        url = channel.logoUrl,
                        contentDescription = channel.name,
                        widthPx = 128,
                        heightPx = 128,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                    )
                } else {
                    Text(
                        text = channel.name.take(2).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLive) {
                        Row(
                            modifier = Modifier
                                .clip(EpgPillShape)
                                .background(AetherLiveBadgeBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AetherLiveRed)
                            )
                            Text(
                                text = "IN ONDA",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = AetherWhite
                            )
                        }
                    }
                    Text(
                        text = program?.title ?: channel.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (program != null) {
                        Text(
                            text = "${timeFormatter.format(Date(program.startTimeMs))} – ${timeFormatter.format(Date(program.endTimeMs))}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AetherTeal
                        )
                    }
                }
                Text(
                    text = program?.description?.ifBlank {
                        "Premi OK su ${channel.name} per guardare subito in diretta."
                    } ?: "Premi OK su ${channel.name} per guardare subito in diretta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (totalPrograms > 1) {
                Box(
                    modifier = Modifier
                        .clip(EpgPillShape)
                        .background(AetherIndigo.copy(alpha = 0.24f))
                        .border(1.dp, AetherIndigoLight.copy(alpha = 0.45f), EpgPillShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${programIndex + 1}/$totalPrograms",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                }
            }
        }
    }
}
