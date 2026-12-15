package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max

// Translucent midnight-indigo brushes matching Aether's visual language
val AetherIosSpecularBorderBrush: Brush = SolidColor(Color(0x3D9B92FF))

val AetherIosGlassSurfaceBrush: Brush = SolidColor(AetherSurface)

val AetherIosFocusedSurfaceBrush: Brush = SolidColor(AetherSurfaceElevated)

val AetherIosSelectedSurfaceBrush: Brush = SolidColor(AetherButtonSelected)

val AetherIosPrimaryGlassBrush: Brush = SolidColor(AetherIndigo)

val AetherIosFloatingCapsuleBrush: Brush = SolidColor(AetherCapsuleDockBg)

val AetherIosLiquidPopoverBrush: Brush = SolidColor(AetherGlassPanelStrong)

val AetherIosPlayerGlassBrush: Brush = SolidColor(AetherPlayerGlassRest)

// Matches AetherWavyProgressGradient (player progress bar): AetherIndigo -> AetherIndigoLight -> AetherTeal
private val AetherDynamicFocusColors = listOf(
    AetherIndigo,
    AetherIndigoLight,
    AetherTeal,
    AetherIndigoLight,
    AetherIndigo
)

private data class DynamicFocusBorderElement(
    val focused: Boolean,
    val shape: Shape,
    val borderWidth: Dp,
    val restingBorderColor: Color,
    val restingBorderWidth: Dp
) : ModifierNodeElement<DynamicFocusBorderNode>() {

    override fun create(): DynamicFocusBorderNode = DynamicFocusBorderNode(
        focused = focused,
        shape = shape,
        borderWidth = borderWidth,
        restingBorderColor = restingBorderColor,
        restingBorderWidth = restingBorderWidth
    )

    override fun update(node: DynamicFocusBorderNode) {
        node.updateState(
            focused = focused,
            shape = shape,
            borderWidth = borderWidth,
            restingBorderColor = restingBorderColor,
            restingBorderWidth = restingBorderWidth
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "aetherDynamicFocusBorder"
        properties["focused"] = focused
        properties["borderWidth"] = borderWidth
    }
}

private val AetherStaticFocusGradientColors = listOf(
    AetherIndigo,
    AetherIndigoLight,
    AetherTeal,
    Color.White.copy(alpha = 0.94f),
    AetherTeal,
    AetherIndigoLight
)

private class DynamicFocusBorderNode(
    var focused: Boolean,
    var shape: Shape,
    var borderWidth: Dp,
    var restingBorderColor: Color,
    var restingBorderWidth: Dp
) : Modifier.Node(), DrawModifierNode {

    private var cachedSize: Size = Size.Unspecified
    private var cachedShape: Shape? = null
    private var cachedLayoutDirection: LayoutDirection? = null
    private var cachedOutline: Outline? = null
    private var cachedFocusBrush: Brush? = null

    fun updateState(
        focused: Boolean,
        shape: Shape,
        borderWidth: Dp,
        restingBorderColor: Color,
        restingBorderWidth: Dp
    ) {
        val changed = this.focused != focused ||
            this.shape != shape ||
            this.borderWidth != borderWidth ||
            this.restingBorderColor != restingBorderColor ||
            this.restingBorderWidth != restingBorderWidth
        if (!changed) return

        if (this.shape != shape) {
            cachedOutline = null
        }
        this.focused = focused
        this.shape = shape
        this.borderWidth = borderWidth
        this.restingBorderColor = restingBorderColor
        this.restingBorderWidth = restingBorderWidth
        if (isAttached) {
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (size.width <= 1f || size.height <= 1f) return

        if (!focused && (restingBorderColor == Color.Transparent || restingBorderWidth <= 0.dp)) {
            return
        }

        if (cachedOutline == null ||
            cachedSize != size ||
            cachedShape != shape ||
            cachedLayoutDirection != layoutDirection
        ) {
            cachedSize = size
            cachedShape = shape
            cachedLayoutDirection = layoutDirection
            cachedOutline = shape.createOutline(size, layoutDirection, this)
            cachedFocusBrush = Brush.linearGradient(
                colors = AetherStaticFocusGradientColors,
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        }
        val outline = cachedOutline ?: return

        if (!focused) {
            val strokePx = restingBorderWidth.toPx().coerceAtLeast(0.6.dp.toPx())
            drawOutline(
                outline = outline,
                color = restingBorderColor,
                style = Stroke(width = strokePx)
            )
            return
        }

        val gradientBrush = cachedFocusBrush ?: return
        val strokePx = borderWidth.toPx().coerceAtLeast(1.8.dp.toPx())

        // Zero-allocation static luminous gradient focus border (0 background coroutines, 0 idle GPU wakeups)
        drawOutline(
            outline = outline,
            brush = gradientBrush,
            alpha = 0.98f,
            style = Stroke(width = strokePx)
        )
    }
}

/**
 * Lightweight cached selection outline in Aether's Midnight-Indigo / Electric-Indigo / Electric-Cyan
 * palette (matching the player progress bar gradient).
 *
 * Uses a permanent [ModifierNodeElement] with cached Outline + Brush so toggling [focused] NEVER
 * mutates Compose's modifier node chain and NEVER runs background 60fps animation loops.
 */
fun Modifier.aetherDynamicFocusBorder(
    focused: Boolean,
    shape: Shape,
    borderWidth: Dp = 2.2.dp,
    restingBorderColor: Color = Color.Transparent,
    restingBorderWidth: Dp = 0.75.dp
): Modifier = this.then(
    DynamicFocusBorderElement(
        focused = focused,
        shape = shape,
        borderWidth = borderWidth,
        restingBorderColor = restingBorderColor,
        restingBorderWidth = restingBorderWidth
    )
)

/**
 * Retained for compatibility; icons use explicit active/inactive tint states.
 */
fun Modifier.aetherIconGradientTint(enabled: Boolean = true): Modifier = this

/**
 * Flat iOS grouped card & container surface in the original Aether Indigo palette:
 * - Clean matte indigo fill (`#1B1746`), elevating cleanly to `#292466` on TV focus
 * - Razor-thin hairline border (`0.75.dp`) at rest, dynamic orbiting player-gradient outline on focus
 */
fun Modifier.aetherGlass(
    shape: Shape = RoundedCornerShape(16.dp),
    focused: Boolean = false,
    alpha: Float = 1f,
    borderWidth: Dp = if (focused) 2.0.dp else 0.75.dp,
    accentBorder: Boolean = false
): Modifier = this.aetherFlatIosSurface(
    shape = shape,
    focused = focused,
    selected = accentBorder,
    emphasized = false,
    transparentPlayer = false,
    alpha = alpha,
    borderWidth = borderWidth
)

/**
 * Unified Flat iOS pill modifier for buttons, filter chips, circular icon buttons,
 * category tabs, action badges, and player controls in the Aether palette.
 */
fun Modifier.aetherLiquidGlassPill(
    shape: Shape = RoundedCornerShape(50),
    selected: Boolean = false,
    focused: Boolean = false,
    emphasized: Boolean = false,
    transparentPlayer: Boolean = false,
    alpha: Float = 1f,
    borderWidth: Dp = if (focused) 2.0.dp else 0.75.dp
): Modifier = this.aetherFlatIosSurface(
    shape = shape,
    focused = focused,
    selected = selected,
    emphasized = emphasized,
    transparentPlayer = transparentPlayer,
    isPill = true,
    alpha = alpha,
    borderWidth = borderWidth
)

/**
 * Clean flat iOS sheet / floating popover / capsule surface with subtle hairline edge.
 */
fun Modifier.aetherFloatingSurface(
    shape: Shape = RoundedCornerShape(18.dp),
    elevation: Dp = 0.dp
): Modifier = this.aetherFlatIosSurface(
    shape = shape,
    focused = false,
    selected = false,
    emphasized = false,
    transparentPlayer = false,
    isPopover = true,
    alpha = 0.98f,
    borderWidth = 0.75.dp
)

private fun Modifier.aetherFlatIosSurface(
    shape: Shape,
    focused: Boolean,
    selected: Boolean,
    emphasized: Boolean,
    transparentPlayer: Boolean,
    isPopover: Boolean = false,
    isPill: Boolean = false,
    alpha: Float = 1f,
    borderWidth: Dp = 0.75.dp
): Modifier {
    val restingBorderColor = when {
        focused -> Color.Transparent // Drawn dynamically by DynamicFocusBorderElement
        emphasized -> Color(0x558A9CFF)
        selected -> Color(0x588A80FF)
        transparentPlayer -> AetherPlayerGlassBorder
        isPopover -> Color(0x3D9B92FF)
        else -> AetherGlassBorderSubtle
    }

    return this
        .clip(shape)
        .drawWithCache {
            val validSize = size.width > 1f && size.height > 1f
            val outline = if (validSize) shape.createOutline(size, layoutDirection, this) else null

            val fillColor = when {
                focused && (isPill || transparentPlayer) -> AetherPillFocusedBg
                emphasized && focused -> Color(0xFF6B5EFF)
                emphasized -> AetherIndigo
                focused -> AetherSurfaceElevated
                selected && transparentPlayer -> AetherPlayerGlassSelected
                selected -> AetherButtonSelected
                transparentPlayer -> AetherPlayerGlassRest
                isPopover -> AetherGlassPanelStrong
                else -> AetherSurface
            }

            val effectiveAlpha = when {
                focused && (isPill || transparentPlayer) -> 1f
                emphasized -> alpha.coerceIn(0.96f, 1f)
                transparentPlayer -> alpha.coerceIn(0.84f, 0.96f)
                isPopover -> alpha.coerceIn(0.94f, 1f)
                else -> alpha.coerceIn(0.90f, 1f)
            }

            onDrawWithContent {
                if (outline != null) {
                    drawOutline(
                        outline = outline,
                        color = fillColor,
                        alpha = effectiveAlpha
                    )
                }
                drawContent()
            }
        }
        .aetherDynamicFocusBorder(
            focused = focused,
            shape = shape,
            borderWidth = borderWidth.coerceAtLeast(1.9.dp),
            restingBorderColor = restingBorderColor,
            restingBorderWidth = borderWidth.coerceAtLeast(0.85.dp)
        )
}

/**
 * Zero-overhead scroll container modifier (no offscreen FBO allocations).
 */
fun Modifier.aetherSoftVerticalFade(
    topFade: Dp = 18.dp,
    bottomFade: Dp = 18.dp
): Modifier = this

/**
 * Applies native RenderEffect Gaussian blur on Android 12+ beneath overlays when explicitly enabled.
 */
fun Modifier.aetherBackdropBlur(
    enabled: Boolean,
    radius: Dp = 12.dp
): Modifier {
    return if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius = radius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        this
    }
}

/**
 * Deep Midnight-Indigo atmospheric canvas (`#0A081E`) with a soft top-left royal-indigo radial
 * glow matching the reference visual language across Home, Live TV, and Onboarding.
 */
fun Modifier.aetherAuroraBackground(): Modifier = this.drawWithCache {
    val maxDim = max(size.width, size.height).coerceAtLeast(1f)
    val topLeftGlow = Brush.radialGradient(
        colors = listOf(
            Color(0x8832288E),
            Color(0x44211B64),
            Color.Transparent
        ),
        center = Offset(size.width * 0.18f, size.height * 0.04f),
        radius = maxDim * 0.62f
    )
    val subtleMidWash = Brush.radialGradient(
        colors = listOf(
            Color(0x2E2A237A),
            Color.Transparent
        ),
        center = Offset(size.width * 0.42f, size.height * 0.20f),
        radius = maxDim * 0.50f
    )
    onDrawBehind {
        drawRect(color = AetherVoid)
        drawRect(brush = topLeftGlow)
        drawRect(brush = subtleMidWash)
    }
}
