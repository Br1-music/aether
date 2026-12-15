package com.example.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.ui.components.AetherIcons
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.home.LiveTvTab
import com.example.ui.theme.AetherPillFocusedInk
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherLiquidGlassPill
import kotlinx.coroutines.delay

private val OverlayEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val OverlayCategoryRowShape = RoundedCornerShape(12.dp)
private val OverlayCategoryRowRest = Color(0x14FFFFFF)
private val OverlayCategoryRowSelected = Color(0x24FFFFFF)
private val OverlayCategoryRowFocused = Color(0x36FFFFFF)
private val OverlayCategoryFocusRim = Color(0xE6FFFFFF)

private data class OverlayCategoryEntry(
    val name: String,
    val count: Int
)

/**
 * Ultra-transparent Live TV Channel Grid Overlay rendered directly over the live playing video.
 * Features deterministic D-Pad focus recovery across async catalog loads and category switches,
 * plus inline live-as-you-type channel search with zero popups or modal dialogs.
 */
@Composable
fun PlayerEpgOverlay(
    channels: List<Channel>,
    epgProgramsByChannel: Map<String, List<EpgProgram>>,
    nowNextEpg: Map<String, ChannelEpgNowNext>,
    activeChannelId: String?,
    activeChannelName: String,
    focusRequester: FocusRequester,
    onSelectChannel: (Channel) -> Unit,
    onClose: () -> Unit,
    onToggleFavorite: (Channel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val overscanPadding = rememberTvOverscanPadding()

    var selectedCategory by remember { mutableStateOf("Tutti") }
    var hasSyncedInitialCategory by remember(activeChannelId) { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var debouncedSearchQuery by remember { mutableStateOf("") }
    var isSearchVisible by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var hasFocusInsideOverlay by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedSearchQuery = ""
        } else {
            delay(300L)
            debouncedSearchQuery = searchQuery.trim()
        }
    }

    val categoryListFocusRequester = remember { FocusRequester() }

    // Synchronize the active channel's category once when channels arrive asynchronously
    // (never overwrite a category explicitly selected by the user afterwards).
    LaunchedEffect(channels, activeChannelId) {
        if (!hasSyncedInitialCategory && channels.isNotEmpty()) {
            val activeChannel = channels.firstOrNull { it.streamId == activeChannelId }
            val resolved = activeChannel?.categoryName?.trim()?.takeIf { it.isNotBlank() } ?: "Tutti"
            selectedCategory = resolved
            hasSyncedInitialCategory = true
        }
    }

    // Preserve original playlist category ordering
    val categories = remember(channels) {
        val counts = LinkedHashMap<String, Int>()
        channels.forEach { ch ->
            val cat = ch.categoryName.trim().ifBlank { "Generale" }
            counts[cat] = (counts[cat] ?: 0) + 1
        }
        buildList {
            add(OverlayCategoryEntry("Tutti", channels.size))
            counts.forEach { (name, count) -> add(OverlayCategoryEntry(name, count)) }
        }
    }

    val filteredChannels = remember(channels, selectedCategory, favoritesOnly, debouncedSearchQuery) {
        val q = debouncedSearchQuery
        channels.filter { ch ->
            val matchesCat = selectedCategory.equals("Tutti", ignoreCase = true) ||
                ch.categoryName.trim().equals(selectedCategory, ignoreCase = true)
            val matchesFav = !favoritesOnly || ch.isFavorite
            val matchesQuery = q.isBlank() ||
                ch.name.contains(q, ignoreCase = true) ||
                ch.categoryName.contains(q, ignoreCase = true)
            matchesCat && matchesFav && matchesQuery
        }
    }

    // Focus watchdog: guarantees the D-Pad cursor NEVER vanishes when entering from the player,
    // when the channel list finishes loading asynchronously, or when toggling Categories <-> Channels.
    LaunchedEffect(
        showCategoryPicker,
        isSearchVisible,
        selectedCategory,
        filteredChannels.size,
        hasFocusInsideOverlay
    ) {
        if (isSearchVisible) return@LaunchedEffect
        if (!hasFocusInsideOverlay) {
            repeat(10) { attempt ->
                withFrameNanos { }
                if (hasFocusInsideOverlay || isSearchVisible) return@LaunchedEffect
                val target = if (showCategoryPicker) categoryListFocusRequester else focusRequester
                val ok = runCatching {
                    target.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) return@LaunchedEffect
                if (attempt >= 1) delay(35L)
            }
        }
    }

    BackHandler(enabled = isSearchVisible || searchQuery.isNotBlank() || showCategoryPicker) {
        when {
            isSearchVisible || searchQuery.isNotBlank() -> {
                searchQuery = ""
                isSearchVisible = false
            }
            showCategoryPicker -> showCategoryPicker = false
        }
    }

    // Soft borderless translucent video backdrop so the live channel stays subtly visible behind the frosted grid
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xBD0A0D20),
                        Color(0xA80B1026),
                        Color(0xC9090B1C)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(overscanPadding)
            .focusGroup()
            .onFocusChanged { state -> hasFocusInsideOverlay = state.hasFocus }
            .testTag("player_epg_overlay")
    ) {
        AnimatedContent(
            targetState = showCategoryPicker,
            transitionSpec = {
                fadeIn(tween(100, easing = OverlayEase)) togetherWith
                    fadeOut(tween(70, easing = OverlayEase))
            },
            label = "player_overlay_grid_categories_transition"
        ) { showingCategories ->
            if (showingCategories) {
                OverlayFrostedCategoryPicker(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    activeChannelName = activeChannelName,
                    firstItemFocusRequester = categoryListFocusRequester,
                    onSelectCategory = { cat ->
                        selectedCategory = cat
                        favoritesOnly = false
                        showCategoryPicker = false
                    },
                    onBackToGrid = { showCategoryPicker = false },
                    onClose = onClose
                )
            } else {
                LiveTvTab(
                    channels = filteredChannels,
                    totalCount = filteredChannels.size,
                    selectedCategory = selectedCategory,
                    favoritesOnly = favoritesOnly,
                    searchQuery = searchQuery,
                    nowNextEpg = nowNextEpg,
                    epgProgramsByChannel = epgProgramsByChannel,
                    onOpenCategories = {
                        isSearchVisible = false
                        showCategoryPicker = true
                    },
                    onToggleFavoritesOnly = { favoritesOnly = !favoritesOnly },
                    onOpenSearch = { isSearchVisible = true },
                    onClearSearch = { searchQuery = "" },
                    onToggleFavorite = onToggleFavorite,
                    onPlayChannel = onSelectChannel,
                    onLoadMore = {},
                    onSyncRequest = {},
                    topContentFocusRequester = focusRequester,
                    initialSelectedStreamId = activeChannelId,
                    onCloseOverlay = onClose,
                    isSearchVisible = isSearchVisible,
                    onSearchQueryChange = { query -> searchQuery = query },
                    onCloseSearch = { isSearchVisible = false },
                    autoRequestFocusOnContentReady = !isSearchVisible
                )
            }
        }
    }
}

@Composable
private fun OverlayFrostedCategoryPicker(
    categories: List<OverlayCategoryEntry>,
    selectedCategory: String,
    activeChannelName: String,
    firstItemFocusRequester: FocusRequester,
    onSelectCategory: (String) -> Unit,
    onBackToGrid: () -> Unit,
    onClose: () -> Unit
) {
    val selectedIdx = remember(categories, selectedCategory) {
        categories.indexOfFirst { it.name.equals(selectedCategory, ignoreCase = true) }
            .takeIf { it >= 0 } ?: 0
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedIdx - 2).coerceAtLeast(0)
    )
    val isTv = rememberIsTv()
    val fallbackBackFocusRequester = remember { FocusRequester() }

    // Scroll to the previously selected category FIRST so its item is guaranteed to be composed,
    // then retry focus across frames so transitions NEVER drop the D-Pad cursor.
    LaunchedEffect(selectedIdx, categories.size) {
        if (categories.isNotEmpty()) {
            runCatching { listState.scrollToItem((selectedIdx - 2).coerceAtLeast(0)) }
        }
        repeat(12) { attempt ->
            withFrameNanos { }
            val focusedTarget = if (categories.isNotEmpty()) {
                runCatching {
                    firstItemFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            if (focusedTarget) return@LaunchedEffect
            if (attempt >= 2) {
                delay(35L)
            }
        }
        runCatching { fallbackBackFocusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isTv) 24.dp else 14.dp,
                vertical = if (isTv) 14.dp else 10.dp
            )
            .testTag("player_overlay_categories_picker")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Categorie Canali",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (activeChannelName.isNotBlank()) {
                        "In onda: $activeChannelName · ${(categories.size - 1).coerceAtLeast(0)} categorie"
                    } else {
                        "${(categories.size - 1).coerceAtLeast(0)} categorie disponibili"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlayHeaderFrostedPill(
                    icon = AetherIcons.back,
                    label = "Canali",
                    onClick = onBackToGrid,
                    modifier = Modifier
                        .focusRequester(fallbackBackFocusRequester)
                        .testTag("player_overlay_categories_back")
                )
                OverlayHeaderFrostedPill(
                    icon = AetherIcons.close,
                    label = "",
                    onClick = onClose,
                    modifier = Modifier.testTag("player_epg_overlay_close")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        TvSmoothScrollContainer(pivotFraction = 0.30f) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = categories,
                    key = { _, item -> item.name }
                ) { index, entry ->
                    val isSelected = entry.name.equals(selectedCategory, ignoreCase = true)
                    var focused by remember { mutableStateOf(false) }
                    val bg = when {
                        focused -> OverlayCategoryRowFocused
                        isSelected -> OverlayCategoryRowSelected
                        else -> OverlayCategoryRowRest
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(OverlayCategoryRowShape)
                            .background(bg, OverlayCategoryRowShape)
                            .then(
                                if (focused) {
                                    Modifier.border(1.4.dp, OverlayCategoryFocusRim, OverlayCategoryRowShape)
                                } else {
                                    Modifier
                                }
                            )
                            .then(if (index == selectedIdx) Modifier.focusRequester(firstItemFocusRequester) else Modifier)
                            .onFocusChanged { focused = it.isFocused || it.hasFocus }
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                                    onSelectCategory(entry.name)
                                    true
                                } else {
                                    false
                                }
                            }
                            .dpadActivatable(onActivate = { onSelectCategory(entry.name) })
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { onSelectCategory(entry.name) }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected || focused) AetherWhite else AetherWhite.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "${entry.count}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (focused) AetherWhite else AetherTeal
                        )
                    }
                }
            }
        }

        if (isTv) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "↕ scegli categoria   ·   OK / → apri canali   ·   Indietro torna alla griglia",
                style = MaterialTheme.typography.labelSmall,
                color = AetherTextMuted,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun OverlayHeaderFrostedPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    val ink = if (focused) AetherPillFocusedInk else AetherWhite

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
            .aetherLiquidGlassPill(
                shape = shape,
                focused = focused,
                transparentPlayer = true
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .dpadActivatable(onActivate = onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = if (label.isNotBlank()) 14.dp else 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { "Chiudi" },
            tint = ink,
            modifier = Modifier.size(16.dp)
        )
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = ink
            )
        }
    }
}
