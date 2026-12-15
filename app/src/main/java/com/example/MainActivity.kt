package com.example

import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.domain.model.PlayerSettings
import com.example.player.PipHelper
import com.example.ui.components.TvDeviceUtils
import com.example.ui.navigation.AetherNavHost
import com.example.ui.theme.AetherTheme
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {

    private var isInPipMode by mutableStateOf(false)
    private var isPlayerScreenActive by mutableStateOf(false)
    private var lastOpenSyncTriggerMs: Long = 0L

    // Global double-tap Back tracking (single tap navigates back 1 step; fast double-tap exits app from any non-player screen)
    private var lastBackTapElapsedMs: Long = 0L
    private var lastKeyDownBackElapsedMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as? AetherApplication
            val initialLang = remember { app?.preferences?.getCachedAppLanguageTag() ?: "system" }
            val settingsFlow = remember(app) { app?.preferences?.settingsFlow ?: flowOf(PlayerSettings(appLanguageTag = initialLang)) }
            val settings by settingsFlow.collectAsState(initial = PlayerSettings(appLanguageTag = initialLang))

            AetherTheme(languageTag = settings.appLanguageTag) {
                AetherNavHost(
                    isInPipMode = isInPipMode,
                    onPlayerActiveChanged = { active -> isPlayerScreenActive = active },
                    onGlobalBackTap = { handleGlobalBackTap(fromKeyEvent = false) }
                )
            }
        }
        window.decorView.post {
            triggerStartupSyncIfNeeded()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return super.dispatchKeyEvent(event)
    }

    private fun handleGlobalBackTap(fromKeyEvent: Boolean): Boolean {
        // Never force-finish the Activity globally on Back: dismissing the on-screen keyboard
        // and returning from search results/sub-screens naturally triggers rapid Back taps.
        // Root-screen double-Back exit with snackbar confirmation is handled in HomeScreen.
        return false
    }

    override fun onStart() {
        super.onStart()
        // Only check background re-sync if returning after >3 hours (matches AutoSyncCoordinator cooldown)
        val now = System.currentTimeMillis()
        if (lastOpenSyncTriggerMs > 0L && now - lastOpenSyncTriggerMs >= 3L * 3600_000L) {
            triggerStartupSyncIfNeeded()
        }
    }

    private fun triggerStartupSyncIfNeeded() {
        lastOpenSyncTriggerMs = System.currentTimeMillis()
        (application as? AetherApplication)?.triggerAppOpenSync()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlayerScreenActive && !TvDeviceUtils.isTvDevice(this) && PipHelper.isPipSupported(this)) {
            PipHelper.enterPipMode(this)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }
}
