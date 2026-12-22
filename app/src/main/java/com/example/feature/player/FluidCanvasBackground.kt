package com.example.feature.player

import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.ObsidianBase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Commercial-grade living atmospheric backdrop combining:
 *  1. Full-bleed blurred album artwork crossfade (RenderEffect blur on Android 12+)
 *  2. Multi-layer orbiting Palette-extracted luminous mesh blobs breathing with live bass/vocal energy
 *  3. Calibrated cinematic legibility vignette preserving luminous depth while keeping text razor-sharp
 */
@Composable
fun FluidCanvasBackground(
    track: TrackEntity?,
    bassEnergy: Float,
    vocalEnergy: Float,
    isPlaying: Boolean,
    dimmedForBrowse: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryTarget = track?.let { Color(it.primaryColor) } ?: Color(0xFF0A244D)
    val secondaryTarget = track?.let { Color(it.secondaryColor) } ?: Color(0xFF0E6C85)
    val accentTarget = track?.let { Color(it.accentColor) } ?: Color(0xFF47F2D9)

    val animPrimary by animateColorAsState(primaryTarget, tween(900), label = "bg_primary")
    val animSecondary by animateColorAsState(secondaryTarget, tween(900), label = "bg_secondary")
    val animAccent by animateColorAsState(accentTarget, tween(900), label = "bg_accent")

    val bassPulse by animateFloatAsState(
        targetValue = if (isPlaying) bassEnergy else 0.06f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "bg_bass"
    )
    val vocalPulse by animateFloatAsState(
        targetValue = if (isPlaying) vocalEnergy else 0.04f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 190f),
        label = "bg_vocal"
    )
    val coverAlpha by animateFloatAsState(
        targetValue = if (dimmedForBrowse) 0.22f else 0.48f,
        animationSpec = tween(550),
        label = "bg_cover_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "bg_mesh_orbit")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_phase"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Full-bleed blurred album artwork light diffusion
        if (track != null) {
            Crossfade(
                targetState = track,
                animationSpec = tween(750),
                label = "bg_artwork_crossfade"
            ) { current ->
                val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(54.dp)
                } else {
                    Modifier
                }
                TrackArtworkImage(
                    track = current,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.22f + bassPulse * 0.05f)
                        .then(blurMod)
                        .alpha(coverAlpha)
                )
            }
        }

        // Layer 2: Living audio-reactive liquid light mesh + cinematic scrim
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val maxDim = maxOf(w, h)
            val intensity = if (dimmedForBrowse) 0.55f else 1.0f

            // Base obsidian tone wash
            drawRect(
                color = ObsidianBase.copy(alpha = if (dimmedForBrowse) 0.72f else 0.42f)
            )

            // Luminous drifting Orb 1 (Primary + Secondary harmonic swell)
            val o1 = Offset(
                x = w * (0.24f + 0.18f * cos(phase)),
                y = h * (0.20f + 0.10f * sin(phase * 1.2f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animSecondary.copy(alpha = (0.58f + bassPulse * 0.22f) * intensity),
                        animPrimary.copy(alpha = 0.24f * intensity),
                        Color.Transparent
                    ),
                    center = o1,
                    radius = maxDim * (0.64f + bassPulse * 0.15f)
                ),
                radius = maxDim * (0.64f + bassPulse * 0.15f),
                center = o1
            )

            // Luminous drifting Orb 2 (Accent vocal-reactive shimmer)
            val o2 = Offset(
                x = w * (0.78f + 0.16f * sin(phase * 0.85f + 1.4f)),
                y = h * (0.38f + 0.14f * cos(phase * 1.05f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animAccent.copy(alpha = (0.32f + vocalPulse * 0.25f) * intensity),
                        animSecondary.copy(alpha = 0.12f * intensity),
                        Color.Transparent
                    ),
                    center = o2,
                    radius = maxDim * (0.52f + vocalPulse * 0.12f)
                ),
                radius = maxDim * (0.52f + vocalPulse * 0.12f),
                center = o2
            )

            // Grounding lower-left ambient color pool
            val o3 = Offset(
                x = w * (0.26f + 0.12f * sin(phase * 0.65f + 2.8f)),
                y = h * (0.74f + 0.08f * cos(phase * 0.75f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animPrimary.copy(alpha = (0.48f + bassPulse * 0.16f) * intensity),
                        Color.Transparent
                    ),
                    center = o3,
                    radius = maxDim * 0.58f
                ),
                radius = maxDim * 0.58f,
                center = o3
            )

            // Editorial vertical vignette keeping top status bar & bottom typography effortlessly crisp
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to ObsidianBase.copy(alpha = if (dimmedForBrowse) 0.58f else 0.42f),
                        0.32f to Color.Transparent,
                        0.68f to ObsidianBase.copy(alpha = if (dimmedForBrowse) 0.72f else 0.52f),
                        1.0f to ObsidianBase.copy(alpha = 0.94f)
                    )
                )
            )
        }
    }
}
