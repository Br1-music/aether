package com.example.ui.home

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.Channel
import com.example.domain.model.MediaContentType
import com.example.domain.model.TvSeries
import com.example.domain.model.ViewerProfile
import com.example.domain.model.VodMovie
import com.example.domain.model.WatchHistoryItem
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherFloatingNavBar
import com.example.ui.components.AetherFloatingNavItem
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherInlineSearchBar
import com.example.ui.components.AetherMobileTopHeader
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.PinDialog
import androidx.compose.ui.zIndex
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.components.rememberVoiceSearchLauncher
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.profiles.ViewerAvatarBadge
import com.example.ui.settings.AppUpdateDialog
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherAuroraBackground
import com.example.ui.theme.aetherFloatingSurface
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateInstaller
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSwitchProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVodDetail: (String) -> Unit,
    onOpenSeriesDetail: (String) -> Unit,
    onLaunchPlayer: (ActiveMediaDescriptor) -> Unit,
    onSwitchViewerProfile: () -> Unit = {},
    onGlobalBackTap: () -> Boolean = { false }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isTv = rememberIsTv()
    val overscanPadding = rememberTvOverscanPadding()

    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activeViewerProfile by viewModel.activeViewerProfile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isCategoryBrowserOpen by viewModel.isCategoryBrowserOpen.collectAsStateWithLifecycle()
    val openedFromCategoryPickerTabs by viewModel.openedFromCategoryPickerTabs.collectAsStateWithLifecycle()
    val favoritesOnly by viewModel.favoritesOnly.collectAsStateWithLifecycle()
    val catalogFilterState by viewModel.catalogFilterState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val updateInstallState by viewModel.updateInstallState.collectAsStateWithLifecycle()

    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val canNavigateBackTab by viewModel.canNavigateBackTab.collectAsStateWithLifecycle()

    var pendingCategoryUnlock by remember { mutableStateOf<String?>(null) }
    var pendingChannelUnlock by remember { mutableStateOf<Channel?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isInlineSearchOpen by remember { mutableStateOf(false) }
    var rawSidebarFocused by remember { mutableStateOf(false) }
    var sidebarHasFocus by remember { mutableStateOf(false) }
    var isTouchSidebarExpanded by remember { mutableStateOf(false) }
    var isMobileSidebarOpen by remember { mutableStateOf(false) }
    var isTransitioningToContent by remember { mutableStateOf(false) }
    var contentFocusRequestToken by remember { mutableIntStateOf(0) }
    val cinematicBackdropFlow = remember { MutableStateFlow("") }
    var lastExitBackPressMs by remember { mutableLongStateOf(0L) }

    // Expand sidebar immediately on focus entry; debounce collapse by 65ms so hopping focus
    // up/down between sidebar items (Live TV, Film, Serie, Preferiti, Impostazioni) NEVER
    // causes a transient false flicker or full-screen HomeScreen recomposition.
    LaunchedEffect(rawSidebarFocused, isTransitioningToContent) {
        if (isTransitioningToContent) {
            sidebarHasFocus = false
        } else if (rawSidebarFocused) {
            sidebarHasFocus = true
        } else {
            kotlinx.coroutines.delay(35L)
            sidebarHasFocus = false
        }
    }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sidebarFocusRequester = remember { FocusRequester() }
    val utilityBarFocusRequester = remember { FocusRequester() }
    val tabContentFocusRequester = remember { FocusRequester() }

    fun focusContentAndCollapseSidebar() {
        isTransitioningToContent = true
        rawSidebarFocused = false
        sidebarHasFocus = false
        isTouchSidebarExpanded = false
        isMobileSidebarOpen = false
        runCatching { keyboardController?.hide() }
        runCatching { focusManager.clearFocus(force = true) }
        contentFocusRequestToken += 1
    }

    // Restore D-Pad focus cleanly whenever returning from PlayerScreen or DetailScreen back to HomeScreen
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var wasPaused = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wasPaused = true
                Lifecycle.Event.ON_RESUME -> {
                    if (wasPaused && !isInlineSearchOpen) {
                        wasPaused = false
                        focusContentAndCollapseSidebar()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val voiceSearch = rememberVoiceSearchLauncher(
        onResult = { command ->
            isInlineSearchOpen = false
            viewModel.applyVoiceCommand(command)
            focusContentAndCollapseSidebar()
        },
        onError = { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    )

    val showCategoryPicker = currentTab.supportsCategoryBrowser && isCategoryBrowserOpen
    val isCinematicShowcase = !showCategoryPicker && (currentTab == HomeTab.VOD || currentTab == HomeTab.SERIES)

    // Initial startup: immediately land focus in the content area with sidebar collapsed
    LaunchedEffect(Unit) {
        focusContentAndCollapseSidebar()
    }

    // Deliver focus reliably to the destination screen in frame-synced steps (zero 35ms polling stalls)
    LaunchedEffect(contentFocusRequestToken, currentTab, showCategoryPicker) {
        if (contentFocusRequestToken == 0) return@LaunchedEffect
        var focused = false
        repeat(4) {
            withFrameNanos { }
            val ok = runCatching {
                tabContentFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (ok) {
                focused = true
                isTransitioningToContent = false
                return@LaunchedEffect
            }
        }
        isTransitioningToContent = false
        if (!focused) {
            runCatching { focusManager.clearFocus(force = true) }
            sidebarHasFocus = false
        }
    }

    LaunchedEffect(isCinematicShowcase) {
        if (!isCinematicShowcase) {
            cinematicBackdropFlow.value = ""
        }
    }

    val canCloseInlineSearchOnBack = isInlineSearchOpen || searchQuery.isNotBlank()
    val canReturnToCategoryPickerOnBack = !canCloseInlineSearchOnBack &&
        !isCategoryBrowserOpen &&
        (
            currentTab == HomeTab.LIVE ||
                ((currentTab == HomeTab.VOD || currentTab == HomeTab.SERIES) && currentTab in openedFromCategoryPickerTabs)
            )
    val canDismissVodSeriesCategoryOverlay = !canCloseInlineSearchOnBack &&
        (currentTab == HomeTab.VOD || currentTab == HomeTab.SERIES) &&
        isCategoryBrowserOpen

    val isSidebarExpanded = sidebarHasFocus || isTouchSidebarExpanded
    val canCollapseExpandedSidebarOnBack = isSidebarExpanded && !isInlineSearchOpen

    // Smart multi-level Back navigation: collapse expanded lateral sidebar first, then step back cleanly
    BackHandler(enabled = canCollapseExpandedSidebarOnBack) {
        if (onGlobalBackTap()) return@BackHandler
        focusContentAndCollapseSidebar()
    }

    BackHandler(enabled = canCloseInlineSearchOnBack) {
        if (onGlobalBackTap()) return@BackHandler
        runCatching { keyboardController?.hide() }
        isInlineSearchOpen = false
        viewModel.setSearchQuery("")
        focusContentAndCollapseSidebar()
    }

    BackHandler(enabled = canReturnToCategoryPickerOnBack) {
        if (onGlobalBackTap()) return@BackHandler
        viewModel.closeOpenedCategory()
        focusContentAndCollapseSidebar()
    }

    BackHandler(enabled = canDismissVodSeriesCategoryOverlay) {
        if (onGlobalBackTap()) return@BackHandler
        viewModel.closeCategoryPickerOverlay()
        focusContentAndCollapseSidebar()
    }

    BackHandler(
        enabled = !canCloseInlineSearchOnBack &&
            !canReturnToCategoryPickerOnBack &&
            !canDismissVodSeriesCategoryOverlay &&
            canNavigateBackTab
    ) {
        if (onGlobalBackTap()) return@BackHandler
        isInlineSearchOpen = false
        viewModel.navigateBackTab()
        focusContentAndCollapseSidebar()
    }

    BackHandler(
        enabled = !canCloseInlineSearchOnBack &&
            !canReturnToCategoryPickerOnBack &&
            !canDismissVodSeriesCategoryOverlay &&
            !canNavigateBackTab
    ) {
        if (onGlobalBackTap()) return@BackHandler
        val now = System.currentTimeMillis()
        if (now - lastExitBackPressMs <= 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastExitBackPressMs = now
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Premi di nuovo Indietro per uscire da Aether")
            }
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    fun handleOpenCategory(cat: String) {
        if (cat != "Tutti" && viewModel.isCategoryLocked(cat)) {
            pinError = null
            pendingCategoryUnlock = cat
        } else {
            viewModel.openCategory(cat)
            focusContentAndCollapseSidebar()
        }
    }

    fun playChannelNow(channel: Channel) {
        val activeZapCategory = if (
            currentTab == HomeTab.LIVE &&
            !favoritesOnly &&
            selectedCategory.isNotBlank() &&
            !selectedCategory.equals("Tutti", ignoreCase = true)
        ) {
            selectedCategory
        } else {
            ""
        }
        val activeZapFavoritesOnly = currentTab == HomeTab.LIVE && favoritesOnly
        onLaunchPlayer(
            ActiveMediaDescriptor(
                profileId = channel.profileId,
                contentType = MediaContentType.LIVE,
                contentId = channel.streamId,
                title = channel.name,
                subtitle = channel.categoryName,
                streamUrl = channel.streamUrl,
                posterUrl = channel.logoUrl,
                customUserAgent = channel.customUserAgent,
                customReferer = channel.customReferer,
                categoryName = channel.categoryName,
                zapCategoryFilter = activeZapCategory,
                zapFavoritesOnly = activeZapFavoritesOnly
            )
        )
    }

    fun handleChannelClick(channel: Channel) {
        val lockedByCategory = viewModel.isCategoryLocked(channel.categoryName)
        if (channel.isLocked || lockedByCategory) {
            pinError = null
            pendingChannelUnlock = channel
        } else {
            playChannelNow(channel)
        }
    }

    fun handleResumeHistory(item: WatchHistoryItem) {
        onLaunchPlayer(
            ActiveMediaDescriptor(
                profileId = item.profileId,
                contentType = item.contentType,
                contentId = item.contentId,
                parentSeriesId = item.parentSeriesId,
                title = item.title,
                subtitle = item.subtitle,
                streamUrl = item.streamUrl,
                posterUrl = item.posterUrl,
                customUserAgent = item.customUserAgent
            )
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .aetherAuroraBackground()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyUp &&
                    (keyEvent.key == Key.Search || keyEvent.key == Key.VoiceAssist)
                ) {
                    voiceSearch.launch()
                    true
                } else {
                    false
                }
            }
    ) {
        val useWideCapsuleBar = isTv || maxWidth >= 680.dp
        val useSidebar = useWideCapsuleBar
        val smoothEase = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }
        val safeDrawingInsets = WindowInsets.safeDrawing.asPaddingValues()

        // Full-screen edge-to-edge TMDB widescreen backdrop isolated from HomeScreen recompositions
        if (isCinematicShowcase) {
            CinematicBackdropHost(
                backdropUrlFlow = cinematicBackdropFlow,
                modifier = Modifier.fillMaxSize()
            )
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .padding(overscanPadding),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = if (useSidebar) 72.dp else 0.dp)
                        .focusGroup()
                ) {
                    val tabHasOwnInlineSearch = !showCategoryPicker &&
                        (currentTab == HomeTab.LIVE || currentTab == HomeTab.VOD || currentTab == HomeTab.SERIES || currentTab == HomeTab.EPG)
                    val leftRailTargetHeader = if (useSidebar) sidebarFocusRequester else FocusRequester.Default

                    if (useSidebar) {
                        if (currentTab == HomeTab.DISCOVER) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 8.dp)
                                    .aetherFloatingSurface(shape = RoundedCornerShape(50), elevation = 6.dp)
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .focusGroup(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = currentTab.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AetherWhite
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AetherInlineSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { viewModel.setSearchQuery(it) },
                                    placeholder = "Scrivi per cercare film o serie online…",
                                    autoFocus = false,
                                    onSubmit = {
                                        if (searchQuery.isNotBlank()) {
                                            viewModel.submitSearchQuery(searchQuery)
                                        }
                                    },
                                    onVoiceSearchClick = { voiceSearch.launch() },
                                    focusRequester = utilityBarFocusRequester,
                                    downFocusRequester = tabContentFocusRequester,
                                    leftFocusRequester = leftRailTargetHeader,
                                    inputTestTag = "home_search_input",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        // Clean iOS Large-Title Mobile Header (`Aether` bold left, rounded-square Profile Avatar right)
                        val trMobileHeader = com.example.ui.i18n.aetherStrings()
                        val mobileHeaderTitle = when (currentTab) {
                            HomeTab.HOME -> "Aether"
                            else -> trMobileHeader.tabLabel(currentTab)
                        }
                        AetherMobileTopHeader(
                            title = mobileHeaderTitle,
                            showWordmark = currentTab == HomeTab.HOME,
                            viewerProfile = activeViewerProfile,
                            onViewerProfileClick = onSwitchViewerProfile,
                            onOpenMenu = { isMobileSidebarOpen = true },
                            trailingAction = if (isSyncing) {
                                {
                                    AetherCircularWavyProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = AetherTeal,
                                        trackColor = AetherTeal.copy(alpha = 0.20f),
                                        strokeWidth = 2.dp,
                                        amplitude = 1.dp,
                                        waveCount = 6
                                    )
                                }
                            } else null
                        )
                    }

                    // Shared inline live-as-you-type search bar for Home, Favorites, Recents,
                    // and compact mobile Discover/EPG (tabs without an embedded search bar).
                    val showSharedTopInlineSearch = !tabHasOwnInlineSearch &&
                        !(useSidebar && (currentTab == HomeTab.DISCOVER || currentTab == HomeTab.EPG)) &&
                        (isInlineSearchOpen || searchQuery.isNotBlank())
                    AnimatedVisibility(
                        visible = showSharedTopInlineSearch,
                        enter = fadeIn(tween(110)) + expandVertically(tween(110)),
                        exit = fadeOut(tween(80))
                    ) {
                        AetherInlineSearchBar(
                            query = searchQuery,
                            onQueryChange = { viewModel.setSearchQuery(it) },
                            placeholder = when (currentTab) {
                                HomeTab.HOME -> "Scrivi per filtrare canali, film o serie…"
                                HomeTab.FAVORITES -> "Scrivi per filtrare i preferiti…"
                                HomeTab.RECENTS -> "Scrivi per filtrare i recenti…"
                                HomeTab.DISCOVER -> "Scrivi per cercare film o serie online…"
                                HomeTab.EPG -> "Scrivi per filtrare la Guida TV…"
                                else -> "Scrivi per filtrare…"
                            },
                            autoFocus = isInlineSearchOpen,
                            onSubmit = {
                                if (searchQuery.isNotBlank()) {
                                    viewModel.submitSearchQuery(searchQuery)
                                }
                            },
                            onClose = {
                                runCatching { keyboardController?.hide() }
                                isInlineSearchOpen = false
                                viewModel.setSearchQuery("")
                                focusContentAndCollapseSidebar()
                            },
                            onVoiceSearchClick = { voiceSearch.launch() },
                            focusRequester = utilityBarFocusRequester,
                            downFocusRequester = tabContentFocusRequester,
                            leftFocusRequester = leftRailTargetHeader,
                            inputTestTag = "home_search_input",
                            modifier = Modifier.padding(
                                horizontal = if (useSidebar) 20.dp else 14.dp,
                                vertical = 6.dp
                            )
                        )
                    }

                    // Main Content Area — instant single-tree switching (zero dual-screen recomposition overhead)
                    Box(modifier = Modifier.fillMaxSize()) {
                        val leftRailTarget = if (useSidebar) sidebarFocusRequester else FocusRequester.Default
                        val stageTab = currentTab
                        val stagePicker = showCategoryPicker
                        val stageFocusRequester = tabContentFocusRequester
                        if (stagePicker) {
                            when (stageTab) {
                                HomeTab.LIVE -> {
                                    val trPicker = com.example.ui.i18n.aetherStrings()
                                    val categoryCounts by viewModel.liveCategoryCounts.collectAsStateWithLifecycle()
                                    val totalProfileChannels by viewModel.totalProfileChannelsCount.collectAsStateWithLifecycle()
                                    HomeCategoryPickerPanel(
                                        sectionTitle = trPicker.channels,
                                        allCategoryLabel = trPicker.allChannels,
                                        itemUnitLabel = trPicker.channels.lowercase(),
                                        totalCount = totalProfileChannels,
                                        categoryCounts = categoryCounts,
                                        selectedCategory = selectedCategory,
                                        lockedCategories = settings.lockedCategories,
                                        hasParentalPin = settings.hasParentalPin,
                                        isSyncing = isSyncing,
                                        isWideLayout = useSidebar,
                                        onOpenCategory = ::handleOpenCategory,
                                        onOpenSearch = {
                                            viewModel.openSearchFromCategoryPicker()
                                            isInlineSearchOpen = true
                                        },
                                        onSyncRequest = { viewModel.syncCurrentProfile() },
                                        onClosePicker = null,
                                        firstItemFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }

                                HomeTab.VOD -> {
                                    val trPicker = com.example.ui.i18n.aetherStrings()
                                    val categoryCounts by viewModel.vodCategoryCounts.collectAsStateWithLifecycle()
                                    val totalProfileMovies by viewModel.totalProfileMoviesCount.collectAsStateWithLifecycle()
                                    HomeCategoryPickerPanel(
                                        sectionTitle = trPicker.navVod,
                                        allCategoryLabel = trPicker.all,
                                        itemUnitLabel = trPicker.navVod.lowercase(),
                                        totalCount = totalProfileMovies,
                                        categoryCounts = categoryCounts,
                                        selectedCategory = selectedCategory,
                                        lockedCategories = settings.lockedCategories,
                                        hasParentalPin = settings.hasParentalPin,
                                        isSyncing = isSyncing,
                                        isWideLayout = useSidebar,
                                        onOpenCategory = ::handleOpenCategory,
                                        onOpenSearch = {
                                            viewModel.openSearchFromCategoryPicker()
                                            isInlineSearchOpen = true
                                        },
                                        onSyncRequest = { viewModel.syncCurrentProfile() },
                                        onClosePicker = {
                                            viewModel.closeCategoryPickerOverlay()
                                            focusContentAndCollapseSidebar()
                                        },
                                        firstItemFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }

                                HomeTab.SERIES -> {
                                    val trPicker = com.example.ui.i18n.aetherStrings()
                                    val categoryCounts by viewModel.seriesCategoryCounts.collectAsStateWithLifecycle()
                                    val totalProfileSeries by viewModel.totalProfileSeriesCount.collectAsStateWithLifecycle()
                                    HomeCategoryPickerPanel(
                                        sectionTitle = trPicker.navSeries,
                                        allCategoryLabel = trPicker.all,
                                        itemUnitLabel = trPicker.navSeries.lowercase(),
                                        totalCount = totalProfileSeries,
                                        categoryCounts = categoryCounts,
                                        selectedCategory = selectedCategory,
                                        lockedCategories = settings.lockedCategories,
                                        hasParentalPin = settings.hasParentalPin,
                                        isSyncing = isSyncing,
                                        isWideLayout = useSidebar,
                                        onOpenCategory = ::handleOpenCategory,
                                        onOpenSearch = {
                                            viewModel.openSearchFromCategoryPicker()
                                            isInlineSearchOpen = true
                                        },
                                        onSyncRequest = { viewModel.syncCurrentProfile() },
                                        onClosePicker = {
                                            viewModel.closeCategoryPickerOverlay()
                                            focusContentAndCollapseSidebar()
                                        },
                                        firstItemFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }

                                else -> Unit
                            }
                        } else {
                            when (stageTab) {
                                HomeTab.HOME -> {
                                    val showingHomeSearch = searchQuery.isNotBlank()
                                    val homeStageFocusRequester = tabContentFocusRequester
                                    if (showingHomeSearch) {
                                            val liveChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
                                            val liveMovies by viewModel.filteredMovies.collectAsStateWithLifecycle()
                                            val liveSeries by viewModel.filteredSeries.collectAsStateWithLifecycle()
                                            HomeInlineSearchResults(
                                                query = searchQuery,
                                                channels = liveChannels,
                                                movies = liveMovies,
                                                series = liveSeries,
                                                profileName = activeProfile?.name,
                                                onPlayChannel = ::handleChannelClick,
                                                onOpenMovie = { movie -> onOpenVodDetail(movie.streamId) },
                                                onOpenSeries = { tvSeries -> onOpenSeriesDetail(tvSeries.seriesId) },
                                                onToggleMovieFavorite = { viewModel.toggleVodFavorite(it) },
                                                onToggleSeriesFavorite = { viewModel.toggleSeriesFavorite(it) },
                                                onClearSearch = {
                                                    runCatching { keyboardController?.hide() }
                                                    isInlineSearchOpen = false
                                                    viewModel.setSearchQuery("")
                                                    focusContentAndCollapseSidebar()
                                                },
                                                topContentFocusRequester = homeStageFocusRequester,
                                                leftFocusRequester = leftRailTarget
                                            )
                                        } else {
                                            val dashboardState by viewModel.homeDashboardState.collectAsStateWithLifecycle()
                                            val nowNextEpg by viewModel.nowNextEpg.collectAsStateWithLifecycle()
                                            val heroTmdbCache by viewModel.heroTmdbCache.collectAsStateWithLifecycle()
                                            val sportMatchArtwork by viewModel.sportMatchArtwork.collectAsStateWithLifecycle()
                                            HomeDashboardTab(
                                                state = dashboardState,
                                                viewerName = activeViewerProfile.name,
                                                profileName = activeProfile?.name,
                                                nowNextEpg = nowNextEpg,
                                                isSyncing = isSyncing,
                                                onPlayChannel = ::handleChannelClick,
                                                onOpenMovie = { movie -> onOpenVodDetail(movie.streamId) },
                                                onOpenSeries = { series -> onOpenSeriesDetail(series.seriesId) },
                                                onOpenMovieById = onOpenVodDetail,
                                                onOpenSeriesById = onOpenSeriesDetail,
                                                onResumeHistory = ::handleResumeHistory,
                                                onToggleChannelFavorite = { viewModel.toggleChannelFavorite(it) },
                                                onToggleMovieFavorite = { viewModel.toggleVodFavorite(it) },
                                                onToggleSeriesFavorite = { viewModel.toggleSeriesFavorite(it) },
                                                onOpenTab = { targetTab ->
                                                    isInlineSearchOpen = false
                                                    viewModel.selectTab(targetTab)
                                                    focusContentAndCollapseSidebar()
                                                },
                                                onOpenLiveCategory = { categoryName ->
                                                    isInlineSearchOpen = false
                                                    viewModel.openLiveCategoryFromHome(categoryName)
                                                    focusContentAndCollapseSidebar()
                                                },
                                                onOpenSearch = { isInlineSearchOpen = true },
                                                onSyncEpg = { viewModel.syncEpgManual() },
                                                onSyncProfile = { viewModel.syncCurrentProfile() },
                                                heroTmdbCache = heroTmdbCache,
                                                sportMatchArtwork = sportMatchArtwork,
                                                onRequestHeroMovieTmdb = { viewModel.requestHeroMovieTmdb(it) },
                                                onRequestHeroSeriesTmdb = { viewModel.requestHeroSeriesTmdb(it) },
                                                onRequestHeroLiveProgramTmdb = { viewModel.requestHeroLiveProgramTmdb(it) },
                                                onPrefetchHeroLivePrograms = { viewModel.prefetchHeroLivePrograms(it) },
                                                onPrefetchSportMatches = { viewModel.prefetchSportMatches(it) },
                                                topContentFocusRequester = homeStageFocusRequester,
                                                leftFocusRequester = leftRailTarget
                                            )
                                    }
                                }

                                HomeTab.LIVE -> {
                                    val channels by viewModel.filteredChannels.collectAsStateWithLifecycle()
                                    val totalChannelsCount by viewModel.totalChannelsCount.collectAsStateWithLifecycle()
                                    val nowNextEpg by viewModel.nowNextEpg.collectAsStateWithLifecycle()
                                    val epgProgramsByChannel by viewModel.epgProgramsByChannel.collectAsStateWithLifecycle()
                                    LiveTvTab(
                                        channels = channels,
                                        totalCount = totalChannelsCount,
                                        selectedCategory = selectedCategory,
                                        favoritesOnly = favoritesOnly,
                                        searchQuery = searchQuery,
                                        nowNextEpg = nowNextEpg,
                                        epgProgramsByChannel = epgProgramsByChannel,
                                        onOpenCategories = {
                                            isInlineSearchOpen = false
                                            viewModel.openCategoryPicker()
                                            focusContentAndCollapseSidebar()
                                        },
                                        onToggleFavoritesOnly = { viewModel.toggleFavoritesOnly() },
                                        onOpenSearch = { isInlineSearchOpen = true },
                                        onClearSearch = { viewModel.setSearchQuery("") },
                                        onToggleFavorite = { viewModel.toggleChannelFavorite(it) },
                                        onPlayChannel = ::handleChannelClick,
                                        onLoadMore = { viewModel.loadMoreChannels() },
                                        onSyncRequest = { viewModel.syncCurrentProfile() },
                                        topContentFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget,
                                        isSearchVisible = isInlineSearchOpen,
                                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                        onCloseSearch = { isInlineSearchOpen = false },
                                        onVoiceSearchClick = { voiceSearch.launch() }
                                    )
                                }

                                HomeTab.VOD -> {
                                    val movies by viewModel.filteredMovies.collectAsStateWithLifecycle()
                                    val favoriteMovies by viewModel.favoriteMovies.collectAsStateWithLifecycle()
                                    val recentMovies by viewModel.recentMovies.collectAsStateWithLifecycle()
                                    val totalMoviesCount by viewModel.totalMoviesCount.collectAsStateWithLifecycle()
                                    val vodScrollAnchor by viewModel.vodScrollAnchor.collectAsStateWithLifecycle()
                                    val vodFilterResetToken by viewModel.vodFilterResetToken.collectAsStateWithLifecycle()
                                    val heroTmdbCache by viewModel.heroTmdbCache.collectAsStateWithLifecycle()
                                    VodTab(
                                        movies = movies,
                                        favoriteMovies = favoriteMovies,
                                        totalCount = totalMoviesCount,
                                        selectedCategory = selectedCategory,
                                        favoritesOnly = favoritesOnly,
                                        searchQuery = searchQuery,
                                        profileName = activeProfile?.name,
                                        filterState = catalogFilterState,
                                        scrollAnchor = vodScrollAnchor,
                                        filterResetToken = vodFilterResetToken,
                                        heroTmdbCache = heroTmdbCache,
                                        onRequestHeroTmdb = { viewModel.requestHeroMovieTmdb(it) },
                                        onPrefetchHeroTmdb = { viewModel.prefetchTopHeroMovies(it) },
                                        onHighlightedBackdropChange = { cinematicBackdropFlow.value = it },
                                        onSaveScrollAnchor = { idx, off, id ->
                                            viewModel.saveVodScrollAnchor(idx, off, id)
                                        },
                                        onSelectAll = {
                                            viewModel.setFavoritesOnly(false)
                                            viewModel.selectCategory("Tutti")
                                        },
                                        onSelectFavorites = { viewModel.setFavoritesOnly(true) },
                                        onOpenCategories = {
                                            isInlineSearchOpen = false
                                            viewModel.openCategoryPicker()
                                            focusContentAndCollapseSidebar()
                                        },
                                        onSwitchProfile = onSwitchProfile,
                                        onOpenSearch = { isInlineSearchOpen = true },
                                        onClearSearch = { viewModel.setSearchQuery("") },
                                        onSelectSortOrder = { viewModel.setCatalogSortOrder(it) },
                                        onSelectYearFilter = { viewModel.setCatalogYearFilter(it) },
                                        onSelectRatingFilter = { viewModel.setCatalogRatingFilter(it) },
                                        onResetFilters = { viewModel.resetCatalogFilters() },
                                        onToggleFavorite = { viewModel.toggleVodFavorite(it) },
                                        onOpenMovie = { movie: VodMovie -> onOpenVodDetail(movie.streamId) },
                                        onLoadMore = { viewModel.loadMoreMovies() },
                                        onSyncRequest = { viewModel.syncCurrentProfile() },
                                        recentMovies = recentMovies,
                                        onResumeHistory = ::handleResumeHistory,
                                        topContentFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget,
                                        isSearchVisible = isInlineSearchOpen,
                                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                        onCloseSearch = { isInlineSearchOpen = false },
                                        onVoiceSearchClick = { voiceSearch.launch() }
                                    )
                                }

                                HomeTab.SERIES -> {
                                    val series by viewModel.filteredSeries.collectAsStateWithLifecycle()
                                    val favoriteSeries by viewModel.favoriteSeries.collectAsStateWithLifecycle()
                                    val recentSeriesEpisodes by viewModel.recentSeriesEpisodes.collectAsStateWithLifecycle()
                                    val totalSeriesCount by viewModel.totalSeriesCount.collectAsStateWithLifecycle()
                                    val seriesScrollAnchor by viewModel.seriesScrollAnchor.collectAsStateWithLifecycle()
                                    val seriesFilterResetToken by viewModel.seriesFilterResetToken.collectAsStateWithLifecycle()
                                    val heroTmdbCache by viewModel.heroTmdbCache.collectAsStateWithLifecycle()
                                    SeriesTab(
                                        seriesList = series,
                                        favoriteSeries = favoriteSeries,
                                        totalCount = totalSeriesCount,
                                        selectedCategory = selectedCategory,
                                        favoritesOnly = favoritesOnly,
                                        searchQuery = searchQuery,
                                        profileName = activeProfile?.name,
                                        filterState = catalogFilterState,
                                        scrollAnchor = seriesScrollAnchor,
                                        filterResetToken = seriesFilterResetToken,
                                        heroTmdbCache = heroTmdbCache,
                                        onRequestHeroTmdb = { viewModel.requestHeroSeriesTmdb(it) },
                                        onPrefetchHeroTmdb = { viewModel.prefetchTopHeroSeries(it) },
                                        onHighlightedBackdropChange = { cinematicBackdropFlow.value = it },
                                        onSaveScrollAnchor = { idx, off, id ->
                                            viewModel.saveSeriesScrollAnchor(idx, off, id)
                                        },
                                        onSelectAll = {
                                            viewModel.setFavoritesOnly(false)
                                            viewModel.selectCategory("Tutti")
                                        },
                                        onSelectFavorites = { viewModel.setFavoritesOnly(true) },
                                        onOpenCategories = {
                                            isInlineSearchOpen = false
                                            viewModel.openCategoryPicker()
                                            focusContentAndCollapseSidebar()
                                        },
                                        onSwitchProfile = onSwitchProfile,
                                        onOpenSearch = { isInlineSearchOpen = true },
                                        onClearSearch = { viewModel.setSearchQuery("") },
                                        onSelectSortOrder = { viewModel.setCatalogSortOrder(it) },
                                        onSelectYearFilter = { viewModel.setCatalogYearFilter(it) },
                                        onSelectRatingFilter = { viewModel.setCatalogRatingFilter(it) },
                                        onResetFilters = { viewModel.resetCatalogFilters() },
                                        onToggleFavorite = { viewModel.toggleSeriesFavorite(it) },
                                        onOpenSeries = { tvSeries: TvSeries -> onOpenSeriesDetail(tvSeries.seriesId) },
                                        onLoadMore = { viewModel.loadMoreSeries() },
                                        onSyncRequest = { viewModel.syncCurrentProfile() },
                                        recentEpisodes = recentSeriesEpisodes,
                                        onResumeHistory = ::handleResumeHistory,
                                        topContentFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget,
                                        isSearchVisible = isInlineSearchOpen,
                                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                        onCloseSearch = { isInlineSearchOpen = false },
                                        onVoiceSearchClick = { voiceSearch.launch() }
                                    )
                                }

                                HomeTab.DISCOVER -> {
                                    val onlineUiState by viewModel.onlineUiState.collectAsStateWithLifecycle()
                                    val onlineMediaFilter by viewModel.onlineMediaFilter.collectAsStateWithLifecycle()
                                    val onlineDiscoverFilters by viewModel.onlineDiscoverFilters.collectAsStateWithLifecycle()
                                    val onlineMovieGenres by viewModel.onlineMovieGenres.collectAsStateWithLifecycle()
                                    val onlineTvGenres by viewModel.onlineTvGenres.collectAsStateWithLifecycle()
                                    val archiveCategory by viewModel.archiveCategoryFilter.collectAsStateWithLifecycle()
                                    val personalServers by viewModel.personalServers.collectAsStateWithLifecycle()
                                    val watchlistItems by viewModel.watchlistItems.collectAsStateWithLifecycle()
                                    val watchlistKeys by viewModel.watchlistKeys.collectAsStateWithLifecycle()
                                    val activeGenres = if (onlineMediaFilter == com.example.domain.model.OnlineMediaFilter.SERIES) {
                                        onlineTvGenres
                                    } else {
                                        onlineMovieGenres
                                    }
                                    OnlineDiscoverTab(
                                        uiState = onlineUiState,
                                        selectedFilter = onlineMediaFilter,
                                        discoverFilters = onlineDiscoverFilters,
                                        availableGenres = activeGenres,
                                        archiveCategory = archiveCategory,
                                        personalServers = personalServers,
                                        watchlistItems = watchlistItems,
                                        watchlistKeys = watchlistKeys,
                                        onSelectFilter = { viewModel.selectOnlineMediaFilter(it) },
                                        onSelectGenre = { viewModel.setOnlineGenreFilter(it) },
                                        onSelectYear = { viewModel.setOnlineYearFilter(it) },
                                        onSelectSort = { viewModel.setOnlineSortOption(it) },
                                        onSelectPerson = { viewModel.selectOnlinePersonForFilmography(it) },
                                        onClearDiscoverFilters = { viewModel.clearOnlineDiscoverFilters() },
                                        onSelectArchiveCategory = { viewModel.selectArchiveCategoryFilter(it) },
                                        onRefresh = { viewModel.refreshOnlineDiscover() },
                                        onToggleWatchlist = { viewModel.toggleOnlineWatchlist(it) },
                                        onLoadDetailsAndMatch = { item -> viewModel.loadOnlineTitleDetails(item) },
                                        onResolveArchiveStream = { item -> viewModel.resolveArchiveStream(item) },
                                        onPlayArchiveStream = { item, streamInfo ->
                                            onLaunchPlayer(
                                                ActiveMediaDescriptor(
                                                    profileId = activeProfile?.id ?: 0L,
                                                    contentType = com.example.domain.model.MediaContentType.VOD,
                                                    contentId = "archive_${item.identifier}",
                                                    title = item.title,
                                                    subtitle = "Internet Archive • ${item.collectionLabel}",
                                                    streamUrl = streamInfo.streamUrl,
                                                    posterUrl = item.posterUrl,
                                                    backdropUrl = item.posterUrl,
                                                    overview = item.description,
                                                    releaseYear = item.year,
                                                    categoryName = item.collectionLabel
                                                )
                                            )
                                        },
                                        onTestPersonalServer = { cfg -> viewModel.testPersonalMediaServer(cfg) },
                                        onSavePersonalServer = { cfg -> viewModel.savePersonalMediaServer(cfg) },
                                        onDeletePersonalServer = { id -> viewModel.deletePersonalMediaServer(id) },
                                        onTogglePersonalServer = { id -> viewModel.togglePersonalMediaServer(id) },
                                        onResolvePersonalMovieUrl = { item -> viewModel.resolvePersonalMediaStreamUrl(item) },
                                        onLoadPersonalSeriesEpisodes = { item -> viewModel.loadPersonalSeriesEpisodes(item) },
                                        onPlayPersonalMovie = { item, streamUrl ->
                                            onLaunchPlayer(
                                                ActiveMediaDescriptor(
                                                    profileId = activeProfile?.id ?: 0L,
                                                    contentType = com.example.domain.model.MediaContentType.VOD,
                                                    contentId = "pms_${item.uniqueKey}",
                                                    title = item.title,
                                                    subtitle = "${item.serverType.label} • ${item.serverName}",
                                                    streamUrl = streamUrl,
                                                    posterUrl = item.posterUrl,
                                                    backdropUrl = item.backdropUrl.ifBlank { item.posterUrl },
                                                    overview = item.overview,
                                                    releaseYear = item.releaseYear,
                                                    categoryName = item.serverName
                                                )
                                            )
                                        },
                                        onPlayPersonalEpisode = { seriesItem, episode ->
                                            val badge = "S${episode.seasonNumber}E${episode.episodeNumber}"
                                            onLaunchPlayer(
                                                ActiveMediaDescriptor(
                                                    profileId = activeProfile?.id ?: 0L,
                                                    contentType = com.example.domain.model.MediaContentType.EPISODE,
                                                    contentId = "pms_ep_${seriesItem.serverId}_${episode.id}",
                                                    parentSeriesId = "pms_${seriesItem.uniqueKey}",
                                                    title = "${seriesItem.title} — $badge ${episode.title}",
                                                    subtitle = "${seriesItem.serverType.label} • ${seriesItem.serverName}",
                                                    streamUrl = episode.streamUrl,
                                                    posterUrl = episode.thumbnailUrl.ifBlank { seriesItem.posterUrl },
                                                    backdropUrl = seriesItem.backdropUrl.ifBlank { episode.thumbnailUrl },
                                                    overview = episode.overview.ifBlank { seriesItem.overview },
                                                    releaseYear = seriesItem.releaseYear,
                                                    episodeBadge = badge,
                                                    seriesTitle = seriesItem.title,
                                                    categoryName = seriesItem.serverName
                                                )
                                            )
                                        },
                                        onOpenVodDetail = onOpenVodDetail,
                                        onOpenSeriesDetail = onOpenSeriesDetail,
                                        onSearchInLocalCatalog = { title, isMovie ->
                                            viewModel.searchTitleInLocalCatalog(title, isMovie)
                                        },
                                        onOpenSettings = onOpenSettings,
                                        topContentFocusRequester = stageFocusRequester,
                                        upFocusRequester = utilityBarFocusRequester,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }

                                HomeTab.EPG -> {
                                    val epgChannels by viewModel.epgTabChannels.collectAsStateWithLifecycle()
                                    val epgLiveCategories by viewModel.liveCategories.collectAsStateWithLifecycle()
                                    val epgProgramsByChannel by viewModel.epgProgramsByChannel.collectAsStateWithLifecycle()
                                    val nowNextEpg by viewModel.nowNextEpg.collectAsStateWithLifecycle()
                                    val epgSelectedCategory by viewModel.epgSelectedCategory.collectAsStateWithLifecycle()
                                    val filteredEpgChannels = remember(epgChannels, nowNextEpg, searchQuery) {
                                        val q = searchQuery.trim()
                                        if (q.isBlank()) {
                                            epgChannels
                                        } else {
                                            epgChannels.filter { ch ->
                                                val epg = nowNextEpg[ch.epgChannelId.lowercase()]
                                                ch.name.contains(q, ignoreCase = true) ||
                                                    ch.categoryName.contains(q, ignoreCase = true) ||
                                                    (epg?.now?.title?.contains(q, ignoreCase = true) == true) ||
                                                    (epg?.next?.title?.contains(q, ignoreCase = true) == true)
                                            }
                                        }
                                    }
                                    EpgGuideTab(
                                        channels = filteredEpgChannels,
                                        availableCategories = epgLiveCategories,
                                        epgProgramsByChannel = epgProgramsByChannel,
                                        nowNextEpg = nowNextEpg,
                                        selectedCategory = epgSelectedCategory,
                                        searchQuery = searchQuery,
                                        isSearchVisible = isInlineSearchOpen,
                                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                        onOpenSearch = { isInlineSearchOpen = true },
                                        onCloseSearch = { isInlineSearchOpen = false },
                                        onClearSearch = { viewModel.setSearchQuery("") },
                                        onVoiceSearchClick = { voiceSearch.launch() },
                                        onSelectCategory = { viewModel.selectEpgCategory(it) },
                                        onPlayChannel = ::handleChannelClick,
                                        onSyncEpg = { viewModel.syncEpgManual() },
                                        topContentFocusRequester = stageFocusRequester,
                                        upFocusRequester = FocusRequester.Default,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }

                                HomeTab.FAVORITES -> {
                                    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
                                    val favoriteMovies by viewModel.favoriteMovies.collectAsStateWithLifecycle()
                                    val favoriteSeries by viewModel.favoriteSeries.collectAsStateWithLifecycle()
                                    val heroTmdbCache by viewModel.heroTmdbCache.collectAsStateWithLifecycle()
                                    val q = searchQuery.trim()
                                    val filteredFavChannels = remember(favoriteChannels, q) {
                                        if (q.isBlank()) favoriteChannels else favoriteChannels.filter {
                                            it.name.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true)
                                        }
                                    }
                                    val filteredFavMovies = remember(favoriteMovies, q) {
                                        if (q.isBlank()) favoriteMovies else favoriteMovies.filter {
                                            it.title.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true)
                                        }
                                    }
                                    val filteredFavSeries = remember(favoriteSeries, q) {
                                        if (q.isBlank()) favoriteSeries else favoriteSeries.filter {
                                            it.title.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true)
                                        }
                                    }
                                    FavoritesTab(
                                        favoriteChannels = filteredFavChannels,
                                        favoriteMovies = filteredFavMovies,
                                        favoriteSeries = filteredFavSeries,
                                        profileName = activeProfile?.name,
                                        onPlayChannel = ::handleChannelClick,
                                        onOpenMovie = { onOpenVodDetail(it.streamId) },
                                        onOpenSeries = { onOpenSeriesDetail(it.seriesId) },
                                        onToggleChannelFavorite = { viewModel.toggleChannelFavorite(it) },
                                        onToggleMovieFavorite = { viewModel.toggleVodFavorite(it) },
                                        onToggleSeriesFavorite = { viewModel.toggleSeriesFavorite(it) },
                                        heroTmdbCache = heroTmdbCache,
                                        onRequestHeroMovieTmdb = { viewModel.requestHeroMovieTmdb(it) },
                                        onRequestHeroSeriesTmdb = { viewModel.requestHeroSeriesTmdb(it) },
                                        topContentFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }

                                HomeTab.RECENTS -> {
                                    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
                                    val q = searchQuery.trim()
                                    val filteredHistory = remember(watchHistory, q) {
                                        if (q.isBlank()) watchHistory else watchHistory.filter {
                                            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
                                        }
                                    }
                                    RecentsTab(
                                        watchHistory = filteredHistory,
                                        onResumeHistory = ::handleResumeHistory,
                                        onRemoveHistoryItem = { viewModel.removeWatchHistoryItem(it) },
                                        topContentFocusRequester = stageFocusRequester,
                                        leftFocusRequester = leftRailTarget
                                    )
                                }
                            }
                        }
                    }
                }

                // Portrait Mobile: Signature Floating Translucent Liquid Glass Bottom Capsule Bar
                // overlaid smoothly above a subtle bottom vignette fade (content glides right behind it!)
                if (!useSidebar) {
                    val trDock = com.example.ui.i18n.aetherStrings()
                    val mobileDockItems = remember(currentTab, isMobileSidebarOpen, trDock) {
                        listOf(
                            AetherFloatingNavItem(
                                id = HomeTab.HOME.name,
                                label = trDock.navHome,
                                icon = AetherIcons.home(currentTab == HomeTab.HOME || currentTab == HomeTab.VOD || currentTab == HomeTab.SERIES),
                                selected = currentTab == HomeTab.HOME || currentTab == HomeTab.VOD || currentTab == HomeTab.SERIES,
                                onClick = {
                                    isInlineSearchOpen = false
                                    viewModel.selectTab(HomeTab.HOME)
                                }
                            ),
                            AetherFloatingNavItem(
                                id = HomeTab.LIVE.name,
                                label = trDock.navLive,
                                icon = AetherIcons.liveTv(currentTab == HomeTab.LIVE || currentTab == HomeTab.EPG),
                                selected = currentTab == HomeTab.LIVE || currentTab == HomeTab.EPG,
                                onClick = {
                                    isInlineSearchOpen = false
                                    viewModel.selectTab(HomeTab.LIVE)
                                }
                            ),
                            AetherFloatingNavItem(
                                id = HomeTab.DISCOVER.name,
                                label = trDock.search,
                                icon = AetherIcons.search,
                                selected = currentTab == HomeTab.DISCOVER,
                                onClick = {
                                    isInlineSearchOpen = false
                                    viewModel.selectTab(HomeTab.DISCOVER)
                                }
                            ),
                            AetherFloatingNavItem(
                                id = HomeTab.FAVORITES.name,
                                label = trDock.navFavorites,
                                icon = AetherIcons.bookmark(currentTab == HomeTab.FAVORITES || currentTab == HomeTab.RECENTS),
                                selected = currentTab == HomeTab.FAVORITES || currentTab == HomeTab.RECENTS,
                                onClick = {
                                    isInlineSearchOpen = false
                                    viewModel.selectTab(HomeTab.FAVORITES)
                                }
                            ),
                            AetherFloatingNavItem(
                                id = "MORE",
                                label = trDock.settings,
                                icon = AetherIcons.moreHorizontal,
                                selected = isMobileSidebarOpen,
                                onClick = {
                                    isInlineSearchOpen = false
                                    isMobileSidebarOpen = !isMobileSidebarOpen
                                }
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        AetherVoid.copy(alpha = 0.72f),
                                        AetherVoid.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    ) {
                        AetherFloatingNavBar(
                            items = mobileDockItems,
                            showSelectedLabel = false
                        )
                    }
                }
            }
        }

        // TV & Wide Tablet: Seamless edge-to-edge full-screen backdrop scrim + frameless lateral sidebar
        // Rendered OUTSIDE Scaffold/overscanPadding so the expanded menu backdrop fills 100% of the display
        // with zero visible frame, inset border, or boxed outline.
        if (useSidebar) {
            val lateralScrimBrush = remember {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to AetherVoid.copy(alpha = 0.95f),
                        0.22f to AetherVoid.copy(alpha = 0.88f),
                        0.46f to AetherVoid.copy(alpha = 0.64f),
                        0.78f to AetherVoid.copy(alpha = 0.42f),
                        1.0f to AetherVoid.copy(alpha = 0.34f)
                    )
                )
            }
            AnimatedVisibility(
                visible = isSidebarExpanded,
                enter = fadeIn(tween(durationMillis = 150, easing = smoothEase)),
                exit = fadeOut(tween(durationMillis = 120, easing = smoothEase)),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(5f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(lateralScrimBrush)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { focusContentAndCollapseSidebar() }
                        )
                        .testTag("lateral_sidebar_scrim")
                )
            }

            HomeSidebarMenu(
                expanded = isSidebarExpanded,
                currentTab = currentTab,
                activeProfileName = activeProfile?.name,
                isSyncing = isSyncing,
                onSelectTab = { tab ->
                    isInlineSearchOpen = false
                    viewModel.selectTab(tab)
                },
                onEnterContent = { focusContentAndCollapseSidebar() },
                onSwitchProfile = onSwitchProfile,
                onOpenSettings = onOpenSettings,
                onSync = { viewModel.syncCurrentProfile() },
                onSidebarFocusChange = { focused ->
                    rawSidebarFocused = focused
                    if (!focused) {
                        isTouchSidebarExpanded = false
                    }
                },
                sidebarFocusRequester = sidebarFocusRequester,
                contentFocusRequester = tabContentFocusRequester,
                allowFocus = !isTransitioningToContent,
                activeViewerProfile = activeViewerProfile,
                onSwitchViewerProfile = onSwitchViewerProfile,
                onExpandCollapsedTouch = if (!isTv) {
                    { isTouchSidebarExpanded = true }
                } else null,
                safeContentPadding = if (isTv) overscanPadding else safeDrawingInsets,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .zIndex(10f)
            )
        } else {
            // Portrait mobile edge-to-edge full-screen sidebar drawer overlay
            BackHandler(enabled = isMobileSidebarOpen) {
                isMobileSidebarOpen = false
            }

            AnimatedVisibility(
                visible = isMobileSidebarOpen,
                enter = fadeIn(tween(170, easing = smoothEase)),
                exit = fadeOut(tween(140, easing = smoothEase))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(5f)
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to AetherVoid.copy(alpha = 0.96f),
                                    0.60f to AetherVoid.copy(alpha = 0.84f),
                                    1.0f to AetherVoid.copy(alpha = 0.48f)
                                )
                            )
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { isMobileSidebarOpen = false }
                        )
                        .testTag("mobile_sidebar_scrim")
                )
            }

            AnimatedVisibility(
                visible = isMobileSidebarOpen,
                enter = slideInHorizontally(tween(220, easing = smoothEase)) { -it } + fadeIn(tween(170)),
                exit = slideOutHorizontally(tween(180, easing = smoothEase)) { -it } + fadeOut(tween(130)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .zIndex(10f)
            ) {
                Box(modifier = Modifier.fillMaxHeight()) {
                    HomeSidebarMenu(
                        expanded = true,
                        currentTab = currentTab,
                        activeProfileName = activeProfile?.name,
                        isSyncing = isSyncing,
                        onSelectTab = { tab ->
                            isInlineSearchOpen = false
                            isMobileSidebarOpen = false
                            viewModel.selectTab(tab)
                        },
                        onEnterContent = { isMobileSidebarOpen = false },
                        onSwitchProfile = {
                            isMobileSidebarOpen = false
                            onSwitchProfile()
                        },
                        onOpenSettings = {
                            isMobileSidebarOpen = false
                            onOpenSettings()
                        },
                        onSync = {
                            isMobileSidebarOpen = false
                            viewModel.syncCurrentProfile()
                        },
                        onSidebarFocusChange = {},
                        sidebarFocusRequester = sidebarFocusRequester,
                        contentFocusRequester = tabContentFocusRequester,
                        allowFocus = true,
                        activeViewerProfile = activeViewerProfile,
                        onSwitchViewerProfile = {
                            isMobileSidebarOpen = false
                            onSwitchViewerProfile()
                        },
                        safeContentPadding = safeDrawingInsets,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("mobile_lateral_sidebar")
                    )
                }
            }
        }
    }

    availableUpdate?.let { updateInfo ->
        AppUpdateDialog(
            info = updateInfo,
            installState = updateInstallState,
            onDismiss = { viewModel.dismissUpdateBanner() },
            onIgnoreVersion = { viewModel.acknowledgeAndDismissUpdate(updateInfo) },
            onUpdateNow = { viewModel.startDirectUpdateInstall(updateInfo) },
            onOpenUnknownSources = { AppUpdateInstaller.openUnknownSourcesSettings(context) },
            onOpenExternalFallback = {
                AppUpdateChecker.openUpdateLink(context, updateInfo.updateUrl)
                viewModel.acknowledgeAndDismissUpdate(updateInfo)
            },
            onCancelDownload = { viewModel.cancelDirectUpdateInstall() }
        )
    }

    pendingCategoryUnlock?.let { category ->
        PinDialog(
            title = "Categoria Protetta",
            subtitle = "Inserisci il PIN per accedere a \"$category\"",
            errorMessage = pinError,
            onDismiss = { pendingCategoryUnlock = null },
            onConfirm = { entered ->
                scope.launch {
                    if (viewModel.verifyAndUnlockCategory(category, entered)) {
                        pendingCategoryUnlock = null
                        viewModel.openCategory(category)
                        focusContentAndCollapseSidebar()
                    } else {
                        pinError = "PIN non corretto"
                    }
                }
            }
        )
    }

    pendingChannelUnlock?.let { ch ->
        PinDialog(
            title = "Canale Protetto",
            subtitle = "Inserisci il PIN per riprodurre \"${ch.name}\"",
            errorMessage = pinError,
            onDismiss = { pendingChannelUnlock = null },
            onConfirm = { entered ->
                scope.launch {
                    if (viewModel.verifyPin(entered)) {
                        pendingChannelUnlock = null
                        playChannelNow(ch)
                    } else {
                        pinError = "PIN non corretto"
                    }
                }
            }
        )
    }
}

@Composable
private fun CompactMobileHeaderBar(
    activeProfileName: String?,
    activeViewerProfile: ViewerProfile,
    isSyncing: Boolean,
    onSwitchViewerProfile: () -> Unit,
    onSwitchProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val barShape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(barShape)
            .background(AetherNight.copy(alpha = 0.90f), barShape)
            .border(1.dp, AetherGlassBorderSubtle, barShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Frameless Aether brand symbol (no circular container)
        Image(
            painter = painterResource(id = R.drawable.ic_aether_logo_symbol),
            contentDescription = "Logo Aether",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(32.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Aether",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AetherWhite,
                maxLines = 1
            )
            if (!activeProfileName.isNullOrBlank()) {
                Text(
                    text = activeProfileName,
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherTeal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        AetherTvIconButton(
            onClick = onOpenSearch,
            containerColor = Color.Transparent,
            modifier = Modifier.testTag("mobile_search_button")
        ) {
            Icon(
                imageVector = AetherIcons.search,
                contentDescription = "Cerca",
                modifier = Modifier.size(20.dp)
            )
        }

        AetherTvIconButton(
            onClick = onSwitchViewerProfile,
            containerColor = Color.Transparent,
            modifier = Modifier.testTag("switch_viewer_profile_button")
        ) {
            ViewerAvatarBadge(
                profile = activeViewerProfile,
                size = 28.dp
            )
        }

        AetherTvIconButton(
            onClick = onSwitchProfile,
            containerColor = Color.Transparent,
            modifier = Modifier.testTag("switch_profile_button")
        ) {
            Icon(
                imageVector = AetherIcons.profile,
                contentDescription = "Cambia playlist",
                modifier = Modifier.size(20.dp)
            )
        }

        AetherTvIconButton(
            onClick = onSync,
            enabled = !isSyncing,
            containerColor = Color.Transparent,
            modifier = Modifier.testTag("home_sync_button")
        ) {
            if (isSyncing) {
                AetherCircularWavyProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AetherTeal,
                    trackColor = AetherTeal.copy(alpha = 0.20f),
                    strokeWidth = 2.2.dp,
                    amplitude = 1.1.dp,
                    waveCount = 6
                )
            } else {
                Icon(
                    imageVector = AetherIcons.sync,
                    contentDescription = "Sincronizza",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AetherTvIconButton(
            onClick = onOpenSettings,
            containerColor = Color.Transparent,
            modifier = Modifier.testTag("home_settings_button")
        ) {
            Icon(
                imageVector = AetherIcons.settings(false),
                contentDescription = "Impostazioni",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CinematicBackdropHost(
    backdropUrlFlow: StateFlow<String>,
    modifier: Modifier = Modifier
) {
    val backdropUrl by backdropUrlFlow.collectAsStateWithLifecycle()
    CinematicBackdropLayer(
        backdropUrl = backdropUrl,
        modifier = modifier
    )
}

