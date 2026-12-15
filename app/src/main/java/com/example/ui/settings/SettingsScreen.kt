package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AetherApplication
import com.example.BuildConfig
import com.example.domain.model.BufferPreset
import com.example.domain.model.ExternalPlayerOption
import com.example.domain.model.VideoAspectMode
import com.example.domain.model.ViewerProfile
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherIcons
import com.example.ui.profiles.ViewerAvatarBadge
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvCheckboxRow
import com.example.ui.components.AetherTvFilterChip
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.AetherTvSwitchRow
import com.example.ui.components.AetherTvTextField
import com.example.ui.components.GlassCard
import com.example.ui.components.PinDialog
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.i18n.AetherLanguage
import com.example.ui.i18n.AetherStrings
import com.example.ui.i18n.aetherStrings
import com.example.ui.theme.AetherAccent
import com.example.ui.theme.AetherError
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherOnAccent
import com.example.ui.theme.AetherPillFocusedBg
import com.example.ui.theme.AetherPillFocusedInk
import com.example.ui.theme.AetherSuccess
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherAuroraBackground
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherGlass
import com.example.update.AppUpdateCheckState
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateInstallState
import com.example.update.AppUpdateInstaller
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenViewerProfiles: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as? AetherApplication
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeViewerProfile by (app?.preferences?.activeViewerProfileFlow ?: kotlinx.coroutines.flow.flowOf(ViewerProfile.createDefault()))
        .collectAsStateWithLifecycle(initialValue = ViewerProfile.createDefault())
    val viewerProfiles by (app?.preferences?.viewerProfilesFlow ?: kotlinx.coroutines.flow.flowOf(listOf(ViewerProfile.createDefault())))
        .collectAsStateWithLifecycle(initialValue = listOf(ViewerProfile.createDefault()))
    val categories by viewModel.availableCategories.collectAsStateWithLifecycle()
    val isSyncRunning by viewModel.isAutoSyncRunning.collectAsStateWithLifecycle()
    val syncFeedback by viewModel.syncFeedback.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val installState by viewModel.installState.collectAsStateWithLifecycle()
    val tmdbCacheCount by viewModel.tmdbCacheCount.collectAsStateWithLifecycle()
    val tmdbFeedback by viewModel.tmdbFeedback.collectAsStateWithLifecycle()
    val appCacheSizeBytes by viewModel.appCacheSizeBytes.collectAsStateWithLifecycle()
    val isClearingCache by viewModel.isClearingCache.collectAsStateWithLifecycle()
    val cacheFeedback by viewModel.cacheFeedback.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    var webSyncFeedback by remember { mutableStateOf<String?>(null) }
    var showWebSyncCode by remember { mutableStateOf(false) }
    val overscanPadding = rememberTvOverscanPadding()

    var canInstallUnknownApps by remember {
        mutableStateOf(AppUpdateInstaller.canRequestPackageInstalls(context))
    }
    LifecycleResumeEffect(Unit) {
        canInstallUnknownApps = AppUpdateInstaller.canRequestPackageInstalls(context)
        if (canInstallUnknownApps && installState is AppUpdateInstallState.PermissionRequired) {
            viewModel.resetInstallState()
        }
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        viewModel.refreshTmdbCacheCount()
        viewModel.refreshAppCacheSize()
    }

    var userAgentText by remember { mutableStateOf(settings.defaultUserAgent) }
    LaunchedEffect(settings.defaultUserAgent) {
        userAgentText = settings.defaultUserAgent
    }

    val tr = aetherStrings()
    val selectedLanguage = remember(settings.appLanguageTag) {
        AetherLanguage.fromTag(settings.appLanguageTag)
    }
    val systemLanguageName = remember { AetherLanguage.systemDisplayName() }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showVerifyToRemovePin by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    val dateTimeFormatter = remember(tr.language) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", tr.language.toJavaLocale())
    }

    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .aetherAuroraBackground()
            .padding(overscanPadding)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    val movedLeft = runCatching { focusManager.moveFocus(FocusDirection.Left) }.getOrDefault(false)
                    if (!movedLeft) {
                        onBack()
                    }
                    true
                } else {
                    false
                }
            },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 14.dp)
                ) {
                    AetherTvIconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(AetherIcons.back, contentDescription = tr.back)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = tr.settings,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Viewer Profiles ("Chi sta guardando?") Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ViewerAvatarBadge(
                            profile = activeViewerProfile,
                            size = 54.dp,
                            showLockIndicator = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeViewerProfile.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${viewerProfiles.size} ${if (viewerProfiles.size == 1) tr.activeProfileSingular else tr.activeProfilesPlural} · ${tr.tapToSwitchOrManage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherTextSecondary
                            )
                        }
                        AetherTvButton(
                            onClick = onOpenViewerProfiles,
                            modifier = Modifier.testTag("settings_manage_viewer_profiles_button")
                        ) {
                            Text(tr.profiles, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // App UI Language Card (System Language FIRST + 42 world languages)
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_language_card"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SettingsSectionIconBadge(icon = AetherIcons.discover(false))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.languageSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (selectedLanguage == AetherLanguage.SYSTEM) {
                                    "${tr.systemLanguageOption} · $systemLanguageName"
                                } else {
                                    selectedLanguage.nativeName
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = AetherTeal
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tr.languageSectionSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherTextSecondary
                            )
                        }
                        AetherTvButton(
                            onClick = { showLanguageDialog = true },
                            modifier = Modifier.testTag("settings_language_button")
                        ) {
                            Text(tr.chooseLanguage, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Decoupled Standalone Aether Web Link & Android Sync Card
                val syncCode = remember(activeProfile) {
                    activeProfile?.let { com.example.web.AetherWebSyncCodec.encode(it) }
                }
                val directSyncUrl = remember(activeProfile) {
                    com.example.web.AetherWebSyncCodec.buildDirectSyncUrl(activeProfile)
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_aether_web_card"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                SettingsSectionIconBadge(icon = AetherIcons.networkPulse)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = tr.webCompanionTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AetherTealSubtle)
                                    .border(1.dp, AetherTeal.copy(alpha = 0.65f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = tr.webCompanionOnline,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AetherTeal
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = tr.webCompanionSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherTextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AetherTealSubtle)
                                .border(1.dp, AetherTeal.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr.webCompanionHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = com.example.web.AetherWebSyncCodec.AETHER_WEB_URL,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AetherTeal,
                                modifier = Modifier.testTag("settings_aether_web_url")
                            )
                            activeProfile?.let { prof ->
                                Text(
                                    text = "Playlist attiva: ${prof.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AetherTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AetherTvButton(
                                onClick = {
                                    val copied = runCatching {
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        cm?.setPrimaryClip(
                                            android.content.ClipData.newPlainText(
                                                "Aether Web",
                                                directSyncUrl
                                            )
                                        )
                                        true
                                    }.getOrDefault(false)
                                    webSyncFeedback = if (copied) {
                                        if (syncCode != null) {
                                            "Link collegato con la tua playlist copiato negli appunti."
                                        } else {
                                            "Link di Aether Web copiato negli appunti."
                                        }
                                    } else {
                                        "Impossibile copiare negli appunti su questo dispositivo."
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_aether_web_copy_link")
                            ) {
                                Text(
                                    text = if (syncCode != null) "Copia link collegato" else "Copia link Web",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            AetherTvButton(
                                onClick = {
                                    val opened = runCatching {
                                        val intent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(directSyncUrl)
                                        ).apply {
                                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                        true
                                    }.getOrDefault(false)
                                    if (!opened) {
                                        showWebSyncCode = true
                                        webSyncFeedback = "Apri ${com.example.web.AetherWebSyncCodec.AETHER_WEB_URL} nel browser del PC, tablet o smartphone."
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_aether_web_open")
                            ) {
                                Text("Apri nel browser", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        if (syncCode != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            AetherTvOutlinedButton(
                                onClick = { showWebSyncCode = !showWebSyncCode },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_aether_web_toggle_code")
                            ) {
                                Text(
                                    text = if (showWebSyncCode) "Nascondi codice di collegamento" else "Mostra codice di collegamento per Aether Web",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (showWebSyncCode && syncCode != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AetherGlassPanel.copy(alpha = 0.72f))
                                    .border(1.dp, AetherGlassBorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Incolla questo codice in Aether Web → Collega da Android:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AetherTextSecondary
                                )
                                Text(
                                    text = syncCode,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.testTag("settings_aether_web_sync_code")
                                )
                            }
                        }

                        webSyncFeedback?.let { feedback ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = feedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherTeal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Automatic Playlist & EPG Sync Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsSectionIconBadge(icon = AetherIcons.sync)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tr.autoSyncTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        AetherTvSwitchRow(
                            title = tr.autoSyncStartup,
                            subtitle = tr.autoSyncStartupSub,
                            checked = settings.autoSyncOnStartup,
                            onCheckedChange = { viewModel.setAutoSyncOnStartup(it) },
                            modifier = Modifier.testTag("settings_auto_sync_row")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        AetherTvSwitchRow(
                            title = tr.autoSync6h,
                            subtitle = tr.autoSync6hSub,
                            checked = settings.autoSyncEvery6Hours,
                            onCheckedChange = { viewModel.setAutoSyncEvery6Hours(it) },
                            modifier = Modifier.testTag("settings_auto_sync_6h_row")
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        val lastSyncLabel = if (settings.lastAutoSyncAtMs > 0L) {
                            "Ultimo aggiornamento automatico: ${dateTimeFormatter.format(Date(settings.lastAutoSyncAtMs))}"
                        } else {
                            "Nessuna sincronizzazione automatica completata finora"
                        }
                        Text(
                            text = lastSyncLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )

                        if (!syncFeedback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = syncFeedback.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        AetherTvButton(
                            onClick = { viewModel.syncPlaylistAndEpgNow() },
                            enabled = !isSyncRunning,
                            modifier = Modifier.testTag("settings_sync_now_button")
                        ) {
                            if (isSyncRunning) {
                                AetherCircularWavyProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = AetherOnAccent,
                                    trackColor = AetherOnAccent.copy(alpha = 0.22f),
                                    strokeWidth = 2.2.dp,
                                    amplitude = 1.1.dp,
                                    waveCount = 6
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr.syncingNow)
                            } else {
                                Icon(AetherIcons.sync, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr.syncNow)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // In-App Update Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsSectionIconBadge(icon = AetherIcons.update)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr.appUpdateTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "${tr.installedVersionPrefix}: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        AetherTvButton(
                            onClick = { viewModel.checkForAppUpdates() },
                            enabled = updateState !is AppUpdateCheckState.Checking,
                            modifier = Modifier.testTag("settings_check_update_button")
                        ) {
                            if (updateState is AppUpdateCheckState.Checking) {
                                AetherCircularWavyProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = AetherOnAccent,
                                    trackColor = AetherOnAccent.copy(alpha = 0.22f),
                                    strokeWidth = 2.2.dp,
                                    amplitude = 1.1.dp,
                                    waveCount = 6
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr.checkingUpdates)
                            } else {
                                Icon(AetherIcons.update, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr.checkUpdates)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        // Direct Fire TV / Android System Update Permission Status & Action
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AetherGlassPanel.copy(alpha = 0.55f))
                                .border(
                                    width = 1.dp,
                                    color = if (canInstallUnknownApps) AetherSuccess.copy(alpha = 0.45f) else AetherGlassBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (canInstallUnknownApps) AetherIcons.shieldVerified else AetherIcons.update,
                                    contentDescription = null,
                                    tint = if (canInstallUnknownApps) AetherSuccess else AetherTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (canInstallUnknownApps) {
                                        "Installazione diretta di sistema attiva"
                                    } else {
                                        "Installazione diretta (Fire TV / Android) da abilitare"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (canInstallUnknownApps) {
                                    "Gli aggiornamenti vengono scaricati in cache temporanea, installati dal sistema senza app esterne e rimossi subito per non occupare memoria."
                                } else {
                                    "Aether è registrata in Opzioni sviluppatore → Installa app sconosciute. Abilitala per aggiornare direttamente dal sistema senza Downloader o File Manager."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherTextSecondary
                            )
                            AetherTvOutlinedButton(
                                onClick = { AppUpdateInstaller.openUnknownSourcesSettings(context) },
                                modifier = Modifier.testTag("settings_unknown_sources_button")
                            ) {
                                Text(
                                    text = if (canInstallUnknownApps) "Gestisci Permesso Sistema" else "Abilita Fonti Sconosciute"
                                )
                            }
                        }

                        when (val st = updateState) {
                            is AppUpdateCheckState.UpToDate -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = AetherSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Aether è già aggiornato alla versione v${st.currentVersion}.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                }
                            }
                            is AppUpdateCheckState.Error -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = st.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AetherError
                                )
                            }
                            is AppUpdateCheckState.UpdateAvailable -> {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Nuova versione disponibile: ${st.info.latestVersionName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AetherTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            else -> Unit
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // TMDB Metadata Cache Card (API key remains active in background, hidden from Settings UI)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsSectionIconBadge(icon = AetherIcons.tmdbSpark)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Metadati TMDB (Film & Serie TV)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "Cache locale: $tmdbCacheCount elementi (TTL 7g)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AetherTeal
                                )
                            }
                        }

                        if (!tmdbFeedback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = tmdbFeedback.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = AetherTeal
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        AetherTvOutlinedButton(
                            onClick = { viewModel.clearTmdbCache() },
                            modifier = Modifier.testTag("settings_clear_tmdb_cache_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Svuota Cache")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Buffer & Network Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsSectionIconBadge(icon = AetherIcons.networkPulse)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tr.networkBufferTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BufferPreset.entries.forEach { preset ->
                                AetherTvFilterChip(
                                    selected = settings.bufferPreset == preset,
                                    onClick = { viewModel.setBufferPreset(preset) },
                                    label = preset.label
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AetherTvTextField(
                                value = userAgentText,
                                onValueChange = { userAgentText = it },
                                label = "User-Agent",
                                placeholder = "AetherIPTV/1.0 (Android; Media3)",
                                onImeSubmit = { viewModel.setDefaultUserAgent(userAgentText) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_user_agent_input")
                            )
                            AetherTvButton(
                                onClick = { viewModel.setDefaultUserAgent(userAgentText) }
                            ) {
                                Text(tr.save)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Player & External Player Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsSectionIconBadge(icon = AetherIcons.play)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tr.playerEngineTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(tr.playerEngineTitle, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tutti i motori girano direttamente dentro Aether con l'interfaccia completa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherTextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExternalPlayerOption.entries.forEach { opt ->
                                AetherTvFilterChip(
                                    selected = settings.externalPlayer == opt,
                                    onClick = { viewModel.setExternalPlayer(opt) },
                                    label = opt.label
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = settings.externalPlayer.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherTeal
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(tr.defaultAspectTitle, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoAspectMode.entries.forEach { mode ->
                                AetherTvFilterChip(
                                    selected = settings.defaultAspectMode == mode,
                                    onClick = { viewModel.setDefaultAspectMode(mode) },
                                    label = mode.label
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        AetherTvSwitchRow(
                            title = tr.backgroundPlaybackTitle,
                            subtitle = "Continua l'audio quando esci dal player",
                            checked = settings.backgroundPlaybackEnabled,
                            onCheckedChange = { viewModel.setBackgroundPlayback(it) },
                            modifier = Modifier.testTag("settings_bg_playback_row")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Parental Control Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsSectionIconBadge(icon = AetherIcons.shield)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tr.parentalControlTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (settings.hasParentalPin) {
                                "PIN attivo. Seleziona le categorie da bloccare."
                            } else {
                                "Imposta un PIN a 4 cifre per proteggere categorie e canali sensibili."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AetherTvButton(
                                onClick = {
                                    pinError = null
                                    showSetPinDialog = true
                                },
                                modifier = Modifier.testTag("settings_set_pin_button")
                            ) {
                                Icon(AetherIcons.lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (settings.hasParentalPin) "Cambia PIN" else "Imposta PIN")
                            }
                            if (settings.hasParentalPin) {
                                AetherTvOutlinedButton(
                                    onClick = {
                                        pinError = null
                                        showVerifyToRemovePin = true
                                    },
                                    modifier = Modifier.testTag("settings_remove_pin_button")
                                ) {
                                    Text("Rimuovi PIN")
                                }
                            }
                        }

                        if (settings.hasParentalPin && categories.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Categorie Bloccate",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            categories.forEach { cat ->
                                AetherTvCheckboxRow(
                                    title = cat,
                                    checked = cat in settings.lockedCategories,
                                    onCheckedChange = { viewModel.toggleCategoryLock(cat) }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Storage & App Cache Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                SettingsSectionIconBadge(icon = Icons.Rounded.DeleteSweep)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = tr.storageCacheTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AetherTealSubtle)
                                    .border(1.dp, AetherTeal.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = SettingsViewModel.formatCacheSize(appCacheSizeBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AetherTeal
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Pulisce immagini, locandine temporanee, cache TMDB e file residui per liberare spazio e mantenere l'app scattante. Profili, playlist, preferiti e cronologia non vengono eliminati.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AetherTextSecondary
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        AetherTvButton(
                            onClick = { viewModel.clearAppCache() },
                            enabled = !isClearingCache,
                            modifier = Modifier.testTag("settings_clear_app_cache_button")
                        ) {
                            if (isClearingCache) {
                                AetherCircularWavyProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = AetherOnAccent,
                                    trackColor = AetherOnAccent.copy(alpha = 0.25f),
                                    strokeWidth = 2.dp,
                                    amplitude = 1.dp,
                                    waveCount = 5
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr.clearingCache)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr.clearCacheButton)
                            }
                        }

                        cacheFeedback?.let { feedback ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = feedback,
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherTeal,
                                modifier = Modifier.testTag("settings_clear_cache_feedback")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    }

    val availableUpdate = (updateState as? AppUpdateCheckState.UpdateAvailable)?.info
    if (availableUpdate != null) {
        AppUpdateDialog(
            info = availableUpdate,
            installState = installState,
            onDismiss = { viewModel.resetUpdateState() },
            onIgnoreVersion = { viewModel.acknowledgeUpdateVersion(availableUpdate) },
            onUpdateNow = { viewModel.startDirectUpdateInstall(availableUpdate) },
            onOpenUnknownSources = { AppUpdateInstaller.openUnknownSourcesSettings(context) },
            onOpenExternalFallback = {
                AppUpdateChecker.openUpdateLink(context, availableUpdate.updateUrl)
                viewModel.acknowledgeUpdateVersion(availableUpdate)
            },
            onCancelDownload = { viewModel.cancelDirectUpdateInstall() }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            tr = tr,
            selectedLanguage = selectedLanguage,
            systemLanguageName = systemLanguageName,
            onSelect = { chosen ->
                viewModel.setAppLanguage(chosen)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showSetPinDialog) {
        PinDialog(
            title = "Imposta Nuovo PIN",
            subtitle = "Scegli un codice numerico di almeno 4 cifre",
            errorMessage = pinError,
            onDismiss = { showSetPinDialog = false },
            onConfirm = { pin ->
                viewModel.setParentalPin(pin)
                showSetPinDialog = false
            }
        )
    }

    if (showVerifyToRemovePin) {
        PinDialog(
            title = "Verifica PIN Attuale",
            subtitle = "Inserisci il PIN corrente per rimuovere il controllo parentale",
            errorMessage = pinError,
            onDismiss = { showVerifyToRemovePin = false },
            onConfirm = { entered ->
                scope.launch {
                    if (viewModel.verifyPin(entered)) {
                        viewModel.removeParentalPin()
                        showVerifyToRemovePin = false
                    } else {
                        pinError = "PIN non corretto"
                    }
                }
            }
        )
    }
}

@Composable
private fun LanguagePickerDialog(
    tr: AetherStrings,
    selectedLanguage: AetherLanguage,
    systemLanguageName: String,
    onSelect: (AetherLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .heightIn(max = 560.dp)
                .fillMaxWidth()
                .aetherGlass(shape = RoundedCornerShape(18.dp), alpha = 0.98f)
                .padding(20.dp)
                .testTag("settings_language_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SettingsSectionIconBadge(icon = AetherIcons.discover(false))
                    Column {
                        Text(
                            text = tr.languagePickerTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${AetherLanguage.entries.size - 1} · ${tr.systemLanguageOption}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AetherTextSecondary
                        )
                    }
                }
                AetherTvIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_language_dialog_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = tr.close)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("settings_language_list"),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = AetherLanguage.entries,
                    key = { it.tag }
                ) { lang ->
                    val isSelected = lang == selectedLanguage
                    val interactionSource = remember { MutableInteractionSource() }
                    val isFocused by interactionSource.collectIsFocusedAsState()
                    val rowShape = RoundedCornerShape(12.dp)
                    val bgColor = when {
                        isFocused -> AetherPillFocusedBg
                        isSelected -> AetherTeal.copy(alpha = 0.18f)
                        else -> AetherSurface.copy(alpha = 0.65f)
                    }
                    val primaryInk = if (isFocused) AetherPillFocusedInk else Color.White
                    val secondaryInk = if (isFocused) AetherPillFocusedInk.copy(alpha = 0.72f) else AetherTextSecondary

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .aetherDynamicFocusBorder(
                                focused = isFocused,
                                shape = rowShape,
                                borderWidth = 2.2.dp,
                                restingBorderColor = if (isSelected) AetherTeal.copy(alpha = 0.65f) else AetherGlassBorderSubtle
                            )
                            .background(bgColor)
                            .focusable(interactionSource = interactionSource)
                            .clickable(interactionSource = interactionSource, indication = null) {
                                onSelect(lang)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("language_option_${lang.tag}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (lang == AetherLanguage.SYSTEM) tr.systemLanguageOption else lang.nativeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected || lang == AetherLanguage.SYSTEM) FontWeight.Bold else FontWeight.SemiBold,
                                    color = primaryInk
                                )
                                if (lang == AetherLanguage.SYSTEM) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isFocused) AetherPillFocusedInk.copy(alpha = 0.14f) else AetherTeal.copy(alpha = 0.22f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = tr.languageSystemBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isFocused) AetherPillFocusedInk else AetherTeal
                                        )
                                    }
                                }
                            }
                            val subtitle = if (lang == AetherLanguage.SYSTEM) {
                                systemLanguageName
                            } else if (!lang.englishName.equals(lang.nativeName, ignoreCase = true)) {
                                lang.englishName
                            } else {
                                ""
                            }
                            if (subtitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryInk
                                )
                            }
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isFocused) AetherPillFocusedInk else AetherTeal,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateDialog(
    info: AppUpdateInfo,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit,
    onIgnoreVersion: (() -> Unit)? = null,
    installState: AppUpdateInstallState = AppUpdateInstallState.Idle,
    onOpenUnknownSources: (() -> Unit)? = null,
    onOpenExternalFallback: (() -> Unit)? = null,
    onCancelDownload: (() -> Unit)? = null
) {
    val isDownloading = installState is AppUpdateInstallState.Downloading ||
        installState is AppUpdateInstallState.LaunchingInstaller

    Dialog(onDismissRequest = { if (!isDownloading) onDismiss() }) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .aetherGlass(shape = RoundedCornerShape(16.dp), alpha = 0.98f)
                .padding(24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = "Aggiornamento disponibile",
                    tint = AetherTeal,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Aggiornamento Disponibile",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "v${info.currentVersionName} → ${info.latestVersionName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AetherTeal
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = info.releaseNotes,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )

            when (installState) {
                is AppUpdateInstallState.PermissionRequired -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AetherTealSubtle)
                            .border(1.dp, AetherTeal.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Permesso richiesto su Fire TV / Android",
                            style = MaterialTheme.typography.labelLarge,
                            color = AetherTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Abilita 'Installa app sconosciute' per Aether (su Fire Stick: Impostazioni → La mia Fire TV → Opzioni sviluppatore → Installa app sconosciute → Aether: ON), poi torna qui e premi Riprova.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }

                is AppUpdateInstallState.Downloading -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    if (installState.progressPercent >= 0) {
                        val frac = (installState.progressPercent / 100f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(com.example.ui.components.AetherWavyProgressGradient)
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AetherCircularWavyProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = AetherTeal
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val progressText = if (installState.progressPercent >= 0 && installState.totalMb > 0f) {
                        String.format(
                            Locale.ITALIAN,
                            "Scaricamento in cache temporanea… %d%% (%.1f / %.1f MB)",
                            installState.progressPercent,
                            installState.downloadedMb,
                            installState.totalMb
                        )
                    } else {
                        String.format(
                            Locale.ITALIAN,
                            "Scaricamento in cache temporanea… %.1f MB",
                            installState.downloadedMb
                        )
                    }
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTeal
                    )
                }

                is AppUpdateInstallState.LaunchingInstaller -> {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AetherCircularWavyProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = AetherTeal,
                            trackColor = AetherTeal.copy(alpha = 0.18f),
                            strokeWidth = 2.4.dp,
                            amplitude = 1.2.dp,
                            waveCount = 6
                        )
                        Text(
                            text = "Avvio installazione di sistema…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AetherTeal
                        )
                    }
                }

                is AppUpdateInstallState.Error -> {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = installState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherError
                    )
                }

                AppUpdateInstallState.Idle -> Unit
            }

            Spacer(modifier = Modifier.height(20.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (installState) {
                    is AppUpdateInstallState.Downloading,
                    is AppUpdateInstallState.LaunchingInstaller -> {
                        if (onCancelDownload != null) {
                            AetherTvOutlinedButton(
                                onClick = onCancelDownload,
                                modifier = Modifier.testTag("update_cancel_download_button")
                            ) {
                                Text("Annulla")
                            }
                        }
                    }

                    is AppUpdateInstallState.PermissionRequired -> {
                        AetherTvOutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("update_later_button")
                        ) {
                            Text("Chiudi")
                        }
                        if (onOpenUnknownSources != null) {
                            AetherTvButton(
                                onClick = onOpenUnknownSources,
                                modifier = Modifier.testTag("update_open_unknown_sources_button")
                            ) {
                                Text("Apri Impostazioni")
                            }
                        }
                        AetherTvOutlinedButton(
                            onClick = onUpdateNow,
                            modifier = Modifier.testTag("update_now_button")
                        ) {
                            Text("Riprova")
                        }
                    }

                    is AppUpdateInstallState.Error -> {
                        AetherTvOutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("update_later_button")
                        ) {
                            Text("Chiudi")
                        }
                        if (installState.canFallbackExternal && onOpenExternalFallback != null) {
                            AetherTvOutlinedButton(
                                onClick = onOpenExternalFallback,
                                modifier = Modifier.testTag("update_external_fallback_button")
                            ) {
                                Text("Apri Link")
                            }
                        }
                        AetherTvButton(
                            onClick = onUpdateNow,
                            modifier = Modifier.testTag("update_now_button")
                        ) {
                            Text("Riprova")
                        }
                    }

                    AppUpdateInstallState.Idle -> {
                        if (onIgnoreVersion != null) {
                            AetherTvOutlinedButton(
                                onClick = onIgnoreVersion,
                                modifier = Modifier.testTag("update_ignore_version_button")
                            ) {
                                Text("Già installata")
                            }
                        }
                        AetherTvOutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("update_later_button")
                        ) {
                            Text("Più Tardi")
                        }
                        AetherTvButton(
                            onClick = onUpdateNow,
                            modifier = Modifier.testTag("update_now_button")
                        ) {
                            Text("Aggiorna Ora")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionIconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AetherSurfaceElevated)
            .border(1.dp, AetherGlassBorderSubtle, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AetherTeal,
            modifier = Modifier.size(19.dp)
        )
    }
}
