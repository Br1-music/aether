package com.example.ui.components

import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridPrefetchStrategy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.aetherLiquidGlassPill
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/**
 * Standard overscan / prefetch window (5 items beyond the visible viewport) for
 * virtualized channel, VOD, and series Compose lists and grids.
 */
const val AETHER_VIRTUAL_OVERSCAN_ITEMS = 5

/**
 * Virtualized [LazyListState] configured with a bounded 5-item prefetch/overscan strategy
 * so only visible items plus a small 5-item buffer are composed/prefetched at any time.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberAetherLazyListState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
    overscanItemCount: Int = AETHER_VIRTUAL_OVERSCAN_ITEMS
): LazyListState {
    val prefetchStrategy = remember(overscanItemCount) {
        LazyListPrefetchStrategy(nestedPrefetchItemCount = overscanItemCount)
    }
    return rememberLazyListState(
        initialFirstVisibleItemIndex = initialFirstVisibleItemIndex,
        initialFirstVisibleItemScrollOffset = initialFirstVisibleItemScrollOffset,
        prefetchStrategy = prefetchStrategy
    )
}

/**
 * Virtualized [LazyGridState] configured with a bounded 5-item prefetch/overscan strategy
 * so massive VOD/series/channel grids never compose off-screen subtrees eagerly.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberAetherLazyGridState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
    overscanItemCount: Int = AETHER_VIRTUAL_OVERSCAN_ITEMS
): LazyGridState {
    val prefetchStrategy = remember(overscanItemCount) {
        LazyGridPrefetchStrategy(nestedPrefetchItemCount = overscanItemCount)
    }
    return rememberLazyGridState(
        initialFirstVisibleItemIndex = initialFirstVisibleItemIndex,
        initialFirstVisibleItemScrollOffset = initialFirstVisibleItemScrollOffset,
        prefetchStrategy = prefetchStrategy
    )
}

/**
 * Bounded LRU cache of remote image URLs that failed to load in the current session.
 * Prevents Coil from repeatedly retrying dead IPTV logos/posters on fast scroll and
 * renders the lightweight vector fallback immediately.
 */
object AetherFailedImageCache {
    private val failedUrls = LruCache<String, Boolean>(512)

    fun hasFailed(url: String): Boolean {
        if (url.isBlank()) return true
        return synchronized(failedUrls) { failedUrls.get(url) == true }
    }

    fun markFailed(url: String) {
        if (url.isBlank()) return
        synchronized(failedUrls) { failedUrls.put(url, true) }
    }

    fun clear() {
        synchronized(failedUrls) { failedUrls.evictAll() }
    }
}

/**
 * Shared animation specs for smooth item insertion, removal, and reordering
 * tuned to stay fluid on low-powered Android TV & Fire TV GPUs.
 */
object AetherLazyAnimations {
    val itemFadeInSpec = tween<Float>(
        durationMillis = 80,
        easing = FastOutSlowInEasing
    )
    val itemPlacementSpec = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh,
        visibilityThreshold = IntOffset.VisibilityThreshold
    )
    val itemFadeOutSpec = tween<Float>(
        durationMillis = 60,
        easing = FastOutSlowInEasing
    )
}

/**
 * Triggers incremental page loads for a [LazyGridState] when the user scrolls
 * or D-Pad navigates within [prefetchBuffer] items of the currently loaded tail.
 *
 * Uses [snapshotFlow] inside [LaunchedEffect] so scroll position reads never
 * trigger recomposition of the grid itself.
 */
@Composable
fun LazyGridPaginationEffect(
    gridState: LazyGridState,
    loadedCount: Int,
    totalCount: Int,
    prefetchBuffer: Int = 12,
    onLoadMore: () -> Unit
) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(gridState, loadedCount, totalCount) {
        if (loadedCount <= 0 || loadedCount >= totalCount) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= (loadedCount - prefetchBuffer).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                currentOnLoadMore()
            }
    }
}

/**
 * Triggers incremental page loads for a [LazyListState] when the user scrolls
 * or D-Pad navigates within [prefetchBuffer] items of the currently loaded tail.
 */
@Composable
fun LazyListPaginationEffect(
    listState: LazyListState,
    loadedCount: Int,
    totalCount: Int,
    prefetchBuffer: Int = 10,
    onLoadMore: () -> Unit
) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState, loadedCount, totalCount) {
        if (loadedCount <= 0 || loadedCount >= totalCount) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= (loadedCount - prefetchBuffer).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                currentOnLoadMore()
            }
    }
}

/**
 * Zero-overhead pass-through retained for API compatibility.
 * Avoiding per-item `Modifier.composed` subcompositions and `Animatable` coroutines
 * keeps rapid scrolling and TV D-Pad navigation instant and stutter-free.
 */
fun Modifier.smoothLazyItemReveal(
    key: Any,
    skipAnimation: Boolean = false
): Modifier = this

/**
 * Builds a remembered, size-bounded, asynchronously decoded Coil [ImageRequest] so huge remote
 * IPTV posters and logos are fetched on [Dispatchers.IO] and downsampled/decoded off the main
 * thread on [Dispatchers.Default] (RGB_565 + Precision.INEXACT), preventing bitmap memory spikes
 * and scroll stutters on smartphones and low-RAM Android TVs.
 */
@Composable
fun rememberBoundedImageRequest(
    url: String,
    widthPx: Int,
    heightPx: Int,
    allowRgb565: Boolean = true
): ImageRequest {
    val context = LocalContext.current
    return remember(context, url, widthPx, heightPx, allowRgb565) {
        ImageRequest.Builder(context)
            .data(url)
            .size(widthPx, heightPx)
            .precision(Precision.INEXACT)
            .allowRgb565(allowRgb565)
            .fetcherDispatcher(Dispatchers.IO)
            .decoderDispatcher(Dispatchers.Default)
            .crossfade(false)
            .build()
    }
}

/**
 * Lazy, asynchronously decoded IPTV logo/poster image with an immediate lightweight Compose
 * vector icon fallback whenever [url] is blank, previously failed, or encounters a decode/network
 * error. Guarantees cards never render empty/broken placeholders and never block the main thread.
 */
@Composable
fun AetherAsyncImage(
    url: String,
    contentDescription: String?,
    widthPx: Int,
    heightPx: Int,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier.fillMaxSize(),
    contentScale: ContentScale = ContentScale.Crop,
    fallbackTint: Color = AetherTeal.copy(alpha = 0.72f),
    fallbackIconSize: Dp = 26.dp,
    fallbackContent: (@Composable () -> Unit)? = null
) {
    val trimmedUrl = remember(url) { url.trim() }
    var loadFailed by remember(trimmedUrl) {
        mutableStateOf(trimmedUrl.isBlank() || AetherFailedImageCache.hasFailed(trimmedUrl))
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (loadFailed) {
            if (fallbackContent != null) {
                fallbackContent()
            } else {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = contentDescription,
                    tint = fallbackTint,
                    modifier = Modifier.size(fallbackIconSize)
                )
            }
        } else {
            val request = rememberBoundedImageRequest(trimmedUrl, widthPx, heightPx)
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                onError = {
                    AetherFailedImageCache.markFailed(trimmedUrl)
                    loadFailed = true
                },
                modifier = imageModifier
            )
        }
    }
}

/**
 * Clean translucent glass pagination footer for lazy grids and lists.
 * Displays current loaded progress, a subtle teal spinner when more items are pending,
 * and a D-Pad-focusable fallback button to load the next page explicitly.
 */
@Composable
fun LazyPaginationFooter(
    loadedCount: Int,
    totalCount: Int,
    itemLabel: String,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMore = loadedCount < totalCount
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 12.dp)
            .testTag("lazy_pagination_footer"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (hasMore) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AetherCircularWavyProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = AetherTeal,
                    strokeWidth = 2.dp,
                    amplitude = 1.dp,
                    waveCount = 6
                )
                Text(
                    text = "Caricati $loadedCount di $totalCount $itemLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextSecondary
                )
            }
            AetherTvOutlinedButton(
                onClick = onLoadMore,
                modifier = Modifier.testTag("lazy_load_more_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = AetherTeal,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Carica altri",
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (totalCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AetherGlassPanel)
                    .border(1.dp, AetherGlassBorder, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Tutti i $totalCount $itemLabel caricati",
                    style = MaterialTheme.typography.labelMedium,
                    color = AetherTextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

/**
 * Floating D-Pad-accessible pill to smoothly animate back to the top of long
 * channel/VOD/series lists without manually holding D-Pad UP.
 */
@Composable
fun ScrollToTopPill(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(160)) { it / 2 },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .aetherLiquidGlassPill(
                    shape = shape,
                    selected = true,
                    focused = isFocused
                )
                .dpadActivatable(
                    onActivate = onClick,
                    onFocusChange = { isFocused = it }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = AetherTeal),
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("scroll_to_top_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Torna in cima",
                tint = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTeal,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Torna su",
                style = MaterialTheme.typography.labelLarge,
                color = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
