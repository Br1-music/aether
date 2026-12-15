package com.example.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.components.dpadActivatable
import com.example.ui.i18n.aetherStrings
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.components.AetherIcons
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherLiquidGlassPill

enum class MediaSortOrder(val label: String, val shortLabel: String) {
    TITLE_ASC("Nome (A → Z)", "A → Z"),
    TITLE_DESC("Nome (Z → A)", "Z → A"),
    RECENTLY_ADDED("Ultime aggiunte", "Ultime aggiunte"),
    RELEASE_YEAR_DESC("Data uscita (Più recenti)", "Più recenti"),
    RELEASE_YEAR_ASC("Data uscita (Meno recenti)", "Meno recenti"),
    RATING_DESC("Valutazione (Più votati)", "Più votati");

    fun icon(): ImageVector = when (this) {
        TITLE_ASC, TITLE_DESC -> Icons.Rounded.SortByAlpha
        RECENTLY_ADDED -> Icons.Rounded.NewReleases
        RELEASE_YEAR_DESC -> Icons.Rounded.CalendarMonth
        RELEASE_YEAR_ASC -> AetherIcons.clockHistory
        RATING_DESC -> AetherIcons.star
    }
}

enum class MediaYearFilter(val label: String, val minYear: Int, val maxYear: Int) {
    ALL("Tutti", 0, 9999),
    FROM_2025("2025+", 2025, 9999),
    FROM_2024("2024+", 2024, 9999),
    FROM_2020("Dal 2020", 2020, 9999),
    CLASSIC("Prima 2020", 1, 2019)
}

enum class MediaRatingFilter(val label: String, val minRating: Double) {
    ALL("Tutti", 0.0),
    SEVEN_PLUS("★ 7+", 7.0),
    EIGHT_PLUS("★ 8+", 8.0)
}

data class CatalogFilterState(
    val sortOrder: MediaSortOrder = MediaSortOrder.TITLE_ASC,
    val yearFilter: MediaYearFilter = MediaYearFilter.ALL,
    val ratingFilter: MediaRatingFilter = MediaRatingFilter.ALL
) {
    val hasActiveFilters: Boolean
        get() = sortOrder != MediaSortOrder.TITLE_ASC ||
            yearFilter != MediaYearFilter.ALL ||
            ratingFilter != MediaRatingFilter.ALL

    val activeCount: Int
        get() = listOf(
            sortOrder != MediaSortOrder.TITLE_ASC,
            yearFilter != MediaYearFilter.ALL,
            ratingFilter != MediaRatingFilter.ALL
        ).count { it }
}

/**
 * Collapsible top-bar Sort & Filter selector for Movies (VOD) and TV Series.
 * Matches the non-invasive ghost circular button and rounded glassmorphic popover
 * aesthetic used by ChannelViewModeSelector, fully navigable via touch and TV D-Pad.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogSortFilterSelector(
    filterState: CatalogFilterState,
    onSelectSortOrder: (MediaSortOrder) -> Unit,
    onSelectYearFilter: (MediaYearFilter) -> Unit,
    onSelectRatingFilter: (MediaRatingFilter) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var triggerFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val popupOffsetY = with(density) { 52.dp.roundToPx() }
    val isActive = filterState.hasActiveFilters

    val triggerBg by animateColorAsState(
        targetValue = when {
            expanded || triggerFocused -> com.example.ui.theme.AetherButtonFocused
            isActive -> com.example.ui.theme.AetherButtonSelected
            else -> com.example.ui.theme.AetherButtonRest
        },
        animationSpec = tween(110),
        label = "catalog_filter_trigger_bg"
    )
    val triggerBorder by animateColorAsState(
        targetValue = when {
            expanded || triggerFocused -> com.example.ui.theme.AetherButtonBorderFocused
            isActive -> AetherTeal.copy(alpha = 0.65f)
            else -> com.example.ui.theme.AetherButtonBorderRest
        },
        animationSpec = tween(110),
        label = "catalog_filter_trigger_border"
    )

    Box {
        Box(
            modifier = modifier
                .size(38.dp)
                .aetherLiquidGlassPill(
                    shape = CircleShape,
                    selected = isActive,
                    focused = expanded || triggerFocused,
                    alpha = 0.94f,
                    borderWidth = if (expanded || triggerFocused) 1.8.dp else 1.dp
                )
                .dpadActivatable(
                    onActivate = { expanded = !expanded },
                    onFocusChange = { triggerFocused = it }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = { expanded = !expanded }
                )
                .testTag("catalog_sort_filter_toggle"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.Tune else Icons.AutoMirrored.Rounded.Sort,
                contentDescription = aetherStrings().sortAndFilter,
                tint = when {
                    expanded || triggerFocused -> com.example.ui.theme.AetherPillFocusedInk
                    isActive -> Color.White
                    else -> AetherTextPrimary
                },
                modifier = Modifier.size(18.dp)
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(9.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(AetherTeal)
                )
            }
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetY),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                val popoverShape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .width(304.dp)
                        .heightIn(max = 520.dp)
                        .aetherFloatingSurface(shape = popoverShape)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                        .testTag("catalog_sort_filter_popover"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ordina e Filtra",
                            style = MaterialTheme.typography.titleSmall,
                            color = AetherTextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isActive) {
                                PopoverActionPill(
                                    label = "Ripristina",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = {
                                        onReset()
                                        expanded = false
                                    },
                                    modifier = Modifier.testTag("catalog_filter_reset_button")
                                )
                            }
                            PopoverActionPill(
                                label = "Chiudi",
                                icon = Icons.Rounded.Close,
                                onClick = { expanded = false },
                                modifier = Modifier.testTag("catalog_filter_close_button")
                            )
                        }
                    }

                    Text(
                        text = "ORDINE DI VISUALIZZAZIONE",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MediaSortOrder.entries.forEach { order ->
                            val selected = filterState.sortOrder == order
                            var focused by remember { mutableStateOf(false) }
                            val rowShape = RoundedCornerShape(16.dp)
                            val rowBg = when {
                                selected -> AetherTeal.copy(alpha = 0.16f)
                                focused -> Color.White.copy(alpha = 0.10f)
                                else -> Color.Transparent
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(rowShape)
                                    .background(rowBg, rowShape)
                                    .then(
                                        if (focused) {
                                            Modifier.border(1.5.dp, AetherTeal, rowShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .dpadActivatable(
                                        onActivate = { onSelectSortOrder(order) },
                                        onFocusChange = { focused = it }
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(bounded = true, color = AetherTeal),
                                        role = Role.RadioButton,
                                        onClick = { onSelectSortOrder(order) }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("catalog_sort_${order.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = order.icon(),
                                    contentDescription = null,
                                    tint = when {
                                        selected || focused -> AetherTeal
                                        order == MediaSortOrder.RATING_DESC -> AetherStarGold
                                        else -> AetherTextPrimary.copy(alpha = 0.8f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = order.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) AetherTeal else AetherTextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selezionato",
                                        tint = AetherTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = AetherGlassBorder.copy(alpha = 0.55f))

                    Text(
                        text = "ANNO DI USCITA",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MediaYearFilter.entries.forEach { yf ->
                            PopoverChoiceChip(
                                label = yf.label,
                                selected = filterState.yearFilter == yf,
                                onClick = { onSelectYearFilter(yf) },
                                modifier = Modifier.testTag("catalog_year_${yf.name}")
                            )
                        }
                    }

                    HorizontalDivider(color = AetherGlassBorder.copy(alpha = 0.55f))

                    Text(
                        text = "VALUTAZIONE MINIMA",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MediaRatingFilter.entries.forEach { rf ->
                            PopoverChoiceChip(
                                label = rf.label,
                                selected = filterState.ratingFilter == rf,
                                onClick = { onSelectRatingFilter(rf) },
                                modifier = Modifier.testTag("catalog_rating_${rf.name}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopoverChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .aetherLiquidGlassPill(
                shape = shape,
                selected = selected,
                focused = focused,
                emphasized = selected,
                alpha = 0.92f,
                borderWidth = if (focused) 1.7.dp else 1.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                focused -> com.example.ui.theme.AetherPillFocusedInk
                selected -> Color.White
                else -> AetherTextPrimary
            },
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun PopoverActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .aetherLiquidGlassPill(
                shape = shape,
                focused = focused,
                alpha = 0.90f,
                borderWidth = if (focused) 1.7.dp else 1.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTextPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Active filter strip displayed below the top controls in Film / Serie TV
 * ONLY when a non-default sort order or year/rating filter is active.
 * Pins the "Azzera filtri" button so it is ALWAYS visible, clickable, and
 * 1-click reachable via TV D-Pad (Down from TopBar / Up from first shelf).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ActiveCatalogFilterBar(
    filterState: CatalogFilterState,
    totalMatchingCount: Int,
    itemLabel: String,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    resetFocusRequester: FocusRequester = FocusRequester.Default,
    leftFocusRequester: FocusRequester = FocusRequester.Default,
    upFocusRequester: FocusRequester = FocusRequester.Default,
    downFocusRequester: FocusRequester = FocusRequester.Default
) {
    if (!filterState.hasActiveFilters) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .testTag("catalog_active_filter_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PopoverActionPill(
            label = aetherStrings().resetFilters,
            icon = Icons.Rounded.Close,
            onClick = onReset,
            modifier = Modifier
                .then(
                    if (resetFocusRequester != FocusRequester.Default) {
                        Modifier.focusRequester(resetFocusRequester)
                    } else {
                        Modifier
                    }
                )
                .focusProperties {
                    if (leftFocusRequester != FocusRequester.Default) left = leftFocusRequester
                    if (upFocusRequester != FocusRequester.Default) up = upFocusRequester
                    if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown &&
                        ev.key == Key.DirectionLeft &&
                        leftFocusRequester != FocusRequester.Default
                    ) {
                        runCatching { leftFocusRequester.requestFocus() }
                        true
                    } else {
                        false
                    }
                }
                .testTag("catalog_active_filter_reset")
        )

        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (filterState.sortOrder != MediaSortOrder.TITLE_ASC) {
                item(key = "active_sort_badge") {
                    ActiveFilterTag(
                        icon = filterState.sortOrder.icon(),
                        text = "Ordine: ${filterState.sortOrder.shortLabel}"
                    )
                }
            }
            if (filterState.yearFilter != MediaYearFilter.ALL) {
                item(key = "active_year_badge") {
                    ActiveFilterTag(
                        icon = Icons.Rounded.CalendarMonth,
                        text = "Anno: ${filterState.yearFilter.label}"
                    )
                }
            }
            if (filterState.ratingFilter != MediaRatingFilter.ALL) {
                item(key = "active_rating_badge") {
                    ActiveFilterTag(
                        icon = AetherIcons.star,
                        text = "Voto: ${filterState.ratingFilter.label}"
                    )
                }
            }
            item(key = "active_count_badge") {
                Text(
                    text = "$totalMatchingCount $itemLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ActiveFilterTag(
    icon: ImageVector,
    text: String
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(AetherTeal.copy(alpha = 0.14f), shape)
            .border(1.dp, AetherTeal.copy(alpha = 0.45f), shape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AetherTeal,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = AetherTeal,
            fontWeight = FontWeight.SemiBold
        )
    }
}
