package com.example.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * High-craft liquid glass surface modifier featuring a directional specular bevel border
 * inspired by Apple Music & Soda Music frosted depth layers.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = Color(0x9910131E),
    accentTint: Color = Color.White,
    borderWidth: Dp = 1.dp,
    highlightAlpha: Float = 0.24f
): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            colors = listOf(
                containerColor.copy(alpha = (containerColor.alpha + 0.08f).coerceAtMost(0.95f)),
                containerColor
            )
        )
    )
    .border(
        width = borderWidth,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = highlightAlpha),
                accentTint.copy(alpha = highlightAlpha * 0.55f),
                Color.White.copy(alpha = 0.05f)
            )
        ),
        shape = shape
    )

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}
