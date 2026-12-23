package com.example.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.design.formatDurationMs
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.data.local.TrackEntity
import com.example.ui.theme.GlassDark82
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SodaAmber
import com.example.ui.theme.SodaCoral
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.absoluteValue

/**
 * Soda-Music-inspired full-screen vertical-swipe player:
 *  - Minimalist Top Bar: [≡ 模式选择] on left · [声学母带] + [搜索] on right
 *  - Full-screen VerticalPager: swipe up/down to glide seamlessly between tracks
 *  - Per-track centered Stage (Editorial Cover + live lyrics / Physical Vinyl / Full Lyrics) + centered stage capsule
 *  - Per-track bottom metadata & horizontal Soda action row (Heart, Lyrics, Playlist, Queue | DSP Pill, More)
 *  - Ultra-slim white Soda progress scrubber anchored right above the 5-slot center-play bottom bar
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
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPageSettled: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onDoubleTapHeart: (TrackEntity) -> Unit,
    onOpenDspSheet: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAddToPlaylist: (TrackEntity) -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tracks = uiState.queueTracks
    if (tracks.isEmpty()) return

    var showModeSheet by remember { mutableStateOf(false) }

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
        // Full-Screen Vertical Swipe Track Feed (Entire song card glides smoothly up/down)
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .testTag("flow_vertical_pager")
        ) { pageIndex ->
            val track = tracks[pageIndex]
            val trackAccent = Color(track.accentColor)
            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
            val pScale = (1f - pageOffset * 0.055f).coerceIn(0.91f, 1f)
            val pAlpha = (1f - pageOffset * 0.42f).coerceIn(0.36f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pScale
                        scaleY = pScale
                        alpha = pAlpha
                    }
                    .statusBarsPadding()
                    .padding(top = 56.dp, bottom = bottomNavClearance + 46.dp)
            ) {
                // Center Visual Stage (Cover + 2-Line Lyrics / Vinyl Turntable / Full Lyrics)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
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

                // Centered Soda-style translucent stage switcher pill
                val nextStageLabel = when (uiState.stageMode) {
                    StageDisplayMode.COVER -> "切换黑胶唱盘"
                    StageDisplayMode.VINYL -> "查看沉浸歌词"
                    StageDisplayMode.LYRICS -> "返回氛围封面"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.11f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .testTag("flow_stage_mode_pill")
                            .clickable(onClick = onCycleStageMode)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val pillIcon = when (uiState.stageMode) {
                            StageDisplayMode.COVER -> Icons.Rounded.Album
                            StageDisplayMode.VINYL -> Icons.Rounded.Lyrics
                            StageDisplayMode.LYRICS -> Icons.Rounded.PhotoLibrary
                        }
                        Icon(
                            imageVector = pillIcon,
                            contentDescription = null,
                            tint = InkPrimary.copy(alpha = 0.88f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = nextStageLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = InkPrimary.copy(alpha = 0.90f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Editorial Track Metadata Block (Left-aligned, clean Soda spacing)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (uiState.sleepTimerRemainingSec != null && pageIndex == uiState.currentIndex) {
                            val mins = (uiState.sleepTimerRemainingSec + 59) / 60
                            Text(
                                text = "定时 ${mins}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = trackAccent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(trackAccent.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = "${track.artist} · ${track.album}  #${track.moodTag}  #${track.formatBadge}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Iconic Soda Music Horizontal Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Left group: Heart · Lyrics · Add to Playlist · Queue
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val heartScale by animateFloatAsState(
                            targetValue = if (track.isFavorite) 1.15f else 1.0f,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                            label = "soda_heart_scale"
                        )
                        IconButton(
                            onClick = { onToggleFavorite(track) },
                            modifier = Modifier.testTag("flow_favorite_btn")
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (track.isFavorite) SodaCoral else InkPrimary,
                                modifier = Modifier
                                    .size(26.dp)
                                    .scale(heartScale)
                            )
                        }

                        val isLyricsMode = uiState.stageMode == StageDisplayMode.LYRICS
                        IconButton(
                            onClick = {
                                onSetStageMode(
                                    if (isLyricsMode) StageDisplayMode.COVER else StageDisplayMode.LYRICS
                                )
                            },
                            modifier = Modifier.testTag("flow_lyrics_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = stringResource(R.string.mode_lyrics),
                                tint = if (isLyricsMode) trackAccent else InkPrimary.copy(alpha = 0.90f),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        IconButton(
                            onClick = { onOpenAddToPlaylist(track) },
                            modifier = Modifier.testTag("flow_add_playlist_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = stringResource(R.string.cd_playlist),
                                tint = InkPrimary.copy(alpha = 0.90f),
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        IconButton(
                            onClick = onOpenQueueSheet,
                            modifier = Modifier.testTag("flow_queue_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = stringResource(R.string.cd_queue),
                                tint = InkPrimary.copy(alpha = 0.90f),
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }

                    // Right group: Bordered DSP Quality Pill + More (⋮)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val dspBadgeLabel = if (dspConfig.isEffectivelyActive) {
                            dspConfig.preset.shortTitle
                        } else {
                            "原声直通"
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("flow_dsp_btn")
                                .clickable(onClick = onOpenDspSheet)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (dspConfig.isEffectivelyActive) trackAccent.copy(alpha = 0.14f)
                                        else Color.White.copy(alpha = 0.08f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (dspConfig.isEffectivelyActive) trackAccent.copy(alpha = 0.45f)
                                        else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Equalizer,
                                    contentDescription = null,
                                    tint = if (dspConfig.isEffectivelyActive) trackAccent else InkSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = dspBadgeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (dspConfig.isEffectivelyActive) InkPrimary else InkSecondary
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenMoreSheet,
                            modifier = Modifier.testTag("flow_more_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more),
                                tint = InkPrimary.copy(alpha = 0.88f),
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }

        // Minimalist Soda Top Bar: [≡ 模式选择] on left · [声学母带] + [搜索] on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val modeHeaderText = if (uiState.activeChannel == FlowChannel.FOR_YOU) {
                stringResource(R.string.mode_select)
            } else {
                uiState.activeChannel.label
            }
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .testTag("flow_mode_select_btn")
                    .clickable { showModeSheet = true }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.mode_select),
                    tint = InkPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = modeHeaderText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = InkPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onOpenDspSheet,
                    modifier = Modifier.testTag("flow_top_dsp_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = if (dspConfig.isEffectivelyActive) {
                                        listOf(SodaAmber, activeAccent)
                                    } else {
                                        listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.08f))
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.cd_dsp),
                            tint = if (dspConfig.isEffectivelyActive) ObsidianBase else InkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier.testTag("flow_top_search_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = InkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Ultra-Slim Soda Progress Scrubber anchored cleanly above the 5-slot bottom bar
        SodaSlimProgressBar(
            positionMs = uiState.positionMs,
            durationMs = uiState.durationMs,
            accentColor = activeAccent,
            onSeekTo = onSeekTo,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = bottomNavClearance)
        )
    }

    if (showModeSheet) {
        SodaModeSelectorSheet(
            activeChannel = uiState.activeChannel,
            stageMode = uiState.stageMode,
            shuffleEnabled = uiState.shuffleEnabled,
            repeatOne = uiState.repeatOne,
            accentColor = activeAccent,
            onDismiss = { showModeSheet = false },
            onSelectChannel = { ch ->
                onSelectChannel(ch)
                showModeSheet = false
            },
            onSelectStageMode = { mode ->
                onSetStageMode(mode)
                showModeSheet = false
            },
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat
        )
    }
}

/**
 * Soda-Music signature ultra-slim white progress bar with glowing circular thumb dot.
 * Full 48.dp vertical touch target for effortless horizontal seeking without blocking vertical track swipes.
 */
@Composable
private fun SodaSlimProgressBar(
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val displayPosMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs

    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 7.5.dp else 5.dp,
        animationSpec = tween(140),
        label = "soda_scrubber_thumb"
    )
    val trackStroke by animateDpAsState(
        targetValue = if (isDragging) 3.5.dp else 2.2.dp,
        animationSpec = tween(140),
        label = "soda_scrubber_stroke"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating live time pill only appears while scrubbing so resting canvas stays spotless
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(CircleShape)
                    .background(GlassDark82)
                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${formatDurationMs(displayPosMs)}  /  ${formatDurationMs(safeDuration)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 18.dp)
                .testTag("soda_slim_scrubber")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeekTo((frac * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = {
                            onSeekTo((dragFraction * safeDuration).toLong())
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        }
                    )
                }
        ) {
            val cy = size.height / 2f
            val thumbX = (size.width * displayFraction).coerceIn(0f, size.width)
            val strokePx = trackStroke.toPx()

            // Unplayed track
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            // Played segment
            drawLine(
                color = Color.White.copy(alpha = 0.94f),
                start = Offset(0f, cy),
                end = Offset(thumbX, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            // Subtle halo glow when dragging
            if (isDragging) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.34f),
                    radius = thumbRadius.toPx() * 2.1f,
                    center = Offset(thumbX, cy)
                )
            }

            // Crisp white dot thumb
            drawCircle(
                color = Color.White,
                radius = thumbRadius.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SodaModeSelectorSheet(
    activeChannel: FlowChannel,
    stageMode: StageDisplayMode,
    shuffleEnabled: Boolean,
    repeatOne: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSelectChannel: (FlowChannel) -> Unit,
    onSelectStageMode: (StageDisplayMode) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = InkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 6.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "听歌模式选择",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )

            // Channel / Scene Selection
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "场景频道",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowChannel.entries.forEach { ch ->
                        val selected = ch == activeChannel
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accentColor.copy(alpha = 0.22f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                                .testTag("mode_channel_${ch.name}")
                                .clickable { onSelectChannel(ch) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ch.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            }

            // Stage Visual Style
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "视觉舞台",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val modes = listOf(
                        Triple(StageDisplayMode.COVER, Icons.Rounded.PhotoLibrary, "氛围封面"),
                        Triple(StageDisplayMode.VINYL, Icons.Rounded.Album, "黑胶唱盘"),
                        Triple(StageDisplayMode.LYRICS, Icons.Rounded.Lyrics, "沉浸歌词")
                    )
                    modes.forEach { (mode, icon, label) ->
                        val selected = stageMode == mode
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accentColor.copy(alpha = 0.22f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                                .clickable { onSelectStageMode(mode) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) accentColor else InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            }

            // Play Order Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (shuffleEnabled) accentColor.copy(alpha = 0.20f) else GlassWhite10)
                        .border(1.dp, if (shuffleEnabled) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                        .clickable(onClick = onToggleShuffle),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = if (shuffleEnabled) accentColor else InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (shuffleEnabled) "随机切歌 · 开" else "顺序播放",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (shuffleEnabled) InkPrimary else InkSecondary
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (repeatOne) accentColor.copy(alpha = 0.20f) else GlassWhite10)
                        .border(1.dp, if (repeatOne) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                        .clickable(onClick = onToggleRepeat),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RepeatOne,
                        contentDescription = null,
                        tint = if (repeatOne) accentColor else InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (repeatOne) "单曲循环 · 开" else "列表循环",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (repeatOne) InkPrimary else InkSecondary
                    )
                }
            }
        }
    }
}
