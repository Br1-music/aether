package com.example

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.ProfileEntity
import com.example.data.local.entity.SeriesEntity
import com.example.data.local.entity.VodEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.domain.model.Channel
import com.example.domain.model.EpgProgram
import com.example.domain.model.MediaContentType
import com.example.domain.model.VideoAspectMode
import com.example.ui.player.SleepTimerPreset
import com.example.player.PlayerPlaybackState
import com.example.ui.components.TvSmoothScrollContainer
import com.example.ui.home.CinematicPosterCard
import com.example.ui.home.EpgGuideTab
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeTab
import com.example.ui.home.HomeViewModel
import com.example.ui.home.MediaRatingFilter
import com.example.ui.home.MediaSortOrder
import com.example.ui.home.MediaYearFilter
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.player.PlayerChannelZapHud
import com.example.ui.player.PlayerLiveChannelSwitchVeil
import com.example.ui.player.PrimeVideoVodOsd
import com.example.ui.theme.AetherTheme
import androidx.compose.foundation.layout.size
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies exact Fire TV / 1080p Android TV (`w960dp-h540dp-land-television-xhdpi`) catalog geometry:
 * 1. Every miniature in the first visible shelf (La mia lista / category) renders 100% unclipped vertically.
 * 2. Focusing a movie or TV series poster smoothly expands it into a widescreen 16:9 card showing TMDB logo & backdrop.
 * 3. Rapid D-Pad focus hopping across multiple cards never crashes or stalls.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class FireTv540dpCatalogLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedRichCatalog(app: AetherApplication, includeWatchHistory: Boolean = false): Long = runBlocking {
        app.preferences.setVodFilters(
            category = "Tutti",
            favoritesOnly = false,
            sortOrderName = MediaSortOrder.TITLE_ASC.name,
            yearFilterName = MediaYearFilter.ALL.name,
            ratingFilterName = MediaRatingFilter.ALL.name
        )
        app.preferences.setSeriesFilters(
            category = "Tutti",
            favoritesOnly = false,
            sortOrderName = MediaSortOrder.TITLE_ASC.name,
            yearFilterName = MediaYearFilter.ALL.name,
            ratingFilterName = MediaRatingFilter.ALL.name
        )
        val db = app.database
        val profileId = db.profileDao().insertProfile(
            ProfileEntity(
                name = "Cherry",
                type = "M3U_URL",
                m3uSource = "https://example.com/list.m3u",
                isActive = true,
                lastSyncedAt = System.currentTimeMillis()
            )
        )
        db.vodDao().insertMovies(
            (1..12).map { i ->
                VodEntity(
                    profileId = profileId,
                    streamId = "mov_$i",
                    title = "Film Epico $i",
                    streamUrl = "https://example.com/vod/$i.mp4",
                    posterUrl = "https://image.tmdb.org/t/p/w500/poster_$i.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w780/backdrop_$i.jpg",
                    categoryName = "Azione • Fantascienza • Avventura",
                    rating = 8.4,
                    releaseYear = "2024",
                    plot = "Un lungo testo di trama descrittiva su più righe per verificare che l'hero non spinga mai fuori dallo schermo le miniature dei film sulla Fire TV 540dp.",
                    cast = "Attore Uno, Attrice Due, Attore Tre, Attrice Quattro",
                    isFavorite = i <= 6
                )
            }
        )
        db.seriesDao().insertSeries(
            (1..12).map { i ->
                SeriesEntity(
                    profileId = profileId,
                    seriesId = "ser_$i",
                    title = "A Tutto Reality L'Isola $i",
                    coverUrl = "https://image.tmdb.org/t/p/w500/series_poster_$i.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w780/series_backdrop_$i.jpg",
                    categoryName = "Animazione • Commedia • Famiglia",
                    rating = 7.5,
                    releaseYear = "2007",
                    plot = "La reality TV incontra l'animazione in questa parodia in cui ventidue adolescenti vengono mandati al campo estivo più malandato e infestato di insetti conosciuto dai produttori di reality TV.",
                    cast = "Christian Potenza, Clé Bennett, Scott McCord",
                    isFavorite = i <= 6
                )
            }
        )
        db.channelDao().insertChannels(
            (1..8).map { i ->
                ChannelEntity(
                    profileId = profileId,
                    streamId = "ch_$i",
                    name = "Canale Sport $i HD",
                    streamUrl = "https://example.com/live/$i.m3u8",
                    categoryName = if (i <= 4) "Sport" else "Intrattenimento",
                    isFavorite = i <= 3
                )
            }
        )
        if (includeWatchHistory) {
            db.watchHistoryDao().upsertHistory(
                WatchHistoryEntity(
                    profileId = profileId,
                    viewerProfileId = "default",
                    contentType = MediaContentType.VOD.name,
                    contentId = "mov_1",
                    title = "Film Epico 1",
                    subtitle = "Azione",
                    streamUrl = "https://example.com/vod/1.mp4",
                    positionMs = 120_000L,
                    durationMs = 5_400_000L,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        profileId
    }

    @Test
    fun `vod and series poster miniatures fit 100 percent unclipped inside 540dp Fire TV viewport`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedRichCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("fire_tv_root")
                ) {
                    HomeScreen(
                        viewModel = homeVm,
                        onSwitchProfile = {},
                        onOpenSettings = {},
                        onOpenVodDetail = {},
                        onOpenSeriesDetail = {},
                        onLaunchPlayer = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onNodeWithTag("fire_tv_root").getUnclippedBoundsInRoot()

        // 1. Check VOD tab poster vertical bounds
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.VOD) {
                homeVm.selectTab(HomeTab.VOD)
            }
            composeRule.onAllNodesWithTag("vod_card_mov_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val vodCard = composeRule.onAllNodesWithTag("vod_card_mov_1")[0]
        val vodBounds = vodCard.getUnclippedBoundsInRoot()
        assertTrue(
            "VOD poster card bottom (${vodBounds.bottom}) must fit cleanly inside 540dp Fire TV root bottom (${rootBounds.bottom})",
            vodBounds.bottom <= rootBounds.bottom
        )
        assertTrue(
            "VOD poster card height (${vodBounds.bottom - vodBounds.top}) must be reasonable",
            (vodBounds.bottom - vodBounds.top) >= 120.dp
        )

        // Rapidly hop focus across VOD cards (exercises expand debounce + dynamic border)
        composeRule.mainClock.autoAdvance = false
        for (idx in 1..4) {
            val nodes = composeRule.onAllNodesWithTag("vod_card_mov_$idx")
            if (nodes.fetchSemanticsNodes().isNotEmpty()) {
                nodes[0].requestFocus()
                composeRule.mainClock.advanceTimeBy(35L)
            }
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        // 2. Check Series tab poster vertical bounds
        composeRule.mainClock.autoAdvance = true
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.SERIES) {
                homeVm.selectTab(HomeTab.SERIES)
            }
            composeRule.onAllNodesWithTag("series_card_ser_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val seriesCard = composeRule.onAllNodesWithTag("series_card_ser_1")[0]
        val seriesBounds = seriesCard.getUnclippedBoundsInRoot()
        assertTrue(
            "Series poster card bottom (${seriesBounds.bottom}) must fit cleanly inside 540dp Fire TV root bottom (${rootBounds.bottom})",
            seriesBounds.bottom <= rootBounds.bottom
        )
        assertTrue(
            "Series poster card height (${seriesBounds.bottom - seriesBounds.top}) must be reasonable",
            (seriesBounds.bottom - seriesBounds.top) >= 120.dp
        )
    }

    @Test
    fun `CinematicPosterCard expands into widescreen TMDB card with official logo and backdrop on focus`() {
        composeRule.mainClock.autoAdvance = false
        var focusedTitle = ""
        composeRule.setContent {
            AetherTheme {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                    CinematicPosterCard(
                        title = "Total Drama Island",
                        posterUrl = "https://image.tmdb.org/t/p/w500/poster.jpg",
                        sourceBadge = "Cherry",
                        isFavorite = true,
                        onClick = {},
                        onLongClick = {},
                        onFocused = { focusedTitle = "Total Drama Island" },
                        modifier = Modifier.testTag("test_expandable_poster"),
                        cardWidth = 104.dp,
                        cardHeight = 152.dp,
                        backdropUrl = "https://image.tmdb.org/t/p/w780/backdrop.jpg",
                        officialLogoUrl = "https://image.tmdb.org/t/p/w500/logo.png",
                        subtitle = "2007 • Animazione",
                        rating = 7.5,
                        expandOnFocus = true
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(50L)
        composeRule.waitForIdle()
        val restingBounds = composeRule.onNodeWithTag("test_expandable_poster").getUnclippedBoundsInRoot()
        val restingWidth = restingBounds.right - restingBounds.left

        composeRule.onNodeWithTag("test_expandable_poster").requestFocus()
        repeat(6) {
            composeRule.mainClock.advanceTimeBy(90L)
            composeRule.waitForIdle()
        }

        val focusedBounds = composeRule.onNodeWithTag("test_expandable_poster").getUnclippedBoundsInRoot()
        val focusedWidth = focusedBounds.right - focusedBounds.left

        assertEquals("Total Drama Island", focusedTitle)
        assertTrue(
            "Focused poster card must expand into a widescreen 16:9 card (resting=$restingWidth, focused=$focusedWidth)",
            focusedWidth > restingWidth * 1.5f
        )
        assertTrue(
            "Expanded card must display the TMDB wallpaper backdrop",
            composeRule.onAllNodesWithTag("poster_card_tmdb_backdrop", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            "Expanded card must display the official TMDB title logo or graceful offline title fallback",
            composeRule.onAllNodesWithTag("poster_card_tmdb_logo", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("Total Drama Island", useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun `scrolling right and left across a shelf of expanding TMDB cards glides smoothly with zero clipping`() {
        composeRule.mainClock.autoAdvance = false
        val totalItems = 14
        composeRule.setContent {
            AetherTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    TvSmoothScrollContainer(pivotFraction = 0.22f) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusGroup()
                                .testTag("test_shelf_row"),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(
                                items = (0 until totalItems).toList(),
                                key = { _, idx -> "shelf_item_$idx" }
                            ) { idx, _ ->
                                CinematicPosterCard(
                                    title = "Titolo $idx",
                                    posterUrl = "https://image.tmdb.org/t/p/w500/p_$idx.jpg",
                                    sourceBadge = "Cherry",
                                    isFavorite = true,
                                    onClick = {},
                                    onLongClick = {},
                                    onFocused = {},
                                    modifier = Modifier.testTag("shelf_card_$idx"),
                                    cardWidth = 104.dp,
                                    cardHeight = 152.dp,
                                    backdropUrl = "https://image.tmdb.org/t/p/w780/b_$idx.jpg",
                                    officialLogoUrl = "https://image.tmdb.org/t/p/w500/l_$idx.png",
                                    subtitle = "2024 • Azione",
                                    rating = 8.1,
                                    expandOnFocus = true
                                )
                            }
                        }
                    }
                }
            }
        }

        fun settleScroll() {
            repeat(6) {
                composeRule.mainClock.advanceTimeBy(100L)
                composeRule.waitForIdle()
            }
        }

        composeRule.mainClock.advanceTimeBy(50L)
        composeRule.waitForIdle()

        val rowBounds = composeRule.onNodeWithTag("test_shelf_row").getUnclippedBoundsInRoot()

        composeRule.onNodeWithTag("shelf_card_0").requestFocus()
        settleScroll()

        for (idx in 0 until totalItems) {
            if (idx > 0) {
                composeRule.onNodeWithTag("shelf_card_${idx - 1}").performKeyInput {
                    pressKey(Key.DirectionRight)
                }
                settleScroll()
            }
            val bounds = composeRule.onNodeWithTag("shelf_card_$idx").getUnclippedBoundsInRoot()
            val width = bounds.right - bounds.left
            assertTrue(
                "Scrolling RIGHT card $idx should expand into widescreen (width=$width)",
                width >= 200.dp
            )
            assertTrue(
                "Scrolling RIGHT card $idx left edge (${bounds.left}) must not be clipped past row left (${rowBounds.left})",
                bounds.left >= rowBounds.left - 1.dp
            )
            assertTrue(
                "Scrolling RIGHT card $idx right edge (${bounds.right}) must not be clipped past row right (${rowBounds.right})",
                bounds.right <= rowBounds.right + 1.dp
            )
        }

        for (idx in (totalItems - 2) downTo 0) {
            composeRule.onNodeWithTag("shelf_card_${idx + 1}").performKeyInput {
                pressKey(Key.DirectionLeft)
            }
            settleScroll()
            val bounds = composeRule.onNodeWithTag("shelf_card_$idx").getUnclippedBoundsInRoot()
            val width = bounds.right - bounds.left
            assertTrue(
                "Scrolling LEFT card $idx should expand into widescreen (width=$width)",
                width >= 200.dp
            )
            assertTrue(
                "Scrolling LEFT card $idx left edge (${bounds.left}) must not be clipped past row left (${rowBounds.left})",
                bounds.left >= rowBounds.left - 1.dp
            )
            assertTrue(
                "Scrolling LEFT card $idx right edge (${bounds.right}) must not be clipped past row right (${rowBounds.right})",
                bounds.right <= rowBounds.right + 1.dp
            )
        }
    }

    @Test
    fun `vod and series poster miniatures remain 100 percent unclipped when sort and filter bars are active`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedRichCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("fire_tv_filtered_root")
                ) {
                    HomeScreen(
                        viewModel = homeVm,
                        onSwitchProfile = {},
                        onOpenSettings = {},
                        onOpenVodDetail = {},
                        onOpenSeriesDetail = {},
                        onLaunchPlayer = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val rootBounds = composeRule.onNodeWithTag("fire_tv_filtered_root").getUnclippedBoundsInRoot()

        // 1. VOD with RECENTLY_ADDED + rating filter active (mov_12 is the most recently added -> first card)
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.VOD) {
                homeVm.selectTab(HomeTab.VOD)
            }
            if (homeVm.catalogFilterState.value.sortOrder != MediaSortOrder.RECENTLY_ADDED) {
                homeVm.setCatalogSortOrder(MediaSortOrder.RECENTLY_ADDED)
            }
            if (homeVm.catalogFilterState.value.ratingFilter != MediaRatingFilter.SEVEN_PLUS) {
                homeVm.setCatalogRatingFilter(MediaRatingFilter.SEVEN_PLUS)
            }
            composeRule.onAllNodesWithTag("catalog_active_filter_bar").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("vod_card_mov_12").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val vodFilteredBounds = composeRule.onAllNodesWithTag("vod_card_mov_12")[0].getUnclippedBoundsInRoot()
        assertTrue(
            "Filtered VOD poster bottom (${vodFilteredBounds.bottom}) must fit cleanly inside 540dp viewport (${rootBounds.bottom})",
            vodFilteredBounds.bottom <= rootBounds.bottom
        )

        // Also check TITLE_DESC sort order ("Film Epico 9" -> mov_9 is first alphabetically Z-A)
        composeRule.runOnUiThread {
            homeVm.setCatalogSortOrder(MediaSortOrder.TITLE_DESC)
        }
        try {
            composeRule.waitUntil(timeoutMillis = 8_000L) {
                val hasMov9Node = composeRule.onAllNodesWithTag("vod_card_mov_9").fetchSemanticsNodes().isNotEmpty()
                hasMov9Node && homeVm.filteredMovies.value.firstOrNull()?.streamId == "mov_9"
            }
        } catch (t: Throwable) {
            val ids = homeVm.filteredMovies.value.map { "${it.streamId}:${it.title}" }
            val mov12Count = composeRule.onAllNodesWithTag("vod_card_mov_12").fetchSemanticsNodes().size
            val mov9Count = composeRule.onAllNodesWithTag("vod_card_mov_9").fetchSemanticsNodes().size
            throw AssertionError(
                "Timed out waiting for TITLE_DESC mov_9. tab=${homeVm.currentTab.value}, " +
                    "filter=${homeVm.catalogFilterState.value}, movies=$ids, " +
                    "mov12Nodes=$mov12Count, mov9Nodes=$mov9Count",
                t
            )
        }
        composeRule.waitForIdle()
        val vodDescBounds = composeRule.onAllNodesWithTag("vod_card_mov_9")[0].getUnclippedBoundsInRoot()
        assertTrue(
            "Z-A sorted VOD poster bottom (${vodDescBounds.bottom}) must fit cleanly inside 540dp viewport (${rootBounds.bottom})",
            vodDescBounds.bottom <= rootBounds.bottom
        )

        // 2. Series with RECENTLY_ADDED + year filter active (ser_12 is first)
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.SERIES) {
                homeVm.selectTab(HomeTab.SERIES)
            }
            if (homeVm.catalogFilterState.value.sortOrder != MediaSortOrder.RECENTLY_ADDED) {
                homeVm.setCatalogSortOrder(MediaSortOrder.RECENTLY_ADDED)
            }
            if (homeVm.catalogFilterState.value.yearFilter != MediaYearFilter.CLASSIC) {
                homeVm.setCatalogYearFilter(MediaYearFilter.CLASSIC)
            }
            composeRule.onAllNodesWithTag("catalog_active_filter_bar").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("series_card_ser_12").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        val seriesFilteredBounds = composeRule.onAllNodesWithTag("series_card_ser_12")[0].getUnclippedBoundsInRoot()
        assertTrue(
            "Filtered Series poster bottom (${seriesFilteredBounds.bottom}) must fit cleanly inside 540dp viewport (${rootBounds.bottom})",
            seriesFilteredBounds.bottom <= rootBounds.bottom
        )
    }

    @Test
    fun `searching and clearing or navigating back across all sections never crashes`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedRichCatalog(app, includeWatchHistory = true)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                HomeScreen(
                    viewModel = homeVm,
                    onSwitchProfile = {},
                    onOpenSettings = {},
                    onOpenVodDetail = {},
                    onOpenSeriesDetail = {},
                    onLaunchPlayer = {}
                )
            }
        }
        composeRule.waitForIdle()

        val allTabs = listOf(
            HomeTab.HOME to "Film",
            HomeTab.LIVE to "Sport",
            HomeTab.VOD to "Epico",
            HomeTab.SERIES to "Reality",
            HomeTab.EPG to "Sport",
            HomeTab.FAVORITES to "Film",
            HomeTab.RECENTS to "Epico",
            HomeTab.DISCOVER to "Matrix"
        )

        allTabs.forEach { (tab, query) ->
            homeVm.selectTab(tab)
            if (tab == HomeTab.LIVE) {
                // Exercise Categories -> Channels transition and back
                homeVm.openCategory("Sport")
            }
            composeRule.waitForIdle()

            // Enter search query -> show filtered results
            homeVm.setSearchQuery(query)
            composeRule.waitForIdle()
            assertEquals(query, homeVm.searchQuery.value)

            // Simulate Back from search results -> clears query cleanly without crash
            homeVm.setSearchQuery("")
            composeRule.waitForIdle()
            assertEquals("", homeVm.searchQuery.value)

            if (tab == HomeTab.LIVE) {
                // Return back to Live Categories picker cleanly
                homeVm.closeOpenedCategory()
                composeRule.waitForIdle()
            }
        }
    }

    @Test
    fun `live channel zap HUD switches instantaneously forward and backward without switch veil animation`() {
        var visible by mutableStateOf(true)
        var direction by mutableIntStateOf(1)
        var media by mutableStateOf(
            ActiveMediaDescriptor(
                profileId = 1L,
                contentType = MediaContentType.LIVE,
                contentId = "ch_1",
                title = "Rai 1 HD",
                subtitle = "Intrattenimento",
                streamUrl = "https://example.com/1.m3u8"
            )
        )

        composeRule.setContent {
            AetherTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PlayerLiveChannelSwitchVeil(
                        visible = visible,
                        zapDirection = direction,
                        modifier = Modifier.fillMaxSize()
                    )
                    PlayerChannelZapHud(
                        visible = visible,
                        media = media,
                        epg = null,
                        zapDirection = direction
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("player_channel_switch_veil").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("player_channel_zap_hud").fetchSemanticsNodes().isNotEmpty())

        // Zap next channel (+1) and previous channel (-1) instantaneously without animations
        direction = 1
        media = media.copy(contentId = "ch_2", title = "Canale 5 HD")
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("player_channel_zap_hud").fetchSemanticsNodes().isNotEmpty())

        direction = -1
        media = media.copy(contentId = "ch_1", title = "Rai 1 HD")
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("player_channel_zap_hud").fetchSemanticsNodes().isNotEmpty())

        visible = false
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("player_channel_zap_hud").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `Azzera filtri button is visible and clickable in Film and Serie TV when filters are active`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedRichCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                HomeScreen(
                    viewModel = homeVm,
                    onSwitchProfile = {},
                    onOpenSettings = {},
                    onOpenVodDetail = {},
                    onOpenSeriesDetail = {},
                    onLaunchPlayer = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Film: activate sort + rating filter, verify Azzera filtri is shown and clicking resets filters
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.VOD) homeVm.selectTab(HomeTab.VOD)
            if (homeVm.catalogFilterState.value.sortOrder != MediaSortOrder.RECENTLY_ADDED) {
                homeVm.setCatalogSortOrder(MediaSortOrder.RECENTLY_ADDED)
            }
            if (homeVm.catalogFilterState.value.ratingFilter != MediaRatingFilter.SEVEN_PLUS) {
                homeVm.setCatalogRatingFilter(MediaRatingFilter.SEVEN_PLUS)
            }
            composeRule.onAllNodesWithTag("catalog_active_filter_reset").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("catalog_active_filter_reset").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Clicking Azzera filtri in Film must reset active filters to default",
            !homeVm.catalogFilterState.value.hasActiveFilters
        )

        // 2. Serie TV: activate year filter, verify Azzera filtri is shown and clicking resets filters
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.SERIES) homeVm.selectTab(HomeTab.SERIES)
            if (homeVm.catalogFilterState.value.yearFilter != MediaYearFilter.CLASSIC) {
                homeVm.setCatalogYearFilter(MediaYearFilter.CLASSIC)
            }
            composeRule.onAllNodesWithTag("catalog_active_filter_reset").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("catalog_active_filter_reset").performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Clicking Azzera filtri in Serie TV must reset active filters to default",
            !homeVm.catalogFilterState.value.hasActiveFilters
        )
    }

    @Test
    fun `entering Film section with single category and large catalog never crashes or runaway paginates`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedRichCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("fire_tv_sidebar_root")
                ) {
                    HomeScreen(
                        viewModel = homeVm,
                        onSwitchProfile = {},
                        onOpenSettings = {},
                        onOpenVodDetail = {},
                        onOpenSeriesDetail = {},
                        onLaunchPlayer = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Navigate directly into Film (HomeTab.VOD) and settle multiple frames
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            if (homeVm.currentTab.value != HomeTab.VOD) homeVm.selectTab(HomeTab.VOD)
            composeRule.onAllNodesWithTag("vod_card_mov_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        assertEquals(HomeTab.VOD, homeVm.currentTab.value)

        // Expand lateral sidebar via focus and verify full-screen seamless scrim spans 100% of root viewport
        val rootBounds = composeRule.onNodeWithTag("fire_tv_sidebar_root").getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("rail_tab_VOD").requestFocus()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        val scrimBounds = composeRule.onNodeWithTag("lateral_sidebar_scrim").getUnclippedBoundsInRoot()
        assertEquals("Expanded sidebar scrim must start at left edge 0", rootBounds.left, scrimBounds.left)
        assertEquals("Expanded sidebar scrim must start at top edge 0", rootBounds.top, scrimBounds.top)
        assertEquals("Expanded sidebar scrim must reach full right edge", rootBounds.right, scrimBounds.right)
        assertEquals("Expanded sidebar scrim must reach full bottom edge", rootBounds.bottom, scrimBounds.bottom)
    }

    @Test
    fun `EpgGuideTab with literal Tutti category and duplicate EPG rows never crashes`() {
        val now = System.currentTimeMillis()
        val channels = listOf(
            Channel(
                id = 1L,
                profileId = 1L,
                streamId = "ch_1",
                name = "Rai 1 HD",
                streamUrl = "https://example.com/1.m3u8",
                epgChannelId = "rai1.it",
                categoryName = "Tutti"
            ),
            Channel(
                id = 2L,
                profileId = 1L,
                streamId = "ch_2",
                name = "Canale 5 HD",
                streamUrl = "https://example.com/2.m3u8",
                epgChannelId = "canale5.it",
                categoryName = "tutti"
            ),
            Channel(
                id = 3L,
                profileId = 1L,
                streamId = "ch_3",
                name = "Sky Sport Uno",
                streamUrl = "https://example.com/3.m3u8",
                epgChannelId = "skysport1.it",
                categoryName = "Sport"
            )
        )
        val duplicatePrograms = mapOf(
            "rai1.it" to listOf(
                EpgProgram(
                    id = 1L,
                    profileId = 1L,
                    channelEpgId = "rai1.it",
                    title = "TG1",
                    description = "Notiziario",
                    startTimeMs = now - 600_000L,
                    endTimeMs = now + 1_200_000L
                ),
                EpgProgram(
                    id = 2L,
                    profileId = 1L,
                    channelEpgId = "rai1.it",
                    title = "TG1",
                    description = "Notiziario",
                    startTimeMs = now - 600_000L,
                    endTimeMs = now + 1_200_000L
                )
            )
        )

        composeRule.setContent {
            AetherTheme {
                EpgGuideTab(
                    channels = channels,
                    availableCategories = listOf("Tutti", "tutti", "Sport", "SPORT", "Cinema"),
                    epgProgramsByChannel = duplicatePrograms,
                    nowNextEpg = emptyMap(),
                    selectedCategory = "Tutti",
                    onSelectCategory = {},
                    onPlayChannel = {},
                    onSyncEpg = {},
                    topContentFocusRequester = FocusRequester(),
                    upFocusRequester = FocusRequester.Default,
                    leftFocusRequester = FocusRequester.Default
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("epg_search_button").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("epg_channel_row_ch_1").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `tablet VOD player omits duplicated center transport buttons and keeps bottom-left cinema dock`() {
        composeRule.setContent {
            AetherTheme {
                Box(modifier = Modifier.size(width = 840.dp, height = 520.dp)) {
                    PrimeVideoVodOsd(
                        media = ActiveMediaDescriptor(
                            profileId = 1L,
                            contentType = MediaContentType.VOD,
                            contentId = "mov_1",
                            title = "Inception",
                            subtitle = "2010 • Sci-Fi",
                            streamUrl = "https://example.com/vod/1.mp4"
                        ),
                        playbackState = PlayerPlaybackState(
                            isPlaying = true,
                            isBuffering = false,
                            currentPositionMs = 600_000L,
                            durationMs = 7_200_000L,
                            bufferedPositionMs = 900_000L
                        ),
                        aspectMode = VideoAspectMode.FIT,
                        showPipButton = true,
                        sleepTimerPreset = SleepTimerPreset.OFF,
                        sleepTimerRemainingMs = null,
                        showSleepTimerPopover = false,
                        isSeriesEpisode = false,
                        hasNextEpisode = false,
                        nextEpisodeTitle = "",
                        playPauseFocusRequester = FocusRequester(),
                        onBack = {},
                        onEnterPip = {},
                        onTogglePlayPause = {},
                        onSeekBy = {},
                        onSeekTo = {},
                        onRestartProgram = {},
                        onPlayNextEpisode = {},
                        onOpenTracks = {},
                        onOpenSpeed = {},
                        onToggleMute = {},
                        onToggleSleepTimerPopover = {},
                        onSelectSleepTimer = {},
                        onToggleFullscreen = {},
                        onOpenExternal = {},
                        onUserInteraction = {},
                        isTv = false
                    )
                }
            }
        }
        composeRule.waitForIdle()
        // Tablet MUST have exactly ONE play/pause button located in the bottom-left cinema dock (never duplicated at center)
        val playPauseNodes = composeRule.onAllNodesWithTag("player_play_pause_button")
        assertEquals(
            "Tablet VOD player must render only one play/pause button (no duplicated center overlay)",
            1,
            playPauseNodes.fetchSemanticsNodes().size
        )
        val playBounds = playPauseNodes[0].getUnclippedBoundsInRoot()
        assertTrue(
            "Tablet play/pause button must reside in the bottom bar (top=${playBounds.top}), not centered",
            playBounds.top > 300.dp
        )
        assertEquals(
            "Tablet VOD player must render only one rewind button in the bottom bar",
            1,
            composeRule.onAllNodesWithTag("player_rewind_10_button").fetchSemanticsNodes().size
        )
        assertTrue(
            "Tablet VOD player must render the clean bottom touch dock",
            composeRule.onAllNodesWithTag("player_touch_bottom_dock").fetchSemanticsNodes().isNotEmpty()
        )
        val backBounds = composeRule.onAllNodesWithTag("player_back_button")[0].getUnclippedBoundsInRoot()
        assertTrue(
            "Tablet VOD back button must sit cleanly in the top-left bar (top=${backBounds.top})",
            backBounds.top < 100.dp
        )
    }

    @Test
    fun `smartphone VOD player removes centered overlay controls and places transport in clean bottom dock`() {
        var playClicks = 0
        var seekDelta = 0L
        composeRule.setContent {
            AetherTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 520.dp)) {
                    PrimeVideoVodOsd(
                        media = ActiveMediaDescriptor(
                            profileId = 1L,
                            contentType = MediaContentType.VOD,
                            contentId = "mov_2",
                            title = "Interstellar",
                            subtitle = "2014 • Sci-Fi",
                            streamUrl = "https://example.com/vod/2.mp4"
                        ),
                        playbackState = PlayerPlaybackState(
                            isPlaying = true,
                            isBuffering = false,
                            currentPositionMs = 120_000L,
                            durationMs = 6_000_000L,
                            bufferedPositionMs = 300_000L
                        ),
                        aspectMode = VideoAspectMode.FIT,
                        showPipButton = true,
                        sleepTimerPreset = SleepTimerPreset.OFF,
                        sleepTimerRemainingMs = null,
                        showSleepTimerPopover = false,
                        isSeriesEpisode = false,
                        hasNextEpisode = false,
                        nextEpisodeTitle = "",
                        playPauseFocusRequester = FocusRequester(),
                        onBack = {},
                        onEnterPip = {},
                        onTogglePlayPause = { playClicks++ },
                        onSeekBy = { seekDelta = it },
                        onSeekTo = {},
                        onRestartProgram = {},
                        onPlayNextEpisode = {},
                        onOpenTracks = {},
                        onOpenSpeed = {},
                        onToggleMute = {},
                        onToggleSleepTimerPopover = {},
                        onSelectSleepTimer = {},
                        onToggleFullscreen = {},
                        onOpenExternal = {},
                        onUserInteraction = {},
                        isTv = false
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val playPauseNodes = composeRule.onAllNodesWithTag("player_play_pause_button")
        assertEquals(
            "Smartphone VOD player must render only one play/pause button",
            1,
            playPauseNodes.fetchSemanticsNodes().size
        )
        val playBounds = playPauseNodes[0].getUnclippedBoundsInRoot()
        assertTrue(
            "Smartphone play/pause must reside in the bottom dock (top=${playBounds.top}), not centered over video",
            playBounds.top > 340.dp
        )
        assertEquals(
            "Smartphone VOD player must not duplicate back button in the bottom bar",
            0,
            composeRule.onAllNodesWithTag("player_return_title_pill").fetchSemanticsNodes().size
        )
        assertTrue(
            "Smartphone VOD player must render the clean bottom touch dock",
            composeRule.onAllNodesWithTag("player_touch_bottom_dock").fetchSemanticsNodes().isNotEmpty()
        )
        composeRule.onNodeWithTag("player_play_pause_button").performClick()
        composeRule.onNodeWithTag("player_rewind_10_button").performClick()
        assertEquals(1, playClicks)
        assertEquals(-10_000L, seekDelta)
    }

    @Test
    fun `smartphone and tablet Live TV bottom dock exposes channel zap and transport cleanly without center controls`() {
        var prevClicks = 0
        var nextClicks = 0
        var playClicks = 0
        composeRule.setContent {
            AetherTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 740.dp)) {
                    com.example.ui.player.PlayerBottomOsd(
                        media = ActiveMediaDescriptor(
                            profileId = 1L,
                            contentType = MediaContentType.LIVE,
                            contentId = "rai1",
                            title = "Rai 1 HD",
                            streamUrl = "https://example.com/live/rai1.m3u8",
                            categoryName = "Nazionali"
                        ),
                        playbackState = PlayerPlaybackState(isPlaying = true),
                        currentEpg = null,
                        isLive = true,
                        aspectMode = VideoAspectMode.FIT,
                        isEpgOverlayOpen = false,
                        sleepTimerPreset = SleepTimerPreset.OFF,
                        sleepTimerRemainingMs = null,
                        showSleepTimerPopover = false,
                        showMoreMenu = false,
                        playPauseFocusRequester = FocusRequester(),
                        onToggleMoreMenu = {},
                        onToggleSleepTimerPopover = {},
                        onSelectSleepTimer = {},
                        onTogglePlayPause = { playClicks++ },
                        onToggleMute = {},
                        onRestartProgram = {},
                        onJumpToLive = {},
                        onSeekBy = {},
                        onSeekTo = {},
                        onOpenTracks = {},
                        onOpenSpeed = {},
                        onToggleEpgOverlay = {},
                        onToggleFullscreen = {},
                        onOpenExternal = {},
                        onUserInteraction = {},
                        isMobileTouch = true,
                        onPreviousChannel = { prevClicks++ },
                        onNextChannel = { nextClicks++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("player_touch_bottom_dock").fetchSemanticsNodes().isNotEmpty())
        assertEquals(0, composeRule.onAllNodesWithTag("player_mobile_live_play_pause_button").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("player_live_prev_channel_button").performClick()
        composeRule.onNodeWithTag("player_live_play_pause_button").performClick()
        composeRule.onNodeWithTag("player_live_next_channel_button").performClick()
        assertEquals(1, prevClicks)
        assertEquals(1, playClicks)
        assertEquals(1, nextClicks)
    }
}

