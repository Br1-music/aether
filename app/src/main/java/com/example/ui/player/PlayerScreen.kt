package com.example.ui.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.KeyEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.domain.model.ExternalPlayerOption
import com.example.domain.model.MediaContentType
import com.example.domain.model.VideoAspectMode
import com.example.player.ExternalPlayerLauncher
import com.example.player.PipHelper
import com.example.player.PipHelper.findActivity
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.GlassCard
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.theme.AetherError
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherLiveRed
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.aetherBackdropBlur
import com.example.ui.theme.aetherLiquidGlassPill
import kotlinx.coroutines.delay

private const val OSD_AUTO_HIDE_MS = 3800L
private const val PAUSE_SCREENSAVER_DELAY_MS = 2200L
private const val AMBIENT_GALLERY_DELAY_MS = 25_000L
private const val AMBIENT_SLIDE_INTERVAL_MS = 8_000L

private const val AMBIENT_WAKE_GRACE_MS = 12_000L

internal enum class AmbientWakeAction {
    IGNORE,
    RESUME_IMMEDIATELY,
    WAKE_TO_PLAYER
}

/**
 * Pure key resolver while the automatic TMDB wallpaper screensaver is active:
 * - Volume/Mute/Power keys pass through untouched to the TV/system.
 * - Direct Play / Play-Pause / Space immediately resumes playback.
 * - Every other remote key returns cleanly to the player OSD so the user can resume.
 */
internal fun resolveAmbientGalleryKeyAction(keyCode: Int): AmbientWakeAction {
    return when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_POWER -> AmbientWakeAction.IGNORE
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_SPACE -> AmbientWakeAction.RESUME_IMMEDIATELY
        else -> AmbientWakeAction.WAKE_TO_PLAYER
    }
}

internal enum class PlayerRemoteKeyAction {
    NONE,
    SHOW_OSD_WITHOUT_PAUSING,
    ZAP_PREV_CHANNEL,
    ZAP_NEXT_CHANNEL,
    SEEK_BACKWARD,
    SEEK_FORWARD
}

internal fun shouldShowControlsOnMediaOpen(contentType: MediaContentType?): Boolean {
    return contentType != null && contentType != MediaContentType.LIVE
}

internal fun resolveHiddenOsdDpadAction(
    keyCode: Int,
    isLive: Boolean,
    controlsVisible: Boolean,
    hasModalOverlayOpen: Boolean
): PlayerRemoteKeyAction {
    if (controlsVisible || hasModalOverlayOpen) return PlayerRemoteKeyAction.NONE
    return when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN -> if (isLive) PlayerRemoteKeyAction.NONE else PlayerRemoteKeyAction.SHOW_OSD_WITHOUT_PAUSING
        KeyEvent.KEYCODE_DPAD_LEFT -> if (isLive) PlayerRemoteKeyAction.ZAP_PREV_CHANNEL else PlayerRemoteKeyAction.SEEK_BACKWARD
        KeyEvent.KEYCODE_DPAD_RIGHT -> if (isLive) PlayerRemoteKeyAction.ZAP_NEXT_CHANNEL else PlayerRemoteKeyAction.SEEK_FORWARD
        else -> PlayerRemoteKeyAction.NONE
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onOpenTitleDetail: (ActiveMediaDescriptor) -> Unit = { onBack() }
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isTv = rememberIsTv()
    val overscanPadding = rememberTvOverscanPadding()

    val activePlayer by viewModel.playerManager.activePlayer.collectAsStateWithLifecycle()
    val activeEngine by viewModel.playerManager.activeEngine.collectAsStateWithLifecycle()
    val vlcVideoSize by viewModel.playerManager.vlcVideoSize.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val currentMedia by viewModel.currentMedia.collectAsStateWithLifecycle()
    val pauseScreensaverInfo by viewModel.pauseScreensaverInfo.collectAsStateWithLifecycle()
    val ambientWallpapers by viewModel.ambientWallpapers.collectAsStateWithLifecycle()
    val aspectMode by viewModel.aspectMode.collectAsStateWithLifecycle()
    val allProfileChannels by viewModel.allProfileChannels.collectAsStateWithLifecycle()
    val epgProgramsByChannel by viewModel.epgProgramsByChannel.collectAsStateWithLifecycle()
    val zapEpg by viewModel.zapEpg.collectAsStateWithLifecycle()
    val currentChannelEpg by viewModel.currentChannelEpg.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val sleepTimerPreset by viewModel.sleepTimerPreset.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
    val sleepTimerNotification by viewModel.sleepTimerNotification.collectAsStateWithLifecycle()
    val nextEpisode by viewModel.nextEpisode.collectAsStateWithLifecycle()
    val nextEpisodeDismissed by viewModel.nextEpisodeDismissed.collectAsStateWithLifecycle()
    val playerToast by viewModel.playerToast.collectAsStateWithLifecycle()
    val liveTimeshiftState by viewModel.liveTimeshiftState.collectAsStateWithLifecycle()

    var controlsVisible by remember {
        mutableStateOf(shouldShowControlsOnMediaOpen(currentMedia?.contentType))
    }
    var swallowNextCenterKeyUp by remember { mutableStateOf(false) }
    var swallowNextBackKeyUp by remember { mutableStateOf(false) }
    var lastInteractionToken by remember { mutableLongStateOf(0L) }
    var showTrackSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showEpgOverlay by remember { mutableStateOf(false) }
    var showSleepTimerPopover by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showLiveInfoPanel by remember { mutableStateOf(false) }
    var showPauseScreensaver by remember { mutableStateOf(false) }
    var showAmbientGallery by remember { mutableStateOf(false) }
    var ambientWakeGraceActive by remember { mutableStateOf(false) }
    var ambientSlideIndex by remember { mutableIntStateOf(0) }
    var remoteSeekPreview by remember { mutableStateOf<RemoteSeekPreview?>(null) }
    var channelZapHudToken by remember { mutableLongStateOf(0L) }
    var showChannelZapHud by remember { mutableStateOf(false) }
    var lastZapDirection by remember { mutableIntStateOf(1) }
    var nextEpisodeCountdown by remember { mutableStateOf<Int?>(null) }
    var isExiting by remember { mutableStateOf(false) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var showLockedHint by remember { mutableStateOf(false) }
    var lockedHintToken by remember { mutableLongStateOf(0L) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val toggleMobileOrientation: () -> Unit = {
        activity?.let { act ->
            act.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val moreButtonFocusRequester = remember { FocusRequester() }
    val epgOverlayFocusRequester = remember { FocusRequester() }
    val nextEpisodeFocusRequester = remember { FocusRequester() }
    val screensaverResumeFocusRequester = remember { FocusRequester() }

    val isLive = currentMedia?.contentType == MediaContentType.LIVE
    val isMovieOrEpisode = currentMedia?.contentType == MediaContentType.VOD ||
        currentMedia?.contentType == MediaContentType.EPISODE

    // Live TV opens directly full-screen without showing the player HUD (revealed only on center remote click);
    // Movies and TV Series continue to display their compact Cinema Dock on start.
    LaunchedEffect(currentMedia?.contentId, currentMedia?.contentType) {
        val type = currentMedia?.contentType ?: return@LaunchedEffect
        controlsVisible = shouldShowControlsOnMediaOpen(type)
        if (type != MediaContentType.LIVE) {
            lastInteractionToken = System.currentTimeMillis()
        }
    }

    val markUserInteraction: () -> Unit = {
        controlsVisible = true
        lastInteractionToken = System.currentTimeMillis()
    }

    val tearDownAndExit: (() -> Unit) -> Unit = { navigateAction ->
        if (!isExiting) {
            isExiting = true
            showAmbientGallery = false
            showPauseScreensaver = false
            ambientWakeGraceActive = false
            showEpgOverlay = false
            showSleepTimerPopover = false
            showMoreMenu = false
            showLiveInfoPanel = false
            showTrackSheet = false
            showSpeedSheet = false
            // Detach SurfaceView / PlayerView BEFORE popping backstack so hardware codecs
            // and paused VOD HTTP streams release instantly without blocking the Main Thread.
            runCatching { playerViewRef?.player = null }
            runCatching { viewModel.playerManager.attachVlcSurface(null) }
            viewModel.prepareForExit(keepPlayingInBackground = settings.backgroundPlaybackEnabled)
            navigateAction()
        }
    }

    val exitPlayer: () -> Unit = {
        tearDownAndExit(onBack)
    }

    val returnToTitleDetail: () -> Unit = {
        val activeMedia = currentMedia
        if (activeMedia != null &&
            (activeMedia.contentType == MediaContentType.VOD || activeMedia.contentType == MediaContentType.EPISODE)
        ) {
            tearDownAndExit { onOpenTitleDetail(activeMedia) }
        } else {
            tearDownAndExit(onBack)
        }
    }

    val resumeFromScreensaver: () -> Unit = {
        showAmbientGallery = false
        showPauseScreensaver = false
        ambientWakeGraceActive = false
        viewModel.playerManager.play()
        markUserInteraction()
    }

    val wakeFromAmbientGalleryToPlayer: () -> Unit = {
        showAmbientGallery = false
        showPauseScreensaver = false
        ambientWakeGraceActive = true
        controlsVisible = true
        lastInteractionToken = System.currentTimeMillis()
    }

    val triggerRemoteVodSeek: (Int) -> Unit = { direction ->
        showAmbientGallery = false
        showPauseScreensaver = false
        ambientWakeGraceActive = false
        remoteSeekPreview = RemoteSeekAccumulator.step(
            current = remoteSeekPreview,
            currentPlaybackPositionMs = playbackState.currentPositionMs,
            durationMs = playbackState.durationMs,
            direction = direction
        )
    }

    // Commit accumulated +/-10s remote seek in one smooth ExoPlayer jump after a short pause
    LaunchedEffect(remoteSeekPreview) {
        val active = remoteSeekPreview ?: return@LaunchedEffect
        delay(550L)
        viewModel.seekTo(active.targetPositionMs)
        delay(350L)
        remoteSeekPreview = null
    }

    val triggerLiveZap: (Int) -> Unit = { delta ->
        lastZapDirection = if (delta >= 0) 1 else -1
        viewModel.zapRelative(delta)
        channelZapHudToken = System.currentTimeMillis()
    }

    // Auto-hide compact channel zap pill immediately without channel-switch animation
    LaunchedEffect(channelZapHudToken) {
        if (channelZapHudToken > 0L) {
            showChannelZapHud = true
            delay(2600L)
            showChannelZapHud = false
        }
    }

    // Stage 1: Cinematic TMDB Pause Screensaver trigger for Movies & TV Series Episodes (after 2.2s paused)
    val canShowScreensaver = isMovieOrEpisode &&
        !isExiting &&
        !isInPipMode &&
        !playbackState.isPlaying &&
        !playbackState.isBuffering &&
        !playbackState.isEnded &&
        playbackState.errorMessage == null &&
        !showEpgOverlay &&
        !showTrackSheet &&
        !showSpeedSheet &&
        !showSleepTimerPopover &&
        remoteSeekPreview == null &&
        pauseScreensaverInfo != null

    LaunchedEffect(canShowScreensaver, lastInteractionToken, ambientWakeGraceActive) {
        if (canShowScreensaver) {
            val waitMs = if (ambientWakeGraceActive) AMBIENT_WAKE_GRACE_MS else PAUSE_SCREENSAVER_DELAY_MS
            delay(waitMs)
            if (!isExiting) {
                ambientWakeGraceActive = false
                showPauseScreensaver = true
            }
        } else {
            showPauseScreensaver = false
            showAmbientGallery = false
            if (playbackState.isPlaying) {
                ambientWakeGraceActive = false
            }
        }
    }

    // Stage 2: Extended long-pause TMDB Wallpaper Gallery (auto-activates after ~25s paused)
    LaunchedEffect(showPauseScreensaver, ambientWallpapers.isNotEmpty(), showAmbientGallery) {
        if (showPauseScreensaver && ambientWallpapers.isNotEmpty() && !showAmbientGallery) {
            delay(AMBIENT_GALLERY_DELAY_MS)
            if (showPauseScreensaver && !isExiting && ambientWallpapers.isNotEmpty()) {
                ambientSlideIndex = 0
                showAmbientGallery = true
            }
        } else if (!showPauseScreensaver) {
            showAmbientGallery = false
        }
    }

    // Auto-cycle TMDB wallpapers every 8 seconds while Stage 2 Ambient Gallery is visible.
    // Keyed strictly on showAmbientGallery (not list size) so background slide arrivals never stall/reset the timer.
    val latestAmbientSlides by rememberUpdatedState(ambientWallpapers)
    LaunchedEffect(showAmbientGallery) {
        if (showAmbientGallery) {
            while (true) {
                delay(AMBIENT_SLIDE_INTERVAL_MS)
                val count = latestAmbientSlides.size
                if (count > 1) {
                    ambientSlideIndex = AmbientWallpaperHelper.nextSlideIndex(
                        currentIndex = ambientSlideIndex,
                        totalCount = count,
                        delta = 1
                    )
                }
            }
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachExternalSubtitle(uri)
        }
    }

    // Keep display awake, hide system bars immersively on smartphones, and restore orientation on exit
    DisposableEffect(activity, isTv, isInPipMode) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (!isTv && !isInPipMode && insetsController != null) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (!isTv && insetsController != null) {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(activity) {
        onDispose {
            if (!isTv) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Auto-hide the "Sblocca schermo" floating pill after 2.6 seconds of inactivity
    LaunchedEffect(isTouchLocked, lockedHintToken) {
        if (isTouchLocked && showLockedHint) {
            delay(2600L)
            showLockedHint = false
        } else if (!isTouchLocked) {
            showLockedHint = false
        }
    }

    // Smoothly auto-fade Bottom OSD after inactivity while playing
    LaunchedEffect(
        controlsVisible,
        lastInteractionToken,
        playbackState.isPlaying,
        isInPipMode,
        showEpgOverlay,
        showSleepTimerPopover,
        showMoreMenu,
        showLiveInfoPanel,
        showTrackSheet,
        showSpeedSheet,
        showPauseScreensaver
    ) {
        if (
            controlsVisible &&
            playbackState.isPlaying &&
            !isInPipMode &&
            !showEpgOverlay &&
            !showSleepTimerPopover &&
            !showMoreMenu &&
            !showLiveInfoPanel &&
            !showTrackSheet &&
            !showSpeedSheet &&
            !showPauseScreensaver
        ) {
            delay(OSD_AUTO_HIDE_MS)
            controlsVisible = false
        }
    }

    // Auto-dismiss sleep timer expiration toast after 6 seconds
    LaunchedEffect(sleepTimerNotification) {
        if (sleepTimerNotification != null) {
            controlsVisible = true
            delay(6000L)
            viewModel.dismissSleepTimerNotification()
        }
    }

    val isSeriesEpisode = currentMedia?.contentType == MediaContentType.EPISODE
    val showNextEpisodeFloating = !isInPipMode &&
        !showEpgOverlay &&
        !showPauseScreensaver &&
        !controlsVisible &&
        remoteSeekPreview == null &&
        SeriesOverlayLogic.shouldShowNextEpisodeFloating(
            contentType = currentMedia?.contentType,
            hasNextEpisode = nextEpisode != null,
            positionMs = playbackState.currentPositionMs,
            durationMs = playbackState.durationMs,
            isEnded = playbackState.isEnded,
            dismissed = nextEpisodeDismissed
        )

    // Auto-dismiss transient player toast
    LaunchedEffect(playerToast) {
        if (playerToast != null) {
            delay(2200L)
            viewModel.clearPlayerToast()
        }
    }

    // 8-second auto-play countdown when an episode ends and a next episode is queued
    LaunchedEffect(playbackState.isEnded, nextEpisode?.episodeId, nextEpisodeDismissed, isInPipMode) {
        if (playbackState.isEnded && nextEpisode != null && !nextEpisodeDismissed && !isInPipMode) {
            for (sec in 8 downTo 1) {
                nextEpisodeCountdown = sec
                delay(1000L)
            }
            nextEpisodeCountdown = null
            viewModel.playNextEpisode()
        } else {
            nextEpisodeCountdown = null
        }
    }

    // Manage D-Pad focus transitions cleanly between canvas, screensaver, OSD, and EPG Overlay.
    // While showEpgOverlay is open, PlayerEpgOverlay & LiveTvTab own focus deterministically after
    // scrolling the active channel row into view (preventing focus races with async channel loads).
    LaunchedEffect(
        controlsVisible,
        showEpgOverlay,
        showPauseScreensaver,
        showAmbientGallery,
        showNextEpisodeFloating
    ) {
        when {
            showEpgOverlay -> Unit
            showPauseScreensaver && !showAmbientGallery -> runCatching { screensaverResumeFocusRequester.requestFocus() }
            showAmbientGallery -> runCatching { rootFocusRequester.requestFocus() }
            controlsVisible -> runCatching { playPauseFocusRequester.requestFocus() }
            showNextEpisodeFloating -> runCatching { nextEpisodeFocusRequester.requestFocus() }
            else -> runCatching { rootFocusRequester.requestFocus() }
        }
    }

    BackHandler {
        when {
            isTouchLocked -> {
                showLockedHint = true
                lockedHintToken = System.currentTimeMillis()
            }
            showAmbientGallery -> wakeFromAmbientGalleryToPlayer()
            showSleepTimerPopover -> {
                runCatching { moreButtonFocusRequester.requestFocus() }
                    .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                showSleepTimerPopover = false
                markUserInteraction()
            }
            showMoreMenu -> {
                runCatching { moreButtonFocusRequester.requestFocus() }
                    .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                showMoreMenu = false
                markUserInteraction()
            }
            showLiveInfoPanel -> {
                runCatching { playPauseFocusRequester.requestFocus() }
                showLiveInfoPanel = false
                markUserInteraction()
            }
            showEpgOverlay -> showEpgOverlay = false
            showNextEpisodeFloating -> viewModel.dismissNextEpisode()
            // While playing on TV with OSD open, Back hides OSD first.
            // Whenever PAUSED (whether OSD or Pause Screensaver is visible), Back exits cleanly & immediately!
            playbackState.isPlaying && controlsVisible && isTv -> controlsVisible = false
            else -> exitPlayer()
        }
    }

    DisposableEffect(settings.backgroundPlaybackEnabled) {
        onDispose {
            runCatching { playerViewRef?.player = null }
            runCatching { viewModel.playerManager.attachVlcSurface(null) }
            if (!settings.backgroundPlaybackEnabled && !isExiting) {
                viewModel.prepareForExit(keepPlayingInBackground = false)
            }
        }
    }

    val playerModifier = when (aspectMode) {
        VideoAspectMode.RATIO_16_9 -> Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
        VideoAspectMode.RATIO_4_3 -> Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
        else -> Modifier.fillMaxSize()
    }

    val resizeMode = when (aspectMode) {
        VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        VideoAspectMode.RATIO_16_9, VideoAspectMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusProperties { canFocus = !showEpgOverlay }
            .focusable(enabled = !showEpgOverlay)
            // Reappear OSD on mouse/cursor movement (tablets, Chromebooks, TV air-mouse) for VOD/Series only
            .pointerInput(isLive) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Move || event.type == PointerEventType.Enter) {
                            if (!isLive && !showEpgOverlay && !showPauseScreensaver) {
                                markUserInteraction()
                            }
                        }
                    }
                }
            }
            .onPreviewKeyEvent { keyEvent ->
                val nativeAction = keyEvent.nativeKeyEvent.action
                val keyCode = keyEvent.nativeKeyEvent.keyCode
                if (nativeAction == KeyEvent.ACTION_UP) {
                    if (
                        swallowNextCenterKeyUp &&
                        (keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                            keyCode == KeyEvent.KEYCODE_ENTER ||
                            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                    ) {
                        swallowNextCenterKeyUp = false
                        return@onPreviewKeyEvent true
                    }
                    if (
                        swallowNextBackKeyUp &&
                        (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE)
                    ) {
                        swallowNextBackKeyUp = false
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                if (nativeAction == KeyEvent.ACTION_DOWN) {
                    // Pure automatic TMDB wallpaper gallery: ANY key returns cleanly to the player
                    if (showAmbientGallery) {
                        return@onPreviewKeyEvent when (resolveAmbientGalleryKeyAction(keyCode)) {
                            AmbientWakeAction.IGNORE -> false
                            AmbientWakeAction.RESUME_IMMEDIATELY -> {
                                resumeFromScreensaver()
                                true
                            }
                            AmbientWakeAction.WAKE_TO_PLAYER -> {
                                if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                    keyCode == KeyEvent.KEYCODE_ENTER ||
                                    keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                                ) {
                                    swallowNextCenterKeyUp = true
                                }
                                wakeFromAmbientGalleryToPlayer()
                                true
                            }
                        }
                    }

                    if (controlsVisible) {
                        lastInteractionToken = System.currentTimeMillis()
                    }
                    when (keyCode) {
                        KeyEvent.KEYCODE_CHANNEL_UP,
                        KeyEvent.KEYCODE_PAGE_UP -> {
                            if (isLive && !showEpgOverlay) {
                                triggerLiveZap(-1)
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_CHANNEL_DOWN,
                        KeyEvent.KEYCODE_PAGE_DOWN -> {
                            if (isLive && !showEpgOverlay) {
                                triggerLiveZap(1)
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_BACK,
                        KeyEvent.KEYCODE_ESCAPE -> {
                            when {
                                showSleepTimerPopover -> {
                                    swallowNextBackKeyUp = true
                                    runCatching { moreButtonFocusRequester.requestFocus() }
                                        .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                                    showSleepTimerPopover = false
                                    markUserInteraction()
                                    true
                                }
                                showMoreMenu -> {
                                    swallowNextBackKeyUp = true
                                    runCatching { moreButtonFocusRequester.requestFocus() }
                                        .onFailure { runCatching { playPauseFocusRequester.requestFocus() } }
                                    showMoreMenu = false
                                    markUserInteraction()
                                    true
                                }
                                showLiveInfoPanel -> {
                                    swallowNextBackKeyUp = true
                                    runCatching { playPauseFocusRequester.requestFocus() }
                                    showLiveInfoPanel = false
                                    markUserInteraction()
                                    true
                                }
                                showNextEpisodeFloating -> {
                                    swallowNextBackKeyUp = true
                                    viewModel.dismissNextEpisode()
                                    true
                                }
                                else -> false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_DPAD_DOWN,
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            val hasModalOverlay = showEpgOverlay ||
                                showSleepTimerPopover ||
                                showMoreMenu ||
                                showLiveInfoPanel ||
                                showTrackSheet ||
                                showSpeedSheet ||
                                showPauseScreensaver ||
                                showNextEpisodeFloating
                            when (
                                resolveHiddenOsdDpadAction(
                                    keyCode = keyCode,
                                    isLive = isLive,
                                    controlsVisible = controlsVisible,
                                    hasModalOverlayOpen = hasModalOverlay
                                )
                            ) {
                                PlayerRemoteKeyAction.SHOW_OSD_WITHOUT_PAUSING -> {
                                    markUserInteraction()
                                    true
                                }
                                PlayerRemoteKeyAction.ZAP_PREV_CHANNEL -> {
                                    triggerLiveZap(-1)
                                    true
                                }
                                PlayerRemoteKeyAction.ZAP_NEXT_CHANNEL -> {
                                    triggerLiveZap(1)
                                    true
                                }
                                PlayerRemoteKeyAction.SEEK_BACKWARD -> {
                                    triggerRemoteVodSeek(-1)
                                    true
                                }
                                PlayerRemoteKeyAction.SEEK_FORWARD -> {
                                    triggerRemoteVodSeek(1)
                                    true
                                }
                                PlayerRemoteKeyAction.NONE -> {
                                    // Allow physical keyboard Up/Down arrow quick zapping on non-TV devices
                                    // while preserving Android TV D-Pad Up/Down contract.
                                    if (!isTv && isLive && !controlsVisible && !hasModalOverlay) {
                                        when (keyCode) {
                                            KeyEvent.KEYCODE_DPAD_UP -> {
                                                triggerLiveZap(-1)
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                triggerLiveZap(1)
                                                true
                                            }
                                            else -> false
                                        }
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (!controlsVisible && !showEpgOverlay && !showPauseScreensaver && !showNextEpisodeFloating) {
                                swallowNextCenterKeyUp = true
                                markUserInteraction()
                                true
                            } else false
                        }
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (!isLive) {
                                triggerRemoteVodSeek(-1)
                            } else {
                                viewModel.seekBy(-10_000L)
                                markUserInteraction()
                            }
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (!isLive) {
                                triggerRemoteVodSeek(1)
                            } else {
                                viewModel.seekBy(10_000L)
                                markUserInteraction()
                            }
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        KeyEvent.KEYCODE_MEDIA_PLAY,
                        KeyEvent.KEYCODE_MEDIA_PAUSE,
                        KeyEvent.KEYCODE_SPACE -> {
                            if (showPauseScreensaver) {
                                resumeFromScreensaver()
                            } else {
                                viewModel.togglePlayPause()
                                markUserInteraction()
                            }
                            true
                        }
                        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_GUIDE -> {
                            showPauseScreensaver = false
                            showSleepTimerPopover = false
                            showMoreMenu = false
                            val opening = !showEpgOverlay
                            if (opening) {
                                controlsVisible = false
                                viewModel.ensureOverlayCatalogLoaded()
                            }
                            showEpgOverlay = opening
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .then(
                if (!isTv) {
                    Modifier.pointerInput(
                        isLive,
                        isTouchLocked,
                        showPauseScreensaver,
                        showSleepTimerPopover,
                        showMoreMenu,
                        showLiveInfoPanel,
                        showEpgOverlay,
                        controlsVisible
                    ) {
                        detectTapGestures(
                            onTap = {
                                when {
                                    isTouchLocked -> {
                                        showLockedHint = !showLockedHint
                                        if (showLockedHint) {
                                            lockedHintToken = System.currentTimeMillis()
                                        }
                                    }
                                    showPauseScreensaver -> resumeFromScreensaver()
                                    showSleepTimerPopover -> showSleepTimerPopover = false
                                    showMoreMenu -> showMoreMenu = false
                                    showLiveInfoPanel -> showLiveInfoPanel = false
                                    !showEpgOverlay -> {
                                        if (controlsVisible) {
                                            controlsVisible = false
                                        } else {
                                            markUserInteraction()
                                        }
                                    }
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isTouchLocked || showEpgOverlay || showPauseScreensaver) return@detectTapGestures
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val frac = offset.x / width
                                when {
                                    frac < 0.34f -> {
                                        if (isLive) {
                                            triggerLiveZap(-1)
                                        } else {
                                            triggerRemoteVodSeek(-1)
                                        }
                                    }
                                    frac > 0.66f -> {
                                        if (isLive) {
                                            triggerLiveZap(1)
                                        } else {
                                            triggerRemoteVodSeek(1)
                                        }
                                    }
                                    else -> {
                                        viewModel.togglePlayPause()
                                        markUserInteraction()
                                    }
                                }
                            }
                        )
                    }
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (showPauseScreensaver) {
                            resumeFromScreensaver()
                        } else if (showSleepTimerPopover) {
                            showSleepTimerPopover = false
                        } else if (showMoreMenu) {
                            showMoreMenu = false
                        } else if (showLiveInfoPanel) {
                            showLiveInfoPanel = false
                        } else if (!showEpgOverlay) {
                            if (controlsVisible) {
                                controlsVisible = false
                            } else {
                                markUserInteraction()
                            }
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // 100% Edge-to-Edge Video Canvas supporting exclusively Media3 ExoPlayer and integrated libVLC
        if (activeEngine == ExternalPlayerOption.LIBVLC) {
            val vlcAspectRatio = remember(vlcVideoSize, aspectMode) {
                when (aspectMode) {
                    VideoAspectMode.RATIO_16_9 -> 16f / 9f
                    VideoAspectMode.RATIO_4_3 -> 4f / 3f
                    VideoAspectMode.FIT -> {
                        val (w, h) = vlcVideoSize
                        if (w > 0 && h > 0) w.toFloat() / h.toFloat() else null
                    }
                    VideoAspectMode.FILL -> null
                }
            }
            val vlcSurfaceModifier = if (vlcAspectRatio != null) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(vlcAspectRatio.coerceIn(0.5f, 3.0f))
            } else {
                Modifier.fillMaxSize()
            }
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        keepScreenOn = true
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                if (!isExiting) {
                                    viewModel.playerManager.attachVlcSurface(holder, width, height)
                                }
                            }

                            override fun surfaceChanged(
                                holder: SurfaceHolder,
                                format: Int,
                                width: Int,
                                height: Int
                            ) {
                                if (!isExiting) {
                                    viewModel.playerManager.updateVlcWindowSize(width, height)
                                }
                            }

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                viewModel.playerManager.attachVlcSurface(null)
                            }
                        })
                    }
                },
                onRelease = {
                    viewModel.playerManager.attachVlcSurface(null)
                },
                modifier = vlcSurfaceModifier.aetherBackdropBlur(enabled = showEpgOverlay, radius = 16.dp)
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        keepScreenOn = true
                        player = if (isExiting) null else activePlayer
                        this.resizeMode = resizeMode
                        playerViewRef = this
                    }
                },
                update = { view ->
                    playerViewRef = view
                    val targetPlayer = if (isExiting) null else activePlayer
                    if (view.player !== targetPlayer) {
                        view.player = targetPlayer
                    }
                    if (view.resizeMode != resizeMode) {
                        view.resizeMode = resizeMode
                    }
                },
                onRelease = { view ->
                    runCatching { view.player = null }
                    if (playerViewRef === view) {
                        playerViewRef = null
                    }
                },
                modifier = playerModifier.aetherBackdropBlur(enabled = showEpgOverlay, radius = 16.dp)
            )
        }

        if (playbackState.isBuffering && playbackState.errorMessage == null && !isInPipMode && !showPauseScreensaver) {
            AetherCircularWavyProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
                    .testTag("player_buffering_spinner"),
                color = AetherTeal,
                strokeWidth = 4.dp,
                amplitude = 2.4.dp,
                waveCount = 8,
                showTrack = false
            )
        }

        playbackState.errorMessage?.let { err ->
            if (!isInPipMode) {
                GlassCard(
                    modifier = Modifier
                        .padding(24.dp)
                        .align(Alignment.Center),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Errore Riproduzione", color = AetherError, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = AetherTextPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        AetherTvOutlinedButton(onClick = {
                            currentMedia?.let { viewModel.startPlayback(it, resumeFromSaved = false) }
                        }) {
                            Text("Riprova")
                        }
                    }
                }
            }
        }

        // Subtle Sleep Timer Expiration Notification Banner
        AnimatedVisibility(
            visible = sleepTimerNotification != null && !isInPipMode && !showPauseScreensaver,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 18.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .aetherLiquidGlassPill(
                        shape = RoundedCornerShape(50),
                        selected = true
                    )
                    .clickable { viewModel.dismissSleepTimerNotification() }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("sleep_timer_notification_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AetherIcons.sleepTimer,
                    contentDescription = null,
                    tint = AetherTeal,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = sleepTimerNotification.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Non-invasive Live Channel Zap Pill (shown instantly without animation when zapping)
        PlayerChannelZapHud(
            visible = showChannelZapHud && !controlsVisible && !showEpgOverlay && !isInPipMode,
            media = currentMedia,
            epg = currentChannelEpg,
            zapDirection = lastZapDirection,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(overscanPadding)
                .padding(top = 18.dp, start = 16.dp, end = 16.dp)
        )

        // Cumulative +/-10s Remote Seek HUD for Movies & Series
        PlayerRemoteSeekHud(
            preview = if (!isInPipMode && !showEpgOverlay && !showPauseScreensaver) remoteSeekPreview else null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(overscanPadding)
                .padding(bottom = 34.dp, start = 16.dp, end = 16.dp)
        )

        // Subtle confirmation toast (iOS 26 Liquid Glass capsule)
        AnimatedVisibility(
            visible = playerToast != null && !isInPipMode && !showEpgOverlay && !showPauseScreensaver,
            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(overscanPadding)
                .padding(top = 18.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .aetherLiquidGlassPill(
                        shape = RoundedCornerShape(50),
                        selected = true,
                        transparentPlayer = true
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("player_toast_pill"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = playerToast.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Smartphone Touch-Lock floating unlock pill
        AnimatedVisibility(
            visible = isTouchLocked && showLockedHint && !isInPipMode && !showEpgOverlay,
            enter = fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 26.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .aetherLiquidGlassPill(
                        shape = RoundedCornerShape(50),
                        selected = true,
                        transparentPlayer = true
                    )
                    .clickable {
                        isTouchLocked = false
                        showLockedHint = false
                        markUserInteraction()
                    }
                    .padding(horizontal = 18.dp, vertical = 11.dp)
                    .testTag("player_unlock_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AetherIcons.unlock,
                    contentDescription = "Sblocca schermo",
                    tint = AetherTeal,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Sblocca schermo",
                    style = MaterialTheme.typography.labelLarge,
                    color = AetherTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // TV Series Floating "Prossimo Episodio" Card (bottom-right credits / episode end)
        PlayerNextEpisodeCard(
            visible = showNextEpisodeFloating && !isTouchLocked,
            nextEpisode = nextEpisode,
            countdownSeconds = nextEpisodeCountdown,
            focusRequester = nextEpisodeFocusRequester,
            onPlayNext = { viewModel.playNextEpisode() },
            onDismiss = { viewModel.dismissNextEpisode() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(overscanPadding)
                .padding(
                    end = if (isTv) 24.dp else 14.dp,
                    bottom = if (isTv) 32.dp else 18.dp
                )
        )

        // Modernized Compact Bottom Dock Overlay (Live TV & Cinema VOD/Series)
        AnimatedVisibility(
            visible = controlsVisible && !isTouchLocked && !isInPipMode && !showEpgOverlay && !showPauseScreensaver,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(210)),
            modifier = Modifier.fillMaxSize()
        ) {
            val overlayScrim = remember(isTv) {
                if (isTv) {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.46f to Color.Transparent,
                            0.72f to Color(0x52050814),
                            0.90f to Color(0x9E050814),
                            1.0f to Color(0xC2050814)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x94050814),
                            0.18f to Color(0x22050814),
                            0.42f to Color.Transparent,
                            0.64f to Color(0x28050814),
                            0.84f to Color(0x9A050814),
                            1.0f to Color(0xD4050814)
                        )
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayScrim)
                    .safeDrawingPadding()
                    .padding(overscanPadding)
                    .padding(
                        horizontal = if (isTv) 24.dp else 14.dp,
                        vertical = if (isTv) 18.dp else 10.dp
                    )
            ) {
                if (isLive) {
                    // Mobile/tablet top corner Back + Lock + Aspect + Rotate + PiP (TV stays 100% open at the top)
                    // Center of screen stays completely unobstructed on smartphones and tablets.
                    if (!isTv) {
                        PlayerTopMinimalBar(
                            showPipButton = PipHelper.isPipSupported(context),
                            onBack = {
                                when {
                                    showSleepTimerPopover -> showSleepTimerPopover = false
                                    showMoreMenu -> showMoreMenu = false
                                    showLiveInfoPanel -> showLiveInfoPanel = false
                                    else -> exitPlayer()
                                }
                            },
                            onEnterPip = { PipHelper.enterPipMode(activity) },
                            aspectMode = aspectMode,
                            onToggleFullscreen = {
                                markUserInteraction()
                                viewModel.toggleFullscreenAspect()
                            },
                            onToggleOrientation = {
                                markUserInteraction()
                                toggleMobileOrientation()
                            },
                            onToggleLock = {
                                isTouchLocked = true
                                controlsVisible = false
                                showLockedHint = true
                                lockedHintToken = System.currentTimeMillis()
                            },
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }

                    // Borderless Ultra-Transparent Bottom Broadcast HUD
                    PlayerBottomOsd(
                        media = currentMedia,
                        playbackState = playbackState,
                        currentEpg = currentChannelEpg,
                        isLive = true,
                        aspectMode = aspectMode,
                        isEpgOverlayOpen = showEpgOverlay,
                        sleepTimerPreset = sleepTimerPreset,
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        showSleepTimerPopover = showSleepTimerPopover,
                        showMoreMenu = showMoreMenu,
                        playPauseFocusRequester = playPauseFocusRequester,
                        onToggleMoreMenu = {
                            showSleepTimerPopover = false
                            showLiveInfoPanel = false
                            showMoreMenu = !showMoreMenu
                        },
                        onToggleSleepTimerPopover = {
                            showMoreMenu = false
                            showLiveInfoPanel = false
                            showSleepTimerPopover = !showSleepTimerPopover
                        },
                        onSelectSleepTimer = { preset ->
                            viewModel.selectSleepTimer(preset)
                            showSleepTimerPopover = false
                        },
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onToggleMute = { viewModel.toggleMute() },
                        onRestartProgram = { viewModel.restartCurrentProgram() },
                        onJumpToLive = { viewModel.jumpToLiveEdge() },
                        onSeekBy = { delta -> viewModel.seekBy(delta) },
                        onSeekTo = { pos -> viewModel.seekTo(pos) },
                        onOpenTracks = {
                            showMoreMenu = false
                            showTrackSheet = true
                        },
                        onOpenSpeed = {
                            showMoreMenu = false
                            showSpeedSheet = true
                        },
                        onToggleEpgOverlay = {
                            showSleepTimerPopover = false
                            showMoreMenu = false
                            val opening = !showEpgOverlay
                            if (opening) {
                                controlsVisible = false
                                viewModel.ensureOverlayCatalogLoaded()
                            }
                            showEpgOverlay = opening
                        },
                        onToggleFullscreen = { viewModel.toggleFullscreenAspect() },
                        onOpenExternal = {
                            currentMedia?.let { media ->
                                ExternalPlayerLauncher.launchSystemChooser(
                                    context,
                                    media.streamUrl,
                                    media.title,
                                    media.customUserAgent.ifBlank { settings.defaultUserAgent }
                                )
                            }
                        },
                        onUserInteraction = markUserInteraction,
                        programSynopsis = pauseScreensaverInfo?.overview.orEmpty().ifBlank {
                            currentMedia?.overview.orEmpty()
                        },
                        nextEpisodeTitle = nextEpisode?.title.orEmpty(),
                        isSeriesEpisode = isSeriesEpisode,
                        hasNextEpisode = nextEpisode != null,
                        onPlayNextEpisode = { viewModel.playNextEpisode() },
                        isMobileTouch = !isTv,
                        liveTimeshiftState = liveTimeshiftState,
                        onPreviousChannel = if (!isTv) {
                            {
                                markUserInteraction()
                                triggerLiveZap(-1)
                            }
                        } else null,
                        onNextChannel = if (!isTv) {
                            {
                                markUserInteraction()
                                triggerLiveZap(1)
                            }
                        } else null,
                        moreButtonFocusRequester = moreButtonFocusRequester,
                        showInfoPanelOverride = showLiveInfoPanel,
                        onShowInfoPanelChange = { showLiveInfoPanel = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                } else {
                    // Borderless Ultra-Transparent Cinema HUD (TV) / Dedicated Touch HUD (Smartphones)
                    PrimeVideoVodOsd(
                        media = currentMedia,
                        playbackState = playbackState,
                        aspectMode = aspectMode,
                        showPipButton = !isTv && PipHelper.isPipSupported(context),
                        sleepTimerPreset = sleepTimerPreset,
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        showSleepTimerPopover = showSleepTimerPopover,
                        isSeriesEpisode = isSeriesEpisode,
                        hasNextEpisode = nextEpisode != null,
                        nextEpisodeTitle = nextEpisode?.title.orEmpty(),
                        playPauseFocusRequester = playPauseFocusRequester,
                        onBack = returnToTitleDetail,
                        onEnterPip = { PipHelper.enterPipMode(activity) },
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSeekBy = { delta -> viewModel.seekBy(delta) },
                        onSeekTo = { pos -> viewModel.seekTo(pos) },
                        onRestartProgram = { viewModel.restartCurrentProgram() },
                        onPlayNextEpisode = { viewModel.playNextEpisode() },
                        onOpenTracks = {
                            showSleepTimerPopover = false
                            showTrackSheet = true
                        },
                        onOpenSpeed = {
                            showSleepTimerPopover = false
                            showSpeedSheet = true
                        },
                        onToggleMute = { viewModel.toggleMute() },
                        onToggleSleepTimerPopover = {
                            showSleepTimerPopover = !showSleepTimerPopover
                        },
                        onSelectSleepTimer = { preset ->
                            viewModel.selectSleepTimer(preset)
                            showSleepTimerPopover = false
                        },
                        onToggleFullscreen = { viewModel.toggleFullscreenAspect() },
                        onOpenExternal = {
                            currentMedia?.let { media ->
                                ExternalPlayerLauncher.launchSystemChooser(
                                    context,
                                    media.streamUrl,
                                    media.title,
                                    media.customUserAgent.ifBlank { settings.defaultUserAgent }
                                )
                            }
                        },
                        onUserInteraction = markUserInteraction,
                        officialLogoUrl = pauseScreensaverInfo?.officialLogoUrl
                            ?.ifBlank { currentMedia?.officialLogoUrl.orEmpty() }
                            .orEmpty(),
                        overview = pauseScreensaverInfo?.overview
                            ?.ifBlank { currentMedia?.overview.orEmpty() }
                            .orEmpty(),
                        isTv = isTv,
                        onToggleOrientation = if (!isTv) toggleMobileOrientation else null,
                        onToggleLock = if (!isTv) {
                            {
                                isTouchLocked = true
                                controlsVisible = false
                                showLockedHint = true
                                lockedHintToken = System.currentTimeMillis()
                            }
                        } else null
                    )
                }
            }
        }

        // Two-Stage Cinematic TMDB Pause Screensaver + Automatic TMDB Wallpaper Gallery
        PlayerPauseScreensaver(
            visible = showPauseScreensaver && !isInPipMode,
            info = pauseScreensaverInfo,
            positionMs = playbackState.currentPositionMs,
            durationMs = playbackState.durationMs,
            resumeFocusRequester = screensaverResumeFocusRequester,
            onResume = resumeFromScreensaver,
            onExit = exitPlayer,
            ambientWallpapers = ambientWallpapers,
            isAmbientGalleryActive = showAmbientGallery,
            ambientSlideIndex = ambientSlideIndex,
            onExitAmbientGallery = wakeFromAmbientGalleryToPlayer,
            onSlideLoadFailed = { failedId -> viewModel.markAmbientSlideFailed(failedId) }
        )

        // Translucent EPG Grid Overlay directly on top of the currently playing video stream
        AnimatedVisibility(
            visible = showEpgOverlay && !isInPipMode,
            enter = slideInVertically(tween(220)) { (it * 0.06f).toInt() } + fadeIn(tween(190)),
            exit = slideOutVertically(tween(170)) { (it * 0.06f).toInt() } + fadeOut(tween(140)),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerEpgOverlay(
                channels = allProfileChannels,
                epgProgramsByChannel = epgProgramsByChannel,
                nowNextEpg = zapEpg,
                activeChannelId = currentMedia?.contentId,
                activeChannelName = currentMedia?.title.orEmpty(),
                focusRequester = epgOverlayFocusRequester,
                onSelectChannel = { channel ->
                    lastZapDirection = 1
                    viewModel.zapToChannel(channel)
                    channelZapHudToken = System.currentTimeMillis()
                    showEpgOverlay = false
                    controlsVisible = false
                },
                onToggleFavorite = { channel ->
                    viewModel.toggleChannelFavorite(channel)
                },
                onClose = {
                    showEpgOverlay = false
                    markUserInteraction()
                }
            )
        }
    }

    if (showTrackSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTrackSheet = false },
            containerColor = AetherNight
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Tracce Audio",
                    style = MaterialTheme.typography.titleMedium,
                    color = AetherTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (playbackState.audioTracks.isEmpty()) {
                    Text(
                        text = "Nessuna traccia audio alternativa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherTextSecondary
                    )
                } else {
                    playbackState.audioTracks.forEach { track ->
                        AetherTvFilterChip(
                            selected = track.isSelected,
                            onClick = {
                                viewModel.selectTrack(track)
                                showTrackSheet = false
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Audiotrack,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = track.label,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Sottotitoli",
                    style = MaterialTheme.typography.titleMedium,
                    color = AetherTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                AetherTvFilterChip(
                    selected = playbackState.subtitlesDisabled,
                    onClick = {
                        viewModel.disableSubtitles()
                        showTrackSheet = false
                    },
                    label = "Disattiva Sottotitoli"
                )

                playbackState.subtitleTracks.forEach { track ->
                    AetherTvFilterChip(
                        selected = track.isSelected && !playbackState.subtitlesDisabled,
                        onClick = {
                            viewModel.selectTrack(track)
                            showTrackSheet = false
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Subtitles,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = track.label,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                AetherTvOutlinedButton(
                    onClick = {
                        showTrackSheet = false
                        subtitlePicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Carica Sottotitoli Esterni (.srt / .vtt)")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showSpeedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSpeedSheet = false },
            containerColor = AetherNight
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Velocità di Riproduzione",
                    style = MaterialTheme.typography.titleMedium,
                    color = AetherTextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        AetherTvFilterChip(
                            selected = playbackState.playbackSpeed == speed,
                            onClick = {
                                viewModel.setPlaybackSpeed(speed)
                                showSpeedSheet = false
                            },
                            label = "${speed}x"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
