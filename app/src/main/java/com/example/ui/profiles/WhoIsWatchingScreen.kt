package com.example.ui.profiles

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.AetherApplication
import com.example.R
import com.example.domain.model.ViewerAvatarPreset
import com.example.domain.model.ViewerProfile
import com.example.ui.components.AetherIcons
import com.example.ui.components.AetherTvButton
import com.example.ui.components.AetherTvIconButton
import com.example.ui.components.AetherTvOutlinedButton
import com.example.ui.components.AetherTvTextField
import com.example.ui.components.PinDialog
import com.example.ui.components.dpadActivatable
import com.example.ui.components.rememberTvOverscanPadding
import com.example.ui.theme.AetherError
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherIndigo
import com.example.ui.theme.AetherNight
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherVoid
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherAuroraBackground
import com.example.ui.theme.aetherDynamicFocusBorder
import com.example.ui.theme.aetherGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val ProfileCardShape = CircleShape
private val ProfileEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val PROFILES_REVEAL_DURATION_MS = 1080

private fun staggeredEase(timeline: Float, start: Float, span: Float): Float {
    if (timeline <= start) return 0f
    if (timeline >= start + span) return 1f
    val norm = ((timeline - start) / span).coerceIn(0f, 1f)
    return ProfileEaseOut.transform(norm)
}

private fun softOvershootEase(timeline: Float, start: Float, span: Float): Float {
    if (timeline <= start) return 0f
    if (timeline >= start + span) return 1f
    val x = ((timeline - start) / span).coerceIn(0f, 1f)
    val c1 = 1.15f
    val c3 = c1 + 1f
    val xm1 = x - 1f
    return (1f + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1).coerceIn(0f, 1.035f)
}

/**
 * Reusable perfectly circular viewer profile avatar rendered consistently across
 * "Chi sta guardando?", the Home top bar/sidebar, mobile header, and Settings.
 */
@Composable
fun ViewerAvatarBadge(
    profile: ViewerProfile,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = size / 2,
    showLockIndicator: Boolean = false
) {
    val preset = profile.avatarPreset
    val shape = CircleShape
    val context = LocalContext.current

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(preset.startColor, preset.endColor)
                    ),
                    shape
                )
                .border(1.4.dp, Color.White.copy(alpha = 0.28f), shape),
            contentAlignment = Alignment.Center
        ) {
            if (profile.customPhotoUri.isNotBlank()) {
                val imageData: Any = remember(profile.customPhotoUri) {
                    val path = profile.customPhotoUri
                    if (path.startsWith("/")) File(path) else path
                }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageData)
                        .crossfade(160)
                        .build(),
                    contentDescription = "Avatar ${profile.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = profile.initials,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.36f).coerceIn(11f, 44f).sp,
                    letterSpacing = 0.5.sp
                )
            }
        }

        if (showLockIndicator && profile.hasPin) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size((size * 0.28f).coerceIn(20.dp, 34.dp))
                    .clip(CircleShape)
                    .background(Color(0xEB0B0E1E), CircleShape)
                    .border(1.2.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Profilo protetto da PIN",
                    tint = Color.White,
                    modifier = Modifier.size((size * 0.14f).coerceIn(11.dp, 18.dp))
                )
            }
        }
    }
}

/**
 * Full-screen Netflix / Prime-style "Chi sta guardando?" viewer profile picker & manager.
 * Works seamlessly with Android TV D-Pad and mobile touch.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhoIsWatchingScreen(
    canNavigateBack: Boolean,
    onProfileEntered: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as AetherApplication
    val prefs = app.preferences
    val playlistRepo = app.playlistRepository
    val scope = rememberCoroutineScope()
    val overscanPadding = rememberTvOverscanPadding()

    val profiles by prefs.viewerProfilesFlow.collectAsStateWithLifecycle(
        initialValue = listOf(ViewerProfile.createDefault())
    )
    val activeProfileId by prefs.activeViewerProfileIdFlow.collectAsStateWithLifecycle(
        initialValue = ViewerProfile.DEFAULT_PROFILE_ID
    )

    var manageMode by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ViewerProfile?>(null) }
    var creatingNewProfile by remember { mutableStateOf(false) }
    var pinPromptProfile by remember { mutableStateOf<ViewerProfile?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var enteringProfileId by remember { mutableStateOf<String?>(null) }

    val firstCardFocusRequester = remember { FocusRequester() }
    val revealTimeline = remember { Animatable(0f) }

    // Wait 2 rendered frames + brief handoff when coming from Intro so the entire reveal plays visibly at 60fps.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        if (!canNavigateBack) {
            delay(110L)
        }
        revealTimeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = PROFILES_REVEAL_DURATION_MS, easing = LinearEasing)
        )
    }

    LaunchedEffect(profiles.size) {
        runCatching { firstCardFocusRequester.requestFocus() }
    }

    val timeline = revealTimeline.value
    val haloPhase = staggeredEase(timeline, start = 0.00f, span = 0.52f)
    val topBarPhase = staggeredEase(timeline, start = 0.04f, span = 0.38f)
    val titlePhase = staggeredEase(timeline, start = 0.10f, span = 0.42f)

    fun enterProfileSmoothly(profileId: String) {
        if (enteringProfileId != null) return
        enteringProfileId = profileId
        scope.launch {
            prefs.selectViewerProfile(profileId)
            delay(170L)
            onProfileEntered()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .aetherAuroraBackground()
    ) {
        // Soft radial atmospheric bloom that opens behind the profiles on launch
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = haloPhase * 0.92f
                    val s = 0.62f + 0.38f * haloPhase
                    scaleX = s
                    scaleY = s
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            AetherIndigo.copy(alpha = 0.28f),
                            AetherTeal.copy(alpha = 0.09f),
                            Color.Transparent
                        ),
                        radius = 920f
                    )
                )
        )

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .padding(overscanPadding),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar with optional Back + Aether logo + Manage toggle
                Row(
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = topBarPhase * if (enteringProfileId != null) 0.45f else 1f
                            translationY = (-16.dp.toPx()) * (1f - topBarPhase)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (canNavigateBack) {
                            AetherTvIconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("who_is_watching_back")
                            ) {
                                Icon(
                                    imageVector = AetherIcons.back,
                                    contentDescription = "Indietro"
                                )
                            }
                        }
                        Image(
                            painter = painterResource(id = R.drawable.ic_aether_logo_symbol),
                            contentDescription = "Logo Aether",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Aether",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AetherWhite
                        )
                    }

                    AetherTvOutlinedButton(
                        onClick = { manageMode = !manageMode },
                        modifier = Modifier.testTag("who_is_watching_manage_button")
                    ) {
                        Icon(
                            imageVector = if (manageMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (manageMode) "Fine gestione" else "Gestisci profili",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(34.dp))

                Column(
                    modifier = Modifier.graphicsLayer {
                        alpha = titlePhase * if (enteringProfileId != null) 0.4f else 1f
                        translationY = (34.dp.toPx()) * (1f - titlePhase)
                        val titleScale = 0.91f + 0.09f * titlePhase
                        scaleX = titleScale
                        scaleY = titleScale
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val tr = com.example.ui.i18n.aetherStrings()
                    Text(
                        text = if (manageMode) tr.profiles else tr.whoIsWatching,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = AetherWhite,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("who_is_watching_title")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (manageMode) {
                            "Seleziona un profilo per modificare nome, immagine o protezione PIN."
                        } else {
                            "Ogni profilo conserva cronologia Visti di recente, preferiti e impostazioni personali."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = AetherTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 560.dp)
                    )
                }

                Spacer(modifier = Modifier.height(36.dp))

                FlowRow(
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    profiles.forEachIndexed { index, profile ->
                        val cardStart = 0.22f + (index.coerceAtMost(5) * 0.095f)
                        val cardAlphaPhase = staggeredEase(timeline, start = cardStart, span = 0.36f)
                        val cardPopPhase = softOvershootEase(timeline, start = cardStart, span = 0.44f)
                        val isEnteringThis = enteringProfileId == profile.id
                        val isEnteringOther = enteringProfileId != null && !isEnteringThis

                        ViewerProfileCard(
                            profile = profile,
                            isActive = profile.id == activeProfileId,
                            manageMode = manageMode,
                            isEntering = isEnteringThis,
                            onClick = {
                                if (manageMode) {
                                    editingProfile = profile
                                } else if (profile.hasPin) {
                                    pinError = null
                                    pinPromptProfile = profile
                                } else {
                                    enterProfileSmoothly(profile.id)
                                }
                            },
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = cardAlphaPhase * if (isEnteringOther) 0.32f else 1f
                                    translationY = (54.dp.toPx()) * (1f - cardAlphaPhase)
                                    val introScale = 0.78f + 0.22f * cardPopPhase
                                    scaleX = introScale
                                    scaleY = introScale
                                }
                                .then(if (index == 0) Modifier.focusRequester(firstCardFocusRequester) else Modifier)
                                .testTag("viewer_profile_card_${profile.id}")
                        )
                    }

                    // Add Profile Card (up to 6 profiles)
                    if (profiles.size < 6) {
                        val addStart = 0.22f + (profiles.size.coerceAtMost(5) * 0.095f)
                        val addAlphaPhase = staggeredEase(timeline, start = addStart, span = 0.36f)
                        val addPopPhase = softOvershootEase(timeline, start = addStart, span = 0.44f)
                        AddViewerProfileCard(
                            onClick = { creatingNewProfile = true },
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = addAlphaPhase * if (enteringProfileId != null) 0.25f else 1f
                                    translationY = (54.dp.toPx()) * (1f - addAlphaPhase)
                                    val introScale = 0.78f + 0.22f * addPopPhase
                                    scaleX = introScale
                                    scaleY = introScale
                                }
                                .testTag("add_viewer_profile_card")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    // PIN verification dialog when entering a locked viewer profile
    pinPromptProfile?.let { lockedProfile ->
        PinDialog(
            title = "Profilo ${lockedProfile.name}",
            subtitle = "Inserisci il PIN a 4 cifre per accedere a questo profilo",
            errorMessage = pinError,
            onDismiss = {
                pinPromptProfile = null
                pinError = null
            },
            onConfirm = { enteredPin ->
                if (prefs.verifyViewerProfilePin(lockedProfile, enteredPin)) {
                    pinPromptProfile = null
                    pinError = null
                    enterProfileSmoothly(lockedProfile.id)
                } else {
                    pinError = "PIN errato. Riprova."
                }
            }
        )
    }

    // Create new viewer profile dialog
    if (creatingNewProfile) {
        ViewerProfileEditorDialog(
            initialProfile = null,
            canDelete = false,
            onDismiss = { creatingNewProfile = false },
            onSave = { name, presetId, photoUri, newPin, _ ->
                creatingNewProfile = false
                scope.launch {
                    val created = prefs.createViewerProfile(
                        name = name,
                        avatarPresetId = presetId,
                        customPhotoUri = photoUri,
                        pin = newPin.orEmpty()
                    )
                    if (!manageMode) {
                        prefs.selectViewerProfile(created.id)
                    }
                }
            },
            onDelete = {}
        )
    }

    // Edit existing viewer profile dialog
    editingProfile?.let { target ->
        ViewerProfileEditorDialog(
            initialProfile = target,
            canDelete = profiles.size > 1,
            onDismiss = { editingProfile = null },
            onSave = { name, presetId, photoUri, newPin, clearPin ->
                editingProfile = null
                scope.launch {
                    prefs.updateViewerProfile(
                        profileId = target.id,
                        name = name,
                        avatarPresetId = presetId,
                        customPhotoUri = photoUri,
                        newPin = newPin,
                        clearPin = clearPin
                    )
                }
            },
            onDelete = {
                editingProfile = null
                scope.launch {
                    val removed = prefs.deleteViewerProfile(target.id)
                    if (removed) {
                        playlistRepo.clearViewerWatchHistory(target.id)
                    }
                }
            }
        )
    }
}

@Composable
private fun ViewerProfileCard(
    profile: ViewerProfile,
    isActive: Boolean,
    manageMode: Boolean,
    isEntering: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = when {
            isEntering -> 1.13f
            focused -> 1.07f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 560f),
        label = "viewer_card_scale"
    )
    val isHighlighted = isEntering || focused

    Column(
        modifier = modifier
            .width(148.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .aetherDynamicFocusBorder(
                    focused = isHighlighted,
                    shape = ProfileCardShape,
                    borderWidth = 3.dp,
                    restingBorderColor = if (isActive) AetherTeal else Color.White.copy(alpha = 0.22f),
                    restingBorderWidth = if (isActive) 2.2.dp else 1.2.dp
                )
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            ViewerAvatarBadge(
                profile = profile,
                size = 122.dp,
                showLockIndicator = !manageMode
            )

            if (manageMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.44f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xD910142A), CircleShape)
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Modifica ${profile.name}",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = profile.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (focused || isActive) FontWeight.Bold else FontWeight.SemiBold,
            color = if (focused) AetherWhite else AetherWhite.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        if (isActive && !manageMode) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "ATTIVO",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                ),
                fontWeight = FontWeight.Bold,
                color = AetherTeal
            )
        } else if (profile.hasPin) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "PIN attivo",
                style = MaterialTheme.typography.labelSmall,
                color = AetherTextMuted
            )
        }
    }
}

@Composable
private fun AddViewerProfileCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f),
        label = "add_viewer_scale"
    )
    val cardShape = CircleShape

    Column(
        modifier = modifier
            .width(148.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .dpadActivatable(onActivate = onClick, onFocusChange = { focused = it })
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .aetherDynamicFocusBorder(
                    focused = focused,
                    shape = cardShape,
                    borderWidth = 3.dp,
                    restingBorderColor = AetherGlassBorderSubtle,
                    restingBorderWidth = 1.dp
                )
                .padding(5.dp)
                .clip(cardShape)
                .background(
                    if (focused) AetherSurfaceElevated else AetherSurface,
                    cardShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Aggiungi profilo",
                tint = if (focused) Color.White else AetherTeal,
                modifier = Modifier.size(48.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Aggiungi profilo",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (focused) AetherWhite else AetherTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewerProfileEditorDialog(
    initialProfile: ViewerProfile?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, avatarPresetId: String, customPhotoUri: String, newPin: String?, clearPin: Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initialProfile?.name.orEmpty()) }
    var selectedPresetId by remember { mutableStateOf(initialProfile?.avatarPresetId ?: ViewerAvatarPreset.entries.first().id) }
    var customPhotoUri by remember { mutableStateOf(initialProfile?.customPhotoUri.orEmpty()) }
    var pinEnabled by remember { mutableStateOf(initialProfile?.hasPin == true) }
    var pinInput by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            scope.launch {
                val savedPath = copyPickerImageLocally(context, pickedUri)
                if (savedPath != null) {
                    customPhotoUri = savedPath
                } else {
                    formError = "Impossibile caricare l'immagine selezionata."
                }
            }
        }
    }

    val previewProfile = ViewerProfile(
        id = initialProfile?.id ?: "preview",
        name = name.ifBlank { "Profilo" },
        avatarPresetId = selectedPresetId,
        customPhotoUri = customPhotoUri,
        pinHash = if (pinEnabled) "locked" else ""
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(0.92f)
                .aetherGlass(shape = RoundedCornerShape(16.dp), alpha = 0.98f)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ViewerAvatarBadge(
                    profile = previewProfile,
                    size = 76.dp,
                    showLockIndicator = pinEnabled
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialProfile == null) "Nuovo profilo" else "Modifica profilo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AetherWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Personalizza nome, avatar e protezione PIN opzionale.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherTextSecondary
                    )
                }
            }

            AetherTvTextField(
                value = name,
                onValueChange = { if (it.length <= 24) name = it },
                label = "Nome profilo",
                placeholder = "Es. Marco, Salotto, Bambini…",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("viewer_profile_name_input")
            )

            // Custom Photo Picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AetherTvOutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("viewer_profile_pick_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = AetherTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (customPhotoUri.isBlank()) "Scegli foto" else "Cambia foto",
                        color = AetherWhite
                    )
                }

                if (customPhotoUri.isNotBlank()) {
                    AetherTvOutlinedButton(
                        onClick = { customPhotoUri = "" },
                        modifier = Modifier.testTag("viewer_profile_clear_photo_button")
                    ) {
                        Text("Usa icona", color = AetherTextSecondary)
                    }
                }
            }

            // 10 Built-in stylized avatar color presets
            Text(
                text = "Stile avatar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = AetherWhite
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ViewerAvatarPreset.entries.forEach { preset ->
                    val isSelected = selectedPresetId == preset.id && customPhotoUri.isBlank()
                    var swatchFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .aetherDynamicFocusBorder(
                                focused = swatchFocused,
                                shape = CircleShape,
                                borderWidth = 2.6.dp,
                                restingBorderColor = if (isSelected) AetherTeal else Color.White.copy(alpha = 0.25f),
                                restingBorderWidth = if (isSelected) 2.2.dp else 1.dp
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(preset.startColor, preset.endColor)
                                ),
                                CircleShape
                            )
                            .dpadActivatable(
                                onActivate = {
                                    selectedPresetId = preset.id
                                    customPhotoUri = ""
                                },
                                onFocusChange = { swatchFocused = it }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.RadioButton
                            ) {
                                selectedPresetId = preset.id
                                customPhotoUri = ""
                            }
                            .testTag("avatar_preset_${preset.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = preset.label,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Optional PIN protection
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Protezione con PIN (opzionale)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AetherWhite
                    )
                    Text(
                        text = if (pinEnabled) "Richiede un PIN a 4 cifre all'apertura del profilo"
                        else "Accesso diretto senza PIN",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                AetherTvOutlinedButton(
                    onClick = {
                        pinEnabled = !pinEnabled
                        if (!pinEnabled) pinInput = ""
                        formError = null
                    },
                    modifier = Modifier.testTag("viewer_profile_toggle_pin_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (pinEnabled) AetherTeal else AetherTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (pinEnabled) "Attivo" else "Disattivo",
                        color = AetherWhite
                    )
                }
            }

            if (pinEnabled) {
                AetherTvTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = if (initialProfile?.hasPin == true) "Nuovo PIN (lascia vuoto per mantenere)" else "Imposta PIN (min. 4 cifre)",
                    placeholder = "Es. 1234",
                    isPassword = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("viewer_profile_pin_input")
                )
            }

            val errorText = formError
            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText,
                    color = AetherError,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Action buttons row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canDelete) {
                    AetherTvOutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("viewer_profile_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Elimina profilo",
                            tint = AetherError,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Elimina", color = AetherError)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AetherTvOutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("viewer_profile_cancel_button")
                    ) {
                        Text("Annulla")
                    }
                    AetherTvButton(
                        onClick = {
                            val trimmedName = name.trim()
                            if (trimmedName.isEmpty()) {
                                formError = "Inserisci un nome per il profilo."
                                return@AetherTvButton
                            }
                            val hadPin = initialProfile?.hasPin == true
                            if (pinEnabled && pinInput.isNotEmpty() && pinInput.length < 4) {
                                formError = "Il PIN deve avere almeno 4 cifre."
                                return@AetherTvButton
                            }
                            if (pinEnabled && !hadPin && pinInput.length < 4) {
                                formError = "Inserisci un PIN di almeno 4 cifre."
                                return@AetherTvButton
                            }
                            onSave(
                                trimmedName,
                                selectedPresetId,
                                customPhotoUri,
                                pinInput.takeIf { pinEnabled && it.length >= 4 },
                                !pinEnabled
                            )
                        },
                        modifier = Modifier.testTag("viewer_profile_save_button")
                    ) {
                        Text("Salva", color = AetherWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private suspend fun copyPickerImageLocally(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "viewer_avatars").apply { mkdirs() }
            val dest = File(dir, "avatar_${UUID.randomUUID().toString().take(8)}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            dest.absolutePath
        }.getOrNull()
    }
