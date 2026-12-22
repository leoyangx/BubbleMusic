package com.example.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.example.data.local.AlbumGroup
import com.example.data.local.PlaylistSummary
import com.example.data.local.TrackEntity
import com.example.feature.dsp.MasteringCurveCanvas
import com.example.feature.player.CollectionDetail
import com.example.feature.player.FlowChannel
import com.example.feature.player.PlayerUiState
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassDark65
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import java.util.Calendar

/**
 * Commercial editorial Home & Discovery screen for local music curation:
 *  - Time-aware greeting + Global live search across tracks, albums, and playlists
 *  - Hero "今日私人漫游" Daily Mix visual card
 *  - Scene/Mood Flow Capsules
 *  - Recently Played & Local Albums Horizontal Carousels
 *  - Live Acoustic Mastering Lab interactive card
 */
@Composable
fun DiscoverScreen(
    uiState: PlayerUiState,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    accentColor: Color,
    bottomClearance: Dp,
    onSearchQueryChange: (String) -> Unit,
    onSelectChannel: (FlowChannel) -> Unit,
    onPlayTrack: (TrackEntity) -> Unit,
    onPlayAllShuffle: () -> Unit,
    onOpenDetail: (CollectionDetail) -> Unit,
    onOpenMasteringConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "早安 · 唤醒听觉"
            in 12..17 -> "午后 · 听见细节"
            in 18..22 -> "晚安 · 沉浸声场"
            else -> "深夜 · 私人漫游"
        }
    }

    val query = uiState.searchQuery.trim()
    val searchResults = remember(query, uiState.allTracks) {
        if (query.isEmpty()) emptyList()
        else uiState.allTracks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true) ||
                it.moodTag.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomClearance + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("discover_screen_list")
    ) {
        // Editorial Greeting + Live Search Field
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
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "共 ${uiState.allTracks.size} 首本地臻品音轨 · ${dspConfig.preset.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(shape = CircleShape, accentTint = accentColor)
                            .testTag("discover_dsp_shortcut")
                            .clickable(onClick = onOpenMasteringConsole),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = stringResource(R.string.cd_dsp),
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Liquid Glass Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(16.dp),
                            containerColor = Color(0x88111522),
                            accentTint = accentColor,
                            highlightAlpha = 0.20f
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = InkMuted
                            )
                        }
                        BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("discover_search_input")
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear),
                                tint = InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Inline Live Search Results
        if (query.isNotEmpty()) {
            if (searchResults.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "未在本地曲库中找到「$query」",
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkMuted
                        )
                    }
                }
            } else {
                items(searchResults, key = { "search_${it.id}" }) { track ->
                    DiscoverTrackRow(
                        track = track,
                        isCurrent = uiState.currentTrack?.id == track.id,
                        accentColor = Color(track.accentColor),
                        onClick = { onPlayTrack(track) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
            return@LazyColumn
        }

        // Hero Daily Mix Banner Card
        val heroTrack = uiState.currentTrack ?: uiState.allTracks.firstOrNull()
        if (heroTrack != null) {
            item {
                HeroDailyMixCard(
                    heroTrack = heroTrack,
                    trackCount = uiState.allTracks.size,
                    dspTitle = dspConfig.preset.title,
                    accentColor = accentColor,
                    onStartFlow = onPlayAllShuffle,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // Scene / Mood Flow Capsules
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader("场景电台", "一键切入专属氛围", Modifier.padding(horizontal = 20.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(FlowChannel.entries, key = { "cap_${it.name}" }) { channel ->
                        val active = uiState.activeChannel == channel
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .liquidGlass(
                                    shape = CircleShape,
                                    containerColor = if (active) accentColor.copy(alpha = 0.22f) else GlassWhite10,
                                    accentTint = if (active) accentColor else Color.White,
                                    highlightAlpha = if (active) 0.42f else 0.16f
                                )
                                .testTag("discover_mood_${channel.name}")
                                .clickable { onSelectChannel(channel) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (active) accentColor else InkMuted)
                            )
                            Text(
                                text = channel.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Recently Played / Featured Carousel
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("最近聆听", "继续你的声波旅程", Modifier.padding(horizontal = 20.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.recentlyPlayed.take(10), key = { "recent_${it.id}" }) { track ->
                            SquareEditorialTrackCard(
                                track = track,
                                isPlayingHere = uiState.currentTrack?.id == track.id && uiState.isPlaying,
                                onClick = { onPlayTrack(track) }
                            )
                        }
                    }
                }
            }
        }

        // Curated Playlists Carousel
        if (uiState.playlists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("精选歌单", "私藏合集", Modifier.padding(horizontal = 20.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.playlists, key = { "pl_${it.playlist.id}" }) { summary ->
                            DiscoverPlaylistCard(
                                summary = summary,
                                accentColor = accentColor,
                                onClick = { onOpenDetail(CollectionDetail.PlaylistDetail(summary)) }
                            )
                        }
                    }
                }
            }
        }

        // Auto-grouped Local Albums Shelf
        if (uiState.albums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("本地专辑", "按唱片维度整理", Modifier.padding(horizontal = 20.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.albums, key = { "alb_${it.name}" }) { album ->
                            DiscoverAlbumCard(
                                album = album,
                                onClick = { onOpenDetail(CollectionDetail.AlbumDetail(album)) }
                            )
                        }
                    }
                }
            }
        }

        // Interactive Live Mastering Lab Entry Banner
        item {
            MasteringLabPromoCard(
                dspConfig = dspConfig,
                telemetry = telemetry,
                accentColor = accentColor,
                onClick = onOpenMasteringConsole,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = InkPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = InkMuted)
    }
}

@Composable
private fun HeroDailyMixCard(
    heroTrack: TrackEntity,
    trackCount: Int,
    dspTitle: String,
    accentColor: Color,
    onStartFlow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .liquidGlass(shape = RoundedCornerShape(26.dp), accentTint = accentColor, highlightAlpha = 0.34f)
            .testTag("discover_hero_daily_mix")
            .clickable(onClick = onStartFlow)
    ) {
        TrackArtworkImage(
            track = heroTrack,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.55f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianBase.copy(alpha = 0.88f),
                            ObsidianBase.copy(alpha = 0.56f),
                            Color(heroTrack.primaryColor).copy(alpha = 0.32f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.22f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "DAILY ACOUSTIC FLOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
                Text(
                    text = "今日私人漫游",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Text(
                    text = "$trackCount 首曲目 · $dspTitle 实时调校",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = ObsidianBase,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
private fun SquareEditorialTrackCard(
    track: TrackEntity,
    isPlayingHere: Boolean,
    onClick: () -> Unit
) {
    val cardAccent = Color(track.accentColor)
    Column(
        modifier = Modifier
            .width(146.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .border(
                    width = if (isPlayingHere) 1.5.dp else 1.dp,
                    color = if (isPlayingHere) cardAccent else GlassWhite16,
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            TrackArtworkImage(track = track, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isPlayingHere) cardAccent else GlassDark65),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlayingHere) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isPlayingHere) ObsidianBase else InkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (isPlayingHere) cardAccent else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DiscoverPlaylistCard(
    summary: PlaylistSummary,
    accentColor: Color,
    onClick: () -> Unit
) {
    val cover = summary.tracks.firstOrNull()
    Box(
        modifier = Modifier
            .width(214.dp)
            .height(118.dp)
            .liquidGlass(shape = RoundedCornerShape(20.dp), accentTint = accentColor, highlightAlpha = 0.24f)
            .clickable(onClick = onClick)
    ) {
        if (cover != null) {
            TrackArtworkImage(
                track = cover,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.38f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianBase.copy(alpha = 0.35f), ObsidianBase.copy(alpha = 0.88f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${summary.tracks.size} TRACKS",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
            Column {
                Text(
                    text = summary.playlist.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary.playlist.description.ifBlank { "私人收藏歌单" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiscoverAlbumCard(
    album: AlbumGroup,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, GlassWhite16, RoundedCornerShape(16.dp))
        ) {
            TrackArtworkImage(track = album.coverTrack, modifier = Modifier.fillMaxSize())
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.artist} · ${album.tracks.size}首",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MasteringLabPromoCard(
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(22.dp), accentTint = accentColor, highlightAlpha = 0.28f)
            .testTag("discover_mastering_lab_card")
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "声学母带引擎",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Text(
                    text = "${dspConfig.preset.title} · ${dspConfig.outputDevice.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
            }
            Text(
                text = "调音台",
                style = MaterialTheme.typography.labelLarge,
                color = ObsidianBase,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        MasteringCurveCanvas(
            dspConfig = dspConfig,
            bands = telemetry.bands,
            curveColor = if (dspConfig.isEffectivelyActive) accentColor else InkMuted,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        )
    }
}

@Composable
fun DiscoverTrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) accentColor.copy(alpha = 0.14f) else GlassWhite10)
            .border(
                1.dp,
                if (isCurrent) accentColor.copy(alpha = 0.42f) else Color.Transparent,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtworkImage(
            track = track,
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) accentColor else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} · ${track.formatBadge}",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrent) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(20.dp)
            )
        }
    }
}
