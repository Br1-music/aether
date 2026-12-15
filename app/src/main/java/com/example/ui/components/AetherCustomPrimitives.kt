package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.example.R
import com.example.domain.model.ViewerProfile
import com.example.ui.profiles.ViewerAvatarBadge
import com.example.ui.theme.AetherCapsuleDockBg
import com.example.ui.theme.AetherCapsuleDockBorder
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherPillActiveInk
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill
import java.util.Locale

private val SegmentedItemShape = RoundedCornerShape(50)
private val GroupedCardShape = RoundedCornerShape(16.dp)
private val LiquidTabCapsuleShape = RoundedCornerShape(50)

/**
 * Flat iOS animated pill switch (51dp x 31dp) in the original Aether palette:
 * Electric Indigo (`#5B4CFF`) when ON, matte elevated indigo (`#292466`) when OFF, crisp white circular thumb.
 */
@Composable
fun AetherObsidianToggle(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 1050f),
        label = "ios_toggle_thumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) AetherIndigo else AetherSurfaceElevated,
        animationSpec = tween(100),
        label = "ios_toggle_track"
    )

    Box(
        modifier = modifier
            .width(51.dp)
            .height(31.dp)
            .clip(CircleShape)
            .background(trackColor, CircleShape),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .clip(CircleShape)
                .background(AetherWhite, CircleShape)
        )
    }
}

/**
 * Flat iOS checkbox indicator in the original Aether palette (Electric Cyan fill + dark indigo checkmark).
 */
@Composable
fun AetherObsidianCheck(
    checked: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(7.dp)
    val bgColor by animateColorAsState(
        targetValue = if (checked) AetherTeal else AetherSurface,
        animationSpec = tween(120),
        label = "ios_check_bg"
    )
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(shape)
            .background(bgColor, shape)
            .then(
                if (checked) {
                    Modifier
                } else {
                    Modifier.border(1.2.dp, AetherGlassBorderSubtle, shape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = AetherOnTeal,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Crisp 0.5.dp iOS inset hairline separator.
 */
@Composable
fun AetherHairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.5.dp)
            .background(AetherGlassBorderSubtle)
    )
}

/**
 * Flat iOS 3-button segmented category bar (`[ Film ]  [ Serie TV ]  [ TV in diretta ]`).
 */
data class AetherSegmentOption(
    val id: String,
    val label: String
)

@Composable
fun AetherSegmentedCategoryBar(
    options: List<AetherSegmentOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { option ->
            val selected = option.id == selectedId
            var focused by remember { mutableStateOf(false) }
            val scale by animateFloatAsState(
                targetValue = if (focused) 1.02f else 1f,
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
                label = "segment_pill_scale"
            )
            val inkColor = when {
                focused -> com.example.ui.theme.AetherPillFocusedInk
                selected -> AetherPillActiveInk
                else -> AetherTextPrimary
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .aetherLiquidGlassPill(
                        shape = SegmentedItemShape,
                        selected = selected,
                        focused = focused,
                        emphasized = selected,
                        borderWidth = if (focused) 1.6.dp else 0.75.dp
                    )
                    .dpadActivatable(
                        onActivate = { onSelect(option.id) },
                        onFocusChange = { focused = it }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { onSelect(option.id) }
                    )
                    .testTag("home_segment_${option.id}"),
                contentAlignment = Alignment.Center
            ) {
                BasicText(
                    text = option.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = inkColor,
                        fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 14.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean Flat iOS Draggable Segmented Tab Bar (`Episodi | Simili | Dettagli`) in the Aether palette:
 * Smooth spring-sliding active pill supporting D-Pad focus, tap, and 1:1 finger dragging.
 */
@Composable
fun AetherUnderlineTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "detail_tab"
) {
    if (tabs.isEmpty()) return
    val safeSelected = selectedIndex.coerceIn(0, tabs.lastIndex)
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    val lensState = rememberLiquidGlassLensState(
        itemCount = tabs.size,
        selectedIndex = safeSelected,
        focusedIndex = focusedIndex
    )
    val density = LocalDensity.current
    val capsulePad = 3.dp
    val capsulePadPx = with(density) { capsulePad.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = 3.dp)
                .aetherLiquidGlassDragGesture(
                    key = tabs,
                    itemCount = tabs.size,
                    lensState = lensState,
                    padHorizontalPx = capsulePadPx,
                    onSelectIndex = onSelectTab
                )
        ) {
            // Layer 0: Flat iOS segmented capsule track
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(LiquidTabCapsuleShape)
                    .background(AetherCapsuleDockBg, LiquidTabCapsuleShape)
                    .border(0.75.dp, AetherCapsuleDockBorder, LiquidTabCapsuleShape)
            )

            // Layer 1: Flat sliding indicator pill
            Canvas(modifier = Modifier.matchParentSize()) {
                if (lensState.hasInitialized) {
                    drawLiquidGlassLensBackdrop(
                        leftPx = lensState.lensLeft.value + capsulePadPx,
                        widthPx = lensState.lensWidth.value,
                        capsuleInsetY = capsulePadPx,
                        pop = lensState.lensPop.value,
                        stretchPx = lensState.stretchPx.value
                    )
                }
            }

            // Layer 2: Interactive tab labels
            Row(
                modifier = Modifier.padding(capsulePad),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, title ->
                    val selected = index == safeSelected
                    val coverage = lensState.coverageFor(index)
                    val pop = lensState.lensPop.value
                    val isInteracting = lensState.isDragging || lensState.isPressed
                    val isUnderLens = if (isInteracting || focusedIndex != null) {
                        coverage > 0.42f
                    } else {
                        selected || coverage > 0.55f
                    }
                    val opticalScale = 1f + 0.03f * coverage * pop
                    val textColor by animateColorAsState(
                        targetValue = when {
                            isUnderLens && (focusedIndex != null || isInteracting) -> com.example.ui.theme.AetherPillFocusedInk
                            isUnderLens -> AetherWhite
                            selected -> AetherWhite.copy(alpha = 0.92f)
                            else -> AetherTextSecondary
                        },
                        animationSpec = tween(100),
                        label = "detail_tab_color_$index"
                    )

                    Box(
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
                            .defaultMinSize(minWidth = 76.dp, minHeight = 38.dp)
                            .clip(LiquidTabCapsuleShape)
                            .dpadActivatable(
                                onActivate = {
                                    lensState.triggerTapImpulse()
                                    onSelectTab(index)
                                },
                                onFocusChange = { isFocused ->
                                    if (isFocused) focusedIndex = index
                                    else if (focusedIndex == index) focusedIndex = null
                                }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    lensState.triggerTapImpulse()
                                    onSelectTab(index)
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                            .testTag("${testTagPrefix}_$index"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                            color = textColor,
                            fontWeight = if (isUnderLens || selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Layer 3: Subtle focus hairline outline while dragging/focusing
            Canvas(modifier = Modifier.matchParentSize()) {
                if (lensState.hasInitialized) {
                    drawLiquidGlassLensForeground(
                        leftPx = lensState.lensLeft.value + capsulePadPx,
                        widthPx = lensState.lensWidth.value,
                        capsuleInsetY = capsulePadPx,
                        pop = lensState.lensPop.value,
                        stretchPx = lensState.stretchPx.value
                    )
                }
            }
        }
    }
}

/**
 * Flat iOS Grouped Inset Table section card (`14.dp` radius, matte Aether indigo fill).
 */
@Composable
fun AetherGroupedSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(Locale.ITALIAN),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp
                ),
                color = AetherTextSecondary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 14.dp, bottom = 7.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aetherGlass(
                    shape = GroupedCardShape,
                    focused = false,
                    alpha = 1f,
                    borderWidth = 0.6.dp
                ),
            content = content
        )
    }
}

/**
 * Single row inside an [AetherGroupedSection] with leading icon, title, subtitle, and clean flat focus state.
 */
@Composable
fun AetherGroupedNavRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconTint: Color = AetherTextSecondary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (focused) AetherSurfaceElevated else Color.Transparent,
                    RoundedCornerShape(14.dp)
                )
                .aetherDynamicFocusBorder(
                    focused = focused,
                    shape = RoundedCornerShape(14.dp),
                    borderWidth = 1.9.dp
                )
                .dpadActivatable(
                    onActivate = onClick,
                    onFocusChange = { focused = it }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) AetherTeal else iconTint,
                modifier = Modifier.size(21.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = AetherWhite,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    imageVector = AetherIcons.chevronRight,
                    contentDescription = null,
                    tint = if (focused) AetherTeal else AetherTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showDivider) {
            AetherHairlineDivider(startIndent = 52.dp)
        }
    }
}

/**
 * Clean, spacious Flat iOS Large-Title Top Header:
 * - Left: Official Aether wordmark logo on Home, or bold 28.sp iOS Large Title on sub-screens
 * - Right: Rounded-square viewer avatar badge (`38.dp`, `11.dp` radius) + optional trailing action.
 */
@Composable
fun AetherMobileTopHeader(
    title: String,
    showWordmark: Boolean,
    viewerProfile: ViewerProfile,
    onViewerProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMenu: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onOpenMenu != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenMenu
                        )
                    } else {
                        Modifier
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showWordmark) {
                Image(
                    painter = painterResource(id = R.drawable.ic_aether_wordmark_dark),
                    contentDescription = "Aether",
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .height(24.dp)
                        .widthIn(max = 112.dp)
                        .testTag("mobile_header_wordmark")
                )
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 28.sp,
                        letterSpacing = (-0.75).sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("mobile_header_title")
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (trailingAction != null) {
                trailingAction()
            }
            var avatarFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .dpadActivatable(
                        onActivate = onViewerProfileClick,
                        onFocusChange = { avatarFocused = it }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onViewerProfileClick
                    )
                    .testTag("switch_viewer_profile_button"),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .aetherDynamicFocusBorder(
                            focused = avatarFocused,
                            shape = CircleShape,
                            borderWidth = 2.dp,
                            restingBorderColor = AetherCapsuleDockBorder,
                            restingBorderWidth = 0.9.dp
                        )
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ViewerAvatarBadge(
                        profile = viewerProfile,
                        size = 38.dp
                    )
                }
            }
        }
    }
}
