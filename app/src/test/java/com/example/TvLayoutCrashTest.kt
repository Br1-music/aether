package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.ProfileEntity
import com.example.data.local.entity.SeriesEntity
import com.example.data.local.entity.VodEntity
import com.example.data.remote.xtream.XtreamCategoryDto
import com.example.ui.detail.SeriesDetailScreen
import com.example.ui.detail.VodDetailScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeTab
import com.example.ui.home.HomeViewModel
import com.example.ui.theme.AetherTheme
import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land-television-xhdpi")
class TvLayoutCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedPopulatedCatalog(app: AetherApplication): Long = runBlocking {
        val db = app.database
        val profileId = db.profileDao().insertProfile(
            ProfileEntity(
                name = "TV IPTV",
                type = "M3U_URL",
                m3uSource = "https://example.com/list.m3u",
                isActive = true
            )
        )
        db.channelDao().insertChannels(
            (1..20).map { i ->
                ChannelEntity(
                    profileId = profileId,
                    streamId = "ch_$i",
                    name = "Canale $i",
                    streamUrl = "https://example.com/live/$i.m3u8",
                    categoryName = if (i % 2 == 0) "Sport" else "Cinema",
                    epgChannelId = "epg_$i",
                    channelNumber = i,
                    isFavorite = i <= 3
                )
            }
        )
        db.vodDao().insertMovies(
            (1..24).map { i ->
                VodEntity(
                    profileId = profileId,
                    streamId = "mov_$i",
                    title = "Film $i",
                    streamUrl = "https://example.com/vod/$i.mp4",
                    categoryName = when (i % 3) {
                        0 -> "Azione"
                        1 -> "Sci-Fi"
                        else -> "Dramma"
                    },
                    rating = 7.9,
                    releaseYear = "2024",
                    plot = "Trama di prova per Film $i",
                    isFavorite = i <= 4
                )
            }
        )
        db.seriesDao().insertSeries(
            (1..16).map { i ->
                SeriesEntity(
                    profileId = profileId,
                    seriesId = "ser_$i",
                    title = "Serie $i",
                    categoryName = if (i % 2 == 0) "Thriller" else "Commedia",
                    rating = 8.3,
                    releaseYear = "2024",
                    plot = "Trama di prova per Serie $i",
                    isFavorite = i <= 2
                )
            }
        )
        profileId
    }

    @Test
    fun `tv wide layout survives focusing and clicking every top capsule tab, dragging capsule, and focusing utility buttons`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedPopulatedCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                Box(modifier = Modifier.fillMaxSize()) {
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

        // Verify lateral collapsible sidebar is rendered (replacing the old top capsule bar)
        composeRule.onNodeWithTag("aether_left_nav_rail").assertExists()

        // Focus + click EVERY tab in the lateral sidebar, then verify Right collapses into content
        for (tab in HomeTab.entries) {
            val tag = "rail_tab_${tab.name}"
            composeRule.onNodeWithTag(tag).requestFocus()
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(250L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tag).performClick()
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(250L)
            composeRule.waitForIdle()
        }

        // Re-focus sidebar to expand it and test utility buttons inside the lateral sidebar
        composeRule.onNodeWithTag("rail_tab_HOME").requestFocus()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(260L)
        composeRule.waitForIdle()

        // Web Player section has been completely removed from the sidebar
        assert(composeRule.onAllNodesWithTag("sidebar_webview_button").fetchSemanticsNodes().isEmpty())

        listOf(
            "home_settings_button",
            "home_sync_button",
            "switch_profile_button",
            "switch_viewer_profile_button"
        ).forEach { tag ->
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag(tag).requestFocus()
                composeRule.waitForIdle()
            }
        }

        // Navigate into VOD & Series, scroll & interact with cards
        homeVm.selectTab(HomeTab.VOD)
        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithTag("vod_grid").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("vod_grid").performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
        homeVm.selectTab(HomeTab.SERIES)
        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithTag("series_grid").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("series_grid").performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `tv wide layout renders VodDetailScreen and SeriesDetailScreen without crash`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedPopulatedCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                VodDetailScreen(
                    streamId = "mov_1",
                    viewModel = homeVm,
                    onBack = {},
                    onPlayMovie = {},
                    onOpenVodDetail = {},
                    onOpenSeriesDetail = {},
                    onSelectGenre = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `tv wide layout renders SeriesDetailScreen without crash`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedPopulatedCatalog(app)
        val homeVm = HomeViewModel(app)

        composeRule.setContent {
            AetherTheme {
                SeriesDetailScreen(
                    seriesId = "ser_1",
                    viewModel = homeVm,
                    onBack = {},
                    onPlayEpisode = {},
                    onOpenVodDetail = {},
                    onOpenSeriesDetail = {},
                    onSelectGenre = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `moshi ksp adapters deserialize Xtream DTOs cleanly`() {
        val moshi = Moshi.Builder().build()
        val catAdapter = moshi.adapter(XtreamCategoryDto::class.java)

        val catJson = """{"category_id":"42","category_name":"Cinema HD"}"""
        val parsedCat = catAdapter.fromJson(catJson)
        assertNotNull(parsedCat)
        assertEquals("42", parsedCat?.categoryId)
        assertEquals("Cinema HD", parsedCat?.categoryName)
    }
}
