package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AetherTeal
import com.example.ui.theme.AetherWhite

private val EpgDefaultGradientBrush = Brush.horizontalGradient(
    colors = listOf(AetherTeal, AetherWhite)
)

/**
 * Sleek rounded gradient progress bar used across EPG guides, channel cards,
 * watch history rows, and pause screensaver overlays.
 */
@Composable
fun EpgProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.5.dp,
    accentColor: Color = AetherTeal,
    useGradient: Boolean = true,
    activeBrush: Brush? = if (useGradient) EpgDefaultGradientBrush else null
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
    ) {
        if (clamped > 0f) {
            val fillModifier = Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .clip(CircleShape)
            Box(
                modifier = if (activeBrush != null) {
                    fillModifier.background(activeBrush)
                } else {
                    fillModifier.background(accentColor)
                }
            )
        }
    }
}
