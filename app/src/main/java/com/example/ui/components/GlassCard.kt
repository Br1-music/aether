package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ui.theme.aetherGlass

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    alpha: Float = 1f,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    if (onClick == null) {
        Box(
            modifier = modifier.aetherGlass(
                shape = shape,
                focused = false,
                alpha = alpha,
                borderWidth = 0.6.dp
            ),
            content = content
        )
        return
    }

    var isFocused by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1.0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 1150f),
        label = "card_scale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    val interactiveModifier = modifier
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .aetherGlass(
            shape = shape,
            focused = isFocused,
            alpha = alpha,
            borderWidth = if (isFocused) 1.6.dp else 0.6.dp
        )
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .onKeyEvent { event ->
            if (event.type == KeyEventType.KeyUp) {
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        onClick()
                        true
                    }
                    Key.Menu, Key.Bookmark -> {
                        if (onLongClick != null) {
                            onLongClick()
                            true
                        } else false
                    }
                    else -> false
                }
            } else {
                false
            }
        }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick
        )

    Box(modifier = interactiveModifier, content = content)
}
