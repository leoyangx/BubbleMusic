package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.dsp.AudioTelemetry
import com.example.data.local.LrcParser
import com.example.data.local.TrackEntity
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaCoral
import kotlinx.coroutines.delay

/**
 * Dedicated Full-Screen Lyrics View with Anti-Mis-Touch & Reliable Auto-Return:
 *  - Opaque velvety album-color wash so underlying player elements never bleed through
 *  - Tapping blank areas returns smoothly to the main player screen
 *  - ONLY tapping directly on a lyric line's text jumps playback to that timestamp
 *  - Tracks real finger DragInteraction separately from programmatic scroll so after the user
 *    manually scrolls and lets go, it reliably snaps back to the live active lyric line after 2.8s
 *  - Clean bottom bar with [音效调节] on left, Playlist / Heart / Queue on right (no in-app desktop lyrics toggle)
 */
@Composable
fun FullScreenLyricsScreen(
    track: TrackEntity,
    isPlaying: Boolean,
    positionMs: Long,
    telemetry: AudioTelemetry,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenDspSheet: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenMoreSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val lyricLines = remember(track.id, track.lrcContent) { LrcParser.parse(track.lrcContent) }
    val activeIdx = LrcParser.activeLineIndex(lyricLines, positionMs)
    val latestActiveIdx by rememberUpdatedState(activeIdx)
    val latestLinesSize by rememberUpdatedState(lyricLines.size)

    val listState = rememberLazyListState()
    val accentColor = Color(track.accentColor)

    // Strictly separate real user drag gestures from programmatic animations
    var isUserDragging by remember { mutableStateOf(false) }
    var isAutoFollowPaused by remember { mutableStateOf(false) }
    var userScrollEpoch by remember { mutableIntStateOf(0) }

    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDragging = true
                    isAutoFollowPaused = true
                    userScrollEpoch++
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    isUserDragging = false
                    userScrollEpoch++
                }
            }
        }
    }

    // Wait 2.8s after user finishes scrolling/flinging, then smoothly return to the LIVE active lyric line
    LaunchedEffect(userScrollEpoch, isUserDragging, listState.isScrollInProgress, track.id) {
        if (isAutoFollowPaused && !isUserDragging && !listState.isScrollInProgress) {
            delay(2800L)
            isAutoFollowPaused = false
            val targetIdx = latestActiveIdx
            if (targetIdx >= 0 && latestLinesSize > 0) {
                listState.animateScrollToItem((targetIdx - 2).coerceAtLeast(0))
            }
        }
    }

    // Reset manual pause when track changes and immediately jump to active line
    LaunchedEffect(track.id) {
        isAutoFollowPaused = false
        isUserDragging = false
        if (latestActiveIdx >= 0 && latestLinesSize > 0) {
            listState.scrollToItem((latestActiveIdx - 2).coerceAtLeast(0))
        }
    }

    // Continuous auto-follow whenever active lyric line advances
    LaunchedEffect(activeIdx, isAutoFollowPaused) {
        if (!isAutoFollowPaused && !isUserDragging && activeIdx >= 0 && lyricLines.isNotEmpty()) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    // Opaque velvety Soda album-color gradient (100% solid alpha to prevent any bleed-through)
    val topTone = remember(track.id) { lerp(Color(track.secondaryColor), Color(0xFF283644), 0.36f).copy(alpha = 1f) }
    val midTone = remember(track.id) { lerp(Color(track.primaryColor), Color(0xFF1A2530), 0.44f).copy(alpha = 1f) }
    val bottomTone = remember(track.id) { lerp(Color(track.primaryColor), Color(0xFF111821), 0.60f).copy(alpha = 1f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topTone, midTone, bottomTone)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("full_screen_lyrics_view")
    ) {
        // Top navigation bar: < Back · ⋮ More
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("lyrics_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = InkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onOpenMoreSheet,
                modifier = Modifier.testTag("lyrics_more_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more),
                    tint = InkPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }
        }

        // Track Mini-Header Row (54.dp cover + Title/Artist + translucent round Play/Pause)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onBack)
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtworkImage(
                track = track,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} / ${track.album}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = InkPrimary.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("lyrics_play_pause_btn")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = InkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Full-Height Left-Aligned Synced Lyrics Scroll
        // Tapping any blank space returns to the player; ONLY tapping directly on lyric text seeks!
        if (lyricLines.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onBack() })
                    }
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                HarmonicSpectrumRibbon(
                    bands = telemetry.bands,
                    accentColor = Color.White,
                    isPlaying = isPlaying,
                    barMaxHeightFraction = 0.88f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "纯音乐 · 暂无滚动歌词",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (track.isOnline) {
                        "正在自动匹配云端同步歌词，点击空白区域返回播放页"
                    } else {
                        "将同名 .lrc 歌词文件放在音乐目录中刷新，即可自动匹配逐行滚动歌词"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 42.dp, bottom = 96.dp, start = 24.dp, end = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onBack() })
                    }
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.08f to Color.Black,
                                    0.86f to Color.Black,
                                    1.0f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                itemsIndexed(lyricLines, key = { idx, line -> "${line.timeMs}_$idx" }) { idx, line ->
                    val isCurrent = idx == activeIdx
                    val alpha by animateFloatAsState(
                        targetValue = if (isCurrent) 1f else 0.44f,
                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                        label = "full_lrc_alpha"
                    )
                    // Outer Box spans full width WITHOUT consuming taps, so blank right space returns to player!
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (isCurrent) 22.sp else 17.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                lineHeight = if (isCurrent) 32.sp else 26.sp
                            ),
                            color = InkPrimary,
                            modifier = Modifier
                                .wrapContentWidth()
                                .alpha(alpha)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    isAutoFollowPaused = false
                                    onSeekTo(line.timeMs)
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Bottom Controls Row: [音效调节] on left · PlaylistAdd · Heart · Queue on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .testTag("lyrics_open_dsp_btn")
                    .clickable(onClick = onOpenDspSheet),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "音效调节",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = InkPrimary.copy(alpha = 0.92f)
                    )
                }
            }

            // Right clean icons: PlaylistAdd · Heart · Queue
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onOpenAddToPlaylist) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = stringResource(R.string.cd_playlist),
                        tint = InkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                val heartScale by animateFloatAsState(
                    targetValue = if (track.isFavorite) 1.15f else 1.0f,
                    animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                    label = "lyrics_heart_scale"
                )
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (track.isFavorite) SodaCoral else InkPrimary,
                        modifier = Modifier
                            .size(25.dp)
                            .scale(heartScale)
                    )
                }
                IconButton(onClick = onOpenQueueSheet) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = stringResource(R.string.cd_queue),
                        tint = InkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
