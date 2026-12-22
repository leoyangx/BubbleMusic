package com.example.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.dsp.AudioTelemetry
import com.example.data.local.LrcParser
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassDark65
import com.example.ui.theme.GlassWhite24
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SodaCoral
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Three-mode sculptural center stage:
 *  1. COVER  — Editorial large-format album art with glowing aura + 2-line synced lyric teaser
 *  2. VINYL  — Physical grooved vinyl record spinning continuously + articulated metallic tonearm
 *  3. LYRICS — Full-screen Apple-Music/Soda-grade edge-faded interactive synced lyrics
 */
@Composable
fun InteractivePlayerStage(
    track: TrackEntity,
    isActivePage: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    stageMode: StageDisplayMode,
    telemetry: AudioTelemetry,
    onTogglePlayPause: () -> Unit,
    onDoubleTapHeart: () -> Unit,
    onExpandLyrics: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accentColor = Color(track.accentColor)
    var heartBurstPos by remember { mutableStateOf<Offset?>(null) }
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(track.id) {
                detectTapGestures(
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                    onDoubleTap = { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDoubleTapHeart()
                        heartBurstPos = offset
                        scope.launch {
                            heartScale.snapTo(0.28f)
                            heartAlpha.snapTo(1f)
                            launch {
                                heartScale.animateTo(
                                    1.48f,
                                    spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                                )
                            }
                            heartAlpha.animateTo(0f, tween(680, delayMillis = 120))
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = stageMode,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(initialScale = 0.95f, animationSpec = tween(260))) togetherWith
                    (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)))
            },
            label = "stage_3mode_switch"
        ) { mode ->
            val liveTelemetry = if (isActivePage) telemetry else AudioTelemetry()
            val livePlaying = isPlaying && isActivePage
            val livePos = if (isActivePage) positionMs else 0L

            when (mode) {
                StageDisplayMode.COVER -> EditorialCoverStage(
                    track = track,
                    isPlaying = livePlaying,
                    positionMs = livePos,
                    accentColor = accentColor,
                    telemetry = liveTelemetry,
                    onTapLyricTeaser = onExpandLyrics
                )
                StageDisplayMode.VINYL -> VinylTurntableStage(
                    track = track,
                    isPlaying = livePlaying,
                    accentColor = accentColor,
                    telemetry = liveTelemetry
                )
                StageDisplayMode.LYRICS -> ImmersiveLyricsStage(
                    track = track,
                    positionMs = livePos,
                    accentColor = accentColor,
                    telemetry = liveTelemetry,
                    onSeekTo = onSeekTo
                )
            }
        }

        // Floating multi-glow heart burst at exact touch coordinates
        val pos = heartBurstPos
        if (pos != null && heartAlpha.value > 0.01f) {
            val halfPx = with(LocalDensity.current) { 46.dp.toPx() }
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = SodaCoral,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset((pos.x - halfPx).roundToInt(), (pos.y - halfPx).roundToInt()) }
                    .size(92.dp)
                    .scale(heartScale.value)
                    .alpha(heartAlpha.value)
            )
        }
    }
}

@Composable
private fun EditorialCoverStage(
    track: TrackEntity,
    isPlaying: Boolean,
    positionMs: Long,
    accentColor: Color,
    telemetry: AudioTelemetry,
    onTapLyricTeaser: () -> Unit
) {
    val coverScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f + telemetry.bassEnergy * 0.028f else 0.92f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 250f),
        label = "editorial_cover_scale"
    )
    val lyricLines = remember(track.id, track.lrcContent) { LrcParser.parse(track.lrcContent) }
    val activeIdx = LrcParser.activeLineIndex(lyricLines, positionMs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 296.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            // Subtle breathing outer acoustic halo
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.49f
                val pulse = if (isPlaying) telemetry.bassEnergy else 0f
                drawCircle(
                    color = accentColor.copy(alpha = 0.14f + pulse * 0.20f),
                    radius = baseR * (1.05f + pulse * 0.10f),
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize(0.89f)
                    .scale(coverScale)
                    .shadow(
                        elevation = 32.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = accentColor,
                        spotColor = accentColor
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                accentColor.copy(alpha = 0.25f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
            ) {
                TrackArtworkImage(track = track, modifier = Modifier.fillMaxSize())

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isPlaying,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.84f),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.84f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(GlassDark65)
                            .border(1.dp, GlassWhite24, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = InkPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Soda-Music signature 2-line synced lyric teaser right below the cover
        if (lyricLines.isNotEmpty() && activeIdx >= 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onTapLyricTeaser)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedContent(
                    targetState = lyricLines[activeIdx].text,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "teaser_lyric_line"
                ) { currentText ->
                    Text(
                        text = currentText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary.copy(alpha = 0.96f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val nextLine = lyricLines.getOrNull(activeIdx + 1)?.text
                if (nextLine != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = nextLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            HarmonicSpectrumRibbon(
                bands = telemetry.bands,
                accentColor = accentColor,
                isPlaying = isPlaying,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxWidth()
                    .height(28.dp)
            )
        }
    }
}

/**
 * Physical grooved vinyl turntable with continuous inertial rotation (freezes cleanly on pause)
 * and a spring-articulated metallic tonearm.
 */
@Composable
private fun VinylTurntableStage(
    track: TrackEntity,
    isPlaying: Boolean,
    accentColor: Color,
    telemetry: AudioTelemetry
) {
    var discAngle by remember(track.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, track.id) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            // ~22 deg/sec smooth 33rpm studio turntable rotation
            discAngle = (discAngle + dtSec * 22f) % 360f
        }
    }

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying) 0f else -26f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 170f),
        label = "tonearm_swing"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            // Grooved vinyl disc + anisotropic specular light sweep
            Canvas(
                modifier = Modifier
                    .fillMaxSize(0.90f)
                    .shadow(28.dp, CircleShape, ambientColor = accentColor, spotColor = accentColor)
            ) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f

                // Outer obsidian vinyl body
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF171A22), Color(0xFF0A0B10), Color(0xFF151822)),
                        center = c,
                        radius = r
                    ),
                    radius = r,
                    center = c
                )

                // Anisotropic brushed light reflection on vinyl surface
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent,
                            accentColor.copy(alpha = 0.14f + telemetry.bassEnergy * 0.12f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = c
                    ),
                    radius = r * 0.96f,
                    center = c
                )

                // Concentric micro-grooves
                for (i in 1..11) {
                    val frac = 0.44f + i * 0.046f
                    drawCircle(
                        color = Color.White.copy(alpha = if (i % 3 == 0) 0.08f else 0.035f),
                        radius = r * frac,
                        center = c,
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                }

                // Metallic rim bevel
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = r - 1.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // Rotating center album label + spindle hole
            Box(
                modifier = Modifier
                    .fillMaxSize(0.54f)
                    .rotate(discAngle)
                    .clip(CircleShape)
                    .border(2.5.dp, Color(0xFF0A0B10), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                TrackArtworkImage(track = track, modifier = Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(ObsidianBase)
                        .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                )
            }

            // Articulated Metallic Tonearm pivoted at top-right corner
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pivot = Offset(size.width * 0.86f, size.height * 0.12f)
                rotate(degrees = tonearmAngle, pivot = pivot) {
                    // Counterweight & metallic arm shaft
                    val elbow = Offset(pivot.x - size.width * 0.04f, pivot.y + size.height * 0.28f)
                    val tip = Offset(elbow.x - size.width * 0.14f, elbow.y + size.height * 0.13f)

                    drawLine(
                        brush = Brush.linearGradient(listOf(Color(0xFFE4E9F4), Color(0xFF8B95AA))),
                        start = pivot,
                        end = elbow,
                        strokeWidth = 4.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.linearGradient(listOf(Color(0xFFD5DCEB), Color(0xFF9EA8BE))),
                        start = elbow,
                        end = tip,
                        strokeWidth = 3.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Stylus headshell cartridge with glowing accent tip
                    drawCircle(
                        color = Color(0xFF202534),
                        radius = 7.dp.toPx(),
                        center = tip
                    )
                    drawCircle(
                        color = if (isPlaying) accentColor else InkMuted,
                        radius = 3.dp.toPx(),
                        center = tip
                    )
                }
                // Pivot gimbal hub
                drawCircle(color = Color(0xFF2A3042), radius = 14.dp.toPx(), center = pivot)
                drawCircle(color = Color(0xFFD5DCEB), radius = 8.dp.toPx(), center = pivot)
                drawCircle(color = Color(0xFF131722), radius = 3.dp.toPx(), center = pivot)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HarmonicSpectrumRibbon(
            bands = telemetry.bands,
            accentColor = accentColor,
            isPlaying = isPlaying,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth()
                .height(26.dp)
        )
    }
}

@Composable
private fun ImmersiveLyricsStage(
    track: TrackEntity,
    positionMs: Long,
    accentColor: Color,
    telemetry: AudioTelemetry,
    onSeekTo: (Long) -> Unit
) {
    val lyricLines = remember(track.id, track.lrcContent) { LrcParser.parse(track.lrcContent) }

    if (lyricLines.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            HarmonicSpectrumRibbon(
                bands = telemetry.bands,
                accentColor = accentColor,
                isPlaying = true,
                barMaxHeightFraction = 0.94f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val activeIdx = LrcParser.activeLineIndex(lyricLines, positionMs)
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = 86.dp, horizontal = 26.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(360.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.18f to Color.Black,
                            0.82f to Color.Black,
                            1.0f to Color.Transparent
                        )
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        itemsIndexed(lyricLines, key = { idx, l -> "${l.timeMs}_$idx" }) { index, line ->
            val isCurrent = index == activeIdx
            val scale by animateFloatAsState(
                targetValue = if (isCurrent) 1.02f else 0.88f,
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                label = "lrc_scale"
            )
            val alpha by animateFloatAsState(
                targetValue = if (isCurrent) 1.0f else 0.36f,
                animationSpec = tween(260),
                label = "lrc_alpha"
            )
            Text(
                text = line.text,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = 34.sp
                ),
                color = if (isCurrent) InkPrimary else accentColor.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(scale)
                    .alpha(alpha)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSeekTo(line.timeMs) }
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            )
        }
    }
}

@Composable
fun HarmonicSpectrumRibbon(
    bands: List<Float>,
    accentColor: Color,
    isPlaying: Boolean,
    barMaxHeightFraction: Float = 0.90f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = bands.size.coerceAtLeast(1)
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
        val minBarH = 3.dp.toPx()
        val maxBarH = size.height * barMaxHeightFraction

        for (i in 0 until count) {
            val energy = if (isPlaying) bands[i] else 0.05f
            val h = (minBarH + energy * (maxBarH - minBarH)).coerceAtLeast(minBarH)
            val x = i * (barWidth + gap)
            val y = (size.height - h) / 2f
            val alpha = if (isPlaying) (0.32f + energy * 0.68f).coerceIn(0.28f, 1f) else 0.20f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = alpha), accentColor.copy(alpha = alpha * 0.85f)),
                    startY = y,
                    endY = y + h
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
