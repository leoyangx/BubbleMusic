package com.example.feature.library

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.liquidGlass
import com.example.data.local.TrackEntity
import com.example.feature.player.CollectionDetail
import com.example.feature.player.LibrarySubTab
import com.example.feature.player.PlayerUiState
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassDark65
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SodaCoral

/**
 * Full 4-tab Local Music Asset Vault:
 *  - 单曲 (Tracks) | 歌单 (Playlists) | 专辑 (Albums) | 艺人 (Artists)
 *  - Zero-permission SAF import for individual audio files & full music folders
 *  - In-app custom Playlist creation & navigation to rich blurred-header detail views
 */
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
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                    color = accentColor,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            if (uiState.isImporting) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .liquidGlass(shape = CircleShape, accentTint = accentColor)
                        .testTag("library_create_playlist_btn")
                        .clickable { showCreatePlaylistDialog = true }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.create_playlist),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // SAF Zero-Permission Import Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LibraryImportButton(
                icon = Icons.Rounded.AudioFile,
                label = stringResource(R.string.import_files),
                accentColor = accentColor,
                emphasized = true,
                testTagName = "library_import_files",
                onClick = onImportFiles,
                modifier = Modifier.weight(1f)
            )
            LibraryImportButton(
                icon = Icons.Rounded.FolderOpen,
                label = stringResource(R.string.import_folder),
                accentColor = accentColor,
                emphasized = false,
                testTagName = "library_import_folder",
                onClick = onImportFolder,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4 Editorial Sub-Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                LibrarySubTab.TRACKS to stringResource(R.string.tab_tracks),
                LibrarySubTab.PLAYLISTS to stringResource(R.string.tab_playlists),
                LibrarySubTab.ALBUMS to stringResource(R.string.tab_albums),
                LibrarySubTab.ARTISTS to stringResource(R.string.tab_artists)
            )
            tabs.forEach { (tab, label) ->
                val selected = uiState.libraryTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(if (selected) accentColor.copy(alpha = 0.22f) else GlassWhite10)
                        .border(
                            1.dp,
                            if (selected) accentColor.copy(alpha = 0.56f) else GlassWhite16,
                            CircleShape
                        )
                        .testTag("library_tab_${tab.name}")
                        .clickable { onSelectSubTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) InkPrimary else InkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sub-Tab Content
        when (uiState.libraryTab) {
            LibrarySubTab.TRACKS -> {
                LazyColumn(
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomClearance + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(uiState.allTracks, key = { it.id }) { track ->
                        val isCurrent = uiState.currentTrack?.id == track.id
                        val trackAccent = Color(track.accentColor)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = if (isCurrent) trackAccent.copy(alpha = 0.16f) else Color(0x66121623),
                                    accentTint = if (isCurrent) trackAccent else Color.White,
                                    highlightAlpha = if (isCurrent) 0.40f else 0.14f
                                )
                                .testTag("library_track_${track.id}")
                                .clickable { onPlayTrack(track) }
                                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtworkImage(
                                track = track,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCurrent) trackAccent else InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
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
                                    tint = trackAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(track) },
                                modifier = Modifier.testTag("library_fav_${track.id}")
                            ) {
                                Icon(
                                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_favorite),
                                    tint = if (track.isFavorite) SodaCoral else InkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            LibrarySubTab.PLAYLISTS -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomClearance + 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(uiState.playlists, key = { it.playlist.id }) { summary ->
                        val cover = summary.tracks.firstOrNull()
                        val cardAccent = cover?.let { Color(it.accentColor) } ?: accentColor
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.05f)
                                .liquidGlass(shape = RoundedCornerShape(20.dp), accentTint = cardAccent)
                                .testTag("library_playlist_${summary.playlist.id}")
                                .clickable { onOpenDetail(CollectionDetail.PlaylistDetail(summary)) }
                        ) {
                            if (cover != null) {
                                TrackArtworkImage(
                                    track = cover,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().alpha(0.45f)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, ObsidianBase.copy(alpha = 0.88f))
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
                                    text = "${summary.tracks.size} 首",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cardAccent,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(GlassDark65)
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                                Column {
                                    Text(
                                        text = summary.playlist.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = InkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (summary.playlist.description.isNotBlank()) {
                                        Text(
                                            text = summary.playlist.description,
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
            }

            LibrarySubTab.ALBUMS -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 152.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomClearance + 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(uiState.albums, key = { it.name }) { album ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenDetail(CollectionDetail.AlbumDetail(album)) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, GlassWhite16, RoundedCornerShape(18.dp))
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

            LibrarySubTab.ARTISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomClearance + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(uiState.artists, key = { it.name }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(18.dp))
                                .clickable { onOpenDetail(CollectionDetail.ArtistDetail(artist)) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, GlassWhite16, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                TrackArtworkImage(track = artist.coverTrack, modifier = Modifier.fillMaxSize())
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary
                                )
                                Text(
                                    text = "${artist.tracks.size} 首作品",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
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
private fun LibraryImportButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    emphasized: Boolean,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .liquidGlass(
                shape = RoundedCornerShape(16.dp),
                containerColor = if (emphasized) accentColor.copy(alpha = 0.20f) else GlassWhite10,
                accentTint = if (emphasized) accentColor else Color.White,
                highlightAlpha = if (emphasized) 0.42f else 0.16f
            )
            .testTag(testTagName)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.cd_import),
            tint = if (emphasized) accentColor else InkPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = InkPrimary)
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = { Text(stringResource(R.string.create_playlist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("歌单名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_playlist_name")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("氛围简介（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, desc) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("dialog_playlist_confirm")
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
