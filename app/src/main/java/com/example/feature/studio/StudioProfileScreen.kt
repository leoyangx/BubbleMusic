package com.example.feature.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.liquidGlass
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.feature.dsp.MasteringCurveCanvas
import com.example.feature.player.PlayerUiState
import com.example.feature.player.StageDisplayMode
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase

/**
 * Personal Listening Dashboard & Acoustic Studio Settings screen ("我的").
 */
@Composable
fun StudioProfileScreen(
    uiState: PlayerUiState,
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    accentColor: Color,
    bottomClearance: Dp,
    onSelectPreset: (DspPreset) -> Unit,
    onSelectOutputDevice: (OutputDeviceProfile) -> Unit,
    onSelectStageMode: (StageDisplayMode) -> Unit,
    onOpenMasteringConsole: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listenMinutes = (uiState.stats.totalListeningSeconds / 60L).coerceAtLeast(0L)
    val favoriteCount = uiState.allTracks.count { it.isFavorite }
    val localCount = uiState.allTracks.count { !it.isBuiltIn }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomClearance + 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .testTag("studio_profile_screen")
    ) {
        item {
            Column {
                Text(
                    text = "声学档案",
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary
                )
                Text(
                    text = "汽泡音乐 · 独立母带本地播放器",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }
        }

        // 2x2 Real Listening Analytics Stat Tiles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        value = "$listenMinutes",
                        unit = "MIN",
                        label = "累计沉浸聆听",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = "${uiState.stats.totalTrackPlays}",
                        unit = "PLAYS",
                        label = "累计播放次数",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        value = "$favoriteCount",
                        unit = "LIKES",
                        label = "红心精选曲目",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = "$localCount",
                        unit = "LOCAL",
                        label = "本机导入无损",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Global Acoustic Engine Quick Console Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(24.dp), accentTint = accentColor, highlightAlpha = 0.30f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "全局母带音效",
                                style = MaterialTheme.typography.titleLarge,
                                color = InkPrimary
                            )
                            Text(
                                text = "${dspConfig.preset.title} · ${dspConfig.outputDevice.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .testTag("studio_open_console_btn")
                            .clickable(onClick = onOpenMasteringConsole)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "精调",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ObsidianBase
                        )
                    }
                }

                MasteringCurveCanvas(
                    dspConfig = dspConfig,
                    bands = telemetry.bands,
                    curveColor = if (dspConfig.isEffectivelyActive) accentColor else InkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                )

                // Quick Preset Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DspPreset.entries, key = { "studio_p_${it.id}" }) { preset ->
                        val selected = dspConfig.preset == preset && (dspConfig.enabled || preset == DspPreset.ORIGINAL)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(if (selected) accentColor.copy(alpha = 0.22f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, CircleShape)
                                .clickable { onSelectPreset(preset) }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) InkPrimary else InkSecondary
                            )
                        }
                    }
                }

                // Output Device Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutputDeviceProfile.entries.forEach { device ->
                        val selected = dspConfig.outputDevice == device
                        val devIcon = when (device) {
                            OutputDeviceProfile.EARBUDS_TWS -> Icons.Rounded.Earbuds
                            OutputDeviceProfile.OVER_EAR -> Icons.Rounded.Headphones
                            OutputDeviceProfile.SPEAKER -> Icons.Rounded.Speaker
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accentColor.copy(alpha = 0.18f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, RoundedCornerShape(14.dp))
                                .clickable { onSelectOutputDevice(device) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = devIcon,
                                contentDescription = null,
                                tint = if (selected) accentColor else InkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = device.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Default Flow Stage Aesthetic Preference
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "漫游播放视图风格",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val modes = listOf(
                        Triple(StageDisplayMode.COVER, Icons.Rounded.PhotoLibrary, "氛围封面"),
                        Triple(StageDisplayMode.VINYL, Icons.Rounded.Album, "黑胶唱机"),
                        Triple(StageDisplayMode.LYRICS, Icons.Rounded.Lyrics, "沉浸歌词")
                    )
                    modes.forEach { (mode, icon, label) ->
                        val selected = uiState.stageMode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) accentColor.copy(alpha = 0.20f) else GlassWhite10)
                                .border(1.dp, if (selected) accentColor else GlassWhite16, RoundedCornerShape(16.dp))
                                .clickable { onSelectStageMode(mode) }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) accentColor else InkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Local Music Quick Import Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "本地曲库管理",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Text(
                    text = "零存储权限安全直读 · 自动解析内嵌高清封面、提取主题光晕色与同目录 .lrc 歌词",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor.copy(alpha = 0.18f))
                            .border(1.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onImportFiles),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AudioFile, null, tint = accentColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.import_files), style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassWhite10)
                            .border(1.dp, GlassWhite16, RoundedCornerShape(14.dp))
                            .clickable(onClick = onImportFolder),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.import_folder), style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    unit: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .liquidGlass(shape = RoundedCornerShape(20.dp), accentTint = accentColor, highlightAlpha = 0.20f)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary
        )
    }
}
