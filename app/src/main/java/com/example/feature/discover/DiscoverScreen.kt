package com.example.feature.discover

import android.os.Build
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.design.CommercialTrackRow
import com.example.core.design.EditorialSectionHeader
import com.example.core.design.bouncingClickable
import com.example.core.design.formatPlayCountCompact
import com.example.core.design.rememberDiagonalShimmerBrush
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.data.local.TrackEntity
import com.example.data.remote.OnlineChartSummary
import com.example.data.remote.OnlinePlaylistCard
import com.example.feature.player.FlowChannel
import com.example.feature.player.PlayerUiState
import com.example.ui.theme.CanvasBase
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaCoral
import com.example.ui.theme.SodaGold
import com.example.ui.theme.SodaMint
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TabularMetaStyle
import java.util.Calendar

/**
 * Commercial Editorial Discover Home ("发现"):
 *  - Clean 28sp Display header + borderless SurfaceLevel1 search pill with live hot-search hint
 *  - Magazine Bento Hero: Live Date Daily Recommend card (with blurred cover glow + floating play CTA)
 *    + "私人漫游" & "红心电台" tactile ambient cards (zero harsh neon strokes)
 *  - Curated Playlists horizontal rail (144.dp covers with frosted play counts + floating play button)
 *  - Apple Music / QQ Music style 3-rows-per-column Horizontal New Songs carousel
 *  - Compact Hot Charts horizontal preview rail linking smoothly into the dedicated "榜单" tab
 */
@Composable
fun DiscoverScreen(
    uiState: PlayerUiState,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    accentColor: Color,
    bottomClearance: Dp,
    onOpenSearch: () -> Unit,
    onRefreshDiscover: () -> Unit,
    onOpenDailyRecommend: () -> Unit,
    onSelectChannel: (FlowChannel) -> Unit,
    onOpenOnlinePlaylist: (OnlinePlaylistCard) -> Unit,
    onOpenChart: (OnlineChartSummary) -> Unit,
    onOpenChartsTab: () -> Unit = {},
    onPlayOnlineSongs: (List<TrackEntity>, Int) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val shimmerBrush = rememberDiagonalShimmerBrush()
    val todayDay = remember {
        Calendar.getInstance().get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
    }
    val dailyHeroCover = uiState.dailyRecommendTracks.firstOrNull()?.coverUrl
        ?.ifBlank { null }
        ?: uiState.discoverPlaylists.firstOrNull()?.coverUrl.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomClearance + 28.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("discover_screen_list")
    ) {
        // 1. Editorial Page Header + Seamless Search Pill
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_discover),
                        style = MaterialTheme.typography.displaySmall,
                        color = InkPrimary
                    )
                    if (uiState.accountSession.isLoggedIn) {
                        Text(
                            text = "Hi, ${uiState.accountSession.nickname.ifBlank { "乐迷" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Clean borderless SurfaceLevel1 search pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(SurfaceLevel1)
                        .bouncingClickable(scaleDown = 0.985f, onClick = onOpenSearch)
                        .testTag("discover_search_pill")
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    val hotHint = uiState.hotSearches.firstOrNull()?.searchWord
                    Text(
                        text = if (!hotHint.isNullOrBlank()) "大家都在搜：$hotHint" else "搜索歌曲、歌手、歌单、专辑",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp),
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Magazine Bento Hero: Live-Date Daily Recommend + 私人漫游 / 红心电台
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Daily Recommend Editorial Card with oversized calendar date & soft artwork glow
                Box(
                    modifier = Modifier
                        .weight(1.38f)
                        .height(148.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF153430), Color(0xFF152038), Color(0xFF211830))
                            )
                        )
                        .bouncingClickable(scaleDown = 0.965f, onClick = onOpenDailyRecommend)
                        .testTag("discover_daily_card")
                ) {
                    if (dailyHeroCover.isNotBlank()) {
                        val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(24.dp) else Modifier
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(dailyHeroCover)
                                .crossfade(400)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(blurMod)
                                .alpha(0.38f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Black.copy(alpha = 0.62f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = todayDay,
                                    style = TabularMetaStyle.copy(
                                        fontSize = 34.sp,
                                        lineHeight = 36.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = "DAILY MIX",
                                    style = TabularMetaStyle.copy(fontSize = 9.5.sp),
                                    color = SodaMint
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.92f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = CanvasBase,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "每日推荐",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = InkPrimary
                            )
                            Text(
                                text = if (uiState.accountSession.isLoggedIn) {
                                    if (uiState.dailyRecommendTracks.isNotEmpty())
                                        "依据听歌品味定制 ${uiState.dailyRecommendTracks.size} 首"
                                    else "正在生成今日专属歌单"
                                } else {
                                    "登录网易云解锁私人日推"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Right Stacked Ambient Quick Cards
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(148.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF1A223A), Color(0xFF151926))
                                )
                            )
                            .bouncingClickable(scaleDown = 0.96f) { onSelectChannel(FlowChannel.FOR_YOU) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = SodaMint,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "私人漫游",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                    color = InkPrimary
                                )
                                Text(
                                    text = "无尽随心听",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF3A1A26), Color(0xFF1E141A))
                                )
                            )
                            .bouncingClickable(scaleDown = 0.96f) { onSelectChannel(FlowChannel.FAVORITES) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = SodaCoral,
                                modifier = Modifier.size(17.dp)
                            )
                            Column {
                                Text(
                                    text = "心动模式",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                    color = InkPrimary
                                )
                                Text(
                                    text = "${uiState.allTracks.count { it.isFavorite }} 首红心",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Network Error Retry Banner
        if (uiState.discoverError != null && uiState.discoverPlaylists.isEmpty() && uiState.discoverNewSongs.isEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceLevel1)
                        .clickable(onClick = onRefreshDiscover)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("在线曲库暂时不可达", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(uiState.discoverError, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SodaMint.copy(alpha = 0.16f))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = SodaMint, modifier = Modifier.size(16.dp))
                        Text("重试", style = MaterialTheme.typography.labelLarge, color = SodaMint)
                    }
                }
            }
        }

        // 3. Curated Online Playlists Horizontal Rail (144.dp editorial square tiles)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionHeader(
                    title = "为你精选歌单",
                    actionLabel = "换一批",
                    onAction = onRefreshDiscover
                )

                if (uiState.isDiscoverLoading && uiState.discoverPlaylists.isEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(4) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(144.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(shimmerBrush)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(110.dp)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(shimmerBrush)
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.discoverPlaylists, key = { "pl_${it.id}" }) { card ->
                            EditorialPlaylistTile(
                                card = card,
                                onClick = { onOpenOnlinePlaylist(card) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Fresh New Songs — Commercial 3-Rows-Per-Column Horizontal Carousel!
        if (uiState.discoverNewSongs.isNotEmpty() || uiState.isDiscoverLoading) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorialSectionHeader(
                        title = "新歌首发",
                        actionLabel = if (uiState.discoverNewSongs.isNotEmpty()) "播放全部" else null,
                        onAction = if (uiState.discoverNewSongs.isNotEmpty()) {
                            { onPlayOnlineSongs(uiState.discoverNewSongs, 0) }
                        } else null
                    )

                    if (uiState.isDiscoverLoading && uiState.discoverNewSongs.isEmpty()) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(shimmerBrush)
                                )
                            }
                        }
                    } else {
                        val songColumns = remember(uiState.discoverNewSongs) {
                            uiState.discoverNewSongs.take(12).chunked(3)
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(songColumns.indices.toList(), key = { "col_$it" }) { colIdx ->
                                val colTracks = songColumns[colIdx]
                                Column(
                                    modifier = Modifier.width(308.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    colTracks.forEachIndexed { rowIdx, track ->
                                        val absoluteIdx = colIdx * 3 + rowIdx
                                        CommercialTrackRow(
                                            track = track,
                                            isCurrent = uiState.currentTrack?.id == track.id,
                                            isPlaying = uiState.isPlaying,
                                            downloadProgress = uiState.downloadingProgress[track.id],
                                            onPlay = { onPlayOnlineSongs(uiState.discoverNewSongs, absoluteIdx) },
                                            onDownload = { onDownloadTrack(track) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Compact Hot Charts Horizontal Peek Strip -> Deep-links into dedicated "榜单" Tab
        if (uiState.discoverCharts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorialSectionHeader(
                        title = "热门风向标",
                        actionLabel = "全部榜单",
                        onAction = onOpenChartsTab
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.discoverCharts.take(4), key = { "discover_chart_${it.id}" }) { chart ->
                            DiscoverChartPeekCard(
                                chart = chart,
                                onClick = { onOpenChart(chart) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialPlaylistTile(
    card: OnlinePlaylistCard,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(144.dp)
            .bouncingClickable(scaleDown = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(144.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLevel1)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(card.coverUrl)
                    .crossfade(320)
                    .build(),
                contentDescription = card.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle bottom legibility vignette
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.35f to Color.Transparent,
                                0.65f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
            val playCountText = formatPlayCountCompact(card.playCount)
            if (playCountText.isNotBlank()) {
                Text(
                    text = playCountText,
                    style = TabularMetaStyle.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Text(
            text = card.name,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium
            ),
            color = InkPrimary.copy(alpha = 0.90f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DiscoverChartPeekCard(
    chart: OnlineChartSummary,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceLevel1)
            .bouncingClickable(scaleDown = 0.97f, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(chart.coverUrl)
                    .crossfade(300)
                    .build(),
                contentDescription = chart.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceLevel2)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chart.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (chart.updateFrequency.isNotBlank()) {
                    Text(
                        text = chart.updateFrequency,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            chart.topTracksPreview.take(3).forEachIndexed { idx, line ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "0${idx + 1}",
                        style = TabularMetaStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (idx == 0) SodaGold else InkMuted
                    )
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Shared commercial borderless track row wrapper preserved for callers referencing DiscoverTrackRow.
 */
@Composable
fun DiscoverTrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CommercialTrackRow(
        track = track,
        isCurrent = isCurrent,
        onPlay = onClick,
        modifier = modifier
    )
}
