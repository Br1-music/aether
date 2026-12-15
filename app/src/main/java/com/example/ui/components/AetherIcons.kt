package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Aether Lucide-Style Outline Icon Pack — 100% pure thin-stroke outline vector icons
 * with uniform line weight, rounded caps (`StrokeCap.Round`), rounded corners (`StrokeJoin.Round`),
 * and zero solid fills (matching Lucide / SF Symbols / Tabler aesthetics across TV, tablet & mobile).
 *
 * Active states keep the pure outline style and subtly step stroke weight from `1.7f` to `1.95f`
 * while pairing with the luminous violet/cyan pill highlight.
 */
object AetherIcons {

    private const val STROKE = 1.7f
    private const val STROKE_ACTIVE = 1.95f

    private fun buildIcon(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        width: Float = STROKE,
        block: PathBuilder.() -> Unit
    ) {
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    // ──────────────────────────────────────────────────────────────────────────
    // MAIN NAVIGATION SECTIONS (Pure Lucide Thin-Stroke Outlines)
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Home — Lucide `house` outline with gabled roof and clean doorway.
     */
    fun home(active: Boolean): ImageVector = if (active) homeActive else homeInactive

    private fun buildHomeIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            // Lucide house outer roof + walls
            moveTo(3.0f, 10.2f)
            lineTo(10.8f, 3.6f)
            quadTo(12.0f, 2.7f, 13.2f, 3.6f)
            lineTo(21.0f, 10.2f)
            moveTo(5.0f, 8.6f)
            lineTo(5.0f, 19.0f)
            quadTo(5.0f, 21.0f, 7.0f, 21.0f)
            lineTo(17.0f, 21.0f)
            quadTo(19.0f, 21.0f, 19.0f, 19.0f)
            lineTo(19.0f, 8.6f)
            // Clean rounded doorway
            moveTo(9.5f, 21.0f)
            lineTo(9.5f, 14.2f)
            quadTo(9.5f, 13.0f, 10.7f, 13.0f)
            lineTo(13.3f, 13.0f)
            quadTo(14.5f, 13.0f, 14.5f, 14.2f)
            lineTo(14.5f, 21.0f)
        }
    }

    private val homeInactive: ImageVector by lazy { buildHomeIcon("LucideHome", STROKE) }
    private val homeActive: ImageVector by lazy { buildHomeIcon("LucideHomeActive", STROKE_ACTIVE) }

    /**
     * Sport — Lucide `trophy` outline.
     */
    val sport: ImageVector by lazy {
        buildIcon("LucideTrophy") {
            strokePath {
                // Cup bowl
                moveTo(7.2f, 4.4f)
                lineTo(16.8f, 4.4f)
                lineTo(16.2f, 10.4f)
                curveTo(16.0f, 13.2f, 14.2f, 15.0f, 12.0f, 15.0f)
                curveTo(9.8f, 15.0f, 8.0f, 13.2f, 7.8f, 10.4f)
                close()
                // Left handle
                moveTo(7.4f, 6.2f)
                lineTo(4.6f, 6.2f)
                quadTo(3.6f, 6.2f, 3.8f, 7.4f)
                curveTo(4.0f, 9.6f, 5.3f, 11.2f, 7.7f, 11.4f)
                // Right handle
                moveTo(16.6f, 6.2f)
                lineTo(19.4f, 6.2f)
                quadTo(20.4f, 6.2f, 20.2f, 7.4f)
                curveTo(20.0f, 9.6f, 18.7f, 11.2f, 16.3f, 11.4f)
                // Stem & pedestal
                moveTo(12.0f, 15.0f)
                lineTo(12.0f, 19.2f)
                moveTo(8.2f, 19.8f)
                lineTo(15.8f, 19.8f)
            }
        }
    }

    /**
     * Canali (Live TV) — Lucide `tv` outline (rounded screen + classic top V antennas).
     */
    fun liveTv(active: Boolean): ImageVector = if (active) liveTvActive else liveTvInactive

    private fun buildLiveTvIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            // Lucide TV V-antennas
            moveTo(16.5f, 3.2f)
            lineTo(12.0f, 7.5f)
            lineTo(7.5f, 3.2f)
            // Rounded widescreen bezel
            moveTo(5.0f, 7.5f)
            lineTo(19.0f, 7.5f)
            quadTo(21.2f, 7.5f, 21.2f, 9.7f)
            lineTo(21.2f, 17.8f)
            quadTo(21.2f, 20.0f, 19.0f, 20.0f)
            lineTo(5.0f, 20.0f)
            quadTo(2.8f, 20.0f, 2.8f, 17.8f)
            lineTo(2.8f, 9.7f)
            quadTo(2.8f, 7.5f, 5.0f, 7.5f)
            close()
        }
    }

    private val liveTvInactive: ImageVector by lazy { buildLiveTvIcon("LucideTv", STROKE) }
    private val liveTvActive: ImageVector by lazy { buildLiveTvIcon("LucideTvActive", STROKE_ACTIVE) }

    /**
     * Film (VOD) — Lucide `film` outline with rounded sprocket frame.
     */
    fun movies(active: Boolean): ImageVector = if (active) moviesActive else moviesInactive

    private fun buildMoviesIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            moveTo(5.2f, 3.4f)
            lineTo(18.8f, 3.4f)
            quadTo(20.6f, 3.4f, 20.6f, 5.2f)
            lineTo(20.6f, 18.8f)
            quadTo(20.6f, 20.6f, 18.8f, 20.6f)
            lineTo(5.2f, 20.6f)
            quadTo(3.4f, 20.6f, 3.4f, 18.8f)
            lineTo(3.4f, 5.2f)
            quadTo(3.4f, 3.4f, 5.2f, 3.4f)
            close()
            // Side sprocket tracks
            moveTo(7.4f, 3.4f); lineTo(7.4f, 20.6f)
            moveTo(16.6f, 3.4f); lineTo(16.6f, 20.6f)
            moveTo(3.4f, 8.0f); lineTo(7.4f, 8.0f)
            moveTo(3.4f, 12.0f); lineTo(20.6f, 12.0f)
            moveTo(3.4f, 16.0f); lineTo(7.4f, 16.0f)
            moveTo(16.6f, 8.0f); lineTo(20.6f, 8.0f)
            moveTo(16.6f, 16.0f); lineTo(20.6f, 16.0f)
        }
    }

    private val moviesInactive: ImageVector by lazy { buildMoviesIcon("LucideFilm", STROKE) }
    private val moviesActive: ImageVector by lazy { buildMoviesIcon("LucideFilmActive", STROKE_ACTIVE) }

    /**
     * Serie TV — Lucide `layers` / stacked episode deck outline.
     */
    fun series(active: Boolean): ImageVector = if (active) seriesActive else seriesInactive

    private fun buildSeriesIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            // Back stacked card peeking top-right
            moveTo(7.4f, 6.2f)
            lineTo(7.4f, 5.2f)
            quadTo(7.4f, 3.8f, 8.8f, 3.8f)
            lineTo(19.2f, 3.8f)
            quadTo(20.6f, 3.8f, 20.6f, 5.2f)
            lineTo(20.6f, 14.6f)
            quadTo(20.6f, 16.0f, 19.2f, 16.0f)
            lineTo(18.0f, 16.0f)
            // Foreground rounded card
            moveTo(5.0f, 7.6f)
            lineTo(15.6f, 7.6f)
            quadTo(17.2f, 7.6f, 17.2f, 9.2f)
            lineTo(17.2f, 18.6f)
            quadTo(17.2f, 20.2f, 15.6f, 20.2f)
            lineTo(5.0f, 20.2f)
            quadTo(3.4f, 20.2f, 3.4f, 18.6f)
            lineTo(3.4f, 9.2f)
            quadTo(3.4f, 7.6f, 5.0f, 7.6f)
            close()
            // Subtle outline play triangle inside card
            moveTo(8.8f, 11.5f)
            lineTo(12.8f, 13.9f)
            lineTo(8.8f, 16.3f)
            close()
        }
    }

    private val seriesInactive: ImageVector by lazy { buildSeriesIcon("LucideSeries", STROKE) }
    private val seriesActive: ImageVector by lazy { buildSeriesIcon("LucideSeriesActive", STROKE_ACTIVE) }

    /**
     * Cerca online (TMDB Discover) — Lucide `search` outline with crisp discovery spark.
     */
    fun discover(active: Boolean): ImageVector = if (active) discoverActive else discoverInactive

    private fun buildDiscoverIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            moveTo(10.8f, 3.6f)
            arcTo(7.2f, 7.2f, 0f, true, true, 10.79f, 3.6f)
            close()
            moveTo(16.0f, 16.0f)
            lineTo(20.6f, 20.6f)
        }
    }

    private val discoverInactive: ImageVector by lazy { buildDiscoverIcon("LucideDiscover", STROKE) }
    private val discoverActive: ImageVector by lazy { buildDiscoverIcon("LucideDiscoverActive", STROKE_ACTIVE) }

    /**
     * Guida TV (EPG) — Lucide timeline outline blocks with vertical live spine.
     */
    fun tvGuide(active: Boolean): ImageVector = if (active) tvGuideActive else tvGuideInactive

    private fun buildTvGuideIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            moveTo(5.6f, 4.0f)
            lineTo(5.6f, 20.0f)
            // Row 1 block
            moveTo(10.0f, 4.8f); lineTo(19.6f, 4.8f); quadTo(20.8f, 4.8f, 20.8f, 6.0f)
            lineTo(20.8f, 7.4f); quadTo(20.8f, 8.6f, 19.6f, 8.6f); lineTo(10.0f, 8.6f)
            quadTo(8.8f, 8.6f, 8.8f, 7.4f); lineTo(8.8f, 6.0f); quadTo(8.8f, 4.8f, 10.0f, 4.8f); close()
            // Row 2 block
            moveTo(10.0f, 10.1f); lineTo(16.4f, 10.1f); quadTo(17.6f, 10.1f, 17.6f, 11.3f)
            lineTo(17.6f, 12.7f); quadTo(17.6f, 13.9f, 16.4f, 13.9f); lineTo(10.0f, 13.9f)
            quadTo(8.8f, 13.9f, 8.8f, 12.7f); lineTo(8.8f, 11.3f); quadTo(8.8f, 10.1f, 10.0f, 10.1f); close()
            // Row 3 block
            moveTo(10.0f, 15.4f); lineTo(18.4f, 15.4f); quadTo(19.6f, 15.4f, 19.6f, 16.6f)
            lineTo(19.6f, 18.0f); quadTo(19.6f, 19.2f, 18.4f, 19.2f); lineTo(10.0f, 19.2f)
            quadTo(8.8f, 19.2f, 8.8f, 18.0f); lineTo(8.8f, 16.6f); quadTo(8.8f, 15.4f, 10.0f, 15.4f); close()
        }
    }

    private val tvGuideInactive: ImageVector by lazy { buildTvGuideIcon("LucideGuide", STROKE) }
    private val tvGuideActive: ImageVector by lazy { buildTvGuideIcon("LucideGuideActive", STROKE_ACTIVE) }

    /**
     * Preferiti — Lucide `heart` outline (uniform thin stroke, zero fill).
     */
    fun favorites(active: Boolean): ImageVector = if (active) favoritesActive else favoritesInactive

    private fun buildFavoritesIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            moveTo(12.0f, 20.0f)
            curveTo(12.0f, 20.0f, 3.6f, 14.8f, 3.6f, 8.9f)
            curveTo(3.6f, 5.9f, 6.0f, 4.0f, 8.6f, 4.0f)
            curveTo(10.3f, 4.0f, 11.4f, 5.0f, 12.0f, 6.1f)
            curveTo(12.6f, 5.0f, 13.7f, 4.0f, 15.4f, 4.0f)
            curveTo(18.0f, 4.0f, 20.4f, 5.9f, 20.4f, 8.9f)
            curveTo(20.4f, 14.8f, 12.0f, 20.0f, 12.0f, 20.0f)
            close()
        }
    }

    private val favoritesInactive: ImageVector by lazy { buildFavoritesIcon("LucideHeart", STROKE) }
    private val favoritesActive: ImageVector by lazy { buildFavoritesIcon("LucideHeartActive", STROKE_ACTIVE) }

    /**
     * La mia lista / Bookmark — Lucide `bookmark` outline (matching the bottom capsule dock).
     */
    fun bookmark(active: Boolean): ImageVector = if (active) bookmarkActive else bookmarkInactive

    private fun buildBookmarkIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            moveTo(18.5f, 20.8f)
            lineTo(12.0f, 16.4f)
            lineTo(5.5f, 20.8f)
            lineTo(5.5f, 5.2f)
            quadTo(5.5f, 3.4f, 7.3f, 3.4f)
            lineTo(16.7f, 3.4f)
            quadTo(18.5f, 3.4f, 18.5f, 5.2f)
            close()
        }
    }

    private val bookmarkInactive: ImageVector by lazy { buildBookmarkIcon("LucideBookmark", STROKE) }
    private val bookmarkActive: ImageVector by lazy { buildBookmarkIcon("LucideBookmarkActive", STROKE_ACTIVE) }

    /**
     * Recenti / Cronologia — Lucide `history` outline (clock dial with counter-clockwise arrow).
     */
    fun recents(active: Boolean): ImageVector = if (active) recentsActive else recentsInactive

    private fun buildHistoryClockIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            // Counter-clockwise circular arrow arc
            moveTo(3.4f, 12.0f)
            arcTo(8.6f, 8.6f, 0f, true, false, 6.2f, 5.6f)
            lineTo(3.6f, 8.0f)
            // Arrowhead at top-left
            moveTo(3.6f, 3.6f)
            lineTo(3.6f, 8.0f)
            lineTo(8.0f, 8.0f)
            // Clock hands inside dial
            moveTo(12.0f, 7.4f)
            lineTo(12.0f, 12.2f)
            lineTo(15.6f, 14.0f)
        }
    }

    private val recentsInactive: ImageVector by lazy { buildHistoryClockIcon("LucideHistory", STROKE) }
    private val recentsActive: ImageVector by lazy { buildHistoryClockIcon("LucideHistoryActive", STROKE_ACTIVE) }

    /**
     * Impostazioni — Lucide `sliders-horizontal` outline.
     */
    fun settings(active: Boolean): ImageVector = if (active) settingsActive else settingsInactive

    private fun buildSettingsIcon(name: String, strokeWidth: Float): ImageVector = buildIcon(name) {
        strokePath(width = strokeWidth) {
            // Track 1 + outline knob
            moveTo(3.6f, 6.4f); lineTo(12.4f, 6.4f)
            moveTo(17.2f, 6.4f); lineTo(20.4f, 6.4f)
            moveTo(14.8f, 4.2f); arcTo(2.2f, 2.2f, 0f, true, true, 14.79f, 4.2f); close()
            // Track 2 + outline knob
            moveTo(3.6f, 12.0f); lineTo(6.8f, 12.0f)
            moveTo(11.6f, 12.0f); lineTo(20.4f, 12.0f)
            moveTo(9.2f, 9.8f); arcTo(2.2f, 2.2f, 0f, true, true, 9.19f, 9.8f); close()
            // Track 3 + outline knob
            moveTo(3.6f, 17.6f); lineTo(12.4f, 17.6f)
            moveTo(17.2f, 17.6f); lineTo(20.4f, 17.6f)
            moveTo(14.8f, 15.4f); arcTo(2.2f, 2.2f, 0f, true, true, 14.79f, 15.4f); close()
        }
    }

    private val settingsInactive: ImageVector by lazy { buildSettingsIcon("LucideSliders", STROKE) }
    private val settingsActive: ImageVector by lazy { buildSettingsIcon("LucideSlidersActive", STROKE_ACTIVE) }

    // ──────────────────────────────────────────────────────────────────────────
    // COHESIVE LUCIDE-STYLE UTILITY & PLAYER OUTLINE ICONS
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Lucide `star` — 5-point outline star with rounded joins and zero fill.
     */
    val star: ImageVector by lazy {
        buildIcon("LucideStar") {
            strokePath {
                moveTo(12.0f, 2.8f)
                lineTo(14.85f, 8.58f)
                lineTo(21.2f, 9.5f)
                lineTo(16.6f, 13.98f)
                lineTo(17.68f, 20.32f)
                lineTo(12.0f, 17.32f)
                lineTo(6.32f, 20.32f)
                lineTo(7.4f, 13.98f)
                lineTo(2.8f, 9.5f)
                lineTo(9.15f, 8.58f)
                close()
            }
        }
    }

    /**
     * Lucide `maximize` — 4-corner rounded fullscreen frame outline.
     */
    val fullscreen: ImageVector by lazy {
        buildIcon("LucideMaximize") {
            strokePath {
                // Top-left corner
                moveTo(8.4f, 3.6f)
                lineTo(5.4f, 3.6f)
                quadTo(3.6f, 3.6f, 3.6f, 5.4f)
                lineTo(3.6f, 8.4f)
                // Top-right corner
                moveTo(15.6f, 3.6f)
                lineTo(18.6f, 3.6f)
                quadTo(20.4f, 3.6f, 20.4f, 5.4f)
                lineTo(20.4f, 8.4f)
                // Bottom-right corner
                moveTo(20.4f, 15.6f)
                lineTo(20.4f, 18.6f)
                quadTo(20.4f, 20.4f, 18.6f, 20.4f)
                lineTo(15.6f, 20.4f)
                // Bottom-left corner
                moveTo(8.4f, 20.4f)
                lineTo(5.4f, 20.4f)
                quadTo(3.6f, 20.4f, 3.6f, 18.6f)
                lineTo(3.6f, 15.6f)
            }
        }
    }

    /**
     * Lucide `minimize` — 4 inward rounded corners for exit fullscreen / fit mode.
     */
    val fullscreenExit: ImageVector by lazy {
        buildIcon("LucideMinimize") {
            strokePath {
                // Top-left inward
                moveTo(8.4f, 3.6f)
                lineTo(8.4f, 6.6f)
                quadTo(8.4f, 8.4f, 6.6f, 8.4f)
                lineTo(3.6f, 8.4f)
                // Top-right inward
                moveTo(15.6f, 3.6f)
                lineTo(15.6f, 6.6f)
                quadTo(15.6f, 8.4f, 17.4f, 8.4f)
                lineTo(20.4f, 8.4f)
                // Bottom-right inward
                moveTo(20.4f, 15.6f)
                lineTo(17.4f, 15.6f)
                quadTo(15.6f, 15.6f, 15.6f, 17.4f)
                lineTo(15.6f, 20.4f)
                // Bottom-left inward
                moveTo(3.6f, 15.6f)
                lineTo(6.6f, 15.6f)
                quadTo(8.4f, 15.6f, 8.4f, 17.4f)
                lineTo(8.4f, 20.4f)
            }
        }
    }

    /**
     * Lucide `ellipsis` — 3 uniform crisp horizontal dots (`...`) for More / Settings dock slot.
     */
    val moreHorizontal: ImageVector by lazy {
        buildIcon("LucideEllipsis") {
            strokePath(width = 1.9f) {
                moveTo(6.0f, 11.0f); arcTo(1.0f, 1.0f, 0f, true, true, 5.99f, 11.0f); close()
                moveTo(12.0f, 11.0f); arcTo(1.0f, 1.0f, 0f, true, true, 11.99f, 11.0f); close()
                moveTo(18.0f, 11.0f); arcTo(1.0f, 1.0f, 0f, true, true, 17.99f, 11.0f); close()
            }
        }
    }

    val search: ImageVector by lazy {
        buildIcon("LucideSearch") {
            strokePath {
                moveTo(10.8f, 3.6f)
                arcTo(7.2f, 7.2f, 0f, true, true, 10.79f, 3.6f)
                close()
                moveTo(16.0f, 16.0f)
                lineTo(20.6f, 20.6f)
            }
        }
    }

    val sync: ImageVector by lazy {
        buildIcon("LucideRefreshCw") {
            strokePath {
                moveTo(19.6f, 10.6f)
                arcTo(7.8f, 7.8f, 0f, false, false, 6.2f, 6.4f)
                moveTo(4.4f, 13.4f)
                arcTo(7.8f, 7.8f, 0f, false, false, 17.8f, 17.6f)
                moveTo(6.2f, 3.8f); lineTo(6.2f, 6.8f); lineTo(9.2f, 6.8f)
                moveTo(17.8f, 20.2f); lineTo(17.8f, 17.2f); lineTo(14.8f, 17.2f)
            }
        }
    }

    val profile: ImageVector by lazy {
        buildIcon("LucideUser") {
            strokePath {
                moveTo(12.0f, 4.4f)
                arcTo(3.6f, 3.6f, 0f, true, true, 11.99f, 4.4f)
                close()
                moveTo(5.0f, 19.8f)
                curveTo(5.0f, 16.2f, 8.0f, 14.2f, 12.0f, 14.2f)
                curveTo(16.0f, 14.2f, 19.0f, 16.2f, 19.0f, 19.8f)
            }
        }
    }

    val back: ImageVector by lazy {
        buildIcon("LucideChevronLeft", autoMirror = true) {
            strokePath(width = 1.85f) {
                moveTo(14.8f, 5.8f)
                lineTo(8.6f, 12.0f)
                lineTo(14.8f, 18.2f)
            }
        }
    }

    val chevronRight: ImageVector by lazy {
        buildIcon("LucideChevronRight", autoMirror = true) {
            strokePath(width = 1.8f) {
                moveTo(9.4f, 6.4f)
                lineTo(15.0f, 12.0f)
                lineTo(9.4f, 17.6f)
            }
        }
    }

    val close: ImageVector by lazy {
        buildIcon("LucideX") {
            strokePath(width = 1.85f) {
                moveTo(6.2f, 6.2f); lineTo(17.8f, 17.8f)
                moveTo(17.8f, 6.2f); lineTo(6.2f, 17.8f)
            }
        }
    }

    val menu: ImageVector by lazy {
        buildIcon("LucideMenu") {
            strokePath(width = 1.85f) {
                moveTo(4.0f, 6.6f); lineTo(20.0f, 6.6f)
                moveTo(4.0f, 12.0f); lineTo(16.8f, 12.0f)
                moveTo(4.0f, 17.4f); lineTo(20.0f, 17.4f)
            }
        }
    }

    val categories: ImageVector by lazy {
        buildIcon("LucideLayoutGrid") {
            strokePath {
                // 2x2 rounded squircle tiles
                moveTo(5.2f, 4.0f); lineTo(9.0f, 4.0f); quadTo(10.2f, 4.0f, 10.2f, 5.2f)
                lineTo(10.2f, 9.0f); quadTo(10.2f, 10.2f, 9.0f, 10.2f); lineTo(5.2f, 10.2f)
                quadTo(4.0f, 10.2f, 4.0f, 9.0f); lineTo(4.0f, 5.2f); quadTo(4.0f, 4.0f, 5.2f, 4.0f); close()

                moveTo(15.0f, 4.0f); lineTo(18.8f, 4.0f); quadTo(20.0f, 4.0f, 20.0f, 5.2f)
                lineTo(20.0f, 9.0f); quadTo(20.0f, 10.2f, 18.8f, 10.2f); lineTo(15.0f, 10.2f)
                quadTo(13.8f, 10.2f, 13.8f, 9.0f); lineTo(13.8f, 5.2f); quadTo(13.8f, 4.0f, 15.0f, 4.0f); close()

                moveTo(5.2f, 13.8f); lineTo(9.0f, 13.8f); quadTo(10.2f, 13.8f, 10.2f, 15.0f)
                lineTo(10.2f, 18.8f); quadTo(10.2f, 20.0f, 9.0f, 20.0f); lineTo(5.2f, 20.0f)
                quadTo(4.0f, 20.0f, 4.0f, 18.8f); lineTo(4.0f, 15.0f); quadTo(4.0f, 13.8f, 5.2f, 13.8f); close()

                moveTo(15.0f, 13.8f); lineTo(18.8f, 13.8f); quadTo(20.0f, 13.8f, 20.0f, 15.0f)
                lineTo(20.0f, 18.8f); quadTo(20.0f, 20.0f, 18.8f, 20.0f); lineTo(15.0f, 20.0f)
                quadTo(13.8f, 20.0f, 13.8f, 18.8f); lineTo(13.8f, 15.0f); quadTo(13.8f, 13.8f, 15.0f, 13.8f); close()
            }
        }
    }

    val lock: ImageVector by lazy {
        buildIcon("LucideLock") {
            strokePath {
                moveTo(8.2f, 10.4f); lineTo(8.2f, 7.6f)
                arcTo(3.8f, 3.8f, 0f, false, true, 15.8f, 7.6f)
                lineTo(15.8f, 10.4f)
                moveTo(6.4f, 10.4f); lineTo(17.6f, 10.4f); quadTo(19.2f, 10.4f, 19.2f, 12.0f)
                lineTo(19.2f, 18.4f); quadTo(19.2f, 20.0f, 17.6f, 20.0f); lineTo(6.4f, 20.0f)
                quadTo(4.8f, 20.0f, 4.8f, 18.4f); lineTo(4.8f, 12.0f); quadTo(4.8f, 10.4f, 6.4f, 10.4f); close()
                moveTo(12.0f, 14.4f); lineTo(12.0f, 16.4f)
            }
        }
    }

    val add: ImageVector by lazy {
        buildIcon("LucidePlus") {
            strokePath(width = 1.9f) {
                moveTo(12.0f, 5.0f); lineTo(12.0f, 19.0f)
                moveTo(5.0f, 12.0f); lineTo(19.0f, 12.0f)
            }
        }
    }

    val edit: ImageVector by lazy {
        buildIcon("LucidePencil") {
            strokePath {
                moveTo(15.2f, 4.6f); lineTo(19.4f, 8.8f); lineTo(9.2f, 19.0f)
                lineTo(4.6f, 19.8f); lineTo(5.4f, 15.2f); close()
                moveTo(13.2f, 6.6f); lineTo(17.4f, 10.8f)
            }
        }
    }

    val delete: ImageVector by lazy {
        buildIcon("LucideTrash2") {
            strokePath {
                moveTo(4.6f, 6.6f); lineTo(19.4f, 6.6f)
                moveTo(9.0f, 6.6f); lineTo(9.0f, 4.6f); quadTo(9.0f, 3.8f, 9.8f, 3.8f)
                lineTo(14.2f, 3.8f); quadTo(15.0f, 3.8f, 15.0f, 4.6f); lineTo(15.0f, 6.6f)
                moveTo(6.6f, 6.6f); lineTo(7.4f, 18.8f); quadTo(7.5f, 20.2f, 8.9f, 20.2f)
                lineTo(15.1f, 20.2f); quadTo(16.5f, 20.2f, 16.6f, 18.8f); lineTo(17.4f, 6.6f)
                moveTo(10.2f, 10.6f); lineTo(10.2f, 16.4f)
                moveTo(13.8f, 10.6f); lineTo(13.8f, 16.4f)
            }
        }
    }

    /**
     * Lucide `play` — pure rounded thin-stroke outline triangle (zero fill).
     */
    val play: ImageVector by lazy {
        buildIcon("LucidePlay") {
            strokePath(width = 1.8f) {
                moveTo(7.0f, 5.4f)
                curveTo(7.0f, 4.35f, 8.15f, 3.7f, 9.05f, 4.25f)
                lineTo(18.6f, 10.85f)
                curveTo(19.4f, 11.4f, 19.4f, 12.6f, 18.6f, 13.15f)
                lineTo(9.05f, 19.75f)
                curveTo(8.15f, 20.3f, 7.0f, 19.65f, 7.0f, 18.6f)
                close()
            }
        }
    }

    val networkPulse: ImageVector by lazy {
        buildIcon("LucideActivity") {
            strokePath {
                moveTo(3.4f, 12.0f); lineTo(7.2f, 12.0f); lineTo(9.8f, 5.8f)
                lineTo(14.0f, 18.2f); lineTo(16.8f, 12.0f); lineTo(20.6f, 12.0f)
            }
        }
    }

    val shield: ImageVector by lazy {
        buildIcon("LucideShield") {
            strokePath {
                moveTo(12.0f, 3.4f); lineTo(19.4f, 6.2f); lineTo(19.4f, 11.6f)
                quadTo(19.4f, 17.4f, 12.0f, 20.8f); quadTo(4.6f, 17.4f, 4.6f, 11.6f)
                lineTo(4.6f, 6.2f); close()
            }
        }
    }

    val shieldVerified: ImageVector by lazy {
        buildIcon("LucideShieldCheck") {
            strokePath {
                moveTo(12.0f, 3.4f); lineTo(19.4f, 6.2f); lineTo(19.4f, 11.6f)
                quadTo(19.4f, 17.4f, 12.0f, 20.8f); quadTo(4.6f, 17.4f, 4.6f, 11.6f)
                lineTo(4.6f, 6.2f); close()
                moveTo(8.8f, 12.0f); lineTo(11.0f, 14.2f); lineTo(15.6f, 9.6f)
            }
        }
    }

    val update: ImageVector by lazy {
        buildIcon("LucideDownloadBox") {
            strokePath {
                moveTo(5.6f, 4.0f); lineTo(18.4f, 4.0f); quadTo(20.0f, 4.0f, 20.0f, 5.6f)
                lineTo(20.0f, 18.4f); quadTo(20.0f, 20.0f, 18.4f, 20.0f); lineTo(5.6f, 20.0f)
                quadTo(4.0f, 20.0f, 4.0f, 18.4f); lineTo(4.0f, 5.6f); quadTo(4.0f, 4.0f, 5.6f, 4.0f); close()
                moveTo(12.0f, 8.0f); lineTo(12.0f, 15.6f)
                moveTo(8.8f, 12.6f); lineTo(12.0f, 15.8f); lineTo(15.2f, 12.6f)
            }
        }
    }

    val tmdbSpark: ImageVector by lazy {
        buildIcon("LucideSparkles") {
            strokePath {
                moveTo(12.0f, 3.4f); lineTo(14.3f, 9.7f); lineTo(20.6f, 12.0f)
                lineTo(14.3f, 14.3f); lineTo(12.0f, 20.6f); lineTo(9.7f, 14.3f)
                lineTo(3.4f, 12.0f); lineTo(9.7f, 9.7f); close()
            }
        }
    }

    /**
     * Sleep Timer: Refined crescent moon paired with a minimalist outline clock dial.
     */
    val sleepTimer: ImageVector by lazy {
        buildIcon("LucideSleepTimer") {
            strokePath {
                moveTo(12.2f, 3.6f)
                arcTo(
                    horizontalEllipseRadius = 8.4f,
                    verticalEllipseRadius = 8.4f,
                    theta = 0f,
                    isMoreThanHalf = true,
                    isPositiveArc = false,
                    x1 = 11.4f,
                    y1 = 19.6f
                )
                moveTo(12.2f, 3.6f)
                arcTo(
                    horizontalEllipseRadius = 6.2f,
                    verticalEllipseRadius = 6.2f,
                    theta = 0f,
                    isMoreThanHalf = false,
                    isPositiveArc = false,
                    x1 = 10.6f,
                    y1 = 11.4f
                )
            }
            strokePath(width = 1.6f) {
                moveTo(16.5f, 12f)
                arcTo(4.5f, 4.5f, 0f, true, true, 16.49f, 12f)
                close()
                moveTo(16.5f, 14.2f)
                lineTo(16.5f, 16.6f)
                lineTo(18.2f, 17.5f)
            }
        }
    }

    /**
     * Lucide `history` — Clock dial with counter-clockwise circular arrow.
     */
    val clockHistory: ImageVector by lazy { recentsInactive }

    /**
     * Lucide `rotate-ccw` — Counter-clockwise circular restart arrow.
     */
    val restartProgram: ImageVector by lazy {
        buildIcon("LucideRotateCcw") {
            strokePath(width = 1.75f) {
                moveTo(4.76f, 8.35f)
                arcTo(8.2f, 8.2f, 0f, true, true, 4.20f, 14.73f)
                moveTo(4.3f, 4.4f)
                lineTo(4.6f, 8.5f)
                lineTo(8.7f, 8.3f)
            }
        }
    }

    /**
     * Lucide `pause` — Two clean rounded vertical outline capsules (zero fill).
     */
    val pause: ImageVector by lazy {
        buildIcon("LucidePause") {
            strokePath(width = 1.8f) {
                // Left rounded bar
                moveTo(7.4f, 4.8f)
                lineTo(8.6f, 4.8f)
                quadTo(10.0f, 4.8f, 10.0f, 6.2f)
                lineTo(10.0f, 17.8f)
                quadTo(10.0f, 19.2f, 8.6f, 19.2f)
                lineTo(7.4f, 19.2f)
                quadTo(6.0f, 19.2f, 6.0f, 17.8f)
                lineTo(6.0f, 6.2f)
                quadTo(6.0f, 4.8f, 7.4f, 4.8f)
                close()
                // Right rounded bar
                moveTo(15.4f, 4.8f)
                lineTo(16.6f, 4.8f)
                quadTo(18.0f, 4.8f, 18.0f, 6.2f)
                lineTo(18.0f, 17.8f)
                quadTo(18.0f, 19.2f, 16.6f, 19.2f)
                lineTo(15.4f, 19.2f)
                quadTo(14.0f, 19.2f, 14.0f, 17.8f)
                lineTo(14.0f, 6.2f)
                quadTo(14.0f, 4.8f, 15.4f, 4.8f)
                close()
            }
        }
    }

    /**
     * Seek backward 10 seconds circular arrow — Lucide `rotate-ccw`.
     */
    val replay10: ImageVector by lazy {
        buildIcon("LucideReplay10") {
            strokePath(width = 1.75f) {
                moveTo(4.76f, 8.35f)
                arcTo(8.2f, 8.2f, 0f, true, true, 4.20f, 14.73f)
                moveTo(4.3f, 4.4f)
                lineTo(4.6f, 8.5f)
                lineTo(8.7f, 8.3f)
            }
        }
    }

    /**
     * Seek forward 10 seconds circular arrow — Lucide `rotate-cw`.
     */
    val forward10: ImageVector by lazy {
        buildIcon("LucideForward10") {
            strokePath(width = 1.75f) {
                moveTo(19.24f, 8.35f)
                arcTo(8.2f, 8.2f, 0f, true, false, 19.80f, 14.73f)
                moveTo(19.7f, 4.4f)
                lineTo(19.4f, 8.5f)
                lineTo(15.3f, 8.3f)
            }
        }
    }

    /** Lucide `check` — clean rounded checkmark outline. */
    val check: ImageVector by lazy {
        buildIcon("LucideCheck") {
            strokePath(width = 1.9f) {
                moveTo(5.0f, 12.6f)
                lineTo(9.6f, 17.2f)
                lineTo(19.0f, 7.2f)
            }
        }
    }

    /** Lucide `circle-check` — circular outline with centered checkmark. */
    val checkCircle: ImageVector by lazy {
        buildIcon("LucideCheckCircle") {
            strokePath {
                moveTo(12.0f, 3.2f)
                arcTo(8.8f, 8.8f, 0f, true, true, 11.99f, 3.2f)
                close()
                moveTo(8.6f, 12.2f)
                lineTo(11.0f, 14.6f)
                lineTo(15.8f, 9.6f)
            }
        }
    }

    /** Lucide `circle` — minimal outline circle for unwatched state. */
    val circleOutline: ImageVector by lazy {
        buildIcon("LucideCircle") {
            strokePath {
                moveTo(12.0f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f)
                close()
            }
        }
    }

    /** Lucide `volume-2` — outline speaker with two sound wave arcs. */
    val volumeOn: ImageVector by lazy {
        buildIcon("LucideVolume2") {
            strokePath {
                moveTo(11.0f, 5.4f)
                lineTo(6.4f, 9.2f)
                lineTo(3.6f, 9.2f)
                lineTo(3.6f, 14.8f)
                lineTo(6.4f, 14.8f)
                lineTo(11.0f, 18.6f)
                close()
                moveTo(15.2f, 8.6f)
                curveTo(16.6f, 10.2f, 16.6f, 13.8f, 15.2f, 15.4f)
                moveTo(18.2f, 6.2f)
                curveTo(20.6f, 9.2f, 20.6f, 14.8f, 18.2f, 17.8f)
            }
        }
    }

    /** Lucide `volume-x` — outline speaker with muted cross. */
    val volumeOff: ImageVector by lazy {
        buildIcon("LucideVolumeX") {
            strokePath {
                moveTo(11.0f, 5.4f)
                lineTo(6.4f, 9.2f)
                lineTo(3.6f, 9.2f)
                lineTo(3.6f, 14.8f)
                lineTo(6.4f, 14.8f)
                lineTo(11.0f, 18.6f)
                close()
                moveTo(15.4f, 9.4f); lineTo(20.4f, 14.4f)
                moveTo(20.4f, 9.4f); lineTo(15.4f, 14.4f)
            }
        }
    }

    /** Lucide `gauge` — minimalist speed dial outline. */
    val speed: ImageVector by lazy {
        buildIcon("LucideGauge") {
            strokePath {
                moveTo(4.0f, 16.2f)
                arcTo(8.6f, 8.6f, 0f, true, true, 20.0f, 16.2f)
                moveTo(12.0f, 14.0f)
                lineTo(16.2f, 9.8f)
            }
        }
    }

    /** Lucide `external-link` — rounded box with top-right arrow. */
    val externalLink: ImageVector by lazy {
        buildIcon("LucideExternalLink") {
            strokePath {
                moveTo(14.5f, 4.2f); lineTo(19.8f, 4.2f); lineTo(19.8f, 9.5f)
                moveTo(10.8f, 13.2f); lineTo(19.6f, 4.4f)
                moveTo(18.2f, 13.4f); lineTo(18.2f, 18.0f)
                quadTo(18.2f, 19.8f, 16.4f, 19.8f); lineTo(6.0f, 19.8f)
                quadTo(4.2f, 19.8f, 4.2f, 18.0f); lineTo(4.2f, 7.6f)
                quadTo(4.2f, 5.8f, 6.0f, 5.8f); lineTo(10.6f, 5.8f)
            }
        }
    }

    /** Lucide `share-2` — three outline nodes connected by clean strokes. */
    val share: ImageVector by lazy {
        buildIcon("LucideShare2") {
            strokePath {
                moveTo(17.5f, 3.4f); arcTo(2.4f, 2.4f, 0f, true, true, 17.49f, 3.4f); close()
                moveTo(6.5f, 9.6f); arcTo(2.4f, 2.4f, 0f, true, true, 6.49f, 9.6f); close()
                moveTo(17.5f, 15.8f); arcTo(2.4f, 2.4f, 0f, true, true, 17.49f, 15.8f); close()
                moveTo(8.6f, 10.8f); lineTo(15.4f, 7.0f)
                moveTo(8.6f, 13.2f); lineTo(15.4f, 17.0f)
            }
        }
    }

    /** Lucide `picture-in-picture-2` — floating rounded window inset. */
    val pip: ImageVector by lazy {
        buildIcon("LucidePip") {
            strokePath {
                moveTo(19.8f, 11.0f); lineTo(19.8f, 6.6f)
                quadTo(19.8f, 4.8f, 18.0f, 4.8f); lineTo(5.2f, 4.8f)
                quadTo(3.4f, 4.8f, 3.4f, 6.6f); lineTo(3.4f, 16.2f)
                quadTo(3.4f, 18.0f, 5.2f, 18.0f); lineTo(9.8f, 18.0f)
                // Inset PiP box
                moveTo(13.8f, 13.4f); lineTo(19.2f, 13.4f)
                quadTo(20.6f, 13.4f, 20.6f, 14.8f); lineTo(20.6f, 18.2f)
                quadTo(20.6f, 19.6f, 19.2f, 19.6f); lineTo(13.8f, 19.6f)
                quadTo(12.4f, 19.6f, 12.4f, 18.2f); lineTo(12.4f, 14.8f)
                quadTo(12.4f, 13.4f, 13.8f, 13.4f); close()
            }
        }
    }

    /** Lucide `skip-forward` — outline play triangle + vertical end bar. */
    val skipForward: ImageVector by lazy {
        buildIcon("LucideSkipForward") {
            strokePath {
                moveTo(5.6f, 5.4f)
                lineTo(14.8f, 12.0f)
                lineTo(5.6f, 18.6f)
                close()
                moveTo(18.6f, 5.6f)
                lineTo(18.6f, 18.4f)
            }
        }
    }

    /** Lucide `fast-forward` — twin rounded outline triangles pointing right. */
    val fastForward: ImageVector by lazy {
        buildIcon("LucideFastForward") {
            strokePath {
                moveTo(4.0f, 6.2f); lineTo(11.2f, 12.0f); lineTo(4.0f, 17.8f); close()
                moveTo(12.8f, 6.2f); lineTo(20.0f, 12.0f); lineTo(12.8f, 17.8f); close()
            }
        }
    }

    /** Lucide `rewind` — twin rounded outline triangles pointing left. */
    val rewind: ImageVector by lazy {
        buildIcon("LucideRewind") {
            strokePath {
                moveTo(20.0f, 6.2f); lineTo(12.8f, 12.0f); lineTo(20.0f, 17.8f); close()
                moveTo(11.2f, 6.2f); lineTo(4.0f, 12.0f); lineTo(11.2f, 17.8f); close()
            }
        }
    }

    /** Lucide `info` — minimal outline circle with 'i'. */
    val info: ImageVector by lazy {
        buildIcon("LucideInfo") {
            strokePath {
                moveTo(12.0f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f)
                close()
                moveTo(12.0f, 11.4f); lineTo(12.0f, 16.4f)
                moveTo(12.0f, 8.0f); lineTo(12.0f, 8.2f)
            }
        }
    }

    /** Lucide `clapperboard` — crisp cinema trailer outline. */
    val trailer: ImageVector by lazy {
        buildIcon("LucideClapperboard") {
            strokePath {
                moveTo(4.2f, 10.0f); lineTo(19.8f, 10.0f)
                lineTo(19.8f, 18.2f); quadTo(19.8f, 19.8f, 18.2f, 19.8f)
                lineTo(5.8f, 19.8f); quadTo(4.2f, 19.8f, 4.2f, 18.2f)
                close()
                moveTo(4.2f, 10.0f); lineTo(4.2f, 6.4f); quadTo(4.2f, 4.8f, 5.8f, 4.8f)
                lineTo(18.2f, 4.8f); quadTo(19.8f, 4.8f, 19.8f, 6.4f); lineTo(19.8f, 10.0f)
                moveTo(8.8f, 4.8f); lineTo(7.2f, 10.0f)
                moveTo(14.8f, 4.8f); lineTo(13.2f, 10.0f)
            }
        }
    }

    /** Lucide `captions` — outline subtitles frame. */
    val subtitles: ImageVector by lazy {
        buildIcon("LucideCaptions") {
            strokePath {
                moveTo(5.2f, 5.0f); lineTo(18.8f, 5.0f); quadTo(20.6f, 5.0f, 20.6f, 6.8f)
                lineTo(20.6f, 17.2f); quadTo(20.6f, 19.0f, 18.8f, 19.0f); lineTo(5.2f, 19.0f)
                quadTo(3.4f, 19.0f, 3.4f, 17.2f); lineTo(3.4f, 6.8f); quadTo(3.4f, 5.0f, 5.2f, 5.0f); close()
                moveTo(7.4f, 11.4f); lineTo(11.4f, 11.4f)
                moveTo(14.4f, 11.4f); lineTo(16.6f, 11.4f)
                moveTo(7.4f, 15.0f); lineTo(9.8f, 15.0f)
                moveTo(12.6f, 15.0f); lineTo(16.6f, 15.0f)
            }
        }
    }

    /** Lucide `audio-lines` — crisp audio tracks wave outline. */
    val audioTrack: ImageVector by lazy {
        buildIcon("LucideAudioLines") {
            strokePath {
                moveTo(4.5f, 10.2f); lineTo(4.5f, 13.8f)
                moveTo(8.2f, 6.8f); lineTo(8.2f, 17.2f)
                moveTo(12.0f, 4.2f); lineTo(12.0f, 19.8f)
                moveTo(15.8f, 7.6f); lineTo(15.8f, 16.4f)
                moveTo(19.5f, 10.2f); lineTo(19.5f, 13.8f)
            }
        }
    }

    /** Lucide `lock-open` — open padlock outline for unlocking smartphone player controls. */
    val unlock: ImageVector by lazy {
        buildIcon("LucideLockOpen") {
            strokePath {
                moveTo(8.2f, 10.4f); lineTo(8.2f, 7.4f)
                arcTo(3.8f, 3.8f, 0f, false, true, 15.6f, 6.2f)
                moveTo(6.4f, 10.4f); lineTo(17.6f, 10.4f); quadTo(19.2f, 10.4f, 19.2f, 12.0f)
                lineTo(19.2f, 18.4f); quadTo(19.2f, 20.0f, 17.6f, 20.0f); lineTo(6.4f, 20.0f)
                quadTo(4.8f, 20.0f, 4.8f, 18.4f); lineTo(4.8f, 12.0f); quadTo(4.8f, 10.4f, 6.4f, 10.4f); close()
                moveTo(12.0f, 14.4f); lineTo(12.0f, 16.4f)
            }
        }
    }

    /** Lucide `rotate-cw-square` / smartphone orientation toggle outline. */
    val screenRotate: ImageVector by lazy {
        buildIcon("LucideScreenRotate") {
            strokePath {
                // Rounded phone/screen frame tilted cleanly with rotation arc
                moveTo(7.4f, 5.2f); lineTo(16.6f, 5.2f); quadTo(18.4f, 5.2f, 18.4f, 7.0f)
                lineTo(18.4f, 14.4f); quadTo(18.4f, 16.2f, 16.6f, 16.2f); lineTo(7.4f, 16.2f)
                quadTo(5.6f, 16.2f, 5.6f, 14.4f); lineTo(5.6f, 7.0f); quadTo(5.6f, 5.2f, 7.4f, 5.2f); close()
                // Bottom rotation sweep arrow
                moveTo(4.8f, 19.2f)
                curveTo(7.6f, 21.0f, 16.4f, 21.0f, 19.2f, 19.2f)
                moveTo(16.8f, 18.0f); lineTo(19.4f, 19.2f); lineTo(17.6f, 21.2f)
            }
        }
    }

    /** Lucide `skip-back` — vertical start bar + outline play triangle pointing left. */
    val skipPrevious: ImageVector by lazy {
        buildIcon("LucideSkipBack") {
            strokePath {
                moveTo(18.4f, 5.4f)
                lineTo(9.2f, 12.0f)
                lineTo(18.4f, 18.6f)
                close()
                moveTo(5.4f, 5.6f)
                lineTo(5.4f, 18.4f)
            }
        }
    }

    /** Lucide `globe` — thin-stroke outline sphere with equator and meridian arcs. */
    val globe: ImageVector by lazy {
        buildIcon("LucideGlobe") {
            strokePath {
                moveTo(12.0f, 3.2f)
                arcTo(8.8f, 8.8f, 0f, true, true, 11.99f, 3.2f)
                close()
                moveTo(3.4f, 12.0f)
                lineTo(20.6f, 12.0f)
                moveTo(12.0f, 3.2f)
                curveTo(14.8f, 6.0f, 15.8f, 9.0f, 15.8f, 12.0f)
                curveTo(15.8f, 15.0f, 14.8f, 18.0f, 12.0f, 20.8f)
                curveTo(9.2f, 18.0f, 8.2f, 15.0f, 8.2f, 12.0f)
                curveTo(8.2f, 9.0f, 9.2f, 6.0f, 12.0f, 3.2f)
            }
        }
    }

    /** Lucide `monitor` — crisp desktop/TV display frame outline for User-Agent toggle. */
    val desktop: ImageVector by lazy {
        buildIcon("LucideMonitor") {
            strokePath {
                moveTo(4.8f, 4.4f); lineTo(19.2f, 4.4f); quadTo(20.8f, 4.4f, 20.8f, 6.0f)
                lineTo(20.8f, 14.4f); quadTo(20.8f, 16.0f, 19.2f, 16.0f); lineTo(4.8f, 16.0f)
                quadTo(3.2f, 16.0f, 3.2f, 14.4f); lineTo(3.2f, 6.0f); quadTo(3.2f, 4.4f, 4.8f, 4.4f); close()
                moveTo(8.4f, 19.8f); lineTo(15.6f, 19.8f)
                moveTo(12.0f, 16.0f); lineTo(12.0f, 19.8f)
            }
        }
    }

    /** Lucide `circle-dot` — concentric outline record button icon for Live TV DVR recording. */
    val record: ImageVector by lazy {
        buildIcon("LucideRecord") {
            strokePath(width = 1.8f) {
                moveTo(12.0f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f)
                close()
                moveTo(12.0f, 8.8f)
                arcTo(3.2f, 3.2f, 0f, true, true, 11.99f, 8.8f)
                close()
            }
        }
    }

    /** Lucide `square` — clean rounded outline square for stopping active DVR recording. */
    val stopSquare: ImageVector by lazy {
        buildIcon("LucideStopSquare") {
            strokePath(width = 1.85f) {
                moveTo(7.4f, 5.4f)
                lineTo(16.6f, 5.4f)
                quadTo(18.6f, 5.4f, 18.6f, 7.4f)
                lineTo(18.6f, 16.6f)
                quadTo(18.6f, 18.6f, 16.6f, 18.6f)
                lineTo(7.4f, 18.6f)
                quadTo(5.4f, 18.6f, 5.4f, 16.6f)
                lineTo(5.4f, 7.4f)
                quadTo(5.4f, 5.4f, 7.4f, 5.4f)
                close()
            }
        }
    }

    /** Lucide `radio` — concentric live broadcast signal arcs for jumping back to Live (Diretta). */
    val liveBroadcast: ImageVector by lazy {
        buildIcon("LucideLiveBroadcast") {
            strokePath(width = 1.8f) {
                // Center broadcast emitter ring
                moveTo(12.0f, 10.0f)
                arcTo(2.0f, 2.0f, 0f, true, true, 11.99f, 10.0f)
                close()
                // Inner signal arcs (left & right)
                moveTo(8.5f, 8.5f)
                arcTo(5.0f, 5.0f, 0f, false, false, 8.5f, 15.5f)
                moveTo(15.5f, 8.5f)
                arcTo(5.0f, 5.0f, 0f, false, true, 15.5f, 15.5f)
                // Outer broadcast arcs (left & right)
                moveTo(5.6f, 5.8f)
                arcTo(8.8f, 8.8f, 0f, false, false, 5.6f, 18.2f)
                moveTo(18.4f, 5.8f)
                arcTo(8.8f, 8.8f, 0f, false, true, 18.4f, 18.2f)
            }
        }
    }

    /** Lucide `list-video` — stacked channel rows + mini broadcast play badge for Canali overlay. */
    val channelsList: ImageVector by lazy {
        buildIcon("LucideChannelsList") {
            strokePath(width = 1.8f) {
                // Top full-width channel line
                moveTo(4.0f, 6.2f); lineTo(20.0f, 6.2f)
                // Middle channel line
                moveTo(4.0f, 11.4f); lineTo(12.2f, 11.4f)
                // Bottom channel line
                moveTo(4.0f, 16.6f); lineTo(10.8f, 16.6f)
                // Crisp outline play triangle on bottom-right
                moveTo(14.8f, 11.6f)
                lineTo(20.2f, 14.9f)
                lineTo(14.8f, 18.2f)
                close()
            }
        }
    }

    /** Lucide `sliders-horizontal` — crisp equalizer/tuning sliders for Video Quality, Audio & Subtitles. */
    val quality: ImageVector by lazy {
        buildIcon("LucideQuality") {
            strokePath(width = 1.8f) {
                // Track 1 + knob
                moveTo(3.8f, 6.6f); lineTo(12.2f, 6.6f)
                moveTo(17.0f, 6.6f); lineTo(20.2f, 6.6f)
                moveTo(14.6f, 4.4f); arcTo(2.2f, 2.2f, 0f, true, true, 14.59f, 4.4f); close()
                // Track 2 + knob
                moveTo(3.8f, 12.0f); lineTo(7.0f, 12.0f)
                moveTo(11.8f, 12.0f); lineTo(20.2f, 12.0f)
                moveTo(9.4f, 9.8f); arcTo(2.2f, 2.2f, 0f, true, true, 9.39f, 9.8f); close()
                // Track 3 + knob
                moveTo(3.8f, 17.4f); lineTo(12.2f, 17.4f)
                moveTo(17.0f, 17.4f); lineTo(20.2f, 17.4f)
                moveTo(14.6f, 15.2f); arcTo(2.2f, 2.2f, 0f, true, true, 14.59f, 15.2f); close()
            }
        }
    }
}
