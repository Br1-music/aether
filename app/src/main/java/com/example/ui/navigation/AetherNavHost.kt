package com.example.ui.navigation

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AetherApplication
import com.example.domain.model.MediaContentType
import com.example.domain.model.ViewerAvatarPreset
import com.example.ui.detail.SeriesDetailScreen
import com.example.ui.detail.VodDetailScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.intro.IntroScreen
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.player.PlayerScreen
import com.example.ui.player.PlayerViewModel
import com.example.ui.profiles.ProfilesScreen
import com.example.ui.profiles.ProfilesViewModel
import com.example.ui.profiles.WhoIsWatchingScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.AetherIntroBgDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private data class PlaybackLaunchRequest(
    val requestId: Long,
    val descriptor: ActiveMediaDescriptor
)

/**
 * Resolves the exact Movie or TV Series detail destination for the "Torna al titolo"
 * action inside the VOD/Series player. Returns null for Live TV or external/non-catalog
 * streams (Internet Archive / Personal Media Server) so the caller safely pops back.
 */
internal fun resolveReturnToTitleRoute(descriptor: ActiveMediaDescriptor): String? {
    val contentId = descriptor.contentId.trim()
    val seriesId = descriptor.parentSeriesId.trim()
    val isExternalNonCatalog = contentId.startsWith("archive_") ||
        contentId.startsWith("pms_") ||
        seriesId.startsWith("pms_")
    if (isExternalNonCatalog) return null

    return when (descriptor.contentType) {
        MediaContentType.VOD -> contentId.takeIf { it.isNotBlank() }?.let { AetherRoutes.vodDetail(it) }
        MediaContentType.EPISODE -> seriesId.takeIf { it.isNotBlank() }?.let { AetherRoutes.seriesDetail(it) }
        else -> null
    }
}

/**
 * Cold-start optimized root router:
 * Renders [IntroScreen] immediately on frame 0 without blocking the Main Thread on
 * Room, DataStore, OkHttp, or ExoPlayer ViewModel instantiation. Meanwhile pre-warms
 * Room + DataStore off-thread so the handoff into Home or Profiles is instantaneous.
 */
@Composable
fun AetherNavHost(
    isInPipMode: Boolean,
    onPlayerActiveChanged: (Boolean) -> Unit,
    onGlobalBackTap: () -> Boolean = { false }
) {
    val context = LocalContext.current
    var showIntro by rememberSaveable { mutableStateOf(true) }
    var resolvedStartRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var showLaunchWhoIsWatching by rememberSaveable { mutableStateOf(false) }
    var introFinished by remember { mutableStateOf(false) }

    var hasActivePlaylistAtLaunch by rememberSaveable { mutableStateOf(false) }
    var introAvatarPreset by remember {
        mutableStateOf(
            runCatching {
                (context.applicationContext as? AetherApplication)
                    ?.preferences
                    ?.getCachedActiveAvatarPreset()
            }.getOrNull() ?: ViewerAvatarPreset.INDIGO_AETHER
        )
    }

    LaunchedEffect(Unit) {
        val (hasActiveProfile, shouldAskWhoIsWatching, resolvedPreset) = withContext(Dispatchers.IO) {
            val app = context.applicationContext as? AetherApplication
            // Pre-warm DataStore & Room caches in parallel off-thread while intro plays
            runCatching { app?.preferences?.settingsFlow?.first() }
            val viewerProfiles = runCatching { app?.preferences?.viewerProfilesFlow?.first() }.getOrNull().orEmpty()
            val activeViewer = runCatching { app?.preferences?.activeViewerProfileFlow?.first() }.getOrNull()
            val hasPlaylist = runCatching { app?.profileRepository?.activeProfile?.first() != null }.getOrDefault(false)
            val askViewer = viewerProfiles.size > 1 || (activeViewer?.hasPin == true)
            val preset = activeViewer?.avatarPreset ?: ViewerAvatarPreset.INDIGO_AETHER
            app?.preferences?.syncCachedActiveAvatarPreset(preset.id)
            Triple(hasPlaylist, askViewer, preset)
        }
        introAvatarPreset = resolvedPreset
        hasActivePlaylistAtLaunch = hasActiveProfile
        showLaunchWhoIsWatching = shouldAskWhoIsWatching
        resolvedStartRoute = if (hasActiveProfile) {
            AetherRoutes.ROUTE_HOME
        } else {
            AetherRoutes.ROUTE_PROFILES
        }
        if (introFinished) {
            showIntro = false
        }
    }

    LaunchedEffect(showIntro) {
        if (showIntro) {
            onPlayerActiveChanged(false)
        }
    }

    val smoothEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherIntroBgDark)
    ) {
        if (!showIntro) {
            // Render launch WhoIsWatchingScreen BEFORE instantiating AetherMainNavHost / HomeViewModel
            // so the intro -> profiles reveal choreography runs at uninterrupted 60fps with zero startup hitch.
            AnimatedContent(
                targetState = showLaunchWhoIsWatching,
                transitionSpec = {
                    fadeIn(tween(110, easing = smoothEase)) togetherWith
                        fadeOut(tween(85, easing = smoothEase))
                },
                label = "launch_profiles_handoff"
            ) { askingViewer ->
                if (askingViewer) {
                    WhoIsWatchingScreen(
                        canNavigateBack = false,
                        onProfileEntered = {
                            showLaunchWhoIsWatching = false
                        },
                        onBack = {}
                    )
                } else {
                    AetherMainNavHost(
                        startDestination = resolvedStartRoute ?: AetherRoutes.ROUTE_PROFILES,
                        hasActivePlaylistAtLaunch = hasActivePlaylistAtLaunch,
                        isInPipMode = isInPipMode,
                        onPlayerActiveChanged = onPlayerActiveChanged,
                        onGlobalBackTap = onGlobalBackTap
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showIntro,
            enter = fadeIn(tween(1)),
            exit = fadeOut(
                animationSpec = tween(durationMillis = 150, easing = smoothEase)
            )
        ) {
            IntroScreen(
                avatarPreset = introAvatarPreset,
                onFinished = {
                    introFinished = true
                    if (resolvedStartRoute != null) {
                        showIntro = false
                    }
                }
            )
        }
    }
}

@Composable
private fun AetherMainNavHost(
    startDestination: String,
    hasActivePlaylistAtLaunch: Boolean,
    isInPipMode: Boolean,
    onPlayerActiveChanged: (Boolean) -> Unit,
    onGlobalBackTap: () -> Boolean
) {
    val navController = rememberNavController()
    // Keep only HomeViewModel shared across Home + Detail routes; lazily instantiate
    // ProfilesViewModel, PlayerViewModel (ExoPlayer), and SettingsViewModel on demand
    // so startup handoff after IntroScreen is instant with zero main-thread hitch.
    val homeViewModel: HomeViewModel = viewModel()
    var pendingPlayback by remember { mutableStateOf<PlaybackLaunchRequest?>(null) }
    var nextPlaybackRequestId by remember { mutableStateOf(1L) }

    fun safePopBackStack() {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    fun launchPlayer(descriptor: ActiveMediaDescriptor) {
        val reqId = nextPlaybackRequestId++
        pendingPlayback = PlaybackLaunchRequest(requestId = reqId, descriptor = descriptor)
        navController.navigate(AetherRoutes.ROUTE_PLAYER) {
            launchSingleTop = true
        }
    }

    fun openTitleDetailFromPlayer(descriptor: ActiveMediaDescriptor) {
        onPlayerActiveChanged(false)
        val targetRoute = resolveReturnToTitleRoute(descriptor)
        if (targetRoute == null) {
            safePopBackStack()
            return
        }
        val prevEntry = navController.previousBackStackEntry
        val alreadyOnTargetDetail = when (descriptor.contentType) {
            MediaContentType.VOD -> {
                prevEntry?.destination?.route == AetherRoutes.ROUTE_VOD_DETAIL &&
                    Uri.decode(prevEntry.arguments?.getString("streamId").orEmpty()) == descriptor.contentId.trim()
            }
            MediaContentType.EPISODE -> {
                prevEntry?.destination?.route == AetherRoutes.ROUTE_SERIES_DETAIL &&
                    Uri.decode(prevEntry.arguments?.getString("seriesId").orEmpty()) == descriptor.parentSeriesId.trim()
            }
            else -> false
        }
        if (alreadyOnTargetDetail) {
            safePopBackStack()
        } else {
            navController.navigate(targetRoute) {
                popUpTo(AetherRoutes.ROUTE_PLAYER) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val navMotionEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(tween(75, easing = navMotionEase)) },
        exitTransition = { fadeOut(tween(55, easing = navMotionEase)) },
        popEnterTransition = { fadeIn(tween(70, easing = navMotionEase)) },
        popExitTransition = { fadeOut(tween(55, easing = navMotionEase)) }
    ) {
        composable(
            route = AetherRoutes.ROUTE_WHO_IS_WATCHING,
            enterTransition = { fadeIn(tween(110, easing = navMotionEase)) },
            exitTransition = { fadeOut(tween(85, easing = navMotionEase)) },
            popEnterTransition = { fadeIn(tween(100, easing = navMotionEase)) },
            popExitTransition = { fadeOut(tween(85, easing = navMotionEase)) }
        ) {
            val hasBackEntry = navController.previousBackStackEntry != null
            BackHandler(enabled = hasBackEntry) {
                if (!onGlobalBackTap()) safePopBackStack()
            }
            WhoIsWatchingScreen(
                canNavigateBack = hasBackEntry,
                onProfileEntered = {
                    val target = if (hasActivePlaylistAtLaunch || homeViewModel.activeProfile.value != null) {
                        AetherRoutes.ROUTE_HOME
                    } else {
                        AetherRoutes.ROUTE_PROFILES
                    }
                    navController.navigate(target) {
                        popUpTo(AetherRoutes.ROUTE_WHO_IS_WATCHING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onBack = ::safePopBackStack
            )
        }

        composable(
            route = AetherRoutes.ROUTE_PROFILES,
            enterTransition = { fadeIn(tween(110, easing = navMotionEase)) },
            exitTransition = { fadeOut(tween(85, easing = navMotionEase)) },
            popEnterTransition = { fadeIn(tween(100, easing = navMotionEase)) },
            popExitTransition = { fadeOut(tween(85, easing = navMotionEase)) }
        ) {
            BackHandler(enabled = navController.previousBackStackEntry != null) {
                if (!onGlobalBackTap()) safePopBackStack()
            }
            val profilesViewModel: ProfilesViewModel = viewModel()
            ProfilesScreen(
                viewModel = profilesViewModel,
                onProfileSelected = {
                    navController.navigate(AetherRoutes.ROUTE_HOME) {
                        popUpTo(AetherRoutes.ROUTE_PROFILES) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(AetherRoutes.ROUTE_SETTINGS)
                }
            )
        }

        composable(
            route = AetherRoutes.ROUTE_HOME,
            enterTransition = { fadeIn(tween(105, easing = navMotionEase)) },
            exitTransition = { fadeOut(tween(85, easing = navMotionEase)) },
            popEnterTransition = { fadeIn(tween(100, easing = navMotionEase)) },
            popExitTransition = { fadeOut(tween(85, easing = navMotionEase)) }
        ) {
            HomeScreen(
                viewModel = homeViewModel,
                onSwitchProfile = {
                    navController.navigate(AetherRoutes.ROUTE_PROFILES)
                },
                onSwitchViewerProfile = {
                    navController.navigate(AetherRoutes.ROUTE_WHO_IS_WATCHING)
                },
                onOpenSettings = {
                    navController.navigate(AetherRoutes.ROUTE_SETTINGS)
                },
                onOpenVodDetail = { streamId ->
                    navController.navigate(AetherRoutes.vodDetail(streamId))
                },
                onOpenSeriesDetail = { seriesId ->
                    navController.navigate(AetherRoutes.seriesDetail(seriesId))
                },
                onLaunchPlayer = ::launchPlayer,
                onGlobalBackTap = onGlobalBackTap
            )
        }

        composable(
            route = AetherRoutes.ROUTE_VOD_DETAIL,
            arguments = listOf(navArgument("streamId") { type = NavType.StringType }),
            enterTransition = { fadeIn(tween(110, easing = navMotionEase)) },
            exitTransition = { fadeOut(tween(85, easing = navMotionEase)) },
            popEnterTransition = { fadeIn(tween(100, easing = navMotionEase)) },
            popExitTransition = { fadeOut(tween(85, easing = navMotionEase)) }
        ) { backStackEntry ->
            BackHandler {
                if (!onGlobalBackTap()) safePopBackStack()
            }
            val streamId = Uri.decode(backStackEntry.arguments?.getString("streamId").orEmpty())
            VodDetailScreen(
                streamId = streamId,
                viewModel = homeViewModel,
                onBack = ::safePopBackStack,
                onPlayMovie = ::launchPlayer,
                onOpenVodDetail = { nextStreamId ->
                    navController.navigate(AetherRoutes.vodDetail(nextStreamId))
                },
                onOpenSeriesDetail = { nextSeriesId ->
                    navController.navigate(AetherRoutes.seriesDetail(nextSeriesId))
                },
                onSelectGenre = {
                    navController.popBackStack(AetherRoutes.ROUTE_HOME, inclusive = false)
                }
            )
        }

        composable(
            route = AetherRoutes.ROUTE_SERIES_DETAIL,
            arguments = listOf(navArgument("seriesId") { type = NavType.StringType }),
            enterTransition = { fadeIn(tween(110, easing = navMotionEase)) },
            exitTransition = { fadeOut(tween(85, easing = navMotionEase)) },
            popEnterTransition = { fadeIn(tween(100, easing = navMotionEase)) },
            popExitTransition = { fadeOut(tween(85, easing = navMotionEase)) }
        ) { backStackEntry ->
            BackHandler {
                if (!onGlobalBackTap()) safePopBackStack()
            }
            val seriesId = Uri.decode(backStackEntry.arguments?.getString("seriesId").orEmpty())
            SeriesDetailScreen(
                seriesId = seriesId,
                viewModel = homeViewModel,
                onBack = ::safePopBackStack,
                onPlayEpisode = ::launchPlayer,
                onOpenVodDetail = { nextStreamId ->
                    navController.navigate(AetherRoutes.vodDetail(nextStreamId))
                },
                onOpenSeriesDetail = { nextSeriesId ->
                    navController.navigate(AetherRoutes.seriesDetail(nextSeriesId))
                },
                onSelectGenre = {
                    navController.popBackStack(AetherRoutes.ROUTE_HOME, inclusive = false)
                }
            )
        }

        composable(
            route = AetherRoutes.ROUTE_PLAYER,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {
            DisposableEffect(Unit) {
                onPlayerActiveChanged(true)
                onDispose {
                    onPlayerActiveChanged(false)
                }
            }
            val playerViewModel: PlayerViewModel = viewModel()
            val launchReq = pendingPlayback
            LaunchedEffect(launchReq?.requestId) {
                launchReq?.let { playerViewModel.startPlayback(it.descriptor) }
            }
            PlayerScreen(
                viewModel = playerViewModel,
                isInPipMode = isInPipMode,
                onBack = {
                    onPlayerActiveChanged(false)
                    safePopBackStack()
                },
                onOpenTitleDetail = ::openTitleDetailFromPlayer
            )
        }

        composable(
            route = AetherRoutes.ROUTE_SETTINGS,
            enterTransition = { fadeIn(tween(105, easing = navMotionEase)) },
            exitTransition = { fadeOut(tween(85, easing = navMotionEase)) },
            popEnterTransition = { fadeIn(tween(100, easing = navMotionEase)) },
            popExitTransition = { fadeOut(tween(85, easing = navMotionEase)) }
        ) {
            BackHandler {
                if (!onGlobalBackTap()) safePopBackStack()
            }
            val settingsViewModel: SettingsViewModel = viewModel()
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = ::safePopBackStack,
                onOpenViewerProfiles = {
                    navController.navigate(AetherRoutes.ROUTE_WHO_IS_WATCHING)
                }
            )
        }
    }
}
