package com.example.ui.home

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.dao.CategoryCount
import com.example.domain.model.ViewerProfile
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvButton
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.components.dpadActivatable
import com.example.ui.i18n.aetherStrings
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
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill

private val SidebarSmoothEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SidebarItemExpandedShape = RoundedCornerShape(50)
private val SidebarPillShape = RoundedCornerShape(50)
private val CategoryRowShape = RoundedCornerShape(50)
private val SidebarCollapsedFadeBrush = Brush.horizontalGradient(
    colorStops = arrayOf(
        0.0f to AetherVoid.copy(alpha = 0.72f),
        0.72f to AetherVoid.copy(alpha = 0.42f),
        1.0f to Color.Transparent
    )
)
private val CategoryPanelBgBrush = Brush.verticalGradient(
    colors = listOf(AetherNight.copy(alpha = 0.84f), AetherVoid.copy(alpha = 0.90f))
)

fun homeTabIcon(tab: HomeTab, selected: Boolean): ImageVector = when (tab) {
    HomeTab.HOME -> AetherIcons.home(selected)
    HomeTab.LIVE -> AetherIcons.liveTv(selected)
    HomeTab.VOD -> AetherIcons.movies(selected)
    HomeTab.SERIES -> AetherIcons.series(selected)
    HomeTab.DISCOVER -> AetherIcons.discover(selected)
    HomeTab.EPG -> AetherIcons.tvGuide(selected)
    HomeTab.FAVORITES -> AetherIcons.favorites(selected)
    HomeTab.RECENTS -> AetherIcons.recents(selected)
}

/**
 * Translucent Midnight-Indigo floating sidebar menu that smoothly transitions between:
 * - Expanded (`236.dp`) on the Category Picker / when sidebar holds D-Pad focus
 * - Collapsed slim icon-only rail (`64.dp`) while browsing TV in diretta, Film, or Serie TV
 *
 * Every [SidebarNavItem] uses ONE persistent Row node across expanded & collapsed states so
 * D-Pad Left focus NEVER drops during expansion.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeSidebarMenu(
    expanded: Boolean,
    currentTab: HomeTab,
    activeProfileName: String?,
    isSyncing: Boolean,
    onSelectTab: (HomeTab) -> Unit,
    onEnterContent: () -> Unit,
    onSwitchProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onSync: () -> Unit,
    onSidebarFocusChange: (Boolean) -> Unit,
    sidebarFocusRequester: FocusRequester,
    contentFocusRequester: FocusRequester,
    allowFocus: Boolean = true,
    activeViewerProfile: ViewerProfile = ViewerProfile.createDefault(),
    onSwitchViewerProfile: () -> Unit = {},
    onExpandCollapsedTouch: (() -> Unit)? = null,
    safeContentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier
) {
    val tr = aetherStrings()
    val layoutDirection = LocalLayoutDirection.current
    val safeStart = safeContentPadding.calculateLeftPadding(layoutDirection)
    val safeTop = safeContentPadding.calculateTopPadding()
    val safeBottom = safeContentPadding.calculateBottomPadding()
    val collapsedWidth = safeStart + 68.dp
    val expandedWidth = safeStart + 252.dp
    // Defer animated progress reads to layout & draw (graphicsLayer) phases so expanding/collapsing
    // causes ZERO per-frame recomposition of sidebar items on Fire TV.
    val expandFractionState = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 110, easing = SidebarSmoothEase),
        label = "sidebar_expand_fraction"
    )
    var lastReportedFocus by remember { mutableStateOf(expanded) }
    val navTabs = remember {
        listOf(
            HomeTab.HOME,
            HomeTab.LIVE,
            HomeTab.VOD,
            HomeTab.SERIES,
            HomeTab.DISCOVER,
            HomeTab.EPG,
            HomeTab.FAVORITES,
            HomeTab.RECENTS
        )
    }

    val tapToExpandActive = !expanded && onExpandCollapsedTouch != null

    Column(
        modifier = modifier
            .layout { measurable, constraints ->
                val f = expandFractionState.value
                val targetWidthPx = (collapsedWidth.toPx() + (expandedWidth.toPx() - collapsedWidth.toPx()) * f)
                    .toInt()
                    .coerceIn(constraints.minWidth, constraints.maxWidth)
                val placeable = measurable.measure(
                    constraints.copy(minWidth = targetWidthPx, maxWidth = targetWidthPx)
                )
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(0, 0)
                }
            }
            .fillMaxHeight()
            .then(
                if (!expanded) {
                    Modifier.background(brush = SidebarCollapsedFadeBrush)
                } else {
                    Modifier
                }
            )
            .then(
                if (tapToExpandActive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { onExpandCollapsedTouch?.invoke() }
                    )
                } else {
                    Modifier
                }
            )
            .onFocusChanged { state ->
                val hasFocus = state.hasFocus
                if (hasFocus != lastReportedFocus) {
                    lastReportedFocus = hasFocus
                    onSidebarFocusChange(hasFocus)
                }
            }
            .focusProperties { canFocus = allowFocus }
            .focusGroup()
            .padding(
                start = safeStart + if (expanded) 14.dp else 8.dp,
                end = if (expanded) 12.dp else 8.dp,
                top = safeTop + 10.dp,
                bottom = safeBottom + 10.dp
            )
            .testTag("aether_left_nav_rail"),
        horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally
    ) {
        // Frameless Aether Brand Header with GPU-only graphicsLayer crossfade
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = if (expanded) 6.dp else 0.dp)
                .then(
                    if (tapToExpandActive) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onExpandCollapsedTouch?.invoke() }
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (expanded) {
                Image(
                    painter = painterResource(id = R.drawable.ic_aether_wordmark_dark),
                    contentDescription = "Aether",
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.Center,
                    modifier = Modifier
                        .height(34.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val wordmarkAlpha = ((expandFractionState.value - 0.15f) / 0.85f).coerceIn(0f, 1f)
                            alpha = wordmarkAlpha
                            translationX = -8.dp.toPx() * (1f - wordmarkAlpha)
                        }
                        .testTag("sidebar_brand_wordmark")
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_aether_logo_symbol),
                    contentDescription = "Logo Aether",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            val symAlpha = (1f - expandFractionState.value * 1.6f).coerceIn(0f, 1f)
                            alpha = symAlpha
                            scaleX = 0.88f + 0.12f * symAlpha
                            scaleY = 0.88f + 0.12f * symAlpha
                        }
                        .testTag("sidebar_brand_symbol")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main Section Navigation List (zero scroll-value reads in composition for 60fps D-Pad nav)
        val navScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(navScrollState),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally
        ) {
            if (!expanded) {
                var avatarFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .aetherDynamicFocusBorder(
                            focused = avatarFocused,
                            shape = CircleShape,
                            borderWidth = 2.dp,
                            restingBorderColor = AetherGlassBorderSubtle,
                            restingBorderWidth = 0.9.dp
                        )
                        .padding(2.dp)
                        .dpadActivatable(
                            onActivate = {
                                if (tapToExpandActive) {
                                    onExpandCollapsedTouch?.invoke()
                                } else {
                                    onSwitchViewerProfile()
                                }
                            },
                            onFocusChange = { avatarFocused = it }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                if (tapToExpandActive) {
                                    onExpandCollapsedTouch?.invoke()
                                } else {
                                    onSwitchViewerProfile()
                                }
                            }
                        )
                        .testTag("sidebar_viewer_avatar_collapsed"),
                    contentAlignment = Alignment.Center
                ) {
                    ViewerAvatarBadge(
                        profile = activeViewerProfile,
                        size = 34.dp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            } else {
                SidebarViewerProfileButton(
                    viewerProfile = activeViewerProfile,
                    onClick = {
                        onEnterContent()
                        onSwitchViewerProfile()
                    },
                    onMoveRight = onEnterContent,
                    rightFocusRequester = contentFocusRequester,
                    allowFocus = allowFocus
                )
                SidebarProfileButton(
                    profileName = activeProfileName ?: "Seleziona playlist",
                    onClick = {
                        onEnterContent()
                        onSwitchProfile()
                    },
                    onMoveRight = onEnterContent,
                    rightFocusRequester = contentFocusRequester,
                    allowFocus = allowFocus
                )
                Spacer(modifier = Modifier.height(2.dp))
            }

            navTabs.forEachIndexed { index, tab ->
                val isSelected = currentTab == tab
                SidebarNavItem(
                    label = tr.tabLabel(tab),
                    icon = homeTabIcon(tab, isSelected),
                    selected = isSelected,
                    expanded = expanded,
                    expandFractionState = expandFractionState,
                    onClick = {
                        if (tapToExpandActive) {
                            onExpandCollapsedTouch?.invoke()
                        } else {
                            onSelectTab(tab)
                            onEnterContent()
                        }
                    },
                    onMoveRight = {
                        if (!isSelected) {
                            onSelectTab(tab)
                        }
                        onEnterContent()
                    },
                    modifier = Modifier
                        .then(if (isSelected) Modifier.focusRequester(sidebarFocusRequester) else Modifier)
                        .focusProperties {
                            canFocus = allowFocus
                            left = FocusRequester.Cancel
                            right = contentFocusRequester
                            if (index == 0 && !expanded) up = FocusRequester.Cancel
                        }
                        .testTag("rail_tab_${tab.name}")
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            HorizontalDivider(
                color = AetherGlassBorderSubtle.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = if (expanded) 8.dp else 6.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))

            SidebarNavItem(
                label = tr.settings,
                icon = AetherIcons.settings(false),
                selected = false,
                expanded = expanded,
                expandFractionState = expandFractionState,
                onClick = {
                    if (tapToExpandActive) {
                        onExpandCollapsedTouch?.invoke()
                    } else {
                        onEnterContent()
                        onOpenSettings()
                    }
                },
                onMoveRight = onEnterContent,
                modifier = Modifier
                    .focusProperties {
                        canFocus = allowFocus
                        left = FocusRequester.Cancel
                        right = contentFocusRequester
                    }
                    .testTag("home_settings_button")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Footer: Sync Action & Version Label
        if (expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextMuted,
                    fontWeight = FontWeight.Medium
                )
                SidebarSyncPill(
                    isSyncing = isSyncing,
                    expanded = true,
                    onClick = {
                        onEnterContent()
                        onSync()
                    },
                    onMoveRight = onEnterContent,
                    rightFocusRequester = contentFocusRequester,
                    allowFocus = allowFocus
                )
            }
        } else {
            SidebarSyncPill(
                isSyncing = isSyncing,
                expanded = false,
                onClick = {
                    if (tapToExpandActive) {
                        onExpandCollapsedTouch?.invoke()
                    } else {
                        onSync()
                    }
                },
                onMoveRight = onEnterContent,
                rightFocusRequester = contentFocusRequester,
                allowFocus = allowFocus
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidebarViewerProfileButton(
    viewerProfile: ViewerProfile,
    onClick: () -> Unit,
    onMoveRight: () -> Unit,
    rightFocusRequester: FocusRequester,
    allowFocus: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val shape = SidebarItemExpandedShape
    val bgColor = if (focused) AetherButtonFocused else AetherSurface
    val borderColor = if (focused) AetherButtonBorderFocused else AetherGlassBorderSubtle

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .aetherLiquidGlassPill(
                shape = shape,
                focused = focused,
                alpha = 0.90f,
                borderWidth = if (focused) 1.7.dp else 1.dp
            )
            .focusProperties {
                canFocus = allowFocus
                left = FocusRequester.Cancel
                right = rightFocusRequester
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                    onMoveRight()
                    true
                } else false
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag("switch_viewer_profile_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        ViewerAvatarBadge(profile = viewerProfile, size = 26.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = viewerProfile.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Cambia profilo",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (focused) com.example.ui.theme.AetherIndigo else AetherTeal,
                maxLines = 1
            )
        }
        Icon(
            imageVector = AetherIcons.chevronRight,
            contentDescription = null,
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTextSecondary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidebarProfileButton(
    profileName: String,
    onClick: () -> Unit,
    onMoveRight: () -> Unit,
    rightFocusRequester: FocusRequester,
    allowFocus: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val shape = SidebarItemExpandedShape

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .aetherLiquidGlassPill(
                shape = shape,
                focused = focused,
                alpha = 0.88f,
                borderWidth = if (focused) 1.7.dp else 1.dp
            )
            .focusProperties {
                canFocus = allowFocus
                left = FocusRequester.Cancel
                right = rightFocusRequester
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                    onMoveRight()
                    true
                } else false
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag("switch_profile_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(
            imageVector = AetherIcons.profile,
            contentDescription = "Cambia profilo",
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTeal,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = profileName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = AetherIcons.chevronRight,
            contentDescription = null,
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTextSecondary,
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * Single persistent Row composable across BOTH expanded and collapsed modes so
 * D-Pad focus is NEVER lost when the sidebar smoothly widens on Left press.
 */
@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    expanded: Boolean,
    expandFractionState: State<Float>,
    onClick: () -> Unit,
    onMoveRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val focusScaleState = animateFloatAsState(
        targetValue = if (focused) 1.025f else 1f,
        animationSpec = tween(durationMillis = 100, easing = SidebarSmoothEase),
        label = "sidebar_item_scale"
    )
    val focusShiftPxState = animateFloatAsState(
        targetValue = if (focused && expanded) 4f else 0f,
        animationSpec = tween(durationMillis = 100, easing = SidebarSmoothEase),
        label = "sidebar_item_shift"
    )
    val shape = if (expanded) SidebarItemExpandedShape else CircleShape
    val iconTint = when {
        focused -> com.example.ui.theme.AetherPillFocusedInk
        selected -> AetherTeal
        else -> AetherTextSecondary
    }
    val labelTint = when {
        focused -> com.example.ui.theme.AetherPillFocusedInk
        selected -> AetherWhite
        else -> AetherTextSecondary
    }

    Row(
        modifier = modifier
            .then(
                if (expanded) {
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                } else {
                    Modifier.size(40.dp)
                }
            )
            .graphicsLayer {
                val scale = focusScaleState.value
                scaleX = scale
                scaleY = scale
                translationX = focusShiftPxState.value
            }
            .clip(shape)
            .background(
                color = when {
                    focused -> com.example.ui.theme.AetherPillFocusedBg
                    selected -> AetherButtonSelected
                    else -> Color.Transparent
                },
                shape = shape
            )
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = shape,
                borderWidth = 1.7.dp,
                restingBorderColor = if (selected) AetherActiveTabPillBorder else Color.Transparent,
                restingBorderWidth = if (selected) 1.dp else 0.dp
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                    onMoveRight()
                    true
                } else false
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = if (expanded) 12.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.spacedBy(12.dp) else Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        if (expanded) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                color = labelTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        val a = ((expandFractionState.value - 0.12f) / 0.88f).coerceIn(0f, 1f)
                        alpha = a
                        translationX = -8.dp.toPx() * (1f - a)
                    }
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer {
                            alpha = ((expandFractionState.value - 0.12f) / 0.88f).coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .background(if (focused) com.example.ui.theme.AetherIndigo else AetherTeal)
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidebarSyncPill(
    isSyncing: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    onMoveRight: () -> Unit,
    rightFocusRequester: FocusRequester,
    allowFocus: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    val shape = SidebarPillShape
    val bgColor = if (focused) com.example.ui.theme.AetherPillFocusedBg else AetherButtonRest
    val borderColor = if (focused) AetherButtonBorderFocused else AetherButtonBorderRest

    Box(
        modifier = Modifier
            .then(
                if (expanded) {
                    Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 36.dp)
                } else {
                    Modifier.size(38.dp)
                }
            )
            .clip(shape)
            .background(bgColor, shape)
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = shape,
                borderWidth = 1.8.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusProperties {
                canFocus = allowFocus
                left = FocusRequester.Cancel
                right = rightFocusRequester
                down = FocusRequester.Cancel
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                    onMoveRight()
                    true
                } else false
            }
            .dpadActivatable(enabled = !isSyncing, onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                enabled = !isSyncing,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = if (expanded) 11.dp else 0.dp, vertical = 6.dp)
            .testTag("home_sync_button"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isSyncing) {
                AetherCircularWavyProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = if (focused) com.example.ui.theme.AetherIndigo else AetherTeal,
                    trackColor = if (focused) com.example.ui.theme.AetherIndigo.copy(alpha = 0.20f) else AetherTeal.copy(alpha = 0.20f),
                    strokeWidth = 2.dp,
                    amplitude = 1.dp,
                    waveCount = 6
                )
            } else {
                val trSync = aetherStrings()
                Icon(
                    imageVector = AetherIcons.sync,
                    contentDescription = trSync.sync,
                    tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (expanded) {
                val trSyncLabel = aetherStrings()
                Text(
                    text = if (isSyncing) "Sync…" else trSyncLabel.sync,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite
                )
            }
        }
    }
}

/**
 * Floating translucent Category Picker panel matching the reference home screen:
 * - Section title (`Canali` / `Film` / `Serie TV`) + `"Scegli una categoria · N ..."`
 * - Scrollable list of uppercase category cards with soft translucent top/bottom fade
 * - D-Pad navigation (`↕ categoria · OK / → apri · ← menu`)
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeCategoryPickerPanel(
    sectionTitle: String,
    allCategoryLabel: String,
    itemUnitLabel: String,
    totalCount: Int,
    categoryCounts: List<CategoryCount>,
    selectedCategory: String,
    lockedCategories: Set<String>,
    hasParentalPin: Boolean,
    isSyncing: Boolean,
    isWideLayout: Boolean,
    onOpenCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onSyncRequest: () -> Unit,
    onClosePicker: (() -> Unit)? = null,
    firstItemFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val selectedRowIndex = remember(selectedCategory, categoryCounts) {
        if (selectedCategory.isBlank() || selectedCategory.equals("Tutti", ignoreCase = true)) {
            0
        } else {
            val idx = categoryCounts.indexOfFirst { it.categoryName.equals(selectedCategory, ignoreCase = true) }
            if (idx >= 0) idx + 1 else 0
        }
    }
    val listState = com.example.ui.components.rememberAetherLazyListState(
        initialFirstVisibleItemIndex = (selectedRowIndex - 2).coerceAtLeast(0),
        overscanItemCount = 5
    )
    val panelShape = remember { RoundedCornerShape(24.dp) }

    // Ensure the exact previously entered category is scrolled into view and receives D-Pad focus
    LaunchedEffect(selectedRowIndex) {
        val scrollTarget = (selectedRowIndex - 2).coerceAtLeast(0)
        runCatching { listState.scrollToItem(scrollTarget) }
        repeat(4) {
            withFrameNanos { }
            val focused = runCatching {
                firstItemFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (focused) return@LaunchedEffect
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = if (isWideLayout) 10.dp else 12.dp,
                end = if (isWideLayout) 16.dp else 12.dp,
                top = 8.dp,
                bottom = 8.dp
            )
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (isWideLayout) {
                        Modifier
                            .widthIn(min = 360.dp, max = 440.dp)
                            .fillMaxHeight()
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
                .aetherGlass(
                    shape = panelShape,
                    focused = false,
                    alpha = 0.93f,
                    borderWidth = 1.dp
                )
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .focusGroup()
                .testTag("home_category_picker_panel")
        ) {
            // Panel Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Scegli una categoria · $totalCount $itemUnitLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryHeaderIconPill(
                        icon = AetherIcons.search,
                        contentDescription = "Cerca",
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .focusProperties { left = leftFocusRequester }
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                    runCatching { leftFocusRequester.requestFocus() }
                                    true
                                } else false
                            }
                            .testTag("category_picker_search_button")
                    )
                    if (onClosePicker != null) {
                        CategoryHeaderIconPill(
                            icon = AetherIcons.close,
                            contentDescription = "Chiudi categorie",
                            onClick = onClosePicker,
                            modifier = Modifier.testTag("category_picker_close_button")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (totalCount == 0 && categoryCounts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = AetherIcons.categories,
                        contentDescription = null,
                        tint = AetherTeal,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Nessuna categoria disponibile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sincronizza la tua playlist per caricare $itemUnitLabel e categorie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherTextSecondary
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    AetherTvButton(
                        onClick = onSyncRequest,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .focusRequester(firstItemFocusRequester)
                            .focusProperties { left = leftFocusRequester }
                    ) {
                        Text(if (isSyncing) "Sincronizzazione…" else "Sincronizza Ora")
                    }
                }
            } else {
                TvSmoothScrollContainer(pivotFraction = 0.24f) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("category_picker_list"),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = if (isWideLayout) 4.dp else 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "cat_all_items", contentType = "category_picker_row") {
                            CategoryPickerRowCard(
                                title = allCategoryLabel.uppercase(),
                                count = totalCount,
                                unitLabel = itemUnitLabel,
                                selected = selectedCategory.equals("Tutti", ignoreCase = true),
                                isLocked = false,
                                onClick = { onOpenCategory("Tutti") },
                                onLeftBack = { runCatching { leftFocusRequester.requestFocus() } },
                                modifier = Modifier
                                    .then(
                                        if (selectedRowIndex == 0) {
                                            Modifier.focusRequester(firstItemFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .focusProperties { left = leftFocusRequester }
                                    .testTag("category_card_Tutti")
                            )
                        }

                        itemsIndexed(
                            items = categoryCounts,
                            key = { _, item -> "cat_${item.categoryName}" },
                            contentType = { _, _ -> "category_picker_row" }
                        ) { index, category ->
                            val isLocked = hasParentalPin && category.categoryName in lockedCategories
                            val isTargetFocusRow = (index + 1) == selectedRowIndex
                            CategoryPickerRowCard(
                                title = category.categoryName.uppercase(),
                                count = category.itemCount,
                                unitLabel = itemUnitLabel,
                                selected = selectedCategory.equals(category.categoryName, ignoreCase = true),
                                isLocked = isLocked,
                                onClick = { onOpenCategory(category.categoryName) },
                                onLeftBack = { runCatching { leftFocusRequester.requestFocus() } },
                                modifier = Modifier
                                    .then(
                                        if (isTargetFocusRow) {
                                            Modifier.focusRequester(firstItemFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .focusProperties { left = leftFocusRequester }
                                    .testTag("category_card_${category.categoryName}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = AetherGlassBorderSubtle.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "↕ categoria  ·  OK / → apri  ·  ← menu",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextMuted,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${categoryCounts.size + 1} voci",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTeal.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CategoryHeaderIconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(44.dp)
            .aetherLiquidGlassPill(
                shape = CircleShape,
                focused = focused,
                alpha = 0.92f,
                borderWidth = if (focused) 1.8.dp else 1.dp
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun CategoryPickerRowCard(
    title: String,
    count: Int,
    unitLabel: String,
    selected: Boolean,
    isLocked: Boolean,
    onClick: () -> Unit,
    onLeftBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = CategoryRowShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .aetherLiquidGlassPill(
                shape = shape,
                selected = selected,
                focused = focused,
                alpha = 0.90f,
                borderWidth = if (focused) 1.8.dp else 1.dp
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            onLeftBack()
                            true
                        }
                        Key.DirectionRight -> {
                            onClick()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 15.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLocked) {
                    Icon(
                        imageVector = AetherIcons.lock,
                        contentDescription = "Categoria protetta",
                        tint = if (focused) com.example.ui.theme.AetherIndigo else AetherTeal,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$count $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = if (focused) com.example.ui.theme.AetherPillFocusedInk.copy(alpha = 0.72f) else AetherTextSecondary,
                fontWeight = FontWeight.Medium
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (focused) com.example.ui.theme.AetherPillFocusedInk.copy(alpha = 0.12f) else AetherVoid.copy(alpha = 0.35f),
                    RoundedCornerShape(50)
                )
                .border(
                    width = 1.dp,
                    color = if (focused) com.example.ui.theme.AetherIndigo.copy(alpha = 0.35f) else AetherGlassBorderSubtle,
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite
            )
        }

        Icon(
            imageVector = AetherIcons.chevronRight,
            contentDescription = null,
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
