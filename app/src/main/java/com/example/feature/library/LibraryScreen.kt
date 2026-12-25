package com.example.feature.library

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.design.CommercialTrackRow
import com.example.core.design.EditorialTabStrip
import com.example.core.design.bouncingClickable
import com.example.data.local.TrackEntity
import com.example.feature.player.CollectionDetail
import com.example.feature.player.LibrarySubTab
import com.example.feature.player.PlayerUiState
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.CanvasBase
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaMint
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2

/**
 * Commercial Minimalist Music Library Vault ("曲库"):
 *  - Clean 28sp editorial header with subtle sync + action menu icons (file-manager clutter removed)
 *  - Borderless sliding-underline text tabs: 单曲 | 歌单 | 专辑 | 艺人
 *  - Borderless 64.dp flagship track rows with animated playing equalizer & heart toggle
 *  - Cover-first 2-column album grid & circular artist directory with spring press physics
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    accentColor: Color,
    bottomClearance: Dp,
    onSelectSubTab: (LibrarySubTab) -> Unit,
    onPlayTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onOpenDetail: (CollectionDetail) -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onRefreshLocal: () -> Unit,
    onImportFolder: () -> Unit,
    onImportFiles: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showManageSheet by remember { mutableStateOf(false) }

    val spinTransition = rememberInfiniteTransition(label = "lib_sync_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "lib_sync_angle"
    )

    val subTabEntries = remember {
        listOf(
            LibrarySubTab.TRACKS,
            LibrarySubTab.PLAYLISTS,
            LibrarySubTab.ALBUMS,
            LibrarySubTab.ARTISTS
        )
    }
    val tabLabels = listOf(
        stringResource(R.string.tab_tracks),
        stringResource(R.string.tab_playlists),
        stringResource(R.string.tab_albums),
        stringResource(R.string.tab_artists)
    )
    val selectedTabIndex = subTabEntries.indexOf(uiState.libraryTab).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 1. Editorial Header (20dp left, compact clean icon actions on right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.nav_library),
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary
                )
                Text(
                    text = "${uiState.allTracks.size} 首",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefreshLocal,
                    modifier = Modifier.testTag("library_refresh_local")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = if (uiState.isImporting) SodaMint else InkSecondary,
                        modifier = Modifier
                            .size(21.dp)
                            .rotate(if (uiState.isImporting) spinAngle else 0f)
                    )
                }
                IconButton(
                    onClick = { showManageSheet = true },
                    modifier = Modifier.testTag("library_create_playlist_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "导入或新建",
                        tint = InkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // 2. Borderless Commercial Sliding-Indicator Tabs
        EditorialTabStrip(
            tabs = tabLabels,
            selectedIndex = selectedTabIndex,
            onSelect = { idx -> onSelectSubTab(subTabEntries[idx]) },
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        HorizontalDivider(color = HairlineDivider, thickness = 0.6.dp)

        // 3. Sub-Tab Content
        when (uiState.libraryTab) {
            LibrarySubTab.TRACKS -> {
                if (uiState.allTracks.isEmpty()) {
                    LibraryEmptyState(
                        title = "本地曲库为空",
                        subtitle = "轻触下方添加本地无损目录，或通过发现页下载歌曲到本机",
                        primaryLabel = "扫描本地文件夹",
                        onPrimaryClick = onImportFolder,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = bottomClearance + 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Sleek Play-All Action Row
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(CircleShape)
                                        .bouncingClickable(scaleDown = 0.96f) {
                                            uiState.allTracks.firstOrNull()?.let(onPlayTrack)
                                        }
                                        .padding(end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(SodaMint),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.play_all),
                                            tint = CanvasBase,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Text(
                                        text = "播放全部",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = "(${uiState.allTracks.size})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkMuted
                                    )
                                }
                            }
                        }

                        items(uiState.allTracks, key = { it.id }) { track ->
                            CommercialTrackRow(
                                track = track,
                                isCurrent = uiState.currentTrack?.id == track.id,
                                isPlaying = uiState.isPlaying,
                                showFavoriteButton = true,
                                onPlay = { onPlayTrack(track) },
                                onToggleFavorite = { onToggleFavorite(track) }
                            )
                        }
                    }
                }
            }

            LibrarySubTab.PLAYLISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 14.dp,
                        bottom = bottomClearance + 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(uiState.playlists, key = { it.playlist.id }) { summary ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .bouncingClickable(scaleDown = 0.98f) {
                                    onOpenDetail(CollectionDetail.PlaylistDetail(summary))
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceLevel1),
                                contentAlignment = Alignment.Center
                            ) {
                                val coverTrack = summary.tracks.firstOrNull()
                                if (coverTrack != null) {
                                    TrackArtworkImage(track = coverTrack, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = SodaMint,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = summary.playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${summary.tracks.size} 首 · ${summary.playlist.description.ifBlank { "自建歌单" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = InkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Clean Create-New-Playlist Row
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .bouncingClickable(scaleDown = 0.98f) { showCreatePlaylistDialog = true }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceLevel1),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = InkSecondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "新建歌单",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }

            LibrarySubTab.ALBUMS -> {
                if (uiState.albums.isEmpty()) {
                    LibraryEmptyState(
                        title = "暂无专辑",
                        subtitle = "导入或下载歌曲后将自动按专辑归类展示",
                        primaryLabel = "扫描本地文件夹",
                        onPrimaryClick = onImportFolder,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 152.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 16.dp,
                            bottom = bottomClearance + 28.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(uiState.albums, key = { it.name }) { album ->
                            Column(
                                modifier = Modifier
                                    .bouncingClickable(scaleDown = 0.96f) {
                                        onOpenDetail(CollectionDetail.AlbumDetail(album))
                                    },
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TrackArtworkImage(
                                    track = album.coverTrack,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceLevel1)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${album.artist} · ${album.tracks.size} 首",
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
            }

            LibrarySubTab.ARTISTS -> {
                if (uiState.artists.isEmpty()) {
                    LibraryEmptyState(
                        title = "暂无艺人",
                        subtitle = "导入或下载歌曲后将按歌手自动整理",
                        primaryLabel = "扫描本地文件夹",
                        onPrimaryClick = onImportFolder,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 12.dp,
                            bottom = bottomClearance + 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(uiState.artists, key = { it.name }) { artist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .bouncingClickable(scaleDown = 0.98f) {
                                        onOpenDetail(CollectionDetail.ArtistDetail(artist))
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceLevel1),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val first = artist.tracks.firstOrNull()
                                    if (first != null) {
                                        TrackArtworkImage(track = first, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = InkSecondary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${artist.tracks.size} 首作品",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = InkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Sleek Bottom Action Sheet for Local Vault Management (keeps main Library page 100% clean)
    if (showManageSheet) {
        ModalBottomSheet(
            onDismissRequest = { showManageSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SurfaceLevel1,
            contentColor = InkPrimary,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "曲库管理",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LibraryManageSheetItem(
                    icon = Icons.Rounded.PlaylistAdd,
                    title = "新建自建歌单",
                    subtitle = "整理你的私人精选合集",
                    onClick = {
                        showManageSheet = false
                        showCreatePlaylistDialog = true
                    }
                )
                LibraryManageSheetItem(
                    icon = Icons.Rounded.FolderOpen,
                    title = "扫描本地音乐文件夹",
                    subtitle = "零权限直读 FLAC · WAV · MP3 · .lrc 歌词",
                    testTagName = "library_import_folder",
                    onClick = {
                        showManageSheet = false
                        onImportFolder()
                    }
                )
                LibraryManageSheetItem(
                    icon = Icons.Rounded.AudioFile,
                    title = "导入本地单曲",
                    subtitle = "选取单个或多个音频文件加入曲库",
                    onClick = {
                        showManageSheet = false
                        onImportFiles()
                    }
                )
                LibraryManageSheetItem(
                    icon = Icons.Rounded.Refresh,
                    title = "立即刷新本地曲库",
                    subtitle = "同步新增音频并清理已删除文件",
                    onClick = {
                        showManageSheet = false
                        onRefreshLocal()
                    }
                )
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name, desc ->
                onCreatePlaylist(name, desc)
                showCreatePlaylistDialog = false
            }
        )
    }
}

@Composable
private fun LibraryManageSheetItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTagName: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceLevel2)
            .let { if (testTagName != null) it.testTag(testTagName) else it }
            .bouncingClickable(scaleDown = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SodaMint,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        }
    }
}

@Composable
private fun LibraryEmptyState(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = InkMuted,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge, color = InkPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
        Spacer(modifier = Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(SodaMint)
                .bouncingClickable(scaleDown = 0.96f, onClick = onPrimaryClick)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelLarge,
                color = CanvasBase
            )
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLevel1,
        title = {
            Text(
                text = stringResource(R.string.create_playlist),
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("歌单名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("一句话描述（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), description.trim()) }
            ) {
                Text("创建", color = SodaMint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = InkMuted)
            }
        }
    )
}
