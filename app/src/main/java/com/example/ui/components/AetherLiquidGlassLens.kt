package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AetherActiveTabPillBg
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shared physics & bounds controller for the Flat iOS draggable sliding indicator pill
 * used in the top capsule menu (`AetherTvTopCapsuleBar`), smartphone floating bottom capsule
 * (`AetherFloatingNavBar`), catalog segmented capsules (`CinematicCatalogTopBar`), and detail tabs.
 *
 * Preserves 1:1 continuous finger dragging across ALL buttons (`PointerEventPass.Initial`),
 * rubber-band edge resistance, and spring-driven gliding on D-Pad Left/Right focus or tap selection,
 * while rendering a clean, minimal Flat iOS segmented pill with zero chromatic glow or glass glare.
 */
@Stable
internal class LiquidGlassLensState {
    val tabBounds = mutableStateMapOf<Int, Pair<Float, Float>>()

    val lensLeft = Animatable(0f)
    val lensWidth = Animatable(0f)
    val lensPop = Animatable(0f)
    val stretchPx = Animatable(0f)

    var hasInitialized by mutableStateOf(false)
    var isPressed by mutableStateOf(false)
    var isDragging by mutableStateOf(false)
    var dragFingerContentX by mutableFloatStateOf(0f)
    var dragVelocityStretch by mutableFloatStateOf(0f)
    var hoveredDragIndex by mutableStateOf<Int?>(null)
    var tapImpulseToken by mutableIntStateOf(0)

    fun recordTabBounds(index: Int, leftPx: Float, widthPx: Float) {
        if (widthPx <= 0f) return
        val existing = tabBounds[index]
        if (existing == null || abs(existing.first - leftPx) > 0.5f || abs(existing.second - widthPx) > 0.5f) {
            tabBounds[index] = leftPx to widthPx
        }
    }

    fun findClosestTabIndex(contentX: Float, itemCount: Int): Int? {
        if (itemCount <= 0 || tabBounds.isEmpty()) return null
        var bestIdx: Int? = null
        var bestDist = Float.MAX_VALUE
        for (i in 0 until itemCount) {
            val bounds = tabBounds[i] ?: continue
            val center = bounds.first + bounds.second * 0.5f
            val dist = abs(contentX - center)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    /**
     * Returns how strongly the sliding indicator pill covers tab [index] (`0f..1f`),
     * driving crisp active text/icon highlight transitions as the pill glides across tabs.
     */
    fun coverageFor(index: Int): Float {
        if (!hasInitialized) return 0f
        val bounds = tabBounds[index] ?: return 0f
        val tabCenter = bounds.first + bounds.second * 0.5f
        val activeWidth = lensWidth.value.coerceAtLeast(1f)
        val activeCenter = lensLeft.value + activeWidth * 0.5f
        val dist = abs(tabCenter - activeCenter)
        val falloff = (activeWidth * 0.72f).coerceAtLeast(24f)
        return (1f - dist / falloff).coerceIn(0f, 1f)
    }

    fun triggerTapImpulse() {
        tapImpulseToken++
    }
}

/**
 * Intercepts touch-down and horizontal drag in [PointerEventPass.Initial] so dragging ANY button
 * inside a navigation capsule smoothly slides the active pill across all tabs without child
 * `clickable` or `horizontalScroll` modifiers stealing the gesture.
 *
 * Pure taps (movement under threshold) are left unconsumed so child `clickable` / `testTag` click
 * handlers and accessibility / Robolectric tests continue to work seamlessly.
 */
@Composable
internal fun Modifier.aetherLiquidGlassDragGesture(
    key: Any?,
    itemCount: Int,
    lensState: LiquidGlassLensState,
    padHorizontalPx: Float,
    getScrollOffsetPx: () -> Float = { 0f },
    onSelectIndex: (Int) -> Unit
): Modifier {
    val latestGetScrollOffset by rememberUpdatedState(getScrollOffsetPx)
    val latestOnSelectIndex by rememberUpdatedState(onSelectIndex)
    return this.pointerInput(itemCount, padHorizontalPx) {
        if (itemCount <= 0) return@pointerInput
        val dragThresholdPx = (viewConfiguration.touchSlop * 0.35f).coerceAtLeast(4f)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startX = down.position.x
            val startY = down.position.y
            var lastX = startX
            var hasDragged = false
            var verticalCancelled = false

            val initialContentX = startX - padHorizontalPx + latestGetScrollOffset()
            lensState.isPressed = true
            lensState.dragFingerContentX = initialContentX
            lensState.hoveredDragIndex = lensState.findClosestTabIndex(initialContentX, itemCount)
            lensState.dragVelocityStretch = 0f

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull()
                        ?: break

                    if (!change.pressed) {
                        if (hasDragged) {
                            change.consume()
                            val targetIdx = lensState.hoveredDragIndex
                                ?: lensState.findClosestTabIndex(
                                    change.position.x - padHorizontalPx + latestGetScrollOffset(),
                                    itemCount
                                )
                            if (targetIdx != null && targetIdx in 0 until itemCount) {
                                latestOnSelectIndex(targetIdx)
                            }
                        } else if (!verticalCancelled) {
                            lensState.triggerTapImpulse()
                        }
                        break
                    }

                    val totalDx = change.position.x - startX
                    val totalDy = change.position.y - startY

                    if (!hasDragged) {
                        if (abs(totalDy) > dragThresholdPx * 2.2f && abs(totalDy) > abs(totalDx) * 1.4f) {
                            verticalCancelled = true
                            lensState.isPressed = false
                            lensState.isDragging = false
                            lensState.hoveredDragIndex = null
                            break
                        }
                        if (abs(totalDx) > dragThresholdPx) {
                            hasDragged = true
                            lensState.isDragging = true
                        }
                    }

                    if (hasDragged) {
                        change.consume()
                        val frameDx = change.position.x - lastX
                        lastX = change.position.x
                        val contentX = change.position.x - padHorizontalPx + latestGetScrollOffset()
                        lensState.dragFingerContentX = contentX
                        lensState.hoveredDragIndex = lensState.findClosestTabIndex(contentX, itemCount)
                        lensState.dragVelocityStretch = (abs(frameDx) * 0.35f).coerceIn(0f, 10f)
                    }
                }
            } finally {
                lensState.isPressed = false
                lensState.isDragging = false
                lensState.dragVelocityStretch = 0f
                lensState.hoveredDragIndex = null
            }
        }
    }
}

@Composable
internal fun rememberLiquidGlassLensState(
    itemCount: Int,
    selectedIndex: Int,
    focusedIndex: Int?
): LiquidGlassLensState {
    val state = remember { LiquidGlassLensState() }

    val hoveredIdx = state.hoveredDragIndex
    val targetIndex = when {
        (state.isDragging || state.isPressed) && hoveredIdx != null -> hoveredIdx
        focusedIndex != null -> focusedIndex
        else -> selectedIndex
    }.coerceIn(0, (itemCount - 1).coerceAtLeast(0))

    val targetBounds = state.tabBounds[targetIndex]

    LaunchedEffect(
        targetIndex,
        targetBounds?.first,
        targetBounds?.second,
        state.isDragging,
        state.dragFingerContentX
    ) {
        val bounds = targetBounds ?: return@LaunchedEffect
        val firstBounds = state.tabBounds[0]
        val lastBounds = state.tabBounds[itemCount - 1]

        val desiredWidth = bounds.second
        val desiredLeft = if (state.isDragging && firstBounds != null && lastBounds != null) {
            val minLeft = firstBounds.first
            val maxLeft = (lastBounds.first + lastBounds.second - desiredWidth).coerceAtLeast(minLeft)
            val rawLeft = state.dragFingerContentX - desiredWidth * 0.5f
            when {
                rawLeft < minLeft -> minLeft - ((minLeft - rawLeft) * 0.18f).coerceAtMost(14f)
                rawLeft > maxLeft -> maxLeft + ((rawLeft - maxLeft) * 0.18f).coerceAtMost(14f)
                else -> rawLeft
            }
        } else {
            bounds.first
        }

        if (!state.hasInitialized) {
            state.lensLeft.snapTo(desiredLeft)
            state.lensWidth.snapTo(desiredWidth)
            state.hasInitialized = true
        } else {
            val springSpec = if (state.isDragging) {
                spring<Float>(dampingRatio = 0.92f, stiffness = 2000f)
            } else {
                spring<Float>(dampingRatio = 0.90f, stiffness = 1200f)
            }

            launch { state.lensLeft.animateTo(desiredLeft, springSpec) }
            launch { state.lensWidth.animateTo(desiredWidth, springSpec) }

            if (state.isDragging) {
                launch {
                    state.stretchPx.animateTo(
                        targetValue = state.dragVelocityStretch,
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 1250f)
                    )
                }
            } else {
                launch {
                    state.stretchPx.animateTo(0f, spring(dampingRatio = 0.90f, stiffness = 1050f))
                }
            }
        }
    }

    LaunchedEffect(focusedIndex != null, state.isPressed, state.isDragging, state.tapImpulseToken) {
        val stayActive = focusedIndex != null || state.isPressed || state.isDragging
        if (stayActive) {
            state.lensPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f)
            )
        } else if (state.tapImpulseToken > 0) {
            state.lensPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f)
            )
            delay(65L)
            state.lensPop.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 950f)
            )
        } else {
            state.lensPop.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 950f)
            )
        }
    }

    return state
}

internal enum class LiquidPillStyle {
    /** Pure crisp white active pill used in Top Navigation Capsule & Bottom Nav Bar (Screenshots 1, 4, 6). */
    WHITE_NAV,
    /** Vibrant electric-indigo active pill with crisp luminous rim used in Catalog Segmented Bars (Screenshot 6). */
    ELECTRIC_INDIGO
}

/**
 * Draws the sliding active pill behind active/focused tab content.
 * Supports pure crisp white pills for primary navigation bars and vibrant Electric-Indigo pills
 * for catalog segmented controls (`Tutto | Preferiti | Categorie`).
 */
internal fun DrawScope.drawLiquidGlassLensBackdrop(
    leftPx: Float,
    widthPx: Float,
    capsuleInsetY: Float,
    pop: Float,
    stretchPx: Float,
    style: LiquidPillStyle = LiquidPillStyle.ELECTRIC_INDIGO
) {
    if (!leftPx.isFinite() || !widthPx.isFinite() || widthPx <= 1f || size.height <= 1f) return

    val expandX = 1.5.dp.toPx() * pop + stretchPx * 0.25f
    val expandY = 0.5.dp.toPx() * pop
    val pillLeft = leftPx - expandX
    val pillTop = capsuleInsetY - expandY
    val pillWidth = widthPx + expandX * 2f
    val pillHeight = (size.height - capsuleInsetY * 2f) + expandY * 2f
    if (!pillLeft.isFinite() || !pillTop.isFinite() || pillWidth <= 1f || pillHeight <= 1f) return

    val corner = CornerRadius(pillHeight * 0.5f, pillHeight * 0.5f)
    when (style) {
        LiquidPillStyle.WHITE_NAV -> {
            drawRoundRect(
                color = AetherActiveTabPillBg,
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillWidth, pillHeight),
                cornerRadius = corner
            )
        }
        LiquidPillStyle.ELECTRIC_INDIGO -> {
            val fillBrush = Brush.horizontalGradient(
                colors = listOf(
                    lerpColor(Color(0xFF6356FF), AetherActiveTabPillBg, pop),
                    lerpColor(AetherIndigo, AetherActiveTabPillBg, pop)
                ),
                startX = pillLeft,
                endX = pillLeft + pillWidth
            )
            drawRoundRect(
                brush = fillBrush,
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillWidth, pillHeight),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Draws the crisp luminous hairline rim around the active pill:
 * - For [LiquidPillStyle.ELECTRIC_INDIGO]: always shows a refined light-lavender/cyan rim at rest
 *   (matching Screenshot 6's `Tutto` pill) and intensifies with the player-gradient border on focus.
 * - For [LiquidPillStyle.WHITE_NAV]: clean pure white at rest; dynamic player-gradient rim while
 *   gliding or D-Pad focused.
 */
internal fun DrawScope.drawLiquidGlassLensForeground(
    leftPx: Float,
    widthPx: Float,
    capsuleInsetY: Float,
    pop: Float,
    stretchPx: Float,
    style: LiquidPillStyle = LiquidPillStyle.ELECTRIC_INDIGO
) {
    if (!leftPx.isFinite() || !widthPx.isFinite() || widthPx <= 1f || size.height <= 1f) return
    if (style == LiquidPillStyle.WHITE_NAV && pop <= 0.04f) return

    val expandX = 1.5.dp.toPx() * pop + stretchPx * 0.25f
    val expandY = 0.5.dp.toPx() * pop
    val pillLeft = leftPx - expandX
    val pillTop = capsuleInsetY - expandY
    val pillWidth = widthPx + expandX * 2f
    val pillHeight = (size.height - capsuleInsetY * 2f) + expandY * 2f
    if (!pillLeft.isFinite() || !pillTop.isFinite() || pillWidth <= 1f || pillHeight <= 1f) return

    val corner = CornerRadius(pillHeight * 0.5f, pillHeight * 0.5f)
    val inset = 0.7.dp.toPx()

    if (style == LiquidPillStyle.ELECTRIC_INDIGO && pop <= 0.04f) {
        val restingRim = Brush.horizontalGradient(
            colors = listOf(
                Color(0xCC958CFF),
                Color(0xCC62C4FF),
                Color(0xCC958CFF)
            ),
            startX = pillLeft,
            endX = pillLeft + pillWidth
        )
        drawRoundRect(
            brush = restingRim,
            topLeft = Offset(pillLeft + inset, pillTop + inset),
            size = Size((pillWidth - inset * 2f).coerceAtLeast(1f), (pillHeight - inset * 2f).coerceAtLeast(1f)),
            cornerRadius = corner,
            style = Stroke(width = 1.25.dp.toPx())
        )
        return
    }

    val effectivePop = if (style == LiquidPillStyle.ELECTRIC_INDIGO) pop.coerceAtLeast(0.85f) else pop
    val shift = ((leftPx * 0.25f) % pillWidth.coerceAtLeast(1f))
    val dynamicRim = Brush.linearGradient(
        colors = listOf(
            AetherIndigo.copy(alpha = 0.94f * effectivePop),
            AetherIndigoLight.copy(alpha = 0.96f * effectivePop),
            AetherTeal.copy(alpha = 0.98f * effectivePop),
            AetherIndigoLight.copy(alpha = 0.94f * effectivePop),
            AetherIndigo.copy(alpha = 0.94f * effectivePop)
        ),
        start = Offset(pillLeft + shift - pillWidth * 0.35f, pillTop),
        end = Offset(pillLeft + shift + pillWidth * 1.15f, pillTop + pillHeight)
    )
    drawRoundRect(
        brush = dynamicRim,
        topLeft = Offset(pillLeft + inset, pillTop + inset),
        size = Size((pillWidth - inset * 2f).coerceAtLeast(1f), (pillHeight - inset * 2f).coerceAtLeast(1f)),
        cornerRadius = corner,
        style = Stroke(width = 1.4.dp.toPx())
    )
}

private fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}
