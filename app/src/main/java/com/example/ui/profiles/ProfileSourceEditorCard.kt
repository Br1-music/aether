package com.example.ui.profiles

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvSwitchRow
import com.example.ui.components.AetherTvTextField
import com.example.ui.components.rememberIsTv
import com.example.ui.theme.AetherButtonBorderFocused
import com.example.ui.theme.AetherButtonFocused
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherIndigoLight
import com.example.ui.theme.AetherIndigoSubtle
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherDynamicFocusBorder

/**
 * Full-screen rectangular card form for Xtream Codes login and M3U playlist import,
 * matching the exact proportions, rounded-rectangle geometry, Midnight-Indigo gradient,
 * subtle border, Aether wordmark, and focusable button language of the initial Profiles screen.
 */
@Composable
internal fun ProfileSourceEditorCard(
    initial: Profile?,
    defaultType: ProfileType,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        type: ProfileType,
        serverUrl: String,
        username: String,
        password: String,
        m3uSource: String,
        epgUrl: String,
        userAgent: String,
        autoSync: Boolean
    ) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isTv = rememberIsTv()
    val firstFieldFocusRequester = remember { FocusRequester() }

    val initialType = initial?.type ?: defaultType
    val isXtreamMode = initialType == ProfileType.XTREAM
    var selectedType by remember(initial?.id, defaultType) {
        mutableStateOf(initialType)
    }

    var name by remember(initial?.id, defaultType) { mutableStateOf(initial?.name ?: "") }
    var serverUrl by remember(initial?.id, defaultType) { mutableStateOf(initial?.serverUrl ?: "") }
    var username by remember(initial?.id, defaultType) { mutableStateOf(initial?.username ?: "") }
    var password by remember(initial?.id, defaultType) { mutableStateOf(initial?.password ?: "") }
    var m3uSource by remember(initial?.id, defaultType) { mutableStateOf(initial?.m3uSource ?: "") }
    var epgUrl by remember(initial?.id, defaultType) { mutableStateOf(initial?.epgUrl ?: "") }
    var userAgent by remember(initial?.id, defaultType) { mutableStateOf(initial?.customUserAgent ?: "") }
    var autoSync by remember(initial?.id, defaultType) { mutableStateOf(initial?.autoSyncOnStartup ?: false) }
    var showAdvanced by remember(initial?.id) {
        mutableStateOf(
            !initial?.epgUrl.isNullOrBlank() || !initial?.customUserAgent.isNullOrBlank()
        )
    }

    LaunchedEffect(isTv, initial?.id, defaultType) {
        if (isTv) {
            runCatching { firstFieldFocusRequester.requestFocus() }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            m3uSource = uri.toString()
            if (name.isBlank()) {
                name = "Playlist Locale"
            }
        }
    }

    val isValid = when (selectedType) {
        ProfileType.XTREAM -> serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
        ProfileType.M3U_URL, ProfileType.M3U_FILE -> m3uSource.isNotBlank()
    }

    val headerTitle = when {
        initial != null && isXtreamMode -> "Modifica account Xtream"
        initial != null -> "Modifica playlist M3U"
        isXtreamMode -> "Accedi con Xtream"
        else -> "Importa playlist M3U"
    }

    val primaryActionLabel = when {
        initial != null -> "Salva modifiche"
        isXtreamMode -> "Accedi e sincronizza"
        else -> "Importa e sincronizza"
    }

    val modeBadgeLabel = if (isXtreamMode) "XTREAM" else "M3U"
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .widthIn(max = 548.dp)
            .fillMaxWidth()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                    val movedLeft = focusManager.moveFocus(FocusDirection.Left)
                    if (!movedLeft) {
                        onDismiss()
                    }
                    true
                } else {
                    false
                }
            }
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AetherNight.copy(alpha = 0.94f),
                        AetherVoid.copy(alpha = 0.96f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = AetherGlassBorderSubtle,
                shape = cardShape
            )
            .padding(horizontal = 26.dp, vertical = 22.dp)
            .testTag(if (isXtreamMode) "xtream_editor_card" else "m3u_editor_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top navigation strip: Back pill • source badge (logo kept exclusively on main screen)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            EditorBackButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("editor_back_button")
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isXtreamMode) AetherIndigoSubtle else AetherTealSubtle)
                    .border(
                        width = 1.dp,
                        color = if (isXtreamMode) AetherIndigoLight.copy(alpha = 0.48f) else AetherTeal.copy(alpha = 0.50f),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = modeBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isXtreamMode) AetherIndigoLight else AetherTeal
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section heading
        Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = AetherWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))

        // M3U source mode segmented switch (URL vs Local File)
        if (!isXtreamMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(AetherVoid.copy(alpha = 0.62f))
                    .border(1.dp, AetherGlassBorderSubtle, RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorSegmentPill(
                    label = "URL Playlist",
                    icon = Icons.Rounded.Link,
                    selected = selectedType == ProfileType.M3U_URL,
                    onClick = { selectedType = ProfileType.M3U_URL },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_type_${ProfileType.M3U_URL.name}")
                )
                EditorSegmentPill(
                    label = "File locale",
                    icon = Icons.Rounded.FolderOpen,
                    selected = selectedType == ProfileType.M3U_FILE,
                    onClick = { selectedType = ProfileType.M3U_FILE },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_type_${ProfileType.M3U_FILE.name}")
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Core input fields (TV-safe click-to-edit)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AetherTvTextField(
                value = name,
                onValueChange = { name = it },
                label = if (isXtreamMode) "Nome profilo" else "Nome playlist",
                placeholder = if (isXtreamMode) "Es. Casa TV" else "Es. La mia Playlist",
                leadingIcon = {
                    Icon(
                        imageVector = if (isXtreamMode) AetherIcons.liveTv(false) else Icons.Rounded.Link,
                        contentDescription = null,
                        tint = AetherTeal,
                        modifier = Modifier.size(18.dp)
                    )
                },
                browseFocusRequester = firstFieldFocusRequester,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            when (selectedType) {
                ProfileType.XTREAM -> {
                    AetherTvTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = "Server URL",
                        placeholder = "http://host:8080",
                        leadingIcon = {
                            Icon(
                                imageVector = AetherIcons.networkPulse,
                                contentDescription = null,
                                tint = AetherIndigoLight,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_server_input")
                    )

                    AetherTvTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = "Username",
                        placeholder = "Inserisci username",
                        leadingIcon = {
                            Icon(
                                imageVector = AetherIcons.profile,
                                contentDescription = null,
                                tint = AetherIndigoLight,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_user_input")
                    )

                    AetherTvTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        placeholder = "Inserisci password",
                        isPassword = true,
                        leadingIcon = {
                            Icon(
                                imageVector = AetherIcons.lock,
                                contentDescription = null,
                                tint = AetherIndigoLight,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_pass_input")
                    )
                }

                ProfileType.M3U_URL -> {
                    AetherTvTextField(
                        value = m3uSource,
                        onValueChange = { m3uSource = it },
                        label = "URL Playlist M3U / M3U8",
                        placeholder = "https://.../playlist.m3u8",
                        leadingIcon = {
                            Icon(
                                imageVector = AetherIcons.networkPulse,
                                contentDescription = null,
                                tint = AetherTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_url_input")
                    )
                }

                ProfileType.M3U_FILE -> {
                    M3uFilePickerRow(
                        selectedUri = m3uSource,
                        onPickFile = { filePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_pick_file_button")
                    )
                }
            }

            // Collapsible advanced options strip (keeps main rectangular card crisp & uncluttered)
            AdvancedOptionsToggleRow(
                expanded = showAdvanced,
                hasConfiguredValues = epgUrl.isNotBlank() || userAgent.isNotBlank() || !autoSync,
                onToggle = { showAdvanced = !showAdvanced },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_advanced_toggle")
            )

            AnimatedVisibility(
                visible = showAdvanced,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AetherTvTextField(
                        value = epgUrl,
                        onValueChange = { epgUrl = it },
                        label = "URL EPG XMLTV (Opzionale)",
                        placeholder = "https://.../epg.xml",
                        leadingIcon = {
                            Icon(
                                imageVector = AetherIcons.tvGuide(false),
                                contentDescription = null,
                                tint = AetherTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("epg_url_input")
                    )

                    AetherTvTextField(
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        label = "User-Agent Personalizzato (Opzionale)",
                        placeholder = "Lascia vuoto per predefinito",
                        leadingIcon = {
                            Icon(
                                imageVector = AetherIcons.settings(false),
                                contentDescription = null,
                                tint = AetherTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_agent_input")
                    )

                    AetherTvSwitchRow(
                        title = "Sincronizza automaticamente all'avvio",
                        checked = autoSync,
                        onCheckedChange = { autoSync = it },
                        modifier = Modifier.testTag("auto_sync_switch")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bottom rectangular action buttons matching the initial screen's action rows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EditorActionButton(
                label = "Annulla",
                isPrimary = false,
                enabled = true,
                onClick = onDismiss,
                modifier = Modifier
                    .weight(0.38f)
                    .testTag("cancel_profile_button")
            )

            EditorActionButton(
                label = primaryActionLabel,
                isPrimary = true,
                enabled = isValid,
                onClick = {
                    if (isValid) {
                        onSave(
                            name,
                            selectedType,
                            serverUrl,
                            username,
                            password,
                            m3uSource,
                            epgUrl,
                            userAgent,
                            autoSync
                        )
                    }
                },
                modifier = Modifier
                    .weight(0.62f)
                    .testTag("save_profile_button")
            )
        }
    }
}

@Composable
private fun EditorBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) AetherWhite else AetherSurface,
        animationSpec = tween(140),
        label = "editor_back_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFocused) AetherVoid else AetherWhite,
        animationSpec = tween(140),
        label = "editor_back_ink"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) AetherButtonBorderFocused else AetherGlassBorderSubtle,
        animationSpec = tween(140),
        label = "editor_back_border"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = AetherIcons.back,
            contentDescription = "Indietro",
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Indietro",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun EditorSegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused -> AetherWhite
            selected -> AetherIndigo
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "editor_seg_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isFocused -> AetherVoid
            selected -> AetherWhite
            else -> AetherTextSecondary
        },
        animationSpec = tween(140),
        label = "editor_seg_ink"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> AetherButtonBorderFocused
            selected -> AetherIndigoLight.copy(alpha = 0.55f)
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "editor_seg_border"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun M3uFilePickerRow(
    selectedUri: String,
    onPickFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val hasFile = selectedUri.isNotBlank()

    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused -> AetherWhite
            hasFile -> AetherSurface
            else -> AetherSurface.copy(alpha = 0.85f)
        },
        animationSpec = tween(140),
        label = "m3u_picker_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> AetherButtonBorderFocused
            hasFile -> AetherTeal.copy(alpha = 0.55f)
            else -> AetherGlassBorderSubtle
        },
        animationSpec = tween(140),
        label = "m3u_picker_border"
    )
    val primaryInk by animateColorAsState(
        targetValue = if (isFocused) AetherVoid else AetherWhite,
        animationSpec = tween(140),
        label = "m3u_picker_ink"
    )
    val secondaryInk by animateColorAsState(
        targetValue = if (isFocused) AetherVoid.copy(alpha = 0.72f) else AetherTextSecondary,
        animationSpec = tween(140),
        label = "m3u_picker_sub_ink"
    )
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onPickFile()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onPickFile
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (hasFile) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
            contentDescription = null,
            tint = if (isFocused) AetherVoid else AetherTeal,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (hasFile) "File M3U selezionato" else "Seleziona file .m3u / .m3u8",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hasFile) selectedUri else "Sfoglia memoria del dispositivo",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = AetherIcons.chevronRight,
            contentDescription = null,
            tint = secondaryInk,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun AdvancedOptionsToggleRow(
    expanded: Boolean,
    hasConfiguredValues: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(180),
        label = "advanced_chevron_rot"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) com.example.ui.theme.AetherPillFocusedBg else AetherVoid.copy(alpha = 0.50f),
        animationSpec = tween(140),
        label = "advanced_row_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) AetherButtonBorderFocused else AetherGlassBorderSubtle,
        animationSpec = tween(140),
        label = "advanced_row_border"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused,
                shape = shape,
                borderWidth = 2.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusable(interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onToggle()
                    true
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onToggle
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AetherIcons.settings(false),
            contentDescription = null,
            tint = when {
                isFocused -> com.example.ui.theme.AetherPillFocusedInk
                hasConfiguredValues -> AetherTeal
                else -> AetherTextSecondary
            },
            modifier = Modifier.size(17.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Opzioni avanzate",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                maxLines = 1
            )
            Text(
                text = "EPG XMLTV, User-Agent e sincronizzazione",
                style = MaterialTheme.typography.labelSmall,
                color = if (isFocused) com.example.ui.theme.AetherPillFocusedInk.copy(alpha = 0.70f) else AetherTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = AetherIcons.chevronRight,
            contentDescription = if (expanded) "Comprimi opzioni avanzate" else "Espandi opzioni avanzate",
            tint = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTextSecondary,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = chevronRotation }
        )
    }
}

@Composable
private fun EditorActionButton(
    label: String,
    isPrimary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled) 1.018f else 1f,
        animationSpec = tween(140),
        label = "editor_btn_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> AetherSurface.copy(alpha = 0.45f)
            isFocused -> AetherWhite
            isPrimary -> AetherIndigo
            else -> AetherSurface
        },
        animationSpec = tween(140),
        label = "editor_btn_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> AetherGlassBorderSubtle.copy(alpha = 0.5f)
            isFocused -> AetherButtonBorderFocused
            isPrimary -> AetherIndigoLight.copy(alpha = 0.65f)
            else -> AetherGlassBorderSubtle
        },
        animationSpec = tween(140),
        label = "editor_btn_border"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            !enabled -> AetherTextMuted
            isFocused -> AetherVoid
            else -> AetherWhite
        },
        animationSpec = tween(140),
        label = "editor_btn_ink"
    )
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .aetherDynamicFocusBorder(
                focused = isFocused && enabled,
                shape = shape,
                borderWidth = 2.2.dp,
                restingBorderColor = borderColor,
                restingBorderWidth = 1.dp
            )
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .onPreviewKeyEvent { event ->
                if (enabled && event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isPrimary || isFocused) FontWeight.Bold else FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
