package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.profiles.ProfilesScreen
import com.example.ui.profiles.ProfilesViewModel
import com.example.ui.theme.AetherTheme
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupCrashReproTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `HomeViewModel initializes cleanly without init-order NPE`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
        val vm = HomeViewModel(app)
        assertNotNull(vm.heroTmdbCache.value)
    }

    @Test
    fun `ProfilesScreen composes cleanly after intro`() {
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
    }

    @Test
    fun `HomeScreen composes cleanly after intro`() {
        val app = ApplicationProvider.getApplicationContext<AetherApplication>()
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
    }
}
