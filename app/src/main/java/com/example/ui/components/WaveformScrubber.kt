package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.design.formatDurationMs
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import kotlin.math.abs
import kotlin.math.sin

/**
 * Sculpted 48-bar musical waveform scrubber.
 * Generates a unique organic rhythmic envelope per track, illuminates played bars
 * with a glowing accent gradient, breathes subtly at the playhead with live RMS energy,
 * and maintains a full 48.dp touch hit target.
 */
@Composable
fun WaveformScrubber(
    trackId: String,
    positionMs: Long,
    durationMs: Long,
    rmsEnergy: Float,
    accentColor: Color,
    qualityBadge: String,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    // Deterministic, aesthetically rhythmic 48-bar musical contour per track
    val barHeights = remember(trackId) {
        val seed = (trackId.hashCode() and 0x7FFFFFFF).toDouble()
        List(48) { i ->
            val x = i / 47.0
            val arch = 0.35 + 0.65 * sin(x * Math.PI)
            val groove = 0.5 + 0.5 * sin(i * 0.72 + seed * 0.013) * sin(i * 1.41 + seed * 0.007)
            val detail = 0.16 * abs(sin(i * 2.7 + seed * 0.03))
            (0.22 + (arch * 0.55 + groove * 0.35 + detail) * 0.72).toFloat().coerceIn(0.18f, 1.0f)
        }
    }

    val displayFraction = if (isDragging) dragFraction else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayPosMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1.0f,
        animationSpec = tween(160),
        label = "waveform_drag_scale"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(160))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${formatDurationMs(displayPosMs)} / ${formatDurationMs(safeDuration)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("playback_waveform_scrubber")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekTo((frac * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            onSeekTo((dragFraction * safeDuration).toLong())
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            ) {
                val count = barHeights.size
                val gap = 2.6.dp.toPx()
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1.8.dp.toPx())
                val playheadX = size.width * displayFraction
                val maxH = size.height * (0.78f * dragScale).coerceAtMost(1.0f)

                for (i in 0 until count) {
                    val x = i * (barW + gap)
                    val barCenterX = x + barW * 0.5f
                    val distToHead = abs(barCenterX - playheadX) / (size.width * 0.08f)
                    val headBoost = if (distToHead < 1f) (1f - distToHead) * (0.14f + rmsEnergy * 0.28f) else 0f
                    val h = (barHeights[i] + headBoost).coerceIn(0.18f, 1.0f) * maxH
                    val top = (size.height - h) / 2f
                    val isPlayed = barCenterX <= playheadX

                    if (isPlayed) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White, accentColor),
                                startY = top,
                                endY = top + h
                            ),
                            topLeft = Offset(x, top),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    } else {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(x, top),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDurationMs(displayPosMs),
                style = MaterialTheme.typography.labelMedium,
                color = InkMuted
            )
            Text(
                text = qualityBadge,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = 0.90f)
            )
            Text(
                text = formatDurationMs(safeDuration),
                style = MaterialTheme.typography.labelMedium,
                color = InkMuted
            )
        }
    }
}
