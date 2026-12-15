package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.EpgProgramEntity
import com.example.data.local.entity.ProfileEntity
import com.example.data.local.entity.SeriesEntity
import com.example.data.local.entity.VodEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.domain.model.MediaContentType
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeTab
import com.example.ui.home.HomeViewModel
import com.example.ui.theme.AetherTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class HomePageCrashRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedRichHomeData(app: AetherApplication): Long = runBlocking {
        val db = app.database
        db.profileDao().clearActiveProfile()
        val profileId = db.profileDao().insertProfile(
            ProfileEntity(
                name = "Rich IPTV",
                type = "XTREAM",
                serverUrl = "https://example.com",
                username = "u",
                password = "p",
                isActive = true,
                lastSyncedAt = System.currentTimeMillis()
            )
        )
        db.profileDao().setActiveProfile(profileId)
        val now = System.currentTimeMillis()
        db.channelDao().insertChannels(
            (1..24).map { i ->
                ChannelEntity(
                    profileId = profileId,
                    streamId = "ch_$i",
                    name = if (i % 3 == 0) "Sky Sport $i" else "Rai $i",
                    logoUrl = "https://example.com/logo_$i.png",
                    streamUrl = "https://example.com/live/$i.m3u8",
                    categoryName = if (i % 3 == 0) "Sport" else "Intrattenimento",
                    epgChannelId = "epg_$i",
                    channelNumber = i,
                    isFavorite = i <= 4
                )
            }
        )
        db.epgDao().insertPrograms(
            (1..24).flatMap { i ->
                listOf(
                    EpgProgramEntity(
                        profileId = profileId,
                        channelEpgId = "epg_$i",
                        title = if (i % 3 == 0) "Serie A Live Match $i" else "Programma Live $i",
                        description = "Descrizione del programma $i",
                        category = if (i % 3 == 0) "Sport" else "Entertainment",
                        startTimeMs = now - 20 * 60_000L,
                        endTimeMs = now + 40 * 60_000L
                    ),
                    // Duplicate XMLTV startTimeMs for the same channel to verify duplicate-key safety
                    EpgProgramEntity(
                        profileId = profileId,
                        channelEpgId = "epg_$i",
                        title = if (i % 3 == 0) "Serie A Live Match $i HD" else "Programma Live $i HD",
                        description = "Replica duplicata EPG $i",
                        category = if (i % 3 == 0) "Sport" else "Entertainment",
                        startTimeMs = now - 20 * 60_000L,
                        endTimeMs = now + 40 * 60_000L
                    ),
                    EpgProgramEntity(
                        profileId = profileId,
                        channelEpgId = "epg_$i",
                        title = "A seguire $i",
                        description = "Prossimo programma",
                        category = "General",
                        startTimeMs = now + 40 * 60_000L,
                        endTimeMs = now + 100 * 60_000L
                    )
                )
            }
        )
        db.vodDao().insertMovies(
            (1..18).map { i ->
                VodEntity(
                    profileId = profileId,
                    streamId = "mov_$i",
                    title = "Film $i",
                    posterUrl = "https://example.com/poster_$i.jpg",
                    backdropUrl = "https://example.com/backdrop_$i.jpg",
                    streamUrl = "https://example.com/vod/$i.mp4",
                    categoryName = "Azione",
                    genre = "Azione",
                    rating = 7.9,
                    releaseYear = "2025",
                    plot = "Trama di prova $i",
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
                    coverUrl = "https://example.com/series_$i.jpg",
                    backdropUrl = "https://example.com/series_bg_$i.jpg",
                    categoryName = "Thriller",
                    genre = "Thriller",
                    rating = 8.4,
                    releaseYear = "2025",
                    plot = "Trama serie $i",
                    isFavorite = i <= 3
                )
            }
        )
        db.watchHistoryDao().upsertHistory(
            WatchHistoryEntity(
                profileId = profileId,
                viewerProfileId = "default",
                contentId = "mov_1",
                contentType = MediaContentType.VOD.name,
                title = "Film 1",
                subtitle = "Azione",
                posterUrl = "https://example.com/poster_1.jpg",
                streamUrl = "https://example.com/vod/1.mp4",
                positionMs = 15 * 60_000L,
                durationMs = 100 * 60_000L,
                updatedAtMs = now
            )
        )
        profileId
    }

    @Test
    fun `home screen with rich epg data survives entering, focusing hero, switching away, and returning to home`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        seedRichHomeData(app)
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
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("home_tv_prog_ch_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Focus lateral sidebar (expands smoothly), then press DPAD_RIGHT to collapse into Home content
        composeRule.onNodeWithTag("rail_tab_HOME").requestFocus()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(260L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_tab_HOME").performKeyInput {
            pressKey(Key.DirectionRight)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(260L)
        composeRule.waitForIdle()

        // Focus first live program card on Home, verify DPAD_LEFT expands lateral sidebar, then DPAD_RIGHT returns to content
        composeRule.onNodeWithTag("home_tv_prog_ch_1").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_tv_prog_ch_1").performKeyInput {
            pressKey(Key.DirectionLeft)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(260L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sidebar_brand_wordmark").assertExists()

        // Press DPAD_RIGHT from sidebar back to content, then DPAD_DOWN into Hero carousel
        composeRule.onNodeWithTag("rail_tab_HOME").performKeyInput {
            pressKey(Key.DirectionRight)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(260L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_tv_prog_ch_1").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_tv_prog_ch_1").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        // Exercise Hero carousel horizontal slide & downward navigation via currently focused node
        if (composeRule.onAllNodesWithTag("home_live_on_air_carousel").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onRoot().performKeyInput {
                pressKey(Key.DirectionRight)
                pressKey(Key.DirectionDown)
            }
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(400L)
            composeRule.waitForIdle()
        }

        // Focus "Vedi tutti" pill (verifies pure-white pill focus stability)
        val seeAllNodes = composeRule.onAllNodesWithText("Vedi tutti")
        if (seeAllNodes.fetchSemanticsNodes().isNotEmpty()) {
            seeAllNodes[0].requestFocus()
            composeRule.waitForIdle()
        }

        // Switch away to other sections and return to Home repeatedly (including rapid back-to-back returns)
        val tour = listOf(
            HomeTab.LIVE,
            HomeTab.HOME,
            HomeTab.VOD,
            HomeTab.HOME,
            HomeTab.SERIES,
            HomeTab.HOME,
            HomeTab.EPG,
            HomeTab.HOME,
            HomeTab.FAVORITES,
            HomeTab.HOME,
            HomeTab.RECENTS,
            HomeTab.HOME
        )
        for (tab in tour) {
            composeRule.onNodeWithTag("rail_tab_${tab.name}").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(220L)
            composeRule.waitForIdle()
        }

        // Scroll Home down and verify Hero focus still works after returning from other sections
        composeRule.onNodeWithTag("home_dashboard_root").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
    }

    @Test
    fun `empty home screen survives dpad down from top capsule bar and returning from another tab`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        runBlocking {
            app.database.profileDao().clearActiveProfile()
            val emptyId = app.database.profileDao().insertProfile(
                ProfileEntity(
                    name = "Empty Profile",
                    type = "XTREAM",
                    serverUrl = "https://example.com",
                    username = "u",
                    password = "p",
                    isActive = true,
                    lastSyncedAt = 0L
                )
            )
            app.database.profileDao().setActiveProfile(emptyId)
        }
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

        // Pressing DPAD_RIGHT from the lateral sidebar on an empty Home must never crash
        composeRule.onNodeWithTag("rail_tab_HOME").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_tab_HOME").performKeyInput {
            pressKey(Key.DirectionRight)
        }
        composeRule.waitForIdle()

        // Switch away to LIVE and return to empty HOME, then press DPAD_RIGHT again
        composeRule.onNodeWithTag("rail_tab_LIVE").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_tab_HOME").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_tab_HOME").requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_tab_HOME").performKeyInput {
            pressKey(Key.DirectionRight)
        }
        composeRule.waitForIdle()
    }
}
