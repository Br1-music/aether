package com.example.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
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
import com.example.domain.model.VideoAspectMode
import com.example.player.PlayerPlaybackState
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIosFloatingCapsuleBrush
import com.example.ui.theme.AetherIosSpecularBorderBrush
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherLiquidGlassPill
import java.util.Locale

private val CinemaTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.72f),
    offset = Offset(0f, 1.5f),
    blurRadius = 9f
)

private val EPISODE_CODE_REGEX = Regex("""(?i)\bS(\d{1,2})\s*E(\d{1,3})\b""")
private val VodPillShape = RoundedCornerShape(50)
private val VodEpisodeBadgeShape = RoundedCornerShape(50)
private val VodInfoPanelShape = RoundedCornerShape(16.dp)
private val VodIosGlassRest = Color(0xB8141136)
private val VodIosGlassSelected = Color(0xE0392E9E)
private val VodIosFocusInk = Color(0xFF0A081E)

internal data class VodDockMetadata(
    val seriesName: String,
    val episodeCode: String,
    val displayTitle: String,
    val metaLine: String
)

/**
 * Resolves the (eyebrow, headline) pair for Movies & TV Series Episodes so that
 * series names and episode badges (e.g. "VisionQuest • S1E3") are NEVER duplicated across lines.
 */
internal fun resolveVodOsdHeader(
    media: ActiveMediaDescriptor?,
    isSeriesEpisode: Boolean
): Pair<String, String> {
    val resolved = resolveVodDockMetadata(media, isSeriesEpisode)
    val eyebrow = if (isSeriesEpisode) {
        listOf(resolved.seriesName, resolved.episodeCode)
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")
    } else {
        listOf(media?.releaseYear.orEmpty().trim(), media?.categoryName.orEmpty().trim())
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")
    }
    val finalEyebrow = if (eyebrow.equals(resolved.displayTitle, ignoreCase = true)) "" else eyebrow
    return finalEyebrow to resolved.displayTitle
}

/**
 * Resolves clean, deduplicated Cinema HUD metadata for Movies and TV Series Episodes,
 * extracting normalized series name, episode code ("S01E03" / "S1E3"), episode title, and year/category.
 */
internal fun resolveVodDockMetadata(
    media: ActiveMediaDescriptor?,
    isSeriesEpisode: Boolean
): VodDockMetadata {
    if (media == null) {
        return VodDockMetadata(
            seriesName = "",
            episodeCode = "",
            displayTitle = "Aether Player",
            metaLine = ""
        )
    }
    if (!isSeriesEpisode) {
        val meta = listOf(media.releaseYear.trim(), media.categoryName.trim())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        return VodDockMetadata(
            seriesName = "",
            episodeCode = "",
            displayTitle = media.title.trim().ifBlank { "Aether Player" },
            metaLine = meta
        )
    }

    val rawTitle = media.title.trim()
    val rawSubtitle = media.subtitle.trim()
    val seriesName = media.seriesTitle.trim().ifBlank {
        rawTitle.substringBefore(" • ").substringBefore(" - ").substringBefore(" — ").trim()
            .takeUnless { EPISODE_CODE_REGEX.matches(it) }
            .orEmpty()
    }
    val rawBadge = media.episodeBadge.trim().ifBlank {
        EPISODE_CODE_REGEX.find(rawTitle)?.value
            ?: EPISODE_CODE_REGEX.find(rawSubtitle)?.value
            ?: ""
    }.uppercase(Locale.ITALIAN).replace(" ", "")

    fun stripRedundantPrefix(candidate: String): String {
        var cleaned = candidate.trim()
        if (seriesName.isNotBlank() && cleaned.startsWith(seriesName, ignoreCase = true)) {
            cleaned = cleaned.drop(seriesName.length).trimStart(' ', '•', '·', '-', '—', ':', '|')
        }
        if (rawBadge.isNotBlank() && cleaned.startsWith(rawBadge, ignoreCase = true)) {
            cleaned = cleaned.drop(rawBadge.length).trimStart(' ', '•', '·', '-', '—', ':', '|')
        }
        cleaned = EPISODE_CODE_REGEX.replace(cleaned, "").trim(' ', '•', '·', '-', '—', ':', '|')
        return cleaned
    }

    val cleanFromSubtitle = stripRedundantPrefix(rawSubtitle)
    val cleanFromTitle = stripRedundantPrefix(rawTitle)

    val episodeTitle = when {
        cleanFromSubtitle.isNotBlank() && !cleanFromSubtitle.equals(seriesName, ignoreCase = true) -> cleanFromSubtitle
        cleanFromTitle.isNotBlank() && !cleanFromTitle.equals(seriesName, ignoreCase = true) -> cleanFromTitle
        rawBadge.isNotBlank() -> "Episodio $rawBadge"
        seriesName.isNotBlank() -> seriesName
        else -> rawTitle.ifBlank { "Aether Player" }
    }

    val meta = listOf(media.releaseYear.trim(), media.categoryName.trim())
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    return VodDockMetadata(
        seriesName = seriesName,
        episodeCode = rawBadge,
        displayTitle = episodeTitle,
        metaLine = meta
    )
}

/**
 * Borderless, Ultra-Transparent Cinema HUD for Movies & TV Series Episodes:
 * - Upper ~68% of the video frame remains 100% open and unobstructed
 * - Floats directly over a soft transparent bottom gradient scrim (zero opaque card container)
 * - Displays:
 *   1. Official TMDB transparent title logo (with bold display headline fallback) + series/episode code badge (`S1E3`)
 *   2. Metadata line (`2025 · Azione, Crime` or `Serie · S1E3 · Titolo Episodio`)
 *   3. Remaining time (`ancora 96 min`)
 *   4. 2-line plot synopsis
 *   5. Full-width slim scrubber + inline right timestamp (`0:05 / 1:36:51`)
 *   6. Split bottom frosted action row:
 *      - Left: `Torna al titolo` pill + circular `Play/Pausa` button (+ `Prossimo` when series has next ep)
 *      - Right: `Qualità` pill + `Info` pill (opens frosted Info & Controlli popover with full overview & tools)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrimeVideoVodOsd(
    media: ActiveMediaDescriptor?,
    playbackState: PlayerPlaybackState,
    aspectMode: VideoAspectMode,
    showPipButton: Boolean,
    sleepTimerPreset: SleepTimerPreset,
    sleepTimerRemainingMs: Long?,
    showSleepTimerPopover: Boolean,
    isSeriesEpisode: Boolean,
    hasNextEpisode: Boolean,
    nextEpisodeTitle: String,
    playPauseFocusRequester: FocusRequester,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onRestartProgram: () -> Unit,
    onPlayNextEpisode: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenSpeed: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSleepTimerPopover: () -> Unit,
    onSelectSleepTimer: (SleepTimerPreset) -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenExternal: () -> Unit,
    onUserInteraction: () -> Unit,
    officialLogoUrl: String = "",
    overview: String = "",
    isTv: Boolean = true,
    onToggleOrientation: (() -> Unit)? = null,
    onToggleLock: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var scrubberFocused by remember { mutableStateOf(false) }
    var logoLoadFailed by remember(officialLogoUrl) { mutableStateOf(false) }
    var showInfoPopover by remember { mutableStateOf(false) }

    BackHandler(enabled = showInfoPopover) {
        showInfoPopover = false
    }

    val trackHeight by animateDpAsState(
        targetValue = when {
            !isTv -> 5.dp
            scrubberFocused -> 5.5.dp
            else -> 3.5.dp
        },
        animationSpec = spring(stiffness = 620f),
        label = "vod_scrubber_height"
    )

    val durationMs = playbackState.durationMs.coerceAtLeast(0L)
    val positionMs = playbackState.currentPositionMs.coerceAtLeast(0L)
    val seekProgress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val bufferedProgress = if (durationMs > 0L) {
        (playbackState.bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(seekProgress, 1f)
    } else seekProgress
    val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
    val remainingMinutes = if (durationMs > 0L) {
        ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
    } else 0L

    val dockMeta = remember(media, isSeriesEpisode) {
        resolveVodDockMetadata(media, isSeriesEpisode)
    }
    val effectiveLogoUrl = remember(officialLogoUrl, media?.officialLogoUrl) {
        officialLogoUrl.ifBlank { media?.officialLogoUrl.orEmpty() }.trim()
    }
    val effectiveOverview = remember(overview, media?.overview) {
        overview.ifBlank { media?.overview.orEmpty() }.trim()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("prime_video_vod_osd")
    ) {
        val isTabletLayout = !isTv && (
            minOf(maxWidth, maxHeight) >= 500.dp ||
                (maxWidth >= 700.dp && maxHeight >= 460.dp)
            )
        val isSmartphoneTouch = !isTv && !isTabletLayout
        val isTouchDevice = !isTv
        val isShortLandscape = isSmartphoneTouch && maxHeight < 460.dp
        val popoverMaxHeight = (maxHeight * 0.56f).coerceIn(140.dp, 280.dp)

        if (isTouchDevice) {
            // Unified Smartphone & Tablet Top Bar: Back on top-left (never duplicated at bottom),
            // compact title/episode on smartphones (tablets show rich TMDB title block above the scrubber),
            // and Lock / Aspect / Rotate / PiP on top-right. Center of screen stays 100% unobstructed.
            val isZoomed = aspectMode == VideoAspectMode.FILL
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VodFrostedCircleButton(
                    icon = AetherIcons.back,
                    contentDescription = "Torna al titolo",
                    sizeDp = 44,
                    iconSizeDp = 21,
                    onClick = {
                        onUserInteraction()
                        onBack()
                    },
                    modifier = Modifier.testTag("player_back_button")
                )

                if (isSmartphoneTouch) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        val topTitle = if (isSeriesEpisode && dockMeta.seriesName.isNotBlank()) {
                            dockMeta.seriesName
                        } else {
                            dockMeta.displayTitle
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = topTitle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = if (isShortLandscape) 15.sp else 16.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .then(if (!isSeriesEpisode) Modifier.testTag("player_program_title") else Modifier)
                            )
                            if (isSeriesEpisode && dockMeta.episodeCode.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .aetherLiquidGlassPill(
                                            shape = VodEpisodeBadgeShape,
                                            selected = true,
                                            transparentPlayer = true
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                        .testTag("player_episode_code_badge")
                                ) {
                                    Text(
                                        text = dockMeta.episodeCode,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = AetherTeal,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        val subLine = if (isSeriesEpisode) {
                            dockMeta.displayTitle
                        } else {
                            listOf(
                                dockMeta.metaLine,
                                if (remainingMinutes > 0L) "ancora $remainingMinutes min" else ""
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                        }
                        if (subLine.isNotBlank()) {
                            Text(
                                text = subLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherWhite.copy(alpha = 0.84f),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag(if (isSeriesEpisode) "player_program_title" else "prime_vod_subtitle")
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isTabletLayout) 8.dp else 6.dp)
                ) {
                    if (onToggleLock != null) {
                        VodFrostedCircleButton(
                            icon = AetherIcons.lock,
                            contentDescription = "Blocca schermo",
                            sizeDp = if (isTabletLayout) 42 else 40,
                            iconSizeDp = 18,
                            onClick = {
                                onUserInteraction()
                                onToggleLock()
                            },
                            modifier = Modifier.testTag("player_lock_button")
                        )
                    }
                    VodFrostedCircleButton(
                        icon = if (isZoomed) AetherIcons.fullscreenExit else AetherIcons.fullscreen,
                        contentDescription = if (isZoomed) "Adatta schermo" else "Zoom schermo",
                        selected = isZoomed,
                        sizeDp = if (isTabletLayout) 42 else 40,
                        iconSizeDp = 18,
                        onClick = {
                            onUserInteraction()
                            onToggleFullscreen()
                        },
                        modifier = Modifier.testTag("player_top_aspect_button")
                    )
                    if (onToggleOrientation != null) {
                        VodFrostedCircleButton(
                            icon = AetherIcons.screenRotate,
                            contentDescription = "Ruota schermo",
                            sizeDp = if (isTabletLayout) 42 else 40,
                            iconSizeDp = 18,
                            onClick = {
                                onUserInteraction()
                                onToggleOrientation()
                            },
                            modifier = Modifier.testTag("player_rotate_button")
                        )
                    }
                    if (showPipButton) {
                        VodFrostedCircleButton(
                            icon = AetherIcons.pip,
                            contentDescription = "Picture-in-Picture",
                            sizeDp = if (isTabletLayout) 42 else 40,
                            iconSizeDp = 18,
                            onClick = {
                                onUserInteraction()
                                onEnterPip()
                            },
                            modifier = Modifier.testTag("player_pip_button")
                        )
                    }
                }
            }
        } else if (showPipButton) {
            VodFrostedCircleButton(
                icon = AetherIcons.pip,
                contentDescription = "Picture-in-Picture",
                onClick = {
                    onUserInteraction()
                    onEnterPip()
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("player_pip_button")
            )
        }

        // Borderless Transparent Bottom Cinema HUD floating directly over the video scrim
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = if (isSmartphoneTouch) 2.dp else 10.dp, vertical = 4.dp)
                .testTag("player_bottom_osd"),
            verticalArrangement = Arrangement.spacedBy(if (isSmartphoneTouch) 6.dp else 8.dp)
        ) {
            // Sleep Timer Popover floating cleanly above the bottom bar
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
                        .padding(bottom = 8.dp)
                        .heightIn(max = popoverMaxHeight)
                        .verticalScroll(rememberScrollState())
                )
            }

            // Frosted "Info & Controlli" Popover above the bar when "Info" pill is toggled
            AnimatedVisibility(
                visible = showInfoPopover && !showSleepTimerPopover,
                enter = fadeIn(tween(140)) + expandVertically(tween(160), expandFrom = Alignment.Bottom),
                exit = fadeOut(tween(110)) + shrinkVertically(tween(130), shrinkTowards = Alignment.Bottom),
                modifier = Modifier.align(Alignment.End)
            ) {
                Column(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .fillMaxWidth()
                        .widthIn(max = if (isSmartphoneTouch) 460.dp else 520.dp)
                        .heightIn(max = popoverMaxHeight)
                        .aetherFloatingSurface(shape = VodInfoPanelShape)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isSmartphoneTouch) 16.dp else 20.dp, vertical = 14.dp)
                        .testTag("player_info_popover"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val infoHeadline = if (isSeriesEpisode && dockMeta.seriesName.isNotBlank()) {
                        listOf(dockMeta.seriesName, dockMeta.episodeCode, dockMeta.displayTitle)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                    } else {
                        dockMeta.displayTitle
                    }
                    Text(
                        text = infoHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                    if (effectiveOverview.isNotBlank()) {
                        Text(
                            text = effectiveOverview,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = AetherWhite.copy(alpha = 0.90f),
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = AetherWhite.copy(alpha = 0.14f))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val speedDesc = if (playbackState.playbackSpeed == 1.0f) {
                            "Velocità 1x"
                        } else {
                            "Velocità ${playbackState.playbackSpeed}x"
                        }
                        VodFrostedCircleButton(
                            icon = AetherIcons.speed,
                            contentDescription = speedDesc,
                            selected = playbackState.playbackSpeed != 1.0f,
                            sizeDp = 40,
                            iconSizeDp = 19,
                            onClick = {
                                onUserInteraction()
                                showInfoPopover = false
                                onOpenSpeed()
                            },
                            modifier = Modifier.testTag("player_speed_button")
                        )
                        VodFrostedCircleButton(
                            icon = if (playbackState.isMuted) {
                                AetherIcons.volumeOff
                            } else {
                                AetherIcons.volumeOn
                            },
                            contentDescription = if (playbackState.isMuted) "Riattiva audio" else "Silenzia audio",
                            selected = playbackState.isMuted,
                            sizeDp = 40,
                            iconSizeDp = 19,
                            onClick = {
                                onUserInteraction()
                                onToggleMute()
                            },
                            modifier = Modifier.testTag("player_mute_button")
                        )
                        VodFrostedCircleButton(
                            icon = AetherIcons.sleepTimer,
                            contentDescription = if (sleepTimerPreset != SleepTimerPreset.OFF && sleepTimerRemainingMs != null) {
                                "Timer spegnimento ${formatSleepCountdown(sleepTimerRemainingMs)}"
                            } else {
                                "Timer spegnimento"
                            },
                            selected = sleepTimerPreset != SleepTimerPreset.OFF,
                            sizeDp = 40,
                            iconSizeDp = 19,
                            onClick = {
                                onUserInteraction()
                                showInfoPopover = false
                                onToggleSleepTimerPopover()
                            },
                            modifier = Modifier.testTag("player_sleep_timer_button")
                        )
                        val isZoomed = aspectMode == VideoAspectMode.FILL
                        VodFrostedCircleButton(
                            icon = if (isZoomed) AetherIcons.fullscreenExit else AetherIcons.fullscreen,
                            contentDescription = if (isZoomed) "Adatta schermo" else "Zoom schermo",
                            selected = isZoomed,
                            sizeDp = 40,
                            iconSizeDp = 19,
                            onClick = {
                                onUserInteraction()
                                onToggleFullscreen()
                            },
                            modifier = Modifier.testTag("player_fullscreen_button")
                        )
                        VodFrostedCircleButton(
                            icon = AetherIcons.externalLink,
                            contentDescription = "Apri in player esterno",
                            sizeDp = 40,
                            iconSizeDp = 19,
                            onClick = {
                                onUserInteraction()
                                showInfoPopover = false
                                onOpenExternal()
                            },
                            modifier = Modifier.testTag("player_external_button")
                        )
                    }
                }
            }

            // TIER 1: Official TMDB Title Logo (or Bold Display Title) + Series/Episode Badge (TV / Tablet layout)
            if (!isSmartphoneTouch) {
            Column(
                modifier = Modifier.fillMaxWidth(0.76f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (effectiveLogoUrl.isNotBlank() && !logoLoadFailed) {
                    val logoReq = rememberBoundedImageRequest(effectiveLogoUrl, 520, 140)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = logoReq,
                            contentDescription = dockMeta.seriesName.ifBlank { dockMeta.displayTitle },
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            onError = { logoLoadFailed = true },
                            modifier = Modifier
                                .heightIn(min = 32.dp, max = 56.dp)
                                .widthIn(max = 280.dp)
                                .testTag("player_tmdb_logo")
                        )
                        if (isSeriesEpisode && dockMeta.episodeCode.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .aetherLiquidGlassPill(
                                        shape = VodEpisodeBadgeShape,
                                        selected = true,
                                        transparentPlayer = true
                                    )
                                    .padding(horizontal = 10.dp, vertical = 3.5.dp)
                                    .testTag("player_episode_code_badge")
                            ) {
                                Text(
                                    text = dockMeta.episodeCode,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        letterSpacing = 0.7.sp,
                                        shadow = CinemaTextShadow
                                    ),
                                    color = AetherTeal,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                } else {
                    // Crisp bold display headline matching IMG_4439 when no TMDB PNG logo exists
                    val displayHeadline = if (isSeriesEpisode && dockMeta.seriesName.isNotBlank()) {
                        dockMeta.seriesName
                    } else {
                        dockMeta.displayTitle
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = displayHeadline,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.6).sp,
                                shadow = CinemaTextShadow
                            ),
                            color = AetherWhite,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .then(if (!isSeriesEpisode) Modifier.testTag("player_program_title") else Modifier)
                        )
                        if (isSeriesEpisode && dockMeta.episodeCode.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .aetherLiquidGlassPill(
                                        shape = VodEpisodeBadgeShape,
                                        selected = true,
                                        transparentPlayer = true
                                    )
                                    .padding(horizontal = 10.dp, vertical = 3.5.dp)
                                    .testTag("player_episode_code_badge")
                            ) {
                                Text(
                                    text = dockMeta.episodeCode,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        letterSpacing = 0.7.sp,
                                        shadow = CinemaTextShadow
                                    ),
                                    color = AetherTeal,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                // Series episode title OR movie year/category metadata line
                if (isSeriesEpisode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (dockMeta.displayTitle.isNotBlank()) {
                            Text(
                                text = dockMeta.displayTitle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("player_program_title")
                            )
                        }
                        if (dockMeta.metaLine.isNotBlank()) {
                            Text(
                                text = "·  ${dockMeta.metaLine}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherWhite.copy(alpha = 0.86f),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("prime_vod_subtitle")
                            )
                        }
                    }
                } else if (dockMeta.metaLine.isNotBlank()) {
                    Text(
                        text = dockMeta.metaLine,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            shadow = CinemaTextShadow
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("prime_vod_subtitle")
                    )
                }

                // Remaining time ("ancora 96 min") + optional speed/timer indicator
                if (remainingMinutes > 0L || sleepTimerPreset != SleepTimerPreset.OFF) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (remainingMinutes > 0L) {
                            Text(
                                text = "ancora $remainingMinutes min",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherWhite.copy(alpha = 0.90f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (playbackState.playbackSpeed != 1.0f) {
                            Text(
                                text = "· ${playbackState.playbackSpeed}x",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (sleepTimerPreset != SleepTimerPreset.OFF && sleepTimerRemainingMs != null) {
                            Text(
                                text = "· Timer ${formatSleepCountdown(sleepTimerRemainingMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 12.sp,
                                    shadow = CinemaTextShadow
                                ),
                                color = AetherTeal,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("player_sleep_timer_badge")
                            )
                        }
                    }
                }

                // 2-Line Synopsis directly above the progress bar
                if (effectiveOverview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = effectiveOverview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            shadow = CinemaTextShadow
                        ),
                        color = AetherWhite.copy(alpha = 0.95f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("player_program_synopsis")
                    )
                }
            }
            }

            // TIER 2: Inline Slim Full-Width Scrubber + Right Timestamp ("0:05 / 1:36:51")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isSmartphoneTouch) 10.dp else 14.dp)
            ) {
                Slider(
                    value = seekProgress,
                    onValueChange = { fraction ->
                        onUserInteraction()
                        if (durationMs > 0L) {
                            onSeekTo((fraction * durationMs).toLong())
                        }
                    },
                    valueRange = 0f..1f,
                    enabled = durationMs > 0L,
                    thumb = {
                        if ((isTouchDevice || scrubberFocused) && durationMs > 0L) {
                            Box(
                                modifier = Modifier
                                    .size(if (isTouchDevice) 14.dp else 13.dp)
                                    .clip(CircleShape)
                                    .background(AetherWhite)
                                    .border(1.dp, AetherTeal.copy(alpha = 0.85f), CircleShape)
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
                                .clip(VodPillShape)
                                .background(AetherWhite.copy(alpha = 0.24f))
                        ) {
                            if (bufferedProgress > seekProgress) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bufferedProgress)
                                        .height(trackHeight)
                                        .clip(VodPillShape)
                                        .background(AetherWhite.copy(alpha = 0.42f))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(seekProgress)
                                    .height(trackHeight)
                                    .clip(VodPillShape)
                                    .background(AetherWavyProgressGradient)
                            )
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = AetherWhite,
                        activeTrackColor = AetherTeal,
                        inactiveTrackColor = AetherWhite.copy(alpha = 0.34f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isTouchDevice) 34.dp else 14.dp)
                        .onFocusChanged { scrubberFocused = it.isFocused }
                        .onKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = formatCompactVodTime(positionMs),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = if (isSmartphoneTouch) 12.sp else 13.sp,
                            fontFeatureSettings = "tnum",
                            shadow = CinemaTextShadow
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("player_elapsed_time")
                    )
                    Text(
                        text = "/",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = if (isSmartphoneTouch) 12.sp else 13.sp,
                            shadow = CinemaTextShadow
                        ),
                        color = AetherWhite.copy(alpha = 0.78f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = formatCompactVodTime(durationMs),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = if (isSmartphoneTouch) 12.sp else 13.sp,
                            fontFeatureSettings = "tnum",
                            shadow = CinemaTextShadow
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("player_remaining_time")
                    )
                }
            }

            // TIER 3: Clean Unified Bottom Control Dock (Touch: Smartphone & Tablet vs TV Cinema split bar)
            if (isTouchDevice) {
                val vodDockShape = RoundedCornerShape(26.dp)
                val vodDockBg = Color(0x660B0920)
                val vodDockBorder = Color(0x24FFFFFF)
                val isWideTabletDock = this@BoxWithConstraints.maxWidth >= 660.dp
                val isMediumLandscapeDock = this@BoxWithConstraints.maxWidth >= 520.dp && !isWideTabletDock

                val primaryVodTransport: @Composable (Int, Int, Int) -> Unit = { seekSize, playSize, gapDp ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(gapDp.dp)
                    ) {
                        VodCircularSeekButton(
                            icon = AetherIcons.replay10,
                            centerLabel = "10",
                            contentDescription = "Indietro di 10 secondi",
                            sizeDp = seekSize,
                            iconSizeDp = if (seekSize >= 44) 26 else 24,
                            onClick = {
                                onUserInteraction()
                                onSeekBy(-10_000L)
                            },
                            modifier = Modifier.testTag("player_rewind_10_button")
                        )

                        VodFrostedCircleButton(
                            icon = if (playbackState.isPlaying) AetherIcons.pause else AetherIcons.play,
                            contentDescription = if (playbackState.isPlaying) "Pausa" else "Riproduci",
                            emphasized = true,
                            sizeDp = playSize,
                            iconSizeDp = (playSize * 0.48f).toInt(),
                            onClick = {
                                onUserInteraction()
                                onTogglePlayPause()
                            },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )

                        VodCircularSeekButton(
                            icon = AetherIcons.forward10,
                            centerLabel = "10",
                            contentDescription = "Avanti di 10 secondi",
                            sizeDp = seekSize,
                            iconSizeDp = if (seekSize >= 44) 26 else 24,
                            onClick = {
                                onUserInteraction()
                                onSeekBy(10_000L)
                            },
                            modifier = Modifier.testTag("player_forward_10_button")
                        )
                    }
                }

                val restartVodBtn: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                    VodFrostedCircleButton(
                        icon = AetherIcons.restartProgram,
                        contentDescription = "Ricomincia dall'inizio",
                        sizeDp = btnSize,
                        iconSizeDp = iconSize,
                        onClick = {
                            onUserInteraction()
                            onRestartProgram()
                        },
                        modifier = Modifier.testTag("player_restart_button")
                    )
                }

                val speedVodBtn: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                    VodFrostedCircleButton(
                        icon = AetherIcons.speed,
                        contentDescription = "Velocità riproduzione ${playbackState.playbackSpeed}x",
                        selected = playbackState.playbackSpeed != 1.0f,
                        sizeDp = btnSize,
                        iconSizeDp = iconSize,
                        onClick = {
                            showInfoPopover = false
                            onUserInteraction()
                            onOpenSpeed()
                        },
                        modifier = Modifier.testTag("player_mobile_speed_pill")
                    )
                }

                val nextEpVodBtn: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                    VodFrostedCircleButton(
                        icon = AetherIcons.skipForward,
                        contentDescription = "Episodio successivo",
                        sizeDp = btnSize,
                        iconSizeDp = iconSize,
                        onClick = {
                            onUserInteraction()
                            onPlayNextEpisode()
                        },
                        modifier = Modifier.testTag("player_osd_next_episode_button")
                    )
                }

                val tracksVodBtn: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                    VodFrostedCircleButton(
                        icon = AetherIcons.quality,
                        contentDescription = "Qualità, audio e sottotitoli",
                        sizeDp = btnSize,
                        iconSizeDp = iconSize,
                        onClick = {
                            showInfoPopover = false
                            onUserInteraction()
                            onOpenTracks()
                        },
                        modifier = Modifier.testTag("player_tracks_button")
                    )
                }

                val infoVodBtn: @Composable (Int, Int) -> Unit = { btnSize, iconSize ->
                    VodFrostedCircleButton(
                        icon = AetherIcons.info,
                        contentDescription = "Informazioni e controlli",
                        selected = showInfoPopover,
                        sizeDp = btnSize,
                        iconSizeDp = iconSize,
                        onClick = {
                            if (showSleepTimerPopover) onToggleSleepTimerPopover()
                            showInfoPopover = !showInfoPopover
                            onUserInteraction()
                        },
                        modifier = Modifier.testTag("player_info_button")
                    )
                }

                when {
                    // Tablet (>= 660dp): Symmetrical 3-zone floating glass dock (Left: Restart/Speed, Center: -10s/Play/+10s, Right: Next/Quality/Info)
                    isWideTabletDock -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .clip(vodDockShape)
                                .background(vodDockBg, vodDockShape)
                                .border(1.dp, vodDockBorder, vodDockShape)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("player_touch_bottom_dock")
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.CenterStart),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                restartVodBtn(42, 19)
                                speedVodBtn(42, 19)
                            }

                            Box(modifier = Modifier.align(Alignment.Center)) {
                                primaryVodTransport(44, 50, 14)
                            }

                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isSeriesEpisode && hasNextEpisode) {
                                    nextEpVodBtn(42, 19)
                                }
                                tracksVodBtn(42, 19)
                                infoVodBtn(42, 19)
                            }
                        }
                    }

                    // Smartphone landscape (520..659dp): Clean single-row split capsule dock
                    isMediumLandscapeDock -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .clip(vodDockShape)
                                .background(vodDockBg, vodDockShape)
                                .border(1.dp, vodDockBorder, vodDockShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("player_touch_bottom_dock"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                primaryVodTransport(40, 46, 10)
                                if (isSeriesEpisode && hasNextEpisode) {
                                    nextEpVodBtn(40, 19)
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                restartVodBtn(40, 19)
                                speedVodBtn(40, 19)
                                tracksVodBtn(40, 19)
                                infoVodBtn(40, 19)
                            }
                        }
                    }

                    // Smartphone portrait (< 520dp): Clean 2-tier dock — centered transport above an evenly-spaced glass utility pill
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .testTag("player_touch_bottom_dock"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            primaryVodTransport(46, 54, 18)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(vodDockShape)
                                    .background(vodDockBg, vodDockShape)
                                    .border(1.dp, vodDockBorder, vodDockShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                restartVodBtn(42, 19)
                                speedVodBtn(42, 19)
                                if (isSeriesEpisode && hasNextEpisode) {
                                    nextEpVodBtn(42, 19)
                                }
                                tracksVodBtn(42, 19)
                                infoVodBtn(42, 19)
                            }
                        }
                    }
                }
            } else {
                // TV Cinema Split Icon-Only Bottom Action Row (unchanged D-Pad focus order)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        VodFrostedCircleButton(
                            icon = AetherIcons.back,
                            contentDescription = "Torna al titolo",
                            sizeDp = 42,
                            iconSizeDp = 20,
                            onClick = {
                                onUserInteraction()
                                onBack()
                            },
                            modifier = Modifier.testTag("player_back_button")
                        )

                        VodCircularSeekButton(
                            icon = AetherIcons.replay10,
                            centerLabel = "10",
                            contentDescription = "Indietro di 10 secondi",
                            onClick = {
                                onUserInteraction()
                                onSeekBy(-10_000L)
                            },
                            modifier = Modifier.testTag("player_rewind_10_button")
                        )

                        VodFrostedCircleButton(
                            icon = if (playbackState.isPlaying) AetherIcons.pause else AetherIcons.play,
                            contentDescription = if (playbackState.isPlaying) "Pausa" else "Riproduci",
                            emphasized = true,
                            sizeDp = 46,
                            iconSizeDp = 22,
                            onClick = {
                                onUserInteraction()
                                onTogglePlayPause()
                            },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )

                        VodCircularSeekButton(
                            icon = AetherIcons.forward10,
                            centerLabel = "10",
                            contentDescription = "Avanti di 10 secondi",
                            onClick = {
                                onUserInteraction()
                                onSeekBy(10_000L)
                            },
                            modifier = Modifier.testTag("player_forward_10_button")
                        )

                        VodFrostedCircleButton(
                            icon = AetherIcons.restartProgram,
                            contentDescription = "Ricomincia dall'inizio",
                            sizeDp = 42,
                            iconSizeDp = 20,
                            onClick = {
                                onUserInteraction()
                                onRestartProgram()
                            },
                            modifier = Modifier.testTag("player_restart_button")
                        )

                        if (isSeriesEpisode && hasNextEpisode) {
                            VodFrostedCircleButton(
                                icon = AetherIcons.skipForward,
                                contentDescription = "Episodio successivo",
                                sizeDp = 42,
                                iconSizeDp = 20,
                                onClick = {
                                    onUserInteraction()
                                    onPlayNextEpisode()
                                },
                                modifier = Modifier.testTag("player_osd_next_episode_button")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        VodFrostedCircleButton(
                            icon = AetherIcons.quality,
                            contentDescription = "Qualità, audio e sottotitoli",
                            sizeDp = 42,
                            iconSizeDp = 20,
                            onClick = {
                                showInfoPopover = false
                                onUserInteraction()
                                onOpenTracks()
                            },
                            modifier = Modifier.testTag("player_tracks_button")
                        )

                        VodFrostedCircleButton(
                            icon = AetherIcons.info,
                            contentDescription = "Informazioni e controlli",
                            selected = showInfoPopover,
                            sizeDp = 42,
                            iconSizeDp = 20,
                            onClick = {
                                if (showSleepTimerPopover) onToggleSleepTimerPopover()
                                showInfoPopover = !showInfoPopover
                                onUserInteraction()
                            },
                            modifier = Modifier.testTag("player_info_button")
                        )
                    }
                }
            }
        }
    }
}

private fun formatCompactVodTime(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

@Composable
private fun VodCircularSeekButton(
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
        label = "vod_seek_circle_scale"
    )
    val contentColor = if (focused) VodIosFocusInk else AetherWhite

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
                    fontSize = if (sizeDp >= 50) 9.5.sp else 8.5.sp,
                    lineHeight = 10.sp,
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
private fun VodFrostedCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    emphasized: Boolean = false,
    sizeDp: Int = 42,
    iconSizeDp: Int = 20,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 950f),
        label = "vod_circle_scale"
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
                focused -> VodIosFocusInk
                selected -> AetherTeal
                else -> AetherWhite
            },
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}
