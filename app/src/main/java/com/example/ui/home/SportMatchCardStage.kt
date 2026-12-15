package com.example.ui.home

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.remote.sports.SportMatchParser
import com.example.data.remote.sports.SportsMatchArtworkClient
import kotlinx.coroutines.Dispatchers
import com.example.domain.model.Channel
import com.example.domain.model.ParsedSportMatch
import com.example.domain.model.SportBroadcaster
import com.example.domain.model.SportCategory
import com.example.domain.model.SportMatchArtwork
import com.example.ui.components.AetherWavyProgressGradient
import com.example.ui.components.rememberBoundedImageRequest
import com.example.ui.theme.AetherFrostedLogoPlate
import com.example.ui.theme.AetherIndigoSubtle
import com.example.ui.theme.AetherLiveBadgeBg
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.SportDaznBorder
import com.example.ui.theme.SportDaznCharcoal
import com.example.ui.theme.SportDaznObsidian
import com.example.ui.theme.SportDaznVolt
import com.example.ui.theme.SportDaznVoltSoft
import com.example.ui.theme.SportEurosportCrimson
import com.example.ui.theme.SportEurosportNavy
import com.example.ui.theme.SportPrimeCyan
import com.example.ui.theme.SportPrimeDeep
import com.example.ui.theme.SportRaiBlue
import com.example.ui.theme.SportRaiDeep
import com.example.ui.theme.SportSkyBlue
import com.example.ui.theme.SportSkyBorder
import com.example.ui.theme.SportSkyNavyDeep
import com.example.ui.theme.SportSkyRed
import com.example.ui.theme.SportSkyRoyal
import com.example.ui.theme.aetherDynamicFocusBorder
import java.util.Calendar
import kotlin.math.sqrt

private val SportStageCardShape = RoundedCornerShape(18.dp)
private val SportStagePillShape = RoundedCornerShape(50)
private val SportCenterTileShape = RoundedCornerShape(11.dp)
private val SportLogoPlateShape = RoundedCornerShape(14.dp)

private data class NetworkBroadcastTheme(
    val bgResting: List<Color>,
    val bgFocused: List<Color>,
    val beamPrimary: Color,
    val beamSecondary: Color,
    val topLineColors: List<Color>,
    val borderColor: Color,
    val isLightSurface: Boolean = false
)

/**
 * Dispatcher for Live & Scheduled Sports Match Cards across ALL broadcasters:
 * - **Sky Sport, Prime Video, Apple TV+ MLS, Como TV, TNT Sports, beIN Sports, Movistar+,
 *   Canal+, ESPN, Fox Sports, Paramount+**: Broadcast-studio diagonal-beam backdrop with
 *   Home & Away club crests side-by-side on the left and bold Competition + season lockup on the right.
 * - **DAZN, Eurosport, Rai Sport, Mediaset, Sportitalia, and all other foreign/local sports channels**:
 *   Iconic 50/50 split club-color backdrop (Home club color left | Away club color right) with large
 *   floating club crests and a centered rounded-square Competition emblem tile right on the seam.
 */
@Composable
internal fun SportLiveMatchStage(
    channel: Channel,
    match: ParsedSportMatch,
    artwork: SportMatchArtwork?,
    isLiveNow: Boolean,
    timeLabel: String,
    progress: Float,
    focused: Boolean,
    stageHeight: Dp,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    val usesNetworkStudioStage = when (match.broadcaster) {
        SportBroadcaster.SKY,
        SportBroadcaster.PRIME_VIDEO,
        SportBroadcaster.APPLE_TV_MLS,
        SportBroadcaster.COMO_TV,
        SportBroadcaster.TNT_SPORTS,
        SportBroadcaster.BEIN_SPORTS,
        SportBroadcaster.MOVISTAR,
        SportBroadcaster.CANAL_PLUS,
        SportBroadcaster.ESPN,
        SportBroadcaster.FOX_SPORTS,
        SportBroadcaster.PARAMOUNT -> true
        else -> false
    }

    if (usesNetworkStudioStage) {
        NetworkBroadcastMatchStage(
            channel = channel,
            match = match,
            artwork = artwork,
            isLiveNow = isLiveNow,
            timeLabel = timeLabel,
            progress = progress,
            focused = focused,
            stageHeight = stageHeight,
            isWide = isWide,
            modifier = modifier
        )
    } else {
        DaznSplitMatchStage(
            channel = channel,
            match = match,
            artwork = artwork,
            isLiveNow = isLiveNow,
            timeLabel = timeLabel,
            progress = progress,
            focused = focused,
            stageHeight = stageHeight,
            isWide = isWide,
            modifier = modifier
        )
    }
}

/**
 * **Network Broadcast Studio Match Stage** (Sky Sport, Prime Video, Apple TV+ MLS, Como TV,
 * TNT Sports, beIN Sports, Movistar+, Canal+, ESPN, Fox Sports, Paramount+):
 * - Network-authentic gradient swept by luminous diagonal broadcast light beams
 * - Left 58%: Home & Away club crests floating cleanly side-by-side
 * - Right 42%: Bold editorial Competition title + italic season year (`2026-2027`)
 * - Top-left `LIVE` (or scheduled kickoff time) pill + Top-right broadcaster brand badge
 */
@Composable
private fun NetworkBroadcastMatchStage(
    channel: Channel,
    match: ParsedSportMatch,
    artwork: SportMatchArtwork?,
    isLiveNow: Boolean,
    timeLabel: String,
    progress: Float,
    focused: Boolean,
    stageHeight: Dp,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = remember(match.broadcaster) { networkThemeFor(match.broadcaster) }
    val isLightSurface = theme.isLightSurface
    val seasonLabel = remember { currentSportSeasonLabel() }
    val (line1, line2, accentPill) = remember(match.competitionLabel, match.broadcaster, match.sportCategory) {
        networkCompetitionLockup(match.competitionLabel, match.broadcaster, match.sportCategory)
    }
    val crestSize = if (isWide) 60.dp else 52.dp
    val crestSurfaceColor = if (isLightSurface) Color.White else theme.bgResting[1]
    val instantBadges = remember(match.competitionLabel, match.broadcaster, match.sportCategory) {
        SportsMatchArtworkClient.instantCompetitionBadges(
            competitionLabel = match.competitionLabel,
            broadcaster = match.broadcaster,
            sportCategory = match.sportCategory
        )
    }
    val darkCompetitionUrl = remember(artwork?.competitionDarkBadgeUrl, instantBadges.darkBgUrl) {
        artwork?.competitionDarkBadgeUrl?.ifBlank { instantBadges.darkBgUrl } ?: instantBadges.darkBgUrl
    }
    val lightCompetitionUrl = remember(artwork?.competitionBadgeUrl, instantBadges.lightBgUrl) {
        artwork?.competitionBadgeUrl?.ifBlank { instantBadges.lightBgUrl } ?: instantBadges.lightBgUrl
    }
    var darkLogoFailed by remember(darkCompetitionUrl) { mutableStateOf(false) }
    var lightLogoFailed by remember(lightCompetitionUrl) { mutableStateOf(false) }
    // On white/light Como TV cards, prefer standard colored light-surface logos (never white-only dark badges)
    val useLightSurfaceLogo = isLightSurface && lightCompetitionUrl.isNotBlank() && !lightLogoFailed
    val useTransparentDarkLogo = !isLightSurface && darkCompetitionUrl.isNotBlank() && !darkLogoFailed
    val useFrostedLightLogo = !isLightSurface && !useTransparentDarkLogo && lightCompetitionUrl.isNotBlank() && !lightLogoFailed
    val showOfficialCompetitionLogo = useLightSurfaceLogo || useTransparentDarkLogo || useFrostedLightLogo

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(SportStageCardShape)
            .background(
                brush = Brush.linearGradient(
                    colors = if (focused) theme.bgFocused else theme.bgResting
                ),
                shape = SportStageCardShape
            )
            .drawBehind {
                // Signature sweeping diagonal luminous light slashes
                val slash1 = Path().apply {
                    moveTo(size.width * 0.24f, 0f)
                    lineTo(size.width * 0.44f, 0f)
                    lineTo(size.width * 0.66f, size.height)
                    lineTo(size.width * 0.46f, size.height)
                    close()
                }
                drawPath(
                    slash1,
                    brush = Brush.verticalGradient(
                        if (isLightSurface) {
                            listOf(theme.beamPrimary.copy(alpha = 0.08f), theme.beamSecondary.copy(alpha = 0.04f), Color.Transparent)
                        } else {
                            listOf(theme.beamPrimary.copy(alpha = 0.40f), theme.beamSecondary.copy(alpha = 0.14f), Color.Transparent)
                        }
                    )
                )

                val slash2 = Path().apply {
                    moveTo(size.width * 0.50f, 0f)
                    lineTo(size.width * 0.78f, 0f)
                    lineTo(size.width * 0.96f, size.height)
                    lineTo(size.width * 0.68f, size.height)
                    close()
                }
                drawPath(
                    slash2,
                    brush = Brush.verticalGradient(
                        if (isLightSurface) {
                            listOf(theme.beamPrimary.copy(alpha = 0.06f), theme.beamSecondary.copy(alpha = 0.03f), Color.Transparent)
                        } else {
                            listOf(theme.beamPrimary.copy(alpha = 0.30f), theme.beamSecondary.copy(alpha = 0.11f), Color.Transparent)
                        }
                    )
                )

                val slash3 = Path().apply {
                    moveTo(0f, size.height * 0.12f)
                    lineTo(size.width * 0.14f, 0f)
                    lineTo(size.width * 0.34f, size.height)
                    lineTo(size.width * 0.12f, size.height)
                    close()
                }
                drawPath(
                    slash3,
                    brush = Brush.verticalGradient(
                        listOf(theme.beamPrimary.copy(alpha = if (isLightSurface) 0.05f else 0.22f), Color.Transparent)
                    )
                )

                // Crisp top broadcast accent hairline
                drawLine(
                    brush = Brush.horizontalGradient(theme.topLineColors),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 5f
                )
            }
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = SportStageCardShape,
                borderWidth = 2.2.dp,
                restingBorderColor = theme.borderColor,
                restingBorderWidth = 1.0.dp
            )
            .testTag("home_sport_match_stage_${channel.streamId}")
    ) {
        if (!isLightSurface) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.14f),
                            0.68f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.34f)
                        )
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isWide) 12.dp else 9.dp,
                    end = if (isWide) 12.dp else 9.dp,
                    top = 24.dp,
                    bottom = if (isLiveNow) 14.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 6.dp)
        ) {
            // Left 56%: Official Home & Away club crests side-by-side
            Row(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SportTeamCrest(
                    teamName = match.homeTeam,
                    badgeUrl = artwork?.homeBadgeUrl.orEmpty(),
                    surfaceColor = crestSurfaceColor,
                    size = crestSize,
                    testTag = "home_sport_home_crest_${channel.streamId}"
                )
                SportTeamCrest(
                    teamName = match.awayTeam,
                    badgeUrl = artwork?.awayBadgeUrl.orEmpty(),
                    surfaceColor = crestSurfaceColor,
                    size = crestSize,
                    testTag = "home_sport_away_crest_${channel.streamId}"
                )
            }

            // Right 44%: Official Competition Logo (with editorial fallback) + Season lockup
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .testTag("home_sport_network_league_lockup_${channel.streamId}"),
                horizontalAlignment = if (showOfficialCompetitionLogo) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.Center
            ) {
                val primaryInk = if (isLightSurface) Color(0xFF0B1A3A) else AetherWhite
                val secondaryInk = if (isLightSurface) Color(0xFF283A60) else Color.White.copy(alpha = 0.94f)
                if (useLightSurfaceLogo) {
                    Box(
                        modifier = Modifier
                            .height(if (isWide) 54.dp else 44.dp)
                            .widthIn(
                                min = if (isWide) 54.dp else 44.dp,
                                max = if (isWide) 112.dp else 88.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(lightCompetitionUrl, 240, 160, allowRgb565 = false),
                            contentDescription = match.competitionLabel.ifBlank { line1 },
                            contentScale = ContentScale.Fit,
                            onError = { lightLogoFailed = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_sport_network_competition_logo_${channel.streamId}")
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                } else if (useTransparentDarkLogo) {
                    Box(
                        modifier = Modifier
                            .height(if (isWide) 54.dp else 44.dp)
                            .widthIn(
                                min = if (isWide) 54.dp else 44.dp,
                                max = if (isWide) 112.dp else 88.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = rememberBoundedImageRequest(darkCompetitionUrl, 240, 160, allowRgb565 = false),
                            contentDescription = match.competitionLabel.ifBlank { line1 },
                            contentScale = ContentScale.Fit,
                            onError = { darkLogoFailed = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_sport_network_competition_logo_${channel.streamId}")
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                } else if (useFrostedLightLogo) {
                    Box(
                        modifier = Modifier
                            .height(if (isWide) 52.dp else 44.dp)
                            .widthIn(
                                min = if (isWide) 52.dp else 44.dp,
                                max = if (isWide) 108.dp else 86.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AutoContrastTransparentLogo(
                            url = lightCompetitionUrl,
                            contentDescription = match.competitionLabel.ifBlank { line1 },
                            widthPx = 240,
                            heightPx = 160,
                            onError = { lightLogoFailed = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_sport_network_competition_logo_${channel.streamId}")
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                } else {
                    if (accentPill.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isLightSurface) Color(0x180057B8) else Color.White.copy(alpha = 0.18f)
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = accentPill,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.5.sp,
                                    letterSpacing = 0.7.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isLightSurface) Color(0xFF0057B8) else Color.White.copy(alpha = 0.94f),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                    Text(
                        text = line1,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (isWide) 15.sp else 12.5.sp,
                            lineHeight = if (isWide) 16.sp else 13.5.sp,
                            letterSpacing = (-0.3).sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (line2.isNotBlank()) {
                        Text(
                            text = line2,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (isWide) 15.sp else 12.5.sp,
                                lineHeight = if (isWide) 16.sp else 13.5.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            fontWeight = FontWeight.Black,
                            color = primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = seasonLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = if (isWide) 10.5.sp else 9.sp,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 0.3.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = secondaryInk,
                    maxLines = 1
                )
            }
        }

        SportStageTopHeader(
            isLiveNow = isLiveNow,
            timeLabel = timeLabel,
            modifier = Modifier.align(Alignment.TopStart)
        )

        if (isLiveNow) {
            SportStageBottomProgressBar(
                progress = progress,
                broadcaster = match.broadcaster,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/**
 * **DAZN & International Split Club-Color Match Stage**:
 * - Iconic 50/50 vertical split club-color backdrop (Home club color left | Away club color right)
 * - Large Home crest centered in left half & large Away crest centered in right half
 * - Dead-center rounded-square Competition emblem tile on the 50/50 split seam
 * - Top-left `LIVE` (or scheduled kickoff time) pill + Top-right broadcaster brand badge
 */
@Composable
private fun DaznSplitMatchStage(
    channel: Channel,
    match: ParsedSportMatch,
    artwork: SportMatchArtwork?,
    isLiveNow: Boolean,
    timeLabel: String,
    progress: Float,
    focused: Boolean,
    stageHeight: Dp,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    val homeBgColor = remember(match.homePrimaryColorArgb, artwork?.homePrimaryColorArgb) {
        Color(artwork?.homePrimaryColorArgb ?: match.homePrimaryColorArgb)
    }
    val awayBgColor = remember(
        match.awayPrimaryColorArgb,
        match.awaySecondaryColorArgb,
        artwork?.awayPrimaryColorArgb,
        artwork?.awaySecondaryColorArgb,
        homeBgColor
    ) {
        val candidatePrimary = Color(artwork?.awayPrimaryColorArgb ?: match.awayPrimaryColorArgb)
        val candidateSecondary = Color(artwork?.awaySecondaryColorArgb ?: match.awaySecondaryColorArgb)
        pickContrastingAwayColor(homeBgColor, candidatePrimary, candidateSecondary)
    }

    val restingBorder = when (match.broadcaster) {
        SportBroadcaster.DAZN -> SportDaznBorder
        SportBroadcaster.EUROSPORT -> SportEurosportCrimson.copy(alpha = 0.55f)
        SportBroadcaster.RAI_SPORT -> SportRaiBlue.copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.26f)
    }

    val crestSize = if (isWide) 64.dp else 54.dp
    val centerTileSize = if (isWide) 46.dp else 40.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(SportStageCardShape)
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = SportStageCardShape,
                borderWidth = 2.2.dp,
                restingBorderColor = restingBorder,
                restingBorderWidth = 1.0.dp
            )
            .testTag("home_sport_match_stage_${channel.streamId}")
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                homeBgColor,
                                blendWithBlack(homeBgColor, 0.12f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                awayBgColor,
                                blendWithBlack(awayBgColor, 0.12f)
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
                        0.0f to Color.Black.copy(alpha = 0.16f),
                        0.26f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.38f)
                    )
                )
        )

        if (match.broadcaster == SportBroadcaster.DAZN) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val beam = Path().apply {
                            moveTo(size.width * 0.74f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width, size.height * 0.18f)
                            close()
                        }
                        drawPath(beam, color = SportDaznVolt.copy(alpha = 0.22f))
                    }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = if (isLiveNow) 14.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = centerTileSize / 2 + 4.dp),
                contentAlignment = Alignment.Center
            ) {
                SportTeamCrest(
                    teamName = match.homeTeam,
                    badgeUrl = artwork?.homeBadgeUrl.orEmpty(),
                    surfaceColor = homeBgColor,
                    size = crestSize,
                    testTag = "home_sport_home_crest_${channel.streamId}"
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = centerTileSize / 2 + 4.dp),
                contentAlignment = Alignment.Center
            ) {
                SportTeamCrest(
                    teamName = match.awayTeam,
                    badgeUrl = artwork?.awayBadgeUrl.orEmpty(),
                    surfaceColor = awayBgColor,
                    size = crestSize,
                    testTag = "home_sport_away_crest_${channel.streamId}"
                )
            }
        }

        val instantDaznCompUrl = remember(match.competitionLabel, match.broadcaster, match.sportCategory) {
            SportsMatchArtworkClient.instantCompetitionBadges(
                competitionLabel = match.competitionLabel,
                broadcaster = match.broadcaster,
                sportCategory = match.sportCategory
            ).lightBgUrl
        }
        CenterCompetitionEmblemTile(
            competitionLabel = match.competitionLabel,
            competitionBadgeUrl = artwork?.competitionBadgeUrl?.ifBlank { instantDaznCompUrl } ?: instantDaznCompUrl,
            broadcaster = match.broadcaster,
            channelStreamId = channel.streamId,
            tileSize = centerTileSize,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = if (isLiveNow) 4.dp else 8.dp)
                .testTag("home_sport_center_tile_${channel.streamId}")
        )

        SportStageTopHeader(
            isLiveNow = isLiveNow,
            timeLabel = timeLabel,
            modifier = Modifier.align(Alignment.TopStart)
        )

        if (isLiveNow) {
            SportStageBottomProgressBar(
                progress = progress,
                broadcaster = match.broadcaster,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun SportStageTopHeader(
    isLiveNow: Boolean,
    timeLabel: String,
    modifier: Modifier = Modifier
) {
    val startTimeText = remember(timeLabel) {
        timeLabel.substringBefore('–').substringBefore('-').trim().take(10)
    }
    if (startTimeText.isBlank()) return

    Row(
        modifier = modifier
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(SportStagePillShape)
                .background(Color(0xD90B091E), SportStagePillShape)
                .border(0.8.dp, Color.White.copy(alpha = 0.22f), SportStagePillShape)
                .padding(horizontal = 9.dp, vertical = 3.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = startTimeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    letterSpacing = 0.3.sp
                ),
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SportStageBottomProgressBar(
    progress: Float,
    broadcaster: SportBroadcaster,
    modifier: Modifier = Modifier
) {
    val progressBrush = when (broadcaster) {
        SportBroadcaster.DAZN -> Brush.horizontalGradient(listOf(SportDaznVolt, Color(0xFFB4FF2A)))
        SportBroadcaster.SKY -> Brush.horizontalGradient(listOf(SportSkyRed, SportSkyBlue))
        SportBroadcaster.PRIME_VIDEO -> Brush.horizontalGradient(listOf(SportPrimeCyan, Color(0xFF56D9FF)))
        SportBroadcaster.APPLE_TV_MLS -> Brush.horizontalGradient(listOf(Color(0xFFD50032), Color.White))
        SportBroadcaster.COMO_TV -> Brush.horizontalGradient(listOf(Color(0xFF2CB5FF), Color.White))
        SportBroadcaster.TNT_SPORTS -> Brush.horizontalGradient(listOf(Color(0xFFFF1E8E), Color(0xFF8C52FF)))
        SportBroadcaster.BEIN_SPORTS -> Brush.horizontalGradient(listOf(Color(0xFFA259FF), Color(0xFFE0B3FF)))
        SportBroadcaster.ESPN -> Brush.horizontalGradient(listOf(Color(0xFFFF2438), Color(0xFFFF8A80)))
        SportBroadcaster.EUROSPORT -> Brush.horizontalGradient(listOf(SportEurosportCrimson, Color(0xFFFF6A88)))
        else -> AetherWavyProgressGradient
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .height(3.8.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.24f))
    ) {
        val safeProgress = if (progress.isFinite()) progress.coerceIn(0.06f, 1f) else 0.06f
        Box(
            modifier = Modifier
                .fillMaxWidth(safeProgress)
                .height(3.8.dp)
                .clip(CircleShape)
                .background(progressBrush)
        )
    }
}

/**
 * Broadcaster-themed sports stage for live/scheduled non-match broadcasts (e.g. Formula 1 on Sky
 * Sport F1, MotoGP, Sky Sport 24, Zona DAZN studio, Como TV shows, Prime/Apple/Foreign channels).
 */
@Composable
internal fun SportBroadcasterChannelStage(
    channel: Channel,
    broadcaster: SportBroadcaster,
    broadcasterLabel: String = "",
    competitionLabel: String = "",
    badgeText: String = "",
    isLiveNow: Boolean,
    progress: Float,
    focused: Boolean,
    stageHeight: Dp,
    modifier: Modifier = Modifier,
    timeLabel: String = "",
    resolvedLightBadgeUrl: String = "",
    resolvedDarkBadgeUrl: String = ""
) {
    val bgBrush = remember(broadcaster, focused) {
        when (broadcaster) {
            SportBroadcaster.DAZN -> Brush.linearGradient(
                if (focused) listOf(Color(0xFF141B18), Color(0xFF0A0F0E))
                else listOf(SportDaznCharcoal, SportDaznObsidian)
            )
            SportBroadcaster.SKY,
            SportBroadcaster.PRIME_VIDEO,
            SportBroadcaster.APPLE_TV_MLS,
            SportBroadcaster.COMO_TV,
            SportBroadcaster.TNT_SPORTS,
            SportBroadcaster.BEIN_SPORTS,
            SportBroadcaster.MOVISTAR,
            SportBroadcaster.CANAL_PLUS,
            SportBroadcaster.ESPN,
            SportBroadcaster.FOX_SPORTS,
            SportBroadcaster.PARAMOUNT -> {
                val t = networkThemeFor(broadcaster)
                Brush.linearGradient(if (focused) t.bgFocused else t.bgResting)
            }
            SportBroadcaster.EUROSPORT -> Brush.linearGradient(listOf(Color(0xFF142159), SportEurosportNavy))
            SportBroadcaster.RAI_SPORT -> Brush.linearGradient(listOf(Color(0xFF13367A), SportRaiDeep))
            else -> Brush.verticalGradient(listOf(Color(0xFF192458), Color(0xFF0B1130)))
        }
    }

    val restingBorder = when (broadcaster) {
        SportBroadcaster.DAZN -> SportDaznBorder
        SportBroadcaster.EUROSPORT -> SportEurosportCrimson.copy(alpha = 0.45f)
        SportBroadcaster.RAI_SPORT -> SportRaiBlue.copy(alpha = 0.45f)
        SportBroadcaster.OTHER, SportBroadcaster.FOREIGN_SPORT, SportBroadcaster.MEDIASET, SportBroadcaster.SPORTITALIA -> Color(0x3D8A80FF)
        else -> networkThemeFor(broadcaster).borderColor
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(SportStageCardShape)
            .background(brush = bgBrush, shape = SportStageCardShape)
            .drawBehind {
                when (broadcaster) {
                    SportBroadcaster.DAZN -> {
                        val slash = Path().apply {
                            moveTo(size.width * 0.68f, size.height)
                            lineTo(size.width, size.height * 0.28f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(slash, color = SportDaznVoltSoft)
                        drawLine(
                            color = SportDaznVolt.copy(alpha = 0.72f),
                            start = Offset(size.width * 0.68f, size.height),
                            end = Offset(size.width, size.height * 0.28f),
                            strokeWidth = 4f
                        )
                    }
                    SportBroadcaster.OTHER, SportBroadcaster.FOREIGN_SPORT, SportBroadcaster.MEDIASET, SportBroadcaster.SPORTITALIA -> Unit
                    else -> {
                        val beamColor = if (broadcaster == SportBroadcaster.EUROSPORT) {
                            SportEurosportCrimson
                        } else if (broadcaster == SportBroadcaster.RAI_SPORT) {
                            SportRaiBlue
                        } else {
                            networkThemeFor(broadcaster).beamPrimary
                        }
                        val slash = Path().apply {
                            moveTo(size.width * 0.48f, 0f)
                            lineTo(size.width * 0.76f, 0f)
                            lineTo(size.width * 0.96f, size.height)
                            lineTo(size.width * 0.68f, size.height)
                            close()
                        }
                        drawPath(
                            slash,
                            brush = Brush.verticalGradient(
                                listOf(
                                    beamColor.copy(
                                        alpha = if (broadcaster == SportBroadcaster.COMO_TV) 0.08f else 0.32f
                                    ),
                                    Color.Transparent
                                )
                            )
                        )
                    }
                }
            }
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = SportStageCardShape,
                borderWidth = 2.0.dp,
                restingBorderColor = restingBorder,
                restingBorderWidth = 0.9.dp
            )
    ) {
        // ONLY the start time in top-left (NO sport discipline top-right, NO channel logo)
        SportStageTopHeader(
            isLiveNow = isLiveNow,
            timeLabel = timeLabel,
            modifier = Modifier.align(Alignment.TopStart)
        )

        val isLightSurface = broadcaster == SportBroadcaster.COMO_TV
        val nonMatchInstantBadges = remember(
            competitionLabel,
            broadcaster,
            channel.name,
            channel.categoryName,
            resolvedLightBadgeUrl,
            resolvedDarkBadgeUrl
        ) {
            val instant = if (competitionLabel.isBlank()) {
                SportsMatchArtworkClient.CompetitionBadges()
            } else {
                val sportCat = SportMatchParser.detectSportCategory(
                    competitionLabel = competitionLabel,
                    combinedContext = "$competitionLabel ${channel.name} ${channel.categoryName}"
                )
                SportsMatchArtworkClient.instantCompetitionBadges(
                    competitionLabel = competitionLabel,
                    broadcaster = broadcaster,
                    sportCategory = sportCat
                )
            }
            SportsMatchArtworkClient.CompetitionBadges(
                lightBgUrl = resolvedLightBadgeUrl.ifBlank { instant.lightBgUrl },
                darkBgUrl = resolvedDarkBadgeUrl.ifBlank { instant.darkBgUrl }
            )
        }
        var compDarkFailed by remember(nonMatchInstantBadges.darkBgUrl) { mutableStateOf(false) }
        var compLightFailed by remember(nonMatchInstantBadges.lightBgUrl) { mutableStateOf(false) }
        val showLightOnWhite = isLightSurface && nonMatchInstantBadges.lightBgUrl.isNotBlank() && !compLightFailed
        val showCompDark = !isLightSurface && nonMatchInstantBadges.darkBgUrl.isNotBlank() && !compDarkFailed
        val showCompLight = !isLightSurface && !showCompDark && nonMatchInstantBadges.lightBgUrl.isNotBlank() && !compLightFailed

        // Center: TheSportsDB / ESPN competition emblem or clean event label (transparent, NO white box, NEVER channel logo)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (showLightOnWhite) {
                Box(
                    modifier = Modifier
                        .height(56.dp)
                        .widthIn(min = 56.dp, max = 128.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = rememberBoundedImageRequest(nonMatchInstantBadges.lightBgUrl, 240, 140, allowRgb565 = false),
                        contentDescription = competitionLabel,
                        contentScale = ContentScale.Fit,
                        onError = { compLightFailed = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_sport_broadcaster_competition_logo_${channel.streamId}")
                    )
                }
            } else if (showCompDark) {
                Box(
                    modifier = Modifier
                        .height(56.dp)
                        .widthIn(min = 56.dp, max = 128.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AutoContrastTransparentLogo(
                        url = nonMatchInstantBadges.darkBgUrl,
                        contentDescription = competitionLabel,
                        widthPx = 240,
                        heightPx = 140,
                        onError = { compDarkFailed = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_sport_broadcaster_competition_logo_${channel.streamId}")
                    )
                }
            } else if (showCompLight) {
                Box(
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 56.dp, max = 124.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AutoContrastTransparentLogo(
                        url = nonMatchInstantBadges.lightBgUrl,
                        contentDescription = competitionLabel,
                        widthPx = 240,
                        heightPx = 140,
                        onError = { compLightFailed = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_sport_broadcaster_competition_logo_${channel.streamId}")
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isLightSurface) Color(0x140057B8) else Color(0x990B091E),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            0.9.dp,
                            if (isLightSurface) Color(0x360057B8) else Color.White.copy(alpha = 0.22f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = competitionLabel.ifBlank { channel.name },
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (isLightSurface) Color(0xFF0B1A3A) else AetherWhite,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isLiveNow) {
            SportStageBottomProgressBar(
                progress = progress,
                broadcaster = broadcaster,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/**
 * Frameless Sky Sport standby stage for Sky Sport 251–259 channels when there is
 * NO active live programming in EPG. Displays ONLY the official Sky Sport logo PNG fitted
 * proportionally on the exact Sky Sport electric royal-blue radiant background
 * (NO watermark underneath, NO white box).
 */
@Composable
internal fun SkySportStandbyStage(
    channel: Channel,
    channelNumber: Int,
    focused: Boolean,
    stageHeight: Dp,
    modifier: Modifier = Modifier
) {
    val topBarBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFE10600), Color(0xFF1D6BFF))
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(SportStageCardShape)
            .drawBehind {
                // Base Sky Sport deep sapphire -> royal blue diagonal sweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF00145E), Color(0xFF023CC8), Color(0xFF001972)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                // Upper-right luminous electric blue spotlight matching the official Sky Sport backdrop
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF0B78FF),
                            0.36f to Color(0xE60454EB),
                            0.78f to Color(0x00012CB0)
                        ),
                        center = Offset(size.width * 0.62f, size.height * 0.16f),
                        radius = size.maxDimension * 0.78f
                    )
                )
                // Bottom-left deep sapphire corner vignette for authentic Sky Sport depth
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xD9000E46),
                            0.70f to Color(0x00001256)
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.88f),
                        radius = size.maxDimension * 0.66f
                    )
                )
            }
            .aetherDynamicFocusBorder(
                focused = focused,
                shape = SportStageCardShape,
                borderWidth = 2.0.dp,
                restingBorderColor = Color(0x7A4C9AFF),
                restingBorderWidth = 0.9.dp
            )
            .testTag("home_sport_sky_standby_stage_${channel.streamId}")
    ) {
        // Subtle Sky Sport top accent hairline
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(topBarBrush)
        )

        // Official Sky Sport 2026 transparent logo fitted proportionally to the card (untouched, nothing underneath)
        Image(
            painter = painterResource(id = R.drawable.ic_sky_sport_logo),
            contentDescription = "Sky Sport $channelNumber",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .fillMaxWidth(0.72f)
                .heightIn(max = stageHeight * 0.44f)
                .testTag("home_sport_sky_standby_logo_$channelNumber")
        )
    }
}

/**
 * Shared frameless transparent logo renderer with automatic dark-logo contrast protection.
 * Renders directly onto the card's existing background (ZERO white box) and automatically
 * inverts/lifts dark monochrome logos so they remain crisp and legible on dark surfaces.
 */
@Composable
internal fun AutoContrastTransparentLogo(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    widthPx: Int = 220,
    heightPx: Int = 140,
    onError: () -> Unit = {}
) {
    val context = LocalContext.current
    var contrastMode by remember(url, contentDescription) {
        mutableStateOf(
            if (KnownDarkCrestTeamsRegex.containsMatchIn(contentDescription)) {
                CrestContrastMode.INVERT_WHITE
            } else {
                CrestContrastMode.NORMAL
            }
        )
    }
    val request = remember(context, url, widthPx, heightPx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(widthPx, heightPx)
            .precision(Precision.INEXACT)
            .allowRgb565(false)
            .allowHardware(false)
            .fetcherDispatcher(Dispatchers.IO)
            .decoderDispatcher(Dispatchers.Default)
            .crossfade(false)
            .build()
    }
    val activeFilter = when (contrastMode) {
        CrestContrastMode.INVERT_WHITE -> ColorFilter.tint(Color.White, BlendMode.SrcIn)
        CrestContrastMode.LIFT_BRIGHTNESS -> BrightLiftColorFilter
        CrestContrastMode.NORMAL -> null
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        colorFilter = activeFilter,
        onSuccess = { success ->
            if (contrastMode == CrestContrastMode.NORMAL) {
                val bmp = (success.result.drawable as? BitmapDrawable)?.bitmap
                if (bmp != null) {
                    val detected = runCatching { analyzeDarkCrestContrast(bmp) }
                        .getOrDefault(CrestContrastMode.NORMAL)
                    if (detected != CrestContrastMode.NORMAL) {
                        contrastMode = detected
                    }
                }
            }
        },
        onError = { onError() },
        modifier = modifier
    )
}

private enum class CrestContrastMode {
    NORMAL,
    INVERT_WHITE,
    LIFT_BRIGHTNESS
}

private val KnownDarkCrestTeamsRegex = Regex(
    pattern = "\\b(juventus|juve|newcastle|udinese|cesena|ascoli|spezia|besiktas|paok|partizan|botafogo|santos|corinthians|atletico\\s*mineiro|sturm\\s*graz|lask|angela|derby\\s*county|fulham|notts\\s*county|spurs|tottenham|swansea|boavista|angers|sco\\s*angers)\\b",
    option = RegexOption.IGNORE_CASE
)

private val BrightLiftColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.42f, 0f, 0f, 0f, 26f,
            0f, 1.42f, 0f, 0f, 26f,
            0f, 0f, 1.42f, 0f, 26f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private fun analyzeDarkCrestContrast(bitmap: Bitmap): CrestContrastMode {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return CrestContrastMode.NORMAL
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
        bitmap.config == Bitmap.Config.HARDWARE
    ) {
        return CrestContrastMode.NORMAL
    }
    val stepX = (bitmap.width / 16).coerceAtLeast(1)
    val stepY = (bitmap.height / 16).coerceAtLeast(1)
    var lumSum = 0f
    var satSum = 0f
    var count = 0
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val px = bitmap.getPixel(x, y)
            val a = (px ushr 24) and 0xFF
            if (a >= 90) {
                val r = ((px ushr 16) and 0xFF) / 255f
                val g = ((px ushr 8) and 0xFF) / 255f
                val b = (px and 0xFF) / 255f
                lumSum += 0.2126f * r + 0.7152f * g + 0.0722f * b
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                satSum += if (maxC > 0f) (maxC - minC) / maxC else 0f
                count++
            }
            x += stepX
        }
        y += stepY
    }
    if (count < 8) return CrestContrastMode.NORMAL
    val avgLum = lumSum / count
    val avgSat = satSum / count
    return when {
        avgLum < 0.24f && avgSat < 0.24f -> CrestContrastMode.INVERT_WHITE
        avgLum < 0.22f -> CrestContrastMode.LIFT_BRIGHTNESS
        else -> CrestContrastMode.NORMAL
    }
}

@Composable
private fun SportTeamCrest(
    teamName: String,
    badgeUrl: String,
    surfaceColor: Color,
    size: Dp,
    testTag: String
) {
    val surfaceLum = remember(surfaceColor) { surfaceColor.luminance() }
    val isLightSurface = surfaceLum > 0.55f
    val isDarkSurface = surfaceLum < 0.35f
    var loadFailed by remember(badgeUrl) { mutableStateOf(false) }
    var contrastMode by remember(badgeUrl, surfaceColor, teamName) {
        mutableStateOf(
            if (isDarkSurface && KnownDarkCrestTeamsRegex.containsMatchIn(teamName)) {
                CrestContrastMode.INVERT_WHITE
            } else {
                CrestContrastMode.NORMAL
            }
        )
    }
    val showCrestImage = badgeUrl.isNotBlank() && !loadFailed
    val context = LocalContext.current
    val crestRequest = remember(context, badgeUrl) {
        ImageRequest.Builder(context)
            .data(badgeUrl)
            .size(220, 220)
            .precision(Precision.INEXACT)
            .allowRgb565(false)
            .allowHardware(false)
            .fetcherDispatcher(Dispatchers.IO)
            .decoderDispatcher(Dispatchers.Default)
            .crossfade(false)
            .build()
    }
    val activeColorFilter = when (contrastMode) {
        CrestContrastMode.INVERT_WHITE -> ColorFilter.tint(Color.White, BlendMode.SrcIn)
        CrestContrastMode.LIFT_BRIGHTNESS -> BrightLiftColorFilter
        CrestContrastMode.NORMAL -> null
    }

    Box(
        modifier = Modifier
            .size(size)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (showCrestImage) {
            AsyncImage(
                model = crestRequest,
                contentDescription = teamName,
                contentScale = ContentScale.Fit,
                colorFilter = activeColorFilter,
                onSuccess = { success ->
                    if (isDarkSurface && contrastMode == CrestContrastMode.NORMAL) {
                        val bmp = (success.result.drawable as? BitmapDrawable)?.bitmap
                        if (bmp != null) {
                            val detected = runCatching { analyzeDarkCrestContrast(bmp) }
                                .getOrDefault(CrestContrastMode.NORMAL)
                            if (detected != CrestContrastMode.NORMAL) {
                                contrastMode = detected
                            }
                        }
                    }
                },
                onError = { loadFailed = true },
                modifier = Modifier.size(size - 2.dp)
            )
        } else {
            val monogram = remember(teamName) { SportMatchParser.buildTeamMonogram(teamName) }
            val shieldBg = if (isLightSurface) Color(0xFF0E182B).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.16f)
            val shieldBorder = if (isLightSurface) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.42f)
            Box(
                modifier = Modifier
                    .size(size - 6.dp)
                    .clip(CircleShape)
                    .background(shieldBg, CircleShape)
                    .border(1.4.dp, shieldBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = monogram,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        letterSpacing = 0.6.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = AetherWhite,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CenterCompetitionEmblemTile(
    competitionLabel: String,
    competitionBadgeUrl: String = "",
    broadcaster: SportBroadcaster,
    channelStreamId: String = "",
    tileSize: Dp,
    modifier: Modifier = Modifier
) {
    val compUpper = competitionLabel.uppercase()
    val (tileBg, primaryText, secondaryText, accentStripe) = when {
        // Non-football sports MUST be checked BEFORE Football so "Serie A1 Volley",
        // "LBA Serie A Basket", "Rugby Champions", "CEV Champions", "Premiership Rugby" never collide with Football!
        compUpper.contains("VOLLEY") || compUpper.contains("SUPERLEGA") || compUpper.contains("CEV") -> Quadruple(
            Color(0xFF0A2766), "VOL", "VOLLEY", listOf(Color(0xFF00B4FF), Color(0xFFFFD54F))
        )
        compUpper.contains("WNBA") -> Quadruple(
            Color(0xFF18181B), "WNBA", "BASKET", listOf(Color(0xFFFF6D00), Color.White)
        )
        compUpper.contains("NBA") -> Quadruple(
            Color(0xFF17408B), "NBA", "BASKET", listOf(Color(0xFFC9082A), Color.White)
        )
        compUpper.contains("EUROLEGA") -> Quadruple(
            Color(0xFF1A120E), "EL", "BASKET", listOf(Color(0xFFFF6B00), Color.White)
        )
        compUpper.contains("EUROCUP") -> Quadruple(
            Color(0xFF10203E), "EC", "BASKET", listOf(Color(0xFF00B0FF), Color(0xFFFF6B00))
        )
        compUpper.contains("BASKET") || compUpper.contains("LBA") || compUpper.contains("ACB") -> Quadruple(
            Color(0xFF0B2559), "LBA", "BASKET", listOf(Color(0xFF009246), Color.White, Color(0xFFCE2B37))
        )
        compUpper.contains("6 NAZIONI") || compUpper.contains("URC") || compUpper.contains("TOP 14") || compUpper.contains("RUGBY") -> Quadruple(
            Color(0xFF082D26), "RUG", "RUGBY", listOf(Color(0xFF00C853), Color.White)
        )
        compUpper.contains("TENNIS") || compUpper.contains("ATP") || compUpper.contains("WTA") ||
            compUpper.contains("WIMBLEDON") || compUpper.contains("ROLAND GARROS") ||
            compUpper.contains("AUSTRALIAN OPEN") || compUpper.contains("DAVIS CUP") -> Quadruple(
            Color(0xFF0C3B2E), "TEN", "TENNIS", listOf(Color(0xFFC6FF00), Color.White)
        )
        compUpper.contains("NFL") -> Quadruple(
            Color(0xFF013369), "NFL", "FOOTB", listOf(Color(0xFFD50A0A), Color.White)
        )
        compUpper.contains("NHL") -> Quadruple(
            Color(0xFF111318), "NHL", "HOCKEY", listOf(Color(0xFFB0BEC5), Color.White)
        )
        compUpper.contains("MLB") -> Quadruple(
            Color(0xFF002D72), "MLB", "BASEB", listOf(Color(0xFFD50032), Color.White)
        )
        compUpper.contains("HANDBALL") || compUpper.contains("EHF") -> Quadruple(
            Color(0xFF0C234B), "EHF", "HAND", listOf(Color(0xFF00B4FF), Color.White)
        )
        compUpper == "F1" || compUpper.contains("FORMULA 1") -> Quadruple(
            Color(0xFF141418), "F1", "MOTOR", listOf(Color(0xFFE10600), Color.White)
        )
        compUpper.contains("MOTOGP") -> Quadruple(
            Color(0xFF151519), "MGP", "MOTOR", listOf(Color(0xFFE5002B), Color.White)
        )
        compUpper == "SBK" || compUpper.contains("SUPERBIKE") -> Quadruple(
            Color(0xFF151519), "SBK", "MOTOR", listOf(Color(0xFFFF1744), Color.White)
        )
        compUpper.contains("UFC") -> Quadruple(
            Color(0xFF141416), "UFC", "MMA", listOf(Color(0xFFD20A0A), Color.White)
        )
        compUpper.contains("SERIE A") -> Quadruple(
            Color(0xFF0072FF), "A", "SERIE A", listOf(Color(0xFF009246), Color.White, Color(0xFFCE2B37))
        )
        compUpper.contains("SERIE B") -> Quadruple(
            Color(0xFF0D286B), "B", "SERIE B", listOf(Color(0xFF009246), Color.White, Color(0xFFCE2B37))
        )
        compUpper.contains("SERIE C") -> Quadruple(
            Color(0xFF0A245E), "C", "SERIE C", listOf(Color(0xFF009246), Color.White, Color(0xFFCE2B37))
        )
        compUpper.contains("CHAMPIONS") -> Quadruple(
            Color(0xFF081B54), "UCL", "CHAMP", listOf(Color(0xFF42A5FF), Color.White)
        )
        compUpper.contains("EUROPA") -> Quadruple(
            Color(0xFF121215), "UEL", "EUROPA", listOf(Color(0xFFF36F21), Color(0xFFFFA726))
        )
        compUpper.contains("CONFERENCE") -> Quadruple(
            Color(0xFF101412), "UECL", "CONF", listOf(Color(0xFF00C853), Color(0xFF69F0AE))
        )
        compUpper.contains("COPPA ITALIA") -> Quadruple(
            Color(0xFF09255E), "CI", "COPPA", listOf(Color(0xFF009246), Color.White, Color(0xFFCE2B37))
        )
        compUpper.contains("PREMIER") -> Quadruple(
            Color(0xFF38003C), "EPL", "PREMIER", listOf(Color(0xFF00FF85), Color(0xFF04F5FF))
        )
        compUpper.contains("CHAMPIONSHIP") -> Quadruple(
            Color(0xFF0B2358), "EFL", "CHAMP", listOf(Color(0xFF2896FF), Color.White)
        )
        compUpper.contains("LALIGA") -> Quadruple(
            Color(0xFFFF4B44), "LL", "LALIGA", listOf(Color.White, Color(0xFFFFD6D4))
        )
        compUpper.contains("BUNDESLIGA") -> Quadruple(
            Color(0xFFD20515), "BL", "BUNDES", listOf(Color.White, Color(0xFFFFC1C6))
        )
        compUpper.contains("LIGUE 1") -> Quadruple(
            Color(0xFF091C3E), "L1", "LIGUE 1", listOf(Color(0xFFCDFB0A), Color.White)
        )
        compUpper.contains("PRO LEAGUE") -> Quadruple(
            Color(0xFF141824), "JPL", "BELGIO", listOf(Color(0xFF111111), Color(0xFFFFD600), Color(0xFFE53935))
        )
        compUpper.contains("EREDIVISIE") -> Quadruple(
            Color(0xFF0C224A), "ERE", "NL", listOf(Color(0xFFFF6D00), Color.White)
        )
        compUpper.contains("SCOTTISH") -> Quadruple(
            Color(0xFF0A245C), "SPFL", "SCOT", listOf(Color(0xFF29B6F6), Color.White)
        )
        compUpper.contains("PORTUGAL") -> Quadruple(
            Color(0xFF0E3B2E), "LP", "PORT", listOf(Color(0xFF009944), Color(0xFFD91E2A))
        )
        compUpper.contains("MLS") -> Quadruple(
            Color(0xFF10131C), "MLS", "USA", listOf(Color(0xFFD50032), Color.White)
        )
        compUpper.contains("LIBERTADORES") -> Quadruple(
            Color(0xFF191512), "LIB", "CONMEB", listOf(Color(0xFFD4AF37), Color(0xFFFFE082))
        )
        compUpper.contains("SAUDI") -> Quadruple(
            Color(0xFF063D24), "RSL", "SAUDI", listOf(Color(0xFF00C853), Color.White)
        )
        compUpper.contains("SUPER LIG") -> Quadruple(
            Color(0xFF9E0B1A), "SL", "TUR", listOf(Color.White, Color(0xFFFF6B6B))
        )
        broadcaster == SportBroadcaster.DAZN -> Quadruple(
            SportDaznObsidian, "DAZN", "LIVE", listOf(SportDaznVolt, SportDaznVolt)
        )
        else -> Quadruple(
            Color(0xFF10132A), "VS", "LIVE", listOf(AetherTeal, Color(0xFF6B5EFF))
        )
    }

    val isDaznTile = primaryText == "DAZN"
    var logoFailed by remember(competitionBadgeUrl) { mutableStateOf(false) }
    val showOfficialCompetitionLogo = competitionBadgeUrl.isNotBlank() && !logoFailed

    if (showOfficialCompetitionLogo) {
        Box(
            modifier = modifier
                .size(tileSize + 6.dp),
            contentAlignment = Alignment.Center
        ) {
            AutoContrastTransparentLogo(
                url = competitionBadgeUrl,
                contentDescription = competitionLabel.ifBlank { primaryText },
                widthPx = 180,
                heightPx = 180,
                onError = { logoFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_sport_center_competition_logo_$channelStreamId")
            )
        }
    } else {
        Column(
            modifier = modifier
                .size(tileSize)
                .shadow(elevation = 6.dp, shape = SportCenterTileShape, clip = false)
                .clip(SportCenterTileShape)
                .background(tileBg, SportCenterTileShape)
                .border(
                    width = 1.2.dp,
                    color = if (isDaznTile) SportDaznVolt.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.32f),
                    shape = SportCenterTileShape
                )
                .padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = primaryText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = if (primaryText.length <= 2) 15.sp else 9.5.sp,
                    lineHeight = if (primaryText.length <= 2) 15.sp else 10.5.sp,
                    letterSpacing = (-0.2).sp
                ),
                fontWeight = FontWeight.Black,
                color = if (isDaznTile) SportDaznVolt else AetherWhite,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 6.5.sp,
                    lineHeight = 7.sp,
                    letterSpacing = 0.2.sp
                ),
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.90f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(tileSize * 0.62f)
                    .height(2.4.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(accentStripe))
            )
        }
    }
}

@Composable
internal fun SportBroadcasterBadge(
    broadcaster: SportBroadcaster,
    customLabel: String = "",
    modifier: Modifier = Modifier
) {
    when (broadcaster) {
        SportBroadcaster.DAZN -> {
            SimpleBrandBadge(
                label = "DAZN",
                bg = SportDaznObsidian.copy(alpha = 0.92f),
                border = SportDaznVolt.copy(alpha = 0.88f),
                ink = SportDaznVolt,
                modifier = modifier
            )
        }
        SportBroadcaster.SKY -> {
            Row(
                modifier = modifier
                    .clip(RoundedCornerShape(6.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(SportSkyRoyal)
                        .padding(horizontal = 5.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = "sky",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = (-0.2).sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = AetherWhite,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .background(SportSkyRed)
                        .padding(horizontal = 5.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = "sport",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = 0.1.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 1
                    )
                }
            }
        }
        SportBroadcaster.PRIME_VIDEO -> {
            SimpleBrandBadge(
                label = "prime video",
                bg = SportPrimeDeep.copy(alpha = 0.94f),
                border = SportPrimeCyan.copy(alpha = 0.85f),
                ink = SportPrimeCyan,
                modifier = modifier
            )
        }
        SportBroadcaster.APPLE_TV_MLS -> {
            Row(
                modifier = modifier
                    .clip(RoundedCornerShape(6.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(6.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xEE0D0E12))
                        .padding(horizontal = 5.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = "tv+",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = AetherWhite,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xFFD50032))
                        .padding(horizontal = 5.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = "MLS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Black,
                        color = AetherWhite,
                        maxLines = 1
                    )
                }
            }
        }
        SportBroadcaster.COMO_TV -> {
            SimpleBrandBadge(
                label = "COMO TV",
                bg = Color(0xEE00347A),
                border = Color(0xFF4FC3FF).copy(alpha = 0.88f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.TNT_SPORTS -> {
            SimpleBrandBadge(
                label = "TNT",
                bg = Color(0xEE2B0854),
                border = Color(0xFFFF2A9D).copy(alpha = 0.88f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.BEIN_SPORTS -> {
            SimpleBrandBadge(
                label = "beIN",
                bg = Color(0xEE4C1D8A),
                border = Color(0xFFD2A6FF).copy(alpha = 0.85f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.MOVISTAR -> {
            SimpleBrandBadge(
                label = "M+",
                bg = Color(0xEE002A5C),
                border = Color(0xFF00B4F0).copy(alpha = 0.88f),
                ink = Color(0xFF4CD6FF),
                modifier = modifier
            )
        }
        SportBroadcaster.CANAL_PLUS -> {
            SimpleBrandBadge(
                label = "CANAL+",
                bg = Color(0xEE0B0C10),
                border = Color.White.copy(alpha = 0.78f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.ESPN -> {
            SimpleBrandBadge(
                label = "ESPN",
                bg = Color(0xEEB80D1C),
                border = Color.White.copy(alpha = 0.45f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.FOX_SPORTS -> {
            SimpleBrandBadge(
                label = "FOX",
                bg = Color(0xEE05255C),
                border = Color(0xFFFFC107).copy(alpha = 0.85f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.PARAMOUNT -> {
            SimpleBrandBadge(
                label = "PARAMOUNT+",
                bg = Color(0xEE002C7A),
                border = Color(0xFF54B6FF).copy(alpha = 0.85f),
                ink = AetherWhite,
                fontSizeSp = 8f,
                modifier = modifier
            )
        }
        SportBroadcaster.EUROSPORT -> {
            SimpleBrandBadge(
                label = "EUROSPORT",
                bg = SportEurosportNavy.copy(alpha = 0.92f),
                border = SportEurosportCrimson.copy(alpha = 0.85f),
                ink = AetherWhite,
                fontSizeSp = 8.5f,
                modifier = modifier
            )
        }
        SportBroadcaster.RAI_SPORT -> {
            SimpleBrandBadge(
                label = "Rai Sport",
                bg = SportRaiDeep.copy(alpha = 0.92f),
                border = SportRaiBlue.copy(alpha = 0.85f),
                ink = AetherWhite,
                modifier = modifier
            )
        }
        SportBroadcaster.SPORTITALIA -> {
            SimpleBrandBadge(
                label = "SPORTITALIA",
                bg = Color(0xEE0E1C3D),
                border = Color(0xFFFF6D00).copy(alpha = 0.85f),
                ink = AetherWhite,
                fontSizeSp = 8f,
                modifier = modifier
            )
        }
        SportBroadcaster.MEDIASET -> {
            SimpleBrandBadge(
                label = "MEDIASET",
                bg = Color(0xE6101B46),
                border = Color.White.copy(alpha = 0.28f),
                ink = AetherWhite,
                fontSizeSp = 8.5f,
                modifier = modifier
            )
        }
        SportBroadcaster.FOREIGN_SPORT -> {
            if (customLabel.isNotBlank()) {
                SimpleBrandBadge(
                    label = customLabel,
                    bg = Color(0xE60E152E),
                    border = Color.White.copy(alpha = 0.36f),
                    ink = AetherWhite,
                    fontSizeSp = 8.5f,
                    modifier = modifier
                )
            }
        }
        SportBroadcaster.OTHER -> Unit
    }
}

@Composable
private fun SimpleBrandBadge(
    label: String,
    bg: Color,
    border: Color,
    ink: Color,
    fontSizeSp: Float = 9.2f,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(0.95.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.5.dp, vertical = 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = fontSizeSp.sp,
                letterSpacing = 0.45.sp
            ),
            fontWeight = FontWeight.Black,
            color = ink,
            maxLines = 1
        )
    }
}

private fun networkThemeFor(broadcaster: SportBroadcaster): NetworkBroadcastTheme = when (broadcaster) {
    SportBroadcaster.SKY -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF031B7A), Color(0xFF0A3EC9), Color(0xFF021669)),
        bgFocused = listOf(Color(0xFF04228F), Color(0xFF0B46DA), Color(0xFF031C7A)),
        beamPrimary = Color(0xFF40B4FF),
        beamSecondary = Color(0xFF1E7BFF),
        topLineColors = listOf(SportSkyBlue, SportSkyRed),
        borderColor = SportSkyBorder
    )
    SportBroadcaster.PRIME_VIDEO -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF041428), Color(0xFF0A3A66), Color(0xFF041224)),
        bgFocused = listOf(Color(0xFF061B36), Color(0xFF0E4980), Color(0xFF05182E)),
        beamPrimary = Color(0xFF00C4FF),
        beamSecondary = SportPrimeCyan,
        topLineColors = listOf(SportPrimeCyan, Color(0xFF7BE8FF)),
        borderColor = SportPrimeCyan.copy(alpha = 0.65f)
    )
    SportBroadcaster.APPLE_TV_MLS -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF0B0D14), Color(0xFF1F2333), Color(0xFF140A12)),
        bgFocused = listOf(Color(0xFF11141E), Color(0xFF292E42), Color(0xFF1E0D18)),
        beamPrimary = Color(0xFFFF244C),
        beamSecondary = Color(0xFFFFFFFF),
        topLineColors = listOf(Color(0xFFD50032), Color.White),
        borderColor = Color(0x88FF244C)
    )
    SportBroadcaster.COMO_TV -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFFFFFFFF), Color(0xFFF6F9FF), Color(0xFFFFFFFF)),
        bgFocused = listOf(Color(0xFFFFFFFF), Color(0xFFECF3FF), Color(0xFFFFFFFF)),
        beamPrimary = Color(0xFF0057B8),
        beamSecondary = Color(0xFF54CCFF),
        topLineColors = listOf(Color(0xFF0057B8), Color(0xFF2CB5FF)),
        borderColor = Color(0x550057B8),
        isLightSurface = true
    )
    SportBroadcaster.TNT_SPORTS -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF170533), Color(0xFF470D75), Color(0xFF14052C)),
        bgFocused = listOf(Color(0xFF1E0845), Color(0xFF5A1194), Color(0xFF1A073B)),
        beamPrimary = Color(0xFFFF2A9D),
        beamSecondary = Color(0xFF9C4DFF),
        topLineColors = listOf(Color(0xFFFF2A9D), Color(0xFF7C4DFF)),
        borderColor = Color(0x75FF2A9D)
    )
    SportBroadcaster.BEIN_SPORTS -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF24084A), Color(0xFF5B1E9B), Color(0xFF1E073E)),
        bgFocused = listOf(Color(0xFF2D0A5C), Color(0xFF6B24B5), Color(0xFF25094D)),
        beamPrimary = Color(0xFFC47BFF),
        beamSecondary = Color(0xFF7E3BD6),
        topLineColors = listOf(Color(0xFFC47BFF), Color.White),
        borderColor = Color(0x75C47BFF)
    )
    SportBroadcaster.MOVISTAR -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF00193B), Color(0xFF004F8C), Color(0xFF001533)),
        bgFocused = listOf(Color(0xFF00214D), Color(0xFF0061AB), Color(0xFF001B40)),
        beamPrimary = Color(0xFF00C8FF),
        beamSecondary = Color(0xFF0088CC),
        topLineColors = listOf(Color(0xFF00C8FF), Color(0xFF7AE8FF)),
        borderColor = Color(0x7500C8FF)
    )
    SportBroadcaster.CANAL_PLUS -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF0B0C10), Color(0xFF22242E), Color(0xFF0A0B0E)),
        bgFocused = listOf(Color(0xFF12141B), Color(0xFF2E313E), Color(0xFF101118)),
        beamPrimary = Color(0xFFFFFFFF),
        beamSecondary = Color(0xFFE51937),
        topLineColors = listOf(Color.White, Color(0xFFE51937)),
        borderColor = Color(0x66FFFFFF)
    )
    SportBroadcaster.ESPN -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF3B050B), Color(0xFF8C0D1B), Color(0xFF2E0409)),
        bgFocused = listOf(Color(0xFF4D0810), Color(0xFFA61121), Color(0xFF3D060C)),
        beamPrimary = Color(0xFFFF4D5E),
        beamSecondary = Color(0xFFD5001C),
        topLineColors = listOf(Color(0xFFFF384C), Color.White),
        borderColor = Color(0x75FF4D5E)
    )
    SportBroadcaster.FOX_SPORTS -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF04183B), Color(0xFF0C3E82), Color(0xFF031330)),
        bgFocused = listOf(Color(0xFF06204F), Color(0xFF104DA1), Color(0xFF051A40)),
        beamPrimary = Color(0xFFFFC933),
        beamSecondary = Color(0xFF2196F3),
        topLineColors = listOf(Color(0xFF2196F3), Color(0xFFFFC933)),
        borderColor = Color(0x75FFC933)
    )
    SportBroadcaster.PARAMOUNT -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF001C54), Color(0xFF004EC4), Color(0xFF001645)),
        bgFocused = listOf(Color(0xFF00246B), Color(0xFF005DE6), Color(0xFF001D59)),
        beamPrimary = Color(0xFF5CC4FF),
        beamSecondary = Color(0xFF1976D2),
        topLineColors = listOf(Color(0xFF5CC4FF), Color.White),
        borderColor = Color(0x755CC4FF)
    )
    else -> NetworkBroadcastTheme(
        bgResting = listOf(Color(0xFF031B7A), Color(0xFF0A3EC9), Color(0xFF021669)),
        bgFocused = listOf(Color(0xFF04228F), Color(0xFF0B46DA), Color(0xFF031C7A)),
        beamPrimary = Color(0xFF40B4FF),
        beamSecondary = Color(0xFF1E7BFF),
        topLineColors = listOf(SportSkyBlue, SportSkyRed),
        borderColor = SportSkyBorder
    )
}

private fun networkCompetitionLockup(
    competitionLabel: String,
    broadcaster: SportBroadcaster,
    sportCategory: SportCategory = SportCategory.OTHER
): Triple<String, String, String> {
    val upper = competitionLabel.uppercase()
    return when {
        // Non-football sports MUST be checked BEFORE Football so Rugby Champions / CEV Volley /
        // Serie A1 Volley / LBA Basket / Premiership Rugby / Tennis NEVER collide with Football!
        upper.contains("SUPERLEGA VOLLEY") -> Triple("SuperLega", "Volley", "ITALIA")
        upper.contains("SERIE A1 VOLLEY") -> Triple("Serie A1", "Volley", "ITALIA")
        upper.contains("CEV VOLLEY") || upper.contains("CEV CHAMPIONS") -> Triple("CEV", "Volley", "VOLLEY")
        upper.contains("RUGBY CHAMPIONS") -> Triple("Champions", "Cup", "RUGBY")
        upper.contains("PREMIERSHIP RUGBY") -> Triple("Premiership", "Rugby", "UK")
        upper.contains("URC RUGBY") -> Triple("URC", "Rugby", "RUGBY")
        upper.contains("TOP 14") -> Triple("Top 14", "Rugby", "FRA")
        upper.contains("6 NAZIONI") -> Triple("Six", "Nations", "RUGBY")
        upper.contains("WNBA") -> Triple("WNBA", "Live", "BASKET")
        upper.contains("NBA") -> Triple("NBA", "Live", "BASKET")
        upper.contains("EUROLEGA") -> Triple("Euro", "League", "BASKET")
        upper.contains("EUROCUP") -> Triple("Euro", "Cup", "BASKET")
        upper.contains("ACB BASKET") || upper.contains("LIGA ACB") -> Triple("Liga", "Endesa", "BASKET")
        upper.contains("LBA") || upper.contains("SERIE A BASKET") -> Triple("Serie A", "LBA Basket", "ITALIA")
        upper.contains("WIMBLEDON") -> Triple("Wimbledon", "Live", "TENNIS")
        upper.contains("ROLAND GARROS") -> Triple("Roland", "Garros", "TENNIS")
        upper.contains("AUSTRALIAN OPEN") -> Triple("Australian", "Open", "TENNIS")
        upper.contains("US OPEN") -> Triple("US Open", "Live", "TENNIS")
        upper.contains("DAVIS CUP") -> Triple("Davis", "Cup", "TENNIS")
        upper.contains("ATP FINALS") -> Triple("ATP", "Finals", "TENNIS")
        upper.contains("WTA") -> Triple("WTA", "Tour", "TENNIS")
        upper.contains("ATP") || upper.contains("TENNIS") -> Triple("ATP", "Tour", "TENNIS")
        upper.contains("NFL") -> Triple("NFL", "Live", "USA")
        upper.contains("NHL") -> Triple("NHL", "Hockey", "USA")
        upper.contains("MLB") -> Triple("MLB", "Baseball", "USA")
        upper.contains("HANDBALL") || upper.contains("EHF") -> Triple("EHF", "Handball", "HANDBALL")
        upper == "F1" || upper.contains("FORMULA 1") -> Triple("Formula 1", "Live", "MOTOR")
        upper.contains("MOTOGP") -> Triple("MotoGP", "Live", "MOTOR")
        upper == "SBK" || upper.contains("SUPERBIKE") -> Triple("Superbike", "Live", "MOTOR")
        upper.contains("UFC") -> Triple("UFC", "Fight Night", "MMA")
        // Football competitions
        upper.contains("PREMIER") -> Triple("Premier", "League", "EPL")
        upper.contains("CHAMPIONSHIP") -> Triple("EFL", "Champ.", "UK")
        upper.contains("CHAMPIONS") -> Triple("Champions", "League", "UEFA")
        upper.contains("EUROPA") -> Triple("Europa", "League", "UEFA")
        upper.contains("CONFERENCE") -> Triple("Conference", "League", "UEFA")
        upper.contains("MLS") -> Triple("MLS", "Season Pass", "USA")
        upper.contains("EREDIVISIE") -> Triple("Eredivisie", "Live", "NL")
        upper.contains("SCOTTISH") -> Triple("Scottish", "Premiership", "SPFL")
        upper.contains("LIBERTADORES") -> Triple("Copa", "Libertadores", "CONMEBOL")
        upper.contains("SUDAMERICANA") -> Triple("Copa", "Sudamericana", "CONMEBOL")
        upper.contains("SAUDI") -> Triple("Saudi Pro", "League", "RSL")
        upper.contains("PORTUGAL") -> Triple("Liga", "Portugal", "PT")
        upper.contains("PRO LEAGUE") -> Triple("Pro", "League", "BEL")
        upper.contains("SUPER LIG") -> Triple("Süper", "Lig", "TUR")
        upper.contains("SUPER LEAGUE") -> Triple("Super", "League", "GR")
        upper.contains("SERIE A") -> Triple("Serie A", "Enilive", "ITALIA")
        upper.contains("SERIE B") -> Triple("Serie B", "BKT", "ITALIA")
        upper.contains("SERIE C") -> Triple("Serie C", "NOW", "ITALIA")
        upper.contains("2. BUNDESLIGA") || upper.contains("BUNDESLIGA 2") -> Triple("2. Bundes", "liga", "GER")
        upper.contains("BUNDESLIGA") -> Triple("Bundes", "liga", "GER")
        upper.contains("LIGUE 2") -> Triple("Ligue 2", "BKT", "FRA")
        upper.contains("LIGUE 1") -> Triple("Ligue 1", "McDonald's", "FRA")
        upper.contains("LALIGA 2") -> Triple("LaLiga", "Hypermotion", "ESP")
        upper.contains("LALIGA") -> Triple("LaLiga", "EA Sports", "ESP")
        upper.contains("COPPA ITALIA") -> Triple("Coppa", "Italia", "ITALIA")
        upper.contains("FA CUP") -> Triple("Emirates", "FA Cup", "UK")
        broadcaster == SportBroadcaster.APPLE_TV_MLS -> Triple("MLS", "Season Pass", "APPLE TV+")
        broadcaster == SportBroadcaster.PRIME_VIDEO -> Triple("Prime", "Sport", "LIVE")
        broadcaster == SportBroadcaster.COMO_TV -> Triple("Como TV", "Sport", "LIVE")
        broadcaster == SportBroadcaster.SKY -> when (sportCategory) {
            SportCategory.TENNIS -> Triple("Sky Sport", "Tennis", "LIVE")
            SportCategory.BASKETBALL -> Triple("Sky Sport", "Basket", "LIVE")
            SportCategory.VOLLEYBALL -> Triple("Sky Sport", "Volley", "LIVE")
            SportCategory.RUGBY -> Triple("Sky Sport", "Rugby", "LIVE")
            SportCategory.MOTORSPORT -> Triple("Sky Sport", "Motori", "LIVE")
            SportCategory.HOCKEY -> Triple("Sky Sport", "Hockey", "LIVE")
            SportCategory.AMERICAN_FOOTBALL -> Triple("Sky Sport", "NFL", "LIVE")
            SportCategory.BASEBALL -> Triple("Sky Sport", "Baseball", "LIVE")
            SportCategory.HANDBALL -> Triple("Sky Sport", "Handball", "LIVE")
            SportCategory.COMBAT -> Triple("Sky Sport", "Combat", "LIVE")
            else -> Triple("Sky Sport", "Live", "SPORT")
        }
        else -> Triple("Live", "Match", "SPORT")
    }
}

private fun currentSportSeasonLabel(): String {
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    return if (month >= Calendar.JULY) {
        "$year-${year + 1}"
    } else {
        "${year - 1}-$year"
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun blendWithBlack(color: Color, fraction: Float): Color {
    val inv = (1f - fraction).coerceIn(0f, 1f)
    return Color(
        red = color.red * inv,
        green = color.green * inv,
        blue = color.blue * inv,
        alpha = color.alpha
    )
}

private fun pickContrastingAwayColor(home: Color, awayPrimary: Color, awaySecondary: Color): Color {
    if (colorDistance(home, awayPrimary) >= 0.28f) return awayPrimary
    if (colorDistance(home, awaySecondary) >= 0.24f) return awaySecondary
    return if (home.luminance() > 0.45f) Color(0xFF15192B) else Color(0xFFDCE7F3)
}

private fun colorDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return sqrt(dr * dr + dg * dg + db * db)
}
