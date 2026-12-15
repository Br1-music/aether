package com.example.ui.intro

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ViewerAvatarPreset
import com.example.ui.theme.AetherIntroBgDark
import com.example.ui.theme.AetherIntroCyanBright
import com.example.ui.theme.AetherIntroCyanDeep
import com.example.ui.theme.AetherIntroIndigoBase
import com.example.ui.theme.AetherIntroIndigoDeep
import com.example.ui.theme.AetherIntroIndigoLight
import com.example.ui.theme.AetherIntroNebulaCore
import com.example.ui.theme.AetherIntroNebulaMid
import com.example.ui.theme.AetherIntroRingIce
import kotlin.math.PI
import kotlin.math.sin

/**
 * Instant-start 60fps GPU-vector Aether intro choreography (2300ms total):
 * - Uses the EXACT 1:1 uniform-scaled vector coordinates from aether-icona-app.svg
 *   (aspect ratio 346:300 = 1.153:1, centered around SVG pivot 223,200) so the emblem
 *   NEVER stretches vertically or horizontally on 16:9 Fire TV Stick, tablets, or tall phones.
 * - Dynamically tints the entire Aether emblem ('A' pillars, Play triangle, shockwave ring,
 *   luminous halo, and atmospheric nebula) using the active viewer profile's color palette.
 * - Tap or press OK/Enter/Back at any moment to skip straight into Profiles/Home.
 */
const val AETHER_INTRO_DURATION_MS: Int = 1650

private const val SVG_PIVOT_X = 223f
private const val SVG_PIVOT_Y = 200f
private const val SVG_LOGO_HEIGHT = 300f // y: 50..350
private const val SVG_STROKE_WIDTH = 8f

internal data class IntroLogoPalette(
    val nebulaCore: Color,
    val nebulaMid: Color,
    val pillarLight: Color,
    val pillarBase: Color,
    val pillarDeep: Color,
    val playBright: Color,
    val playDeep: Color,
    val ringColor: Color
)

/**
 * Maps any [ViewerAvatarPreset] into a luminous, high-contrast intro logo palette.
 * Keeps the default [ViewerAvatarPreset.INDIGO_AETHER] 1:1 identical to Aether's signature brand colors.
 */
internal fun resolveIntroLogoPalette(preset: ViewerAvatarPreset): IntroLogoPalette {
    if (preset == ViewerAvatarPreset.INDIGO_AETHER) {
        return IntroLogoPalette(
            nebulaCore = AetherIntroNebulaCore,
            nebulaMid = AetherIntroNebulaMid,
            pillarLight = AetherIntroIndigoLight,
            pillarBase = AetherIntroIndigoBase,
            pillarDeep = AetherIntroIndigoDeep,
            playBright = AetherIntroCyanBright,
            playDeep = AetherIntroCyanDeep,
            ringColor = AetherIntroRingIce
        )
    }

    val start = preset.startColor
    val end = preset.endColor
    val accent = preset.accentColor

    val pillarLight: Color
    val pillarBase: Color
    val pillarDeep: Color
    val playBright: Color
    val playDeep: Color

    when (preset) {
        ViewerAvatarPreset.NEON_CYAN -> {
            // Deep ocean-blue 'A' pillars + electric cyan-ice Play triangle
            pillarLight = lerp(end, start, 0.35f)
            pillarBase = Color(0xFF2563EB)
            pillarDeep = end
            playBright = lerp(start, accent, 0.45f)
            playDeep = start
        }
        ViewerAvatarPreset.SUNSET_CORAL -> {
            // Vibrant coral-orange to magenta 'A' + glowing sunset-gold/rose Play triangle
            pillarLight = lerp(start, Color.White, 0.22f)
            pillarBase = start
            pillarDeep = end
            playBright = lerp(end, accent, 0.48f)
            playDeep = end
        }
        ViewerAvatarPreset.EMERALD_MINT -> {
            // Rich emerald-teal 'A' + bright luminous mint Play triangle
            pillarLight = lerp(start, Color.White, 0.22f)
            pillarBase = start
            pillarDeep = end
            playBright = lerp(start, accent, 0.65f)
            playDeep = lerp(start, Color.White, 0.25f)
        }
        ViewerAvatarPreset.ROYAL_GOLD -> {
            // Molten cinema-gold 'A' + radiant champagne-gold Play triangle
            pillarLight = lerp(start, Color.White, 0.24f)
            pillarBase = start
            pillarDeep = end
            playBright = lerp(start, accent, 0.68f)
            playDeep = lerp(start, Color.White, 0.22f)
        }
        ViewerAvatarPreset.AURORA_VIOLET -> {
            // Radiant aurora purple-indigo 'A' + luminous electric-lilac Play triangle
            pillarLight = lerp(start, Color.White, 0.24f)
            pillarBase = start
            pillarDeep = end
            playBright = lerp(start, accent, 0.60f)
            playDeep = lerp(start, Color.White, 0.24f)
        }
        ViewerAvatarPreset.RUBY_FIRE -> {
            // Crimson ruby 'A' + glowing bright coral-rose Play triangle
            pillarLight = lerp(start, Color.White, 0.22f)
            pillarBase = start
            pillarDeep = end
            playBright = lerp(start, accent, 0.60f)
            playDeep = lerp(start, Color.White, 0.20f)
        }
        ViewerAvatarPreset.KIDS_SUNNY -> {
            // Sky-blue 'A' + vibrant mint-emerald Play triangle
            pillarLight = lerp(start, Color.White, 0.25f)
            pillarBase = start
            pillarDeep = Color(0xFF0284C7)
            playBright = lerp(end, accent, 0.45f)
            playDeep = end
        }
        ViewerAvatarPreset.ROSE_VELVET -> {
            // Velvet magenta-rose 'A' + electric violet-pink Play triangle
            pillarLight = lerp(start, Color.White, 0.24f)
            pillarBase = start
            pillarDeep = end
            playBright = lerp(start, accent, 0.62f)
            playDeep = lerp(end, Color.White, 0.28f)
        }
        ViewerAvatarPreset.SLATE_TITAN -> {
            // Brushed metallic titanium-silver 'A' + ice-platinum Play triangle
            pillarLight = Color(0xFF94A3B8)
            pillarBase = Color(0xFF64748B)
            pillarDeep = Color(0xFF334155)
            playBright = Color(0xFFF1F5F9)
            playDeep = accent
        }
        ViewerAvatarPreset.INDIGO_AETHER -> {
            pillarLight = AetherIntroIndigoLight
            pillarBase = AetherIntroIndigoBase
            pillarDeep = AetherIntroIndigoDeep
            playBright = AetherIntroCyanBright
            playDeep = AetherIntroCyanDeep
        }
    }

    return IntroLogoPalette(
        nebulaCore = lerp(AetherIntroBgDark, pillarBase, 0.36f),
        nebulaMid = lerp(AetherIntroBgDark, pillarDeep, 0.18f),
        pillarLight = pillarLight,
        pillarBase = pillarBase,
        pillarDeep = pillarDeep,
        playBright = playBright,
        playDeep = playDeep,
        ringColor = lerp(playBright, Color.White, 0.32f)
    )
}

@Composable
fun IntroScreen(
    avatarPreset: ViewerAvatarPreset = ViewerAvatarPreset.INDIGO_AETHER,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val focusRequester = remember { FocusRequester() }
    var hasCompleted by remember { mutableStateOf(false) }

    val targetPalette = remember(avatarPreset) { resolveIntroLogoPalette(avatarPreset) }
    val colorSpec = remember { tween<Color>(durationMillis = 220) }
    val nebulaCore by animateColorAsState(targetPalette.nebulaCore, colorSpec, label = "intro_nebula_core")
    val nebulaMid by animateColorAsState(targetPalette.nebulaMid, colorSpec, label = "intro_nebula_mid")
    val pillarLight by animateColorAsState(targetPalette.pillarLight, colorSpec, label = "intro_pillar_light")
    val pillarBase by animateColorAsState(targetPalette.pillarBase, colorSpec, label = "intro_pillar_base")
    val pillarDeep by animateColorAsState(targetPalette.pillarDeep, colorSpec, label = "intro_pillar_deep")
    val playBright by animateColorAsState(targetPalette.playBright, colorSpec, label = "intro_play_bright")
    val playDeep by animateColorAsState(targetPalette.playDeep, colorSpec, label = "intro_play_deep")
    val ringColor by animateColorAsState(targetPalette.ringColor, colorSpec, label = "intro_ring_color")

    val finishOnce: () -> Unit = {
        if (!hasCompleted) {
            hasCompleted = true
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = AETHER_INTRO_DURATION_MS, easing = LinearEasing)
        )
        finishOnce()
    }

    val t = progress.value // 0f..1f — animates immediately on frame 0

    // Overall smooth fade-out in final 14%
    val masterAlpha = if (t < 0.86f) 1f else 1f - smoothStep((t - 0.86f) / 0.14f)

    // Phase 1 (0.00..0.28): Left pillar locks into position; right pillar sweeps cleanly into the split 'A'
    val leftPhase = easeOutCubic((t / 0.24f).coerceIn(0f, 1f))
    val rightPhase = easeOutCubic(((t - 0.04f) / 0.28f).coerceIn(0f, 1f))
    val leftAlpha = (0.85f + 0.15f * leftPhase) * masterAlpha
    val rightAlpha = (0.20f + 0.80f * rightPhase) * masterAlpha

    // Phase 2 (0.20..0.42): Profile-tinted Play triangle pops smoothly with gentle overshoot + thin shockwave ring
    val triRaw = ((t - 0.20f) / 0.20f).coerceIn(0f, 1f)
    val triAlpha = smoothStep(triRaw) * masterAlpha
    val triScale = if (triRaw <= 0f) 0.35f else easeOutBack(triRaw).coerceIn(0.35f, 1.12f)

    // Thin crisp shockwave ring expanding outward
    val ringRaw = ((t - 0.22f) / 0.32f).coerceIn(0f, 1f)
    val ringAlpha = if (t in 0.22f..0.54f) sin(ringRaw * PI.toFloat()) * 0.62f * masterAlpha else 0f

    // Phase 3 (0.36..0.86): Subtle breathing luminance on the glow
    val breath = if (t > 0.36f) {
        0.5f + 0.5f * sin(((t - 0.36f) / 0.50f) * PI.toFloat() * 1.4f)
    } else {
        smoothStep((t / 0.36f).coerceIn(0f, 1f)) * 0.5f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherIntroBgDark)
            .testTag("aether_intro_screen")
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.Back, Key.Escape -> {
                            finishOnce()
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = finishOnce
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 1f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f
            val minDim = size.minDimension

            // Single uniform isotropic scale (sx == sy) computed strictly from minDimension
            // so the exact 346:300 SVG emblem preserves 1:1 proportions on any aspect ratio.
            val targetLogoHeightPx = (minDim * 0.40f).coerceAtMost(size.width * 0.52f / 1.153f)
            val s = targetLogoHeightPx / SVG_LOGO_HEIGHT
            val cornerStrokePx = SVG_STROKE_WIDTH * s

            fun svgToCanvas(x: Float, y: Float, dx: Float = 0f, dy: Float = 0f): Offset = Offset(
                x = cx + (x - SVG_PIVOT_X + dx) * s,
                y = cy + (y - SVG_PIVOT_Y + dy) * s
            )

            // 1. Circular atmospheric nebula radial background tinted to the active profile
            val bgRadius = (minDim * 0.72f).coerceAtLeast(1f)
            val nebulaBoost = 0.72f + 0.28f * smoothStep((t / 0.35f).coerceIn(0f, 1f))
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to nebulaCore.copy(alpha = (0.72f + 0.14f * breath) * nebulaBoost * masterAlpha),
                        0.42f to nebulaMid.copy(alpha = 0.85f * nebulaBoost * masterAlpha),
                        0.82f to AetherIntroBgDark.copy(alpha = 0.96f),
                        1.0f to AetherIntroBgDark
                    ),
                    center = Offset(cx, cy),
                    radius = bgRadius
                ),
                center = Offset(cx, cy),
                radius = bgRadius
            )

            // 2. Soft circular luminous halo behind the emblem
            val logoHaloRadius = (targetLogoHeightPx * (1.05f + 0.08f * breath)).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        pillarBase.copy(alpha = (0.30f + 0.10f * breath) * rightPhase * masterAlpha),
                        pillarDeep.copy(alpha = 0.12f * rightPhase * masterAlpha),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = logoHaloRadius
                ),
                center = Offset(cx, cy),
                radius = logoHaloRadius
            )

            // 3. Razor-thin expanding circular pulse ring (strictly circular via minDim)
            if (ringAlpha > 0.01f) {
                val ringRadius = minDim * (0.15f + 0.56f * easeOutCubic(ringRaw))
                drawCircle(
                    color = ringColor.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.25.dp.toPx())
                )
            }

            // 4. Left full-height diagonal pillar — exact SVG polygon (180,50 240,50 110,350 50,350)
            val leftDx = -(1f - leftPhase) * 26f
            val leftDy = -(1f - leftPhase) * 16f
            val leftPts = listOf(
                svgToCanvas(180f, 50f, leftDx, leftDy),
                svgToCanvas(240f, 50f, leftDx, leftDy),
                svgToCanvas(110f, 350f, leftDx, leftDy),
                svgToCanvas(50f, 350f, leftDx, leftDy)
            )
            val leftPath = buildPolygonPath(leftPts)
            val leftBrush = Brush.linearGradient(
                colors = listOf(
                    pillarLight.copy(alpha = leftAlpha),
                    pillarBase.copy(alpha = leftAlpha),
                    pillarDeep.copy(alpha = leftAlpha)
                ),
                start = leftPts[0],
                end = leftPts[3]
            )
            drawPath(
                path = leftPath,
                color = pillarLight.copy(alpha = 0.18f * leftAlpha),
                style = Stroke(width = cornerStrokePx * 2.4f, join = StrokeJoin.Round)
            )
            drawPath(path = leftPath, brush = leftBrush)
            drawPath(
                path = leftPath,
                brush = leftBrush,
                style = Stroke(width = cornerStrokePx, join = StrokeJoin.Round)
            )

            // 5. Right shorter diagonal pillar — exact SVG polygon (245,140 305,140 396,350 336,350)
            val rightDx = (1f - rightPhase) * 52f
            val rightDy = (1f - rightPhase) * 72f
            val rightPts = listOf(
                svgToCanvas(245f, 140f, rightDx, rightDy),
                svgToCanvas(305f, 140f, rightDx, rightDy),
                svgToCanvas(396f, 350f, rightDx, rightDy),
                svgToCanvas(336f, 350f, rightDx, rightDy)
            )
            val rightPath = buildPolygonPath(rightPts)
            val rightBrush = Brush.linearGradient(
                colors = listOf(
                    pillarBase.copy(alpha = rightAlpha),
                    pillarLight.copy(alpha = rightAlpha * 0.96f),
                    pillarBase.copy(alpha = rightAlpha)
                ),
                start = rightPts[0],
                end = rightPts[2]
            )
            drawPath(
                path = rightPath,
                color = pillarLight.copy(alpha = 0.16f * rightAlpha),
                style = Stroke(width = cornerStrokePx * 2.4f, join = StrokeJoin.Round)
            )
            drawPath(path = rightPath, brush = rightBrush)
            drawPath(
                path = rightPath,
                brush = rightBrush,
                style = Stroke(width = cornerStrokePx, join = StrokeJoin.Round)
            )

            // 6. Luminous Play triangle — exact SVG polygon (190,205 190,295 262,250)
            if (triAlpha > 0.01f) {
                val triCenter = svgToCanvas(214f, 250f)
                val accentAuraRadius = (targetLogoHeightPx * (0.44f + 0.05f * breath)).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            playBright.copy(alpha = (0.34f + 0.10f * breath) * triAlpha),
                            playDeep.copy(alpha = 0.12f * triAlpha),
                            Color.Transparent
                        ),
                        center = triCenter,
                        radius = accentAuraRadius
                    ),
                    center = triCenter,
                    radius = accentAuraRadius
                )

                withTransform({
                    scale(scaleX = triScale, scaleY = triScale, pivot = triCenter)
                }) {
                    val triPts = listOf(
                        svgToCanvas(190f, 205f),
                        svgToCanvas(190f, 295f),
                        svgToCanvas(262f, 250f)
                    )
                    val triPath = buildPolygonPath(triPts)
                    val triBrush = Brush.linearGradient(
                        colors = listOf(
                            playBright.copy(alpha = triAlpha),
                            playDeep.copy(alpha = triAlpha)
                        ),
                        start = triPts[0],
                        end = triPts[2]
                    )
                    drawPath(
                        path = triPath,
                        color = playBright.copy(alpha = 0.24f * triAlpha),
                        style = Stroke(width = cornerStrokePx * 2.2f, join = StrokeJoin.Round)
                    )
                    drawPath(path = triPath, brush = triBrush)
                    drawPath(
                        path = triPath,
                        brush = triBrush,
                        style = Stroke(width = cornerStrokePx, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

private fun DrawScope.buildPolygonPath(vertices: List<Offset>): Path {
    val path = Path()
    if (vertices.isEmpty()) return path
    path.moveTo(vertices[0].x, vertices[0].y)
    for (i in 1 until vertices.size) {
        path.lineTo(vertices[i].x, vertices[i].y)
    }
    path.close()
    return path
}

private fun smoothStep(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

private fun easeOutCubic(x: Float): Float {
    val c = 1f - x.coerceIn(0f, 1f)
    return 1f - c * c * c
}

private fun easeOutBack(x: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val xm1 = x.coerceIn(0f, 1f) - 1f
    return 1f + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1
}
