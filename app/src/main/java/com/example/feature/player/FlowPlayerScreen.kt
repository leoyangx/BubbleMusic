package com.example.feature.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.liquidGlass
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.data.local.TrackEntity
import com.example.ui.components.WaveformScrubber
import com.example.ui.theme.GlassDark65
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaCoral
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.absoluteValue

/**
 * Soda-Music-caliber full-screen vertical swipe player featuring:
 *  - Top Scene/Mood Channel Strip + Stage View Switcher (氛围 / 黑胶 / 歌词)
 *  - Smooth depth-parallax VerticalPager
 *  - Right-edge ergonomic thumb rail (Favorite, Mastering DSP, Add to Playlist, Queue, More)
 *  - Sculpted 48-bar Waveform Scrubber
 */
@Composable
fun FlowPlayerScreen(
    uiState: PlayerUiState,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    bottomNavClearance: Dp,
    onSelectChannel: (FlowChannel) -> Unit,
    onCycleStageMode: () -> Unit,
    onSetStageMode: (StageDisplayMode) -> Unit,
    onPageSettled: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onDoubleTapHeart: (TrackEntity) -> Unit,
    onOpenDspSheet: () -> Unit,
    onOpenAddToPlaylist: (TrackEntity) -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tracks = uiState.queueTracks
    if (tracks.isEmpty()) return

    val safeTargetIndex = uiState.currentIndex.coerceIn(0, tracks.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeTargetIndex,
        pageCount = { tracks.size }
    )

    LaunchedEffect(safeTargetIndex, tracks.size) {
        if (pagerState.currentPage != safeTargetIndex && safeTargetIndex in tracks.indices) {
            pagerState.animateScrollToPage(safeTargetIndex)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled -> onPageSettled(settled) }
    }

    val activeTrack = tracks.getOrElse(pagerState.currentPage) { tracks.first() }
    val activeAccent = Color(activeTrack.accentColor)

    Box(modifier = modifier.fillMaxSize()) {
        // Vertical Swipe Track Flow
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .testTag("flow_vertical_pager")
        ) { pageIndex ->
            val track = tracks[pageIndex]
            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
            val pScale = (1f - pageOffset * 0.08f).coerceIn(0.88f, 1f)
            val pAlpha = (1f - pageOffset * 0.45f).coerceIn(0.32f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pScale
                        scaleY = pScale
                        alpha = pAlpha
                    }
                    .statusBarsPadding()
                    .padding(top = 64.dp, bottom = bottomNavClearance + 158.dp)
            ) {
                InteractivePlayerStage(
                    track = track,
                    isActivePage = pageIndex == uiState.currentIndex,
                    isPlaying = uiState.isPlaying,
                    positionMs = uiState.positionMs,
                    stageMode = uiState.stageMode,
                    telemetry = telemetry,
                    onTogglePlayPause = onTogglePlayPause,
                    onDoubleTapHeart = { onDoubleTapHeart(track) },
                    onExpandLyrics = { onSetStageMode(StageDisplayMode.LYRICS) },
                    onSeekTo = onSeekTo
                )
            }
        }

        // Top Floating Header: Soda-Style Channel Tabs + Stage Mode Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                contentPadding = PaddingValues(start = 18.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(FlowChannel.entries, key = { it.name }) { channel ->
                    val selected = uiState.activeChannel == channel
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .testTag("flow_channel_${channel.name}")
                            .clickable { onSelectChannel(channel) }
                            .padding(horizontal = 10.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = channel.label,
                            style = if (selected) {
                                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            color = if (selected) InkPrimary else InkMuted
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(width = if (selected) 16.dp else 0.dp, height = 2.5.dp)
                                .clip(CircleShape)
                                .background(activeAccent)
                        )
                    }
                }
            }

            // Compact 3-mode stage cycle pill (氛围 / 黑胶 / 歌词)
            val (modeIcon, modeLabel) = when (uiState.stageMode) {
                StageDisplayMode.COVER -> Icons.Rounded.PhotoLibrary to stringResource(R.string.mode_cover)
                StageDisplayMode.VINYL -> Icons.Rounded.Album to stringResource(R.string.mode_vinyl)
                StageDisplayMode.LYRICS -> Icons.Rounded.Lyrics to stringResource(R.string.mode_lyrics)
            }
            Row(
                modifier = Modifier
                    .padding(end = 16.dp)
                    .height(48.dp)
                    .liquidGlass(shape = CircleShape, accentTint = activeAccent, highlightAlpha = 0.22f)
                    .testTag("flow_stage_mode_pill")
                    .clickable(onClick = onCycleStageMode)
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = modeIcon,
                    contentDescription = null,
                    tint = activeAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary
                )
            }
        }

        // Bottom Editorial Metadata + Ergonomic Right Action Rail + Waveform Scrubber
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(start = 20.dp, end = 12.dp, bottom = bottomNavClearance + 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp, bottom = 10.dp)
                ) {
                    // Mood & Codec micro-pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeTrack.moodTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = activeAccent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(activeAccent.copy(alpha = 0.16f))
                                .border(0.8.dp, activeAccent.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                        if (uiState.sleepTimerRemainingSec != null) {
                            val mins = (uiState.sleepTimerRemainingSec + 59) / 60
                            Text(
                                text = "定时 ${mins}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(GlassDark65)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeTrack.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${activeTrack.artist} · ${activeTrack.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Right-edge Soda thumb rail (all buttons >= 48.dp touch target)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val heartScale by animateFloatAsState(
                        targetValue = if (activeTrack.isFavorite) 1.14f else 1.0f,
                        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                        label = "flow_heart_scale"
                    )
                    RailIconWithLabel(
                        icon = if (activeTrack.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        tint = if (activeTrack.isFavorite) SodaCoral else InkPrimary,
                        caption = null,
                        contentDescription = stringResource(R.string.cd_favorite),
                        testTagName = "flow_favorite_btn",
                        iconModifier = Modifier.scale(heartScale),
                        onClick = { onToggleFavorite(activeTrack) }
                    )
                    RailIconWithLabel(
                        icon = Icons.Rounded.Equalizer,
                        tint = if (dspConfig.isEffectivelyActive) activeAccent else InkPrimary,
                        caption = if (dspConfig.isEffectivelyActive) dspConfig.preset.shortTitle else "原声",
                        contentDescription = stringResource(R.string.cd_dsp),
                        testTagName = "flow_dsp_btn",
                        highlighted = dspConfig.isEffectivelyActive,
                        highlightColor = activeAccent,
                        onClick = onOpenDspSheet
                    )
                    RailIconWithLabel(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        tint = InkPrimary,
                        caption = null,
                        contentDescription = stringResource(R.string.cd_playlist),
                        testTagName = "flow_add_playlist_btn",
                        onClick = { onOpenAddToPlaylist(activeTrack) }
                    )
                    RailIconWithLabel(
                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        tint = InkPrimary,
                        caption = null,
                        contentDescription = stringResource(R.string.cd_queue),
                        testTagName = "flow_queue_btn",
                        onClick = onOpenQueueSheet
                    )
                    RailIconWithLabel(
                        icon = Icons.Rounded.Tune,
                        tint = InkPrimary,
                        caption = null,
                        contentDescription = stringResource(R.string.cd_more),
                        testTagName = "flow_more_btn",
                        onClick = onOpenMoreSheet
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            val badgeText = if (dspConfig.isEffectivelyActive) {
                "${activeTrack.formatBadge} · ${dspConfig.preset.badge} · ${dspConfig.outputDevice.label}"
            } else {
                "${activeTrack.formatBadge} · DIRECT"
            }

            WaveformScrubber(
                trackId = activeTrack.id,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                rmsEnergy = if (uiState.isPlaying) telemetry.rmsLevel else 0f,
                accentColor = activeAccent,
                qualityBadge = badgeText,
                onSeekTo = onSeekTo,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

@Composable
private fun RailIconWithLabel(
    icon: ImageVector,
    tint: Color,
    caption: String?,
    contentDescription: String,
    testTagName: String,
    highlighted: Boolean = false,
    highlightColor: Color = Color.White,
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTagName)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (highlighted) highlightColor.copy(alpha = 0.20f) else GlassDark65)
                    .border(
                        width = 1.dp,
                        color = if (highlighted) highlightColor.copy(alpha = 0.54f) else GlassWhite16,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = iconModifier.size(21.dp)
                )
            }
        }
        if (caption != null) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlighted) highlightColor else InkMuted
            )
        }
    }
}
