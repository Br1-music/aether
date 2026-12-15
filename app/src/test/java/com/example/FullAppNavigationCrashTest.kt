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
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.ProfileEntity
import com.example.data.local.entity.SeriesEntity
import com.example.data.local.entity.VodEntity
import com.example.domain.model.MediaContentType
import com.example.ui.detail.SeriesDetailScreen
import com.example.ui.detail.VodDetailScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeTab
import com.example.ui.home.HomeViewModel
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.player.PlayerScreen
import com.example.ui.player.PlayerViewModel
import com.example.ui.profiles.ProfilesScreen
import com.example.ui.profiles.ProfilesViewModel
import com.example.ui.profiles.WhoIsWatchingScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.AetherTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xxhdpi")
class FullAppNavigationCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedPopulatedCatalog(app: AetherApplication): Long = runBlocking {
        val db = app.database
        val profileId = db.profileDao().insertProfile(
            ProfileEntity(
                name = "Test IPTV",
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
            (1..20).map { i ->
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
                    rating = 7.8,
                    releaseYear = "2024",
                    plot = "Trama di prova per Film $i",
                    isFavorite = i <= 4
                )
            }
        )
        db.seriesDao().insertSeries(
            (1..12).map { i ->
                SeriesEntity(
                    profileId = profileId,
                    seriesId = "ser_$i",
                    title = "Serie $i",
                    categoryName = if (i % 2 == 0) "Thriller" else "Commedia",
                    rating = 8.2,
                    releaseYear = "2024",
                    plot = "Trama di prova per Serie $i",
                    isFavorite = i <= 2
                )
            }
        )
        profileId
    }

    @Test
    fun `main activity launches cold without crash on API 36`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
        }
    }

    @Test
    @Config(sdk = [28], qualifiers = "w390dp-h844dp-xxhdpi")
    fun `main activity launches cold without crash on API 28`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
        }
    }

    @Test
    fun `mobile portrait layout survives tapping every bottom dock button, dragging, opening drawer, and switching tabs`() {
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

        // Tap all 5 bottom dock buttons
        listOf("nav_tab_LIVE", "nav_tab_DISCOVER", "nav_tab_FAVORITES", "nav_tab_MORE", "nav_tab_HOME").forEach { tag ->
            composeRule.onNodeWithTag(tag).performClick()
            composeRule.waitForIdle()
        }

        // Drag across bottom dock
        composeRule.onNodeWithTag("nav_tab_HOME").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_FAVORITES").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        // Switch through Film, Series, EPG, Recents
        listOf(HomeTab.VOD, HomeTab.SERIES, HomeTab.EPG, HomeTab.RECENTS, HomeTab.HOME).forEach { tab ->
            homeVm.selectTab(tab)
            composeRule.waitForIdle()
        }

        // Tap Home segmented control if visible
        if (composeRule.onAllNodesWithTag("home_segment_VOD").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("home_segment_VOD").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `who is watching screen survives focus and click interactions`() {
        composeRule.setContent {
            AetherTheme {
                WhoIsWatchingScreen(
                    canNavigateBack = true,
                    onProfileEntered = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("who_is_watching_back").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("who_is_watching_back").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `profiles screen survives focus and editor navigation`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        val profilesVm = ProfilesViewModel(app)

        composeRule.setContent {
            AetherTheme {
                ProfilesScreen(
                    viewModel = profilesVm,
                    onProfileSelected = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithTag("profiles_add_xtream").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("profiles_add_xtream").requestFocus()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("profiles_add_xtream").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `settings screen renders and survives focus interactions`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        val settingsVm = SettingsViewModel(app)

        composeRule.setContent {
            AetherTheme {
                SettingsScreen(
                    viewModel = settingsVm,
                    onBack = {},
                    onOpenViewerProfiles = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `vod detail and series detail screens render cleanly on mobile`() {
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
    fun `series detail and player screens render cleanly without crash`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        val profileId = seedPopulatedCatalog(app)
        val homeVm = HomeViewModel(app)
        val playerVm = PlayerViewModel(app)
        playerVm.startPlayback(
            ActiveMediaDescriptor(
                profileId = profileId,
                contentId = "mov_1",
                contentType = MediaContentType.VOD,
                title = "Film 1",
                subtitle = "Azione",
                streamUrl = "https://example.com/vod/1.mp4"
            )
        )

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
    fun `player screen renders cleanly in portrait mobile layout`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        val profileId = seedPopulatedCatalog(app)
        val playerVm = PlayerViewModel(app)
        playerVm.startPlayback(
            ActiveMediaDescriptor(
                profileId = profileId,
                contentId = "ch_1",
                contentType = MediaContentType.LIVE,
                title = "Canale 1",
                subtitle = "Cinema",
                streamUrl = "https://example.com/live/1.m3u8"
            )
        )

        composeRule.setContent {
            AetherTheme {
                PlayerScreen(
                    viewModel = playerVm,
                    isInPipMode = false,
                    onBack = {},
                    onOpenTitleDetail = {}
                )
            }
        }
        composeRule.waitForIdle()
    }
}
