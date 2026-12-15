package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.home.HomeTab
import com.example.ui.theme.AetherError
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanelStrong
import com.example.ui.theme.AetherOnTeal
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealGlow
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherGlass
import java.util.Locale

/**
 * Parsed result of a spoken voice command.
 * [targetTab] is non-null only when the user explicitly mentioned a content section
 * (e.g., "Film Dune", "Serie Breaking Bad", "Canale Rai 1", "Online Avatar").
 */
data class VoiceCommandResult(
    val query: String,
    val targetTab: HomeTab? = null,
    val rawTranscript: String = query
)

/**
 * Pure parser that normalizes natural Italian & English voice commands into
 * clean search queries and optional tab navigation targets.
 */
object VoiceCommandParser {

    private val leadingActionRegex = Regex(
        pattern = "^(?:cerca(?:mi)?|trova(?:mi)?|apri|guarda|riproduci|metti|mostra(?:mi)?|vai\\s+su|search(?:\\s+for)?|find|open|play|watch|show(?:\\s+me)?)\\s+",
        option = RegexOption.IGNORE_CASE
    )

    private val leadingArticleRegex = Regex(
        pattern = "^(?:il|la|lo|l'|i|gli|le|un|una|uno|the|a|an)\\s+",
        option = RegexOption.IGNORE_CASE
    )

    private val tabMatchers: List<Pair<Regex, HomeTab>> = listOf(
        Regex("^(?:serie\\s+tv|tv\\s+series|tv\\s+show|serie|series|show)\\s+", RegexOption.IGNORE_CASE) to HomeTab.SERIES,
        Regex("^(?:film|movies|movie|vod)\\s+", RegexOption.IGNORE_CASE) to HomeTab.VOD,
        Regex("^(?:canali|canale|channels|channel|live\\s+tv|live)\\s+", RegexOption.IGNORE_CASE) to HomeTab.LIVE,
        Regex("^(?:online|tmdb|scopri|discover)\\s+", RegexOption.IGNORE_CASE) to HomeTab.DISCOVER,
        Regex("^(?:guida\\s+tv|guida|epg|guide)\\s+", RegexOption.IGNORE_CASE) to HomeTab.EPG
    )

    private val pureNumberRegex = Regex("^\\d+[a-zA-Z]?$")

    fun parse(rawText: String): VoiceCommandResult {
        val normalized = rawText
            .trim()
            .replace(Regex("\\s+"), " ")
            .trimEnd('.', '?', '!', ',', ';')
            .trim()

        if (normalized.isBlank()) {
            return VoiceCommandResult(query = "", targetTab = null, rawTranscript = rawText)
        }

        var working = normalized

        // Strip up to 2 leading action phrases (e.g. "Cerca il film Dune")
        repeat(2) {
            val afterAction = leadingActionRegex.replaceFirst(working, "").trim()
            if (afterAction.isNotBlank() && afterAction != working) {
                working = afterAction
                val afterArticle = leadingArticleRegex.replaceFirst(working, "").trim()
                if (afterArticle.isNotBlank()) {
                    working = afterArticle
                }
            }
        }

        var detectedTab: HomeTab? = null
        for ((regex, tab) in tabMatchers) {
            val match = regex.find(working)
            if (match != null) {
                val matchedPrefix = match.value.trim()
                val remainder = working.substring(match.range.last + 1).trim()
                if (remainder.isNotBlank()) {
                    detectedTab = tab
                    // Preserve famous numbered channel names such as "Canale 5" or "Canale 20"
                    val isNumberedChannel = tab == HomeTab.LIVE &&
                        matchedPrefix.equals("canale", ignoreCase = true) &&
                        pureNumberRegex.matches(remainder)
                    if (!isNumberedChannel) {
                        working = remainder
                    }
                }
                break
            }
        }

        val finalQuery = working.trim().ifBlank { normalized }
        return VoiceCommandResult(
            query = finalQuery,
            targetTab = detectedTab,
            rawTranscript = normalized
        )
    }
}

sealed interface VoiceListeningState {
    data object Idle : VoiceListeningState
    data class Listening(
        val partialText: String = "",
        val rmsDb: Float = 0f
    ) : VoiceListeningState

    data class Processing(
        val partialText: String = ""
    ) : VoiceListeningState

    data class Error(
        val message: String,
        val canUseSystemFallback: Boolean = true
    ) : VoiceListeningState
}

@Stable
class VoiceSearchHandle internal constructor(
    val isListening: Boolean,
    private val onLaunch: () -> Unit
) {
    fun launch() = onLaunch()
}

/**
 * Builds the standard Android speech recognizer intent configured with the
 * device's active locale and free-form dictation mode for TV & mobile.
 */
fun buildSpeechRecognizerIntent(context: Context, prompt: String): Intent {
    val languageTag = Locale.getDefault().toLanguageTag()
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
    }
}

fun hasSystemVoiceIntentActivity(context: Context): Boolean {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    return intent.resolveActivity(context.packageManager) != null
}

/**
 * Dual-strategy Android Speech Recognition launcher optimized for Android TV, Fire TV, and Mobile:
 * 1. Primary: In-app [SpeechRecognizer] with live audio-level waveform & partial transcription modal.
 * 2. Fallback: System [RecognizerIntent.ACTION_RECOGNIZE_SPEECH] activity (great for TV remotes
 *    or devices without a directly bindable RecognitionService or when mic permission is declined).
 */
@Composable
fun rememberVoiceSearchLauncher(
    onResult: (VoiceCommandResult) -> Unit,
    onError: (String) -> Unit
): VoiceSearchHandle {
    val context = LocalContext.current
    val latestOnResult by rememberUpdatedState(onResult)
    val latestOnError by rememberUpdatedState(onError)

    val voicePrompt = stringResource(R.string.voice_search_prompt)
    val permissionDeniedMsg = stringResource(R.string.voice_search_permission_denied)
    val unavailableMsg = stringResource(R.string.voice_search_unavailable)

    var showVoiceModal by remember { mutableStateOf(false) }
    var listenSessionId by remember { mutableIntStateOf(0) }
    var voiceState by remember { mutableStateOf<VoiceListeningState>(VoiceListeningState.Idle) }

    val systemIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val matches = activityResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val best = matches?.firstOrNull { it.isNotBlank() }?.trim()
            if (!best.isNullOrBlank()) {
                latestOnResult(VoiceCommandParser.parse(best))
            }
        }
    }

    fun launchSystemFallback(): Boolean {
        if (!hasSystemVoiceIntentActivity(context)) return false
        return runCatching {
            systemIntentLauncher.launch(buildSpeechRecognizerIntent(context, voicePrompt))
            true
        }.getOrDefault(false)
    }

    fun startInAppRecognizer() {
        voiceState = VoiceListeningState.Listening()
        showVoiceModal = true
        listenSessionId += 1
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                startInAppRecognizer()
            } else if (!launchSystemFallback()) {
                latestOnError(unavailableMsg)
            }
        } else {
            // Try system voice intent (many Android TV boxes handle remote mic via system recognizer)
            if (!launchSystemFallback()) {
                latestOnError(permissionDeniedMsg)
            }
        }
    }

    fun triggerVoiceSearch() {
        val hasDirectService = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)

        if (!hasDirectService) {
            if (!launchSystemFallback()) {
                latestOnError(unavailableMsg)
            }
            return
        }

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            startInAppRecognizer()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Lifecycle-safe SpeechRecognizer bound strictly while the VoiceSearchModal is open
    DisposableEffect(showVoiceModal, listenSessionId) {
        if (!showVoiceModal || listenSessionId == 0) {
            onDispose { }
        } else {
            val recognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(context)
            }.getOrNull()

            if (recognizer == null) {
                voiceState = VoiceListeningState.Error(
                    message = unavailableMsg,
                    canUseSystemFallback = hasSystemVoiceIntentActivity(context)
                )
                onDispose { }
            } else {
                var latestPartial = ""
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        voiceState = VoiceListeningState.Listening(partialText = latestPartial, rmsDb = 0f)
                    }

                    override fun onBeginningOfSpeech() {
                        voiceState = VoiceListeningState.Listening(partialText = latestPartial, rmsDb = 2f)
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val current = voiceState
                        if (current is VoiceListeningState.Listening) {
                            voiceState = current.copy(rmsDb = rmsdB.coerceIn(0f, 12f))
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        voiceState = VoiceListeningState.Processing(partialText = latestPartial)
                    }

                    override fun onError(error: Int) {
                        val canFallback = hasSystemVoiceIntentActivity(context)
                        voiceState = VoiceListeningState.Error(
                            message = mapSpeechErrorToItalian(error),
                            canUseSystemFallback = canFallback
                        )
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull { it.isNotBlank() }?.trim()
                            ?: latestPartial.trim()
                        if (spoken.isNotBlank()) {
                            showVoiceModal = false
                            voiceState = VoiceListeningState.Idle
                            latestOnResult(VoiceCommandParser.parse(spoken))
                        } else {
                            voiceState = VoiceListeningState.Error(
                                message = "Nessuna parola riconosciuta. Riprova parlando vicino al microfono.",
                                canUseSystemFallback = hasSystemVoiceIntentActivity(context)
                            )
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull { it.isNotBlank() }
                            ?.trim()
                        if (!partial.isNullOrBlank()) {
                            latestPartial = partial
                            val current = voiceState
                            if (current is VoiceListeningState.Listening) {
                                voiceState = current.copy(partialText = partial)
                            }
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                runCatching {
                    recognizer.startListening(buildSpeechRecognizerIntent(context, voicePrompt))
                }.onFailure {
                    voiceState = VoiceListeningState.Error(
                        message = unavailableMsg,
                        canUseSystemFallback = hasSystemVoiceIntentActivity(context)
                    )
                }

                onDispose {
                    runCatching { recognizer.cancel() }
                    runCatching { recognizer.destroy() }
                }
            }
        }
    }

    if (showVoiceModal) {
        VoiceSearchModal(
            state = voiceState,
            onDismiss = {
                showVoiceModal = false
                voiceState = VoiceListeningState.Idle
            },
            onRetry = {
                voiceState = VoiceListeningState.Listening()
                listenSessionId += 1
            },
            onUseSystemFallback = {
                showVoiceModal = false
                voiceState = VoiceListeningState.Idle
                if (!launchSystemFallback()) {
                    latestOnError(unavailableMsg)
                }
            }
        )
    }

    return remember(showVoiceModal) {
        VoiceSearchHandle(
            isListening = showVoiceModal,
            onLaunch = ::triggerVoiceSearch
        )
    }
}

private fun mapSpeechErrorToItalian(errorCode: Int): String = when (errorCode) {
    SpeechRecognizer.ERROR_AUDIO -> "Errore registrazione audio del microfono."
    SpeechRecognizer.ERROR_CLIENT -> "Riconoscimento vocale interrotto."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permesso microfono richiesto per la ricerca vocale."
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Connessione di rete assente o troppo lenta per il riconoscimento vocale."
    SpeechRecognizer.ERROR_NO_MATCH -> "Non ho capito. Riprova pronunciando il nome del canale, film o serie."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Servizio vocale occupato, riprova tra un attimo."
    SpeechRecognizer.ERROR_SERVER -> "Servizio di riconoscimento vocale temporaneamente non disponibile."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Nessun audio rilevato. Premi Riprova e parla vicino al telecomando."
    else -> "Impossibile completare la ricerca vocale."
}

/**
 * TV- and mobile-friendly circular Microphone trigger button with glowing teal focus ring.
 */
@Composable
fun VoiceSearchMicButton(
    isListening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val bgColor by animateColorAsState(
        targetValue = when {
            isListening -> AetherTeal
            isFocused -> AetherTealSubtle
            else -> Color.White.copy(alpha = 0.08f)
        },
        animationSpec = tween(150),
        label = "voice_btn_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isListening -> Color.White
            isFocused -> AetherTeal
            else -> AetherGlassBorder
        },
        animationSpec = tween(150),
        label = "voice_btn_border"
    )
    val iconTint = if (isListening) AetherOnTeal else if (isFocused) AetherTeal else AetherTextPrimary

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(
                width = if (isFocused || isListening) 1.6.dp else 1.dp,
                color = borderColor,
                shape = CircleShape
            )
            .dpadActivatable(
                onActivate = onClick,
                onFocusChange = { isFocused = it }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = AetherTeal),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
            contentDescription = stringResource(R.string.voice_search_label),
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Glassmorphic Android TV & Mobile voice listening dialog with reactive audio rings,
 * live partial transcription, smart voice command hints, and D-Pad navigable actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSearchModal(
    state: VoiceListeningState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onUseSystemFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryActionFocus = remember { FocusRequester() }
    val isError = state is VoiceListeningState.Error

    LaunchedEffect(isError) {
        runCatching { primaryActionFocus.requestFocus() }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val idlePulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_ring_pulse"
    )

    val rmsNormalized = when (state) {
        is VoiceListeningState.Listening -> (state.rmsDb / 10f).coerceIn(0f, 1f)
        is VoiceListeningState.Processing -> 0.35f
        else -> 0f
    }
    val animatedRms by animateFloatAsState(
        targetValue = rmsNormalized,
        animationSpec = tween(durationMillis = 120),
        label = "voice_rms"
    )

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .aetherGlass(shape = RoundedCornerShape(28.dp), alpha = 0.94f)
                .padding(horizontal = 26.dp, vertical = 24.dp)
                .testTag("voice_search_modal"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.voice_search_label),
                style = MaterialTheme.typography.titleMedium,
                color = AetherTeal,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Pulsing teal radial visualizer
            Box(
                modifier = Modifier.size(124.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(124.dp)) {
                    if (size.minDimension <= 1f) return@Canvas
                    val center = this.center
                    val maxRadius = size.minDimension / 2f
                    val ringColor = if (isError) AetherError else AetherTeal
                    if (state is VoiceListeningState.Listening || state is VoiceListeningState.Processing) {
                        val outerScale = (0.76f + animatedRms * 0.24f) * (0.94f + (idlePulse - 0.88f) * 0.25f)
                        val outerRadius = (maxRadius * outerScale).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(AetherTealGlow, Color.Transparent),
                                center = center,
                                radius = outerRadius
                            ),
                            radius = outerRadius
                        )
                        drawCircle(
                            color = ringColor.copy(alpha = 0.32f),
                            radius = maxRadius * (0.64f + animatedRms * 0.20f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else {
                        drawCircle(
                            color = ringColor.copy(alpha = 0.22f),
                            radius = maxRadius * 0.68f,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            if (isError) AetherError.copy(alpha = 0.20f) else AetherTeal
                        )
                        .border(
                            width = 2.dp,
                            color = if (isError) AetherError else Color.White.copy(alpha = 0.85f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (state) {
                            is VoiceListeningState.Error -> Icons.Rounded.MicOff
                            is VoiceListeningState.Processing -> Icons.Rounded.GraphicEq
                            else -> Icons.Rounded.Mic
                        },
                        contentDescription = stringResource(R.string.voice_search_label),
                        tint = if (isError) AetherError else AetherOnTeal,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val headlineText = when (state) {
                is VoiceListeningState.Listening -> stringResource(R.string.voice_search_listening)
                is VoiceListeningState.Processing -> stringResource(R.string.voice_search_processing)
                is VoiceListeningState.Error -> "Riconoscimento non riuscito"
                VoiceListeningState.Idle -> stringResource(R.string.voice_search_prompt)
            }
            Text(
                text = headlineText,
                style = MaterialTheme.typography.headlineSmall,
                color = AetherTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            val bodyText = when (state) {
                is VoiceListeningState.Listening -> state.partialText.ifBlank {
                    stringResource(R.string.voice_search_prompt)
                }
                is VoiceListeningState.Processing -> state.partialText.ifBlank {
                    stringResource(R.string.voice_search_processing)
                }
                is VoiceListeningState.Error -> state.message
                VoiceListeningState.Idle -> stringResource(R.string.voice_search_prompt)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aetherGlass(shape = RoundedCornerShape(16.dp), alpha = 0.88f)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = when {
                        state is VoiceListeningState.Error -> AetherError
                        state is VoiceListeningState.Listening && state.partialText.isNotBlank() -> AetherTeal
                        else -> AetherTextSecondary
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("voice_search_transcript")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick example commands so TV & mobile users know they can target tabs directly
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("\"Rai 1\"", "\"Film Dune\"", "\"Serie Breaking Bad\"", "\"Online Avatar\"").forEach { tip ->
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherTextMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, AetherGlassBorder, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state is VoiceListeningState.Error) {
                    AetherTvButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .focusRequester(primaryActionFocus)
                            .testTag("voice_search_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.voice_search_retry))
                    }

                    if (state.canUseSystemFallback) {
                        AetherTvOutlinedButton(
                            onClick = onUseSystemFallback,
                            modifier = Modifier.testTag("voice_search_system_fallback_button")
                        ) {
                            Text(
                                text = stringResource(R.string.voice_search_system_fallback),
                                maxLines = 1
                            )
                        }
                    }
                }

                AetherTvOutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .then(if (!isError) Modifier.focusRequester(primaryActionFocus) else Modifier)
                        .testTag("voice_search_cancel_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}
