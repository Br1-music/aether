package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.domain.model.AmbientWallpaperSlide
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.EpgProgressBar
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherPlayerGlassBorder
import com.example.ui.theme.AetherPlayerGlassRest
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GalleryTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.78f),
    offset = Offset(0f, 2f),
    blurRadius = 10f
)

/**
 * Two-stage Cinematic TMDB Pause Screensaver for Movies & TV Series Episodes:
 *
 * - **Stage 1 (2.2s paused)**: Shows the currently paused movie/episode TMDB backdrop,
 *   official logo, synopsis, saved progress, and instant Resume / Exit / Wallpaper Gallery actions.
 * - **Stage 2 (Extended Pause — after ~25s paused or on demand)**: Full-screen ambient
 *   TMDB wallpaper slideshow cycling smoothly across the movies & TV series in the user's
 *   library with subtle Ken Burns motion, live clock, paused status pill, and one-press resume.
 */
@Composable
fun PlayerPauseScreensaver(
    visible: Boolean,
    info: PauseScreensaverInfo?,
    positionMs: Long,
    durationMs: Long,
    resumeFocusRequester: FocusRequester,
    onResume: () -> Unit,
    onExit: () -> Unit,
    ambientWallpapers: List<AmbientWallpaperSlide> = emptyList(),
    isAmbientGalleryActive: Boolean = false,
    ambientSlideIndex: Int = 0,
    onEnterAmbientGallery: () -> Unit = {},
    onExitAmbientGallery: () -> Unit = {},
    onStepAmbientSlide: (Int) -> Unit = {},
    onSlideLoadFailed: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val overscanPadding = rememberTvOverscanPadding()

    AnimatedVisibility(
        visible = visible && info != null,
        enter = fadeIn(animationSpec = tween(420)),
        exit = fadeOut(animationSpec = tween(220)),
        modifier = modifier.fillMaxSize()
    ) {
        val data = info ?: return@AnimatedVisibility
        val showGallery = isAmbientGalleryActive && ambientWallpapers.isNotEmpty()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AetherVoid)
                .testTag("player_pause_screensaver")
        ) {
            if (showGallery) {
                AmbientTmdbWallpaperGallery(
                    pausedInfo = data,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    slides = ambientWallpapers,
                    slideIndex = ambientSlideIndex,
                    overscanPadding = overscanPadding,
                    onResume = onResume,
                    onExitGallery = onExitAmbientGallery,
                    onStepSlide = onStepAmbientSlide,
                    onSlideLoadFailed = onSlideLoadFailed
                )
            } else {
                PauseCurrentTitleStage(
                    data = data,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    hasAmbientGallery = ambientWallpapers.isNotEmpty(),
                    resumeFocusRequester = resumeFocusRequester,
                    overscanPadding = overscanPadding,
                    onResume = onResume,
                    onEnterAmbientGallery = onEnterAmbientGallery,
                    onExit = onExit
                )
            }
        }
    }
}

@Composable
private fun PauseCurrentTitleStage(
    data: PauseScreensaverInfo,
    positionMs: Long,
    durationMs: Long,
    hasAmbientGallery: Boolean,
    resumeFocusRequester: FocusRequester,
    overscanPadding: androidx.compose.foundation.layout.PaddingValues,
    onResume: () -> Unit,
    onEnterAmbientGallery: () -> Unit,
    onExit: () -> Unit
) {
    val isTv = rememberIsTv()
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactMobile = !isTv && (maxWidth < 600.dp || maxHeight < 460.dp)
        // 1. Full-Bleed TMDB Backdrop Wallpaper
        if (data.backdropUrl.isNotBlank()) {
            val backdropReq = rememberBoundedImageRequest(
                url = data.backdropUrl,
                widthPx = 1280,
                heightPx = 720
            )
            AsyncImage(
                model = backdropReq,
                contentDescription = data.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("pause_screensaver_backdrop")
            )
        }

        // 2. Cinematic Obsidian Vignette Scrim (also acts as tap-anywhere-to-resume backdrop layer)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to AetherVoid.copy(alpha = 0.92f),
                            0.48f to AetherVoid.copy(alpha = 0.68f),
                            0.85f to AetherVoid.copy(alpha = 0.34f),
                            1.0f to AetherVoid.copy(alpha = 0.48f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to AetherVoid.copy(alpha = 0.56f),
                            0.30f to Color.Transparent,
                            0.72f to AetherVoid.copy(alpha = 0.52f),
                            1.0f to AetherVoid.copy(alpha = 0.94f)
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onResume
                )
        )

        // 3. Foreground Content Layer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(overscanPadding)
                .padding(
                    horizontal = if (isCompactMobile) 16.dp else 24.dp,
                    vertical = if (isCompactMobile) 12.dp else 16.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: "IN PAUSA" status pill + elapsed/total progress bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AetherPlayerGlassRest)
                        .border(1.dp, AetherTeal.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AetherTeal)
                    )
                    Text(
                        text = "IN PAUSA",
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                if (durationMs > 0L) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.widthIn(min = 140.dp, max = 240.dp)
                    ) {
                        Text(
                            text = "${formatScreensaverDuration(positionMs)} / ${formatScreensaverDuration(durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AetherTextPrimary.copy(alpha = 0.92f),
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        EpgProgressBar(
                            progress = progress,
                            height = 4.dp
                        )
                    }
                }
            }

            // Bottom-Left Showcase: "Stai guardando" + TMDB Logo + Movie/Episode Title + Synopsis + Actions
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Stai guardando",
                    style = MaterialTheme.typography.titleSmall.copy(
                        letterSpacing = 0.8.sp
                    ),
                    color = AetherTextSecondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("pause_screensaver_watching_label")
                )

                // Official TMDB Logo (transparent PNG) or Bold Series/Movie Display Title
                if (data.officialLogoUrl.isNotBlank()) {
                    val logoReq = rememberBoundedImageRequest(
                        url = data.officialLogoUrl,
                        widthPx = 540,
                        heightPx = 220
                    )
                    AsyncImage(
                        model = logoReq,
                        contentDescription = if (data.isEpisode) data.seriesTitle.ifBlank { data.title } else data.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier
                            .widthIn(max = if (isCompactMobile) 220.dp else 300.dp)
                            .heightIn(max = if (isCompactMobile) 56.dp else 76.dp)
                            .testTag("pause_screensaver_logo")
                    )
                } else if (data.isEpisode && data.seriesTitle.isNotBlank()) {
                    Text(
                        text = data.seriesTitle.uppercase(Locale.ITALIAN),
                        style = MaterialTheme.typography.labelLarge,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Episode Badge + Episode Name OR Movie Title + Metadata
                if (data.isEpisode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (data.episodeBadge.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AetherTealSubtle)
                                    .border(1.dp, AetherTeal.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = data.episodeBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AetherTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (data.releaseYear.isNotBlank() || data.subtitle.isNotBlank()) {
                            val meta = listOf(data.releaseYear, data.subtitle)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AetherTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("pause_screensaver_title")
                    )
                } else {
                    Text(
                        text = data.title,
                        style = if (data.officialLogoUrl.isBlank()) {
                            MaterialTheme.typography.headlineLarge
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        color = AetherTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("pause_screensaver_title")
                    )

                    val movieMeta = listOf(data.releaseYear, data.subtitle)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (movieMeta.isNotBlank()) {
                        Text(
                            text = movieMeta,
                            style = MaterialTheme.typography.labelLarge,
                            color = AetherTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Synopsis (Overview)
                if (data.overview.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AetherNight.copy(alpha = 0.56f))
                            .border(0.8.dp, AetherGlassBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = data.overview,
                            style = if (isCompactMobile) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            color = AetherTextPrimary.copy(alpha = 0.90f),
                            lineHeight = if (isCompactMobile) 18.sp else 21.sp,
                            maxLines = if (isCompactMobile) 3 else 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("pause_screensaver_synopsis")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action Buttons + Hint
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AetherTvButton(
                        onClick = onResume,
                        modifier = Modifier
                            .focusRequester(resumeFocusRequester)
                            .testTag("pause_screensaver_resume_button")
                    ) {
                        Icon(
                            imageVector = AetherIcons.play,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Riprendi",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AetherTvOutlinedButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("pause_screensaver_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Esci",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text(
                    text = if (isTv) {
                        "Premi OK o Play per riprendere • Indietro per uscire"
                    } else {
                        "Tocca lo schermo per riprendere"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTextSecondary
                )
            }
        }
    }
}

/**
 * Stage 2 Ambient TMDB Wallpaper Gallery:
 * Purely automatic full-bleed TMDB wallpaper slideshow cycling across the movies & TV series
 * in the user's library with subtle Ken Burns pan/zoom, live clock, and clean title artwork.
 * Zero buttons, counters, or hints — pressing ANY key returns cleanly to the player.
 */
@Composable
private fun AmbientTmdbWallpaperGallery(
    pausedInfo: PauseScreensaverInfo,
    positionMs: Long,
    durationMs: Long,
    slides: List<AmbientWallpaperSlide>,
    slideIndex: Int,
    overscanPadding: androidx.compose.foundation.layout.PaddingValues,
    onResume: () -> Unit,
    onExitGallery: () -> Unit,
    onStepSlide: (Int) -> Unit,
    onSlideLoadFailed: (String) -> Unit
) {
    val context = LocalContext.current
    val safeIndex = ((slideIndex % slides.size) + slides.size) % slides.size
    val activeSlide = slides[safeIndex]

    // Persistent last-successfully-loaded backdrop ensures transitions NEVER flash black
    var lastStableBackdropUrl by remember { mutableStateOf(activeSlide.backdropUrl) }

    // Preload the next 2 slides' TMDB backdrops & official logos ahead of time in Coil's disk/memory cache
    LaunchedEffect(safeIndex, slides.size) {
        val loader = context.imageLoader
        val prefetchCount = minOf(2, slides.size - 1)
        for (offset in 1..prefetchCount) {
            val nextSlide = slides[(safeIndex + offset) % slides.size]
            if (nextSlide.backdropUrl.isNotBlank()) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(nextSlide.backdropUrl)
                        .size(1280, 720)
                        .build()
                )
            }
            if (nextSlide.logoUrl.isNotBlank()) {
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(nextSlide.logoUrl)
                        .size(540, 220)
                        .build()
                )
            }
        }
    }

    val clockFormatter = remember { SimpleDateFormat("HH:mm", Locale.ITALIAN) }
    var currentClock by remember { mutableStateOf(clockFormatter.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            currentClock = clockFormatter.format(Date())
            delay(15_000L)
        }
    }

    // Subtle Ken Burns zoom & gentle pan reset smoothly per slide
    val kbScale = remember { Animatable(1.0f) }
    val kbPanX = remember { Animatable(0f) }
    LaunchedEffect(activeSlide.id, safeIndex) {
        kbScale.snapTo(1.0f)
        kbPanX.snapTo(if (safeIndex % 2 == 0) -14f else 14f)
        kbScale.animateTo(
            targetValue = 1.07f,
            animationSpec = tween(durationMillis = 8200, easing = LinearEasing)
        )
    }
    LaunchedEffect(activeSlide.id, safeIndex) {
        kbPanX.animateTo(
            targetValue = if (safeIndex % 2 == 0) 14f else -14f,
            animationSpec = tween(durationMillis = 8200, easing = LinearEasing)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherVoid)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExitGallery
            )
            .testTag("ambient_tmdb_wallpaper_gallery")
    ) {
        // 0. Persistent base backdrop so slow network responses or failed slides never expose a black screen
        if (lastStableBackdropUrl.isNotBlank()) {
            val stableReq = rememberBoundedImageRequest(
                url = lastStableBackdropUrl,
                widthPx = 1280,
                heightPx = 720
            )
            AsyncImage(
                model = stableReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 1. Crossfading Full-Bleed TMDB Wallpaper Backdrop with Ken Burns motion
        Crossfade(
            targetState = activeSlide,
            animationSpec = tween(durationMillis = 1050),
            label = "ambient_wallpaper_crossfade"
        ) { slide ->
            val backdropReq = rememberBoundedImageRequest(
                url = slide.backdropUrl,
                widthPx = 1280,
                heightPx = 720
            )
            AsyncImage(
                model = backdropReq,
                contentDescription = slide.title,
                contentScale = ContentScale.Crop,
                onSuccess = {
                    lastStableBackdropUrl = slide.backdropUrl
                },
                onError = {
                    onSlideLoadFailed(slide.id)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = kbScale.value
                        scaleY = kbScale.value
                        translationX = kbPanX.value
                    }
                    .testTag("ambient_wallpaper_image")
            )
        }

        // 2. Cinema Vignette — keeps center bright while grounding top/bottom typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black.copy(alpha = 0.56f),
                            0.22f to Color.Transparent,
                            0.62f to Color.Transparent,
                            0.84f to AetherVoid.copy(alpha = 0.70f),
                            1.0f to AetherVoid.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to AetherVoid.copy(alpha = 0.48f),
                            0.45f to Color.Transparent,
                            1.0f to Color.Transparent
                        )
                    )
                )
        )

        // 3. Minimal Foreground Ambient Layer (zero buttons, counters, or hints)
        val isTvAmbient = rememberIsTv()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(overscanPadding)
                .padding(
                    horizontal = if (isTvAmbient) 28.dp else 16.dp,
                    vertical = if (isTvAmbient) 20.dp else 14.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Paused Media Status Pill (Left) + Minimal Clock (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val pausedSummary = buildString {
                    append("IN PAUSA · ")
                    if (pausedInfo.isEpisode && pausedInfo.seriesTitle.isNotBlank()) {
                        append(pausedInfo.seriesTitle)
                        if (pausedInfo.episodeBadge.isNotBlank()) {
                            append(" ")
                            append(pausedInfo.episodeBadge)
                        }
                    } else {
                        append(pausedInfo.title)
                    }
                    if (durationMs > 0L) {
                        append("  ·  ")
                        append(formatScreensaverDuration(positionMs))
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(50))
                        .background(AetherPlayerGlassRest)
                        .border(1.dp, AetherPlayerGlassBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AetherTeal)
                    )
                    Text(
                        text = pausedSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherWhite,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("ambient_paused_status_pill")
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = currentClock,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = if (isTvAmbient) 26.sp else 21.sp,
                        letterSpacing = 1.sp,
                        shadow = GalleryTextShadow
                    ),
                    color = AetherWhite.copy(alpha = 0.94f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("ambient_gallery_clock")
                )
            }

            // Bottom-Left Showcase Metadata for displayed TMDB Title
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isTvAmbient) 0.75f else 0.96f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeSlide.mediaTypeLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AetherTeal.copy(alpha = 0.22f))
                                .border(1.dp, AetherTeal.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = activeSlide.mediaTypeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherTeal,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                    if (activeSlide.releaseYear.isNotBlank()) {
                        Text(
                            text = activeSlide.releaseYear,
                            style = MaterialTheme.typography.labelLarge.copy(shadow = GalleryTextShadow),
                            color = AetherWhite.copy(alpha = 0.90f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (activeSlide.ratingText.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = AetherIcons.star,
                                contentDescription = null,
                                tint = AetherStarGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = activeSlide.ratingText,
                                style = MaterialTheme.typography.labelLarge.copy(shadow = GalleryTextShadow),
                                color = AetherWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                var logoFailed by remember(activeSlide.id, activeSlide.logoUrl) { mutableStateOf(false) }
                if (activeSlide.logoUrl.isNotBlank() && !logoFailed) {
                    val logoReq = rememberBoundedImageRequest(
                        url = activeSlide.logoUrl,
                        widthPx = 540,
                        heightPx = 220
                    )
                    AsyncImage(
                        model = logoReq,
                        contentDescription = activeSlide.title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        onError = { logoFailed = true },
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .heightIn(max = 78.dp)
                    )
                } else {
                    Text(
                        text = activeSlide.title,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 32.sp,
                            shadow = GalleryTextShadow
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("ambient_slide_title")
                    )
                }

                if (activeSlide.tagline.isNotBlank()) {
                    Text(
                        text = activeSlide.tagline,
                        style = MaterialTheme.typography.bodyMedium.copy(shadow = GalleryTextShadow),
                        color = AetherWhite.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatScreensaverDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
