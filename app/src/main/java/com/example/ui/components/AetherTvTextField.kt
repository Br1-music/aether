package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AetherGlassBorder
import com.example.ui.theme.AetherGlassPanel
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherTealSubtle
import com.example.ui.theme.AetherTextMuted
import com.example.ui.theme.AetherTextPrimary
import com.example.ui.theme.AetherTextSecondary
import com.example.ui.theme.aetherGlass
import com.example.ui.theme.aetherTextFieldColors

/**
 * TV / Fire Stick–safe click-to-edit TextField:
 * - While browsing with a D-Pad remote, renders a focusable frosted display field instead of a live
 *   IME input so scrolling past fields NEVER auto-opens the soft keyboard or slows down navigation.
 * - Pressing OK / Enter / Center (or tapping on touchscreens) explicitly enters Edit Mode, focuses
 *   the real [OutlinedTextField], and opens the soft keyboard.
 * - Pressing Done / Search, Back / Escape, or tapping the confirm check closes the keyboard, exits
 *   Edit Mode, and returns D-Pad focus cleanly back onto the field container.
 */
@Composable
fun AetherTvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    isPassword: Boolean = false,
    singleLine: Boolean = true,
    shape: Shape = RoundedCornerShape(14.dp),
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingBrowseContent: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    onImeSubmit: (() -> Unit)? = null,
    browseFocusRequester: FocusRequester = remember { FocusRequester() }
) {
    var isEditing by remember { mutableStateOf(false) }
    var isBrowseFocused by remember { mutableStateOf(false) }
    var hasSeenEditorFocus by remember { mutableStateOf(false) }
    var restoreFocusToBrowse by remember { mutableStateOf(false) }

    val editFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun exitEditMode(triggerSubmit: Boolean = false) {
        if (!isEditing) return
        keyboardController?.hide()
        isEditing = false
        hasSeenEditorFocus = false
        restoreFocusToBrowse = true
        if (triggerSubmit) {
            onImeSubmit?.invoke()
        }
    }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            hasSeenEditorFocus = false
            runCatching { editFocusRequester.requestFocus() }
            keyboardController?.show()
        } else if (restoreFocusToBrowse) {
            restoreFocusToBrowse = false
            runCatching { browseFocusRequester.requestFocus() }
        }
    }

    if (isEditing) {
        BackHandler(enabled = true) {
            exitEditMode(triggerSubmit = false)
        }

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = label?.let { { Text(it, color = Color.White) } },
            placeholder = if (placeholder.isNotBlank()) {
                {
                    Text(
                        text = placeholder,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else null,
            leadingIcon = leadingIcon,
            trailingIcon = {
                IconButton(
                    onClick = { exitEditMode(triggerSubmit = true) },
                    modifier = Modifier.testTag("aether_tv_textfield_done_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Conferma testo",
                        tint = AetherTeal
                    )
                }
            },
            singleLine = singleLine,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = keyboardOptions,
            keyboardActions = KeyboardActions(
                onDone = { exitEditMode(triggerSubmit = true) },
                onSearch = { exitEditMode(triggerSubmit = true) },
                onGo = { exitEditMode(triggerSubmit = true) },
                onSend = { exitEditMode(triggerSubmit = true) }
            ),
            colors = aetherTextFieldColors(),
            shape = shape,
            modifier = modifier
                .focusRequester(editFocusRequester)
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        hasSeenEditorFocus = true
                    } else if (hasSeenEditorFocus) {
                        keyboardController?.hide()
                        isEditing = false
                        hasSeenEditorFocus = false
                    }
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyUp &&
                        (keyEvent.key == Key.Back || keyEvent.key == Key.Escape)
                    ) {
                        exitEditMode(triggerSubmit = false)
                        true
                    } else {
                        false
                    }
                }
        )
    } else {
        val displayValue = when {
            value.isNotEmpty() && isPassword -> "•".repeat(value.length.coerceAtMost(18))
            value.isNotEmpty() -> value
            else -> placeholder.ifBlank { "Premi OK per inserire…" }
        }
        val isEmpty = value.isEmpty()

        Row(
            modifier = modifier
                .defaultMinSize(minHeight = 56.dp)
                .aetherGlass(
                    shape = shape,
                    focused = isBrowseFocused,
                    alpha = 1f,
                    borderWidth = if (isBrowseFocused) 1.6.dp else 0.6.dp
                )
                .focusRequester(browseFocusRequester)
                .dpadActivatable(
                    onActivate = { isEditing = true },
                    onFocusChange = { isBrowseFocused = it }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = AetherTeal),
                    role = Role.Button,
                    onClick = { isEditing = true }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (leadingIcon != null) {
                leadingIcon()
            }

            Column(modifier = Modifier.weight(1f)) {
                if (!label.isNullOrBlank()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBrowseFocused) AetherTeal else AetherTextSecondary,
                        fontWeight = if (isBrowseFocused) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isEmpty) AetherTextMuted else AetherTextPrimary,
                    maxLines = if (singleLine) 1 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (trailingBrowseContent != null) {
                trailingBrowseContent()
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isBrowseFocused) AetherTeal.copy(alpha = 0.18f)
                        else Color.White.copy(alpha = 0.06f)
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Premi OK per modificare",
                    tint = if (isBrowseFocused) AetherTeal else AetherTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                if (isBrowseFocused) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
