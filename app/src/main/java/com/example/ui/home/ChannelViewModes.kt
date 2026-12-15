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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.ui.components.AetherAsyncImage
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.EpgProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.components.rememberIsTv
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherPillInactive
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherLiquidGlassPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EpgTimeFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.ITALIAN)
}

private fun formatEpgTimeRange(startMs: Long, endMs: Long): String {
    val fmt = EpgTimeFormatThreadLocal.get() ?: SimpleDateFormat("HH:mm", Locale.ITALIAN)
    return "${fmt.format(Date(startMs))} – ${fmt.format(Date(endMs))}"
}

enum class ChannelViewMode(val label: String) {
    GRID("Griglia"),
    LIST("Lista"),
    COMPACT("Compatta"),
    TILES("Loghi");

    fun icon(): ImageVector = when (this) {
        GRID -> Icons.Rounded.GridView
        LIST -> Icons.AutoMirrored.Rounded.ViewList
        COMPACT -> Icons.Rounded.ViewAgenda
        TILES -> Icons.Rounded.Apps
    }

    fun next(): ChannelViewMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

/**
 * Non-invasive collapsible Channel View Mode selector:
 * - Collapsed by default into a single minimal icon button so it never crowds
 *   or interferes with the category pills or channel list.
 * - Opens a sleek floating glassmorphic popover only when selected, and hides
 *   automatically once a layout is chosen or dismissed.
 */
@Composable
fun ChannelViewModeSelector(
    currentMode: ChannelViewMode,
    onSelectMode: (ChannelViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var triggerFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val popupOffsetY = with(density) { 52.dp.roundToPx() }

    val triggerBg by animateColorAsState(
        targetValue = when {
            expanded -> AetherTealSubtle
            triggerFocused -> Color.White.copy(alpha = 0.14f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "view_mode_trigger_bg"
    )
    val triggerBorder by animateColorAsState(
        targetValue = when {
            expanded || triggerFocused -> AetherTeal
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "view_mode_trigger_border"
    )

    Box {
        Box(
            modifier = modifier
                .size(48.dp)
                .aetherLiquidGlassPill(
                    shape = CircleShape,
                    selected = expanded,
                    focused = expanded || triggerFocused,
                    alpha = 0.88f,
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
                .testTag("live_view_mode_toggle"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = currentMode.icon(),
                contentDescription = "Modalità vista: ${currentMode.label}",
                tint = if (expanded || triggerFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTextPrimary,
                modifier = Modifier.size(21.dp)
            )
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
                        .width(192.dp)
                        .aetherFloatingSurface(shape = popoverShape)
                        .padding(8.dp)
                        .testTag("live_view_mode_selector"),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Visualizzazione",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    ChannelViewMode.entries.forEach { mode ->
                        val selected = mode == currentMode
                        var itemFocused by remember { mutableStateOf(false) }
                        val rowShape = RoundedCornerShape(16.dp)
                        val rowBg = when {
                            selected -> AetherTeal.copy(alpha = 0.16f)
                            itemFocused -> Color.White.copy(alpha = 0.10f)
                            else -> Color.Transparent
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(rowShape)
                                .background(rowBg, rowShape)
                                .then(
                                    if (itemFocused) {
                                        Modifier.border(1.5.dp, AetherTeal, rowShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .dpadActivatable(
                                    onActivate = {
                                        onSelectMode(mode)
                                        expanded = false
                                    },
                                    onFocusChange = { itemFocused = it }
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, color = AetherTeal),
                                    role = Role.RadioButton,
                                    onClick = {
                                        onSelectMode(mode)
                                        expanded = false
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("channel_view_mode_${mode.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = mode.icon(),
                                contentDescription = "Vista ${mode.label}",
                                tint = if (selected || itemFocused) AetherTeal else AetherTextPrimary.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) AetherTeal else AetherTextPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Attiva",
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
}

@Composable
fun LiveChannelGridCard(
    channel: Channel,
    epg: ChannelEpgNowNext?,
    onPlay: () -> Unit,
    onPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = rememberIsTv()
    val nowProgram = epg?.now
    val nextProgram = epg?.next
    val timeSlotText = remember(nowProgram?.startTimeMs, nowProgram?.endTimeMs, channel.categoryName) {
        if (nowProgram != null) {
            formatEpgTimeRange(nowProgram.startTimeMs, nowProgram.endTimeMs)
        } else {
            channel.categoryName.ifBlank { "Live TV" }
        }
    }

    GlassCard(
        onClick = onPlay,
        onLongClick = onToggleFavorite,
        modifier = modifier
            .fillMaxWidth()
            .testTag("channel_card_${channel.streamId}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Sky Go Top Row: Logo + Channel Number Badge + Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChannelLogoBox(channel = channel, sizeDp = 46)
                    if (channel.channelNumber > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AetherTealSubtle)
                                .border(0.8.dp, AetherTeal.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = String.format("%03d", channel.channelNumber),
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Row {
                    AetherTvIconButton(
                        onClick = onPreview,
                        modifier = Modifier.focusProperties { canFocus = !isTv }
                    ) {
                        Icon(
                            Icons.Rounded.Visibility,
                            contentDescription = "Anteprima",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AetherTvIconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.focusProperties { canFocus = !isTv }
                    ) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Preferito",
                            tint = if (channel.isFavorite) AetherLiveRed else androidx.compose.material3.LocalContentColor.current,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Fixed-height Sky Go LIVE + Time Slot row (strictly uniform across all cards)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(AetherLiveRed)
                )
                Text(
                    text = "IN ONDA",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTeal,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "• $timeSlotText",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Channel Name (fixed 1 line)
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Current Program Title (fixed 1 line)
            Text(
                text = (nowProgram?.title ?: channel.categoryName).ifBlank { " " },
                style = MaterialTheme.typography.bodyMedium,
                color = AetherTextPrimary.copy(alpha = 0.88f),
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Fixed-height Up-Next preview slot so every card has identical height for 4-way D-Pad Down
            Text(
                text = nextProgram?.title?.takeIf { it.isNotBlank() }?.let { "A seguire: $it" } ?: " ",
                style = MaterialTheme.typography.labelSmall,
                color = AetherTextMuted,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Fixed-height EPG progress bar slot (uniform grid row heights)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                if (nowProgram != null) {
                    EpgProgressBar(progress = nowProgram.progressAt(), height = 3.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                }
            }
        }
    }
}

@Composable
fun LiveChannelListRow(
    channel: Channel,
    epg: ChannelEpgNowNext?,
    onPlay: () -> Unit,
    onPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = rememberIsTv()
    val nowProgram = epg?.now
    val nextProgram = epg?.next
    val timeSlotText = remember(nowProgram?.startTimeMs, nowProgram?.endTimeMs) {
        nowProgram?.let { formatEpgTimeRange(it.startTimeMs, it.endTimeMs) }
    }

    GlassCard(
        onClick = onPlay,
        onLongClick = onToggleFavorite,
        modifier = modifier
            .fillMaxWidth()
            .testTag("channel_row_${channel.streamId}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sky Go Channel Number Pill
            if (channel.channelNumber > 0) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AetherTealSubtle)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = String.format("%03d", channel.channelNumber),
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            ChannelLogoBox(channel = channel, sizeDp = 50)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AetherLiveRed)
                    )
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!timeSlotText.isNullOrBlank()) {
                        Text(
                            text = "• $timeSlotText",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = nowProgram?.title ?: channel.categoryName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (nextProgram != null) {
                    Text(
                        text = "A seguire: ${nextProgram.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (nowProgram != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    EpgProgressBar(progress = nowProgram.progressAt(), height = 3.dp)
                }
            }
            AetherTvIconButton(
                onClick = onPreview,
                modifier = Modifier.focusProperties { canFocus = !isTv }
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = "Anteprima")
            }
            AetherTvIconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.focusProperties { canFocus = !isTv }
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Preferito",
                    tint = if (channel.isFavorite) AetherLiveRed else androidx.compose.material3.LocalContentColor.current
                )
            }
        }
    }
}

/**
 * Mode 3: Ultra-compact single-line zapping list for fast browsing of large playlists.
 */
@Composable
fun LiveChannelCompactRow(
    channel: Channel,
    epg: ChannelEpgNowNext?,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onPlay,
        onLongClick = onToggleFavorite,
        modifier = modifier
            .fillMaxWidth()
            .testTag("channel_compact_${channel.streamId}"),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (channel.channelNumber > 0) channel.channelNumber.toString() else "•",
                style = MaterialTheme.typography.labelMedium,
                color = AetherTeal,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(34.dp),
                textAlign = TextAlign.End
            )
            ChannelLogoBox(channel = channel, sizeDp = 34)
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.45f)
            )
            Column(modifier = Modifier.weight(0.55f)) {
                Text(
                    text = epg?.now?.title ?: channel.categoryName,
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (epg?.now != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    EpgProgressBar(progress = epg.now.progressAt())
                }
            }
            if (channel.isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Preferito",
                    tint = AetherLiveRed,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Mode 4: Minimalist Apple TV / Sky Glass logo tile mosaic for visual channel browsing.
 */
@Composable
fun LiveChannelLogoTile(
    channel: Channel,
    epg: ChannelEpgNowNext?,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onPlay,
        onLongClick = onToggleFavorite,
        modifier = modifier
            .fillMaxWidth()
            .testTag("channel_tile_${channel.streamId}"),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.45f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                AetherAsyncImage(
                    url = channel.logoUrl,
                    contentDescription = channel.name,
                    widthPx = 180,
                    heightPx = 128,
                    fallbackIcon = Icons.Rounded.LiveTv,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    imageModifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    fallbackTint = AetherTeal,
                    fallbackIconSize = 30.dp
                )

                if (channel.channelNumber > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${channel.channelNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (channel.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AetherLiveRed)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = (epg?.now?.title ?: channel.categoryName).ifBlank { " " },
                style = MaterialTheme.typography.labelSmall,
                color = AetherTextMuted,
                minLines = 1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ChannelLogoBox(
    channel: Channel,
    sizeDp: Int
) {
    AetherAsyncImage(
        url = channel.logoUrl,
        contentDescription = channel.name,
        widthPx = 128,
        heightPx = 128,
        fallbackIcon = Icons.Rounded.LiveTv,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.07f)),
        imageModifier = Modifier
            .fillMaxSize()
            .padding(5.dp),
        fallbackTint = Color.White,
        fallbackIconSize = (sizeDp * 0.5f).dp
    )
}
