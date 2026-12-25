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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.design.EditorialSectionHeader
import com.example.core.design.bouncingClickable
import com.example.core.design.rememberDiagonalShimmerBrush
import com.example.data.remote.OnlineChartSummary
import com.example.feature.player.PlayerUiState
import com.example.ui.theme.CanvasBase
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaGold
import com.example.ui.theme.SodaMint
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TabularMetaStyle

/**
 * Dedicated Commercial Charts Hub ("榜单") — replaces the tool-like DSP tab in the bottom bar:
 *  - Editorial "榜单" hero header with search & refresh
 *  - Hero #1 Spotlight Chart card with blurred cover bloom & live top-3 podium preview
 *  - Official Flagship Charts (飙升榜 / 新歌榜 / 热歌榜 / 原创榜) with gold/silver/bronze rank preview
 *  - Global & Curated Charts 2-column cover-first magazine grid
 */
@Composable
fun ChartsScreen(
    uiState: PlayerUiState,
    bottomClearance: Dp,
    onOpenSearch: () -> Unit,
    onRefreshCharts: () -> Unit,
    onOpenChart: (OnlineChartSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val shimmerBrush = rememberDiagonalShimmerBrush()
    val charts = uiState.discoverCharts
    val heroChart = charts.firstOrNull()
    val officialCharts = charts.drop(1).take(4)
    val globalCharts = charts.drop(5)

    LazyColumn(
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomClearance + 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("charts_screen_list")
    ) {
        // 1. Editorial Page Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_charts),
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshCharts,
                        modifier = Modifier.testTag("charts_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "刷新榜单",
                            tint = InkSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("charts_search_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = InkPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }

        // Loading Skeletons
        if (uiState.isDiscoverLoading && charts.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(176.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(shimmerBrush)
                )
            }
            items(3) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(106.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(shimmerBrush)
                )
            }
        } else if (charts.isEmpty()) {
            // Network Error / Empty Fallback
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceLevel1)
                        .clickable(onClick = onRefreshCharts)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "排行榜数据暂未加载",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = uiState.discoverError ?: "轻触重新获取实时热度榜单",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(CircleShape)
                            .background(SodaMint)
                            .padding(horizontal = 20.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = "重新加载",
                            style = MaterialTheme.typography.labelLarge,
                            color = CanvasBase
                        )
                    }
                }
            }
        } else {
            // 2. Hero Spotlight Chart (#1 Soaring / Hot)
            if (heroChart != null) {
                item {
                    HeroChartSpotlightCard(
                        chart = heroChart,
                        onClick = { onOpenChart(heroChart) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            // 3. Official Toplists Section ("官方榜")
            if (officialCharts.isNotEmpty()) {
                item {
                    EditorialSectionHeader(title = "官方核心榜")
                }
                items(officialCharts, key = { "official_chart_${it.id}" }) { chart ->
                    OfficialChartPodiumCard(
                        chart = chart,
                        onClick = { onOpenChart(chart) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            // 4. Global & Curated Charts 2-Column Editorial Grid
            if (globalCharts.isNotEmpty()) {
                item {
                    EditorialSectionHeader(title = "全球与特色榜")
                }
                items(globalCharts.chunked(2), key = { pair -> "grid_${pair.first().id}" }) { rowCharts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowCharts.forEach { chart ->
                            GlobalChartGridCard(
                                chart = chart,
                                onClick = { onOpenChart(chart) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowCharts.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroChartSpotlightCard(
    chart: OnlineChartSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(SurfaceLevel1)
            .bouncingClickable(scaleDown = 0.975f, onClick = onClick)
            .testTag("charts_hero_card")
    ) {
        if (chart.coverUrl.isNotBlank()) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(26.dp) else Modifier
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(chart.coverUrl)
                    .crossfade(350)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod)
                    .alpha(0.42f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE00D1017),
                            Color(0xB8111520),
                            Color(0x780D1017)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SodaMint.copy(alpha = 0.20f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = chart.updateFrequency.ifBlank { "每日更新" },
                            style = MaterialTheme.typography.labelSmall,
                            color = SodaMint
                        )
                    }
                    Text(
                        text = "TOP HIT",
                        style = TabularMetaStyle.copy(fontSize = 10.sp),
                        color = InkMuted
                    )
                }

                Text(
                    text = chart.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    chart.topTracksPreview.take(3).forEachIndexed { idx, line ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "0${idx + 1}",
                                style = TabularMetaStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = when (idx) {
                                    0 -> SodaGold
                                    1 -> Color(0xFFD5DCE8)
                                    else -> Color(0xFFD99A6C)
                                }
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary.copy(alpha = if (idx == 0) 0.92f else 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceLevel2)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(chart.coverUrl)
                        .crossfade(320)
                        .build(),
                    contentDescription = chart.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(32.dp)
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
        }
    }
}

@Composable
private fun OfficialChartPodiumCard(
    chart: OnlineChartSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceLevel1)
            .bouncingClickable(scaleDown = 0.98f, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceLevel2)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(chart.coverUrl)
                    .crossfade(300)
                    .build(),
                contentDescription = chart.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = chart.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (chart.updateFrequency.isNotBlank()) {
                    Text(
                        text = chart.updateFrequency,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            if (chart.topTracksPreview.isNotEmpty()) {
                chart.topTracksPreview.take(3).forEachIndexed { idx, line ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = TabularMetaStyle.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = when (idx) {
                                0 -> SodaGold
                                1 -> Color(0xFFD0D8E4)
                                else -> Color(0xFFD69A6C)
                            }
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
            } else {
                Text(
                    text = "点击查看实时热门曲目排行",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            }
        }
    }
}

@Composable
private fun GlobalChartGridCard(
    chart: OnlineChartSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .bouncingClickable(scaleDown = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceLevel1)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(chart.coverUrl)
                    .crossfade(300)
                    .build(),
                contentDescription = chart.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.55f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
            )
            if (chart.updateFrequency.isNotBlank()) {
                Text(
                    text = chart.updateFrequency,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.90f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = CanvasBase,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = chart.name,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
