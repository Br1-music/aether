package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealGlow
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val SLOT_MINUTES = 30
private const val TOTAL_SLOTS = 16 // 8 hours of Sky Go timeline
private const val EPG_GRID_PAGE_SIZE = 40
private val SLOT_WIDTH_DP = 172.dp
private val ROW_HEIGHT_DP = 76.dp
private val TIME_HEADER_HEIGHT_DP = 40.dp

/**
 * Sky Go–inspired horizontal EPG TV Guide Grid in Aether's Obsidian + Luminous Teal palette:
 * - Optional top Sky Go Hero Program Preview Panel (updates dynamically on D-Pad focus or tap)
 *   showing channel logo, number badge, IN ONDA / scheduled status, time range, synopsis,
 *   live progress bar, "A seguire" preview, and primary "Guarda Ora" action.
 * - Horizontally scrollable Category Pills bar (supports persisted category state) +
 *   Sky Go Quick Time-Jump chips ("Adesso", "Prima Serata 21:00", "+2 ore").
 * - Fixed left channel strip with vertical teal accent bar, 3-digit channel badge, logo tile,
 *   channel name, and favorite indicator.
 * - Right horizontally scrollable timeline with live highlight cards and continuous vertical
 *   Luminous Teal (#00E5B0) current-time beacon line.
 */
@Composable
fun AetherEpgTimelineGrid(
    channels: List<Channel>,
    epgProgramsByChannel: Map<String, List<EpgProgram>>,
    nowNextEpg: Map<String, ChannelEpgNowNext>,
    activeChannelId: String?,
    onSelectChannel: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    initialCategory: String = "Tutti",
    selectedCategory: String? = null,
    onCategoryChanged: ((String) -> Unit)? = null,
    showSkyHeroPreview: Boolean = true
) {
    val isTv = rememberIsTv()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.ITALIAN) }

    var internalFilter by remember(initialCategory) { mutableStateOf(initialCategory) }
    val selectedFilter = selectedCategory ?: internalFilter

    fun applyCategoryFilter(cat: String) {
        internalFilter = cat
        onCategoryChanged?.invoke(cat)
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Keep "On Air" vertical teal marker synced every 30s
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val categories = remember(channels) {
        val distinctCats = channels.map { it.categoryName }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("Tutti", "Preferiti") + distinctCats
    }

    val filteredChannels = remember(channels, selectedFilter) {
        when (selectedFilter) {
            "Tutti" -> channels
            "Preferiti" -> channels.filter { it.isFavorite }
            else -> channels.filter { it.categoryName == selectedFilter }
        }
    }

    var visibleLimit by remember(filteredChannels.size, selectedFilter) {
        mutableIntStateOf(EPG_GRID_PAGE_SIZE)
    }
    val visibleChannels = remember(filteredChannels, visibleLimit) {
        if (filteredChannels.size <= visibleLimit) filteredChannels else filteredChannels.take(visibleLimit)
    }

    // Track focused/highlighted channel & program for the Sky Go Hero Preview Panel
    var inspectedChannelId by remember(activeChannelId) { mutableStateOf(activeChannelId) }
    var inspectedProgram by remember { mutableStateOf<EpgProgram?>(null) }

    val heroChannelIndex = remember(visibleChannels, inspectedChannelId, activeChannelId) {
        val idxByInspected = inspectedChannelId?.let { id ->
            visibleChannels.indexOfFirst { it.streamId == id }
        } ?: -1
        when {
            idxByInspected >= 0 -> idxByInspected
            activeChannelId != null -> visibleChannels.indexOfFirst { it.streamId == activeChannelId }.coerceAtLeast(0)
            else -> 0
        }
    }
    val heroChannel = visibleChannels.getOrNull(heroChannelIndex)
    val heroNowNext = heroChannel?.let { nowNextEpg[it.epgChannelId.lowercase()] }
    val resolvedHeroProgram = remember(heroChannel?.streamId, inspectedProgram, heroNowNext) {
        val match = inspectedProgram?.takeIf { prog ->
            heroChannel != null && prog.channelEpgId.equals(heroChannel.epgChannelId, ignoreCase = true)
        }
        match ?: heroNowNext?.now
    }

    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()

    val loadMore: () -> Unit = {
        if (visibleLimit < filteredChannels.size) {
            visibleLimit = (visibleLimit + EPG_GRID_PAGE_SIZE).coerceAtMost(filteredChannels.size)
        }
    }

    LazyListPaginationEffect(
        listState = listState,
        loadedCount = visibleChannels.size,
        totalCount = filteredChannels.size,
        prefetchBuffer = 8,
        onLoadMore = loadMore
    )

    // Align timeline window to 30-minute boundary before current time
    val halfHourMs = SLOT_MINUTES * 60_000L
    val windowStartMs = remember(nowMs / halfHourMs) {
        ((nowMs / halfHourMs) - 1L) * halfHourMs
    }
    val windowEndMs = windowStartMs + (TOTAL_SLOTS * halfHourMs)

    val dpPerMinute = SLOT_WIDTH_DP.value / SLOT_MINUTES.toFloat()
    val totalTimelineWidthDp = (SLOT_WIDTH_DP.value * TOTAL_SLOTS).dp
    val leftColumnWidthDp = if (isTv) 216.dp else 158.dp

    val minutesSinceStart = ((nowMs - windowStartMs).coerceIn(0L, windowEndMs - windowStartMs)) / 60_000f
    val onAirOffsetPx = with(density) { (minutesSinceStart * dpPerMinute).dp.toPx() }
    val leadOffsetPx = with(density) { 80.dp.toPx() }

    fun scrollToTimestamp(targetMs: Long) {
        val clamped = targetMs.coerceIn(windowStartMs, windowEndMs)
        val mins = (clamped - windowStartMs) / 60_000f
        val targetPx = (with(density) { (mins * dpPerMinute).dp.toPx() } - leadOffsetPx)
            .roundToInt()
            .coerceAtLeast(0)
        scope.launch {
            horizontalScrollState.animateScrollTo(targetPx)
        }
    }

    fun primeTimeTimestampMs(): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayPrime = cal.timeInMillis
        return when {
            todayPrime in windowStartMs..windowEndMs -> todayPrime
            todayPrime + 86_400_000L in windowStartMs..windowEndMs -> todayPrime + 86_400_000L
            else -> (nowMs + 3 * 3_600_000L).coerceAtMost(windowEndMs)
        }
    }

    // Scroll timeline on open so "On Air" line sits cleanly near left third
    LaunchedEffect(Unit) {
        val targetScroll = (onAirOffsetPx - leadOffsetPx).roundToInt().coerceAtLeast(0)
        horizontalScrollState.scrollTo(targetScroll)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sky Go Hero Program Preview Panel (focused/selected channel + live or upcoming show synopsis)
        if (showSkyHeroPreview && heroChannel != null) {
            SkyGoEpgHeroPreviewPanel(
                channel = heroChannel,
                channelNumber = if (heroChannel.channelNumber > 0) heroChannel.channelNumber else (heroChannelIndex + 1),
                program = resolvedHeroProgram,
                nextProgram = heroNowNext?.next,
                nowMs = nowMs,
                timeFormatter = timeFormatter,
                onWatchNow = { onSelectChannel(heroChannel) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Sky Go Category Pills + Quick Time-Jump Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("epg_category_pills_row")
            ) {
                items(
                    items = categories,
                    key = { it },
                    contentType = { "epg_filter_pill" }
                ) { cat ->
                    val isFavorites = cat == "Preferiti"
                    AetherTvFilterChip(
                        selected = selectedFilter == cat,
                        onClick = { applyCategoryFilter(cat) },
                        label = cat,
                        leadingIcon = if (isFavorites) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("epg_cat_pill_$cat")
                    )
                }
            }

            // Sky Go Quick Time-Jump Pills
            Row(
                modifier = Modifier
                    .padding(end = 16.dp)
                    .testTag("epg_sky_time_jumps"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkyGoTimeJumpPill(
                    label = "Adesso",
                    icon = Icons.Rounded.AccessTime,
                    highlighted = true,
                    onClick = { scrollToTimestamp(nowMs) },
                    modifier = Modifier.testTag("epg_jump_now")
                )
                SkyGoTimeJumpPill(
                    label = "21:00",
                    icon = Icons.Rounded.NightsStay,
                    highlighted = false,
                    onClick = { scrollToTimestamp(primeTimeTimestampMs()) },
                    modifier = Modifier.testTag("epg_jump_primetime")
                )
                if (isTv) {
                    SkyGoTimeJumpPill(
                        label = "+2h",
                        icon = Icons.Rounded.Schedule,
                        highlighted = false,
                        onClick = { scrollToTimestamp(nowMs + 2 * 3_600_000L) },
                        modifier = Modifier.testTag("epg_jump_plus_2h")
                    )
                }
            }
        }

        HorizontalDivider(color = AetherGlassBorder, thickness = 1.dp)

        // Split Timeline Container: Fixed Left Channel Header/Column + Right Scrollable Time Grid + On-Air Teal Line
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Time Slots Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TIME_HEADER_HEIGHT_DP)
                        .background(AetherNight.copy(alpha = 0.84f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(leftColumnWidthDp)
                            .fillMaxHeight()
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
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
                                text = "OGGI • ${timeFormatter.format(Date(nowMs))}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherTeal,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(AetherGlassBorder)
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        for (slotIndex in 0 until TOTAL_SLOTS) {
                            val slotTimeMs = windowStartMs + (slotIndex * halfHourMs)
                            val isCurrentSlot = nowMs in slotTimeMs until (slotTimeMs + halfHourMs)
                            Box(
                                modifier = Modifier
                                    .width(SLOT_WIDTH_DP)
                                    .fillMaxHeight()
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = timeFormatter.format(Date(slotTimeMs)),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isCurrentSlot) AetherTeal else AetherTextSecondary,
                                    fontWeight = if (isCurrentSlot) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = AetherGlassBorder, thickness = 1.dp)

                // Channel + Program Rows
                if (visibleChannels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nessun canale in questa categoria",
                            style = MaterialTheme.typography.bodyLarge,
                            color = AetherTextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("epg_timeline_list")
                    ) {
                        itemsIndexed(
                            items = visibleChannels,
                            key = { _, ch -> ch.id },
                            contentType = { _, _ -> "epg_grid_row" }
                        ) { index, channel ->
                            val isPlayingChannel = activeChannelId != null && channel.streamId == activeChannelId
                            val isInspectedChannel = heroChannel?.streamId == channel.streamId
                            val epgKey = channel.epgChannelId.lowercase()
                            val programs = remember(epgKey, epgProgramsByChannel, windowStartMs, windowEndMs) {
                                epgProgramsByChannel[epgKey].orEmpty()
                                    .filter { it.endTimeMs > windowStartMs && it.startTimeMs < windowEndMs }
                                    .sortedBy { it.startTimeMs }
                            }
                            val fallbackNowNext = nowNextEpg[epgKey]

                            EpgTimelineChannelRow(
                                channelNumber = if (channel.channelNumber > 0) channel.channelNumber else (index + 1),
                                channel = channel,
                                isPlayingChannel = isPlayingChannel,
                                isInspectedChannel = isInspectedChannel,
                                programs = programs,
                                fallbackNowNext = fallbackNowNext,
                                windowStartMs = windowStartMs,
                                windowEndMs = windowEndMs,
                                nowMs = nowMs,
                                dpPerMinute = dpPerMinute,
                                totalTimelineWidthDp = totalTimelineWidthDp,
                                leftColumnWidthDp = leftColumnWidthDp,
                                horizontalScrollState = horizontalScrollState,
                                timeFormatter = timeFormatter,
                                onInspectChannelAndProgram = { ch, prog ->
                                    inspectedChannelId = ch.streamId
                                    inspectedProgram = prog
                                },
                                onSelectChannel = { onSelectChannel(channel) },
                                onClickProgram = { prog ->
                                    val isLive = prog?.isLiveAt(nowMs) != false
                                    if (isLive || !showSkyHeroPreview || (inspectedChannelId == channel.streamId && inspectedProgram?.id == prog?.id)) {
                                        onSelectChannel(channel)
                                    } else {
                                        inspectedChannelId = channel.streamId
                                        inspectedProgram = prog
                                    }
                                }
                            )
                            HorizontalDivider(color = AetherGlassBorder.copy(alpha = 0.7f), thickness = 0.75.dp)
                        }

                        if (filteredChannels.size > EPG_GRID_PAGE_SIZE) {
                            item(
                                key = "epg_grid_footer",
                                contentType = "pagination_footer"
                            ) {
                                LazyPaginationFooter(
                                    loadedCount = visibleChannels.size,
                                    totalCount = filteredChannels.size,
                                    itemLabel = "canali",
                                    onLoadMore = loadMore
                                )
                            }
                        }
                    }
                }
            }

            // Continuous Vertical Teal "On Air" Current-Time Line spanning the entire timeline area
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = leftColumnWidthDp + 1.dp)
                    .clipToBounds()
            ) {
                val indicatorX = (onAirOffsetPx - horizontalScrollState.value).roundToInt()
                if (indicatorX >= -12) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(indicatorX - 3, 0) }
                            .width(6.dp)
                            .fillMaxHeight()
                            .background(AetherTealGlow.copy(alpha = 0.32f))
                    )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(indicatorX - 1, 0) }
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(AetherTeal)
                            .testTag("epg_on_air_teal_line")
                    )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(indicatorX - 5, (TIME_HEADER_HEIGHT_DP.value * density.density / 2f).roundToInt() - 5) }
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(AetherTeal)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }
            }
        }
    }
}

/**
 * Sky Go–style Hero Preview Panel positioned above the TV Guide grid.
 * Displays the currently focused or selected channel & program details with live progress,
 * synopsis, upcoming show, and instant "Guarda Ora" playback CTA.
 */
@Composable
private fun SkyGoEpgHeroPreviewPanel(
    channel: Channel,
    channelNumber: Int,
    program: EpgProgram?,
    nextProgram: EpgProgram?,
    nowMs: Long,
    timeFormatter: SimpleDateFormat,
    onWatchNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    val isLive = program?.isLiveAt(nowMs) ?: true
    val title = program?.title?.takeIf { it.isNotBlank() } ?: "Diretta • ${channel.name}"
    val synopsis = program?.description?.takeIf { it.isNotBlank() }
        ?: nextProgram?.let { "A seguire: ${it.title} alle ${timeFormatter.format(Date(it.startTimeMs))}" }
        ?: "Trasmissione in diretta su ${channel.name}"
    val timeLabel = program?.let {
        "${timeFormatter.format(Date(it.startTimeMs))} – ${timeFormatter.format(Date(it.endTimeMs))}"
    } ?: channel.categoryName.ifBlank { "Live TV" }
    val remainingMinutes = if (program != null && isLive) {
        ((program.endTimeMs - nowMs).coerceAtLeast(0L) / 60_000L).toInt()
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        AetherSurfaceElevated.copy(alpha = 0.94f),
                        AetherNight.copy(alpha = 0.92f),
                        AetherVoid.copy(alpha = 0.90f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        AetherTeal.copy(alpha = 0.45f),
                        AetherGlassBorder,
                        AetherGlassBorder
                    )
                ),
                shape = shape
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("epg_sky_hero_preview")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left: Channel Number Badge + Crisp Logo Tile
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, AetherTeal.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (channel.logoUrl.isNotBlank()) {
                        val logoRequest = rememberBoundedImageRequest(channel.logoUrl, 160, 160)
                        AsyncImage(
                            model = logoRequest,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = channel.name,
                            tint = AetherTeal,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AetherTealSubtle)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = String.format("%03d", channelNumber),
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Center: Live/Scheduled Badge, Program Title, Synopsis, Live Progress & Up Next
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isLive) AetherLiveRed.copy(alpha = 0.22f)
                                else AetherTealSubtle
                            )
                            .border(
                                width = 0.8.dp,
                                color = if (isLive) AetherLiveRed.copy(alpha = 0.7f) else AetherTeal.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isLive) AetherLiveRed else AetherTeal)
                        )
                        Text(
                            text = if (isLive) "IN ONDA" else "IN PROGRAMMA",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "• $timeLabel" + (remainingMinutes?.let { " (-${it}m)" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = synopsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (program != null && isLive) {
                        Box(modifier = Modifier.weight(1f)) {
                            EpgProgressBar(progress = program.progressAt(nowMs), height = 3.5.dp)
                        }
                    }
                    if (nextProgram != null) {
                        Text(
                            text = "A seguire: ${nextProgram.title} (${timeFormatter.format(Date(nextProgram.startTimeMs))})",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Right: Primary Luminous Teal "Guarda Ora" Action Pill
            var watchFocused by remember { mutableStateOf(false) }
            val watchShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(watchShape)
                    .background(if (watchFocused) Color.White else AetherTeal, watchShape)
                    .border(
                        width = if (watchFocused) 2.dp else 0.dp,
                        color = if (watchFocused) AetherTeal else Color.Transparent,
                        shape = watchShape
                    )
                    .dpadActivatable(
                        onActivate = onWatchNow,
                        onFocusChange = { watchFocused = it }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = AetherOnTeal),
                        role = Role.Button,
                        onClick = onWatchNow
                    )
                    .padding(horizontal = 16.dp)
                    .testTag("epg_sky_hero_watch_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Guarda Ora",
                    tint = AetherOnTeal,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Guarda",
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherOnTeal,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SkyGoTimeJumpPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = CircleShape
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(
                when {
                    focused -> AetherTeal
                    highlighted -> AetherTealSubtle
                    else -> AetherGlassPanel
                },
                shape
            )
            .border(
                width = if (focused || highlighted) 1.2.dp else 0.8.dp,
                color = if (focused || highlighted) AetherTeal else AetherGlassBorder,
                shape = shape
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = AetherTeal),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (focused) AetherOnTeal else if (highlighted) AetherTeal else AetherTextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (focused) AetherOnTeal else if (highlighted) AetherTeal else AetherTextPrimary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EpgTimelineChannelRow(
    channelNumber: Int,
    channel: Channel,
    isPlayingChannel: Boolean,
    isInspectedChannel: Boolean,
    programs: List<EpgProgram>,
    fallbackNowNext: ChannelEpgNowNext?,
    windowStartMs: Long,
    windowEndMs: Long,
    nowMs: Long,
    dpPerMinute: Float,
    totalTimelineWidthDp: Dp,
    leftColumnWidthDp: Dp,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    timeFormatter: SimpleDateFormat,
    onInspectChannelAndProgram: (Channel, EpgProgram?) -> Unit,
    onSelectChannel: () -> Unit,
    onClickProgram: (EpgProgram?) -> Unit
) {
    var rowFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT_DP)
            .background(
                if (isInspectedChannel) AetherTeal.copy(alpha = 0.04f) else Color.Transparent
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Fixed Left Column: Sky Go Channel Strip (accent bar + logo + 3-digit badge + name)
        val channelShape = RoundedCornerShape(12.dp)
        val highlightChannel = isPlayingChannel || rowFocused || isInspectedChannel
        Box(
            modifier = Modifier
                .width(leftColumnWidthDp)
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .clip(channelShape)
                .background(
                    when {
                        isPlayingChannel -> AetherTealSubtle
                        rowFocused -> Color.White.copy(alpha = 0.13f)
                        isInspectedChannel -> AetherSurfaceElevated.copy(alpha = 0.85f)
                        else -> AetherGlassPanel
                    },
                    channelShape
                )
                .border(
                    width = if (isPlayingChannel || rowFocused) 1.6.dp else 0.9.dp,
                    color = when {
                        isPlayingChannel || rowFocused -> AetherTeal
                        isInspectedChannel -> AetherTeal.copy(alpha = 0.45f)
                        else -> AetherGlassBorder
                    },
                    shape = channelShape
                )
                .dpadActivatable(
                    onActivate = onSelectChannel,
                    onFocusChange = { focused ->
                        rowFocused = focused
                        if (focused) {
                            onInspectChannelAndProgram(channel, fallbackNowNext?.now ?: programs.firstOrNull { it.isLiveAt(nowMs) })
                        }
                    }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = AetherTeal),
                    role = Role.Button,
                    onClick = onSelectChannel
                )
                .testTag("epg_channel_cell_${channel.streamId}")
        ) {
            if (highlightChannel) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(AetherTeal)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 9.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (channel.logoUrl.isNotBlank()) {
                        val logoRequest = rememberBoundedImageRequest(channel.logoUrl, 128, 128)
                        AsyncImage(
                            model = logoRequest,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = channel.name,
                            tint = if (isPlayingChannel) AetherTeal else AetherTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = String.format("%03d", channelNumber),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (highlightChannel) AetherTeal else AetherTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        if (isPlayingChannel) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AetherLiveRed)
                            )
                        } else if (channel.isFavorite) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = AetherLiveRed,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = AetherTextPrimary,
                        fontWeight = if (highlightChannel) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(AetherGlassBorder)
        )

        // Right Horizontally Scrollable Program Blocks Timeline
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(horizontalScrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(totalTimelineWidthDp)
                    .fillMaxHeight()
            ) {
                for (slotIndex in 1 until TOTAL_SLOTS) {
                    Box(
                        modifier = Modifier
                            .offset(x = (SLOT_WIDTH_DP.value * slotIndex).dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(AetherGlassBorder.copy(alpha = 0.45f))
                    )
                }

                if (programs.isNotEmpty()) {
                    programs.forEach { program ->
                        val clampedStart = program.startTimeMs.coerceAtLeast(windowStartMs)
                        val clampedEnd = program.endTimeMs.coerceAtMost(windowEndMs)
                        val offsetMinutes = (clampedStart - windowStartMs) / 60_000f
                        val durationMinutes = ((clampedEnd - clampedStart) / 60_000f).coerceAtLeast(12f)
                        val xDp = (offsetMinutes * dpPerMinute).dp
                        val widthDp = (durationMinutes * dpPerMinute).dp
                        val isAiringNow = program.isLiveAt(nowMs)

                        EpgProgramSlotCard(
                            title = program.title,
                            timeRange = "${timeFormatter.format(Date(program.startTimeMs))} – ${timeFormatter.format(Date(program.endTimeMs))}",
                            isAiringNow = isAiringNow,
                            progress = if (isAiringNow) program.progressAt(nowMs) else 0f,
                            onFocus = { onInspectChannelAndProgram(channel, program) },
                            onClick = { onClickProgram(program) },
                            modifier = Modifier
                                .offset(x = xDp)
                                .width(widthDp)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    val fallbackProgram = fallbackNowNext?.now
                    val fallbackTitle = fallbackProgram?.title?.takeIf { it.isNotBlank() }
                        ?: "Diretta • ${channel.name}"
                    val fallbackSubtitle = fallbackProgram?.let {
                        "${timeFormatter.format(Date(it.startTimeMs))} – ${timeFormatter.format(Date(it.endTimeMs))}"
                    } ?: channel.categoryName.ifBlank { "In onda ora" }
                    val fallbackProgress = fallbackProgram?.progressAt(nowMs) ?: 0.45f

                    EpgProgramSlotCard(
                        title = fallbackTitle,
                        timeRange = fallbackSubtitle,
                        isAiringNow = true,
                        progress = fallbackProgress,
                        onFocus = { onInspectChannelAndProgram(channel, fallbackProgram) },
                        onClick = { onClickProgram(fallbackProgram) },
                        modifier = Modifier
                            .offset(x = 0.dp)
                            .width((SLOT_WIDTH_DP.value * 3f).dp)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun EpgProgramSlotCard(
    title: String,
    timeRange: String,
    isAiringNow: Boolean,
    progress: Float,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)

    Box(
        modifier = modifier
            .padding(horizontal = 3.dp, vertical = 6.dp)
            .clip(shape)
            .background(
                when {
                    focused -> AetherTealSubtle
                    isAiringNow -> AetherSurfaceElevated.copy(alpha = 0.90f)
                    else -> AetherGlassPanel.copy(alpha = 0.72f)
                },
                shape
            )
            .border(
                width = if (focused) 1.6.dp else if (isAiringNow) 1.1.dp else 0.8.dp,
                color = when {
                    focused -> AetherTeal
                    isAiringNow -> AetherTeal.copy(alpha = 0.50f)
                    else -> AetherGlassBorder
                },
                shape = shape
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isFocused ->
                    focused = isFocused
                    if (isFocused) onFocus()
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = AetherTeal),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        if (isAiringNow || focused) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(if (focused) AetherTeal else AetherTeal.copy(alpha = 0.75f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 11.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextPrimary,
                    fontWeight = if (isAiringNow || focused) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isAiringNow) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(AetherLiveRed)
                        )
                    }
                    Text(
                        text = timeRange,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAiringNow) AetherTeal else AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isAiringNow) {
                EpgProgressBar(
                    progress = progress,
                    height = 3.dp
                )
            }
        }
    }
}
