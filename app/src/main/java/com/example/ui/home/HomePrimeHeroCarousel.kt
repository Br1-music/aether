package com.example.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.Channel
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherFrostedLogoPlate
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherHeroStageBg
import com.example.ui.theme.AetherHeroStageBgDeep
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIosSpecularBorderBrush
import com.example.ui.theme.AetherLiveBadgeBg
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import java.util.Locale
import kotlinx.coroutines.delay

private val IosHeroShape = RoundedCornerShape(22.dp)
private val IosHeroPillShape = RoundedCornerShape(50)
private val IosHeroBadgeShape = RoundedCornerShape(50)
private val IosHeroLogoPlateShape = RoundedCornerShape(18.dp)
private val IosHeroLiveStageGradient = Brush.verticalGradient(
    colors = listOf(AetherHeroStageBg, AetherHeroStageBgDeep)
)

/**
 * Authentic iOS / Apple TV+ Editorial Hero Carousel:
 * - Large `26.dp` rounded Liquid Glass hero stage card with specular top highlight rim
 * - Crisp bold display title (or TMDB official logo) anchored cleanly at bottom-left
 * - High-contrast white pill badge (`NUOVO` / `FILM` / `SERIE` / `IN DIRETTA`) + electric-cyan subtitle
 *   directly BELOW the hero card, paired with centered iOS capsule pagination dots
 * - Full continuous auto-advance (7.5s) + rock-solid D-Pad Left/Right manual scrolling & full visibility on focus
 */
@Composable
fun HomePrimeHeroCarousel(
    items: List<HomeFeaturedCarouselItem>,
    heroTmdbCache: Map<String, TmdbEnrichedDetails>,
    isWide: Boolean,
    horizontalPad: Dp,
    onPlayChannel: (Channel) -> Unit,
    onOpenMovie: (VodMovie) -> Unit,
    onOpenSeries: (TvSeries) -> Unit,
    onToggleChannelFavorite: (Channel) -> Unit,
    onToggleMovieFavorite: (VodMovie) -> Unit,
    onToggleSeriesFavorite: (TvSeries) -> Unit,
    onOpenAllChannels: () -> Unit,
    onRequestHeroMovieTmdb: (VodMovie) -> Unit,
    onRequestHeroSeriesTmdb: (TvSeries) -> Unit,
    onRequestHeroLiveProgramTmdb: (String) -> Unit = {},
    firstItemFocusRequester: FocusRequester,
    leftFocusRequester: FocusRequester,
    upFocusRequester: FocusRequester = FocusRequester.Default,
    downFocusRequester: FocusRequester = FocusRequester.Default,
    onHeroFocused: () -> Unit = {}
) {
    val slides = remember(items) { items.take(10) }
    if (slides.isEmpty()) return

    var currentIndex by remember(slides.size) { mutableIntStateOf(0) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var manualInteractionTick by remember { mutableIntStateOf(0) }

    val heroInteractionSource = remember { MutableInteractionSource() }
    val isHeroFocused by heroInteractionSource.collectIsFocusedAsState()

    val safeIndex = currentIndex.coerceIn(0, slides.lastIndex)
    val activeItem = slides[safeIndex]

    fun goNext(userInitiated: Boolean = false) {
        if (slides.size <= 1) return
        slideDirection = 1
        currentIndex = (safeIndex + 1) % slides.size
        if (userInitiated) manualInteractionTick++
    }

    fun goPrev(userInitiated: Boolean = false) {
        if (slides.size <= 1) return
        slideDirection = -1
        currentIndex = if (safeIndex == 0) slides.lastIndex else safeIndex - 1
        if (userInitiated) manualInteractionTick++
    }

    fun openActiveSlide() {
        when (activeItem) {
            is HomeFeaturedCarouselItem.LiveChannel -> onPlayChannel(activeItem.model.channel)
            is HomeFeaturedCarouselItem.Movie -> onOpenMovie(activeItem.movie)
            is HomeFeaturedCarouselItem.Series -> onOpenSeries(activeItem.series)
        }
    }

    fun toggleFavoriteActiveSlide() {
        when (activeItem) {
            is HomeFeaturedCarouselItem.LiveChannel -> onToggleChannelFavorite(activeItem.model.channel)
            is HomeFeaturedCarouselItem.Movie -> onToggleMovieFavorite(activeItem.movie)
            is HomeFeaturedCarouselItem.Series -> onToggleSeriesFavorite(activeItem.series)
        }
    }

    // Request TMDB backdrop & official logo for the active slide, next slide, and leading live programs
    LaunchedEffect(activeItem.id, slides.size) {
        when (activeItem) {
            is HomeFeaturedCarouselItem.Movie -> onRequestHeroMovieTmdb(activeItem.movie)
            is HomeFeaturedCarouselItem.Series -> onRequestHeroSeriesTmdb(activeItem.series)
            is HomeFeaturedCarouselItem.LiveChannel -> {
                activeItem.model.program?.title?.takeIf { it.isNotBlank() }?.let(onRequestHeroLiveProgramTmdb)
            }
        }
        val nextItem = slides.getOrNull((safeIndex + 1) % slides.size)
        if (nextItem != null && nextItem.id != activeItem.id) {
            when (nextItem) {
                is HomeFeaturedCarouselItem.Movie -> onRequestHeroMovieTmdb(nextItem.movie)
                is HomeFeaturedCarouselItem.Series -> onRequestHeroSeriesTmdb(nextItem.series)
                is HomeFeaturedCarouselItem.LiveChannel -> {
                    nextItem.model.program?.title?.takeIf { it.isNotBlank() }?.let(onRequestHeroLiveProgramTmdb)
                }
            }
        }
    }

    // Continuous auto-advance every 7.5s (resets timer cleanly on manual D-Pad or tap navigation)
    LaunchedEffect(safeIndex, manualInteractionTick, slides.size) {
        if (slides.size > 1) {
            delay(7_500L)
            goNext(userInitiated = false)
        }
    }

    val heroHeight = if (isWide) 270.dp else 224.dp

    val activeTmdb = remember(activeItem, heroTmdbCache) {
        when (activeItem) {
            is HomeFeaturedCarouselItem.Movie -> heroTmdbCache["movie:${activeItem.movie.profileId}:${activeItem.movie.streamId}"]
            is HomeFeaturedCarouselItem.Series -> heroTmdbCache["tv:${activeItem.series.profileId}:${activeItem.series.seriesId}"]
            is HomeFeaturedCarouselItem.LiveChannel -> null
        }
    }

    val belowBadgeLabel = when (activeItem) {
        is HomeFeaturedCarouselItem.LiveChannel -> "IN ONDA"
        is HomeFeaturedCarouselItem.Movie -> "NUOVO"
        is HomeFeaturedCarouselItem.Series -> "SERIE"
    }

    val belowCyanTagline = when (activeItem) {
        is HomeFeaturedCarouselItem.LiveChannel -> buildString {
            append(activeItem.model.channel.name)
            if (activeItem.model.timeLabel.isNotBlank()) {
                append(" · ")
                append(activeItem.model.timeLabel)
            }
        }
        is HomeFeaturedCarouselItem.Movie -> {
            val year = activeTmdb?.releaseYear?.ifBlank { activeItem.releaseYear } ?: activeItem.releaseYear
            val genre = activeTmdb?.genres?.firstOrNull().orEmpty().ifBlank { activeItem.subtitle }
            listOf(year, genre).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Dal tuo catalogo" }
        }
        is HomeFeaturedCarouselItem.Series -> {
            val year = activeTmdb?.releaseYear?.ifBlank { activeItem.releaseYear } ?: activeItem.releaseYear
            val genre = activeTmdb?.genres?.firstOrNull().orEmpty().ifBlank { activeItem.subtitle }
            listOf(year, genre).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Dal tuo catalogo" }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad)
            .testTag("home_live_on_air_carousel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Large Rounded Liquid Glass Editorial Hero Card (Arrowless: Touch Swipe + TV D-Pad)
        val swipeThresholdPx = with(LocalDensity.current) { 52.dp.toPx() }
        val maxDragPx = with(LocalDensity.current) { 108.dp.toPx() }
        var rawDragOffsetPx by remember { mutableFloatStateOf(0f) }
        val animatedDragOffsetPx by animateFloatAsState(
            targetValue = rawDragOffsetPx,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "hero_swipe_offset"
        )
        val latestGoNext by rememberUpdatedState(newValue = { goNext(userInitiated = true) })
        val latestGoPrev by rememberUpdatedState(newValue = { goPrev(userInitiated = true) })

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .clip(IosHeroShape)
                .background(IosHeroLiveStageGradient, IosHeroShape)
                .aetherDynamicFocusBorder(
                    focused = isHeroFocused,
                    shape = IosHeroShape,
                    borderWidth = 2.4.dp,
                    restingBorderColor = Color(0x289B92FF),
                    restingBorderWidth = 0.85.dp
                )
                .then(
                    if (firstItemFocusRequester != FocusRequester.Default) {
                        Modifier.focusRequester(firstItemFocusRequester)
                    } else {
                        Modifier
                    }
                )
                .focusProperties {
                    if (upFocusRequester != FocusRequester.Default) up = upFocusRequester
                    if (downFocusRequester != FocusRequester.Default) down = downFocusRequester
                }
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onHeroFocused()
                    }
                }
                .onPreviewKeyEvent { event ->
                    when {
                        event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight -> {
                            if (slides.size > 1) {
                                goNext(userInitiated = true)
                                true
                            } else false
                        }
                        event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft -> {
                            if (slides.size > 1 && safeIndex > 0) {
                                goPrev(userInitiated = true)
                                true
                            } else if (leftFocusRequester != FocusRequester.Default) {
                                runCatching { leftFocusRequester.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        event.type == KeyEventType.KeyUp &&
                            (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                            openActiveSlide()
                            true
                        }
                        event.type == KeyEventType.KeyUp && event.key == Key.Menu -> {
                            toggleFavoriteActiveSlide()
                            true
                        }
                        else -> false
                    }
                }
                .pointerInput(slides.size) {
                    if (slides.size <= 1) return@pointerInput
                    var accumulatedDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            accumulatedDrag = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            accumulatedDrag += dragAmount
                            rawDragOffsetPx = (accumulatedDrag * 0.45f).coerceIn(-maxDragPx, maxDragPx)
                        },
                        onDragCancel = {
                            accumulatedDrag = 0f
                            rawDragOffsetPx = 0f
                        },
                        onDragEnd = {
                            val totalDrag = accumulatedDrag
                            accumulatedDrag = 0f
                            rawDragOffsetPx = 0f
                            if (totalDrag <= -swipeThresholdPx) {
                                latestGoNext()
                            } else if (totalDrag >= swipeThresholdPx) {
                                latestGoPrev()
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = heroInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = ::openActiveSlide
                )
        ) {
            AnimatedContent(
                targetState = safeIndex,
                transitionSpec = {
                    val dir = if (slideDirection >= 0) 1 else -1
                    (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { width ->
                            (width * 0.08f * dir).toInt()
                        }) togetherWith
                        (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { width ->
                                (-width * 0.06f * dir).toInt()
                            })
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = animatedDragOffsetPx
                    },
                label = "ios_hero_slide"
            ) { index ->
                val slideItem = slides.getOrNull(index) ?: activeItem
                IosHeroSlideSurface(
                    item = slideItem,
                    heroTmdbCache = heroTmdbCache,
                    isWide = isWide
                )
            }
        }

        // 2. Signature iOS Editorial Metadata Strip BELOW the Hero Card:
        //    [ NUOVO ]  Dal tuo catalogo (Electric Cyan)     ...     ◀ ▶ 1 / 10 (TV)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // High-contrast crisp white rounded pill badge (matches mockup)
                Box(
                    modifier = Modifier
                        .clip(IosHeroBadgeShape)
                        .background(AetherWhite, IosHeroBadgeShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = belowBadgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.6.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = AetherVoid,
                        maxLines = 1
                    )
                }

                // Electric Cyan accent tagline
                Text(
                    text = belowCyanTagline,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = AetherTeal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (slides.size > 1 && isWide) {
                Text(
                    text = "${safeIndex + 1} / ${slides.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (isHeroFocused) AetherTeal else AetherTextMuted
                )
            }
        }

        // 3. Clean Centered iOS Pagination Dots directly below metadata strip
        if (slides.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { idx, _ ->
                        val selected = idx == safeIndex
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 24.dp else 6.dp,
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            label = "ios_dot_width"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) AetherWhite else AetherTextMuted.copy(alpha = 0.52f),
                            animationSpec = tween(180),
                            label = "ios_dot_color"
                        )
                        Box(
                            modifier = Modifier
                                .width(dotWidth)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .focusProperties { canFocus = false }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        slideDirection = if (idx >= safeIndex) 1 else -1
                                        currentIndex = idx
                                        manualInteractionTick++
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IosHeroSlideSurface(
    item: HomeFeaturedCarouselItem,
    heroTmdbCache: Map<String, TmdbEnrichedDetails>,
    isWide: Boolean
) {
    val tmdb = remember(item, heroTmdbCache) {
        when (item) {
            is HomeFeaturedCarouselItem.Movie -> heroTmdbCache["movie:${item.movie.profileId}:${item.movie.streamId}"]
            is HomeFeaturedCarouselItem.Series -> heroTmdbCache["tv:${item.series.profileId}:${item.series.seriesId}"]
            is HomeFeaturedCarouselItem.LiveChannel -> {
                val progKey = item.model.program?.title?.trim()?.lowercase().orEmpty()
                if (progKey.length >= 3) heroTmdbCache["live_prog:$progKey"] else null
            }
        }
    }

    val backdropImageUrl = remember(item, tmdb) {
        when (item) {
            is HomeFeaturedCarouselItem.Movie ->
                tmdb?.backdropUrl?.takeIf { it.isNotBlank() }
                    ?: item.backdropUrl.ifBlank { item.posterUrl }
            is HomeFeaturedCarouselItem.Series ->
                tmdb?.backdropUrl?.takeIf { it.isNotBlank() }
                    ?: item.backdropUrl.ifBlank { item.posterUrl }
            is HomeFeaturedCarouselItem.LiveChannel ->
                tmdb?.backdropUrl?.takeIf { it.isNotBlank() }
                    ?: tmdb?.posterUrl?.takeIf { it.isNotBlank() }
                    ?: ""
        }
    }

    val officialLogoUrl = remember(item, tmdb) {
        when (item) {
            is HomeFeaturedCarouselItem.Movie -> tmdb?.officialLogoUrl?.ifBlank { item.officialLogoUrl }.orEmpty()
            is HomeFeaturedCarouselItem.Series -> tmdb?.officialLogoUrl?.ifBlank { item.officialLogoUrl }.orEmpty()
            is HomeFeaturedCarouselItem.LiveChannel -> tmdb?.officialLogoUrl.orEmpty()
        }
    }

    val heroZoom = remember(item.id) { Animatable(1.0f) }
    LaunchedEffect(item.id) {
        heroZoom.snapTo(1.0f)
        heroZoom.animateTo(
            targetValue = 1.06f,
            animationSpec = tween(durationMillis = 7200, easing = LinearOutSlowInEasing)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Background stage / TMDB artwork (for Movies, Series, AND Live TV programs!)
        if (item is HomeFeaturedCarouselItem.LiveChannel) {
            if (backdropImageUrl.isNotBlank()) {
                // Real TMDB widescreen imagery matching the currently airing TV program!
                AsyncImage(
                    model = rememberBoundedImageRequest(backdropImageUrl, 1280, 720),
                    contentDescription = item.model.program?.title ?: item.model.channel.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val z = heroZoom.value
                            scaleX = z
                            scaleY = z
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to AetherVoid.copy(alpha = 0.14f),
                                    0.46f to AetherVoid.copy(alpha = 0.32f),
                                    1.0f to AetherVoid.copy(alpha = 0.94f)
                                )
                            )
                        )
                )
                if (isWide) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.0f to AetherVoid.copy(alpha = 0.78f),
                                        0.52f to AetherVoid.copy(alpha = 0.28f),
                                        1.0f to Color.Transparent
                                    )
                                )
                            )
                    )
                }
            } else {
                // Rich layered broadcast artwork stage when no TMDB match exists (e.g., news / live studio)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.minDimension <= 1f) return@Canvas
                    drawRect(brush = IosHeroLiveStageGradient)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AetherIndigo.copy(alpha = 0.46f),
                                AetherIndigoLight.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.74f, size.height * 0.36f),
                            radius = (size.maxDimension * 0.68f).coerceAtLeast(1f)
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AetherTeal.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.20f, size.height * 0.88f),
                            radius = (size.maxDimension * 0.50f).coerceAtLeast(1f)
                        )
                    )
                }
                // Large ambient channel artwork backdrop on the right so the slide ALWAYS carries real visual media
                if (item.model.channel.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(item.model.channel.logoUrl, 480, 480),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = if (isWide) 52.dp else 22.dp)
                            .size(if (isWide) 196.dp else 132.dp)
                            .graphicsLayer {
                                alpha = 0.26f
                                val z = heroZoom.value
                                scaleX = z
                                scaleY = z
                            }
                    )
                }
            }

            // Frameless transparent channel logo on top-right (NO white box, automatic dark-logo contrast)
            if (item.model.channel.logoUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 18.dp, end = 22.dp)
                        .size(if (isWide) 80.dp else 62.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AutoContrastTransparentLogo(
                        url = item.model.channel.logoUrl,
                        contentDescription = item.model.channel.name,
                        widthPx = 200,
                        heightPx = 200,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                }
            }
        } else {
            if (backdropImageUrl.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(backdropImageUrl, 1280, 720),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val z = heroZoom.value
                            scaleX = z
                            scaleY = z
                        }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(IosHeroLiveStageGradient)
                )
            }

            // Refined Apple TV+ bottom & left editorial scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to AetherVoid.copy(alpha = 0.12f),
                                0.48f to AetherVoid.copy(alpha = 0.28f),
                                1.0f to AetherVoid.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            if (isWide) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to AetherVoid.copy(alpha = 0.72f),
                                    0.48f to AetherVoid.copy(alpha = 0.25f),
                                    1.0f to Color.Transparent
                                )
                            )
                        )
                )
            }
        }

        // 2. Top-left dark semi-transparent live / rating pill
        when (item) {
            is HomeFeaturedCarouselItem.LiveChannel -> {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 20.dp, top = 18.dp)
                        .clip(IosHeroPillShape)
                        .background(AetherLiveBadgeBg, IosHeroPillShape)
                        .border(1.dp, AetherIosSpecularBorderBrush, IosHeroPillShape)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.5.dp)
                            .clip(CircleShape)
                            .background(AetherLiveRed)
                    )
                    Text(
                        text = "In diretta",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                }
            }
            is HomeFeaturedCarouselItem.Movie, is HomeFeaturedCarouselItem.Series -> {
                val rating = when (item) {
                    is HomeFeaturedCarouselItem.Movie -> tmdb?.voteAverage?.takeIf { it > 0.0 } ?: item.rating
                    is HomeFeaturedCarouselItem.Series -> tmdb?.voteAverage?.takeIf { it > 0.0 } ?: item.rating
                    else -> 0.0
                }
                if (rating > 0.0) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 20.dp, top = 18.dp)
                            .clip(IosHeroPillShape)
                            .background(AetherLiveBadgeBg, IosHeroPillShape)
                            .border(1.dp, AetherIosSpecularBorderBrush, IosHeroPillShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AetherIcons.star,
                            contentDescription = null,
                            tint = AetherStarGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.ITALIAN, "%.1f", rating),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite
                        )
                    }
                }
            }
        }

        // 3. Clean Bottom-Left Bold Editorial Display Title (matches mockup)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(if (isWide) 0.70f else 0.94f)
                .padding(horizontal = if (isWide) 28.dp else 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (item) {
                is HomeFeaturedCarouselItem.LiveChannel -> {
                    val live = item.model
                    val programTitle = live.program?.title?.trim().orEmpty().ifBlank { live.channel.name }
                    Text(
                        text = programTitle,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = if (isWide) 30.sp else 25.sp,
                            lineHeight = if (isWide) 35.sp else 30.sp,
                            letterSpacing = (-0.6).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_live_carousel_card_${live.channel.streamId}")
                    )
                    if (live.program != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (isWide) 0.55f else 0.85f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                        ) {
                            val safeLiveProgress = if (live.progress.isFinite()) live.progress.coerceIn(0.06f, 1f) else 0.06f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(safeLiveProgress)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(AetherWavyProgressGradient)
                            )
                        }
                    }
                }
                is HomeFeaturedCarouselItem.Movie, is HomeFeaturedCarouselItem.Series -> {
                    val title = when (item) {
                        is HomeFeaturedCarouselItem.Movie -> item.movie.title
                        is HomeFeaturedCarouselItem.Series -> item.series.title
                        else -> ""
                    }
                    val testTagId = when (item) {
                        is HomeFeaturedCarouselItem.Movie -> "home_live_carousel_movie_${item.movie.streamId}"
                        is HomeFeaturedCarouselItem.Series -> "home_live_carousel_series_${item.series.seriesId}"
                        else -> "home_hero_media"
                    }
                    if (officialLogoUrl.isNotBlank()) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(officialLogoUrl, 560, 180),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .heightIn(max = if (isWide) 58.dp else 44.dp)
                                .widthIn(max = if (isWide) 320.dp else 230.dp)
                                .testTag(testTagId)
                        )
                    } else {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = if (isWide) 30.sp else 25.sp,
                                lineHeight = if (isWide) 35.sp else 30.sp,
                                letterSpacing = (-0.6).sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag(testTagId)
                        )
                    }
                    if (isWide) {
                        val overview = tmdb?.overview?.takeIf { it.isNotBlank() }
                            ?: when (item) {
                                is HomeFeaturedCarouselItem.Movie -> item.overview.ifBlank { item.movie.plot }
                                is HomeFeaturedCarouselItem.Series -> item.overview.ifBlank { item.series.plot }
                                else -> ""
                            }
                        if (overview.isNotBlank()) {
                            Text(
                                text = overview,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                color = AetherTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
