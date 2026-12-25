package com.example.feature.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.formatDurationMs
import com.example.core.design.liquidGlass
import com.example.core.dsp.DspConfig
import com.example.data.local.PlaylistSummary
import com.example.data.local.TrackEntity
import com.example.feature.library.CreatePlaylistDialog
import com.example.ui.components.TrackArtworkImage
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.GlassWhite24
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    tracks: List<TrackEntity>,
    currentTrackId: String?,
    shuffleEnabled: Boolean,
    accentColor: Color,
    onDismiss: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSelectTrack: (TrackEntity) -> Unit,
    onRemoveTrack: (TrackEntity) -> Unit,
    onImportFiles: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = InkPrimary,
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.queue_title), style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                    Text("${tracks.size}", style = MaterialTheme.typography.labelMedium, color = accentColor)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = if (shuffleEnabled) accentColor else InkMuted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                onDismiss()
                                onImportFiles()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = accentColor, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.import_files), style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                items(tracks, key = { it.id }) { track ->
                    val isCurrent = track.id == currentTrackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isCurrent) accentColor.copy(alpha = 0.14f) else GlassWhite10)
                            .border(
                                1.dp,
                                if (isCurrent) accentColor.copy(alpha = 0.42f) else Color.Transparent,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onSelectTrack(track)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtworkImage(
                            track = track,
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                ),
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
                            Icon(Icons.Rounded.GraphicEq, null, tint = accentColor, modifier = Modifier.padding(horizontal = 8.dp).size(20.dp))
                        }
                        if (!track.isBuiltIn && tracks.size > 1) {
                            IconButton(onClick = { onRemoveTrack(track) }) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.cd_delete), tint = InkMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: TrackEntity,
    playlists: List<PlaylistSummary>,
    accentColor: Color,
    onDismiss: () -> Unit,
    onAddToPlaylist: (PlaylistSummary) -> Unit,
    onCreateAndAdd: (String, String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = InkPrimary,
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.add_to_playlist), style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                    Text(track.title, style = MaterialTheme.typography.bodyMedium, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                        .clickable { showCreate = true }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, tint = accentColor, modifier = Modifier.size(18.dp))
                    Text("新建", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                items(playlists, key = { it.playlist.id }) { summary ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassWhite10)
                            .border(1.dp, GlassWhite16, RoundedCornerShape(16.dp))
                            .clickable {
                                onAddToPlaylist(summary)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.QueueMusic, null, tint = accentColor, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(summary.playlist.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text("${summary.tracks.size} 首曲目", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onConfirm = { name, desc ->
                onCreateAndAdd(name, desc)
                showCreate = false
                onDismiss()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackInspectorAndControlsSheet(
    track: TrackEntity?,
    dspConfig: DspConfig,
    repeatOne: Boolean,
    playbackSpeed: Float,
    sleepTimerRemainingSec: Int?,
    downloadProgress: Float? = null,
    accentColor: Color,
    onDismiss: () -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit = {},
    onToggleRepeat: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectSleepMinutes: (Int?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = InkPrimary,
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Audio Technical Inspector Panel
            if (track != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(18.dp), accentTint = accentColor)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = accentColor, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.audio_inspector), style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SpecColumn("解码格式", track.formatBadge)
                        SpecColumn("采样率", "${track.sampleRateHz} Hz")
                        SpecColumn("时长", formatDurationMs(track.durationMs))
                    }
                    Text(
                        text = "信号链: 64-bit 内部母带 → ${if (dspConfig.isEffectivelyActive) "${dspConfig.preset.title} (${dspConfig.outputDevice.label}) → TPDF 16-bit PCM" else "Unity Bypass Direct"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor.copy(alpha = 0.9f)
                    )
                }

                // One-tap MediaStore Offline Download Row for online tracks
                if (track.isOnline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassWhite10)
                            .border(
                                1.dp,
                                if (track.isDownloaded) accentColor.copy(alpha = 0.45f) else GlassWhite16,
                                RoundedCornerShape(16.dp)
                            )
                            .testTag("sheet_download_track_btn")
                            .clickable { onDownloadTrack(track) }
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = when {
                                    track.isDownloaded -> "已离线下载至本机"
                                    downloadProgress != null -> "正在下载 (${(downloadProgress * 100).toInt()}%)…"
                                    else -> "下载到本地音乐目录"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "保存至系统 Music/汽泡音乐/ · 离线可播",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                        Text(
                            text = if (track.isDownloaded) "已完成" else "下载",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                }
            }

            // Repeat Mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassWhite10)
                    .border(1.dp, GlassWhite16, RoundedCornerShape(16.dp))
                    .testTag("sheet_repeat_toggle")
                    .clickable(onClick = onToggleRepeat)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = accentColor
                    )
                    Text(if (repeatOne) "单曲循环" else "列表循环", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                }
                Text(if (repeatOne) "ONE" else "ALL", style = MaterialTheme.typography.labelMedium, color = accentColor)
            }

            // Speed Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Speed, null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.playback_speed), style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.8f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { speed ->
                        val selected = kotlin.math.abs(playbackSpeed - speed) < 0.02f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accentColor.copy(alpha = 0.22f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                                .clickable { onSelectSpeed(speed) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${speed}x", style = MaterialTheme.typography.labelMedium, color = if (selected) InkPrimary else InkSecondary)
                        }
                    }
                }
            }

            // Sleep Timer
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Timer, null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.sleep_timer), style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                    }
                    if (sleepTimerRemainingSec != null) {
                        Text(
                            text = "%02d:%02d".format(sleepTimerRemainingSec / 60, sleepTimerRemainingSec % 60),
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "关闭", 15 to "15分", 30 to "30分", 60 to "60分").forEach { (mins, label) ->
                        val selected = (mins == null && sleepTimerRemainingSec == null) ||
                            (mins != null && sleepTimerRemainingSec != null && ((sleepTimerRemainingSec + 59) / 60) in (mins - 1)..mins)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accentColor.copy(alpha = 0.22f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                                .clickable { onSelectSleepMinutes(mins) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) InkPrimary else InkSecondary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SpecColumn(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = InkPrimary)
    }
}

@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 12.dp, bottom = 6.dp)
            .size(width = 42.dp, height = 4.dp)
            .clip(CircleShape)
            .background(GlassWhite24)
    )
}
