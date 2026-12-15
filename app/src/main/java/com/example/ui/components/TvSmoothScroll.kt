package com.example.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import kotlin.math.abs

/**
 * Silky-smooth pivot-based [BringIntoViewSpec] for Android TV & mobile LazyLists / LazyRows.
 *
 * Eliminates the jerky "camminoso" double-scroll caused by launching manual `animateScrollToItem`
 * calls inside `onFocusChanged` that fight Compose's built-in focus bring-into-view system.
 * Instead, Compose itself drives ONE unified critically-damped spring scroll that smoothly
 * anchors the focused card/row around [pivotFraction] of the viewport.
 */
@OptIn(ExperimentalFoundationApi::class)
class TvPivotBringIntoViewSpec(
    private val pivotFraction: Float = 0.24f,
    private val parentFraction: Float = 0.0f
) : BringIntoViewSpec {

    override val scrollAnimationSpec: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1250f
    )

    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        if (containerSize <= 0f) return 0f
        val leadingSpace = pivotFraction * containerSize
        val targetOffset = if (size < containerSize) {
            (leadingSpace + parentFraction * (containerSize - size))
                .coerceIn(0f, (containerSize - size).coerceAtLeast(0f))
        } else {
            0f
        }
        val delta = offset - targetOffset
        return if (abs(delta) < 2f) 0f else delta
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberTvPivotBringIntoViewSpec(
    pivotFraction: Float = 0.24f
): BringIntoViewSpec = remember(pivotFraction) {
    TvPivotBringIntoViewSpec(pivotFraction = pivotFraction)
}

/**
 * Wraps a scrollable list or row so D-Pad focus movement glides with a single smooth spring
 * animation instead of abrupt jumps or fighting scroll coroutines.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvSmoothScrollContainer(
    pivotFraction: Float = 0.24f,
    content: @Composable () -> Unit
) {
    val spec = rememberTvPivotBringIntoViewSpec(pivotFraction = pivotFraction)
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides spec,
        content = content
    )
}

/**
 * Disables Compose's child-level focus BringIntoView scrolling on an outer vertical [LazyColumn]
 * of shelves so explicit shelf-header-aligned scrolling (`animateScrollToItem(shelfIndex, 0)`)
 * keeps every shelf title 100% visible below the hero and completely hides previous shelves above.
 * Touch / pointer scrolling remains completely unaffected.
 */
@OptIn(ExperimentalFoundationApi::class)
private object NoOpBringIntoViewSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvShelfAlignedScrollContainer(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides NoOpBringIntoViewSpec,
        content = content
    )
}

