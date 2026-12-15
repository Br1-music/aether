package com.example.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.MediaContentType
import com.example.domain.model.WatchHistoryItem
import com.example.ui.components.AetherAsyncImage
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.aetherLiquidGlassDragGesture
import com.example.ui.components.dpadActivatable
import com.example.ui.components.drawLiquidGlassLensBackdrop
import com.example.ui.components.drawLiquidGlassLensForeground
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.components.rememberLiquidGlassLensState
import com.example.ui.i18n.aetherStrings
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonBorderRest
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherButtonRest
import com.example.ui.theme.AetherButtonSelected
import com.example.ui.theme.AetherButtonSelectedFocused
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIosFloatingCapsuleBrush
import com.example.ui.theme.AetherIosSpecularBorderBrush
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherLiquidGlassPill
import java.util.Locale

data class CinematicHeroContent(
    val title: String,
    val officialLogoUrl: String = "",
    val backdropUrl: String,
    val rating: Double,
    val releaseYear: String,
    val genreOrCategory: String,
    val sourceLine: String,
    val plot: String,
    val posterUrl: String = "",
    val runtimeLabel: String = "",
    val castLine: String = "",
    val isFavorite: Boolean = false
)

/**
 * Full-bleed cross-fading cinematic backdrop layer that blends genuine widescreen TMDB artwork
 * edge-to-edge into Aether's `#0D0B24` Midnight-Indigo canvas using directional scrims.
 */
@Composable
fun CinematicBackdropLayer(
    backdropUrl: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Crossfade(
            targetState = backdropUrl,
            animationSpec = tween(durationMillis = 140),
            label = "cinematic_backdrop_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { url ->
            if (url.isNotBlank()) {
                val request = rememberBoundedImageRequest(url = url, widthPx = 800, heightPx = 450)
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    AetherIndigo.copy(alpha = 0.20f),
                                    AetherVoid
                                )
                            )
                        )
                )
            }
        }

        // Horizontal left-to-right Midnight-Indigo vignette so hero copy & logo stay crisp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to AetherVoid.copy(alpha = 0.94f),
                            0.38f to AetherVoid.copy(alpha = 0.72f),
                            0.68f to AetherVoid.copy(alpha = 0.24f),
                            1.0f to AetherVoid.copy(alpha = 0.16f)
                        )
                    )
                )
        )

        // Vertical top-to-bottom cinematic fade anchoring the poster carousel shelves
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to AetherVoid.copy(alpha = 0.62f),
                            0.22f to Color.Transparent,
                            0.58f to AetherVoid.copy(alpha = 0.68f),
                            0.86f to AetherVoid.copy(alpha = 0.95f),
                            1.0f to AetherVoid
                        )
                    )
                )
        )
    }
}

/**
 * Single-row Top Bar on TV / wide screens (`>= 660.dp`), graceful FlowRow on compact phones:
 * Left: Bold title + total titles count
 * Center: Segmented glass pill ("Tutto" | "Preferiti" | "Categorie")
 * Right: Sort/Filter trigger + Profile pill + "Cerca" pill
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinematicCatalogTopBar(
    sectionTitle: String,
    totalCount: Int,
    selectedCategory: String,
    favoritesOnly: Boolean,
    searchQuery: String,
    profileName: String?,
    filterState: CatalogFilterState,
    onSelectAll: () -> Unit,
    onSelectFavorites: () -> Unit,
    onOpenCategories: () -> Unit,
    onSwitchProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectSortOrder: (MediaSortOrder) -> Unit,
    onSelectYearFilter: (MediaYearFilter) -> Unit,
    onSelectRatingFilter: (MediaRatingFilter) -> Unit,
    onResetFilters: () -> Unit,
    topBarFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester,
    testTagPrefix: String
) {
    val tr = aetherStrings()
    val isAllActive = !favoritesOnly && selectedCategory.equals("Tutti", ignoreCase = true)
    val isCategoryFiltered = !favoritesOnly && !selectedCategory.equals("Tutti", ignoreCase = true)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isSingleRowWide = maxWidth >= 660.dp
        val isCompactTv = maxWidth in 660.dp..1040.dp

        val titleBlock: @Composable () -> Unit = {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = sectionTitle,
                    style = if (isCompactTv) {
                        MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
                    } else if (isSingleRowWide) {
                        MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp)
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 1
                )
                Text(
                    text = "$totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = AetherTextSecondary,
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1
                )
            }
        }

        val segmentedCapsule: @Composable () -> Unit = {
            val activeSegmentIdx = when {
                favoritesOnly -> 1
                isCategoryFiltered -> 2
                else -> 0
            }
            var focusedSegmentIdx by remember { mutableStateOf<Int?>(null) }
            val lensState = rememberLiquidGlassLensState(
                itemCount = 3,
                selectedIndex = activeSegmentIdx,
                focusedIndex = focusedSegmentIdx
            )
            val density = LocalDensity.current
            val pad = 3.5.dp
            val padPx = with(density) { pad.toPx() }
            val segmentActions = listOf(onSelectAll, onSelectFavorites, onOpenCategories)

            Box(
                modifier = Modifier
                    .padding(vertical = 3.dp)
                    .aetherLiquidGlassDragGesture(
                        key = segmentActions,
                        itemCount = 3,
                        lensState = lensState,
                        padHorizontalPx = padPx,
                        onSelectIndex = { idx ->
                            if (idx in segmentActions.indices) {
                                segmentActions[idx]()
                            }
                        }
                    )
            ) {
                // Translucent midnight-indigo segmented capsule track (matches Screenshot 6)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(50))
                        .background(AetherIosFloatingCapsuleBrush, RoundedCornerShape(50))
                        .border(1.dp, AetherIosSpecularBorderBrush, RoundedCornerShape(50))
                )
                // Sliding Electric-Indigo active pill with luminous rim
                Canvas(modifier = Modifier.matchParentSize()) {
                    if (lensState.hasInitialized) {
                        drawLiquidGlassLensBackdrop(
                            leftPx = lensState.lensLeft.value + padPx,
                            widthPx = lensState.lensWidth.value,
                            capsuleInsetY = padPx,
                            pop = lensState.lensPop.value,
                            stretchPx = lensState.stretchPx.value,
                            style = com.example.ui.components.LiquidPillStyle.ELECTRIC_INDIGO
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(pad),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cov0 = lensState.coverageFor(0)
                    val cov1 = lensState.coverageFor(1)
                    val cov2 = lensState.coverageFor(2)
                    val pop = lensState.lensPop.value
                    val isInteracting = lensState.isDragging || lensState.isPressed

                    val lensIsFocusedWhite = isInteracting || focusedSegmentIdx != null

                    SegmentedPillOption(
                        label = tr.all,
                        selected = isAllActive,
                        underLens = if (lensIsFocusedWhite) cov0 > 0.42f else isAllActive || cov0 > 0.55f,
                        focusedOnWhite = lensIsFocusedWhite && cov0 > 0.42f,
                        accentHighlight = false,
                        opticalScale = 1f + 0.03f * cov0 * pop,
                        compact = isSingleRowWide || !isSingleRowWide,
                        onFocusChanged = { f ->
                            if (f) focusedSegmentIdx = 0 else if (focusedSegmentIdx == 0) focusedSegmentIdx = null
                        },
                        onClick = {
                            lensState.triggerTapImpulse()
                            onSelectAll()
                        },
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                lensState.recordTabBounds(0, coords.positionInParent().x, coords.size.width.toFloat())
                            }
                            .focusRequester(topBarFocusRequester)
                            .focusProperties {
                                if (leftFocusRequester != FocusRequester.Default) left = leftFocusRequester
                                if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                            }
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    event.key == Key.DirectionLeft &&
                                    leftFocusRequester != FocusRequester.Default
                                ) {
                                    runCatching { leftFocusRequester.requestFocus() }
                                    true
                                } else false
                            }
                            .testTag("${testTagPrefix}_pill_all")
                    )
                    SegmentedPillOption(
                        label = tr.favorites,
                        selected = favoritesOnly,
                        underLens = if (lensIsFocusedWhite) cov1 > 0.42f else favoritesOnly || cov1 > 0.55f,
                        focusedOnWhite = lensIsFocusedWhite && cov1 > 0.42f,
                        accentHighlight = false,
                        opticalScale = 1f + 0.03f * cov1 * pop,
                        compact = isSingleRowWide || !isSingleRowWide,
                        onFocusChanged = { f ->
                            if (f) focusedSegmentIdx = 1 else if (focusedSegmentIdx == 1) focusedSegmentIdx = null
                        },
                        onClick = {
                            lensState.triggerTapImpulse()
                            onSelectFavorites()
                        },
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                lensState.recordTabBounds(1, coords.positionInParent().x, coords.size.width.toFloat())
                            }
                            .focusProperties {
                                if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                            }
                            .testTag("${testTagPrefix}_favorites_toggle")
                    )
                    SegmentedPillOption(
                        label = if (isCategoryFiltered) selectedCategory else tr.categories,
                        selected = isCategoryFiltered,
                        underLens = if (lensIsFocusedWhite) cov2 > 0.42f else isCategoryFiltered || cov2 > 0.55f,
                        focusedOnWhite = lensIsFocusedWhite && cov2 > 0.42f,
                        accentHighlight = false,
                        opticalScale = 1f + 0.03f * cov2 * pop,
                        compact = isSingleRowWide || !isSingleRowWide,
                        onFocusChanged = { f ->
                            if (f) focusedSegmentIdx = 2 else if (focusedSegmentIdx == 2) focusedSegmentIdx = null
                        },
                        onClick = {
                            lensState.triggerTapImpulse()
                            onOpenCategories()
                        },
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                lensState.recordTabBounds(2, coords.positionInParent().x, coords.size.width.toFloat())
                            }
                            .widthIn(max = if (isCompactTv || !isSingleRowWide) 128.dp else 160.dp)
                            .focusProperties {
                                if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                            }
                            .testTag("${testTagPrefix}_categories_button")
                    )
                }
                // Sliding Electric-Indigo luminous rim foreground
                Canvas(modifier = Modifier.matchParentSize()) {
                    if (lensState.hasInitialized) {
                        drawLiquidGlassLensForeground(
                            leftPx = lensState.lensLeft.value + padPx,
                            widthPx = lensState.lensWidth.value,
                            capsuleInsetY = padPx,
                            pop = lensState.lensPop.value,
                            stretchPx = lensState.stretchPx.value,
                            style = com.example.ui.components.LiquidPillStyle.ELECTRIC_INDIGO
                        )
                    }
                }
            }
        }

        val rightActions: @Composable () -> Unit = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isCompactTv) 6.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CatalogSortFilterSelector(
                    filterState = filterState,
                    onSelectSortOrder = onSelectSortOrder,
                    onSelectYearFilter = onSelectYearFilter,
                    onSelectRatingFilter = onSelectRatingFilter,
                    onReset = onResetFilters,
                    modifier = Modifier.focusProperties {
                        if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                    }
                )

                GlassActionPill(
                    icon = AetherIcons.profile,
                    label = "",
                    highlighted = false,
                    compact = true,
                    onClick = onSwitchProfile,
                    modifier = Modifier
                        .size(40.dp)
                        .focusProperties {
                            if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                        }
                        .testTag("${testTagPrefix}_sources_button")
                )

                GlassActionPill(
                    icon = if (searchQuery.isNotBlank()) AetherIcons.close else AetherIcons.search,
                    label = when {
                        searchQuery.isNotBlank() -> "\"$searchQuery\""
                        !isSingleRowWide -> ""
                        else -> tr.search
                    },
                    highlighted = searchQuery.isNotBlank(),
                    compact = true,
                    onClick = { if (searchQuery.isNotBlank()) onClearSearch() else onOpenSearch() },
                    modifier = Modifier
                        .widthIn(max = if (isCompactTv) 110.dp else 160.dp)
                        .focusProperties {
                            if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                        }
                        .testTag("${testTagPrefix}_search_button")
                )
            }
        }

        if (isSingleRowWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isCompactTv) 14.dp else 20.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompactTv) 8.dp else 10.dp)
            ) {
                titleBlock()
                segmentedCapsule()
                Spacer(modifier = Modifier.weight(1f))
                rightActions()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    titleBlock()
                    rightActions()
                }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    segmentedCapsule()
                }
            }
        }
    }
}

@Composable
private fun SegmentedPillOption(
    label: String,
    selected: Boolean,
    underLens: Boolean = selected,
    focusedOnWhite: Boolean = false,
    accentHighlight: Boolean = false,
    opticalScale: Float = 1f,
    onFocusChanged: (Boolean) -> Unit = {},
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = CatalogPillShape

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = opticalScale
                scaleY = opticalScale
            }
            .defaultMinSize(minWidth = 44.dp, minHeight = if (compact) 34.dp else 40.dp)
            .clip(shape)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.0.dp
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { focused ->
                    isFocused = focused
                    onFocusChanged(focused)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(
                horizontal = if (compact) 12.dp else 15.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = if (underLens || selected) FontWeight.Bold else FontWeight.SemiBold,
            color = when {
                focusedOnWhite -> com.example.ui.theme.AetherPillFocusedInk
                accentHighlight -> AetherTeal
                underLens || selected -> AetherWhite
                else -> AetherTextSecondary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "glass_action_pill_scale"
    )
    val shape = CatalogPillShape

    Row(
        modifier = modifier
            .defaultMinSize(
                minWidth = if (compact) 40.dp else 48.dp,
                minHeight = if (compact) 38.dp else 46.dp
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = shape,
                selected = highlighted,
                focused = focused,
                alpha = 0.94f,
                borderWidth = if (focused) 1.8.dp else 1.dp
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(
                horizontal = if (label.isNotBlank()) (if (compact) 11.dp else 14.dp) else 10.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { "Azione" },
            tint = when {
                focused -> com.example.ui.theme.AetherPillFocusedInk
                highlighted -> AetherWhite
                else -> AetherTeal
            },
            modifier = Modifier.size(15.dp)
        )
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * High-clarity cinematic Title Preview Stage showing:
 * - Official transparent TMDB title logo (with bold display typography fallback)
 * - Rounded metadata pill strip (★ gold rating, cyan release year, runtime/season label, genres)
 * - Crisp 2–3 line synopsis + optional cast/director line
 * - Framed visual preview artwork (16:9 TMDB backdrop or crisp 2:3 poster fallback) so EVERY
 *   highlighted title looks complete and polished on both TV and smartphone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinematicHeroMetadataBlock(
    hero: CinematicHeroContent,
    isCompact: Boolean,
    onOpenPreview: (() -> Unit)? = null,
    tightVertical: Boolean = false,
    extraCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    var logoLoadFailed by remember(hero.officialLogoUrl) { mutableStateOf(false) }
    val previewCardShape = RoundedCornerShape(20.dp)
    val previewThumbShape = RoundedCornerShape(14.dp)

    if (isCompact) {
        // Smartphone compact showcase card: crisp 2:3 poster preview + rich metadata + tap-to-open
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .clip(previewCardShape)
                .background(AetherSurface.copy(alpha = 0.88f), previewCardShape)
                .border(0.85.dp, AetherGlassBorderSubtle, previewCardShape)
                .then(
                    if (onOpenPreview != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenPreview
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(12.dp)
                .testTag("hero_preview_stage"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val compactArtwork = hero.posterUrl.ifBlank { hero.backdropUrl }
            Box(
                modifier = Modifier
                    .width(78.dp)
                    .height(114.dp)
                    .clip(previewThumbShape)
                    .background(AetherSurfaceElevated, previewThumbShape)
                    .border(0.9.dp, AetherGlassBorder.copy(alpha = 0.6f), previewThumbShape),
                contentAlignment = Alignment.Center
            ) {
                if (compactArtwork.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(compactArtwork, 240, 360),
                        contentDescription = hero.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = AetherIcons.movies(false),
                        contentDescription = null,
                        tint = AetherTeal.copy(alpha = 0.7f),
                        modifier = Modifier.size(28.dp)
                    )
                }
                if (hero.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(AetherVoid.copy(alpha = 0.82f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AetherIcons.favorites(true),
                            contentDescription = "Preferito",
                            tint = AetherLiveRed,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Crossfade(
                    targetState = Triple(hero.title, hero.officialLogoUrl, logoLoadFailed),
                    animationSpec = tween(durationMillis = 180),
                    label = "hero_logo_title_compact"
                ) { (title, logoUrl, failed) ->
                    if (logoUrl.isNotBlank() && !failed) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(logoUrl, 480, 160),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            onError = { logoLoadFailed = true },
                            modifier = Modifier
                                .widthIn(max = 185.dp)
                                .heightIn(min = 26.dp, max = 42.dp)
                                .testTag("hero_tmdb_logo")
                        )
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 22.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("hero_fallback_title")
                        )
                    }
                }

                HeroPreviewMetadataPills(hero = hero, compact = true)

                if (hero.plot.isNotBlank()) {
                    Text(
                        text = hero.plot,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = AetherTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onOpenPreview != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(CatalogPillShape)
                            .background(AetherIndigo, CatalogPillShape)
                            .padding(horizontal = 11.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = AetherIcons.play,
                            contentDescription = null,
                            tint = AetherWhite,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Apri dettagli",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    } else {
        // TV / Tablet pure full-bleed cinematic metadata stage (no duplicate framed box over wallpaper)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 20.dp,
                    vertical = when {
                        extraCompact -> 0.dp
                        tightVertical -> 1.dp
                        else -> 4.dp
                    }
                )
                .widthIn(max = 620.dp)
                .testTag("hero_preview_stage"),
            verticalArrangement = Arrangement.spacedBy(
                when {
                    extraCompact -> 2.dp
                    tightVertical -> 4.dp
                    else -> 5.dp
                }
            )
        ) {
            if (hero.sourceLine.isNotBlank() && !extraCompact) {
                Text(
                    text = hero.sourceLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (tightVertical) 11.sp else 12.sp,
                        letterSpacing = 0.4.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = AetherTeal.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Crossfade(
                targetState = Triple(hero.title, hero.officialLogoUrl, logoLoadFailed),
                animationSpec = tween(durationMillis = 180),
                label = "hero_logo_title_crossfade"
            ) { (title, logoUrl, failed) ->
                if (logoUrl.isNotBlank() && !failed) {
                    val logoRequest = rememberBoundedImageRequest(
                        url = logoUrl,
                        widthPx = 640,
                        heightPx = 220
                    )
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        onError = { logoLoadFailed = true },
                        modifier = Modifier
                            .widthIn(max = if (extraCompact) 220.dp else if (tightVertical) 260.dp else 300.dp)
                            .heightIn(
                                min = 24.dp,
                                max = when {
                                    extraCompact -> 36.dp
                                    tightVertical -> 46.dp
                                    else -> 58.dp
                                }
                            )
                            .testTag("hero_tmdb_logo")
                    )
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = when {
                                extraCompact -> 21.sp
                                tightVertical -> 24.sp
                                else -> 28.sp
                            },
                            lineHeight = when {
                                extraCompact -> 24.sp
                                tightVertical -> 28.sp
                                else -> 33.sp
                            }
                        ),
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hero_fallback_title")
                    )
                }
            }

            HeroPreviewMetadataPills(hero = hero, compact = tightVertical || extraCompact)

            if (hero.plot.isNotBlank()) {
                Text(
                    text = hero.plot,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = if (tightVertical || extraCompact) 12.5.sp else 13.5.sp,
                        lineHeight = if (tightVertical || extraCompact) 16.sp else 18.5.sp
                    ),
                    color = AetherTextPrimary.copy(alpha = 0.88f),
                    maxLines = if (extraCompact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hero.castLine.isNotBlank() && !extraCompact) {
                Text(
                    text = hero.castLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroPreviewMetadataPills(
    hero: CinematicHeroContent,
    compact: Boolean
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (hero.rating > 0.0) {
            Row(
                modifier = Modifier
                    .clip(CatalogPillShape)
                    .background(Color(0xD93B2D14), CatalogPillShape)
                    .border(0.85.dp, AetherStarGold.copy(alpha = 0.62f), CatalogPillShape)
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 3.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.5.dp)
            ) {
                Icon(
                    imageVector = AetherIcons.star,
                    contentDescription = null,
                    tint = AetherStarGold,
                    modifier = Modifier.size(if (compact) 11.dp else 13.dp)
                )
                Text(
                    text = String.format(Locale.ITALIAN, "%.1f", hero.rating),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 11.sp else 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherStarGold
                )
            }
        }
        if (hero.releaseYear.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(CatalogPillShape)
                    .background(Color(0xD90E344A), CatalogPillShape)
                    .border(0.85.dp, AetherTeal.copy(alpha = 0.50f), CatalogPillShape)
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = hero.releaseYear,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 11.sp else 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherTeal
                )
            }
        }
        if (hero.runtimeLabel.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(CatalogPillShape)
                    .background(Color(0xE625205C), CatalogPillShape)
                    .border(0.85.dp, Color(0x528A80FF), CatalogPillShape)
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = hero.runtimeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 11.sp else 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite
                )
            }
        }
        if (hero.genreOrCategory.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(CatalogPillShape)
                    .background(Color(0xE625205C), CatalogPillShape)
                    .border(0.85.dp, Color(0x528A80FF), CatalogPillShape)
                    .padding(horizontal = if (compact) 9.dp else 11.dp, vertical = 3.5.dp)
            ) {
                Text(
                    text = hero.genreOrCategory,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 11.sp else 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean cinematic poster card (`aspectRatio(0.68f)`, rounded corners, stable constant layout width
 * to guarantee zero LazyRow layout thrashing/crashes during rapid scrolling, GPU-only focus zoom,
 * and Aether's dynamic player-gradient focus outline).
 */
private val CatalogPillShape = RoundedCornerShape(50)
private val PosterCardShape = RoundedCornerShape(16.dp)
private val PosterBadgeShape = RoundedCornerShape(50)
private val ContinueCardShape = RoundedCornerShape(16.dp)
private val PosterScrimBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.Transparent,
        0.54f to Color.Transparent,
        0.82f to AetherVoid.copy(alpha = 0.68f),
        1.0f to AetherVoid.copy(alpha = 0.94f)
    )
)
private val ContinueCardScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, AetherVoid.copy(alpha = 0.52f), AetherVoid.copy(alpha = 0.94f))
)
private val PosterScaleSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 1300f
)

private val ExpandedCardScrimBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to AetherVoid.copy(alpha = 0.16f),
        0.42f to Color.Transparent,
        0.72f to AetherVoid.copy(alpha = 0.72f),
        1.0f to AetherVoid.copy(alpha = 0.94f)
    )
)

/**
 * Dynamic cinematic poster card that smoothly expands into a widescreen 16:9 showcase on remote
 * focus, revealing the official TMDB wallpaper backdrop and official TMDB title logo while keeping
 * rapid D-Pad hold-scrolling silky smooth via a short settle debounce and anti-clipping
 * [BringIntoViewRequester].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CinematicPosterCard(
    title: String,
    posterUrl: String,
    sourceBadge: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 122.dp,
    cardHeight: Dp = cardWidth / 0.68f,
    backdropUrl: String = "",
    officialLogoUrl: String = "",
    subtitle: String = "",
    rating: Double = 0.0,
    expandOnFocus: Boolean = true
) {
    var focused by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var logoLoadFailed by remember(officialLogoUrl) { mutableStateOf(false) }

    val expandedWidth = remember(cardWidth, cardHeight) {
        (cardHeight * 1.66f).coerceAtLeast(cardWidth * 1.72f)
    }

    // 210ms settle debounce ensures rapid D-Pad scrubbing across shelves never triggers mid-scroll
    // LazyRow width reflow, while smoothly expanding into the 16:9 TMDB card once focus settles.
    LaunchedEffect(focused, expandOnFocus) {
        if (focused && expandOnFocus) {
            delay(210L)
            isExpanded = true
        } else {
            isExpanded = false
        }
    }

    val expandProgress = remember { Animatable(0f) }
    LaunchedEffect(isExpanded) {
        expandProgress.animateTo(
            targetValue = if (isExpanded) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (isExpanded) 140 else 100,
                easing = FastOutSlowInEasing
            )
        )
    }

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    LaunchedEffect(isExpanded, expandedWidth, cardHeight) {
        if (!isExpanded) return@LaunchedEffect
        val targetWidthPx = with(density) { expandedWidth.toPx() }
        val heightPx = with(density) { cardHeight.toPx() }
        val marginPx = with(density) { 28.dp.toPx() }
        val targetRect = Rect(
            left = -marginPx,
            top = 0f,
            right = targetWidthPx + marginPx,
            bottom = heightPx
        )
        // Wait once for the expansion to nearly settle so LazyRow aligns cleanly without scroll fighting
        snapshotFlow { expandProgress.value }.first { it >= 0.85f }
        withFrameNanos { }
        runCatching { bringIntoViewRequester.bringIntoView(targetRect) }
    }

    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.045f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 680f
        ),
        label = "poster_focus_scale"
    )

    val progress = expandProgress.value
    val currentWidth = lerp(cardWidth, expandedWidth, progress)

    Box(
        modifier = modifier
            .zIndex(if (focused) 2f else 0f)
            .bringIntoViewRequester(bringIntoViewRequester)
            .width(currentWidth)
            .height(cardHeight)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(PosterCardShape)
            .background(AetherSurfaceElevated, PosterCardShape)
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = PosterCardShape,
                borderWidth = 2.4.dp,
                restingBorderColor = AetherGlassBorderSubtle,
                restingBorderWidth = 0.85.dp
            )
            .onFocusChanged { state ->
                val isNowFocused = state.isFocused || state.hasFocus
                if (isNowFocused != focused) {
                    focused = isNowFocused
                    if (isNowFocused) onFocused()
                }
            }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            onClick()
                            true
                        }
                        Key.Menu, Key.Bookmark -> {
                            onLongClick()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        // Layer 0: Bounded vertical poster artwork with immediate lightweight vector fallback on empty/error
        AetherAsyncImage(
            url = posterUrl,
            contentDescription = title,
            widthPx = 220,
            heightPx = 330,
            fallbackIcon = AetherIcons.movies(true),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            fallbackContent = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(AetherSurfaceElevated, AetherNight)
                            )
                        )
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = AetherIcons.movies(true),
                        contentDescription = null,
                        tint = AetherTeal.copy(alpha = 0.65f),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        )

        // Layer 1: Smooth widescreen TMDB wallpaper backdrop crossfade when expanded on focus
        if (progress > 0.02f && backdropUrl.isNotBlank()) {
            val backdropAlpha = ((progress - 0.04f) / 0.70f).coerceIn(0f, 1f)
            val backdropRequest = rememberBoundedImageRequest(url = backdropUrl, widthPx = 480, heightPx = 270)
            AsyncImage(
                model = backdropRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backdropAlpha }
                    .testTag("poster_card_tmdb_backdrop")
            )
        }

        // Layer 2: Clean readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (focused || progress > 0.2f) ExpandedCardScrimBrush else PosterScrimBrush)
        )

        // Top-start compact rating badge pill
        if (rating > 0.0) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .clip(PosterBadgeShape)
                    .background(AetherVoid.copy(alpha = 0.82f), PosterBadgeShape)
                    .border(0.75.dp, AetherStarGold.copy(alpha = 0.45f), PosterBadgeShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = AetherIcons.star,
                    contentDescription = null,
                    tint = AetherStarGold,
                    modifier = Modifier.size(10.dp)
                )
                Text(
                    text = String.format(Locale.ITALIAN, "%.1f", rating),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherStarGold
                )
            }
        }

        // Top-end circular favorite indicator
        if (isFavorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(AetherVoid.copy(alpha = 0.80f), CircleShape)
                    .border(0.85.dp, AetherGlassBorderSubtle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AetherIcons.favorites(true),
                    contentDescription = "Preferito",
                    tint = AetherLiveRed,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        // Bottom overlay:
        // - Expanded widescreen card: Official TMDB logo (or crisp bold fallback title) + metadata + Play pill
        // - Focused (pre-expansion): compact title + metadata
        // - Resting portrait card: compact source badge
        if (progress > 0.35f) {
            val contentAlpha = ((progress - 0.35f) / 0.45f).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = contentAlpha }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (officialLogoUrl.isNotBlank() && !logoLoadFailed) {
                        val logoRequest = rememberBoundedImageRequest(
                            url = officialLogoUrl,
                            widthPx = 380,
                            heightPx = 120
                        )
                        AsyncImage(
                            model = logoRequest,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomStart,
                            onError = { logoLoadFailed = true },
                            modifier = Modifier
                                .widthIn(max = 180.dp)
                                .heightIn(min = 20.dp, max = 44.dp)
                                .testTag("poster_card_tmdb_logo")
                        )
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 17.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val metaLine = subtitle.ifBlank { sourceBadge }
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = AetherTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(AetherIndigo.copy(alpha = 0.92f), CircleShape)
                        .border(1.dp, AetherWhite.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AetherIcons.play,
                        contentDescription = null,
                        tint = AetherWhite,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else if (focused) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val metaLine = subtitle.ifBlank { sourceBadge }
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Medium,
                        color = AetherTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else if (sourceBadge.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp)
                    .clip(PosterBadgeShape)
                    .background(AetherVoid.copy(alpha = 0.78f), PosterBadgeShape)
                    .border(0.75.dp, AetherGlassBorder.copy(alpha = 0.50f), PosterBadgeShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = sourceBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Formats a playback position/duration into clean Italian clock notation (e.g. "24:15" or "1h 12m").
 */
fun formatWatchTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatWatchProgressSummary(item: WatchHistoryItem): String {
    if (item.contentType == MediaContentType.LIVE) return "Canale Live"
    val pos = item.positionMs.coerceAtLeast(0L)
    val dur = item.durationMs.coerceAtLeast(0L)
    return when {
        dur > 0L && pos > 0L -> {
            val remainingMin = ((dur - pos).coerceAtLeast(0L) / 60_000L)
            val remainingText = if (remainingMin >= 60L) {
                "-${remainingMin / 60L}h ${remainingMin % 60L}m"
            } else {
                "-${remainingMin.coerceAtLeast(1L)}m"
            }
            "${formatWatchTimestamp(pos)} · $remainingText"
        }
        pos > 0L -> "Riprendi da ${formatWatchTimestamp(pos)}"
        else -> "Iniziato · Riprendi"
    }
}

/**
 * Widescreen Continue-Watching card displayed in the prominent "Visti di recente"
 * carousel at the top of Movies and TV Series catalogs.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueWatchingHistoryCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
    cardWidth: Dp = 248.dp
) {
    var focused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (focused) 1.045f else 1.0f,
        animationSpec = PosterScaleSpring,
        label = "continue_watching_scale"
    )
    val progressFraction = if (item.durationMs > 0L) {
        item.progressFraction.coerceIn(0.03f, 1f)
    } else if (item.positionMs > 0L) {
        0.08f
    } else {
        0.04f
    }

    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(16f / 9.4f)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(ContinueCardShape)
            .background(AetherSurfaceElevated, ContinueCardShape)
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = ContinueCardShape,
                borderWidth = 2.4.dp,
                restingBorderColor = AetherGlassBorderSubtle,
                restingBorderWidth = 0.85.dp
            )
            .onFocusChanged { state ->
                val isNowFocused = state.isFocused || state.hasFocus
                if (isNowFocused != focused) {
                    focused = isNowFocused
                    if (isNowFocused) onFocused()
                }
            }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else false
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        AetherAsyncImage(
            url = item.posterUrl,
            contentDescription = item.title,
            widthPx = 480,
            heightPx = 280,
            fallbackIcon = when (item.contentType) {
                MediaContentType.LIVE -> AetherIcons.liveTv(true)
                MediaContentType.EPISODE -> AetherIcons.series(true)
                MediaContentType.VOD -> AetherIcons.movies(true)
            },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(AetherSurfaceElevated, AetherNight))),
            fallbackIconSize = 32.dp
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ContinueCardScrimBrush)
        )

        // Top-left play badge + saved time pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xD60B0F20), RoundedCornerShape(50))
                    .border(0.75.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = formatWatchProgressSummary(item),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = AetherTeal,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (focused) Color.White else Color(0xD60D1226), CircleShape)
                    .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AetherIcons.play,
                    contentDescription = "Riprendi ${item.title}",
                    tint = if (focused) Color(0xFF0A0D1C) else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Bottom title + subtitle + progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(AetherWavyProgressGradient)
                )
            }
        }
    }
}
