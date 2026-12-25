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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.ObsidianBase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dual-mode Soda Music atmospheric canvas:
 *  - Player & Full-Screen Lyrics: Velvety, luminous muted album-color wash (图2 & 图5)
 *    with subtle breathing light gradients and crisp white typography legibility
 *  - Discover / Library / My: Clean, calm deep charcoal obsidian (图3 & 图4)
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
    val rawPrimary = track?.let { Color(it.primaryColor) } ?: Color(0xFF284B66)
    val rawSecondary = track?.let { Color(it.secondaryColor) } ?: Color(0xFF396582)
    val rawAccent = track?.let { Color(it.accentColor) } ?: Color(0xFF53B8CC)

    // Calibrate into Soda Music's signature velvety slate-toned album wash (never harsh neon, never pitch black)
    val washTop = lerp(rawSecondary, Color(0xFF18222C), 0.36f)
    val washMid = lerp(rawPrimary, Color(0xFF141C24), 0.32f)
    val washBottom = lerp(rawPrimary, Color(0xFF0E141B), 0.56f)

    val animTop by animateColorAsState(if (dimmedForBrowse) Color(0xFF0C0D10) else washTop, tween(750), label = "bg_top")
    val animMid by animateColorAsState(if (dimmedForBrowse) Color(0xFF0B0C0F) else washMid, tween(750), label = "bg_mid")
    val animBottom by animateColorAsState(if (dimmedForBrowse) Color(0xFF0A0B0E) else washBottom, tween(750), label = "bg_bottom")
    val animAccent by animateColorAsState(rawAccent, tween(800), label = "bg_accent")

    val bassPulse by animateFloatAsState(
        targetValue = if (isPlaying && !dimmedForBrowse) bassEnergy else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 190f),
        label = "bg_bass"
    )
    val vocalPulse by animateFloatAsState(
        targetValue = if (isPlaying && !dimmedForBrowse) vocalEnergy else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 180f),
        label = "bg_vocal"
    )
    val coverAlpha by animateFloatAsState(
        targetValue = if (dimmedForBrowse) 0.0f else 0.24f,
        animationSpec = tween(480),
        label = "bg_cover_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "bg_mesh_orbit")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_phase"
    )

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        // Layer 1: Velvety base vertical album-color wash
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to animTop,
                        0.52f to animMid,
                        1.0f to animBottom
                    )
                )
            )
        }

        // Layer 2: Soft RenderEffect-blurred cover diffusion (visible on Player & Lyrics only)
        if (track != null && coverAlpha > 0.01f) {
            Crossfade(
                targetState = track,
                animationSpec = tween(700),
                label = "bg_artwork_crossfade"
            ) { current ->
                val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(72.dp)
                } else {
                    Modifier
                }
                TrackArtworkImage(
                    track = current,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.28f + bassPulse * 0.035f)
                        .then(blurMod)
                        .alpha(coverAlpha)
                )
            }
        }

        // Layer 3: Subtle breathing ambient light + gentle readability vignette
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!dimmedForBrowse) {
                val w = size.width
                val h = size.height
                val maxDim = maxOf(w, h)

                val o1 = Offset(
                    x = w * (0.28f + 0.14f * cos(phase)),
                    y = h * (0.24f + 0.08f * sin(phase * 1.1f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animAccent.copy(alpha = 0.14f + bassPulse * 0.12f),
                            Color.Transparent
                        ),
                        center = o1,
                        radius = maxDim * 0.56f
                    ),
                    radius = maxDim * 0.56f,
                    center = o1
                )

                val o2 = Offset(
                    x = w * (0.76f + 0.12f * sin(phase * 0.8f + 1.2f)),
                    y = h * (0.58f + 0.10f * cos(phase * 0.9f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animTop.copy(alpha = 0.22f + vocalPulse * 0.10f),
                            Color.Transparent
                        ),
                        center = o2,
                        radius = maxDim * 0.50f
                    ),
                    radius = maxDim * 0.50f,
                    center = o2
                )

                // Soft legibility scrim at top & bottom keeping album color velvety & luminous
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianBase.copy(alpha = 0.24f),
                            0.25f to Color.Transparent,
                            0.72f to ObsidianBase.copy(alpha = 0.20f),
                            1.0f to ObsidianBase.copy(alpha = 0.46f)
                        )
                    )
                )
            }
        }
    }
}
