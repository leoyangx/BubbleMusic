package com.example.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.core.design.MiniEqualizerBars
import com.example.core.design.formatDurationMs
import com.example.core.design.rememberDiagonalShimmerBrush
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.data.local.LrcParser
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassDark82
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SodaCoral
import com.example.ui.theme.SodaGold
import com.example.ui.theme.SodaMint
import com.example.ui.theme.TabularMetaStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.absoluteValue

/**
 * Soda-Music-faithful Full-Screen Vertical-Swipe Player (图2) + Left Slide-Out Mode Drawer (图1):
 *  - Clean minimalist Top Bar: [≡ 模式选择] on left · [🔍] Search on right
 *  - Large square rounded album artwork (or Vinyl turntable if selected)
 *  - Left-aligned 2-line synced lyrics directly beneath cover — tapping opens dedicated Full-Screen Lyrics (图5)!
 *  - Title + inline [音质] & [音效] badges — tapping opens dual-tab Quality/Effects Sheet (图6 & 图7)!
 *  - Spacious horizontal action row (Heart · Queue · Playlist | More ⋮)
 *  - Ultra-slim white Soda scrubber bar with subtle time display on the right
 */
@Composable
fun FlowPlayerScreen(
    uiState: PlayerUiState,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    bottomNavClearance: Dp,
    onOpenModeDrawer: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onPageSettled: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onDoubleTapHeart: (TrackEntity) -> Unit,
    onOpenDspSheet: (initialTab: Int) -> Unit, // 0 = 音质, 1 = 音效
    onOpenSearch: () -> Unit,
    onOpenAddToPlaylist: (TrackEntity) -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit = {},
    onRetryBootstrap: () -> Unit = {},
    onImportFolder: () -> Unit,
    onImportFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tracks = uiState.queueTracks
    if (tracks.isEmpty()) {
        LoadingOnlinePlayerStage(
            isLoading = uiState.isDiscoverLoading,
            errorMessage = uiState.discoverError,
            bottomNavClearance = bottomNavClearance,
            onOpenModeDrawer = onOpenModeDrawer,
            onOpenSearch = onOpenSearch,
            onRetry = onRetryBootstrap,
            onImportFolder = onImportFolder,
            modifier = modifier
        )
        return
    }

    val safeTargetIndex = uiState.currentIndex.coerceIn(0, tracks.lastIndex)
    val queueHeadId = tracks.firstOrNull()?.id
    val pagerState = rememberPagerState(
        initialPage = safeTargetIndex,
        pageCount = { tracks.size }
    )

    LaunchedEffect(safeTargetIndex, tracks.size, queueHeadId) {
        if (pagerState.currentPage != safeTargetIndex && safeTargetIndex in tracks.indices) {
            if ((pagerState.currentPage - safeTargetIndex).absoluteValue > 1) {
                pagerState.scrollToPage(safeTargetIndex)
            } else {
                pagerState.animateScrollToPage(safeTargetIndex)
            }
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
        // Full-Screen Vertical Swipe Track Feed (Entire song layout glides smoothly up/down)
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .testTag("flow_vertical_pager")
        ) { pageIndex ->
            val track = tracks.getOrNull(pageIndex) ?: return@VerticalPager
            val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
            val pScale = (1f - pageOffset * 0.045f).coerceIn(0.92f, 1f)
            val pAlpha = (1f - pageOffset * 0.42f).coerceIn(0.36f, 1f)
            val isActivePage = pageIndex == uiState.currentIndex

            SodaTrackVerticalPage(
                track = track,
                isActivePage = isActivePage,
                isPlaying = uiState.isPlaying && isActivePage,
                isResolvingStream = isActivePage && uiState.isResolvingStream,
                positionMs = if (isActivePage) uiState.positionMs else 0L,
                stageMode = uiState.stageMode,
                dspConfig = dspConfig,
                telemetry = if (isActivePage) telemetry else AudioTelemetry(),
                sleepTimerRemainingSec = if (isActivePage) uiState.sleepTimerRemainingSec else null,
                downloadProgress = uiState.downloadingProgress[track.id],
                bottomClearance = bottomNavClearance + 42.dp,
                onTogglePlayPause = onTogglePlayPause,
                onDoubleTapHeart = { onDoubleTapHeart(track) },
                onOpenFullLyrics = onOpenFullLyrics,
                onToggleFavorite = { onToggleFavorite(track) },
                onOpenQualityTab = { onOpenDspSheet(0) },
                onOpenEffectTab = { onOpenDspSheet(1) },
                onOpenAddToPlaylist = { onOpenAddToPlaylist(track) },
                onOpenQueueSheet = onOpenQueueSheet,
                onOpenMoreSheet = onOpenMoreSheet,
                onDownloadTrack = { onDownloadTrack(track) },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pScale
                        scaleY = pScale
                        alpha = pAlpha
                    }
            )
        }

        // Minimalist Soda Top Bar (exact 图2): [≡ 模式选择] on left · [🔍] on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val modeHeaderText = when {
                !uiState.activeSceneLabel.isNullOrBlank() -> uiState.activeSceneLabel
                uiState.activeChannel != FlowChannel.FOR_YOU -> uiState.activeChannel.label
                uiState.listeningMode != ListeningMode.DEFAULT -> uiState.listeningMode.label
                else -> stringResource(R.string.mode_select)
            }

            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .testTag("flow_mode_select_btn")
                    .clickable(onClick = onOpenModeDrawer)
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
                        fontWeight = FontWeight.Medium
                    ),
                    color = InkPrimary
                )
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

        // Ultra-Slim Soda Progress Scrubber right above the bottom bar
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
}

@Composable
private fun SodaTrackVerticalPage(
    track: TrackEntity,
    isActivePage: Boolean,
    isPlaying: Boolean,
    isResolvingStream: Boolean,
    positionMs: Long,
    stageMode: StageDisplayMode,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    sleepTimerRemainingSec: Int?,
    downloadProgress: Float?,
    bottomClearance: Dp,
    onTogglePlayPause: () -> Unit,
    onDoubleTapHeart: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenQualityTab: () -> Unit,
    onOpenEffectTab: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    onDownloadTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val lyricLines = remember(track.id, track.lrcContent) { LrcParser.parse(track.lrcContent) }
    val activeIdx = LrcParser.activeLineIndex(lyricLines, positionMs)

    Column(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 60.dp, bottom = bottomClearance)
    ) {
        // Upper Hero Artwork Area (图2 exact spacious rounded square proportions, or Vinyl mode)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (stageMode == StageDisplayMode.VINYL) {
                InteractivePlayerStage(
                    track = track,
                    isActivePage = isActivePage,
                    isPlaying = isPlaying,
                    positionMs = positionMs,
                    stageMode = StageDisplayMode.VINYL,
                    telemetry = telemetry,
                    onTogglePlayPause = onTogglePlayPause,
                    onDoubleTapHeart = onDoubleTapHeart,
                    onExpandLyrics = onOpenFullLyrics,
                    onSeekTo = { }
                )
            } else {
                val coverScale by animateFloatAsState(
                    targetValue = if (isPlaying) 1.0f else 0.965f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
                    label = "soda_cover_scale"
                )
                val coverGlowColor = remember(track.id) { Color(track.accentColor) }
                Box(
                    modifier = Modifier
                        .widthIn(max = 368.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .scale(coverScale)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        coverGlowColor.copy(alpha = if (isPlaying) 0.30f else 0.14f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.maxDimension * 0.70f
                                ),
                                radius = size.maxDimension * 0.70f,
                                center = center
                            )
                        }
                        .shadow(26.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                        .pointerInput(track.id) {
                            detectTapGestures(
                                onTap = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlayPause()
                                },
                                onDoubleTap = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDoubleTapHeart()
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    TrackArtworkImage(track = track, modifier = Modifier.fillMaxSize())

                    androidx.compose.animation.AnimatedVisibility(
                        visible = isResolvingStream || !isPlaying,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isResolvingStream) {
                                CircularProgressIndicator(
                                    color = SodaMint,
                                    strokeWidth = 2.6.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = InkPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Left-Aligned 2-Line Synced Lyrics Teaser (图2) — Tapping enters Full-Screen Lyrics (图5)!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(12.dp))
                .testTag("flow_lyrics_teaser")
                .clickable(onClick = onOpenFullLyrics)
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (lyricLines.isNotEmpty() && activeIdx >= 0) {
                AnimatedContent(
                    targetState = lyricLines[activeIdx].text,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                    label = "soda_teaser_lrc"
                ) { currentText ->
                    Text(
                        text = currentText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = InkPrimary.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val nextText = lyricLines.getOrNull(activeIdx + 1)?.text.orEmpty()
                Text(
                    text = nextText.ifBlank { "点击查看全屏同步歌词" },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = InkPrimary.copy(alpha = 0.48f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "纯音乐 · 无损原声聆听",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    color = InkPrimary.copy(alpha = 0.80f),
                    maxLines = 1
                )
                Text(
                    text = "点击展开歌词舞台",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary.copy(alpha = 0.46f),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Song Title + Inline Quality & Effect Micro-Badges (exact 图2 silhouette, zero VIP!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                // Quality micro-badge -> opens 图7 ("音质" tab)
                val qualityBadgeText = when {
                    dspConfig.qualityMode.id == "spatial_atmos" -> "全景声"
                    dspConfig.qualityMode.id == "studio_master" -> "录音室"
                    else -> track.formatBadge
                }
                InlineAudioBadge(
                    label = qualityBadgeText,
                    highlighted = dspConfig.qualityMode.id != "lossless_direct",
                    testTagName = "flow_quality_badge",
                    onClick = onOpenQualityTab
                )

                // Sound Effect micro-badge -> opens 图6 ("音效" tab)
                val effectActive = dspConfig.enabled && dspConfig.preset != DspPreset.ORIGINAL
                InlineAudioBadge(
                    label = if (effectActive) dspConfig.preset.shortTitle else "音效",
                    highlighted = effectActive,
                    testTagName = "flow_dsp_btn",
                    onClick = onOpenEffectTab
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${track.artist}  |  ${track.album}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = InkPrimary.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (sleepTimerRemainingSec != null) {
                    val mins = (sleepTimerRemainingSec + 59) / 60
                    Text(
                        text = "定时 ${mins}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = SodaMint
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Clean Horizontal Action Row (图2 spacing & rhythm — Heart · Playlist · Queue | ⋮ More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val heartScale by animateFloatAsState(
                    targetValue = if (track.isFavorite) 1.15f else 1.0f,
                    animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                    label = "soda_heart_scale"
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("flow_favorite_btn")
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (track.isFavorite) SodaCoral else InkPrimary,
                        modifier = Modifier
                            .size(27.dp)
                            .scale(heartScale)
                    )
                }

                IconButton(
                    onClick = onOpenAddToPlaylist,
                    modifier = Modifier.testTag("flow_add_playlist_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.cd_playlist),
                        tint = InkPrimary.copy(alpha = 0.92f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = onOpenQueueSheet,
                    modifier = Modifier.testTag("flow_queue_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = stringResource(R.string.cd_queue),
                        tint = InkPrimary.copy(alpha = 0.92f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                if (track.isOnline) {
                    IconButton(
                        onClick = onDownloadTrack,
                        enabled = downloadProgress == null || downloadProgress >= 1f,
                        modifier = Modifier.testTag("flow_download_btn")
                    ) {
                        when {
                            downloadProgress != null && downloadProgress < 1f -> {
                                CircularProgressIndicator(
                                    progress = { downloadProgress.coerceIn(0.05f, 1f) },
                                    color = SodaMint,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            downloadProgress != null && downloadProgress >= 1f -> {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = "已离线保存",
                                    tint = SodaMint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "下载到本机",
                                    tint = InkPrimary.copy(alpha = 0.92f),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onOpenMoreSheet,
                modifier = Modifier.testTag("flow_more_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more),
                    tint = InkPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun InlineAudioBadge(
    label: String,
    highlighted: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val isLuxuryTag = label.contains("FLAC", ignoreCase = true) ||
        label.contains("HI-RES", ignoreCase = true) ||
        label.contains("录音室") ||
        label.contains("全景声")
    Box(
        modifier = Modifier
            .height(48.dp)
            .testTag(testTagName)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(
                    when {
                        isLuxuryTag -> SodaGold.copy(alpha = 0.18f)
                        highlighted -> Color.White.copy(alpha = 0.20f)
                        else -> Color.White.copy(alpha = 0.12f)
                    }
                )
                .padding(horizontal = 6.dp, vertical = 2.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isLuxuryTag) SodaGold else InkPrimary.copy(alpha = 0.92f),
                maxLines = 1
            )
        }
    }
}

/**
 * Push-Aside Left Listening Mode Drawer mirroring 图1 (image_75028a6f.png) without VIP/Douyin clutter:
 *  - Rendered at root level beside the pushed player container (pushing the entire player + bottom bar right)
 *  - Tinted with the active album's muted deep tone
 *  - 3 large mode pills (默认模式 / 熟悉模式 / 新鲜模式)
 *  - 3-column scene & view grid inside a clean translucent rounded container
 */
@Composable
fun SodaLeftModeDrawer(
    track: TrackEntity?,
    listeningMode: ListeningMode,
    activeChannel: FlowChannel,
    activeSceneLabel: String?,
    stageMode: StageDisplayMode,
    onSelectListeningMode: (ListeningMode) -> Unit,
    onSelectScene: (ListeningScene) -> Unit,
    onToggleVinyl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = track?.let { Color(it.primaryColor) } ?: Color(0xFF39647D)
    val topWash = lerp(primaryColor, Color(0xFF3C5E73), 0.48f)
    val bottomWash = lerp(primaryColor, Color(0xFF284253), 0.62f)
    val drawerCardTint = Color.White.copy(alpha = 0.11f)
    val gridContainerTint = Color.White.copy(alpha = 0.08f)
    val activePillInk = lerp(primaryColor, Color(0xFF142736), 0.72f)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(topWash, bottomWash)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .testTag("soda_mode_drawer"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clean editorial header (no commercial VIP / Douyin clutter, no return button since right-edge peek returns naturally)
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "听歌模式",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                ),
                color = InkPrimary
            )
            Text(
                text = "按当下心境与场景探索专属音浪",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = InkPrimary.copy(alpha = 0.70f)
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // 3 Large Mode Pills (exact Soda reference: active = pure crisp white pill with eq indicator)
        ListeningMode.entries.forEach { mode ->
            val selected = activeSceneLabel == null &&
                activeChannel == FlowChannel.FOR_YOU &&
                listeningMode == mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Color.White else drawerCardTint)
                    .testTag("drawer_mode_${mode.name}")
                    .clickable { onSelectListeningMode(mode) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected) {
                    MiniEqualizerBars(
                        color = activePillInk,
                        isPlaying = true,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) activePillInk else InkPrimary.copy(alpha = 0.94f)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Rich 3-Column Scene & Mood Grid (6 rows × 3 cols matching Soda reference density)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(gridContainerTint)
                .padding(horizontal = 8.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val gridItems = listOf(
                DrawerGridAction(
                    icon = Icons.Rounded.DirectionsCar,
                    label = ListeningScene.DRIVING.label,
                    selected = activeSceneLabel == ListeningScene.DRIVING.label,
                    onClick = { onSelectScene(ListeningScene.DRIVING) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.DirectionsBus,
                    label = ListeningScene.COMMUTE.label,
                    selected = activeSceneLabel == ListeningScene.COMMUTE.label,
                    onClick = { onSelectScene(ListeningScene.COMMUTE) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.WbSunny,
                    label = ListeningScene.MORNING.label,
                    selected = activeSceneLabel == ListeningScene.MORNING.label,
                    onClick = { onSelectScene(ListeningScene.MORNING) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.SentimentDissatisfied,
                    label = ListeningScene.LATE_EMO.label,
                    selected = activeSceneLabel == ListeningScene.LATE_EMO.label,
                    onClick = { onSelectScene(ListeningScene.LATE_EMO) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Headphones,
                    label = ListeningScene.DJ_MODE.label,
                    selected = activeSceneLabel == ListeningScene.DJ_MODE.label,
                    onClick = { onSelectScene(ListeningScene.DJ_MODE) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Bedtime,
                    label = ListeningScene.SLEEP.label,
                    selected = activeSceneLabel == ListeningScene.SLEEP.label,
                    onClick = { onSelectScene(ListeningScene.SLEEP) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.DirectionsRun,
                    label = ListeningScene.WORKOUT.label,
                    selected = activeSceneLabel == ListeningScene.WORKOUT.label,
                    onClick = { onSelectScene(ListeningScene.WORKOUT) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Whatshot,
                    label = ListeningScene.HOT_ROAM.label,
                    selected = activeSceneLabel == ListeningScene.HOT_ROAM.label,
                    onClick = { onSelectScene(ListeningScene.HOT_ROAM) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Spa,
                    label = ListeningScene.CHILL.label,
                    selected = activeSceneLabel == ListeningScene.CHILL.label,
                    onClick = { onSelectScene(ListeningScene.CHILL) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.SentimentSatisfied,
                    label = ListeningScene.HAPPY.label,
                    selected = activeSceneLabel == ListeningScene.HAPPY.label,
                    onClick = { onSelectScene(ListeningScene.HAPPY) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.GraphicEq,
                    label = ListeningScene.ELECTRONIC.label,
                    selected = activeSceneLabel == ListeningScene.ELECTRONIC.label,
                    onClick = { onSelectScene(ListeningScene.ELECTRONIC) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Mic,
                    label = ListeningScene.VOCAL.label,
                    selected = activeSceneLabel == ListeningScene.VOCAL.label,
                    onClick = { onSelectScene(ListeningScene.VOCAL) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.MusicNote,
                    label = ListeningScene.CANTONESE.label,
                    selected = activeSceneLabel == ListeningScene.CANTONESE.label,
                    onClick = { onSelectScene(ListeningScene.CANTONESE) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Public,
                    label = ListeningScene.WESTERN.label,
                    selected = activeSceneLabel == ListeningScene.WESTERN.label,
                    onClick = { onSelectScene(ListeningScene.WESTERN) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.FilterVintage,
                    label = ListeningScene.GUOFENG.label,
                    selected = activeSceneLabel == ListeningScene.GUOFENG.label,
                    onClick = { onSelectScene(ListeningScene.GUOFENG) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.HighQuality,
                    label = ListeningScene.LOCAL.label,
                    selected = activeSceneLabel == ListeningScene.LOCAL.label || activeChannel == FlowChannel.LOCAL,
                    onClick = { onSelectScene(ListeningScene.LOCAL) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Favorite,
                    label = ListeningScene.FAVORITES.label,
                    selected = activeSceneLabel == ListeningScene.FAVORITES.label || activeChannel == FlowChannel.FAVORITES,
                    onClick = { onSelectScene(ListeningScene.FAVORITES) }
                ),
                DrawerGridAction(
                    icon = Icons.Rounded.Album,
                    label = if (stageMode == StageDisplayMode.VINYL) "切回封面" else "黑胶唱盘",
                    selected = stageMode == StageDisplayMode.VINYL,
                    onClick = onToggleVinyl
                )
            )

            gridItems.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (item.selected) Color.White.copy(alpha = 0.16f) else Color.Transparent
                                )
                                .clickable(onClick = item.onClick)
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (item.selected) SodaMint else Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.size(25.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (item.selected) SodaMint else Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class DrawerGridAction(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

/**
 * Soda-Music signature ultra-slim white progress scrubber right above the bottom nav bar (图2),
 * paired with a clean timestamp readout on the right (replacing the commercial VIP upsell text).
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
        targetValue = if (isDragging) 7.dp else 4.8.dp,
        animationSpec = tween(140),
        label = "soda_scrubber_thumb"
    )
    val trackStroke by animateDpAsState(
        targetValue = if (isDragging) 3.2.dp else 2.2.dp,
        animationSpec = tween(140),
        label = "soda_scrubber_stroke"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 4.dp)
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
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

                drawLine(
                    color = Color.White.copy(alpha = 0.24f),
                    start = Offset(0f, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )

                drawLine(
                    color = Color.White.copy(alpha = 0.94f),
                    start = Offset(0f, cy),
                    end = Offset(thumbX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )

                if (isDragging) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.34f),
                        radius = thumbRadius.toPx() * 2.1f,
                        center = Offset(thumbX, cy)
                    )
                }

                drawCircle(
                    color = Color.White,
                    radius = thumbRadius.toPx(),
                    center = Offset(thumbX, cy)
                )
            }

            Text(
                text = "${formatDurationMs(displayPosMs)} / ${formatDurationMs(safeDuration)}",
                style = TabularMetaStyle.copy(fontSize = 11.sp),
                color = InkPrimary.copy(alpha = 0.62f)
            )
        }
    }
}

@Composable
private fun LoadingOnlinePlayerStage(
    isLoading: Boolean,
    errorMessage: String?,
    bottomNavClearance: Dp,
    onOpenModeDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onRetry: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shimmer = rememberDiagonalShimmerBrush()

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("loading_online_player_stage")
    ) {
        // Keep the exact Soda Top Bar visible immediately on launch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenModeDrawer)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.mode_select),
                    tint = InkPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.mode_select),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = InkPrimary
                )
            }

            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.search_placeholder),
                    tint = InkPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Sleek Shimmer Player Skeleton — seamless transition into auto-playing first track
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 68.dp, bottom = bottomNavClearance + 42.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 356.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(shimmer)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!isLoading && errorMessage != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "网络连接异常",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary.copy(alpha = 0.65f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(SodaMint)
                                .testTag("retry_bootstrap_btn")
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = ObsidianBase,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "重新连接",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = ObsidianBase
                            )
                        }
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onImportFolder)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = InkPrimary.copy(alpha = 0.72f),
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "播放本地音乐",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary.copy(alpha = 0.72f)
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 2.4.dp,
                            color = SodaMint.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "正在为你调配专属音浪…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Subtle shimmer lyric lines
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.46f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(shimmer)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Subtle title + artist shimmer bars
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.52f)
                        .height(22.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.32f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(shimmer)
                )
            }
        }
    }
}

