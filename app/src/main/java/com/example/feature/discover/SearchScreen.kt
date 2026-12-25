package com.example.feature.discover

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.TrackEntity
import com.example.data.remote.OnlineAlbumSummary
import com.example.data.remote.OnlinePlaylistCard
import com.example.feature.player.PlayerUiState
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SodaCoral
import com.example.ui.theme.SodaMint

/**
 * Full-screen Online + Local Search Experience:
 *  - Auto-focus pill search bar with instant IME submit
 *  - Persisted search history chips (Room) + Live NetEase Hot Search Chart (/search/hot/detail)
 *  - 3-Tab Cloud Search results: 单曲 (with quick play & MediaStore download) | 歌单 | 专辑
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    uiState: PlayerUiState,
    accentColor: Color,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPlaySong: (List<TrackEntity>, Int) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onOpenPlaylist: (OnlinePlaylistCard) -> Unit,
    onOpenAlbum: (OnlineAlbumSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) } // 0=单曲, 1=歌单, 2=专辑
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (uiState.searchQuery.isEmpty()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val hasSubmitted = uiState.searchQuery.isNotBlank() &&
        (uiState.isSearching || uiState.searchError != null ||
            uiState.searchResults.songs.isNotEmpty() ||
            uiState.searchResults.playlists.isNotEmpty() ||
            uiState.searchResults.albums.isNotEmpty())

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("online_search_screen")
    ) {
        // Top Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("search_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = InkPrimary
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1C22))
                    .border(0.8.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = InkMuted,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "搜索网易云曲库：歌名、歌手、专辑…",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = InkPrimary,
                            fontSize = 14.5.sp
                        ),
                        cursorBrush = SolidColor(SodaMint),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                onSubmitSearch(uiState.searchQuery)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("search_screen_input")
                    )
                }
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSubmitSearch("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "清空",
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .height(46.dp)
                    .clip(CircleShape)
                    .clickable {
                        keyboard?.hide()
                        onSubmitSearch(uiState.searchQuery)
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "搜索",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SodaMint
                )
            }
        }

        if (!hasSubmitted) {
            // Search History + Live Hot Search Chart
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (uiState.searchHistory.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "最近搜索",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary
                                )
                                IconButton(onClick = onClearHistory) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "清空历史",
                                        tint = InkMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.searchHistory.forEach { kw ->
                                    Row(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(CircleShape)
                                            .background(GlassWhite10)
                                            .border(0.7.dp, GlassWhite16, CircleShape)
                                            .clickable {
                                                keyboard?.hide()
                                                onSubmitSearch(kw)
                                            }
                                            .padding(start = 14.dp, end = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = kw,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkPrimary,
                                            maxLines = 1
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "删除历史",
                                            tint = InkMuted,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onDeleteHistory(kw) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.hotSearches.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = SodaCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "全网热搜榜",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                        }
                    }
                    itemsIndexed(uiState.hotSearches, key = { idx, item -> "hot_${idx}_${item.searchWord}" }) { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    keyboard?.hide()
                                    onSubmitSearch(item.searchWord)
                                }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = if (idx < 3) SodaCoral else InkMuted,
                                modifier = Modifier.width(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.searchWord,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (idx < 3) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.iconType == 1) {
                                        Text(
                                            text = "HOT",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                            color = Color.White,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(SodaCoral)
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (item.content.isNotBlank()) {
                                    Text(
                                        text = item.content,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 3-Tab Result Switcher: 单曲 | 歌单 | 专辑
            val tabs = listOf(
                "单曲 (${uiState.searchResults.songs.size})",
                "歌单 (${uiState.searchResults.playlists.size})",
                "专辑 (${uiState.searchResults.albums.size})"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .height(44.dp)
                            .clickable { selectedTab = idx },
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) InkPrimary else InkMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(width = if (selected) 18.dp else 0.dp, height = 3.dp)
                                .clip(CircleShape)
                                .background(SodaMint)
                        )
                    }
                }
            }

            if (uiState.isSearching) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = SodaMint, strokeWidth = 2.5.dp)
                        Text("正在检索云端曲库…", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                }
            } else if (uiState.searchError != null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(uiState.searchError, color = InkSecondary)
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(SodaMint.copy(alpha = 0.2f))
                                .clickable { onSubmitSearch(uiState.searchQuery) }
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("点击重试", color = SodaMint, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (selectedTab) {
                        0 -> {
                            val songs = uiState.searchResults.songs
                            if (songs.isEmpty()) {
                                item { EmptySearchHint("未找到相关单曲") }
                            } else {
                                itemsIndexed(songs, key = { idx, t -> "sr_s_${t.id}_$idx" }) { idx, track ->
                                    val isCurrent = uiState.currentTrack?.id == track.id
                                    val dlProgress = uiState.downloadingProgress[track.id]
                                    OnlineSongResultRow(
                                        track = track,
                                        isCurrent = isCurrent,
                                        downloadProgress = dlProgress,
                                        accentColor = accentColor,
                                        onPlay = { onPlaySong(songs, idx) },
                                        onDownload = { onDownloadTrack(track) }
                                    )
                                }
                            }
                        }
                        1 -> {
                            val pls = uiState.searchResults.playlists
                            if (pls.isEmpty()) {
                                item { EmptySearchHint("未找到相关歌单") }
                            } else {
                                items(pls, key = { "sr_pl_${it.id}" }) { pl ->
                                    OnlineCoverListRow(
                                        title = pl.name,
                                        subtitle = buildString {
                                            if (pl.creatorName.isNotBlank()) append("by ${pl.creatorName} · ")
                                            append("${pl.trackCount} 首")
                                        },
                                        coverUrl = pl.coverUrl,
                                        onClick = { onOpenPlaylist(pl) }
                                    )
                                }
                            }
                        }
                        else -> {
                            val albums = uiState.searchResults.albums
                            if (albums.isEmpty()) {
                                item { EmptySearchHint("未找到相关专辑") }
                            } else {
                                items(albums, key = { "sr_al_${it.id}" }) { al ->
                                    OnlineCoverListRow(
                                        title = al.name,
                                        subtitle = "${al.artistName} · ${al.trackCount} 首",
                                        coverUrl = al.coverUrl,
                                        onClick = { onOpenAlbum(al) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineSongResultRow(
    track: TrackEntity,
    isCurrent: Boolean,
    downloadProgress: Float?,
    accentColor: Color,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    com.example.core.design.CommercialTrackRow(
        track = track,
        isCurrent = isCurrent,
        downloadProgress = downloadProgress ?: if (track.isDownloaded) 1f else null,
        onPlay = onPlay,
        onDownload = onDownload,
        modifier = modifier
    )
}

@Composable
private fun OnlineCoverListRow(
    title: String,
    subtitle: String,
    coverUrl: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(coverUrl)
                .crossfade(300)
                .build(),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1F222A))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptySearchHint(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge, color = InkMuted)
    }
}
