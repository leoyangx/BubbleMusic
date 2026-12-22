package com.example.feature.dsp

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.design.liquidGlass
import com.example.core.dsp.AudioTelemetry
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.ui.theme.GlassWhite10
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.GlassWhite24
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ObsidianSurface
import kotlin.math.roundToInt

/**
 * Commercial studio mastering console featuring:
 *  - Live 20Hz-20kHz EQ response curve + 24-band real-time FFT overlay
 *  - Live gain-rider & limiter attenuation telemetry strip
 *  - Output transducer compensation selector (TWS / Over-Ear / Speaker)
 *  - Instant press-and-hold A/B dry comparison bar with haptic feedback
 *  - 6 curated mastering signatures + 5 real-time studio sliders
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasteringConsoleSheet(
    dspConfig: DspConfig,
    telemetry: AudioTelemetry,
    accentColor: Color,
    onDismiss: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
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
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val curveColor by animateColorAsState(
        targetValue = if (dspConfig.isEffectivelyActive) accentColor else InkMuted,
        animationSpec = tween(220),
        label = "console_curve_color"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = InkPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(GlassWhite24)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
        ) {
            // Top Studio Title + Master Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (dspConfig.isEffectivelyActive) accentColor else InkMuted)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.dsp_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = when {
                                dspConfig.temporaryBypass -> stringResource(R.string.dsp_bypass_active)
                                dspConfig.isEffectivelyActive -> "${dspConfig.preset.title} · 6-Stage PCM"
                                else -> stringResource(R.string.dsp_engine_off)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dspConfig.isEffectivelyActive) accentColor else InkMuted
                        )
                    }
                }

                Switch(
                    checked = dspConfig.enabled && dspConfig.preset != DspPreset.ORIGINAL,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("dsp_master_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBase,
                        checkedTrackColor = accentColor,
                        uncheckedTrackColor = GlassWhite16,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Analyzer Panel: Live Curve + 24-Band FFT + Live Telemetry + Hold-to-Compare A/B
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        containerColor = ObsidianBase.copy(alpha = 0.85f),
                        accentTint = curveColor,
                        highlightAlpha = 0.22f
                    )
                    .padding(16.dp)
            ) {
                // Live Studio Metering Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val gainSign = if (telemetry.dynamicGainDb >= 0f) "+" else ""
                    MeterReadout("自动响度", "$gainSign${"%.1f".format(telemetry.dynamicGainDb)} dB", accentColor)
                    MeterReadout("限幅保护", "-${"%.1f".format(telemetry.limiterAttenuationDb)} dB", InkSecondary)
                    MeterReadout("声场拓宽", "${"%.2f".format(dspConfig.sideWidthGain)}x", accentColor)
                }

                Spacer(modifier = Modifier.height(12.dp))

                MasteringCurveCanvas(
                    dspConfig = dspConfig,
                    bands = telemetry.bands,
                    curveColor = curveColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(114.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("60Hz", "240Hz", "1.8kHz", "5.2kHz", "12kHz").forEach { freq ->
                        Text(text = freq, style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Press-and-Hold A/B Bypass Comparison Bar
                val isHolding = dspConfig.temporaryBypass
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isHolding) Color.White.copy(alpha = 0.18f) else accentColor.copy(alpha = 0.15f))
                        .border(
                            1.dp,
                            if (isHolding) Color.White.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.38f),
                            RoundedCornerShape(14.dp)
                        )
                        .testTag("dsp_ab_compare_button")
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
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = null,
                        tint = if (isHolding) InkPrimary else accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isHolding) {
                            stringResource(R.string.dsp_bypass_active)
                        } else {
                            stringResource(R.string.dsp_compare_hold)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isHolding) InkPrimary else accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Transducer Acoustic Compensation Strip
            Text(
                text = stringResource(R.string.dsp_output_device),
                style = MaterialTheme.typography.labelLarge,
                color = InkSecondary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                            .border(
                                1.dp,
                                if (selected) accentColor else GlassWhite16,
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("dsp_device_${device.id}")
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
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = device.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) InkPrimary else InkSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 6 Curated Sound Signatures
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(DspPreset.entries, key = { it.id }) { preset ->
                    val selected = dspConfig.preset == preset && (dspConfig.enabled || preset == DspPreset.ORIGINAL)
                    Column(
                        modifier = Modifier
                            .width(134.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) accentColor.copy(alpha = 0.18f) else GlassWhite10)
                            .border(
                                width = if (selected) 1.2.dp else 1.dp,
                                color = if (selected) accentColor else GlassWhite16,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .testTag("dsp_preset_${preset.id}")
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (selected) accentColor else InkMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = preset.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accentColor else InkMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 5 Precision Acoustic Sliders
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ConsoleSliderRow(
                    label = stringResource(R.string.dsp_param_bass),
                    value = dspConfig.bassBoost,
                    accentColor = accentColor,
                    testTagName = "dsp_slider_bass",
                    onValueChange = { onUpdateSliders(it, null, null, null, null) }
                )
                ConsoleSliderRow(
                    label = stringResource(R.string.dsp_param_vocal),
                    value = dspConfig.vocalClarity,
                    accentColor = accentColor,
                    testTagName = "dsp_slider_vocal",
                    onValueChange = { onUpdateSliders(null, it, null, null, null) }
                )
                ConsoleSliderRow(
                    label = stringResource(R.string.dsp_param_stage),
                    value = dspConfig.spatialWidth,
                    accentColor = accentColor,
                    testTagName = "dsp_slider_spatial",
                    onValueChange = { onUpdateSliders(null, null, it, null, null) }
                )
                ConsoleSliderRow(
                    label = stringResource(R.string.dsp_param_air),
                    value = dspConfig.airDetail,
                    accentColor = accentColor,
                    testTagName = "dsp_slider_air",
                    onValueChange = { onUpdateSliders(null, null, null, it, null) }
                )
                ConsoleSliderRow(
                    label = stringResource(R.string.dsp_param_loudness),
                    value = dspConfig.loudnessLevel,
                    accentColor = accentColor,
                    testTagName = "dsp_slider_loudness",
                    onValueChange = { onUpdateSliders(null, null, null, null, it) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { onSelectPreset(dspConfig.preset) },
                        modifier = Modifier.testTag("dsp_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = InkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.dsp_reset),
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeterReadout(label: String, value: String, valueColor: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = valueColor)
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
        val pxPerDb = h * 0.064f

        // 0 dB hairline
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(0f, zeroY),
            end = Offset(w, zeroY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        )

        // Real-time 24-band FFT silhouette
        if (bands.isNotEmpty()) {
            val slotW = w / bands.size
            bands.forEachIndexed { idx, energy ->
                val barH = energy * h * 0.70f
                drawRect(
                    color = curveColor.copy(alpha = 0.12f),
                    topLeft = Offset(idx * slotW + slotW * 0.22f, h - barH),
                    size = androidx.compose.ui.geometry.Size(slotW * 0.56f, barH)
                )
            }
        }

        // Smooth Bezier curve
        val linePath = Path()
        val fillPath = Path()
        curvePoints.forEachIndexed { idx, db ->
            val x = (idx.toFloat() / (curvePoints.size - 1)) * w
            val y = (zeroY - db * pxPerDb).coerceIn(6.dp.toPx(), h - 6.dp.toPx())
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, zeroY)
                fillPath.lineTo(x, y)
            } else {
                val prevX = ((idx - 1).toFloat() / (curvePoints.size - 1)) * w
                val prevY = (zeroY - curvePoints[idx - 1] * pxPerDb).coerceIn(6.dp.toPx(), h - 6.dp.toPx())
                val midX = (prevX + x) / 2f
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            }
        }
        fillPath.lineTo(w, zeroY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(curveColor.copy(alpha = 0.34f), curveColor.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = linePath,
            color = curveColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun ConsoleSliderRow(
    label: String,
    value: Float,
    accentColor: Color,
    testTagName: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
            Text(
                text = "${(value * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTagName),
            colors = SliderDefaults.colors(
                thumbColor = InkPrimary,
                activeTrackColor = accentColor,
                inactiveTrackColor = GlassWhite16
            )
        )
    }
}
