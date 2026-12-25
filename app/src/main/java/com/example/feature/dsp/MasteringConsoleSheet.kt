package com.example.feature.dsp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.core.dsp.SoundQualityMode
import com.example.data.local.OnlineAudioQuality
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SodaMint
import kotlin.math.roundToInt

private val SheetCharcoal = Color(0xFF17181C)
private val SheetCardBg = Color(0xFF22242A)
private val SheetCardSelectedBg = Color(0xFF282D35)

/**
 * Soda-Music-inspired Dual-Tab Audio Console (图6 & 图7) — stripped of all VIP/ad clutter:
 *  - Tab 0 ("音质"): Online streaming quality (标准/极高/无损/Hi-Res) + 64-bit internal rendering engines
 *  - Tab 1 ("音效"): Iconic 2-column dark rounded card grid + A/B dry compare + Pro sliders
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasteringConsoleSheet(
    dspConfig: DspConfig,
    onlineQuality: OnlineAudioQuality = OnlineAudioQuality.LOSSLESS,
    telemetry: AudioTelemetry,
    accentColor: Color,
    initialTab: Int = 1, // 0 = 音质, 1 = 音效
    onDismiss: () -> Unit,
    onSelectOnlineQuality: (OnlineAudioQuality) -> Unit = {},
    onSelectQualityMode: (SoundQualityMode) -> Unit,
    onSelectPreset: (DspPreset) -> Unit,
    onSelectOutputDevice: (OutputDeviceProfile) -> Unit,
    onTemporaryBypass: (Boolean) -> Unit,
    onUpdateSliders: (
        bassBoost: Float?,
        vocalClarity: Float?,
        spatialWidth: Float?,
        airDetail: Float?,
        loudnessLevel: Float?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var showProTuning by remember { mutableStateOf(false) }

    val highlightAccent = SodaMint
    val animatedCurveColor by animateColorAsState(
        targetValue = if (dspConfig.isEffectivelyActive) highlightAccent else InkMuted,
        animationSpec = tween(220),
        label = "dsp_curve_tint"
    )

    ModalBottomSheet(
        onDismissRequest = {
            onTemporaryBypass(false)
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = SheetCharcoal,
        contentColor = InkPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
                .testTag("mastering_console_sheet")
        ) {
            // Centered Dual Tab Header: [ 音质 ]   [ 音效 ] with crisp short emerald underline
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DualSheetTabItem(
                    label = "音质",
                    selected = activeTab == 0,
                    indicatorColor = highlightAccent,
                    testTagName = "dsp_tab_quality",
                    onClick = { activeTab = 0 }
                )
                Spacer(modifier = Modifier.width(34.dp))
                DualSheetTabItem(
                    label = "音效",
                    selected = activeTab == 1,
                    indicatorColor = highlightAccent,
                    testTagName = "dsp_tab_effect",
                    onClick = { activeTab = 1 }
                )
            }

            if (activeTab == 0) {
                // Online Streaming Quality Selector
                Text(
                    text = "在线试听与下载音质（自动向下兼容）",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OnlineAudioQuality.entries.forEach { q ->
                        val selected = onlineQuality == q
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) SheetCardSelectedBg else SheetCardBg)
                                .border(
                                    1.dp,
                                    if (selected) highlightAccent.copy(alpha = 0.7f) else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("online_quality_${q.level}")
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectOnlineQuality(q)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = q.shortBadge,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) highlightAccent else InkPrimary
                            )
                            Text(
                                text = when (q) {
                                    OnlineAudioQuality.STANDARD -> "128k"
                                    OnlineAudioQuality.EXHIGH -> "320k"
                                    OnlineAudioQuality.LOSSLESS -> "FLAC"
                                    OnlineAudioQuality.HIRES -> "96kHz"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "本地 64-bit 声学引擎",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // TAB 0: 音质 (64-bit internal rendering engines)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoundQualityMode.entries.forEach { mode ->
                        val selected = dspConfig.qualityMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) SheetCardSelectedBg else Color.Transparent)
                                .testTag("dsp_quality_${mode.id}")
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectQualityMode(mode)
                                }
                                .padding(horizontal = 14.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = mode.badge,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (selected) ObsidianBase else InkPrimary.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (selected) highlightAccent
                                                else Color.White.copy(alpha = 0.14f)
                                            )
                                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                    )
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 16.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = InkPrimary
                                    )
                                }
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = InkMuted
                                )
                            }

                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(InkPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ObsidianBase,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Output Transducer Compensation Selector
                Text(
                    text = stringResource(R.string.dsp_output_device),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutputDeviceProfile.entries.forEach { device ->
                        val selected = dspConfig.outputDevice == device
                        val icon = when (device) {
                            OutputDeviceProfile.EARBUDS_TWS -> Icons.Rounded.Earbuds
                            OutputDeviceProfile.OVER_EAR -> Icons.Rounded.Headphones
                            OutputDeviceProfile.SPEAKER -> Icons.Rounded.Speaker
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) SheetCardSelectedBg else SheetCardBg)
                                .border(
                                    1.dp,
                                    if (selected) highlightAccent.copy(alpha = 0.65f) else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .testTag("dsp_device_${device.id}")
                                .clickable { onSelectOutputDevice(device) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) highlightAccent else InkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = device.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) InkPrimary else InkSecondary
                            )
                        }
                    }
                }
            } else {
                // TAB 1: 音效 (图6 layout — Iconic 2-Column Rounded Dark Preset Grid!)
                val presets = DspPreset.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    presets.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = dspConfig.preset == preset &&
                                    (dspConfig.enabled || preset == DspPreset.ORIGINAL)
                                SodaPresetGridCard(
                                    preset = preset,
                                    selected = selected,
                                    highlightAccent = highlightAccent,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPreset(preset)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowPresets.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Instant Press-and-Hold A/B Dry FLAC Comparison Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (dspConfig.temporaryBypass) highlightAccent.copy(alpha = 0.22f)
                            else SheetCardBg
                        )
                        .border(
                            1.dp,
                            if (dspConfig.temporaryBypass) highlightAccent else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("dsp_ab_compare_btn")
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTemporaryBypass(true)
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        onTemporaryBypass(false)
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            tint = if (dspConfig.temporaryBypass) highlightAccent else InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (dspConfig.temporaryBypass) {
                                stringResource(R.string.dsp_bypass_active)
                            } else {
                                stringResource(R.string.dsp_compare_hold)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (dspConfig.temporaryBypass) highlightAccent else InkPrimary
                        )
                    }
                }

                // Toggle Pro Sliders & Real-time FFT Curve
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (showProTuning) SheetCardSelectedBg else SheetCardBg)
                        .border(
                            1.dp,
                            if (showProTuning) highlightAccent.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("dsp_pro_tuning_toggle")
                        .clickable { showProTuning = !showProTuning }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (showProTuning) highlightAccent else InkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "精调",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showProTuning) highlightAccent else InkPrimary
                    )
                    Icon(
                        imageVector = if (showProTuning) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = InkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Expandable Pro Mastering Curve + 24-Band FFT + 5 Real-Time Sliders
            AnimatedVisibility(visible = showProTuning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1E2026))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "32-bit Float 实时频谱与 EQ 曲线",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                        TextButton(onClick = { onSelectPreset(dspConfig.preset) }) {
                            Icon(Icons.Rounded.Refresh, null, tint = highlightAccent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.dsp_reset), color = highlightAccent)
                        }
                    }

                    MasteringCurveCanvas(
                        dspConfig = dspConfig,
                        bands = telemetry.bands,
                        curveColor = animatedCurveColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TelemetryChip(
                            label = "响度匹配",
                            value = "%+.1f dB".format(telemetry.dynamicGainDb),
                            accentColor = highlightAccent
                        )
                        TelemetryChip(
                            label = "前瞻限幅",
                            value = "-%.1f dB".format(telemetry.limiterAttenuationDb),
                            accentColor = highlightAccent
                        )
                        TelemetryChip(
                            label = "声场宽度",
                            value = "${(dspConfig.sideWidthGain * 100).roundToInt()}%",
                            accentColor = highlightAccent
                        )
                    }

                    DspSliderRow(
                        label = "48Hz 深潜低频",
                        value = dspConfig.bassBoost,
                        accentColor = highlightAccent,
                        onValueChange = { onUpdateSliders(it, null, null, null, null) }
                    )
                    DspSliderRow(
                        label = "3kHz 贴耳人声",
                        value = dspConfig.vocalClarity,
                        accentColor = highlightAccent,
                        onValueChange = { onUpdateSliders(null, it, null, null, null) }
                    )
                    DspSliderRow(
                        label = "M/S 全景声场",
                        value = dspConfig.spatialWidth,
                        accentColor = highlightAccent,
                        onValueChange = { onUpdateSliders(null, null, it, null, null) }
                    )
                    DspSliderRow(
                        label = "13.5kHz 丝滑空气",
                        value = dspConfig.airDetail,
                        accentColor = highlightAccent,
                        onValueChange = { onUpdateSliders(null, null, null, it, null) }
                    )
                    DspSliderRow(
                        label = "自然空间早反射",
                        value = dspConfig.loudnessLevel,
                        accentColor = highlightAccent,
                        onValueChange = { onUpdateSliders(null, null, null, null, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DualSheetTabItem(
    label: String,
    selected: Boolean,
    indicatorColor: Color,
    testTagName: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag(testTagName)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) InkPrimary else InkMuted
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .size(width = if (selected) 16.dp else 0.dp, height = 3.dp)
                .clip(CircleShape)
                .background(indicatorColor)
        )
    }
}

@Composable
private fun SodaPresetGridCard(
    preset: DspPreset,
    selected: Boolean,
    highlightAccent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SheetCardSelectedBg else SheetCardBg)
            .border(
                width = if (selected) 1.2.dp else 0.5.dp,
                color = if (selected) highlightAccent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.05f),
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("dsp_preset_${preset.id}")
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = preset.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (selected) highlightAccent else InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(highlightAccent)
                )
            }
        }
        Text(
            text = preset.subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelemetryChip(
    label: String,
    value: String,
    accentColor: Color
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GlassWhite10)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = accentColor)
    }
}

@Composable
fun MasteringCurveCanvas(
    dspConfig: DspConfig,
    bands: List<Float>,
    curveColor: Color,
    modifier: Modifier = Modifier
) {
    val curvePoints = remember(dspConfig) { dspConfig.computeCurvePoints(64) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val zeroY = h * 0.56f

        val bandCount = bands.size.coerceAtLeast(1)
        val gap = 3.dp.toPx()
        val bw = ((w - gap * (bandCount - 1)) / bandCount).coerceAtLeast(2.dp.toPx())
        for (i in 0 until bandCount) {
            val e = bands[i].coerceIn(0f, 1f)
            val bh = (e * h * 0.78f).coerceAtLeast(2.dp.toPx())
            val x = i * (bw + gap)
            drawRoundRect(
                color = curveColor.copy(alpha = 0.12f + e * 0.24f),
                topLeft = Offset(x, h - bh),
                size = androidx.compose.ui.geometry.Size(bw, bh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 2f, bw / 2f)
            )
        }

        drawLine(
            color = GlassWhite16,
            start = Offset(0f, zeroY),
            end = Offset(w, zeroY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
        )

        val strokePath = Path()
        val fillPath = Path()
        curvePoints.forEachIndexed { idx, db ->
            val x = w * idx / (curvePoints.size - 1).coerceAtLeast(1)
            val y = (zeroY - (db / 7.5f) * (h * 0.44f)).coerceIn(4.dp.toPx(), h - 4.dp.toPx())
            if (idx == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(curveColor.copy(alpha = 0.28f), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = strokePath,
            color = curveColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun DspSliderRow(
    label: String,
    value: Float,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = InkSecondary)
            Text(
                text = "${(value * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = GlassWhite16
            )
        )
    }
}
