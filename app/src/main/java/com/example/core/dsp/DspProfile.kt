package com.example.core.dsp

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/**
 * Output transducer acoustic compensation profiles tailoring psychoacoustic curves
 * for earbuds, over-ear headphones, or smartphone stereo speakers.
 */
enum class OutputDeviceProfile(
    val id: String,
    val label: String,
    val subBassDeltaDb: Double,
    val harmonicDelta: Double,
    val antiMudDeltaDb: Double,
    val vocalDeltaDb: Double,
    val airDeltaDb: Double,
    val widthMultiplier: Double
) {
    EARBUDS_TWS(
        id = "tws",
        label = "入耳 TWS",
        subBassDeltaDb = 0.6,
        harmonicDelta = 0.03,
        antiMudDeltaDb = -0.4,
        vocalDeltaDb = 0.3,
        airDeltaDb = 0.5,
        widthMultiplier = 1.05
    ),
    OVER_EAR(
        id = "over_ear",
        label = "头戴耳机",
        subBassDeltaDb = 0.0,
        harmonicDelta = 0.0,
        antiMudDeltaDb = 0.0,
        vocalDeltaDb = 0.2,
        airDeltaDb = 0.3,
        widthMultiplier = 0.96
    ),
    SPEAKER(
        id = "speaker",
        label = "外放扬声器",
        subBassDeltaDb = 1.4,
        harmonicDelta = 0.10,
        antiMudDeltaDb = -1.0,
        vocalDeltaDb = 0.9,
        airDeltaDb = 1.0,
        widthMultiplier = 1.12
    );

    companion object {
        fun fromId(id: String?): OutputDeviceProfile =
            entries.firstOrNull { it.id == id } ?: EARBUDS_TWS
    }
}

/**
 * Curated commercial-grade mastering signatures calibrated to rival Soda Music's
 * lush, high-density default listening aesthetic using pure native DSP.
 */
enum class DspPreset(
    val id: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val badge: String,
    val bassBoost: Float,
    val vocalClarity: Float,
    val spatialWidth: Float,
    val airDetail: Float,
    val loudnessLevel: Float,
    val warmthFactor: Float = 0f
) {
    SODA_MASTER(
        id = "soda_master",
        title = "汽泡母带",
        shortTitle = "母带",
        subtitle = "均衡澎湃 · 旗舰默认调校",
        badge = "MASTER",
        bassBoost = 0.66f,
        vocalClarity = 0.64f,
        spatialWidth = 0.58f,
        airDetail = 0.62f,
        loudnessLevel = 0.70f,
        warmthFactor = 0.16f
    ),
    SPATIAL_HALL(
        id = "spatial_hall",
        title = "全景沉浸",
        shortTitle = "全景",
        subtitle = "360° 声场拓宽 · 临场空气感",
        badge = "SPATIAL",
        bassBoost = 0.56f,
        vocalClarity = 0.54f,
        spatialWidth = 0.94f,
        airDetail = 0.80f,
        loudnessLevel = 0.64f,
        warmthFactor = 0.10f
    ),
    VOCAL_PURE(
        id = "vocal_pure",
        title = "清澈人声",
        shortTitle = "人声",
        subtitle = "贴耳细腻 · 剥离低频浑浊",
        badge = "VOCAL",
        bassBoost = 0.34f,
        vocalClarity = 0.90f,
        spatialWidth = 0.44f,
        airDetail = 0.74f,
        loudnessLevel = 0.60f,
        warmthFactor = 0.08f
    ),
    DEEP_PULSE(
        id = "deep_pulse",
        title = "澎湃律动",
        shortTitle = "律动",
        subtitle = "下潜低频 · 谐波激励爆发",
        badge = "BASS+",
        bassBoost = 0.92f,
        vocalClarity = 0.50f,
        spatialWidth = 0.64f,
        airDetail = 0.66f,
        loudnessLevel = 0.82f,
        warmthFactor = 0.20f
    ),
    VINYL_WARMTH(
        id = "vinyl_warmth",
        title = "黑胶微醺",
        shortTitle = "黑胶",
        subtitle = "电子管暖色 · 深夜耐听",
        badge = "ANALOG",
        bassBoost = 0.60f,
        vocalClarity = 0.56f,
        spatialWidth = 0.38f,
        airDetail = 0.28f,
        loudnessLevel = 0.52f,
        warmthFactor = 0.80f
    ),
    ORIGINAL(
        id = "original",
        title = "原声直通",
        shortTitle = "原声",
        subtitle = "零染色 · 音频文件原始响应",
        badge = "DIRECT",
        bassBoost = 0f,
        vocalClarity = 0f,
        spatialWidth = 0f,
        airDetail = 0f,
        loudnessLevel = 0f,
        warmthFactor = 0f
    );

    companion object {
        fun fromId(id: String?): DspPreset = entries.firstOrNull { it.id == id } ?: SODA_MASTER
    }
}

data class DspConfig(
    val enabled: Boolean = true,
    val temporaryBypass: Boolean = false,
    val preset: DspPreset = DspPreset.SODA_MASTER,
    val outputDevice: OutputDeviceProfile = OutputDeviceProfile.EARBUDS_TWS,
    val bassBoost: Float = DspPreset.SODA_MASTER.bassBoost,
    val vocalClarity: Float = DspPreset.SODA_MASTER.vocalClarity,
    val spatialWidth: Float = DspPreset.SODA_MASTER.spatialWidth,
    val airDetail: Float = DspPreset.SODA_MASTER.airDetail,
    val loudnessLevel: Float = DspPreset.SODA_MASTER.loudnessLevel,
    val warmthFactor: Float = DspPreset.SODA_MASTER.warmthFactor
) {
    val isEffectivelyActive: Boolean
        get() = enabled && !temporaryBypass && preset != DspPreset.ORIGINAL

    fun withPreset(newPreset: DspPreset): DspConfig = copy(
        enabled = newPreset != DspPreset.ORIGINAL,
        preset = newPreset,
        bassBoost = newPreset.bassBoost,
        vocalClarity = newPreset.vocalClarity,
        spatialWidth = newPreset.spatialWidth,
        airDetail = newPreset.airDetail,
        loudnessLevel = newPreset.loudnessLevel,
        warmthFactor = newPreset.warmthFactor
    )

    val subBassGainDb: Double
        get() = if (!isEffectivelyActive) 0.0 else (bassBoost * 5.4 + outputDevice.subBassDeltaDb).coerceIn(-2.0, 8.0)

    val antiMudCutDb: Double
        get() = if (!isEffectivelyActive) 0.0 else (-vocalClarity * 2.5 - bassBoost * 0.5 + warmthFactor * 1.3 + outputDevice.antiMudDeltaDb).coerceIn(-5.0, 1.5)

    val vocalPresenceDb: Double
        get() = if (!isEffectivelyActive) 0.0 else (vocalClarity * 3.6 + outputDevice.vocalDeltaDb).coerceIn(-1.0, 5.5)

    val sibilanceTameDb: Double
        get() = if (!isEffectivelyActive) 0.0 else (-0.85 - warmthFactor * 2.1).coerceIn(-4.0, 0.0)

    val airShelfDb: Double
        get() = if (!isEffectivelyActive) 0.0 else ((airDetail - 0.14f) * 5.0 - warmthFactor * 2.4 + outputDevice.airDeltaDb).coerceIn(-3.5, 6.5)

    val harmonicBassDrive: Double
        get() = if (!isEffectivelyActive) 0.0 else (bassBoost * 0.22 + warmthFactor * 0.08 + outputDevice.harmonicDelta).coerceIn(0.0, 0.42)

    val sideWidthGain: Double
        get() = if (!isEffectivelyActive) 1.0 else (1.0 + spatialWidth * 0.48 * outputDevice.widthMultiplier).coerceIn(0.85, 1.60)

    val targetRmsLinear: Double
        get() = if (!isEffectivelyActive) 0.18 else (0.17 + loudnessLevel * 0.12)

    /**
     * Synthesizes a smooth 64-point logarithmic frequency response curve (25Hz..18kHz, dB)
     * matching the active parametric filter bank & transducer compensation.
     */
    fun computeCurvePoints(pointCount: Int = 64): List<Float> {
        if (!isEffectivelyActive) return List(pointCount) { 0f }
        val minLog = ln(25.0)
        val maxLog = ln(18000.0)
        return List(pointCount) { i ->
            val t = i.toDouble() / (pointCount - 1).coerceAtLeast(1)
            val freq = exp(minLog + (maxLog - minLog) * t)
            var db = 0.0
            db += subBassGainDb / (1.0 + (freq / 82.0).pow(2.2))
            db += antiMudCutDb * bell(freq, 240.0, 0.55)
            db += vocalPresenceDb * bell(freq, 1850.0, 0.65)
            db += sibilanceTameDb * bell(freq, 5200.0, 0.42)
            db += airShelfDb / (1.0 + (9500.0 / freq).pow(2.1))
            db.toFloat().coerceIn(-6f, 8f)
        }
    }

    private fun bell(freq: Double, center: Double, widthOctaves: Double): Double {
        val d = ln(freq / center) / widthOctaves
        return exp(-0.5 * d * d)
    }
}
