package com.example.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.VideoAspectMode
import com.example.player.LiveTimeshiftState
import com.example.player.LiveTimeshiftUrlBuilder
import com.example.player.PlayerPlaybackState
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonSelected
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIosFloatingCapsuleBrush
import com.example.ui.theme.AetherIosSpecularBorderBrush
import com.example.ui.theme.AetherLiveBadgeBg
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherPillFocusedBg
import com.example.ui.theme.AetherPillFocusedInk
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherLiquidGlassPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HudTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.72f),
    offset = Offset(0f, 1.5f),
    blurRadius = 8f
)

private val LiveLogoShape = RoundedCornerShape(14.dp)
private val LivePillShape = RoundedCornerShape(50)
private val LiveInfoPanelShape = RoundedCornerShape(18.dp)
private val LivePopoverItemShape = RoundedCornerShape(50)
private val LiveIosGlassRest = Color(0xB8141136)
private val LiveIosGlassSelected = Color(0xE0392E9E)
private val LiveIosFocusInk = Color(0xFF0A081E)

/**
 * Minimal, compact top corner controls on smartphones/tablets (Back on the left; Lock, Aspect Zoom,
 * Rotate Portrait↔Landscape, and PiP on the right) leaving the live TV frame open and unobstructed.
 */
@Composable
fun PlayerTopMinimalBar(
    showPipButton: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    onToggleFullscreen: (() -> Unit)? = null,
    onToggleOrientation: (() -> Unit)? = null,
    onToggleLock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isZoomed = aspectMode == VideoAspectMode.FILL
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BorderlessGhostCircleButton(
            icon = AetherIcons.back,
            contentDescription = "Indietro",
            onClick = onBack,
            sizeDp = 44,
            modifier = Modifier.testTag("player_back_button")
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onToggleLock != null) {
                BorderlessGhostCircleButton(
                    icon = AetherIcons.lock,
                    contentDescription = "Blocca schermo",
                    onClick = onToggleLock,
                    sizeDp = 42,
                    modifier = Modifier.testTag("player_lock_button")
                )
            }
            if (onToggleFullscreen != null) {
                BorderlessGhostCircleButton(
                    icon = if (isZoomed) AetherIcons.fullscreenExit else AetherIcons.fullscreen,
                    contentDescription = if (isZoomed) "Adatta schermo" else "Zoom schermo",
                    onClick = onToggleFullscreen,
                    selected = isZoomed,
                    sizeDp = 42,
                    modifier = Modifier.testTag("player_top_aspect_button")
                )
            }
            if (onToggleOrientation != null) {
                BorderlessGhostCircleButton(
                    icon = AetherIcons.screenRotate,
                    contentDescription = "Ruota schermo",
                    onClick = onToggleOrientation,
                    sizeDp = 42,
                    modifier = Modifier.testTag("player_rotate_button")
                )
            }
            if (showPipButton) {
                BorderlessGhostCircleButton(
                    icon = AetherIcons.pip,
                    contentDescription = "Picture-in-Picture",
                    onClick = onEnterPip,
                    sizeDp = 42,
                    modifier = Modifier.testTag("player_pip_button")
                )
            }
        }
    }
}

private val LiveTouchDockShape = RoundedCornerShape(26.dp)
private val LiveTouchDockBg = Color(0x660B0920)
private val LiveTouchDockBorder = Color(0x24FFFFFF)

/**
 * Modernized Compact Floating Obsidian-Glass Broadcast HUD for Live TV:
 * - Low-profile dark translucent glass dock pinned cleanly at the bottom
 * - Refined 56dp channel logo plate, crisp 2-line broadcast header with pulsing LIVE pill
 * - Ultra-slim glowing Indigo→Cyan live progress bar
 * - Compact split bottom bar: "A SEGUIRE" on the left + smaller non-clipping micro-pills on the right.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerBottomOsd(
    media: ActiveMediaDescriptor?,
    playbackState: PlayerPlaybackState,
    currentEpg: ChannelEpgNowNext?,
    isLive: Boolean,
    aspectMode: VideoAspectMode,
    isEpgOverlayOpen: Boolean,
    sleepTimerPreset: SleepTimerPreset,
    sleepTimerRemainingMs: Long?,
    showSleepTimerPopover: Boolean,
    showMoreMenu: Boolean,
    playPauseFocusRequester: FocusRequester,
    onToggleMoreMenu: () -> Unit,
    onToggleSleepTimerPopover: () -> Unit,
    onSelectSleepTimer: (SleepTimerPreset) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onRestartProgram: () -> Unit,
    onJumpToLive: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenTracks: () -> Unit,
    onOpenSpeed: () -> Unit,
    onToggleEpgOverlay: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenExternal: () -> Unit,
    onUserInteraction: () -> Unit,
    programSynopsis: String = "",
    nextEpisodeTitle: String = "",
    isSeriesEpisode: Boolean = false,
    hasNextEpisode: Boolean = false,
    onPlayNextEpisode: () -> Unit = {},
    isMobileTouch: Boolean = false,
    liveTimeshiftState: LiveTimeshiftState = LiveTimeshiftState(),
    onPreviousChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    moreButtonFocusRequester: FocusRequester = remember { FocusRequester() },
    showInfoPanelOverride: Boolean? = null,
    onShowInfoPanelChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.ITALIAN) }
    val nowProgram = currentEpg?.now
    val nextProgram = currentEpg?.next
    var scrubberFocused by remember { mutableStateOf(false) }
    var localShowInfoPanel by remember { mutableStateOf(false) }
    val showInfoPanel = showInfoPanelOverride ?: localShowInfoPanel
    val setShowInfoPanel: (Boolean) -> Unit = { visible ->
        if (onShowInfoPanelChange != null) {
            onShowInfoPanelChange(visible)
        } else {
            localShowInfoPanel = visible
        }
    }
    var jumpLiveFocused by remember { mutableStateOf(false) }
    val livePlayPauseFocusRequester = remember { FocusRequester() }

    if (showInfoPanelOverride == null) {
        BackHandler(enabled = showInfoPanel) {
            setShowInfoPanel(false)
        }
    }

    val trackHeight by animateDpAsState(
        targetValue = if (scrubberFocused) 6.dp else 4.5.dp,
        animationSpec = spring(stiffness = 620f),
        label = "hud_progress_height"
    )

    val liveSeekableWindowMs = maxOf(
        liveTimeshiftState.bufferedWindowMs,
        if (playbackState.isCurrentMediaItemSeekable) playbackState.durationMs else 0L
    )
    val isLiveTimeshiftSeekable = isLive && liveSeekableWindowMs > 5_000L &&
        (liveTimeshiftState.isTimeshifted || playbackState.isCurrentMediaItemSeekable)

    val seekProgress = when {
        !isLive && playbackState.durationMs > 0L ->
            (playbackState.currentPositionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
        isLiveTimeshiftSeekable && liveSeekableWindowMs > 0L -> {
            val pos = liveTimeshiftState.windowPositionMs.takeIf { it > 0L } ?: playbackState.currentPositionMs
            (pos.toFloat() / liveSeekableWindowMs.toFloat()).coerceIn(0f, 1f)
        }
        isLive && nowProgram != null -> nowProgram.progressAt().coerceIn(0f, 1f)
        else -> 1f
    }

    val bufferedProgress = when {
        !isLive && playbackState.durationMs > 0L ->
            (playbackState.bufferedPositionMs.toFloat() / playbackState.durationMs.toFloat())
                .coerceIn(seekProgress, 1f)
        isLiveTimeshiftSeekable -> 1f
        else -> seekProgress
    }

    val remainingMs = when {
        !isLive && playbackState.durationMs > 0L ->
            (playbackState.durationMs - playbackState.currentPositionMs).coerceAtLeast(0L)
        isLive && nowProgram != null ->
            (nowProgram.endTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
        else -> 0L
    }

    val headerOverline = remember(media, isLive) {
        if (isLive) {
            media?.title.orEmpty().ifBlank { "Canale Live" }
        } else {
            media?.seriesTitle.orEmpty().ifBlank {
                media?.categoryName.orEmpty().ifBlank { "On Demand" }
            }
        }
    }

    val headerTitle = remember(media, nowProgram, isLive) {
        if (isLive && !nowProgram?.title.isNullOrBlank()) {
            nowProgram.title
        } else {
            media?.title.orEmpty().ifBlank { "Aether Player" }
        }
    }

    val metadataLine = remember(media, nowProgram, isLive, playbackState.currentPositionMs, playbackState.durationMs) {
        buildHudMetadataLine(
            isLive = isLive,
            nowProgramStartMs = nowProgram?.startTimeMs,
            nowProgramEndMs = nowProgram?.endTimeMs,
            categoryName = media?.categoryName.orEmpty(),
            subtitle = media?.subtitle.orEmpty(),
            currentPositionMs = playbackState.currentPositionMs,
            durationMs = playbackState.durationMs,
            timeFormatter = timeFormatter
        )
    }

    val effectiveSynopsis = remember(isLive, nowProgram?.description, programSynopsis, media?.overview) {
        when {
            isLive -> nowProgram?.description.orEmpty().trim()
            programSynopsis.isNotBlank() -> programSynopsis.trim()
            else -> media?.overview.orEmpty().trim()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("player_bottom_osd")
    ) {
        val isCompactPortrait = isMobileTouch && maxWidth < 520.dp
        val isCompactLandscape = isMobileTouch && maxWidth >= 520.dp
        val popoverMaxHeight = if (isMobileTouch) 240.dp else 400.dp

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
        // Translucent Program Info Card above the transparent Live HUD when "Info" is clicked
        AnimatedVisibility(
            visible = showInfoPanel && !showMoreMenu && !showSleepTimerPopover,
            enter = fadeIn(tween(150)) + expandVertically(tween(170), expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(130), shrinkTowards = Alignment.Bottom),
            modifier = Modifier.align(Alignment.End)
        ) {
            Column(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .heightIn(max = popoverMaxHeight)
                    .aetherFloatingSurface(shape = LiveInfoPanelShape)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isCompactPortrait) 16.dp else 20.dp, vertical = 14.dp)
                    .testTag("player_info_popover"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite
                )
                if (metadataLine.isNotBlank()) {
                    Text(
                        text = "$headerOverline  ·  $metadataLine",
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTeal,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = effectiveSynopsis.ifBlank {
                        "Nessuna descrizione estesa disponibile per questo programma in diretta."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = AetherWhite.copy(alpha = 0.92f)
                )
                if (nextProgram != null) {
                    val nextTime = timeFormatter.format(Date(nextProgram.startTimeMs))
                    HorizontalDivider(
                        color = AetherWhite.copy(alpha = 0.14f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Text(
                        text = "A SEGUIRE  $nextTime  ${nextProgram.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTeal,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Translucent Sleep Timer Popover above the bar
        AnimatedVisibility(
            visible = showSleepTimerPopover,
            enter = fadeIn(tween(130)) + expandVertically(tween(150), expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(110)) + shrinkVertically(tween(120), shrinkTowards = Alignment.Bottom),
            modifier = Modifier.align(Alignment.End)
        ) {
            SleepTimerPopover(
                activePreset = sleepTimerPreset,
                remainingMs = sleepTimerRemainingMs,
                onSelectPreset = { preset ->
                    onUserInteraction()
                    onSelectSleepTimer(preset)
                },
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .heightIn(max = popoverMaxHeight)
            )
        }

        // Translucent "Altro" Menu Popover above the bar
        AnimatedVisibility(
            visible = showMoreMenu && !showSleepTimerPopover,
            enter = fadeIn(tween(130)) + expandVertically(tween(150), expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(110)) + shrinkVertically(tween(120), shrinkTowards = Alignment.Bottom),
            modifier = Modifier.align(Alignment.End)
        ) {
            PlayerMoreActionsPopover(
                isLive = isLive,
                isPlaying = playbackState.isPlaying,
                isMuted = playbackState.isMuted,
                playbackSpeed = playbackState.playbackSpeed,
                aspectMode = aspectMode,
                isEpgOverlayOpen = isEpgOverlayOpen,
                sleepTimerPreset = sleepTimerPreset,
                sleepTimerRemainingMs = sleepTimerRemainingMs,
                onTogglePlayPause = {
                    onUserInteraction()
                    onTogglePlayPause()
                },
                onRestartProgram = {
                    onUserInteraction()
                    onRestartProgram()
                    onToggleMoreMenu()
                },
                onSeekBy = { delta ->
                    onUserInteraction()
                    onSeekBy(delta)
                },
                onOpenSpeed = {
                    onUserInteraction()
                    onToggleMoreMenu()
                    onOpenSpeed()
                },
                onToggleMute = {
                    onUserInteraction()
                    onToggleMute()
                },
                onOpenSleepTimer = {
                    onUserInteraction()
                    onToggleMoreMenu()
                    onToggleSleepTimerPopover()
                },
                onToggleEpgOverlay = {
                    onUserInteraction()
                    onToggleMoreMenu()
                    onToggleEpgOverlay()
                },
                onToggleFullscreen = {
                    onUserInteraction()
                    onToggleFullscreen()
                },
                onOpenExternal = {
                    onUserInteraction()
                    onToggleMoreMenu()
                    onOpenExternal()
                },
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .heightIn(max = popoverMaxHeight)
            )
        }

        // Borderless, Airy, Ultra-Transparent Broadcast HUD floating directly over the live video
        val logoPlateSize = if (isMobileTouch) 48.dp else 66.dp
        val logoInnerSize = if (isMobileTouch) 36.dp else 48.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isMobileTouch) 4.dp else 10.dp,
                    vertical = if (isMobileTouch) 2.dp else 4.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isMobileTouch) 7.dp else 10.dp)
        ) {
            // TIER 1: Frosted Squircle Channel Logo Tile + 3-Line Broadcast Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isMobileTouch) 12.dp else 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(logoPlateSize)
                        .aetherLiquidGlassPill(
                            shape = if (isMobileTouch) RoundedCornerShape(14.dp) else LiveLogoShape,
                            transparentPlayer = true
                        )
                        .testTag("player_channel_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    val logoUrl = media?.posterUrl.orEmpty()
                    if (logoUrl.isNotBlank()) {
                        val req = rememberBoundedImageRequest(logoUrl, 192, 192)
                        AsyncImage(
                            model = req,
                            contentDescription = media?.title,
                            contentScale = if (isLive) ContentScale.Fit else ContentScale.Crop,
                            modifier = if (isLive) {
                                Modifier
                                    .size(logoInnerSize)
                                    .clip(RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                                    .size(logoPlateSize)
                                    .clip(if (isMobileTouch) RoundedCornerShape(14.dp) else LiveLogoShape)
                            }
                        )
                    } else {
                        Icon(
                            imageVector = if (isLive) AetherIcons.liveTv(true) else AetherIcons.movies(true),
                            contentDescription = null,
                            tint = AetherWhite.copy(alpha = 0.90f),
                            modifier = Modifier.size(if (isMobileTouch) 22.dp else 28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Line 1: Channel Name + translucent iOS Liquid Glass "● IN ONDA" pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = headerOverline,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (isMobileTouch) 13.5.sp else 15.5.sp,
                                shadow = HudTextShadow
                            ),
                            color = AetherWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLive) {
                            OnAirLiveBadge(
                                liveTimeshiftState = liveTimeshiftState,
                                isPlaying = playbackState.isPlaying,
                                onClick = {
                                    onUserInteraction()
                                    if (liveTimeshiftState.isTimeshifted || !playbackState.isPlaying) {
                                        onJumpToLive()
                                    } else {
                                        onJumpToLive()
                                    }
                                }
                            )
                        } else {
                            val vodBadge = media?.episodeBadge.orEmpty().ifBlank { media?.releaseYear.orEmpty() }
                            if (vodBadge.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(LivePillShape)
                                        .background(AetherIndigo.copy(alpha = 0.42f), LivePillShape)
                                        .border(1.dp, AetherTeal.copy(alpha = 0.72f), LivePillShape)
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = vodBadge.uppercase(Locale.ITALIAN),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = AetherTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Line 2: Bold Crisp Program Title
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = if (isMobileTouch) 18.5.sp else 25.sp,
                            lineHeight = if (isMobileTouch) 22.sp else 29.sp,
                            letterSpacing = (-0.4).sp,
                            shadow = HudTextShadow
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("player_program_title")
                    )

                    // Line 3: Schedule · Category · Remaining Minutes
                    if (metadataLine.isNotBlank()) {
                        Text(
                            text = metadataLine,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = if (isMobileTouch) 12.sp else 13.sp,
                                shadow = HudTextShadow
                            ),
                            color = AetherWhite.copy(alpha = 0.92f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("player_program_metadata")
                        )
                    }
                }
            }

            // TIER 2: Full-Width Edge-to-Edge Slim Rounded Progress / Live Timeshift Bar
            val sliderInteractive = (!isLive && playbackState.durationMs > 0L) || isLiveTimeshiftSeekable
            Slider(
                value = seekProgress,
                onValueChange = { fraction ->
                    onUserInteraction()
                    if (!isLive && playbackState.durationMs > 0L) {
                        onSeekTo((fraction * playbackState.durationMs).toLong())
                    } else if (isLiveTimeshiftSeekable && liveSeekableWindowMs > 0L) {
                        onSeekTo((fraction * liveSeekableWindowMs).toLong())
                    }
                },
                valueRange = 0f..1f,
                enabled = sliderInteractive,
                thumb = {
                    if (sliderInteractive) {
                        val thumbSize = if (scrubberFocused) 13.dp else 9.dp
                        Box(
                            modifier = Modifier
                                .size(thumbSize)
                                .clip(CircleShape)
                                .background(AetherWhite)
                        )
                    } else {
                        Spacer(modifier = Modifier.size(0.dp))
                    }
                },
                track = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(trackHeight)
                            .clip(LivePillShape)
                            .background(AetherWhite.copy(alpha = 0.24f))
                    ) {
                        if (bufferedProgress > seekProgress) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bufferedProgress)
                                    .height(trackHeight)
                                    .clip(LivePillShape)
                                    .background(AetherWhite.copy(alpha = 0.42f))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(seekProgress)
                                .height(trackHeight)
                                .clip(LivePillShape)
                                .background(AetherWavyProgressGradient)
                        )
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = AetherWhite,
                    activeTrackColor = AetherTeal,
                    inactiveTrackColor = AetherWhite.copy(alpha = 0.36f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .onFocusChanged { scrubberFocused = it.isFocused }
                    .onKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && (!isLive || isLiveTimeshiftSeekable)) {
                            when (event.key) {
                                Key.DirectionLeft -> {
                                    onUserInteraction()
                                    onSeekBy(-10_000L)
                                    true
                                }
                                Key.DirectionRight -> {
                                    onUserInteraction()
                                    onSeekBy(10_000L)
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
                    .focusable()
                    .testTag("player_seekbar")
            )

            // TIER 3: Clean Single-Line Program Synopsis (hidden in short mobile landscape to keep video unobstructed)
            if (effectiveSynopsis.isNotBlank() && !isCompactLandscape) {
                Text(
                    text = effectiveSynopsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = if (isMobileTouch) 12.5.sp else 13.5.sp,
                        lineHeight = if (isMobileTouch) 16.sp else 18.sp,
                        shadow = HudTextShadow
                    ),
                    color = AetherWhite.copy(alpha = 0.94f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_program_synopsis")
                )
            }

            val actionBtnSize = if (isMobileTouch) 40 else 42
            val actionIconSize = if (isMobileTouch) 19 else 20
            val primaryBtnSize = if (isMobileTouch) 44 else 46
            val primaryIconSize = if (isMobileTouch) 21 else 22

            // Compact "A SEGUIRE" / VOD timing line
            val nextUpBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                Row(
                    modifier = blockModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLive) {
                        Text(
                            text = "A SEGUIRE",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                letterSpacing = 0.5.sp,
                                shadow = HudTextShadow
                            ),
                            color = AetherWhite.copy(alpha = 0.88f),
                            fontWeight = FontWeight.ExtraBold
                        )
                        val nextSummary = if (nextProgram != null) {
                            val nextTime = timeFormatter.format(Date(nextProgram.startTimeMs))
                            "$nextTime  ${nextProgram.title}"
                        } else if (nowProgram != null) {
                            val endTime = timeFormatter.format(Date(nowProgram.endTimeMs))
                            "$endTime  Nessun evento"
                        } else {
                            "Nessun evento"
                        }
                        Text(
                            text = nextSummary,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                shadow = HudTextShadow
                            ),
                            color = AetherWhite.copy(alpha = 0.94f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("player_next_program_info")
                        )
                        if (sleepTimerPreset != SleepTimerPreset.OFF && sleepTimerRemainingMs != null) {
                            Text(
                                text = "· ${formatSleepCountdown(sleepTimerRemainingMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    shadow = HudTextShadow
                                ),
                                color = AetherTeal,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("player_sleep_timer_badge")
                            )
                        }
                    } else {
                        if (playbackState.durationMs > 0L) {
                            Text(
                                text = formatOsdDuration(playbackState.currentPositionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherWhite,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("player_elapsed_time")
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherWhite.copy(alpha = 0.65f)
                            )
                            Text(
                                text = "-${formatOsdDuration(remainingMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherWhite.copy(alpha = 0.88f),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("player_remaining_time")
                            )
                        }
                        if (hasNextEpisode && nextEpisodeTitle.isNotBlank()) {
                            Text(
                                text = "  A SEGUIRE  $nextEpisodeTitle",
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherWhite.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }
            }

            val showLiveEdgeAction = liveTimeshiftState.isTimeshifted || liveTimeshiftState.isPaused
            val hasChannelZap = isMobileTouch && onPreviousChannel != null && onNextChannel != null
            val isTouchTabletWide = isMobileTouch && this@BoxWithConstraints.maxWidth >= 720.dp
            val isTouchMediumWide = isMobileTouch && this@BoxWithConstraints.maxWidth >= 560.dp && !isTouchTabletWide

            // If "Torna in diretta" disappears while holding TV D-Pad focus (e.g. stream caught up to live),
            // immediately hand focus to the Live Play/Pause button so the cursor never vanishes.
            LaunchedEffect(showLiveEdgeAction) {
                if (!showLiveEdgeAction && jumpLiveFocused) {
                    jumpLiveFocused = false
                    runCatching { livePlayPauseFocusRequester.requestFocus() }
                        .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                }
            }

            // Reusable Live TV icon actions (clean, consistent across smartphone portrait, landscape & tablet)
            val restartLiveButton: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                BorderlessGhostCircleButton(
                    icon = AetherIcons.restartProgram,
                    contentDescription = "Ricomincia dall'inizio",
                    selected = liveTimeshiftState.isRestartFromBeginning,
                    sizeDp = btnSize,
                    iconSizeDp = iconSize,
                    onClick = {
                        setShowInfoPanel(false)
                        onUserInteraction()
                        onRestartProgram()
                    },
                    modifier = Modifier.testTag("player_live_restart_button")
                )
            }

            val jumpLiveButton: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                BorderlessGhostCircleButton(
                    icon = AetherIcons.liveBroadcast,
                    contentDescription = "Torna in diretta",
                    selected = true,
                    iconTintOverride = AetherTeal,
                    sizeDp = btnSize,
                    iconSizeDp = iconSize,
                    onClick = {
                        setShowInfoPanel(false)
                        onUserInteraction()
                        // Transfer TV D-Pad focus synchronously BEFORE onJumpToLive() removes this
                        // button from composition, keeping the cursor visible at all times.
                        jumpLiveFocused = false
                        runCatching { livePlayPauseFocusRequester.requestFocus() }
                            .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                        onJumpToLive()
                    },
                    modifier = Modifier
                        .onFocusChanged { jumpLiveFocused = it.isFocused }
                        .testTag("player_live_jump_live_button")
                )
            }

            val touchPrimaryTransportCluster: @Composable (Int, Int, Int, Int) -> Unit = { sideBtnSize, seekBtnSize, playBtnSize, spacingDp ->
                Row(
                    modifier = Modifier.testTag("player_live_timeshift_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacingDp.dp)
                ) {
                    if (hasChannelZap) {
                        BorderlessGhostCircleButton(
                            icon = AetherIcons.skipPrevious,
                            contentDescription = "Canale precedente",
                            sizeDp = sideBtnSize,
                            iconSizeDp = (sideBtnSize * 0.46f).toInt(),
                            onClick = {
                                setShowInfoPanel(false)
                                onUserInteraction()
                                onPreviousChannel?.invoke()
                            },
                            modifier = Modifier.testTag("player_live_prev_channel_button")
                        )
                    }

                    LiveCircularSeekButton(
                        icon = AetherIcons.replay10,
                        centerLabel = "10",
                        contentDescription = "Indietro 10 secondi",
                        sizeDp = seekBtnSize,
                        iconSizeDp = if (seekBtnSize >= 44) 26 else 24,
                        onClick = {
                            setShowInfoPanel(false)
                            onUserInteraction()
                            onSeekBy(-10_000L)
                        },
                        modifier = Modifier.testTag("player_live_rewind_button")
                    )

                    BorderlessGhostCircleButton(
                        icon = if (playbackState.isPlaying) AetherIcons.pause else AetherIcons.play,
                        contentDescription = if (playbackState.isPlaying) "Pausa" else "Riprendi",
                        emphasized = true,
                        sizeDp = playBtnSize,
                        iconSizeDp = (playBtnSize * 0.48f).toInt(),
                        onClick = {
                            setShowInfoPanel(false)
                            onUserInteraction()
                            onTogglePlayPause()
                        },
                        modifier = Modifier
                            .focusRequester(livePlayPauseFocusRequester)
                            .testTag("player_live_play_pause_button")
                    )

                    LiveCircularSeekButton(
                        icon = AetherIcons.forward10,
                        centerLabel = "10",
                        contentDescription = "Avanti 10 secondi",
                        sizeDp = seekBtnSize,
                        iconSizeDp = if (seekBtnSize >= 44) 26 else 24,
                        onClick = {
                            setShowInfoPanel(false)
                            onUserInteraction()
                            onSeekBy(10_000L)
                        },
                        modifier = Modifier.testTag("player_live_forward_button")
                    )

                    if (hasChannelZap) {
                        BorderlessGhostCircleButton(
                            icon = AetherIcons.skipForward,
                            contentDescription = "Canale successivo",
                            sizeDp = sideBtnSize,
                            iconSizeDp = (sideBtnSize * 0.46f).toInt(),
                            onClick = {
                                setShowInfoPanel(false)
                                onUserInteraction()
                                onNextChannel?.invoke()
                            },
                            modifier = Modifier.testTag("player_live_next_channel_button")
                        )
                    }
                }
            }

            // TV Live TV transport strip (preserves D-Pad order & scroll semantics)
            val tvLiveTransportBlock: @Composable (Modifier) -> Unit = { stripModifier ->
                Row(
                    modifier = stripModifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 1.dp)
                        .testTag("player_live_timeshift_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    restartLiveButton(actionBtnSize, actionIconSize)

                    LiveCircularSeekButton(
                        icon = AetherIcons.replay10,
                        centerLabel = "10",
                        contentDescription = "Indietro 10 secondi",
                        sizeDp = actionBtnSize,
                        iconSizeDp = 25,
                        onClick = {
                            setShowInfoPanel(false)
                            onUserInteraction()
                            onSeekBy(-10_000L)
                        },
                        modifier = Modifier.testTag("player_live_rewind_button")
                    )

                    BorderlessGhostCircleButton(
                        icon = if (playbackState.isPlaying) AetherIcons.pause else AetherIcons.play,
                        contentDescription = if (playbackState.isPlaying) "Pausa" else "Riprendi",
                        emphasized = true,
                        sizeDp = primaryBtnSize,
                        iconSizeDp = primaryIconSize,
                        onClick = {
                            setShowInfoPanel(false)
                            onUserInteraction()
                            onTogglePlayPause()
                        },
                        modifier = Modifier
                            .focusRequester(livePlayPauseFocusRequester)
                            .testTag("player_live_play_pause_button")
                    )

                    LiveCircularSeekButton(
                        icon = AetherIcons.forward10,
                        centerLabel = "10",
                        contentDescription = "Avanti 10 secondi",
                        sizeDp = actionBtnSize,
                        iconSizeDp = 25,
                        onClick = {
                            setShowInfoPanel(false)
                            onUserInteraction()
                            onSeekBy(10_000L)
                        },
                        modifier = Modifier.testTag("player_live_forward_button")
                    )

                    if (showLiveEdgeAction) {
                        jumpLiveButton(actionBtnSize, actionIconSize)
                    }
                }
            }

            // Icon-only Utility Strip (Canali, Info, Qualità, Altro)
            val utilityIconsBlock: @Composable (Boolean, Int, Int, Int) -> Unit = { allowHorizontalScroll, btnSize, iconSize, gapDp ->
                val rowMod = if (allowHorizontalScroll) {
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                } else {
                    Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                }
                Row(
                    modifier = rowMod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gapDp.dp)
                ) {
                    if (isLive) {
                        BorderlessGhostCircleButton(
                            icon = AetherIcons.channelsList,
                            contentDescription = "Canali",
                            selected = isEpgOverlayOpen,
                            sizeDp = btnSize,
                            iconSizeDp = iconSize,
                            onClick = {
                                setShowInfoPanel(false)
                                onUserInteraction()
                                onToggleEpgOverlay()
                            },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_epg_overlay_toggle")
                        )

                        BorderlessGhostCircleButton(
                            icon = AetherIcons.info,
                            contentDescription = "Informazioni programma",
                            selected = showInfoPanel,
                            sizeDp = btnSize,
                            iconSizeDp = iconSize,
                            onClick = {
                                if (showMoreMenu) onToggleMoreMenu()
                                setShowInfoPanel(!showInfoPanel)
                                onUserInteraction()
                            },
                            modifier = Modifier.testTag("player_info_button")
                        )

                        BorderlessGhostCircleButton(
                            icon = AetherIcons.quality,
                            contentDescription = "Qualità e tracce",
                            sizeDp = btnSize,
                            iconSizeDp = iconSize,
                            onClick = {
                                setShowInfoPanel(false)
                                onUserInteraction()
                                onOpenTracks()
                            },
                            modifier = Modifier.testTag("player_tracks_button")
                        )

                        BorderlessGhostCircleButton(
                            icon = AetherIcons.moreHorizontal,
                            contentDescription = "Altre opzioni",
                            selected = showMoreMenu || showSleepTimerPopover || sleepTimerPreset != SleepTimerPreset.OFF,
                            sizeDp = btnSize,
                            iconSizeDp = iconSize,
                            onClick = {
                                setShowInfoPanel(false)
                                onUserInteraction()
                                onToggleMoreMenu()
                            },
                            modifier = Modifier
                                .focusRequester(moreButtonFocusRequester)
                                .testTag("player_more_button")
                        )
                    } else {
                        BorderlessGhostCircleButton(
                            icon = if (playbackState.isPlaying) AetherIcons.pause else AetherIcons.play,
                            contentDescription = if (playbackState.isPlaying) "Pausa" else "Riproduci",
                            emphasized = true,
                            sizeDp = primaryBtnSize,
                            iconSizeDp = primaryIconSize,
                            onClick = {
                                onUserInteraction()
                                onTogglePlayPause()
                            },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )

                        BorderlessGhostCircleButton(
                            icon = AetherIcons.quality,
                            contentDescription = "Qualità e tracce",
                            sizeDp = btnSize,
                            iconSizeDp = iconSize,
                            onClick = {
                                onUserInteraction()
                                onOpenTracks()
                            },
                            modifier = Modifier.testTag("player_tracks_button")
                        )

                        BorderlessGhostCircleButton(
                            icon = AetherIcons.moreHorizontal,
                            contentDescription = "Altre opzioni",
                            selected = showMoreMenu || showSleepTimerPopover,
                            sizeDp = btnSize,
                            iconSizeDp = iconSize,
                            onClick = {
                                onUserInteraction()
                                onToggleMoreMenu()
                            },
                            modifier = Modifier
                                .focusRequester(moreButtonFocusRequester)
                                .testTag("player_more_button")
                        )
                    }
                }
            }

            // TIER 4: Clean Unified Bottom Control Dock
            if (isLive) {
                nextUpBlock(Modifier.fillMaxWidth())

                if (isMobileTouch) {
                    when {
                        // Tablet (>= 720dp): Clean 3-zone symmetrical floating capsule dock (Left: Restart/Live, Center: Transport, Right: Utilities)
                        isTouchTabletWide -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(LiveTouchDockShape)
                                    .background(LiveTouchDockBg, LiveTouchDockShape)
                                    .border(1.dp, LiveTouchDockBorder, LiveTouchDockShape)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("player_touch_bottom_dock")
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.CenterStart),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    restartLiveButton(42, 19)
                                    if (showLiveEdgeAction) {
                                        jumpLiveButton(42, 19)
                                    }
                                }

                                Box(modifier = Modifier.align(Alignment.Center)) {
                                    touchPrimaryTransportCluster(42, 44, 50, 10)
                                }

                                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                    utilityIconsBlock(false, 42, 19, 8)
                                }
                            }
                        }

                        // Smartphone landscape / small tablet portrait (560..719dp): Single-row balanced split capsule dock
                        isTouchMediumWide -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(LiveTouchDockShape)
                                    .background(LiveTouchDockBg, LiveTouchDockShape)
                                    .border(1.dp, LiveTouchDockBorder, LiveTouchDockShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("player_touch_bottom_dock"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    touchPrimaryTransportCluster(38, 40, 46, 6)
                                }

                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .width(1.dp)
                                        .height(22.dp)
                                        .background(AetherWhite.copy(alpha = 0.14f))
                                )

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    restartLiveButton(38, 18)
                                    if (showLiveEdgeAction) {
                                        jumpLiveButton(38, 18)
                                    }
                                    utilityIconsBlock(false, 38, 18, 6)
                                }
                            }
                        }

                        // Smartphone portrait (< 560dp): Clean 2-tier dock — centered transport above an evenly-spaced glass utility pill
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                                    .testTag("player_touch_bottom_dock"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                touchPrimaryTransportCluster(42, 44, 52, 12)

                                val utilSize = if (showLiveEdgeAction) 40 else 42
                                val utilIcon = if (showLiveEdgeAction) 18 else 19
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(LiveTouchDockShape)
                                        .background(LiveTouchDockBg, LiveTouchDockShape)
                                        .border(1.dp, LiveTouchDockBorder, LiveTouchDockShape)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    restartLiveButton(utilSize, utilIcon)
                                    if (showLiveEdgeAction) {
                                        jumpLiveButton(utilSize, utilIcon)
                                    }
                                    BorderlessGhostCircleButton(
                                        icon = AetherIcons.channelsList,
                                        contentDescription = "Canali",
                                        selected = isEpgOverlayOpen,
                                        sizeDp = utilSize,
                                        iconSizeDp = utilIcon,
                                        onClick = {
                                            setShowInfoPanel(false)
                                            onUserInteraction()
                                            onToggleEpgOverlay()
                                        },
                                        modifier = Modifier
                                            .focusRequester(playPauseFocusRequester)
                                            .testTag("player_epg_overlay_toggle")
                                    )
                                    BorderlessGhostCircleButton(
                                        icon = AetherIcons.info,
                                        contentDescription = "Informazioni programma",
                                        selected = showInfoPanel,
                                        sizeDp = utilSize,
                                        iconSizeDp = utilIcon,
                                        onClick = {
                                            if (showMoreMenu) onToggleMoreMenu()
                                            setShowInfoPanel(!showInfoPanel)
                                            onUserInteraction()
                                        },
                                        modifier = Modifier.testTag("player_info_button")
                                    )
                                    BorderlessGhostCircleButton(
                                        icon = AetherIcons.quality,
                                        contentDescription = "Qualità e tracce",
                                        sizeDp = utilSize,
                                        iconSizeDp = utilIcon,
                                        onClick = {
                                            setShowInfoPanel(false)
                                            onUserInteraction()
                                            onOpenTracks()
                                        },
                                        modifier = Modifier.testTag("player_tracks_button")
                                    )
                                    BorderlessGhostCircleButton(
                                        icon = AetherIcons.moreHorizontal,
                                        contentDescription = "Altre opzioni",
                                        selected = showMoreMenu || showSleepTimerPopover || sleepTimerPreset != SleepTimerPreset.OFF,
                                        sizeDp = utilSize,
                                        iconSizeDp = utilIcon,
                                        onClick = {
                                            setShowInfoPanel(false)
                                            onUserInteraction()
                                            onToggleMoreMenu()
                                        },
                                        modifier = Modifier
                                            .focusRequester(moreButtonFocusRequester)
                                            .testTag("player_more_button")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // TV Broadcast Split Dock (unchanged D-Pad focus order)
                    if (this@BoxWithConstraints.maxWidth >= 560.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            tvLiveTransportBlock(Modifier.weight(1f, fill = false))
                            Spacer(modifier = Modifier.width(12.dp))
                            utilityIconsBlock(false, actionBtnSize, actionIconSize, 9)
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            tvLiveTransportBlock(Modifier.fillMaxWidth())
                            utilityIconsBlock(true, actionBtnSize, actionIconSize, 9)
                        }
                    }
                }
            } else {
                if (this@BoxWithConstraints.maxWidth >= 560.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        nextUpBlock(
                            Modifier
                                .weight(1f)
                                .padding(end = 16.dp)
                        )
                        utilityIconsBlock(false, actionBtnSize, actionIconSize, if (isMobileTouch) 8 else 9)
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        nextUpBlock(Modifier.fillMaxWidth())
                        utilityIconsBlock(true, actionBtnSize, actionIconSize, if (isMobileTouch) 8 else 9)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LiveCircularSeekButton(
    icon: ImageVector,
    centerLabel: String?,
    contentDescription: String,
    onClick: () -> Unit,
    sizeDp: Int = 42,
    iconSizeDp: Int = 25,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 950f),
        label = "live_seek_circle_scale"
    )
    val contentColor = if (focused) LiveIosFocusInk else AetherWhite

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = CircleShape,
                focused = focused,
                transparentPlayer = true
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = AetherWhite),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(iconSizeDp.dp)
        )
        if (centerLabel != null) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (sizeDp >= 46) 9.sp else 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
    }
}

@Composable
private fun BorderlessGhostCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    emphasized: Boolean = false,
    iconTintOverride: Color? = null,
    sizeDp: Int = 42,
    iconSizeDp: Int = 19,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 950f),
        label = "live_circle_scale"
    )

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = CircleShape,
                selected = selected,
                focused = focused,
                emphasized = emphasized,
                transparentPlayer = true
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = AetherWhite),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                focused -> LiveIosFocusInk
                iconTintOverride != null -> iconTintOverride
                selected -> AetherTeal
                else -> AetherWhite
            },
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

@Composable
private fun OnAirLiveBadge(
    liveTimeshiftState: LiveTimeshiftState = LiveTimeshiftState(),
    isPlaying: Boolean = true,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "on_air_dot_pulse")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "on_air_dot_alpha"
    )
    var focused by remember { mutableStateOf(false) }

    val isPausedState = liveTimeshiftState.isPaused
    val isManualDelay = liveTimeshiftState.isTimeshifted
    val badgeText = when {
        isPausedState && liveTimeshiftState.liveOffsetMs >= 1_000L ->
            "IN PAUSA · ${LiveTimeshiftUrlBuilder.formatOffsetBadge(liveTimeshiftState.liveOffsetMs)}"
        isPausedState -> "IN PAUSA"
        isManualDelay && liveTimeshiftState.isRestartFromBeginning -> "DALL'INIZIO"
        isManualDelay && liveTimeshiftState.liveOffsetMs > 3_000L ->
            "IN DIFFERITA ${LiveTimeshiftUrlBuilder.formatOffsetBadge(liveTimeshiftState.liveOffsetMs)}"
        else -> "IN ONDA"
    }
    val dotColor = when {
        isPausedState || (isManualDelay && (liveTimeshiftState.isRestartFromBeginning || liveTimeshiftState.liveOffsetMs > 3_000L)) -> AetherTeal
        else -> AetherLiveRed
    }

    Row(
        modifier = Modifier
            .aetherLiquidGlassPill(
                shape = LivePillShape,
                focused = focused,
                transparentPlayer = true
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 3.5.dp)
            .testTag("player_live_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.5.dp)
                .graphicsLayer { alpha = if (isPausedState) 1f else dotAlpha }
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = if (focused) LiveIosFocusInk else AetherWhite,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
    }
}

/**
 * Translucent iOS / tvOS Liquid Glass "Altro" action menu popover floating above the bottom pills.
 */
@Composable
fun PlayerMoreActionsPopover(
    isLive: Boolean,
    isPlaying: Boolean = true,
    isMuted: Boolean,
    playbackSpeed: Float,
    aspectMode: VideoAspectMode,
    isEpgOverlayOpen: Boolean,
    sleepTimerPreset: SleepTimerPreset,
    sleepTimerRemainingMs: Long?,
    onTogglePlayPause: () -> Unit = {},
    onRestartProgram: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onOpenSpeed: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleEpgOverlay: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFillMode = aspectMode == VideoAspectMode.FILL

    Column(
        modifier = modifier
            .widthIn(min = 224.dp, max = 272.dp)
            .aetherFloatingSurface(shape = LiveInfoPanelShape)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("player_more_popover"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (isLive) {
            MorePopoverRow(
                icon = if (isPlaying) AetherIcons.pause else AetherIcons.play,
                label = if (isPlaying) "Metti in pausa" else "Riprendi diretta",
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("player_play_pause_button")
            )
        }

        MorePopoverRow(
            icon = AetherIcons.restartProgram,
            label = "Ricomincia dall'inizio",
            onClick = onRestartProgram,
            modifier = Modifier.testTag("player_restart_button")
        )

        if (isLive) {
            MorePopoverRow(
                icon = AetherIcons.replay10,
                label = "Indietro 10 secondi",
                onClick = { onSeekBy(-10_000L) },
                modifier = Modifier.testTag("player_rewind_10_button")
            )
            MorePopoverRow(
                icon = AetherIcons.forward10,
                label = "Avanti 10 secondi",
                onClick = { onSeekBy(10_000L) },
                modifier = Modifier.testTag("player_forward_10_button")
            )
        } else {
            MorePopoverRow(
                icon = AetherIcons.speed,
                label = "Velocità (${playbackSpeed}x)",
                onClick = onOpenSpeed,
                modifier = Modifier.testTag("player_speed_button")
            )
        }

        MorePopoverRow(
            icon = if (isMuted) AetherIcons.volumeOff else AetherIcons.volumeOn,
            label = if (isMuted) "Riattiva audio" else "Silenzia audio",
            highlighted = isMuted,
            onClick = onToggleMute,
            modifier = Modifier.testTag("player_mute_button")
        )

        val timerLabel = if (sleepTimerPreset != SleepTimerPreset.OFF && sleepTimerRemainingMs != null) {
            "Timer (${formatSleepCountdown(sleepTimerRemainingMs)})"
        } else {
            "Timer spegnimento"
        }
        MorePopoverRow(
            icon = AetherIcons.sleepTimer,
            label = timerLabel,
            highlighted = sleepTimerPreset != SleepTimerPreset.OFF,
            onClick = onOpenSleepTimer,
            modifier = Modifier.testTag("player_sleep_timer_button")
        )

        if (!isLive) {
            MorePopoverRow(
                icon = AetherIcons.tvGuide(isEpgOverlayOpen),
                label = "Guida TV",
                highlighted = isEpgOverlayOpen,
                onClick = onToggleEpgOverlay,
                modifier = Modifier.testTag("player_epg_overlay_toggle")
            )
        }

        MorePopoverRow(
            icon = if (isFillMode) AetherIcons.fullscreenExit else AetherIcons.fullscreen,
            label = if (isFillMode) "Formato: Adatta" else "Formato: Zoom",
            highlighted = isFillMode,
            onClick = onToggleFullscreen,
            modifier = Modifier.testTag("player_fullscreen_button")
        )

        MorePopoverRow(
            icon = AetherIcons.externalLink,
            label = "Player esterno",
            onClick = onOpenExternal,
            modifier = Modifier.testTag("player_external_button")
        )
    }
}

@Composable
private fun MorePopoverRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    val rowBg = when {
        focused -> AetherPillFocusedBg
        highlighted -> AetherButtonSelected
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(LivePopoverItemShape)
            .background(rowBg, LivePopoverItemShape)
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = LivePopoverItemShape,
                borderWidth = 1.7.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = if (focused) AetherPillFocusedInk else AetherWhite),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                focused -> AetherPillFocusedInk
                highlighted -> AetherTeal
                else -> AetherWhite.copy(alpha = 0.92f)
            },
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                focused -> AetherPillFocusedInk
                highlighted -> AetherTeal
                else -> AetherTextPrimary
            },
            fontWeight = if (focused || highlighted) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Translucent iOS / tvOS Liquid Glass Sleep Timer Popover floating above the bottom pills.
 */
@Composable
fun SleepTimerPopover(
    activePreset: SleepTimerPreset,
    remainingMs: Long?,
    onSelectPreset: (SleepTimerPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .widthIn(min = 224.dp, max = 264.dp)
            .aetherFloatingSurface(shape = LiveInfoPanelShape)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("sleep_timer_popover"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AetherIcons.sleepTimer,
                    contentDescription = null,
                    tint = AetherTeal,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Timer Spegnimento",
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            if (remainingMs != null && activePreset != SleepTimerPreset.OFF) {
                Text(
                    text = formatSleepCountdown(remainingMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTeal,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        HorizontalDivider(
            color = AetherWhite.copy(alpha = 0.14f),
            thickness = 0.7.dp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )

        SleepTimerPreset.entries.forEach { preset ->
            val selected = preset == activePreset
            var focused by remember { mutableStateOf(false) }

            val presetBg = when {
                focused -> AetherPillFocusedBg
                selected -> AetherButtonSelected
                else -> Color.Transparent
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 42.dp)
                    .clip(LivePopoverItemShape)
                    .background(presetBg, LivePopoverItemShape)
                    .aetherDynamicFocusBorder(
                        focused = focused,
                        shape = LivePopoverItemShape,
                        borderWidth = 1.7.dp
                    )
                    .dpadActivatable(
                        onActivate = { onSelectPreset(preset) },
                        onFocusChange = { focused = it }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = if (focused) AetherPillFocusedInk else AetherWhite),
                        role = Role.RadioButton,
                        onClick = { onSelectPreset(preset) }
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("sleep_preset_${preset.name}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        focused -> AetherPillFocusedInk
                        selected -> AetherTeal
                        else -> AetherTextPrimary
                    },
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium
                )
                if (selected) {
                    Icon(
                        imageVector = AetherIcons.check,
                        contentDescription = "Attivo",
                        tint = if (focused) AetherPillFocusedInk else AetherTeal,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

internal fun buildHudMetadataLine(
    isLive: Boolean,
    nowProgramStartMs: Long?,
    nowProgramEndMs: Long?,
    categoryName: String,
    subtitle: String,
    currentPositionMs: Long,
    durationMs: Long,
    timeFormatter: SimpleDateFormat,
    nowMs: Long = System.currentTimeMillis()
): String {
    val parts = mutableListOf<String>()
    if (isLive) {
        if (nowProgramStartMs != null && nowProgramEndMs != null) {
            parts.add("${timeFormatter.format(Date(nowProgramStartMs))}–${timeFormatter.format(Date(nowProgramEndMs))}")
        }
        if (categoryName.isNotBlank()) {
            parts.add(categoryName.uppercase(Locale.ITALIAN))
        }
        if (nowProgramEndMs != null && nowProgramEndMs > nowMs) {
            val minsLeft = ((nowProgramEndMs - nowMs) / 60_000L).coerceAtLeast(1L)
            parts.add("ancora $minsLeft min")
        }
    } else {
        if (durationMs > 0L) {
            parts.add("${formatOsdDuration(currentPositionMs)} / ${formatOsdDuration(durationMs)}")
        }
        val catOrSub = subtitle.ifBlank { categoryName }
        if (catOrSub.isNotBlank()) {
            parts.add(catOrSub.uppercase(Locale.ITALIAN))
        }
        if (durationMs > currentPositionMs && durationMs > 0L) {
            val minsLeft = ((durationMs - currentPositionMs) / 60_000L).coerceAtLeast(1L)
            parts.add("ancora $minsLeft min")
        }
    }
    return parts.joinToString(" · ")
}

internal fun formatOsdDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
