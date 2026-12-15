package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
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
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.MediaContentType
import com.example.domain.model.SeriesEpisode
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherPillFocusedInk
import com.example.ui.theme.AetherTeal
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherLiquidGlassPill

const val DEFAULT_INTRO_SKIP_MS = 85_000L
const val INTRO_AUTO_SHOW_START_MS = 3_000L
const val INTRO_AUTO_SHOW_END_MS = 240_000L
const val INTRO_MANUAL_OSD_MAX_MS = 600_000L
const val NEXT_EPISODE_REMAINING_THRESHOLD_MS = 90_000L
const val NEXT_EPISODE_MIN_DURATION_MS = 180_000L

/**
 * Pure, deterministic helpers for TV Series "Salta Intro" and "Prossimo Episodio"
 * playback behavior so UI overlays and D-Pad shortcuts stay predictable and testable.
 */
object SeriesOverlayLogic {

    /**
     * Sorts episodes by (seasonNumber, episodeNumber) and returns the next episode
     * after [currentEpisodeId], seamlessly advancing across seasons (e.g. S1E10 -> S2E1).
     */
    fun findNextEpisode(
        episodes: List<SeriesEpisode>,
        currentEpisodeId: String
    ): SeriesEpisode? {
        if (episodes.isEmpty() || currentEpisodeId.isBlank()) return null
        val sorted = episodes.sortedWith(
            compareBy<SeriesEpisode>({ it.seasonNumber }, { it.episodeNumber }, { it.episodeId })
        )
        val idx = sorted.indexOfFirst { it.episodeId == currentEpisodeId }
        if (idx < 0 || idx + 1 >= sorted.size) return null
        return sorted[idx + 1]
    }

    /**
     * Automatically shows the floating "Salta Intro" pill during the typical opening window
     * (0:03 to 4:00) on TV series episodes unless already skipped or dismissed.
     */
    fun shouldShowSkipIntroFloating(
        contentType: MediaContentType?,
        positionMs: Long,
        durationMs: Long,
        dismissed: Boolean
    ): Boolean {
        if (contentType != MediaContentType.EPISODE || dismissed) return false
        if (positionMs !in INTRO_AUTO_SHOW_START_MS..INTRO_AUTO_SHOW_END_MS) return false
        if (durationMs > 0L && positionMs + 15_000L >= durationMs) return false
        return true
    }

    /**
     * Allows manual "Salta Intro" inside the OSD during the first 10 minutes of an episode
     * (useful for shows with long cold-opens).
     */
    fun canTriggerManualSkipIntro(
        contentType: MediaContentType?,
        positionMs: Long,
        durationMs: Long
    ): Boolean {
        if (contentType != MediaContentType.EPISODE) return false
        if (positionMs > INTRO_MANUAL_OSD_MAX_MS) return false
        if (durationMs > 0L && positionMs + 15_000L >= durationMs) return false
        return true
    }

    /**
     * Computes target seek timestamp when skipping an episode intro (+85s clamped safely).
     */
    fun computeSkipIntroTargetMs(
        positionMs: Long,
        durationMs: Long,
        skipStepMs: Long = DEFAULT_INTRO_SKIP_MS
    ): Long {
        val raw = (positionMs.coerceAtLeast(0L) + skipStepMs)
        return if (durationMs > 15_000L) {
            raw.coerceAtMost(durationMs - 10_000L).coerceAtLeast(0L)
        } else {
            raw.coerceAtLeast(0L)
        }
    }

    /**
     * Shows the floating "Prossimo Episodio" card in the end-credits window (last 90s or >=93%)
     * or immediately when playback finishes.
     */
    fun shouldShowNextEpisodeFloating(
        contentType: MediaContentType?,
        hasNextEpisode: Boolean,
        positionMs: Long,
        durationMs: Long,
        isEnded: Boolean,
        dismissed: Boolean
    ): Boolean {
        if (contentType != MediaContentType.EPISODE || !hasNextEpisode || dismissed) return false
        if (isEnded) return true
        if (durationMs <= 0L) return false
        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        if (durationMs >= NEXT_EPISODE_MIN_DURATION_MS && remainingMs <= NEXT_EPISODE_REMAINING_THRESHOLD_MS) {
            return true
        }
        val progress = positionMs.toFloat() / durationMs.toFloat()
        return progress >= 0.93f
    }

    fun formatEpisodeBadge(episode: SeriesEpisode): String {
        return "S${episode.seasonNumber}E${episode.episodeNumber}"
    }
}

/**
 * Floating Apple TV+ / Netflix inspired "Salta Intro" pill button for TV Series.
 * Designed for 1-click Fire TV / Android TV D-Pad activation and touch taps.
 */
@Composable
fun PlayerSkipIntroButton(
    visible: Boolean,
    focusRequester: FocusRequester,
    onSkipIntro: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 3 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 3 },
        modifier = modifier
    ) {
        var focused by remember { mutableStateOf(false) }
        val shape = RoundedCornerShape(50)
        val scale by animateFloatAsState(
            targetValue = if (focused) 1.055f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
            label = "skip_intro_scale"
        )
        val contentColor = if (focused) AetherPillFocusedInk else Color.White

        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .aetherLiquidGlassPill(
                    shape = shape,
                    focused = focused,
                    emphasized = true
                )
                .focusRequester(focusRequester)
                .dpadActivatable(
                    onActivate = onSkipIntro,
                    onFocusChange = { focused = it }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = if (focused) AetherOnTeal else AetherTeal),
                    role = Role.Button,
                    onClick = onSkipIntro
                )
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("player_skip_intro_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Salta Intro",
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Sleek floating "Prossimo Episodio" glassmorphic card displayed during the credits window
 * or at the end of a TV Series episode, with optional auto-play countdown.
 */
@Composable
fun PlayerNextEpisodeCard(
    visible: Boolean,
    nextEpisode: SeriesEpisode?,
    countdownSeconds: Int?,
    focusRequester: FocusRequester,
    onPlayNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && nextEpisode != null,
        enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 3 },
        modifier = modifier
    ) {
        val episode = nextEpisode ?: return@AnimatedVisibility
        val cardShape = RoundedCornerShape(16.dp)
        val dismissFocusRequester = remember { FocusRequester() }
        var playFocused by remember { mutableStateOf(false) }
        var dismissFocused by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .widthIn(min = 270.dp, max = 360.dp)
                .aetherFloatingSurface(shape = cardShape)
                // Consume background touch taps without making the container D-Pad focusable
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {})
                }
                .focusGroup()
                .padding(14.dp)
                .testTag("player_next_episode_card"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (episode.thumbnailUrl.isNotBlank()) {
                    val thumbReq = rememberBoundedImageRequest(
                        url = episode.thumbnailUrl,
                        widthPx = 180,
                        heightPx = 104
                    )
                    AsyncImage(
                        model = thumbReq,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 88.dp, height = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (countdownSeconds != null && countdownSeconds > 0) {
                            "PROSSIMO EPISODIO TRA ${countdownSeconds}s"
                        } else {
                            "PROSSIMO EPISODIO"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${SeriesOverlayLogic.formatEpisodeBadge(episode)} • ${episode.title.ifBlank { "Episodio ${episode.episodeNumber}" }}",
                        style = MaterialTheme.typography.titleSmall,
                        color = AetherTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .focusRequester(dismissFocusRequester)
                        .focusProperties {
                            down = focusRequester
                            left = focusRequester
                        }
                        .dpadActivatable(
                            onActivate = onDismiss,
                            onFocusChange = { dismissFocused = it }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = AetherTeal),
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .testTag("player_next_episode_dismiss"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .aetherLiquidGlassPill(
                                shape = CircleShape,
                                focused = dismissFocused,
                                transparentPlayer = true
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi",
                            tint = if (dismissFocused) AetherPillFocusedInk else AetherTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            val ctaShape = RoundedCornerShape(50)
            val playInk = if (playFocused) AetherPillFocusedInk else Color.White
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .aetherLiquidGlassPill(
                        shape = ctaShape,
                        focused = playFocused,
                        emphasized = true
                    )
                    .focusRequester(focusRequester)
                    .focusProperties {
                        up = dismissFocusRequester
                        right = dismissFocusRequester
                    }
                    .dpadActivatable(
                        onActivate = onPlayNext,
                        onFocusChange = { playFocused = it }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = AetherOnTeal),
                        role = Role.Button,
                        onClick = onPlayNext
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("player_next_episode_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = playInk,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Prossimo Episodio",
                    style = MaterialTheme.typography.labelLarge,
                    color = playInk,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
