package com.example.ui.profiles

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import com.example.ui.components.AetherCircularWavyProgressIndicator
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.GlassCard
import com.example.ui.components.rememberIsTv
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherError
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherFloatingSurface
import com.example.ui.theme.AetherIndigoGlow
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherSuccess
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfilesScreen(
    viewModel: ProfilesViewModel,
    onProfileSelected: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val isTv = rememberIsTv()
    val overscanPadding = rememberTvOverscanPadding()

    var editingProfile by remember { mutableStateOf<Profile?>(null) }
    var defaultEditorType by remember { mutableStateOf(ProfileType.XTREAM) }
    var showEditorScreen by remember { mutableStateOf(false) }
    var lastOpenedActionIndex by rememberSaveable { mutableIntStateOf(-1) }

    val primaryFocusRequester = remember { FocusRequester() }
    val xtreamFocusRequester = remember { FocusRequester() }
    val m3uFocusRequester = remember { FocusRequester() }
    val settingsFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isTv, profiles.isEmpty(), showEditorScreen, lastOpenedActionIndex) {
        if (!showEditorScreen && (isTv || lastOpenedActionIndex >= 0)) {
            val target = when (lastOpenedActionIndex) {
                0 -> xtreamFocusRequester
                1 -> m3uFocusRequester
                2 -> settingsFocusRequester
                else -> if (profiles.isNotEmpty()) primaryFocusRequester else xtreamFocusRequester
            }
            runCatching { target.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AetherVoid)
    ) {
        // Subtle Aether ambient midnight-indigo & electric-cyan corner glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 1f) return@Canvas
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AetherIndigoGlow.copy(alpha = 0.50f),
                        AetherIndigo.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.22f, size.height * 0.12f),
                    radius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AetherTeal.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.88f),
                    radius = (size.maxDimension * 0.45f).coerceAtLeast(1f)
                )
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(overscanPadding)
        ) {
            val viewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = viewportHeight)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = showEditorScreen,
                        transitionSpec = {
                            if (targetState) {
                                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 14 })
                                    .togetherWith(fadeOut(tween(170)) + slideOutHorizontally(tween(180)) { -it / 16 })
                            } else {
                                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 14 })
                                    .togetherWith(fadeOut(tween(170)) + slideOutHorizontally(tween(180)) { it / 16 })
                            }
                        },
                        label = "profiles_card_mode_transition"
                    ) { isEditorVisible ->
                        if (isEditorVisible) {
                            ProfileSourceEditorCard(
                                initial = editingProfile,
                                defaultType = defaultEditorType,
                                onDismiss = { showEditorScreen = false },
                                onSave = { name, type, serverUrl, username, password, m3uSource, epgUrl, userAgent, autoSync ->
                                    showEditorScreen = false
                                    viewModel.saveAndSyncProfile(
                                        existingId = editingProfile?.id ?: 0L,
                                        name = name,
                                        type = type,
                                        serverUrl = serverUrl,
                                        username = username,
                                        password = password,
                                        m3uSource = m3uSource,
                                        epgUrl = epgUrl,
                                        customUserAgent = userAgent,
                                        autoSyncOnStartup = autoSync,
                                        onActivated = onProfileSelected
                                    )
                                }
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = if (profiles.isEmpty()) 460.dp else 548.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Color(0xE8131036), RoundedCornerShape(26.dp))
                                    .border(1.dp, Color(0x428A80FF), RoundedCornerShape(26.dp))
                                    .padding(horizontal = 32.dp, vertical = 34.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Centered Aether wordmark
                                Image(
                                    painter = painterResource(id = R.drawable.ic_aether_wordmark_dark),
                                    contentDescription = "Aether",
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(44.dp)
                                        .fillMaxWidth(0.58f)
                                        .testTag("profiles_center_wordmark")
                                )

                                if (profiles.isEmpty()) {
                                    Spacer(modifier = Modifier.height(18.dp))
                                    val tr = com.example.ui.i18n.aetherStrings()
                                    Text(
                                        text = tr.addSourceTitle,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontSize = 22.sp,
                                            letterSpacing = (-0.3).sp
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = AetherWhite,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Accedi con Xtream o importa una playlist M3U.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                        color = AetherTextSecondary,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }

                                AnimatedVisibility(visible = syncState !is SyncBannerState.Idle) {
                                    Column {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        SyncStatusBanner(
                                            state = syncState,
                                            onDismiss = { viewModel.clearSyncBanner() }
                                        )
                                    }
                                }

                                if (profiles.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        profiles.forEachIndexed { index, profile ->
                                            ProfileRowCard(
                                                profile = profile,
                                                modifier = if (index == 0) {
                                                    Modifier.focusRequester(primaryFocusRequester)
                                                } else {
                                                    Modifier
                                                },
                                                onSelect = {
                                                    viewModel.selectProfile(profile, onProfileSelected)
                                                },
                                                onSync = { viewModel.syncProfile(profile) },
                                                onEdit = {
                                                    editingProfile = profile
                                                    defaultEditorType = profile.type
                                                    showEditorScreen = true
                                                },
                                                onDelete = { viewModel.deleteProfile(profile.id) }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(if (profiles.isEmpty()) 26.dp else 16.dp))

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ProfilesMenuActionRow(
                                        label = "Accedi con Xtream",
                                        isPrimary = true,
                                        onClick = {
                                            lastOpenedActionIndex = 0
                                            editingProfile = null
                                            defaultEditorType = ProfileType.XTREAM
                                            showEditorScreen = true
                                        },
                                        modifier = Modifier
                                            .focusRequester(xtreamFocusRequester)
                                            .testTag("add_profile_tv_button")
                                    )

                                    ProfilesMenuActionRow(
                                        label = "Importa playlist M3U",
                                        isPrimary = false,
                                        onClick = {
                                            lastOpenedActionIndex = 1
                                            editingProfile = null
                                            defaultEditorType = ProfileType.M3U_URL
                                            showEditorScreen = true
                                        },
                                        modifier = Modifier
                                            .focusRequester(m3uFocusRequester)
                                            .testTag("add_profile_m3u_button")
                                    )

                                    ProfilesMenuActionRow(
                                        label = "Impostazioni",
                                        isPrimary = false,
                                        onClick = {
                                            lastOpenedActionIndex = 2
                                            onOpenSettings()
                                        },
                                        modifier = Modifier
                                            .focusRequester(settingsFocusRequester)
                                            .testTag("profiles_settings_button")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilesMenuActionRow(
    label: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.018f else 1f,
        animationSpec = tween(140),
        label = "profile_action_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused -> com.example.ui.theme.AetherPillFocusedBg
            isPrimary -> Color(0xFF5D50FF)
            else -> Color(0xEB181542)
        },
        animationSpec = tween(140),
        label = "profile_action_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isPrimary -> Color(0x998DA2FF)
            else -> Color(0x458A80FF)
        },
        animationSpec = tween(140),
        label = "profile_action_border"
    )
    val inkColor by animateColorAsState(
        targetValue = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
        animationSpec = tween(140),
        label = "profile_action_ink"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.0.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                when {
                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight -> {
                        onClick()
                        true
                    }
                    event.type == KeyEventType.KeyUp &&
                        (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                        onClick()
                        true
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
            fontWeight = FontWeight.Bold,
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SyncStatusBanner(
    state: SyncBannerState,
    onDismiss: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state) {
                is SyncBannerState.Syncing -> {
                    AetherCircularWavyProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = AetherTeal,
                        trackColor = AetherWhite.copy(alpha = 0.20f),
                        strokeWidth = 2.4.dp,
                        amplitude = 1.2.dp,
                        waveCount = 6
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Sincronizzazione '${state.profileName}' in corso…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherWhite
                    )
                }
                is SyncBannerState.Success -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = AetherSuccess
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Caricati ${state.result.channelsCount} canali, ${state.result.vodCount} film, ${state.result.seriesCount} serie",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherWhite,
                        modifier = Modifier.weight(1f)
                    )
                    AetherTvOutlinedButton(onClick = onDismiss) { Text("OK") }
                }
                is SyncBannerState.Error -> {
                    Text(
                        text = state.message,
                        color = AetherError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AetherTvOutlinedButton(onClick = onDismiss) { Text("Chiudi") }
                }
                SyncBannerState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ProfileRowCard(
    profile: Profile,
    onSelect: () -> Unit,
    onSync: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeLabel = when (profile.type) {
        ProfileType.XTREAM -> "XTREAM API"
        ProfileType.M3U_URL -> "M3U URL"
        ProfileType.M3U_FILE -> "M3U FILE"
    }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.ITALIAN) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.015f else 1f,
        animationSpec = tween(140),
        label = "profile_row_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) AetherButtonFocused else AetherSurface.copy(alpha = 0.92f),
        animationSpec = tween(140),
        label = "profile_row_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> AetherButtonBorderFocused
            profile.isActive -> AetherTeal.copy(alpha = 0.45f)
            else -> AetherGlassBorderSubtle
        },
        animationSpec = tween(140),
        label = "profile_row_border"
    )
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.2.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("profile_card_${profile.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .focusable(interactionSource = interactionSource)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp &&
                        (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                    ) {
                        onSelect()
                        true
                    } else {
                        false
                    }
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onSelect
                )
                .padding(vertical = 2.dp)
                .testTag("open_profile_${profile.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AetherTealSubtle)
                    .border(1.dp, AetherTeal.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (profile.type) {
                        ProfileType.XTREAM -> Icons.Rounded.LiveTv
                        ProfileType.M3U_URL -> Icons.Rounded.Link
                        ProfileType.M3U_FILE -> Icons.Rounded.FolderOpen
                    },
                    contentDescription = typeLabel,
                    tint = AetherTeal,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile.isActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AetherTeal)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ATTIVO",
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherOnTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val endpoint = when (profile.type) {
                    ProfileType.XTREAM -> "$typeLabel • ${profile.username}"
                    ProfileType.M3U_URL, ProfileType.M3U_FILE -> "$typeLabel • ${profile.m3uSource}"
                }
                Text(
                    text = endpoint,
                    style = MaterialTheme.typography.labelMedium,
                    color = AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (profile.accountStatus.isNotBlank() || profile.expirationTimestamp != null) {
                    val expText = profile.expirationTimestamp?.let {
                        "Scad: ${dateFormatter.format(Date(it))}"
                    }.orEmpty()
                    val connText = if (profile.activeConnections != null && profile.maxConnections != null) {
                        " • Conn: ${profile.activeConnections}/${profile.maxConnections}"
                    } else ""
                    Text(
                        text = "${profile.accountStatus} $expText$connText".trim(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AetherTvIconButton(
                    onClick = onSync,
                    modifier = Modifier.testTag("sync_profile_${profile.id}")
                ) {
                    Icon(
                        AetherIcons.sync,
                        contentDescription = "Sincronizza"
                    )
                }
                AetherTvIconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_profile_${profile.id}")
                ) {
                    Icon(
                        AetherIcons.edit,
                        contentDescription = "Modifica"
                    )
                }
                AetherTvIconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_profile_${profile.id}")
                ) {
                    Icon(
                        AetherIcons.delete,
                        contentDescription = "Elimina",
                        tint = AetherError
                    )
                }
            }

            AetherTvButton(
                onClick = onSelect,
                modifier = Modifier.testTag("open_profile_btn_${profile.id}")
            ) {
                Text("Apri", fontWeight = FontWeight.Bold)
            }
        }
    }
}
