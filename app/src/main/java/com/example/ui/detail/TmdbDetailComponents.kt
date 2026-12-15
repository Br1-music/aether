package com.example.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Theaters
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TmdbCastMember
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherAccent
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherButtonRest
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIndigoSubtle
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherOnAccent
import com.example.ui.theme.AetherStarGold
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import androidx.compose.animation.core.spring
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherLiquidGlassPill
import java.util.Locale

private val DetailPillShape = RoundedCornerShape(50)
private val DetailCardShape = RoundedCornerShape(16.dp)
private val DetailButtonShape = RoundedCornerShape(50)

/**
 * Full-bleed ambient TMDB widescreen backdrop pinned behind Movie & TV Series detail screens.
 * Blends cleanly into AetherVoid (`#0D0B24`) on the left and bottom so text and D-Pad buttons
 * remain crisp on Fire TV Stick, tablets, and mobile phones alike.
 */
@Composable
fun DetailAmbientBackdrop(
    backdropUrl: String,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize()
    ) {
        if (backdropUrl.isNotBlank()) {
            AsyncImage(
                model = rememberBoundedImageRequest(backdropUrl, 1280, 720),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(AetherSurface, AetherNight, AetherVoid)
                        )
                    )
            )
        }

        // Seamless edge-to-edge directional Midnight-Indigo vignette (zero sharp boundaries)
        if (isWide) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to AetherVoid.copy(alpha = 0.94f),
                                0.34f to AetherVoid.copy(alpha = 0.74f),
                                0.68f to AetherVoid.copy(alpha = 0.28f),
                                1.0f to AetherVoid.copy(alpha = 0.14f)
                            )
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to AetherVoid.copy(alpha = if (isWide) 0.26f else 0.34f),
                            0.28f to Color.Transparent,
                            0.62f to AetherVoid.copy(alpha = 0.64f),
                            0.88f to AetherVoid.copy(alpha = 0.92f),
                            1.0f to AetherVoid
                        )
                    )
                )
        )
    }
}

/**
 * Adaptive TV / Mobile Hero Header:
 * - On TV / Wide (`isWide == true`): compact cinematic 2-pane header (back pill, official TMDB logo
 *   or bold title, focusable metadata & genre pills, tagline, and framed 2:3 poster preview on the right).
 * - On Mobile (`isWide == false`): clean compact backdrop banner with floating Back pill, official
 *   logo/title, and focusable metadata pills directly below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TmdbHeroHeader(
    title: String,
    officialLogoUrl: String,
    backdropUrl: String,
    tagline: String,
    rating: Double,
    releaseYear: String,
    runtimeMinutes: Int,
    numberOfSeasons: Int,
    certification: String,
    genres: List<String>,
    audioSubtitleInfo: String,
    isTmdbEnriched: Boolean,
    backTestTag: String,
    onBack: () -> Unit,
    onGenreClick: (String) -> Unit,
    onHeroPlay: (() -> Unit)? = null,
    posterUrl: String = "",
    isWide: Boolean = false,
    renderOwnBackdrop: Boolean = true,
    modifier: Modifier = Modifier
) {
    var logoLoadFailed by remember(officialLogoUrl) { mutableStateOf(false) }

    if (isWide) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 28.dp, vertical = 14.dp)
        ) {
            DetailBackPill(
                testTag = backTestTag,
                onBack = onBack
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(0.76f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (officialLogoUrl.isNotBlank() && !logoLoadFailed) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(officialLogoUrl, 560, 200),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        onError = { logoLoadFailed = true },
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .heightIn(min = 46.dp, max = 82.dp)
                            .testTag("tmdb_official_logo")
                    )
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            lineHeight = 39.sp,
                            letterSpacing = (-0.6).sp
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("detail_fallback_title")
                    )
                }

                if (tagline.isNotBlank()) {
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = AetherTeal,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DetailMetadataStrip(
                    rating = rating,
                    releaseYear = releaseYear,
                    runtimeMinutes = runtimeMinutes,
                    numberOfSeasons = numberOfSeasons,
                    certification = certification,
                    genres = genres,
                    audioSubtitleInfo = audioSubtitleInfo,
                    onGenreClick = onGenreClick
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(if (renderOwnBackdrop) AetherVoid else Color.Transparent)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (renderOwnBackdrop) 220.dp else 176.dp)
            ) {
                if (renderOwnBackdrop) {
                    if (backdropUrl.isNotBlank()) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(backdropUrl, 960, 540),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(AetherSurface, AetherVoid)
                                    )
                                )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to AetherVoid.copy(alpha = 0.45f),
                                    0.35f to Color.Transparent,
                                    0.72f to AetherVoid.copy(alpha = 0.80f),
                                    1.0f to AetherVoid
                                )
                            )
                    )
                }

                DetailBackPill(
                    testTag = backTestTag,
                    onBack = onBack,
                    compactIconOnly = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = 16.dp, top = 10.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (officialLogoUrl.isNotBlank() && !logoLoadFailed) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(officialLogoUrl, 480, 180),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        onError = { logoLoadFailed = true },
                        modifier = Modifier
                            .widthIn(max = 240.dp)
                            .heightIn(min = 38.dp, max = 68.dp)
                            .testTag("tmdb_official_logo")
                    )
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 25.sp,
                            lineHeight = 30.sp,
                            letterSpacing = (-0.4).sp
                        ),
                        color = AetherWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("detail_fallback_title")
                    )
                }

                DetailMetadataStrip(
                    rating = rating,
                    releaseYear = releaseYear,
                    runtimeMinutes = runtimeMinutes,
                    numberOfSeasons = numberOfSeasons,
                    certification = certification,
                    genres = genres,
                    audioSubtitleInfo = audioSubtitleInfo,
                    onGenreClick = onGenreClick
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun DetailBackPill(
    testTag: String,
    onBack: () -> Unit,
    compactIconOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.055f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "detail_back_scale"
    )
    val ink = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = DetailPillShape,
                focused = focused
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    onBack()
                    true
                } else false
            }
            .dpadActivatable(onActivate = onBack, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onBack
            )
            .padding(horizontal = if (compactIconOnly) 10.dp else 14.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = AetherIcons.back,
            contentDescription = "Indietro",
            tint = ink,
            modifier = Modifier.size(18.dp)
        )
        if (!compactIconOnly) {
            Text(
                text = "Indietro",
                style = MaterialTheme.typography.labelLarge,
                color = ink,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailMetadataStrip(
    rating: Double,
    releaseYear: String,
    runtimeMinutes: Int,
    numberOfSeasons: Int,
    certification: String,
    genres: List<String>,
    audioSubtitleInfo: String,
    onGenreClick: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (rating > 0.0) {
            Row(
                modifier = Modifier
                    .clip(DetailPillShape)
                    .background(AetherNight.copy(alpha = 0.80f), DetailPillShape)
                    .border(1.dp, AetherStarGold.copy(alpha = 0.48f), DetailPillShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = AetherIcons.star,
                    contentDescription = null,
                    tint = AetherStarGold,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = String.format(Locale.US, "%.1f", rating),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = AetherStarGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (releaseYear.isNotBlank()) {
            MetadataStaticChip(text = releaseYear)
        }

        if (numberOfSeasons > 0) {
            val label = if (numberOfSeasons == 1) "1 stagione" else "$numberOfSeasons stagioni"
            MetadataStaticChip(text = label)
        } else if (runtimeMinutes > 0) {
            val hours = runtimeMinutes / 60
            val mins = runtimeMinutes % 60
            val formatted = if (hours > 0) "${hours}h ${mins}m" else "$mins min"
            MetadataStaticChip(text = formatted)
        }

        if (certification.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AetherNight.copy(alpha = 0.72f))
                    .border(1.dp, AetherTextMuted.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Text(
                    text = certification,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = AetherWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        genres.take(3).forEach { genre ->
            var focused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .aetherLiquidGlassPill(
                        shape = DetailPillShape,
                        selected = true,
                        focused = focused
                    )
                    .dpadActivatable(onActivate = { onGenreClick(genre) }, onFocusChange = { focused = it })
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { onGenreClick(genre) }
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("genre_pill_${genre.lowercase(Locale.ROOT).replace(" ", "_")}")
            ) {
                Text(
                    text = genre,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = if (focused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        if (audioSubtitleInfo.isNotBlank()) {
            MetadataStaticChip(text = audioSubtitleInfo, accentTint = AetherTeal)
        }
    }
}

@Composable
private fun MetadataStaticChip(
    text: String,
    accentTint: Color = AetherTextSecondary
) {
    Box(
        modifier = Modifier
            .aetherLiquidGlassPill(
                shape = DetailPillShape,
                alpha = 0.88f
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = accentTint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Formats a playback resume position into a crisp timestamp (e.g. "04:32" or "1:12:08").
 */
fun formatResumeTimestamp(positionMs: Long): String {
    val totalSec = (positionMs.coerceAtLeast(0L)) / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Adaptive TV / Mobile Detail Action Bar:
 * - On TV / Wide (`compactHorizontalRow == true`): single clean horizontal row of D-Pad-friendly
 *   action pills (`▶ Guarda ora`, `Trailer`, `La mia lista`, `Azzera`, `Esterno`) — effortless
 *   Left/Right navigation with instant high-contrast white + cyan focus invert.
 * - On Mobile (`compactHorizontalRow == false`): full-width primary CTA button + evenly distributed
 *   pill action buttons directly below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TmdbTranslucentActionBar(
    playLabel: String,
    isFavorite: Boolean,
    hasTrailer: Boolean,
    playButtonFocusRequester: FocusRequester,
    playTestTag: String,
    trailerTestTag: String,
    favoriteTestTag: String,
    externalTestTag: String? = null,
    hasProgress: Boolean = false,
    resetProgressTestTag: String? = null,
    onPlay: () -> Unit,
    onWatchTrailer: () -> Unit,
    onToggleFavorite: () -> Unit,
    onResetProgress: (() -> Unit)? = null,
    onExternalPlayer: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onLeftBack: (() -> Unit)? = null,
    compactHorizontalRow: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (compactHorizontalRow) {
        FlowRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailPrimaryPlayButton(
                label = playLabel,
                fullWidth = false,
                playButtonFocusRequester = playButtonFocusRequester,
                testTag = playTestTag,
                onPlay = onPlay,
                onLeftBack = onLeftBack
            )

            DetailSecondaryPillAction(
                label = if (isFavorite) "In lista" else "La mia lista",
                icon = if (isFavorite) AetherIcons.check else AetherIcons.add,
                highlighted = isFavorite,
                testTag = favoriteTestTag,
                onClick = onToggleFavorite
            )

            if (hasTrailer) {
                DetailSecondaryPillAction(
                    label = "Trailer",
                    icon = AetherIcons.trailer,
                    highlighted = false,
                    testTag = trailerTestTag,
                    onClick = onWatchTrailer
                )
            }

            if (hasProgress && onResetProgress != null && resetProgressTestTag != null) {
                DetailSecondaryPillAction(
                    label = "Azzera",
                    icon = AetherIcons.sync,
                    highlighted = false,
                    testTag = resetProgressTestTag,
                    onClick = onResetProgress
                )
            }

            if (onExternalPlayer != null && externalTestTag != null) {
                DetailSecondaryPillAction(
                    label = "Esterno",
                    icon = AetherIcons.externalLink,
                    highlighted = false,
                    testTag = externalTestTag,
                    onClick = onExternalPlayer
                )
            } else if (onShare != null) {
                DetailSecondaryPillAction(
                    label = "Condividi",
                    icon = AetherIcons.share,
                    highlighted = false,
                    testTag = "detail_share_button",
                    onClick = onShare
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DetailPrimaryPlayButton(
                label = playLabel,
                fullWidth = true,
                playButtonFocusRequester = playButtonFocusRequester,
                testTag = playTestTag,
                onPlay = onPlay,
                onLeftBack = onLeftBack
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalDetailIconAction(
                    label = if (isFavorite) "In lista" else "La mia lista",
                    icon = if (isFavorite) AetherIcons.check else AetherIcons.add,
                    iconTint = if (isFavorite) AetherTeal else AetherWhite,
                    labelTint = if (isFavorite) AetherTeal else AetherTextSecondary,
                    testTag = favoriteTestTag,
                    onClick = onToggleFavorite,
                    modifier = Modifier.weight(1f)
                )

                if (hasTrailer) {
                    MinimalDetailIconAction(
                        label = "Trailer",
                        icon = AetherIcons.trailer,
                        iconTint = AetherWhite,
                        labelTint = AetherTextSecondary,
                        testTag = trailerTestTag,
                        onClick = onWatchTrailer,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (hasProgress && onResetProgress != null && resetProgressTestTag != null) {
                    MinimalDetailIconAction(
                        label = "Azzera",
                        icon = Icons.Rounded.RestartAlt,
                        iconTint = AetherWhite,
                        labelTint = AetherTextSecondary,
                        testTag = resetProgressTestTag,
                        onClick = onResetProgress,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (onExternalPlayer != null && externalTestTag != null) {
                    MinimalDetailIconAction(
                        label = "Esterno",
                        icon = Icons.Rounded.OpenInNew,
                        iconTint = AetherWhite,
                        labelTint = AetherTextSecondary,
                        testTag = externalTestTag,
                        onClick = onExternalPlayer,
                        modifier = Modifier.weight(1f)
                    )
                } else if (onShare != null) {
                    MinimalDetailIconAction(
                        label = "Condividi",
                        icon = Icons.Rounded.Share,
                        iconTint = AetherWhite,
                        labelTint = AetherTextSecondary,
                        testTag = "detail_share_button",
                        onClick = onShare,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailPrimaryPlayButton(
    label: String,
    fullWidth: Boolean,
    playButtonFocusRequester: FocusRequester,
    testTag: String,
    onPlay: () -> Unit,
    onLeftBack: (() -> Unit)?
) {
    val playInteraction = remember { MutableInteractionSource() }
    var playFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (playFocused) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 520f),
        label = "detail_play_scale"
    )
    val playBg = if (playFocused) com.example.ui.theme.AetherPillFocusedBg else AetherIndigo
    val playInk = if (playFocused) com.example.ui.theme.AetherPillFocusedInk else AetherOnAccent

    Row(
        modifier = Modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(DetailButtonShape)
            .background(playBg, DetailButtonShape)
            .aetherDynamicFocusBorder(
                focused = playFocused,
                shape = DetailButtonShape,
                borderWidth = 2.2.dp
            )
            .focusRequester(playButtonFocusRequester)
            .then(
                if (onLeftBack != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                            onLeftBack()
                            true
                        } else false
                    }
                } else Modifier
            )
            .dpadActivatable(onActivate = onPlay, onFocusChange = { playFocused = it })
            .clickable(interactionSource = playInteraction, indication = null, role = Role.Button, onClick = onPlay)
            .padding(horizontal = 24.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = AetherIcons.play,
            contentDescription = null,
            tint = playInk,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = playInk,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailSecondaryPillAction(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "detail_pill_scale"
    )
    val ink = when {
        focused -> com.example.ui.theme.AetherPillFocusedInk
        highlighted -> AetherTeal
        else -> AetherWhite
    }

    Row(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = DetailButtonShape,
                selected = highlighted,
                focused = focused
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ink,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
            color = ink,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MinimalDetailIconAction(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    labelTint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 500f),
        label = "detail_icon_action_scale"
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherLiquidGlassPill(
                shape = shape,
                focused = focused,
                alpha = 0.88f
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (focused) com.example.ui.theme.AetherPillFocusedInk else iconTint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = if (focused) com.example.ui.theme.AetherPillFocusedInk else labelTint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Liquid Glass pill-based section switcher designed for both Fire TV D-Pad and mobile touch.
 * Preserves `${testTagPrefix}_${index}` test tags.
 */
@Composable
fun DetailSectionTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    testTagPrefix: String,
    onLeftBack: (() -> Unit)? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(tabs) { idx, title ->
            val selected = idx == selectedIndex
            var focused by remember { mutableStateOf(false) }
            val scale by animateFloatAsState(
                targetValue = if (focused) 1.05f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
                label = "detail_tab_scale"
            )
            val ink = when {
                focused -> com.example.ui.theme.AetherPillFocusedInk
                selected -> AetherWhite
                else -> AetherTextSecondary
            }

            Box(
                modifier = Modifier
                    .height(40.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .aetherLiquidGlassPill(
                        shape = DetailPillShape,
                        selected = selected,
                        focused = focused
                    )
                    .then(
                        if (idx == 0 && onLeftBack != null) {
                            Modifier.onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                    onLeftBack()
                                    true
                                } else false
                            }
                        } else Modifier
                    )
                    .dpadActivatable(onActivate = { onSelectTab(idx) }, onFocusChange = { focused = it })
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelectTab(idx) }
                    )
                    .padding(horizontal = 18.dp)
                    .testTag("${testTagPrefix}_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = ink,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Circular portrait Cast Carousel with crisp TV D-Pad focus ring and mobile touch targets.
 */
@Composable
fun CastAndCrewCarousel(
    cast: List<TmdbCastMember>,
    onActorClick: (TmdbCastMember) -> Unit,
    onLeftBack: (() -> Unit)? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    if (cast.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Cast",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = AetherWhite,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(cast.indices.toList(), key = { "${cast[it].personId}_${cast[it].name}" }) { idx ->
                val member = cast[idx]
                CastMemberCard(
                    member = member,
                    onClick = { onActorClick(member) },
                    onLeftBack = if (idx == 0) onLeftBack else null
                )
            }
        }
    }
}

@Composable
private fun CastMemberCard(
    member: TmdbCastMember,
    onClick: () -> Unit,
    onLeftBack: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val active = isFocused || isHovered
    val scale by animateFloatAsState(
        targetValue = if (active) 1.06f else 1f,
        animationSpec = tween(140),
        label = "cast_card_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(88.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onLeftBack != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                            onLeftBack()
                            true
                        } else false
                    }
                } else Modifier
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { isFocused = it })
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .testTag("cast_card_${member.personId}")
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(CircleShape)
                .background(AetherSurfaceElevated)
                .border(
                    width = if (active) 2.5.dp else 1.dp,
                    color = if (active) AetherButtonBorderFocused else AetherGlassBorderSubtle,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (member.profileUrl.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(member.profileUrl, 220, 220),
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = member.name,
                    tint = AetherTextSecondary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 15.sp),
            color = if (active) AetherTeal else AetherWhite,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (member.character.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = member.character,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = AetherTextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * TV / Wide Horizontal 16:9 Episode Card designed for effortless Fire TV Stick D-Pad browsing:
 * glide left/right across episodes with crisp cyan focus glow, episode badge, duration, watched
 * status, and playback progress bar. OK plays immediately; Menu / Long-OK toggles watched.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TmdbTvEpisodeCard(
    episode: SeriesEpisode,
    fallbackThumbnailUrl: String,
    onPlay: () -> Unit,
    onToggleWatched: () -> Unit,
    onLeftBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val active = isFocused || isHovered
    val scale by animateFloatAsState(
        targetValue = if (active) 1.035f else 1f,
        animationSpec = tween(150),
        label = "tv_ep_scale"
    )
    val progressRatio = if (episode.durationMinutes > 0 && episode.watchedPositionMs > 0L) {
        (episode.watchedPositionMs.toFloat() / (episode.durationMinutes * 60_000f)).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .width(268.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherGlass(
                shape = DetailCardShape,
                focused = active,
                alpha = 0.88f
            )
            .then(
                if (onLeftBack != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                            onLeftBack()
                            true
                        } else false
                    }
                } else Modifier
            )
            .dpadActivatable(
                onActivate = onPlay,
                onSecondaryAction = onToggleWatched,
                onFocusChange = { isFocused = it }
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onPlay,
                onLongClick = onToggleWatched
            )
            .testTag("episode_card_${episode.episodeId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(AetherNight)
        ) {
            val stillUrl = episode.thumbnailUrl.ifBlank { fallbackThumbnailUrl }
            if (stillUrl.isNotBlank()) {
                AsyncImage(
                    model = rememberBoundedImageRequest(stillUrl, 560, 315),
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to AetherVoid.copy(alpha = 0.25f),
                            0.55f to Color.Transparent,
                            1.0f to AetherVoid.copy(alpha = 0.84f)
                        )
                    )
            )

            // Top-left Episode badge (E1 / S1E1)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) AetherTeal else AetherVoid.copy(alpha = 0.78f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "E${episode.episodeNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (active) AetherVoid else AetherWhite,
                    fontWeight = FontWeight.Bold
                )
            }

            // Top-right Watched checkmark
            if (episode.isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AetherVoid.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Visto",
                        tint = AetherTeal,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Bottom-left duration & bottom-right Play indicator
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (episode.durationMinutes > 0) {
                    Text(
                        text = "${episode.durationMinutes} min",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = AetherWhite.copy(alpha = 0.90f),
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (active) AetherWhite else AetherIndigo.copy(alpha = 0.90f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AetherIcons.play,
                        contentDescription = "Riproduci episodio",
                        tint = if (active) AetherVoid else AetherWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (progressRatio > 0.02f && !episode.isWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .background(AetherWhite.copy(alpha = 0.20f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressRatio)
                            .height(3.5.dp)
                            .background(AetherWavyProgressGradient)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${episode.episodeNumber}. ${episode.title}",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                color = if (active) AetherTeal else AetherWhite,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = episode.plot.ifBlank {
                    episode.airDate.ifBlank { "Episodio ${episode.episodeNumber} · Stagione ${episode.seasonNumber}" }
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = AetherTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Mobile Vertical Episode Card: rounded glass card with 16:9 still, progress bar, title, duration,
 * 48dp watched toggle button, and concise synopsis.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TmdbEnrichedEpisodeCard(
    episode: SeriesEpisode,
    fallbackThumbnailUrl: String,
    onPlay: () -> Unit,
    onToggleWatched: () -> Unit,
    onLeftBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val active = isFocused || isHovered
    val shape = RoundedCornerShape(18.dp)
    val progressRatio = if (episode.durationMinutes > 0 && episode.watchedPositionMs > 0L) {
        (episode.watchedPositionMs.toFloat() / (episode.durationMinutes * 60_000f)).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .aetherGlass(
                shape = shape,
                focused = active,
                alpha = 0.86f
            )
            .then(
                if (onLeftBack != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                            onLeftBack()
                            true
                        } else false
                    }
                } else Modifier
            )
            .dpadActivatable(
                onActivate = onPlay,
                onSecondaryAction = onToggleWatched,
                onFocusChange = { isFocused = it }
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onPlay,
                onLongClick = onToggleWatched
            )
            .padding(12.dp)
            .testTag("episode_card_${episode.episodeId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AetherNight),
                contentAlignment = Alignment.Center
            ) {
                val stillUrl = episode.thumbnailUrl.ifBlank { fallbackThumbnailUrl }
                if (stillUrl.isNotBlank()) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(stillUrl, 360, 204),
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (active) AetherWhite else AetherIndigo.copy(alpha = 0.90f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AetherIcons.play,
                        contentDescription = "Riproduci episodio",
                        tint = if (active) AetherVoid else AetherWhite,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (progressRatio > 0.02f && !episode.isWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(AetherWhite.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressRatio)
                                .height(3.dp)
                                .background(AetherWavyProgressGradient)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.title}",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = AetherWhite,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val metaParts = buildList {
                    if (episode.durationMinutes > 0) add("${episode.durationMinutes} min")
                    if (episode.airDate.isNotBlank()) add(episode.airDate)
                }.joinToString(" · ")
                if (metaParts.isNotBlank()) {
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = AetherTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleWatched
                    )
                    .testTag("episode_watched_toggle_${episode.episodeId}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (episode.isWatched) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = if (episode.isWatched) "Visto" else "Segna come visto",
                    tint = if (episode.isWatched) AetherTeal else AetherTextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        if (episode.plot.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = episode.plot,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                ),
                color = AetherTextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Focusable 16:10 widescreen Similar Movie / TV Series card with crisp D-Pad focus border and scale.
 */
@Composable
internal fun SimilarBackdropCard(
    title: String,
    imageUrl: String,
    badge: String,
    onClick: () -> Unit,
    onLeftBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val active = isFocused || isHovered
    val scale by animateFloatAsState(
        targetValue = if (active) 1.045f else 1f,
        animationSpec = tween(140),
        label = "similar_card_scale"
    )
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .width(214.dp)
            .aspectRatio(16f / 10f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .aetherGlass(
                shape = shape,
                focused = active,
                alpha = 0.90f
            )
            .then(
                if (onLeftBack != null) {
                    Modifier.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                            onLeftBack()
                            true
                        } else false
                    }
                } else Modifier
            )
            .dpadActivatable(onActivate = onClick, onFocusChange = { isFocused = it })
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = rememberBoundedImageRequest(imageUrl, 480, 300),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.50f to Color.Transparent,
                        1.0f to AetherVoid.copy(alpha = 0.90f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (active) AetherTeal else AetherVoid.copy(alpha = 0.75f))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (active) AetherVoid else AetherWhite,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = AetherWhite,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )
    }
}
