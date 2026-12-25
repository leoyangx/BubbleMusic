package com.example.feature.studio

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.design.CommercialTrackRow
import com.example.core.design.EditorialTabStrip
import com.example.core.design.bouncingClickable
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.data.local.PlaylistEntity
import com.example.data.local.TrackEntity
import com.example.data.remote.OnlinePlaylistCard
import com.example.data.local.PlaylistSummary
import com.example.feature.library.CreatePlaylistDialog
import com.example.feature.player.CollectionDetail
import com.example.feature.player.PlayerUiState
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.CanvasBase
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SodaCoral
import com.example.ui.theme.SodaGold
import com.example.ui.theme.SodaMint
import com.example.ui.theme.SurfaceLevel1
import com.example.ui.theme.SurfaceLevel2
import com.example.ui.theme.TabularMetaStyle

/**
 * Commercial Personal Music Home ("我的"):
 *  - Unified Aurora Identity Hero combining NetEase Avatar / Nickname / VIP Gold badge / Listening Time
 *  - All utility tools (Sound Effects, Streaming Quality, Cache Clear, Local Import, Logout) cleanly
 *    tucked inside the top-right Settings & Audio Management sheet so music assets own the first screen!
 *  - Immediate Hero "我喜欢的音乐" card with Heart Mode quick play
 *  - Borderless sliding-underline tabs: 歌单 | 云端 | 最近播放 | 本地曲目
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioProfileScreen(
    uiState: PlayerUiState,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    accentColor: Color,
    bottomClearance: Dp,
    onPlayTrack: (TrackEntity) -> Unit,
    onOpenDetail: (CollectionDetail) -> Unit,
    onOpenOnlinePlaylist: (OnlinePlaylistCard) -> Unit,
    onCreatePlaylist: (name: String, description: String) -> Unit,
    onOpenMasteringConsole: (initialTab: Int) -> Unit,
    onOpenQrLogin: () -> Unit,
    onLogoutAccount: () -> Unit,
    onClearAudioCache: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0=歌单, 1=云端, 2=最近播放, 3=本地曲目
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val totalSec = uiState.stats.totalListeningSeconds.coerceAtLeast(0L)
    val totalHours = totalSec / 3600L
    val totalMins = (totalSec % 3600L) / 60L
    val favoriteTracks = remember(uiState.allTracks) { uiState.allTracks.filter { it.isFavorite } }
    val session = uiState.accountSession
    val subTabs = listOf("歌单", "云端", "最近播放", "本地")

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomClearance + 28.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("studio_profile_screen")
    ) {
        // 1. Unified Editorial Aurora Identity Hero (Avatar + Identity + Listening Time + Settings button)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(254.dp)
                    .clipToBounds()
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(R.drawable.img_profile_aurora_banner_1798117911131)
                        .crossfade(350)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color(0x400A0B0E),
                                    0.40f to Color(0x300A0B0E),
                                    0.78f to Color(0xD80A0B0E),
                                    1.0f to CanvasBase
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Row: Subtle Listening-Time Counter Pill + Settings Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.36f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = SodaMint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "累计聆听 ${totalHours}h ${totalMins}m",
                                style = TabularMetaStyle.copy(fontSize = 11.5.sp),
                                color = InkPrimary.copy(alpha = 0.90f)
                            )
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("studio_open_console_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.36f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "音频与设置",
                                    tint = InkPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Bottom Row: User Identity (Avatar + Name + VIP / QR Login CTA)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(SurfaceLevel2)
                                .bouncingClickable(scaleDown = 0.94f) {
                                    if (!session.isLoggedIn) onOpenQrLogin()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (session.isLoggedIn && session.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(session.avatarUrl)
                                        .crossfade(300)
                                        .build(),
                                    contentDescription = session.nickname,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = InkSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (session.isLoggedIn) {
                                        session.nickname.ifBlank { "网易云乐迷" }
                                    } else {
                                        "汽泡乐迷"
                                    },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (session.isVip) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(SodaGold.copy(alpha = 0.22f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "黑胶 VIP",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = SodaGold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (session.isLoggedIn) {
                                    "云端歌单 ${uiState.userCloudPlaylists.size} · 曲库 ${uiState.allTracks.size} 首 · ${uiState.onlineQuality.shortBadge}"
                                } else {
                                    "游客模式已就绪 · 登录同步网易云歌单与日推"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!session.isLoggedIn) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .bouncingClickable(scaleDown = 0.94f, onClick = onOpenQrLogin)
                                    .testTag("studio_qr_login_btn")
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "扫码登录",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CanvasBase
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Hero "我喜欢的音乐" Card (Commercial Anchor Right Below Header!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF2B1620), Color(0xFF17161E))
                        )
                    )
                    .bouncingClickable(scaleDown = 0.975f) {
                        onOpenDetail(
                            CollectionDetail.PlaylistDetail(
                                PlaylistSummary(
                                    playlist = PlaylistEntity(
                                        id = "virtual_favorites",
                                        name = "我喜欢的音乐",
                                        description = "我的心动红心收藏"
                                    ),
                                    tracks = favoriteTracks
                                )
                            )
                        )
                    }
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFFFF4D6D), Color(0xFF9B1D43))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "我喜欢的音乐",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = InkPrimary
                        )
                        Text(
                            text = "${favoriteTracks.size} 首心动收藏",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                    }

                    if (favoriteTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .bouncingClickable(scaleDown = 0.94f) {
                                    onPlayTrack(favoriteTracks.first())
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = InkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "心动播放",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkPrimary
                            )
                        }
                    } else {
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

        // 3. Borderless Sliding-Indicator Sub-Tabs
        item {
            Spacer(modifier = Modifier.height(14.dp))
            EditorialTabStrip(
                tabs = subTabs,
                selectedIndex = selectedSubTab,
                onSelect = { selectedSubTab = it },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            HorizontalDivider(color = HairlineDivider, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 4. Tab Content
        when (selectedSubTab) {
            0 -> { // 自建歌单
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "自建歌单 (${uiState.playlists.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted
                        )
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable { showCreatePlaylistDialog = true }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = InkSecondary, modifier = Modifier.size(16.dp))
                            Text("新建", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                        }
                    }
                }

                items(uiState.playlists, key = { "my_pl_${it.playlist.id}" }) { summary ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .bouncingClickable(scaleDown = 0.98f) {
                                onOpenDetail(CollectionDetail.PlaylistDetail(summary))
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceLevel1),
                            contentAlignment = Alignment.Center
                        ) {
                            val cover = summary.tracks.firstOrNull()
                            if (cover != null) {
                                TrackArtworkImage(track = cover, modifier = Modifier.fillMaxSize())
                            } else {
                                Icon(Icons.Rounded.GraphicEq, null, tint = SodaMint, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = summary.playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${summary.tracks.size} 首",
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

            1 -> { // 云端同步歌单
                if (!session.isLoggedIn) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(SurfaceLevel1)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = SodaMint,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "同步你的网易云歌单",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "扫码登录后即可同步红心喜欢、自建与收藏歌单，并解锁更高在线音质",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(SodaMint)
                                    .bouncingClickable(scaleDown = 0.96f, onClick = onOpenQrLogin)
                                    .padding(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "立即扫码登录",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CanvasBase
                                )
                            }
                        }
                    }
                } else if (uiState.userCloudPlaylists.isEmpty()) {
                    item {
                        Text(
                            text = "正在同步你的云端歌单…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                        )
                    }
                } else {
                    items(uiState.userCloudPlaylists, key = { "cloud_pl_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .bouncingClickable(scaleDown = 0.98f) { onOpenOnlinePlaylist(pl) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(pl.coverUrl)
                                    .crossfade(300)
                                    .build(),
                                contentDescription = pl.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceLevel1)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pl.trackCount} 首 · 云端同步",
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

            2 -> { // 最近播放
                val recent = uiState.recentlyPlayed
                if (recent.isEmpty()) {
                    item {
                        Text(
                            text = "暂无最近播放记录",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                        )
                    }
                } else {
                    items(recent, key = { "recent_${it.id}" }) { track ->
                        CommercialTrackRow(
                            track = track,
                            isCurrent = uiState.currentTrack?.id == track.id,
                            isPlaying = uiState.isPlaying,
                            onPlay = { onPlayTrack(track) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            else -> { // 本地曲目
                if (uiState.allTracks.isEmpty()) {
                    item {
                        Text(
                            text = "暂未导入本地歌曲，可在右上角设置中扫描音乐文件夹",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                        )
                    }
                } else {
                    items(uiState.allTracks, key = { "local_${it.id}" }) { track ->
                        CommercialTrackRow(
                            track = track,
                            isCurrent = uiState.currentTrack?.id == track.id,
                            isPlaying = uiState.isPlaying,
                            onPlay = { onPlayTrack(track) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    // Settings & Audio Management Sheet (all utility actions neatly organized here!)
    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "音频与曲库设置",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                ProfileSettingRow(
                    icon = Icons.Rounded.HighQuality,
                    title = "在线播放音质",
                    valueText = uiState.onlineQuality.label,
                    onClick = {
                        showSettingsSheet = false
                        onOpenMasteringConsole(0)
                    }
                )
                ProfileSettingRow(
                    icon = Icons.Rounded.Equalizer,
                    title = "声学母带音效",
                    valueText = if (dspConfig.isEffectivelyActive) dspConfig.preset.shortTitle else "原声直通",
                    onClick = {
                        showSettingsSheet = false
                        onOpenMasteringConsole(1)
                    }
                )
                val cacheMb = uiState.audioCacheSizeBytes / (1024.0 * 1024.0)
                val cacheLabel = if (cacheMb < 0.1) "0.0 MB" else String.format("%.1f MB", cacheMb)
                ProfileSettingRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "清理音频流缓存",
                    valueText = cacheLabel,
                    onClick = {
                        onClearAudioCache()
                    }
                )
                ProfileSettingRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "扫描本地音乐文件夹",
                    valueText = "免权限直读",
                    onClick = {
                        showSettingsSheet = false
                        onImportFolder()
                    }
                )
                ProfileSettingRow(
                    icon = Icons.Rounded.AudioFile,
                    title = "导入本地单曲",
                    valueText = "FLAC / WAV / MP3",
                    onClick = {
                        showSettingsSheet = false
                        onImportFiles()
                    }
                )

                if (session.isLoggedIn) {
                    ProfileSettingRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "退出网易云账号",
                        valueText = session.nickname,
                        iconTint = SodaCoral,
                        onClick = {
                            showSettingsSheet = false
                            onLogoutAccount()
                        }
                    )
                } else {
                    ProfileSettingRow(
                        icon = Icons.Rounded.QrCodeScanner,
                        title = "网易云扫码登录",
                        valueText = "解锁日推与黑胶音质",
                        onClick = {
                            showSettingsSheet = false
                            onOpenQrLogin()
                        }
                    )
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
private fun ProfileSettingRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    iconTint: Color = SodaMint,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceLevel2)
            .bouncingClickable(scaleDown = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = InkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
