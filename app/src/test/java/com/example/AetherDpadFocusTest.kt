package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvNavRailItem
import com.example.ui.components.AetherTvSwitchRow
import com.example.ui.components.GlassCard
import com.example.ui.components.LazyPaginationFooter
import com.example.ui.components.ScrollToTopPill
import com.example.ui.theme.AetherTheme
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AetherDpadFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `dpad center and enter activate list cards, buttons, chips, switches and nav rail items`() {
        var cardClicks = 0
        var cardMenuLongClicks = 0
        var buttonClicks = 0
        var chipClicks = 0
        var switchValue = false
        var navClicks = 0

        composeRule.setContent {
            AetherTheme {
                var checked by remember { mutableStateOf(false) }
                Column {
                    GlassCard(
                        onClick = { cardClicks++ },
                        onLongClick = { cardMenuLongClicks++ },
                        modifier = Modifier.testTag("test_card")
                    ) {
                        Text("Channel Card")
                    }

                    AetherTvButton(
                        onClick = { buttonClicks++ },
                        modifier = Modifier.testTag("test_button")
                    ) {
                        Text("Play")
                    }

                    AetherTvFilterChip(
                        selected = false,
                        onClick = { chipClicks++ },
                        label = "Sport",
                        modifier = Modifier.testTag("test_chip")
                    )

                    AetherTvSwitchRow(
                        title = "Auto Sync",
                        checked = checked,
                        onCheckedChange = {
                            checked = it
                            switchValue = it
                        },
                        modifier = Modifier.testTag("test_switch")
                    )

                    AetherTvNavRailItem(
                        selected = false,
                        icon = Icons.Rounded.LiveTv,
                        label = "Live TV",
                        onClick = { navClicks++ },
                        modifier = Modifier.testTag("test_nav")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_card").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("test_card").performKeyInput {
            pressKey(Key.DirectionCenter)
            pressKey(Key.Menu)
        }
        assertEquals(1, cardClicks)
        assertEquals(1, cardMenuLongClicks)

        composeRule.onNodeWithTag("test_button").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("test_button").performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, buttonClicks)

        composeRule.onNodeWithTag("test_chip").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("test_chip").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(1, chipClicks)

        composeRule.onNodeWithTag("test_switch").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("test_switch").performKeyInput { pressKey(Key.DirectionCenter) }
        assertTrue(switchValue)

        composeRule.onNodeWithTag("test_nav").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("test_nav").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(1, navClicks)
    }

    @Test
    fun `lazy pagination footer and scroll to top pill respond to dpad activation`() {
        var scrollTopClicks = 0

        composeRule.setContent {
            AetherTheme {
                var loaded by remember { mutableStateOf(60) }
                val total = 120
                Column {
                    LazyPaginationFooter(
                        loadedCount = loaded,
                        totalCount = total,
                        itemLabel = "canali",
                        onLoadMore = { loaded = total }
                    )
                    ScrollToTopPill(
                        visible = true,
                        onClick = { scrollTopClicks++ }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Caricati 60 di 120 canali").assertIsDisplayed()
        composeRule.onNodeWithTag("lazy_load_more_button").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("lazy_load_more_button").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithText("Tutti i 120 canali caricati").assertIsDisplayed()

        composeRule.onNodeWithTag("scroll_to_top_pill").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("scroll_to_top_pill").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, scrollTopClicks)
    }

    @Test
    fun `tmdb hero, action bar, cast carousel, and sleep timer respond to clicks and dpad`() {
        var playClicks = 0
        var trailerClicks = 0
        var favoriteClicks = 0
        var clickedGenre = ""
        var clickedActor = ""
        var selectedSleepMinutes = -1

        composeRule.setContent {
            AetherTheme {
                val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                Column {
                    com.example.ui.detail.TmdbHeroHeader(
                        title = "Dune: Part Two",
                        officialLogoUrl = "",
                        backdropUrl = "",
                        tagline = "Long live the fighters.",
                        rating = 8.4,
                        releaseYear = "2024",
                        runtimeMinutes = 166,
                        numberOfSeasons = 0,
                        certification = "PG-13",
                        genres = listOf("Fantascienza", "Avventura"),
                        audioSubtitleInfo = "4K • HEVC • Italiano",
                        isTmdbEnriched = true,
                        backTestTag = "test_back",
                        onBack = {},
                        onGenreClick = { clickedGenre = it }
                    )
                    com.example.ui.detail.TmdbTranslucentActionBar(
                        playLabel = "Riproduci",
                        isFavorite = false,
                        hasTrailer = true,
                        playButtonFocusRequester = playFocus,
                        playTestTag = "test_tmdb_play",
                        trailerTestTag = "test_tmdb_trailer",
                        favoriteTestTag = "test_tmdb_favorite",
                        onPlay = { playClicks++ },
                        onWatchTrailer = { trailerClicks++ },
                        onToggleFavorite = { favoriteClicks++ }
                    )
                    com.example.ui.detail.CastAndCrewCarousel(
                        cast = listOf(
                            com.example.domain.model.TmdbCastMember(
                                personId = 1190668,
                                name = "Timothée Chalamet",
                                character = "Paul Atreides"
                            )
                        ),
                        onActorClick = { clickedActor = it.name }
                    )
                    com.example.ui.player.SleepTimerPopover(
                        activePreset = com.example.ui.player.SleepTimerPreset.OFF,
                        remainingMs = null,
                        onSelectPreset = { selectedSleepMinutes = it.durationMinutes ?: -1 }
                    )
                }
            }
        }

        composeRule.onNodeWithText("PG-13").assertIsDisplayed()
        composeRule.onNodeWithText("8.4").assertIsDisplayed()
        composeRule.onNodeWithTag("genre_pill_fantascienza").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("Fantascienza", clickedGenre)

        composeRule.onNodeWithTag("test_tmdb_play").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("test_tmdb_trailer").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("test_tmdb_favorite").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, playClicks)
        assertEquals(1, trailerClicks)
        assertEquals(1, favoriteClicks)

        composeRule.onNodeWithTag("cast_card_1190668").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("Timothée Chalamet", clickedActor)

        composeRule.onNodeWithTag("sleep_preset_MIN_30").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(30, selectedSleepMinutes)
    }

    @Test
    fun `channel view mode selector stays collapsed until toggled and auto-hides after selection`() {
        var selectedMode = com.example.ui.home.ChannelViewMode.GRID

        composeRule.setContent {
            AetherTheme {
                var mode by remember { mutableStateOf(com.example.ui.home.ChannelViewMode.GRID) }
                com.example.ui.home.ChannelViewModeSelector(
                    currentMode = mode,
                    onSelectMode = {
                        mode = it
                        selectedMode = it
                    }
                )
            }
        }

        // Hidden by default so it does not interfere with categories/content
        composeRule.onNodeWithTag("live_view_mode_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("live_view_mode_selector").assertDoesNotExist()

        // Open popup via D-Pad and select LIST
        composeRule.onNodeWithTag("live_view_mode_toggle").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("live_view_mode_selector").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_view_mode_LIST").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(com.example.ui.home.ChannelViewMode.LIST, selectedMode)
        composeRule.onNodeWithTag("live_view_mode_selector").assertDoesNotExist()

        // Re-open and select COMPACT
        composeRule.onNodeWithTag("live_view_mode_toggle").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("channel_view_mode_COMPACT").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(com.example.ui.home.ChannelViewMode.COMPACT, selectedMode)

        // Re-open and select TILES
        composeRule.onNodeWithTag("live_view_mode_toggle").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("channel_view_mode_TILES").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(com.example.ui.home.ChannelViewMode.TILES, selectedMode)
        assertEquals(com.example.ui.home.ChannelViewMode.GRID, selectedMode.next())
    }

    @Test
    fun `remote seek accumulator increments by 10s per press and clamps to media bounds`() {
        val duration = 120_000L
        var preview = com.example.ui.player.RemoteSeekAccumulator.step(null, 30_000L, duration, +1)
        assertEquals(10_000L, preview.deltaMs)
        assertEquals(40_000L, preview.targetPositionMs)
        assertEquals("+10s", com.example.ui.player.RemoteSeekAccumulator.formatDelta(preview.effectiveDeltaMs))

        preview = com.example.ui.player.RemoteSeekAccumulator.step(preview, 30_000L, duration, +1)
        preview = com.example.ui.player.RemoteSeekAccumulator.step(preview, 30_000L, duration, +1)
        assertEquals(30_000L, preview.deltaMs)
        assertEquals(60_000L, preview.targetPositionMs)
        assertEquals("+30s", com.example.ui.player.RemoteSeekAccumulator.formatDelta(preview.effectiveDeltaMs))

        // Reversing direction subtracts 10s
        preview = com.example.ui.player.RemoteSeekAccumulator.step(preview, 30_000L, duration, -1)
        assertEquals(20_000L, preview.deltaMs)
        assertEquals(50_000L, preview.targetPositionMs)

        // Clamps to 0 when seeking past start
        var rewind = com.example.ui.player.RemoteSeekAccumulator.step(null, 15_000L, duration, -1)
        rewind = com.example.ui.player.RemoteSeekAccumulator.step(rewind, 15_000L, duration, -1)
        rewind = com.example.ui.player.RemoteSeekAccumulator.step(rewind, 15_000L, duration, -1)
        assertEquals(0L, rewind.targetPositionMs)
    }

    @Test
    fun `youtube video id extractor parses raw keys and full urls cleanly`() {
        assertEquals("dQw4w9WgXcQ", com.example.ui.detail.extractYoutubeVideoId("dQw4w9WgXcQ"))
        assertEquals(
            "dQw4w9WgXcQ",
            com.example.ui.detail.extractYoutubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&feature=share")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            com.example.ui.detail.extractYoutubeVideoId("https://youtu.be/dQw4w9WgXcQ?t=12")
        )
        assertEquals(
            "dQw4w9WgXcQ",
            com.example.ui.detail.extractYoutubeVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ?autoplay=1")
        )
    }

    @Test
    fun `series overlay logic finds next episode across seasons and gates skip intro cleanly`() {
        val episodes = listOf(
            com.example.domain.model.SeriesEpisode(
                id = 1L,
                profileId = 1L,
                seriesId = "s1",
                episodeId = "e1",
                seasonNumber = 1,
                episodeNumber = 1,
                title = "Pilota",
                streamUrl = "https://example.com/s1e1.mp4"
            ),
            com.example.domain.model.SeriesEpisode(
                id = 2L,
                profileId = 1L,
                seriesId = "s1",
                episodeId = "e2",
                seasonNumber = 1,
                episodeNumber = 2,
                title = "Secondo",
                streamUrl = "https://example.com/s1e2.mp4"
            ),
            com.example.domain.model.SeriesEpisode(
                id = 3L,
                profileId = 1L,
                seriesId = "s1",
                episodeId = "e3",
                seasonNumber = 2,
                episodeNumber = 1,
                title = "Nuova Stagione",
                streamUrl = "https://example.com/s2e1.mp4"
            )
        )

        val next1 = com.example.ui.player.SeriesOverlayLogic.findNextEpisode(episodes, "e1")
        assertEquals("e2", next1?.episodeId)
        val next2 = com.example.ui.player.SeriesOverlayLogic.findNextEpisode(episodes, "e2")
        assertEquals("e3", next2?.episodeId)
        assertEquals("S2E1", com.example.ui.player.SeriesOverlayLogic.formatEpisodeBadge(next2!!))
        assertEquals(null, com.example.ui.player.SeriesOverlayLogic.findNextEpisode(episodes, "e3"))

        // Skip intro visible in early intro window, hidden once past window or dismissed
        assertTrue(
            com.example.ui.player.SeriesOverlayLogic.shouldShowSkipIntroFloating(
                contentType = com.example.domain.model.MediaContentType.EPISODE,
                positionMs = 15_000L,
                durationMs = 2_400_000L,
                dismissed = false
            )
        )
        assertEquals(
            100_000L,
            com.example.ui.player.SeriesOverlayLogic.computeSkipIntroTargetMs(
                positionMs = 15_000L,
                durationMs = 2_400_000L
            )
        )
        assertTrue(
            com.example.ui.player.SeriesOverlayLogic.shouldShowNextEpisodeFloating(
                contentType = com.example.domain.model.MediaContentType.EPISODE,
                hasNextEpisode = true,
                positionMs = 2_370_000L,
                durationMs = 2_400_000L,
                isEnded = false,
                dismissed = false
            )
        )
    }

    @Test
    fun `resume timestamp formatter formats minutes and hours cleanly`() {
        assertEquals("00:05", com.example.ui.detail.formatResumeTimestamp(5_000L))
        assertEquals("04:32", com.example.ui.detail.formatResumeTimestamp(272_000L))
        assertEquals("1:12:08", com.example.ui.detail.formatResumeTimestamp(4_328_000L))
    }

    @Test
    fun `update feed normalizer resolves github shorthand, web repo, blob json and direct feed urls`() {
        assertEquals(
            "https://api.github.com/repos/mario/aether-iptv/releases/latest",
            com.example.update.AppUpdateChecker.normalizeFeedUrl("mario/aether-iptv")
        )
        assertEquals(
            "https://api.github.com/repos/mario/aether-iptv/releases/latest",
            com.example.update.AppUpdateChecker.normalizeFeedUrl("https://github.com/mario/aether-iptv/")
        )
        assertEquals(
            "https://raw.githubusercontent.com/mario/aether-iptv/main/update-feed.json",
            com.example.update.AppUpdateChecker.normalizeFeedUrl("https://github.com/mario/aether-iptv/blob/main/update-feed.json")
        )
        assertEquals(
            "https://cdn.example.com/aether/update-feed.json",
            com.example.update.AppUpdateChecker.normalizeFeedUrl("https://cdn.example.com/aether/update-feed.json")
        )
    }

    @Test
    fun `update checker parses custom update-feed json and github releases apk assets`() {
        val checker = com.example.update.AppUpdateChecker()
        val customJson = """
            {
              "versionCode": 99,
              "versionName": "2.0.0",
              "apkUrl": "https://cdn.example.com/Aether-2.0.apk",
              "releaseNotes": "Nuovi filtri catalogo"
            }
        """.trimIndent()
        val parsedCustom = checker.parseManifestResponse(
            jsonString = customJson,
            fallbackUrl = "https://cdn.example.com/update-feed.json"
        )
        assertTrue(parsedCustom is com.example.update.AppUpdateCheckState.UpdateAvailable)
        val customInfo = (parsedCustom as com.example.update.AppUpdateCheckState.UpdateAvailable).info
        assertEquals("2.0.0", customInfo.latestVersionName)
        assertEquals(99, customInfo.latestVersionCode)
        assertEquals("https://cdn.example.com/Aether-2.0.apk", customInfo.updateUrl)

        val githubReleaseJson = """
            {
              "tag_name": "v9.5.0",
              "html_url": "https://github.com/mario/aether/releases/tag/v9.5.0",
              "body": "Fix Fire TV",
              "assets": [
                {
                  "name": "Aether-TV-Mobile.apk",
                  "browser_download_url": "https://github.com/mario/aether/releases/download/v9.5.0/Aether-TV-Mobile.apk"
                }
              ]
            }
        """.trimIndent()
        val parsedGitHub = checker.parseManifestResponse(
            jsonString = githubReleaseJson,
            fallbackUrl = "https://api.github.com/repos/mario/aether/releases/latest"
        )
        assertTrue(parsedGitHub is com.example.update.AppUpdateCheckState.UpdateAvailable)
        val ghInfo = (parsedGitHub as com.example.update.AppUpdateCheckState.UpdateAvailable).info
        assertEquals("v9.5.0", ghInfo.latestVersionName)
        assertEquals(
            "https://github.com/mario/aether/releases/download/v9.5.0/Aether-TV-Mobile.apk",
            ghInfo.updateUrl
        )
    }

    @Test
    fun `catalog sort and filter selector opens via dpad, applies sort, year and rating, and resets cleanly`() {
        var latestState = com.example.ui.home.CatalogFilterState()

        composeRule.setContent {
            AetherTheme {
                var state by remember { mutableStateOf(com.example.ui.home.CatalogFilterState()) }
                Column {
                    com.example.ui.home.CatalogSortFilterSelector(
                        filterState = state,
                        onSelectSortOrder = {
                            state = state.copy(sortOrder = it)
                            latestState = state
                        },
                        onSelectYearFilter = {
                            state = state.copy(yearFilter = it)
                            latestState = state
                        },
                        onSelectRatingFilter = {
                            state = state.copy(ratingFilter = it)
                            latestState = state
                        },
                        onReset = {
                            state = com.example.ui.home.CatalogFilterState()
                            latestState = state
                        }
                    )
                    com.example.ui.home.ActiveCatalogFilterBar(
                        filterState = state,
                        totalMatchingCount = 42,
                        itemLabel = "film",
                        onReset = {
                            state = com.example.ui.home.CatalogFilterState()
                            latestState = state
                        }
                    )
                }
            }
        }

        // Popover & active filter bar are hidden initially
        composeRule.onNodeWithTag("catalog_sort_filter_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("catalog_sort_filter_popover").assertDoesNotExist()
        composeRule.onNodeWithTag("catalog_active_filter_bar").assertDoesNotExist()

        // Open popover via D-Pad
        composeRule.onNodeWithTag("catalog_sort_filter_toggle").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("catalog_sort_filter_popover").assertIsDisplayed()

        // Pick Recently Added, Year 2024+, and Rating 7+
        composeRule.onNodeWithTag("catalog_sort_RECENTLY_ADDED").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("catalog_year_FROM_2024").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("catalog_rating_SEVEN_PLUS").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(com.example.ui.home.MediaSortOrder.RECENTLY_ADDED, latestState.sortOrder)
        assertEquals(com.example.ui.home.MediaYearFilter.FROM_2024, latestState.yearFilter)
        assertEquals(com.example.ui.home.MediaRatingFilter.SEVEN_PLUS, latestState.ratingFilter)
        assertTrue(latestState.hasActiveFilters)

        // Reset via popover reset button
        composeRule.onNodeWithTag("catalog_filter_reset_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(com.example.ui.home.CatalogFilterState(), latestState)
    }

    @Test
    fun `online discover tab shows tmdb setup cta when unconfigured and handles filter, watchlist and detail modal`() {
        var openedSettings = 0
        var toggledKey = ""
        var openedLocalMovieId = ""
        val sampleItem = com.example.domain.model.TmdbOnlineItem(
            tmdbId = 693134,
            mediaType = "movie",
            title = "Dune: Parte Due",
            releaseYear = "2024",
            voteAverage = 8.4
        )
        val matchedVod = com.example.domain.model.VodMovie(
            id = 10L,
            profileId = 1L,
            streamId = "vod_693134",
            title = "Dune: Parte Due",
            streamUrl = "https://example.com/dune2.mp4"
        )

        composeRule.setContent {
            AetherTheme {
                var configured by remember { mutableStateOf(false) }
                var filter by remember { mutableStateOf(com.example.domain.model.OnlineMediaFilter.ALL) }
                var savedKeys by remember { mutableStateOf(emptySet<String>()) }
                com.example.ui.home.OnlineDiscoverTab(
                    uiState = com.example.ui.home.OnlineDiscoverUiState(
                        isLoading = false,
                        isConfigured = configured,
                        items = if (configured) listOf(sampleItem) else emptyList()
                    ),
                    selectedFilter = filter,
                    watchlistItems = if (sampleItem.uniqueKey in savedKeys) listOf(sampleItem) else emptyList(),
                    watchlistKeys = savedKeys,
                    onSelectFilter = { filter = it },
                    onRefresh = {},
                    onToggleWatchlist = { item ->
                        toggledKey = item.uniqueKey
                        savedKeys = if (item.uniqueKey in savedKeys) savedKeys - item.uniqueKey else savedKeys + item.uniqueKey
                    },
                    onLoadDetailsAndMatch = { item ->
                        com.example.domain.model.TmdbOnlineMatchResult(
                            item = item,
                            matchedMovie = matchedVod,
                            isLoading = false
                        )
                    },
                    onOpenVodDetail = { openedLocalMovieId = it },
                    onOpenSeriesDetail = {},
                    onSearchInLocalCatalog = { _, _ -> },
                    onOpenSettings = {
                        openedSettings++
                        configured = true
                    }
                )
            }
        }

        // Unconfigured state shows Settings CTA
        composeRule.onNodeWithTag("online_configure_tmdb_button").assertIsDisplayed()
        composeRule.onNodeWithTag("online_configure_tmdb_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, openedSettings)

        // Configured state renders TMDB card, supports watchlist toggle and opens detail modal with local catalog match
        composeRule.onNodeWithTag("online_card_movie_693134").assertIsDisplayed()
        composeRule.onNodeWithTag("online_watchlist_toggle_movie_693134").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("movie_693134", toggledKey)

        composeRule.onNodeWithTag("online_card_movie_693134").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("online_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("online_open_in_library_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("vod_693134", openedLocalMovieId)
    }

    @Test
    fun `voice command parser normalizes Italian and English phrases and routes target tabs`() {
        val plain = com.example.ui.components.VoiceCommandParser.parse("Cerca Rai 1")
        assertEquals("Rai 1", plain.query)
        assertEquals(null, plain.targetTab)

        val liveChannel = com.example.ui.components.VoiceCommandParser.parse("Apri canale Sky Sport.")
        assertEquals("Sky Sport", liveChannel.query)
        assertEquals(com.example.ui.home.HomeTab.LIVE, liveChannel.targetTab)

        // Numbered Italian TV channels like "Canale 5" must keep "Canale 5" intact
        val canale5 = com.example.ui.components.VoiceCommandParser.parse("Metti Canale 5")
        assertEquals("Canale 5", canale5.query)
        assertEquals(com.example.ui.home.HomeTab.LIVE, canale5.targetTab)

        val movie = com.example.ui.components.VoiceCommandParser.parse("Cerca il film Dune")
        assertEquals("Dune", movie.query)
        assertEquals(com.example.ui.home.HomeTab.VOD, movie.targetTab)

        val series = com.example.ui.components.VoiceCommandParser.parse("Serie TV Breaking Bad?")
        assertEquals("Breaking Bad", series.query)
        assertEquals(com.example.ui.home.HomeTab.SERIES, series.targetTab)

        val online = com.example.ui.components.VoiceCommandParser.parse("Online Interstellar")
        assertEquals("Interstellar", online.query)
        assertEquals(com.example.ui.home.HomeTab.DISCOVER, online.targetTab)

        val englishMovie = com.example.ui.components.VoiceCommandParser.parse("Play movie Matrix")
        assertEquals("Matrix", englishMovie.query)
        assertEquals(com.example.ui.home.HomeTab.VOD, englishMovie.targetTab)

        val guide = com.example.ui.components.VoiceCommandParser.parse("Guida TV Italia 1")
        assertEquals("Italia 1", guide.query)
        assertEquals(com.example.ui.home.HomeTab.EPG, guide.targetTab)
    }

    @Test
    fun `voice search mic button and modal support dpad activation, live transcript, retry and fallback`() {
        var micClicks = 0
        var retries = 0
        var fallbacks = 0
        var cancels = 0

        composeRule.setContent {
            AetherTheme {
                var modalState by remember {
                    mutableStateOf<com.example.ui.components.VoiceListeningState>(
                        com.example.ui.components.VoiceListeningState.Listening(
                            partialText = "Film Dune",
                            rmsDb = 6f
                        )
                    )
                }
                Column {
                    com.example.ui.components.VoiceSearchMicButton(
                        isListening = false,
                        onClick = {
                            micClicks++
                            modalState = com.example.ui.components.VoiceListeningState.Error(
                                message = "Nessun audio rilevato",
                                canUseSystemFallback = true
                            )
                        },
                        modifier = Modifier.testTag("test_voice_mic")
                    )
                    com.example.ui.components.VoiceSearchModal(
                        state = modalState,
                        onDismiss = { cancels++ },
                        onRetry = { retries++ },
                        onUseSystemFallback = { fallbacks++ }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_search_modal").assertIsDisplayed()
        composeRule.onNodeWithText("Film Dune").assertIsDisplayed()

        // Activate mic button via D-Pad to transition modal into Error state
        composeRule.onNodeWithTag("test_voice_mic").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("test_voice_mic").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        assertEquals(1, micClicks)

        // Verify Retry, System Fallback, and Cancel buttons work via D-Pad
        composeRule.onNodeWithTag("voice_search_retry_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("voice_search_system_fallback_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("voice_search_cancel_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, retries)
        assertEquals(1, fallbacks)
        assertEquals(1, cancels)
    }

    @Test
    fun `channel zap scope cycles across all categories when opened from Tutti and respects explicit category or favorites filter`() {
        val allChannels = listOf(
            com.example.domain.model.Channel(
                id = 1L, profileId = 1L, streamId = "ch_rai1", name = "Rai 1",
                categoryName = "TV in chiaro", streamUrl = "https://example.com/1", isFavorite = true
            ),
            com.example.domain.model.Channel(
                id = 2L, profileId = 1L, streamId = "ch_canale5", name = "Canale 5",
                categoryName = "TV in chiaro", streamUrl = "https://example.com/2", isFavorite = false
            ),
            com.example.domain.model.Channel(
                id = 3L, profileId = 1L, streamId = "ch_skysport", name = "Sky Sport Uno",
                categoryName = "Sport", streamUrl = "https://example.com/3", isFavorite = true
            ),
            com.example.domain.model.Channel(
                id = 4L, profileId = 1L, streamId = "ch_cinema", name = "Sky Cinema Uno",
                categoryName = "Cinema", streamUrl = "https://example.com/4", isFavorite = false
            )
        )

        // Opened from "Tutti" (blank filter) -> cycles through ALL categories (TV in chiaro -> Sport -> Cinema)
        val allScope = com.example.ui.player.ChannelZapScopeLogic.resolveZapList(
            allChannels = allChannels,
            zapCategoryFilter = "",
            zapFavoritesOnly = false
        )
        assertEquals(4, allScope.size)
        val nextAfterCanale5 = com.example.ui.player.ChannelZapScopeLogic.nextChannelIndex(allScope, "ch_canale5", +1)
        assertEquals("ch_skysport", allScope[nextAfterCanale5].streamId)
        val nextAfterSport = com.example.ui.player.ChannelZapScopeLogic.nextChannelIndex(allScope, "ch_skysport", +1)
        assertEquals("ch_cinema", allScope[nextAfterSport].streamId)
        val wrappedToStart = com.example.ui.player.ChannelZapScopeLogic.nextChannelIndex(allScope, "ch_cinema", +1)
        assertEquals("ch_rai1", allScope[wrappedToStart].streamId)
        val wrappedBackwards = com.example.ui.player.ChannelZapScopeLogic.nextChannelIndex(allScope, "ch_rai1", -1)
        assertEquals("ch_cinema", allScope[wrappedBackwards].streamId)

        // Opened from explicit "Tutti" string also keeps all categories
        val tuttiScope = com.example.ui.player.ChannelZapScopeLogic.resolveZapList(
            allChannels = allChannels,
            zapCategoryFilter = "Tutti",
            zapFavoritesOnly = false
        )
        assertEquals(4, tuttiScope.size)

        // Opened from a specific category ("TV in chiaro") -> stays within that category
        val singleCategoryScope = com.example.ui.player.ChannelZapScopeLogic.resolveZapList(
            allChannels = allChannels,
            zapCategoryFilter = "TV in chiaro",
            zapFavoritesOnly = false
        )
        assertEquals(listOf("ch_rai1", "ch_canale5"), singleCategoryScope.map { it.streamId })

        // Opened from Favorites -> cycles across favorite channels regardless of category
        val favoritesScope = com.example.ui.player.ChannelZapScopeLogic.resolveZapList(
            allChannels = allChannels,
            zapCategoryFilter = "",
            zapFavoritesOnly = true
        )
        assertEquals(listOf("ch_rai1", "ch_skysport"), favoritesScope.map { it.streamId })
    }

    @Test
    fun `floating capsule nav bar switches active tab and reveals active label smoothly`() {
        var activeTab by mutableStateOf("LIVE")

        composeRule.setContent {
            AetherTheme {
                com.example.ui.components.AetherFloatingNavBar(
                    items = listOf(
                        com.example.ui.components.AetherFloatingNavItem(
                            id = "LIVE",
                            label = "Live TV",
                            icon = Icons.Rounded.LiveTv,
                            selected = activeTab == "LIVE",
                            onClick = { activeTab = "LIVE" }
                        ),
                        com.example.ui.components.AetherFloatingNavItem(
                            id = "VOD",
                            label = "Film",
                            icon = Icons.Rounded.LiveTv,
                            selected = activeTab == "VOD",
                            onClick = { activeTab = "VOD" }
                        )
                    )
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Live TV").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_VOD").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        assertEquals("VOD", activeTab)
        composeRule.onNodeWithText("Film").assertIsDisplayed()
    }

    @Test
    fun `intro duration plays full instant-start animation without being cut short`() {
        assertTrue(
            "Intro duration should play the full animation (~1.95s) starting immediately",
            com.example.ui.intro.AETHER_INTRO_DURATION_MS in 1600..2400
        )
    }

    @Test
    fun `update checker normalizes prefixed tags and suppresses already acknowledged release on startup`() {
        assertEquals(false, com.example.update.AppUpdateChecker.isRemoteSemverNewer("1.2", "v1.2"))
        assertEquals(false, com.example.update.AppUpdateChecker.isRemoteSemverNewer("1.2", "v1.2.0"))
        assertEquals(false, com.example.update.AppUpdateChecker.isRemoteSemverNewer("1.2", "aether-v1.2"))
        assertEquals(true, com.example.update.AppUpdateChecker.isRemoteSemverNewer("1.2", "aether-v1.3"))

        val releaseV13 = com.example.update.AppUpdateInfo(
            currentVersionName = "1.2",
            currentVersionCode = 3,
            latestVersionName = "v1.3.0",
            latestVersionCode = null,
            releaseNotes = "Nuova versione",
            updateUrl = "https://example.com/aether.apk",
            isUpdateAvailable = true
        )
        val sameReleaseAltTag = releaseV13.copy(latestVersionName = "aether-1.3")
        assertEquals("ver:1.3", releaseV13.versionKey())
        assertEquals(releaseV13.versionKey(), sameReleaseAltTag.versionKey())

        // Before acknowledgment -> prompt on startup
        assertTrue(com.example.update.AppUpdateChecker.shouldPromptStartupUpdate(releaseV13, ""))
        // After installing/ignoring -> do NOT re-prompt for the same version on startup
        assertEquals(
            false,
            com.example.update.AppUpdateChecker.shouldPromptStartupUpdate(sameReleaseAltTag, releaseV13.versionKey())
        )
        // When a newer release (v1.4) arrives -> prompt again automatically
        val releaseV14 = releaseV13.copy(latestVersionName = "v1.4")
        assertTrue(
            com.example.update.AppUpdateChecker.shouldPromptStartupUpdate(releaseV14, releaseV13.versionKey())
        )

        var ignoreClicks = 0
        var laterClicks = 0
        var updateClicks = 0
        composeRule.setContent {
            AetherTheme {
                com.example.ui.settings.AppUpdateDialog(
                    info = releaseV13,
                    onDismiss = { laterClicks++ },
                    onUpdateNow = { updateClicks++ },
                    onIgnoreVersion = { ignoreClicks++ }
                )
            }
        }
        composeRule.onNodeWithTag("update_ignore_version_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("update_later_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("update_now_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, ignoreClicks)
        assertEquals(1, laterClicks)
        assertEquals(1, updateClicks)
    }

    @Test
    fun `dpad down from top-left channel card moves strictly down even when neighbor card has EPG`() {
        val nowMs = System.currentTimeMillis()
        val epgWithProgram = com.example.domain.model.ChannelEpgNowNext(
            now = com.example.domain.model.EpgProgram(
                profileId = 1L,
                channelEpgId = "epg2",
                title = "Telegiornale Sera",
                startTimeMs = nowMs - 600_000L,
                endTimeMs = nowMs + 1_200_000L
            ),
            next = null
        )
        val ch1 = com.example.domain.model.Channel(
            id = 1L, profileId = 1L, streamId = "c1", name = "Rai 1",
            categoryName = "Generale", streamUrl = "https://example.com/1"
        )
        val ch2 = com.example.domain.model.Channel(
            id = 2L, profileId = 1L, streamId = "c2", name = "Rai 2",
            categoryName = "Generale", streamUrl = "https://example.com/2"
        )
        val ch3 = com.example.domain.model.Channel(
            id = 3L, profileId = 1L, streamId = "c3", name = "Rai 3",
            categoryName = "Generale", streamUrl = "https://example.com/3"
        )
        val ch4 = com.example.domain.model.Channel(
            id = 4L, profileId = 1L, streamId = "c4", name = "Canale 5",
            categoryName = "Generale", streamUrl = "https://example.com/4"
        )

        composeRule.setContent {
            AetherTheme {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                    ) {
                        com.example.ui.home.LiveChannelGridCard(
                            channel = ch1,
                            epg = null,
                            onPlay = {},
                            onPreview = {},
                            onToggleFavorite = {},
                            modifier = Modifier.weight(1f)
                        )
                        com.example.ui.home.LiveChannelGridCard(
                            channel = ch2,
                            epg = epgWithProgram,
                            onPlay = {},
                            onPreview = {},
                            onToggleFavorite = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                    ) {
                        com.example.ui.home.LiveChannelGridCard(
                            channel = ch3,
                            epg = null,
                            onPlay = {},
                            onPreview = {},
                            onToggleFavorite = {},
                            modifier = Modifier.weight(1f)
                        )
                        com.example.ui.home.LiveChannelGridCard(
                            channel = ch4,
                            epg = null,
                            onPlay = {},
                            onPreview = {},
                            onToggleFavorite = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Verify DPAD_DOWN from top-left (c1, no EPG) moves strictly to bottom-left (c3)
        // and does NOT jump right to (c2, with EPG)
        composeRule.onNodeWithTag("channel_card_c1").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("channel_card_c1").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_card_c3").assertIsFocused()
    }

    @Test
    fun `tmdb pause screensaver renders episode badge, title, synopsis and responds to dpad resume and exit`() {
        var resumeClicks = 0
        var exitClicks = 0
        val sampleInfo = com.example.ui.player.PauseScreensaverInfo(
            title = "Ozymandias",
            seriesTitle = "Breaking Bad",
            episodeBadge = "S5E14",
            subtitle = "Stagione 5 • Episodio 14",
            overview = "Le conseguenze delle scelte di Walter White raggiungono il punto di non ritorno nel deserto del Nuovo Messico.",
            backdropUrl = "https://image.tmdb.org/t/p/w1280/backdrop.jpg",
            officialLogoUrl = "https://image.tmdb.org/t/p/w500/logo.png",
            releaseYear = "2013",
            isEpisode = true
        )

        composeRule.setContent {
            AetherTheme {
                val resumeFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                com.example.ui.player.PlayerPauseScreensaver(
                    visible = true,
                    info = sampleInfo,
                    positionMs = 1_240_000L,
                    durationMs = 2_880_000L,
                    resumeFocusRequester = resumeFocus,
                    onResume = { resumeClicks++ },
                    onExit = { exitClicks++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_pause_screensaver").assertIsDisplayed()
        composeRule.onNodeWithText("IN PAUSA").assertIsDisplayed()
        composeRule.onNodeWithText("S5E14").assertIsDisplayed()
        composeRule.onNodeWithText("Ozymandias").assertIsDisplayed()
        composeRule.onNodeWithTag("pause_screensaver_synopsis").assertIsDisplayed()

        composeRule.onNodeWithTag("pause_screensaver_resume_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("pause_screensaver_exit_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(1, resumeClicks)
        assertEquals(1, exitClicks)
    }

    @Test
    fun `sky go epg timeline grid renders hero preview, time jumps, and persists category change callback`() {
        val nowMs = System.currentTimeMillis()
        val ch1 = com.example.domain.model.Channel(
            id = 1L, profileId = 1L, streamId = "sky1", channelNumber = 101,
            name = "Sky Atlantic", categoryName = "Intrattenimento",
            streamUrl = "https://example.com/sky1", epgChannelId = "sky_atlantic"
        )
        val ch2 = com.example.domain.model.Channel(
            id = 2L, profileId = 1L, streamId = "sky2", channelNumber = 201,
            name = "Sky Sport Uno", categoryName = "Sport",
            streamUrl = "https://example.com/sky2", epgChannelId = "sky_sport_1"
        )
        val prog1 = com.example.domain.model.EpgProgram(
            id = 10L, profileId = 1L, channelEpgId = "sky_atlantic",
            title = "House of the Dragon",
            description = "La guerra civile della Casa Targaryen entra nel vivo.",
            startTimeMs = nowMs - 900_000L, endTimeMs = nowMs + 2_700_000L
        )
        val progNext = com.example.domain.model.EpgProgram(
            id = 11L, profileId = 1L, channelEpgId = "sky_atlantic",
            title = "The Last of Us",
            description = "Joel ed Ellie attraversano gli Stati Uniti.",
            startTimeMs = nowMs + 2_700_000L, endTimeMs = nowMs + 6_300_000L
        )

        var watchedChannelId = ""
        var selectedCategory = "Tutti"

        composeRule.setContent {
            AetherTheme {
                var catState by remember { mutableStateOf("Tutti") }
                com.example.ui.components.AetherEpgTimelineGrid(
                    channels = listOf(ch1, ch2),
                    epgProgramsByChannel = mapOf("sky_atlantic" to listOf(prog1, progNext)),
                    nowNextEpg = mapOf(
                        "sky_atlantic" to com.example.domain.model.ChannelEpgNowNext(now = prog1, next = progNext)
                    ),
                    activeChannelId = "sky1",
                    onSelectChannel = { watchedChannelId = it.streamId },
                    selectedCategory = catState,
                    onCategoryChanged = {
                        catState = it
                        selectedCategory = it
                    },
                    showSkyHeroPreview = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("epg_sky_hero_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("epg_jump_now").assertIsDisplayed()
        composeRule.onNodeWithTag("epg_jump_primetime").assertIsDisplayed()

        composeRule.onNodeWithTag("epg_sky_hero_watch_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("sky1", watchedChannelId)

        composeRule.onNodeWithTag("epg_cat_pill_Sport").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("Sport", selectedCategory)
    }

    @Test
    fun `persisted ui preferences survive round trip in AetherPreferences DataStore`() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = com.example.data.local.preferences.AetherPreferences(context)

        kotlinx.coroutines.runBlocking {
            prefs.setChannelViewModeName(com.example.ui.home.ChannelViewMode.LIST.name)
            prefs.setLiveFilters(category = "Sport", favoritesOnly = true)
            prefs.setVodFilters(
                category = "Azione",
                favoritesOnly = false,
                sortOrderName = com.example.ui.home.MediaSortOrder.RATING_DESC.name,
                yearFilterName = com.example.ui.home.MediaYearFilter.FROM_2024.name,
                ratingFilterName = com.example.ui.home.MediaRatingFilter.SEVEN_PLUS.name
            )
            prefs.setSeriesFilters(
                category = "Drama",
                favoritesOnly = true,
                sortOrderName = com.example.ui.home.MediaSortOrder.RECENTLY_ADDED.name,
                yearFilterName = com.example.ui.home.MediaYearFilter.FROM_2020.name,
                ratingFilterName = com.example.ui.home.MediaRatingFilter.EIGHT_PLUS.name
            )
            prefs.setOnlineMediaFilterName(com.example.domain.model.OnlineMediaFilter.MOVIES.name)
            prefs.setEpgCategory("Cinema")

            val loaded = prefs.uiPreferencesFlow.first()
            assertEquals("LIST", loaded.channelViewModeName)
            assertEquals("Sport", loaded.liveCategory)
            assertEquals(true, loaded.liveFavoritesOnly)
            assertEquals("Azione", loaded.vodCategory)
            assertEquals("RATING_DESC", loaded.vodSortOrderName)
            assertEquals("FROM_2024", loaded.vodYearFilterName)
            assertEquals("SEVEN_PLUS", loaded.vodRatingFilterName)
            assertEquals("Drama", loaded.seriesCategory)
            assertEquals(true, loaded.seriesFavoritesOnly)
            assertEquals("RECENTLY_ADDED", loaded.seriesSortOrderName)
            assertEquals("FROM_2020", loaded.seriesYearFilterName)
            assertEquals("EIGHT_PLUS", loaded.seriesRatingFilterName)
            assertEquals("MOVIES", loaded.onlineMediaFilterName)
            assertEquals("Cinema", loaded.epgCategory)
        }
    }

    @Test
    fun `aether tv text field stays in browse mode on dpad focus and enters edit mode only on OK`() {
        var submitted = false

        composeRule.setContent {
            AetherTheme {
                var text by remember { mutableStateOf("https://example.com/update.json") }
                com.example.ui.components.AetherTvTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = "URL Feed Aggiornamenti",
                    onImeSubmit = { submitted = true },
                    modifier = Modifier.testTag("test_tv_field")
                )
            }
        }

        composeRule.waitForIdle()
        // Focusing via D-Pad must NOT mount the editor or trigger IME
        composeRule.onNodeWithTag("test_tv_field").requestFocus().assertIsFocused()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aether_tv_textfield_done_button").assertDoesNotExist()
        composeRule.onNodeWithText("OK").assertIsDisplayed()

        // Pressing OK / DirectionCenter explicitly enters Edit Mode
        composeRule.onNodeWithTag("test_tv_field").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aether_tv_textfield_done_button").assertIsDisplayed()

        // Confirming via Done button exits Edit Mode cleanly
        composeRule.onNodeWithTag("aether_tv_textfield_done_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aether_tv_textfield_done_button").assertDoesNotExist()
        assertTrue(submitted)
    }

    @Test
    fun `app update installer detects direct apk urls and cleans temporary cache files`() {
        assertTrue(
            com.example.update.AppUpdateInstaller.isDirectApkUrl(
                "https://github.com/owner/repo/releases/latest/download/Aether-TV-Mobile.apk"
            )
        )
        assertTrue(
            com.example.update.AppUpdateInstaller.isDirectApkUrl(
                "https://cdn.example.com/builds/aether-v1.4.APK?token=abc"
            )
        )
        assertEquals(
            false,
            com.example.update.AppUpdateInstaller.isDirectApkUrl(
                "https://github.com/owner/repo/releases/latest"
            )
        )

        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val updatesDir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
        val dummyApk = java.io.File(updatesDir, "aether-update.apk").apply { writeText("dummy") }
        assertTrue(dummyApk.exists())

        com.example.update.AppUpdateInstaller.cleanupCachedApks(context)
        assertEquals(false, dummyApk.exists())
    }

    @Test
    fun `app update dialog shows fire tv unknown sources button when permission is required`() {
        var openSettingsClicks = 0
        var retryClicks = 0
        val release = com.example.update.AppUpdateInfo(
            currentVersionName = "1.3",
            currentVersionCode = 4,
            latestVersionName = "v1.4",
            latestVersionCode = 5,
            releaseNotes = "Aggiornamento diretto Fire TV",
            updateUrl = "https://github.com/owner/repo/releases/latest/download/Aether-TV-Mobile.apk",
            isUpdateAvailable = true
        )

        composeRule.setContent {
            AetherTheme {
                com.example.ui.settings.AppUpdateDialog(
                    info = release,
                    installState = com.example.update.AppUpdateInstallState.PermissionRequired,
                    onDismiss = {},
                    onUpdateNow = { retryClicks++ },
                    onOpenUnknownSources = { openSettingsClicks++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("update_open_unknown_sources_button")
            .assertIsDisplayed()
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNodeWithTag("update_now_button")
            .assertIsDisplayed()
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }

        assertEquals(1, openSettingsClicks)
        assertEquals(1, retryClicks)
    }

    @Test
    fun `auto sync cooldown prevents 2-minute post-update crash loop and streaming m3u batches accurately`() {
        // Startup auto-sync cooldown must be at least 2 hours so Fire TV never re-syncs 1.5-2 min after update
        assertTrue(
            com.example.sync.AutoSyncCoordinator.AUTO_SYNC_COOLDOWN_MS >= 2L * 3600_000L
        )

        val sampleM3u = """
            #EXTM3U url-tvg="https://example.com/epg.xml"
            #EXTINF:-1 tvg-id="rai1" group-title="Generale",Rai 1
            https://example.com/live/rai1.m3u8
            #EXTINF:-1 tvg-id="canale5" group-title="Generale",Canale 5
            https://example.com/live/canale5.m3u8
            #EXTINF:-1 tvg-id="sky1" group-title="Sport",Sky Sport Uno
            https://example.com/live/sky1.m3u8
            #EXTINF:-1 group-title="Film",Interstellar (2014)
            https://example.com/vod/interstellar.mp4
        """.trimIndent()

        val channelBatches = mutableListOf<Int>()
        val vodBatches = mutableListOf<Int>()
        val summary = com.example.data.remote.parser.M3uParser().parseStreaming(
            inputStream = sampleM3u.byteInputStream(),
            profileId = 1L,
            batchSize = 2,
            onChannelsBatch = { channelBatches.add(it.size) },
            onVodBatch = { vodBatches.add(it.size) }
        )

        assertEquals("https://example.com/epg.xml", summary.detectedEpgUrl)
        assertEquals(3, summary.channelsCount)
        assertEquals(1, summary.vodCount)
        assertEquals(listOf(2, 1), channelBatches)
        assertEquals(listOf(1), vodBatches)
    }

    @Test
    fun `translucent broadcast player hud renders large channel logo, on air badge, synopsis, next program, pills and poppins font`() {
        var epgClicks = 0
        var playPauseToggles = 0
        var tracksClicks = 0
        var lastSeekDelta = 0L

        // Verify app dual-font typography (Archivo SemiBold for prominent titles/labels, Schibsted Grotesk Regular for body)
        assertEquals(com.example.ui.theme.ArchivoDisplayFontFamily, com.example.ui.theme.AetherTypography.headlineLarge.fontFamily)
        assertEquals(com.example.ui.theme.SchibstedGroteskBodyFontFamily, com.example.ui.theme.AetherTypography.bodyLarge.fontFamily)
        assertEquals(com.example.ui.theme.ArchivoDisplayFontFamily, com.example.ui.theme.AetherTypography.labelLarge.fontFamily)

        val nowMs = System.currentTimeMillis()
        val liveMedia = com.example.ui.player.ActiveMediaDescriptor(
            profileId = 1L,
            contentType = com.example.domain.model.MediaContentType.LIVE,
            contentId = "sky_uno",
            title = "Sky Uno",
            categoryName = "Sky Intrattenimento",
            streamUrl = "https://example.com/skyuno.m3u8",
            posterUrl = "https://example.com/skyuno.png"
        )
        val liveEpg = com.example.domain.model.ChannelEpgNowNext(
            now = com.example.domain.model.EpgProgram(
                profileId = 1L,
                channelEpgId = "sky_uno",
                title = "X Factor",
                description = "Nuove canzoni, nuove sfide e una posta in gioco sempre più alta per conquistare giudici e pubblico.",
                startTimeMs = nowMs - 1_200_000L,
                endTimeMs = nowMs + 6_000_000L
            ),
            next = com.example.domain.model.EpgProgram(
                profileId = 1L,
                channelEpgId = "sky_uno",
                title = "X Factor Daily",
                startTimeMs = nowMs + 6_000_000L,
                endTimeMs = nowMs + 9_600_000L
            )
        )

        composeRule.setContent {
            AetherTheme {
                val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                var showMore by remember { mutableStateOf(false) }
                Column {
                    com.example.ui.player.PlayerBottomOsd(
                        media = liveMedia,
                        playbackState = com.example.player.PlayerPlaybackState(isPlaying = true),
                        currentEpg = liveEpg,
                        isLive = true,
                        aspectMode = com.example.domain.model.VideoAspectMode.FIT,
                        isEpgOverlayOpen = false,
                        sleepTimerPreset = com.example.ui.player.SleepTimerPreset.OFF,
                        sleepTimerRemainingMs = null,
                        showSleepTimerPopover = false,
                        showMoreMenu = showMore,
                        playPauseFocusRequester = playFocus,
                        onToggleMoreMenu = { showMore = !showMore },
                        onToggleSleepTimerPopover = {},
                        onSelectSleepTimer = {},
                        onTogglePlayPause = { playPauseToggles++ },
                        onToggleMute = {},
                        onRestartProgram = {},
                        onJumpToLive = {},
                        onSeekBy = { lastSeekDelta = it },
                        onSeekTo = {},
                        onOpenTracks = { tracksClicks++ },
                        onOpenSpeed = {},
                        onToggleEpgOverlay = { epgClicks++ },
                        onToggleFullscreen = {},
                        onOpenExternal = {},
                        onUserInteraction = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_channel_logo").assertIsDisplayed()
        composeRule.onNodeWithText("Sky Uno").assertIsDisplayed()
        composeRule.onNodeWithTag("player_live_badge").assertIsDisplayed()
        composeRule.onNodeWithText("IN ONDA").assertIsDisplayed()
        composeRule.onNodeWithText("X Factor").assertIsDisplayed()
        composeRule.onNodeWithTag("player_program_metadata").assertIsDisplayed()
        composeRule.onNodeWithTag("player_program_synopsis").assertIsDisplayed()
        composeRule.onNodeWithText("A SEGUIRE").assertIsDisplayed()
        composeRule.onNodeWithTag("player_next_program_info").assertIsDisplayed()

        composeRule.onNodeWithTag("player_epg_overlay_toggle").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("player_info_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_info_popover").assertIsDisplayed()

        composeRule.onNodeWithTag("player_tracks_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        // Open Altro popover and trigger Pausa + +10s inside it
        composeRule.onNodeWithTag("player_more_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_more_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("player_play_pause_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("player_forward_10_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }

        assertEquals(1, epgClicks)
        assertEquals(1, playPauseToggles)
        assertEquals(1, tracksClicks)
        assertEquals(10_000L, lastSeekDelta)
    }

    @Test
    fun `dpad up and down keep live osd hidden while vod shows osd and left right preserve channel zap and seek`() {
        // Live TV with hidden OSD: UP/DOWN do NOT show OSD (only remote center button opens Live OSD); LEFT/RIGHT zap channels
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.NONE,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_UP,
                isLive = true,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.NONE,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                isLive = true,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.ZAP_PREV_CHANNEL,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                isLive = true,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.ZAP_NEXT_CHANNEL,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                isLive = true,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )

        // Movies & Series with hidden OSD: UP/DOWN show OSD without pausing; LEFT/RIGHT seek
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.SHOW_OSD_WITHOUT_PAUSING,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_UP,
                isLive = false,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.SHOW_OSD_WITHOUT_PAUSING,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                isLive = false,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.SEEK_BACKWARD,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                isLive = false,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.SEEK_FORWARD,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                isLive = false,
                controlsVisible = false,
                hasModalOverlayOpen = false
            )
        )

        // When OSD is already visible, D-Pad keys must pass through to standard Compose focus navigation
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.NONE,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_UP,
                isLive = true,
                controlsVisible = true,
                hasModalOverlayOpen = false
            )
        )
        assertEquals(
            com.example.ui.player.PlayerRemoteKeyAction.NONE,
            com.example.ui.player.resolveHiddenOsdDpadAction(
                keyCode = android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                isLive = false,
                controlsVisible = true,
                hasModalOverlayOpen = false
            )
        )
    }

    @Test
    fun `prime video vod osd renders center transport controls, scrubber, timestamps, and series actions for movies and series`() {
        var playPauseToggles = 0
        var lastSeekDelta = 0L
        var tracksClicks = 0
        var speedClicks = 0
        var nextEpisodeClicks = 0

        val episodeMedia = com.example.ui.player.ActiveMediaDescriptor(
            profileId = 1L,
            contentType = com.example.domain.model.MediaContentType.EPISODE,
            contentId = "ep_4",
            title = "Il Ritorno",
            seriesTitle = "Fallout",
            episodeBadge = "S01 · E04",
            streamUrl = "https://example.com/fallout_s01e04.mp4"
        )

        composeRule.setContent {
            AetherTheme {
                val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                com.example.ui.player.PrimeVideoVodOsd(
                    media = episodeMedia,
                    playbackState = com.example.player.PlayerPlaybackState(
                        isPlaying = true,
                        currentPositionMs = 600_000L,
                        bufferedPositionMs = 900_000L,
                        durationMs = 3_600_000L,
                        playbackSpeed = 1.0f
                    ),
                    aspectMode = com.example.domain.model.VideoAspectMode.FIT,
                    showPipButton = false,
                    sleepTimerPreset = com.example.ui.player.SleepTimerPreset.OFF,
                    sleepTimerRemainingMs = null,
                    showSleepTimerPopover = false,
                    isSeriesEpisode = true,
                    hasNextEpisode = true,
                    nextEpisodeTitle = "E05 · Il Passato",
                    playPauseFocusRequester = playFocus,
                    onBack = {},
                    onEnterPip = {},
                    onTogglePlayPause = { playPauseToggles++ },
                    onSeekBy = { lastSeekDelta = it },
                    onSeekTo = {},
                    onRestartProgram = {},
                    onPlayNextEpisode = { nextEpisodeClicks++ },
                    onOpenTracks = { tracksClicks++ },
                    onOpenSpeed = { speedClicks++ },
                    onToggleMute = {},
                    onToggleSleepTimerPopover = {},
                    onSelectSleepTimer = {},
                    onToggleFullscreen = {},
                    onOpenExternal = {},
                    onUserInteraction = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("prime_video_vod_osd").assertIsDisplayed()
        composeRule.onNodeWithTag("player_bottom_osd").assertIsDisplayed()
        composeRule.onNodeWithTag("player_episode_code_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Il Ritorno").assertIsDisplayed()
        composeRule.onNodeWithTag("player_elapsed_time").assertIsDisplayed()
        composeRule.onNodeWithTag("player_remaining_time").assertIsDisplayed()
        composeRule.onNodeWithTag("player_seekbar").assertIsDisplayed()

        composeRule.onNodeWithTag("player_play_pause_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("player_tracks_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("player_osd_next_episode_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        // Open Info & Controlli popover and trigger -10s, +10s, Velocità
        composeRule.onNodeWithTag("player_info_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_info_popover").assertIsDisplayed()
        composeRule.onNodeWithTag("player_rewind_10_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(-10_000L, lastSeekDelta)
        composeRule.onNodeWithTag("player_forward_10_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("player_speed_button").requestFocus().performKeyInput {
            pressKey(Key.DirectionCenter)
        }

        assertEquals(1, playPauseToggles)
        assertEquals(10_000L, lastSeekDelta)
        assertEquals(1, tracksClicks)
        assertEquals(1, speedClicks)
        assertEquals(1, nextEpisodeClicks)
    }
}
