package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.example.R
import com.example.domain.model.ViewerProfile
import com.example.ui.profiles.ViewerAvatarBadge
import com.example.ui.theme.AetherAccent
import com.example.ui.theme.AetherActiveTabPillBg
import com.example.ui.theme.AetherActiveTabPillBorder
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonBorderRest
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherButtonRest
import com.example.ui.theme.AetherButtonSelected
import com.example.ui.theme.AetherButtonSelectedFocused
import com.example.ui.theme.AetherCapsuleDockBg
import com.example.ui.theme.AetherCapsuleDockBorder
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIosFloatingCapsuleBrush
import com.example.ui.theme.AetherIosGlassSurfaceBrush
import com.example.ui.theme.AetherIosSpecularBorderBrush
import com.example.ui.theme.AetherOnAccent
import com.example.ui.theme.AetherPillActiveBg
import com.example.ui.theme.AetherPillActiveInk
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill

private val TvPillShape = RoundedCornerShape(50)
private val TvCtaShape = RoundedCornerShape(50)
private val TvNavRailOuterShape = RoundedCornerShape(14.dp)
private val TvSwitchRowShape = RoundedCornerShape(14.dp)
private val TvCheckboxRowShape = RoundedCornerShape(12.dp)
private val TvFloatingBarShape = RoundedCornerShape(50)
private val TvFloatingSlotShape = RoundedCornerShape(50)

/**
 * Attaches physical Android TV D-Pad activation (DPAD_CENTER / ENTER / NUMPAD_ENTER)
 * and focus-state observation directly onto the paired `.clickable(...)` focus target.
 */
fun Modifier.dpadActivatable(
    enabled: Boolean = true,
    onActivate: () -> Unit,
    onSecondaryAction: (() -> Unit)? = null,
    onFocusChange: (Boolean) -> Unit = {}
): Modifier = this
    .onFocusChanged { onFocusChange(it.isFocused || it.hasFocus) }
    .onKeyEvent { event ->
        if (!enabled) return@onKeyEvent false
        if (event.type == KeyEventType.KeyUp) {
            when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    onActivate()
                    true
                }
                Key.Menu, Key.Bookmark -> {
                    if (onSecondaryAction != null) {
                        onSecondaryAction()
                        true
                    } else false
                }
                else -> false
            }
        } else {
            false
        }
    }

/**
 * Lightweight GPU-only focus scale.
 */
@Composable
fun Modifier.tvFocusScaleAndGlow(
    isFocused: Boolean,
    shape: Shape,
    scaleAmount: Float = 1.02f
): Modifier {
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleAmount else 1.0f,
        animationSpec = tween(durationMillis = 65),
        label = "tv_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Pure custom Jetpack Compose pill filter chip matching the video's obsidian UI:
 * - Selected: crisp solid white (`#FFFFFF`) fill with pitch-black (`#0B0B0D`) bold label
 * - Unselected: deep obsidian (`#17171C`) fill with hairline border and crisp white label
 */
@Composable
fun AetherTvFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.025f else 1.0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
        label = "filter_chip_scale"
    )
    val shape = TvPillShape
    val contentColor = when {
        isFocused -> com.example.ui.theme.AetherPillFocusedInk
        selected -> AetherPillActiveInk
        else -> AetherTextPrimary
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = shape,
                selected = selected,
                focused = isFocused,
                emphasized = selected,
                alpha = 1f,
                borderWidth = if (isFocused) 1.6.dp else 0.75.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 15.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                leadingIcon()
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = contentColor,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Pure custom Jetpack Compose circular obsidian icon button.
 */
@Composable
fun AetherTvIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = AetherButtonRest,
    useGradientContainer: Boolean = false,
    content: @Composable () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) 1.04f else 1.0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
        label = "icon_btn_scale"
    )
    val fgColor = when {
        !enabled -> AetherTextMuted
        isFocused -> com.example.ui.theme.AetherPillFocusedInk
        useGradientContainer -> AetherOnAccent
        else -> AetherWhite
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.48f
            }
            .aetherLiquidGlassPill(
                shape = CircleShape,
                selected = useGradientContainer,
                focused = isFocused && enabled,
                emphasized = useGradientContainer,
                alpha = if (containerColor == Color.Transparent) 0.88f else 1f,
                borderWidth = if (isFocused) 1.6.dp else 0.75.dp
            )
            .dpadActivatable(
                enabled = enabled,
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            content()
        }
    }
}

/**
 * Pure custom Jetpack Compose primary CTA button in signature Liquid Glass electric indigo
 * with internal curved specular reflection sheen and prismatic focus rim.
 */
@Composable
fun AetherTvButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = AetherOnAccent
    ),
    content: @Composable RowScope.() -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) 1.025f else 1.0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
        label = "cta_btn_scale"
    )
    val shape = TvCtaShape
    val fgColor = when {
        !enabled -> AetherTextMuted
        isFocused -> com.example.ui.theme.AetherPillFocusedInk
        else -> AetherOnAccent
    }

    Row(
        modifier = modifier
            .defaultMinSize(
                minWidth = ButtonDefaults.MinWidth,
                minHeight = 48.dp
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.52f
            }
            .aetherLiquidGlassPill(
                shape = shape,
                selected = enabled,
                focused = isFocused && enabled,
                emphasized = enabled,
                alpha = 1f,
                borderWidth = if (isFocused) 1.8.dp else 0.dp
            )
            .dpadActivatable(
                enabled = enabled,
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(PaddingValues(horizontal = 20.dp, vertical = 11.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelLarge.copy(
                    color = fgColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            ) {
                content()
            }
        }
    }
}

/**
 * Pure custom Jetpack Compose secondary Liquid Glass capsule button with specular bevel & prismatic focus rim.
 */
@Composable
fun AetherTvOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) 1.025f else 1.0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
        label = "outlined_btn_scale"
    )
    val shape = TvCtaShape
    val fgColor = when {
        !enabled -> AetherTextMuted
        isFocused -> com.example.ui.theme.AetherPillFocusedInk
        else -> AetherTextPrimary
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.50f
            }
            .aetherLiquidGlassPill(
                shape = shape,
                selected = false,
                focused = isFocused && enabled,
                alpha = 1f,
                borderWidth = if (isFocused) 1.6.dp else 0.75.dp
            )
            .dpadActivatable(
                enabled = enabled,
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelLarge.copy(
                    color = fgColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            ) {
                content()
            }
        }
    }
}

/**
 * NavigationRail item in custom obsidian styling with flame-orange active icon.
 */
@Composable
fun AetherTvNavRailItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val outerShape = TvNavRailOuterShape
    val pillWidth = if (selected) 52.dp else if (isFocused) 44.dp else 36.dp
    val pillBg = when {
        isFocused -> com.example.ui.theme.AetherPillFocusedBg
        selected -> AetherButtonSelected
        else -> Color.Transparent
    }
    val iconTint = when {
        isFocused -> com.example.ui.theme.AetherPillFocusedInk
        selected -> AetherTeal
        else -> AetherTextSecondary
    }
    val textTint = when {
        selected || isFocused -> AetherWhite
        else -> AetherTextSecondary
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .defaultMinSize(minHeight = 58.dp)
            .clip(outerShape)
            .background(
                if (isFocused) AetherButtonFocused.copy(alpha = 0.65f) else Color.Transparent,
                outerShape
            )
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = outerShape,
                borderWidth = 1.8.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(32.dp)
                .clip(TvPillShape)
                .background(pillBg, TvPillShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.1.sp
            ),
            color = textTint,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Signature iOS Floating Translucent Liquid Glass Bottom Capsule Navigation Bar (Mobile):
 * - Single floating capsule (`RoundedCornerShape(50)`) with top-lit specular hairline rim
 * - Active tab highlighted inside a luminous electric-violet rounded pill with glowing icon
 * - Pure Lucide outline icons
 */
data class AetherFloatingNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit
)

@Composable
fun AetherFloatingNavBar(
    items: List<AetherFloatingNavItem>,
    modifier: Modifier = Modifier,
    showSelectedLabel: Boolean = true
) {
    val selectedIndex = remember(items) {
        items.indexOfFirst { it.selected }.coerceAtLeast(0)
    }
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    val lensState = rememberLiquidGlassLensState(
        itemCount = items.size,
        selectedIndex = selectedIndex,
        focusedIndex = focusedIndex
    )
    val density = LocalDensity.current
    val innerPadHorizontal = 7.dp
    val innerPadVertical = 6.dp
    val innerPadHorizontalPx = with(density) { innerPadHorizontal.toPx() }
    val innerPadVerticalPx = with(density) { innerPadVertical.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer unclipped wrapper with vertical breathing room so the lifted Liquid Glass lens
        // can cleanly overhang top & bottom edges without ever getting clipped flat.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .height(60.dp)
                .aetherLiquidGlassDragGesture(
                    key = items,
                    itemCount = items.size,
                    lensState = lensState,
                    padHorizontalPx = innerPadHorizontalPx,
                    onSelectIndex = { targetIdx ->
                        if (targetIdx in items.indices) {
                            items[targetIdx].onClick()
                        }
                    }
                )
        ) {
            // Layer 0: Clean translucent midnight-indigo bottom capsule shell
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(TvFloatingBarShape)
                    .background(AetherCapsuleDockBg, TvFloatingBarShape)
                    .border(1.dp, AetherCapsuleDockBorder, TvFloatingBarShape)
            )

            // Layer 1: Pure white sliding active pill
            Canvas(modifier = Modifier.matchParentSize()) {
                if (lensState.hasInitialized) {
                    drawLiquidGlassLensBackdrop(
                        leftPx = lensState.lensLeft.value + innerPadHorizontalPx,
                        widthPx = lensState.lensWidth.value,
                        capsuleInsetY = innerPadVerticalPx,
                        pop = lensState.lensPop.value,
                        stretchPx = lensState.stretchPx.value,
                        style = LiquidPillStyle.WHITE_NAV
                    )
                }
            }

            // Layer 2: Interactive tab slots
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = innerPadHorizontal, vertical = innerPadVertical),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val coverage = lensState.coverageFor(index)
                    val pop = lensState.lensPop.value
                    val isInteracting = lensState.isDragging || lensState.isPressed
                    val isHighlighted = if (isInteracting || focusedIndex != null) {
                        coverage > 0.42f
                    } else {
                        item.selected || coverage > 0.55f
                    }
                    val iconScale = 1f + 0.04f * coverage * pop
                    val iconTint by animateColorAsState(
                        targetValue = if (isHighlighted) com.example.ui.theme.AetherActiveTabPillIconInk else AetherTextSecondary,
                        animationSpec = tween(100),
                        label = "dock_slot_icon_${item.id}"
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (isHighlighted) com.example.ui.theme.AetherActiveTabPillInk else AetherTextSecondary,
                        animationSpec = tween(100),
                        label = "dock_slot_label_${item.id}"
                    )

                    Row(
                        modifier = Modifier
                            .then(if (!showSelectedLabel) Modifier.weight(1f) else Modifier)
                            .onGloballyPositioned { coords ->
                                lensState.recordTabBounds(
                                    index = index,
                                    leftPx = coords.positionInParent().x,
                                    widthPx = coords.size.width.toFloat()
                                )
                            }
                            .defaultMinSize(minWidth = 54.dp, minHeight = 50.dp)
                            .clip(TvFloatingSlotShape)
                            .dpadActivatable(
                                onActivate = {
                                    lensState.triggerTapImpulse()
                                    item.onClick()
                                },
                                onFocusChange = { focused ->
                                    if (focused) focusedIndex = index
                                    else if (focusedIndex == index) focusedIndex = null
                                }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    lensState.triggerTapImpulse()
                                    item.onClick()
                                }
                            )
                            .padding(
                                horizontal = if (showSelectedLabel && item.selected) 16.dp else 10.dp,
                                vertical = 10.dp
                            )
                            .testTag("nav_tab_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        if (showSelectedLabel) {
                            AnimatedVisibility(
                                visible = item.selected,
                                enter = fadeIn(tween(90)) + expandHorizontally(tween(110)),
                                exit = fadeOut(tween(70)) + shrinkHorizontally(tween(90))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = labelTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Layer 3: Subtle focus hairline rim when gliding/focused
            Canvas(modifier = Modifier.matchParentSize()) {
                if (lensState.hasInitialized) {
                    drawLiquidGlassLensForeground(
                        leftPx = lensState.lensLeft.value + innerPadHorizontalPx,
                        widthPx = lensState.lensWidth.value,
                        capsuleInsetY = innerPadVerticalPx,
                        pop = lensState.lensPop.value,
                        stretchPx = lensState.stretchPx.value,
                        style = LiquidPillStyle.WHITE_NAV
                    )
                }
            }
        }
    }
}

/**
 * Signature iOS 26 / tvOS 26 Liquid Glass Floating TOP Capsule Navigation Bar
 * adaptively proportioned for Amazon Fire TV Stick, Android TV, and Tablets:
 * - Left: Official Aether vector logo (`ic_aether_wordmark_dark`), neatly scaled with zero subtitle.
 * - Center: Floating translucent Liquid Glass capsule (`RoundedCornerShape(50)`) featuring an
 *   elastic **Liquid Glass sliding lens** that expands slightly past the capsule rim with prismatic
 *   chromatic edge dispersion & optical magnification as you glide across tabs via Fire TV D-Pad
 *   (`←`/`→`), tap, or live finger drag scrubbing — then settles cleanly into a calm frosted pill.
 * - Deterministic D-Pad focus chain across all tabs and right utility actions + smooth auto-centering
 *   scroll so no focused tab is ever cut off or buried under edge fades.
 * - Right: Compact floating glass pills for Sync, Playlist, Settings & rounded-square Profile Avatar.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AetherTvTopCapsuleBar(
    items: List<AetherFloatingNavItem>,
    viewerProfile: ViewerProfile,
    activeProfileName: String?,
    isSyncing: Boolean,
    onSync: () -> Unit,
    onSwitchProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchViewerProfile: () -> Unit,
    topNavFocusRequester: FocusRequester,
    contentFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .focusGroup()
    ) {
        val isCompactTv = maxWidth < 1040.dp
        val isVeryCompact = maxWidth < 760.dp
        val logoHeight = if (isCompactTv) 20.dp else 23.dp
        val logoMaxWidth = if (isCompactTv) 86.dp else 104.dp
        val utilitySize = if (isCompactTv) 36.dp else 40.dp
        val pillHeight = if (isCompactTv) 38.dp else 42.dp
        val pillHorizontalPad = when {
            isVeryCompact -> 7.dp
            isCompactTv -> 9.5.dp
            else -> 13.dp
        }
        val pillFontSize = if (isCompactTv) 11.5.sp else 12.5.sp
        val pillIconSize = if (isCompactTv) 15.dp else 17.dp
        val capsulePad = 4.dp

        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        val capsulePadPx = with(density) { capsulePad.toPx() }
        var viewportWidthPx by remember { mutableIntStateOf(0) }

        val selectedIndex = remember(items) {
            items.indexOfFirst { it.selected }.coerceAtLeast(0)
        }
        var focusedTabIndex by remember { mutableStateOf<Int?>(null) }

        val tabFocusRequesters = remember(items.size) { List(items.size) { FocusRequester() } }
        val syncFocusRequester = remember { FocusRequester() }
        val profileFocusRequester = remember { FocusRequester() }
        val settingsFocusRequester = remember { FocusRequester() }
        val avatarFocusRequester = remember { FocusRequester() }
        val firstUtilityFocusRequester = syncFocusRequester

        val lensState = rememberLiquidGlassLensState(
            itemCount = items.size,
            selectedIndex = selectedIndex,
            focusedIndex = focusedTabIndex
        )

        // Smoothly center whichever tab is currently focused, pressed, dragged, or selected inside the capsule
        val hoveredIdx = lensState.hoveredDragIndex
        val focusedIdx = focusedTabIndex
        val autoCenterIndex = when {
            (lensState.isDragging || lensState.isPressed) && hoveredIdx != null -> hoveredIdx
            focusedIdx != null -> focusedIdx
            else -> selectedIndex
        }
        LaunchedEffect(autoCenterIndex, viewportWidthPx, lensState.hasInitialized) {
            if (viewportWidthPx <= 0 || scrollState.maxValue <= 0) return@LaunchedEffect
            val bounds = lensState.tabBounds[autoCenterIndex] ?: return@LaunchedEffect
            val tabCenter = bounds.first + bounds.second * 0.5f
            val targetScroll = (tabCenter - viewportWidthPx * 0.5f)
                .roundToInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(
                value = targetScroll,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isCompactTv) 12.dp else 20.dp,
                    vertical = if (isCompactTv) 5.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Official Aether vector logo, neatly scaled (logo only, zero subtitle)
            Image(
                painter = painterResource(id = R.drawable.ic_aether_wordmark_dark),
                contentDescription = "Aether",
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                modifier = Modifier
                    .padding(end = if (isCompactTv) 10.dp else 14.dp)
                    .height(logoHeight)
                    .widthIn(max = logoMaxWidth)
                    .testTag("tv_header_logo")
            )

            // Center: Clean Flat iOS / Apple TV+ draggable top capsule bar
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = 3.dp)
                    .aetherLiquidGlassDragGesture(
                        key = items,
                        itemCount = items.size,
                        lensState = lensState,
                        padHorizontalPx = capsulePadPx,
                        getScrollOffsetPx = { scrollState.value.toFloat() },
                        onSelectIndex = { targetIdx ->
                            if (targetIdx in items.indices) {
                                items[targetIdx].onClick()
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Layer 0: Translucent midnight-indigo capsule shell with crisp lavender hairline border
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(TvFloatingBarShape)
                        .background(AetherCapsuleDockBg, TvFloatingBarShape)
                        .border(1.dp, AetherCapsuleDockBorder, TvFloatingBarShape)
                )

                // Layer 1: Pure crisp white sliding active pill (matching Screenshots 1, 4, 6)
                Canvas(modifier = Modifier.matchParentSize()) {
                    if (lensState.hasInitialized) {
                        val visibleLeft = lensState.lensLeft.value - scrollState.value + capsulePadPx
                        val visibleWidth = lensState.lensWidth.value
                        if (visibleLeft + visibleWidth > 0f && visibleLeft < size.width) {
                            drawLiquidGlassLensBackdrop(
                                leftPx = visibleLeft,
                                widthPx = visibleWidth,
                                capsuleInsetY = capsulePadPx,
                                pop = lensState.lensPop.value,
                                stretchPx = lensState.stretchPx.value,
                                style = LiquidPillStyle.WHITE_NAV
                            )
                        }
                    }
                }

                // Layer 2: Scrollable tab strip with soft DstIn edge fade ONLY when overflowing
                val canFadeStart = scrollState.canScrollBackward
                val canFadeEnd = scrollState.canScrollForward
                Row(
                    modifier = Modifier
                        .padding(capsulePad)
                        .onSizeChanged { viewportWidthPx = it.width }
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            if ((canFadeStart || canFadeEnd) && size.width > 2f && size.height > 2f) {
                                val fadeFrac = (24.dp.toPx() / size.width.coerceAtLeast(1f)).coerceIn(0.02f, 0.14f)
                                val startStop = if (canFadeStart) fadeFrac else 0f
                                val endStop = if (canFadeEnd) 1f - fadeFrac else 1f
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to if (canFadeStart) Color.Transparent else Color.Black,
                                        startStop to Color.Black,
                                        endStop to Color.Black,
                                        1f to if (canFadeEnd) Color.Transparent else Color.Black
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactTv) 2.dp else 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isEntryTab = index == selectedIndex
                        val coverage = lensState.coverageFor(index)
                        val pop = lensState.lensPop.value
                        val isInteracting = lensState.isDragging || lensState.isPressed
                        val isUnderLens = if (isInteracting || focusedTabIndex != null) {
                            coverage > 0.42f
                        } else {
                            item.selected || coverage > 0.55f
                        }
                        val opticalScale = 1f + 0.035f * coverage * pop

                        val iconTint by animateColorAsState(
                            targetValue = when {
                                isUnderLens -> com.example.ui.theme.AetherActiveTabPillIconInk
                                item.selected -> AetherWhite
                                else -> AetherTextSecondary
                            },
                            animationSpec = tween(100),
                            label = "tv_tab_icon_${item.id}"
                        )
                        val textTint by animateColorAsState(
                            targetValue = when {
                                isUnderLens -> com.example.ui.theme.AetherActiveTabPillInk
                                item.selected -> AetherWhite
                                else -> AetherTextSecondary
                            },
                            animationSpec = tween(100),
                            label = "tv_tab_text_${item.id}"
                        )

                        val activateTab: () -> Unit = {
                            lensState.triggerTapImpulse()
                            if (item.selected) {
                                runCatching { contentFocusRequester.requestFocus() }
                            } else {
                                item.onClick()
                            }
                        }

                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    lensState.recordTabBounds(
                                        index = index,
                                        leftPx = coords.positionInParent().x,
                                        widthPx = coords.size.width.toFloat()
                                    )
                                }
                                .graphicsLayer {
                                    scaleX = opticalScale
                                    scaleY = opticalScale
                                }
                                .height(pillHeight)
                                .clip(TvFloatingSlotShape)
                                .focusRequester(tabFocusRequesters[index])
                                .then(if (isEntryTab) Modifier.focusRequester(topNavFocusRequester) else Modifier)
                                .focusProperties {
                                    up = FocusRequester.Cancel
                                    left = if (index == 0) FocusRequester.Cancel else tabFocusRequesters[index - 1]
                                    right = if (index == items.lastIndex) firstUtilityFocusRequester else tabFocusRequesters[index + 1]
                                }
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                        if (contentFocusRequester != FocusRequester.Default) {
                                            runCatching {
                                                contentFocusRequester.requestFocus()
                                                true
                                            }.getOrDefault(false)
                                        } else {
                                            false
                                        }
                                    } else {
                                        false
                                    }
                                }
                                .dpadActivatable(
                                    onActivate = activateTab,
                                    onFocusChange = { focused ->
                                        if (focused) {
                                            focusedTabIndex = index
                                        } else if (focusedTabIndex == index) {
                                            focusedTabIndex = null
                                        }
                                    }
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = activateTab
                                )
                                .padding(horizontal = pillHorizontalPad, vertical = 6.dp)
                                .testTag("nav_tab_${item.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactTv) 4.5.dp else 5.5.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(pillIconSize)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = pillFontSize),
                                fontWeight = if (isUnderLens || item.selected) FontWeight.Bold else FontWeight.Medium,
                                color = textTint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Layer 3: Subtle focus hairline rim while gliding/focusing
                Canvas(modifier = Modifier.matchParentSize()) {
                    if (lensState.hasInitialized) {
                        val visibleLeft = lensState.lensLeft.value - scrollState.value + capsulePadPx
                        val visibleWidth = lensState.lensWidth.value
                        if (visibleLeft + visibleWidth > 0f && visibleLeft < size.width) {
                            drawLiquidGlassLensForeground(
                                leftPx = visibleLeft,
                                widthPx = visibleWidth,
                                capsuleInsetY = capsulePadPx,
                                pop = lensState.lensPop.value,
                                stretchPx = lensState.stretchPx.value,
                                style = LiquidPillStyle.WHITE_NAV
                            )
                        }
                    }
                }
            }

            // Right: Compact Floating Liquid Glass utility actions + rounded-square profile avatar
            val lastTabRequester = tabFocusRequesters.lastOrNull() ?: topNavFocusRequester
            Row(
                modifier = Modifier.padding(start = if (isCompactTv) 10.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompactTv) 6.dp else 8.dp)
            ) {
                TvCapsuleGlassIconPill(
                    icon = AetherIcons.sync,
                    contentDescription = "Sincronizza",
                    isSpinning = isSyncing,
                    onClick = onSync,
                    downFocusRequester = contentFocusRequester,
                    leftFocusRequester = lastTabRequester,
                    rightFocusRequester = profileFocusRequester,
                    pillSize = utilitySize,
                    modifier = Modifier
                        .focusRequester(syncFocusRequester)
                        .testTag("home_sync_button")
                )
                TvCapsuleGlassIconPill(
                    icon = AetherIcons.profile,
                    contentDescription = "Cambia playlist",
                    isSpinning = false,
                    onClick = onSwitchProfile,
                    downFocusRequester = contentFocusRequester,
                    leftFocusRequester = syncFocusRequester,
                    rightFocusRequester = settingsFocusRequester,
                    pillSize = utilitySize,
                    modifier = Modifier
                        .focusRequester(profileFocusRequester)
                        .testTag("switch_profile_button")
                )
                TvCapsuleGlassIconPill(
                    icon = AetherIcons.settings(false),
                    contentDescription = "Impostazioni",
                    isSpinning = false,
                    onClick = onOpenSettings,
                    downFocusRequester = contentFocusRequester,
                    leftFocusRequester = profileFocusRequester,
                    rightFocusRequester = avatarFocusRequester,
                    pillSize = utilitySize,
                    modifier = Modifier
                        .focusRequester(settingsFocusRequester)
                        .testTag("home_settings_button")
                )

                var avatarFocused by remember { mutableStateOf(false) }
                val avatarScale by animateFloatAsState(
                    targetValue = if (avatarFocused) 1.05f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
                    label = "tv_capsule_avatar_scale"
                )
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = avatarScale
                            scaleY = avatarScale
                        }
                        .size(utilitySize)
                        .aetherDynamicFocusBorder(
                            focused = avatarFocused,
                            shape = CircleShape,
                            borderWidth = 2.2.dp,
                            restingBorderColor = AetherCapsuleDockBorder,
                            restingBorderWidth = 0.9.dp
                        )
                        .padding(2.dp)
                        .focusRequester(avatarFocusRequester)
                        .focusProperties {
                            up = FocusRequester.Cancel
                            left = settingsFocusRequester
                            right = FocusRequester.Cancel
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                if (contentFocusRequester != FocusRequester.Default) {
                                    runCatching {
                                        contentFocusRequester.requestFocus()
                                        true
                                    }.getOrDefault(false)
                                } else {
                                    false
                                }
                            } else {
                                false
                            }
                        }
                        .dpadActivatable(
                            onActivate = onSwitchViewerProfile,
                            onFocusChange = { avatarFocused = it }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onSwitchViewerProfile
                        )
                        .testTag("switch_viewer_profile_button"),
                    contentAlignment = Alignment.Center
                ) {
                    ViewerAvatarBadge(
                        profile = viewerProfile,
                        size = utilitySize - 4.dp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TvCapsuleGlassIconPill(
    icon: ImageVector,
    contentDescription: String,
    isSpinning: Boolean,
    onClick: () -> Unit,
    downFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester = FocusRequester.Default,
    rightFocusRequester: FocusRequester = FocusRequester.Default,
    pillSize: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1.0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
        label = "tv_capsule_icon_scale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(pillSize)
            .aetherLiquidGlassPill(
                shape = CircleShape,
                focused = isFocused,
                alpha = 0.94f,
                borderWidth = if (isFocused) 1.8.dp else 0.9.dp
            )
            .focusProperties {
                up = FocusRequester.Cancel
                if (leftFocusRequester != FocusRequester.Default) left = leftFocusRequester
                if (rightFocusRequester != FocusRequester.Default) right = rightFocusRequester
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                    if (downFocusRequester != FocusRequester.Default) {
                        runCatching {
                            downFocusRequester.requestFocus()
                            true
                        }.getOrDefault(false)
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
            .dpadActivatable(
                enabled = !isSpinning,
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                enabled = !isSpinning,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSpinning) {
            AetherCircularWavyProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = if (isFocused) com.example.ui.theme.AetherIndigo else AetherTeal,
                trackColor = if (isFocused) com.example.ui.theme.AetherIndigo.copy(alpha = 0.22f) else AetherTeal.copy(alpha = 0.22f),
                strokeWidth = 2.dp,
                amplitude = 1.dp,
                waveCount = 6
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTextSecondary,
                modifier = Modifier.size(if (pillSize <= 36.dp) 17.dp else 19.dp)
            )
        }
    }
}

/**
 * Pure custom Jetpack Compose Liquid Glass toggle switch row.
 */
@Composable
fun AetherTvSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = TvSwitchRowShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .aetherGlass(
                shape = shape,
                focused = isFocused,
                alpha = 0.88f,
                borderWidth = if (isFocused) 1.7.dp else 1.dp
            )
            .dpadActivatable(
                onActivate = { onCheckedChange(!checked) },
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AetherTextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AetherTextSecondary)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        AetherObsidianToggle(checked = checked)
    }
}

/**
 * Pure custom Jetpack Compose Liquid Glass checkbox row.
 */
@Composable
fun AetherTvCheckboxRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = TvCheckboxRowShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .aetherGlass(
                shape = shape,
                focused = isFocused,
                alpha = 0.84f,
                borderWidth = if (isFocused) 1.7.dp else 1.dp
            )
            .dpadActivatable(
                onActivate = { onCheckedChange(!checked) },
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AetherObsidianCheck(checked = checked)
        Spacer(modifier = Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = AetherTextPrimary)
    }
}
