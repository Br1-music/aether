package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassBorderSubtle
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherSurface
import com.example.ui.theme.AetherSurfaceElevated
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.AetherWhite
import com.example.ui.theme.aetherLiquidGlassPill

private val InlineSearchPillShape = RoundedCornerShape(50)
private val InlineResultsBadgeShape = RoundedCornerShape(50)

/**
 * Pure inline, zero-popup, filter-as-you-type search bar used across Film, Serie TV,
 * TV in diretta, Player Channels overlay, Guida TV, Home, and Online Discover.
 *
 * - Never opens any Dialog, Popup, or floating history dropdown window.
 * - Invokes [onQueryChange] immediately on every keystroke so catalog results update live
 *   directly below without requiring the user to press Enter.
 * - Pressing Down or IME Search/Done dismisses the soft keyboard and moves focus smoothly
 *   into [downFocusRequester] (the filtered results list/grid).
 */
@Composable
fun AetherInlineSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Scrivi per filtrare…",
    resultsCount: Int? = null,
    autoFocus: Boolean = false,
    onSubmit: () -> Unit = {},
    onClose: (() -> Unit)? = null,
    onVoiceSearchClick: (() -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    downFocusRequester: FocusRequester = FocusRequester.Default,
    leftFocusRequester: FocusRequester = FocusRequester.Default,
    inputTestTag: String = "inline_search_input"
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun moveFocusToResults() {
        runCatching { keyboardController?.hide() }
        onSubmit()
        if (downFocusRequester != FocusRequester.Default) {
            val moved = runCatching {
                downFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (!moved) {
                runCatching { focusManager.clearFocus() }
            }
        } else {
            runCatching { focusManager.clearFocus() }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .aetherLiquidGlassPill(
                shape = InlineSearchPillShape,
                focused = isFocused,
                selected = query.isNotBlank(),
                alpha = 1f,
                borderWidth = if (isFocused) 1.6.dp else 0.6.dp
            )
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Cerca",
            tint = when {
                isFocused -> com.example.ui.theme.AetherPillFocusedInk
                query.isNotBlank() -> AetherTeal
                else -> AetherTextMuted
            },
            modifier = Modifier.size(19.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 36.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isFocused) com.example.ui.theme.AetherPillFocusedInk.copy(alpha = 0.62f) else AetherTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTextPrimary,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(if (isFocused) com.example.ui.theme.AetherIndigo else AetherTeal),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { moveFocusToResults() },
                    onDone = { moveFocusToResults() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .focusProperties {
                        if (downFocusRequester != FocusRequester.Default) {
                            down = downFocusRequester
                        }
                        if (leftFocusRequester != FocusRequester.Default && query.isEmpty()) {
                            left = leftFocusRequester
                        }
                    }
                    .onFocusChanged { state ->
                        isFocused = state.isFocused
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            when (keyEvent.key) {
                                Key.DirectionDown -> {
                                    moveFocusToResults()
                                    true
                                }
                                Key.DirectionLeft -> {
                                    if (query.isEmpty() && leftFocusRequester != FocusRequester.Default) {
                                        keyboardController?.hide()
                                        runCatching { leftFocusRequester.requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                }
                                Key.Escape, Key.Back -> {
                                    runCatching { keyboardController?.hide() }
                                    if (onClose != null) {
                                        onClose()
                                    } else {
                                        runCatching { focusManager.clearFocus() }
                                    }
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }
                    .testTag(inputTestTag)
            )
        }

        if (resultsCount != null && query.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(InlineResultsBadgeShape)
                    .background(
                        when {
                            isFocused -> com.example.ui.theme.AetherIndigo.copy(alpha = 0.14f)
                            resultsCount > 0 -> AetherTeal.copy(alpha = 0.18f)
                            else -> Color.White.copy(alpha = 0.08f)
                        },
                        InlineResultsBadgeShape
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("${inputTestTag}_count")
            ) {
                Text(
                    text = if (resultsCount == 1) "1 risultato" else "$resultsCount risultati",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isFocused -> com.example.ui.theme.AetherPillFocusedInk
                        resultsCount > 0 -> AetherTeal
                        else -> AetherTextSecondary
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        if (query.isNotEmpty()) {
            IconButton(
                onClick = {
                    onQueryChange("")
                    runCatching { focusRequester.requestFocus() }
                },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("search_clear_input_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Pulisci ricerca",
                    tint = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (onVoiceSearchClick != null) {
            IconButton(
                onClick = {
                    keyboardController?.hide()
                    onVoiceSearchClick()
                },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("search_bar_voice_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Ricerca Vocale",
                    tint = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherTeal,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (onClose != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (isFocused) com.example.ui.theme.AetherIndigo.copy(alpha = 0.14f)
                        else Color.White.copy(alpha = 0.10f),
                        CircleShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = AetherTeal),
                        role = Role.Button,
                        onClick = {
                            keyboardController?.hide()
                            onClose()
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("${inputTestTag}_close"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Chiudi",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFocused) com.example.ui.theme.AetherPillFocusedInk else AetherWhite,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Compatibility wrapper preserving existing call sites while strictly rendering inline
 * with live-as-you-type filtering and ZERO popups / floating history dropdowns.
 */
@Composable
fun GlassSearchBarWithHistory(
    query: String,
    searchHistory: List<String>,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Cerca canali, film o serie…",
    onVoiceSearchClick: (() -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    downFocusRequester: FocusRequester = FocusRequester.Default,
    leftFocusRequester: FocusRequester = FocusRequester.Default
) {
    // Keep parameters for binary/source compatibility; never render a Popup dropdown.
    AetherInlineSearchBar(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = placeholder,
        autoFocus = false,
        onSubmit = {
            if (query.isNotBlank()) {
                onSubmitQuery(query)
            }
        },
        onVoiceSearchClick = onVoiceSearchClick,
        focusRequester = focusRequester,
        downFocusRequester = downFocusRequester,
        leftFocusRequester = leftFocusRequester,
        inputTestTag = "home_search_input",
        modifier = modifier
    )
}
