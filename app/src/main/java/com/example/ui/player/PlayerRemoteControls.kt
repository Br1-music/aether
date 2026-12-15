package com.example.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.ChannelEpgNowNext
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.aetherLiquidGlassPill
import kotlin.math.abs

const val REMOTE_SEEK_STEP_MS = 10_000L

/**
 * Immutable snapshot of an ongoing cumulative remote Left/Right seek gesture
 * for VOD Movies and TV Series episodes. Each press increments by +/-10s so
 * repeated presses accumulate (+10s, +20s, +30s, +40s...) and commit in one
 * smooth ExoPlayer seek once the user pauses pressing.
 */
data class RemoteSeekPreview(
    val basePositionMs: Long,
    val deltaMs: Long,
    val durationMs: Long,
    val pressCount: Int
) {
    val targetPositionMs: Long
        get() {
            val raw = (basePositionMs + deltaMs).coerceAtLeast(0L)
            return if (durationMs > 0L) raw.coerceAtMost(durationMs) else raw
        }

    val effectiveDeltaMs: Long
        get() = targetPositionMs - basePositionMs

    val isForward: Boolean
        get() = deltaMs >= 0L
}

object RemoteSeekAccumulator {

    /**
     * Accumulates a +10s (direction = +1) or -10s (direction = -1) step onto an
     * optional in-flight [current] seek preview.
     */
    fun step(
        current: RemoteSeekPreview?,
        currentPlaybackPositionMs: Long,
        durationMs: Long,
        direction: Int
    ): RemoteSeekPreview {
        val signedStep = if (direction >= 0) REMOTE_SEEK_STEP_MS else -REMOTE_SEEK_STEP_MS
        if (current == null) {
            return RemoteSeekPreview(
                basePositionMs = currentPlaybackPositionMs.coerceAtLeast(0L),
                deltaMs = signedStep,
                durationMs = durationMs.coerceAtLeast(0L),
                pressCount = 1
            )
        }
        val nextDelta = current.deltaMs + signedStep
        val minDelta = -current.basePositionMs
        val maxDelta = if (current.durationMs > 0L) {
            (current.durationMs - current.basePositionMs).coerceAtLeast(0L)
        } else {
            Long.MAX_VALUE
        }
        val clampedDelta = nextDelta.coerceIn(minDelta, maxDelta)
        return current.copy(
            deltaMs = clampedDelta,
            pressCount = current.pressCount + 1
        )
    }

    fun formatDelta(deltaMs: Long): String {
        val sign = if (deltaMs >= 0L) "+" else "-"
        val totalSec = abs(deltaMs) / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return if (mins > 0L) {
            if (secs == 0L) "${sign}${mins}m" else "${sign}${mins}m ${secs}s"
        } else {
            "${sign}${secs}s"
        }
    }

    fun formatTimestamp(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format("%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }
}

/**
 * Sleek, ultra-translucent floating Seek HUD displayed during remote Left/Right
 * cumulative +/-10s skipping on Movies & TV Series without opening the full OSD.
 */
@Composable
fun PlayerRemoteSeekHud(
    preview: RemoteSeekPreview?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = preview != null,
        enter = fadeIn(tween(120)) + slideInVertically(tween(150)) { it / 4 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(160)) { it / 4 },
        modifier = modifier
    ) {
        val active = preview ?: return@AnimatedVisibility
        val shape = RoundedCornerShape(22.dp)
        val fraction = if (active.durationMs > 0L) {
            (active.targetPositionMs.toFloat() / active.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        Column(
            modifier = Modifier
                .widthIn(min = 240.dp, max = 360.dp)
                .aetherLiquidGlassPill(shape = shape, transparentPlayer = true)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .testTag("player_remote_seek_hud"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (active.isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                    contentDescription = null,
                    tint = AetherTeal,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = RemoteSeekAccumulator.formatDelta(active.effectiveDeltaMs),
                    style = MaterialTheme.typography.titleMedium,
                    color = AetherTeal,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AetherTextSecondary
                )
                Text(
                    text = if (active.durationMs > 0L) {
                        "${RemoteSeekAccumulator.formatTimestamp(active.targetPositionMs)} / ${RemoteSeekAccumulator.formatTimestamp(active.durationMs)}"
                    } else {
                        RemoteSeekAccumulator.formatTimestamp(active.targetPositionMs)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (active.durationMs > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(AetherTeal)
                    )
                }
            }
        }
    }
}

/**
 * Kept as a no-op placeholder; Live TV channel switches are instantaneous with zero veil animation.
 */
@Composable
fun PlayerLiveChannelSwitchVeil(
    visible: Boolean,
    zapDirection: Int,
    modifier: Modifier = Modifier
) {
    // Intentionally empty: Live TV channel switching has no sweep/fade transition animation.
}

/**
 * Compact, non-invasive floating Live Channel Zap Pill shown instantaneously (no animation)
 * when zapping previous/next Live TV channels via remote Left/Right arrows or Channel +/-.
 */
@Composable
fun PlayerChannelZapHud(
    visible: Boolean,
    media: ActiveMediaDescriptor?,
    epg: ChannelEpgNowNext?,
    zapDirection: Int = 1,
    modifier: Modifier = Modifier
) {
    if (!visible || media == null) return
    val shape = RoundedCornerShape(20.dp)
    val nowTitle = epg?.now?.title.orEmpty()

    Box(
        modifier = modifier
            .widthIn(min = 240.dp, max = 420.dp)
            .aetherLiquidGlassPill(shape = shape, transparentPlayer = true)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("player_channel_zap_hud")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (media.posterUrl.isNotBlank()) {
                    val req = rememberBoundedImageRequest(
                        url = media.posterUrl,
                        widthPx = 96,
                        heightPx = 96
                    )
                    AsyncImage(
                        model = req,
                        contentDescription = media.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(32.dp)
                            .padding(2.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = AetherTeal,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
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
                        text = media.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = AetherTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val subtitle = nowTitle.ifBlank { null }
                    ?: media.subtitle.ifBlank { "Canale Live" }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
