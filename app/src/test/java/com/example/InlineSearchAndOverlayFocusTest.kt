package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.Channel
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.ui.home.SeriesTab
import com.example.ui.home.TabScrollAnchor
import com.example.ui.home.VodTab
import com.example.ui.player.PlayerEpgOverlay
import com.example.ui.theme.AetherTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InlineSearchAndOverlayFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `vod inline search filters movies live while typing without pressing enter or opening popups`() {
        val catalog = listOf(
            VodMovie(
                id = 1L,
                profileId = 1L,
                streamId = "m1",
                title = "Interstellar",
                categoryName = "Sci-Fi",
                streamUrl = "https://example.com/1.mp4"
            ),
            VodMovie(
                id = 2L,
                profileId = 1L,
                streamId = "m2",
                title = "Inception",
                categoryName = "Sci-Fi",
                streamUrl = "https://example.com/2.mp4"
            ),
            VodMovie(
                id = 3L,
                profileId = 1L,
                streamId = "m3",
                title = "Il Padrino",
                categoryName = "Dramma",
                streamUrl = "https://example.com/3.mp4"
            )
        )

        composeRule.setContent {
            AetherTheme {
                var query by remember { mutableStateOf("") }
                var searchVisible by remember { mutableStateOf(false) }
                val filtered = remember(query) {
                    val q = query.trim()
                    if (q.isBlank()) catalog else catalog.filter { it.title.contains(q, ignoreCase = true) }
                }

                VodTab(
                    movies = filtered,
                    favoriteMovies = emptyList(),
                    totalCount = filtered.size,
                    selectedCategory = "Tutti",
                    favoritesOnly = false,
                    searchQuery = query,
                    profileName = "Demo",
                    scrollAnchor = TabScrollAnchor(),
                    filterResetToken = 0,
                    onSaveScrollAnchor = { _, _, _ -> },
                    onSelectAll = {},
                    onSelectFavorites = {},
                    onOpenCategories = {},
                    onSwitchProfile = {},
                    onOpenSearch = { searchVisible = true },
                    onClearSearch = { query = "" },
                    onSelectSortOrder = {},
                    onSelectYearFilter = {},
                    onSelectRatingFilter = {},
                    onToggleFavorite = {},
                    onOpenMovie = {},
                    onLoadMore = {},
                    onSyncRequest = {},
                    isSearchVisible = searchVisible,
                    onSearchQueryChange = { query = it },
                    onCloseSearch = { searchVisible = false }
                )
            }
        }

        composeRule.onNodeWithTag("vod_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vod_search_input").assertIsDisplayed()

        // Type without pressing Enter -> results filter immediately in place
        composeRule.onNodeWithTag("vod_search_input").performTextInput("Incep")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vod_card_m2").assertIsDisplayed()
        composeRule.onNodeWithTag("vod_card_m1").assertDoesNotExist()
        composeRule.onNodeWithTag("vod_card_m3").assertDoesNotExist()
        composeRule.onNodeWithTag("tv_search_dialog_input").assertDoesNotExist()
        composeRule.onNodeWithTag("search_history_dropdown").assertDoesNotExist()
    }

    @Test
    fun `series inline search filters tv series live while typing without pressing enter or opening popups`() {
        val catalog = listOf(
            TvSeries(
                id = 1L,
                profileId = 1L,
                seriesId = "s1",
                title = "Breaking Bad",
                categoryName = "Drama"
            ),
            TvSeries(
                id = 2L,
                profileId = 1L,
                seriesId = "s2",
                title = "The Bear",
                categoryName = "Comedy"
            )
        )

        composeRule.setContent {
            AetherTheme {
                var query by remember { mutableStateOf("") }
                var searchVisible by remember { mutableStateOf(false) }
                val filtered = remember(query) {
                    val q = query.trim()
                    if (q.isBlank()) catalog else catalog.filter { it.title.contains(q, ignoreCase = true) }
                }

                SeriesTab(
                    seriesList = filtered,
                    favoriteSeries = emptyList(),
                    totalCount = filtered.size,
                    selectedCategory = "Tutti",
                    favoritesOnly = false,
                    searchQuery = query,
                    profileName = "Demo",
                    scrollAnchor = TabScrollAnchor(),
                    filterResetToken = 0,
                    onSaveScrollAnchor = { _, _, _ -> },
                    onSelectAll = {},
                    onSelectFavorites = {},
                    onOpenCategories = {},
                    onSwitchProfile = {},
                    onOpenSearch = { searchVisible = true },
                    onClearSearch = { query = "" },
                    onSelectSortOrder = {},
                    onSelectYearFilter = {},
                    onSelectRatingFilter = {},
                    onToggleFavorite = {},
                    onOpenSeries = {},
                    onLoadMore = {},
                    onSyncRequest = {},
                    isSearchVisible = searchVisible,
                    onSearchQueryChange = { query = it },
                    onCloseSearch = { searchVisible = false }
                )
            }
        }

        composeRule.onNodeWithTag("series_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("series_search_input").assertIsDisplayed()

        // Type without pressing Enter -> results filter immediately in place
        composeRule.onNodeWithTag("series_search_input").performTextInput("Break")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("series_card_s1").assertIsDisplayed()
        composeRule.onNodeWithTag("series_card_s2").assertDoesNotExist()
        composeRule.onNodeWithTag("tv_search_dialog_input").assertDoesNotExist()
    }

    @Test
    fun `player epg overlay restores dpad focus after async channel load and filters inline as user types`() {
        val asyncChannels = mutableStateOf<List<Channel>>(emptyList())
        val generated = (1..25).map { idx ->
            Channel(
                id = idx.toLong(),
                profileId = 1L,
                streamId = "ch_$idx",
                name = if (idx == 20) "Sky Sport Uno" else "Canale $idx",
                categoryName = "Sport",
                streamUrl = "https://example.com/live/$idx.m3u8"
            )
        }

        composeRule.setContent {
            AetherTheme {
                val focusRequester = remember { FocusRequester() }
                PlayerEpgOverlay(
                    channels = asyncChannels.value,
                    epgProgramsByChannel = emptyMap(),
                    nowNextEpg = emptyMap(),
                    activeChannelId = "ch_20",
                    activeChannelName = "Sky Sport Uno",
                    focusRequester = focusRequester,
                    onSelectChannel = {},
                    onClose = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Simulate async Room channel catalog emission arriving AFTER PlayerEpgOverlay opens
        composeRule.runOnUiThread {
            asyncChannels.value = generated
        }
        composeRule.waitForIdle()

        // Active off-screen channel row #20 MUST be scrolled into view AND hold D-Pad focus!
        composeRule.onNodeWithTag("live_row_ch_20").assertIsDisplayed()
        composeRule.onNodeWithTag("live_row_ch_20").assertIsFocused()

        // Opening search inside overlay renders inline bar (no dialog) and filters live as you type
        composeRule.onNodeWithTag("live_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_overlay_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("player_overlay_search_input").performTextInput("Sky Sport")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live_row_ch_20").assertIsDisplayed()
        composeRule.onNodeWithTag("live_row_ch_1").assertDoesNotExist()
    }

    @Test
    fun `sidebar shows only wordmark when expanded and only compact symbol when collapsed without subtitle`() {
        val expandedState = mutableStateOf(true)

        composeRule.setContent {
            AetherTheme {
                val sidebarRequester = remember { FocusRequester() }
                val contentRequester = remember { FocusRequester() }
                com.example.ui.home.HomeSidebarMenu(
                    expanded = expandedState.value,
                    currentTab = com.example.ui.home.HomeTab.HOME,
                    activeProfileName = "Casa",
                    isSyncing = false,
                    onSelectTab = {},
                    onEnterContent = {},
                    onSwitchProfile = {},
                    onOpenSettings = {},
                    onSync = {},
                    onSidebarFocusChange = {},
                    sidebarFocusRequester = sidebarRequester,
                    contentFocusRequester = contentRequester
                )
            }
        }

        composeRule.waitForIdle()
        // Expanded: ONLY the new wordmark image is shown (no compact symbol, no "MEDIA & LIVE TV" text)
        composeRule.onNodeWithTag("sidebar_brand_wordmark").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_brand_symbol").assertDoesNotExist()
        composeRule.onNodeWithText("MEDIA & LIVE TV", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Aether").assertDoesNotExist()

        // Collapsed: ONLY the existing compact logo symbol is shown
        composeRule.runOnUiThread {
            expandedState.value = false
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sidebar_brand_symbol").assertIsDisplayed()
        composeRule.onNodeWithTag("sidebar_brand_wordmark").assertDoesNotExist()
        composeRule.onNodeWithText("MEDIA & LIVE TV", ignoreCase = true).assertDoesNotExist()
    }
}
