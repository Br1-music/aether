package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AetherCyan
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherWhiteSoft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val M3IndeterminateHeadEasing = CubicBezierEasing(0.2f, 0f, 0.8f, 1f)
private val M3IndeterminateTailEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
private val M3CircularSweepEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/**
 * Clean Apple iOS horizontal progress accent brush across live cards, EPG, and VOD players.
 */
val AetherWavyProgressGradient: Brush = Brush.horizontalGradient(
    colors = listOf(AetherIndigo, AetherIndigoLight, AetherTeal)
)

/**
 * Google Material Design 3 Expressive **Determinate Linear Wavy Progress Indicator**.
 *
 * Renders an animated sinusoidal active wave with rounded caps, an optional gradient [activeBrush],
 * a clean Material 3 gap separating the active wave from the straight rounded inactive track,
 * and the signature M3 trailing stop-indicator dot.
 */
@Composable
fun AetherLinearWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    activeBrush: Brush? = null,
    trackColor: Color = Color.White.copy(alpha = 0.22f),
    bufferedProgress: (() -> Float)? = null,
    bufferedColor: Color = Color.White.copy(alpha = 0.42f),
    strokeWidth: Dp = 3.5.dp,
    amplitude: Dp = 2.4.dp,
    wavelength: Dp = 24.dp,
    gapSize: Dp = 4.dp,
    stopIndicatorSize: Dp = 3.5.dp,
    animateWave: Boolean = true
) {
    val wavePhase = if (animateWave) {
        val infiniteTransition = rememberInfiniteTransition(label = "m3_linear_wavy_det")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "m3_linear_wavy_phase"
        )
        phase
    } else {
        0f
    }

    val wavePath = remember { Path() }
    val minHeight = (strokeWidth + amplitude * 2f + 2.dp).coerceAtLeast(8.dp)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(minHeight)
    ) {
        val width = size.width
        val centerY = size.height / 2f
        if (width <= 0f) return@Canvas

        val strokePx = strokeWidth.toPx().coerceAtLeast(1.5f)
        val halfStroke = strokePx / 2f
        val clampedProgress = progress().coerceIn(0f, 1f)
        val maxAmpPx = min(amplitude.toPx(), (size.height - strokePx) / 2f).coerceAtLeast(0f)
        val wavelengthPx = wavelength.toPx().coerceAtLeast(12f)
        val gapPx = gapSize.toPx()

        val startX = halfStroke
        val endX = (width - halfStroke).coerceAtLeast(startX)
        val usableWidth = (endX - startX).coerceAtLeast(0f)
        val activeEndX = startX + usableWidth * clampedProgress

        // Smoothly taper amplitude near 0% and 100% just like official M3 Expressive
        val edgeDamping = when {
            clampedProgress < 0.04f -> clampedProgress / 0.04f
            clampedProgress > 0.96f -> (1f - clampedProgress) / 0.04f
            else -> 1f
        }.coerceIn(0f, 1f)
        val effectiveAmpPx = maxAmpPx * edgeDamping

        // 1. Inactive straight track after active wave + M3 gap
        val trackStartX = if (clampedProgress > 0.005f) {
            (activeEndX + gapPx + strokePx).coerceAtMost(endX)
        } else {
            startX
        }
        if (trackStartX < endX) {
            drawLine(
                color = trackColor,
                start = Offset(trackStartX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Optional buffered segment between active wave and end of track
        val bufFrac = bufferedProgress?.invoke()?.coerceIn(0f, 1f) ?: 0f
        if (bufFrac > clampedProgress + 0.01f && trackStartX < endX) {
            val bufEndX = (startX + usableWidth * bufFrac).coerceIn(trackStartX, endX)
            if (bufEndX > trackStartX) {
                drawLine(
                    color = bufferedColor,
                    start = Offset(trackStartX, centerY),
                    end = Offset(bufEndX, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }

        // 2. Signature Material 3 Expressive stop indicator dot at end of track
        val stopRadius = (stopIndicatorSize.toPx() / 2f).coerceAtMost(strokePx * 0.65f)
        if (stopRadius > 0.5f && clampedProgress < 0.985f && endX - activeEndX > strokePx * 1.8f) {
            if (activeBrush != null) {
                drawCircle(
                    brush = activeBrush,
                    radius = stopRadius,
                    center = Offset(endX, centerY)
                )
            } else {
                drawCircle(
                    color = color,
                    radius = stopRadius,
                    center = Offset(endX, centerY)
                )
            }
        }

        // 3. Active flowing sinusoidal wave segment
        if (clampedProgress > 0.002f && activeEndX > startX) {
            wavePath.reset()
            val segmentLength = activeEndX - startX
            val stepPx = 2.5f
            val angularFreq = (2.0 * PI / wavelengthPx)

            var x = startX
            var first = true
            while (x <= activeEndX) {
                // Local taper on the last few px so wave meets rounded cap smoothly
                val distFromStart = x - startX
                val distFromEnd = activeEndX - x
                val endFade = min(1f, min(distFromStart, distFromEnd) / (wavelengthPx * 0.25f)).coerceIn(0f, 1f)
                val y = centerY + (effectiveAmpPx * endFade * sin(x * angularFreq - wavePhase)).toFloat()
                if (first) {
                    wavePath.moveTo(x, y)
                    first = false
                } else {
                    wavePath.lineTo(x, y)
                }
                if (x == activeEndX) break
                x = (x + stepPx).coerceAtMost(activeEndX)
            }

            if (segmentLength < 3f) {
                drawLine(
                    color = color,
                    start = Offset(startX, centerY),
                    end = Offset(activeEndX, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            } else {
                val stroke = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                if (activeBrush != null) {
                    drawPath(path = wavePath, brush = activeBrush, style = stroke)
                } else {
                    drawPath(path = wavePath, color = color, style = stroke)
                }
            }
        }
    }
}

/**
 * Google Material Design 3 Expressive **Indeterminate Linear Wavy Progress Indicator**.
 *
 * Sweeps two staggered expressive sinusoidal wave pulses continuously across the full track.
 */
@Composable
fun AetherLinearWavyProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    activeBrush: Brush? = null,
    trackColor: Color = Color.White.copy(alpha = 0.20f),
    strokeWidth: Dp = 4.dp,
    amplitude: Dp = 3.dp,
    wavelength: Dp = 28.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "m3_linear_wavy_indet")
    val cycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m3_linear_indet_cycle"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "m3_linear_indet_wave"
    )

    val wavePath = remember { Path() }
    val minHeight = (strokeWidth + amplitude * 2f + 2.dp).coerceAtLeast(10.dp)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(minHeight)
    ) {
        val width = size.width
        val centerY = size.height / 2f
        if (width <= 0f) return@Canvas

        val strokePx = strokeWidth.toPx().coerceAtLeast(2f)
        val halfStroke = strokePx / 2f
        val startX = halfStroke
        val endX = (width - halfStroke).coerceAtLeast(startX)
        val usableWidth = (endX - startX).coerceAtLeast(0f)
        val ampPx = min(amplitude.toPx(), (size.height - strokePx) / 2f).coerceAtLeast(0f)
        val wavelengthPx = wavelength.toPx().coerceAtLeast(14f)
        val angularFreq = 2.0 * PI / wavelengthPx

        // Background track
        drawLine(
            color = trackColor,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )

        // Two overlapping M3 indeterminate segments
        val firstHead = M3IndeterminateHeadEasing.transform((cycle / 0.65f).coerceIn(0f, 1f))
        val firstTail = M3IndeterminateTailEasing.transform(((cycle - 0.18f) / 0.62f).coerceIn(0f, 1f))

        val secondHead = M3IndeterminateHeadEasing.transform(((cycle - 0.50f) / 0.50f).coerceIn(0f, 1f))
        val secondTail = M3IndeterminateTailEasing.transform(((cycle - 0.68f) / 0.32f).coerceIn(0f, 1f))

        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun drawWavySegment(segStartFrac: Float, segEndFrac: Float) {
            if (segEndFrac - segStartFrac <= 0.01f) return
            val sX = startX + usableWidth * segStartFrac
            val eX = startX + usableWidth * segEndFrac
            wavePath.reset()
            var x = sX
            var first = true
            while (x <= eX) {
                val endFade = min(1f, min(x - sX, eX - x) / (wavelengthPx * 0.25f)).coerceIn(0f, 1f)
                val y = centerY + (ampPx * endFade * sin(x * angularFreq - wavePhase)).toFloat()
                if (first) {
                    wavePath.moveTo(x, y)
                    first = false
                } else {
                    wavePath.lineTo(x, y)
                }
                if (x == eX) break
                x = (x + 2.5f).coerceAtMost(eX)
            }
            if (activeBrush != null) {
                drawPath(path = wavePath, brush = activeBrush, style = stroke)
            } else {
                drawPath(path = wavePath, color = color, style = stroke)
            }
        }

        drawWavySegment(firstTail, firstHead)
        drawWavySegment(secondTail, secondHead)
    }
}

/**
 * Authentic **iOS / tvOS Activity Indicator (`UIActivityIndicatorView`)** styled in Aether's
 * signature electric-violet / cyan palette.
 *
 * Renders 12 radially arranged rounded capsule spokes stepping cleanly clockwise (12 ticks per
 * revolution, 960ms cycle) with organic exponential opacity decay from the leading spoke down to
 * the trailing tail. Used uniformly across Live TV Player, Film/Series Player, playlist sync,
 * settings, dialogs, and catalog loading states.
 */
@Composable
fun AetherIosActivityIndicator(
    modifier: Modifier = Modifier,
    color: Color = AetherIndigoLight,
    accentColor: Color = AetherTeal,
    spokeCount: Int = 12
) {
    val count = spokeCount.coerceIn(8, 16)
    val infiniteTransition = rememberInfiniteTransition(label = "aether_ios_activity_spinner")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = count.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 960, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aether_ios_activity_tick"
    )

    Canvas(modifier = modifier.size(36.dp)) {
        val diameter = min(size.width, size.height)
        if (diameter <= 0f) return@Canvas

        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerRadius = diameter * 0.46f
        val innerRadius = diameter * 0.24f
        val strokePx = (diameter * 0.088f).coerceAtLeast(1.8f)

        val activeIndex = progress.toInt() % count
        val angleStepRad = (2.0 * PI) / count.toDouble()

        for (i in 0 until count) {
            val stepsBehind = (activeIndex - i + count) % count
            val normalizedPos = stepsBehind.toFloat() / count.toFloat()

            val alpha = when (stepsBehind) {
                0 -> 1.0f
                1 -> 0.86f
                2 -> 0.72f
                3 -> 0.58f
                else -> (0.44f * (1f - normalizedPos) + 0.16f).coerceIn(0.16f, 0.50f)
            }

            val spokeColor = when {
                stepsBehind == 0 -> androidx.compose.ui.graphics.lerp(color, Color.White, 0.42f)
                stepsBehind <= 2 -> androidx.compose.ui.graphics.lerp(color, accentColor, 0.35f)
                else -> color
            }

            val angleRad = -PI / 2.0 + i * angleStepRad
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()

            val start = Offset(cx + innerRadius * cosA, cy + innerRadius * sinA)
            val end = Offset(cx + outerRadius * cosA, cy + outerRadius * sinA)

            drawLine(
                color = spokeColor.copy(alpha = alpha),
                start = start,
                end = end,
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Unified circular loading indicator across the entire app. Delegates directly to
 * [AetherIosActivityIndicator] so every spinner shares the crisp iOS 12-spoke look in Aether's palette.
 */
@Composable
fun AetherCircularWavyProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = AetherTeal,
    trackColor: Color = color.copy(alpha = 0.16f),
    strokeWidth: Dp = 3.6.dp,
    amplitude: Dp = 1.8.dp,
    waveCount: Int = 8,
    showTrack: Boolean = false
) {
    val accent = if (color == AetherTeal) Color(0xFF7CEEFF) else AetherTeal
    AetherIosActivityIndicator(
        modifier = modifier,
        color = color,
        accentColor = accent,
        spokeCount = 12
    )
}

