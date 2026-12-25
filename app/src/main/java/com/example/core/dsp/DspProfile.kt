package com.example.core.dsp

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/**
 * Sound Quality rendering engines mirroring the dual-tab "音质" sheet:
 *  - SPATIAL_ATMOS: Lossless 32-bit Float + stereo early reflections & wide acoustic soundstage
 *  - STUDIO_MASTER: Audiophile studio monitor transparency (surgical anti-mud + silky 13.5kHz air)
 *  - LOSSLESS_DIRECT: Bit-perfect 32-bit Float dry bypass preserving 100% raw FLAC waveform
 */
enum class SoundQualityMode(
    val id: String,
    val title: String,
    val badge: String,
    val subtitle: String,
    val extraSpatialWidth: Double,
    val extraRoomMix: Double,
    val extraAirDb: Double,
    val extraAntiMudDb: Double,
    val extraVocalDb: Double
) {
    SPATIAL_ATMOS(
        id = "spatial_atmos",
        title = "全景声",
        badge = "32-bit",
        subtitle = "无损全面升级，沉浸式空间环绕与自然早反射声场",
        extraSpatialWidth = 0.14,
        extraRoomMix = 0.055,
        extraAirDb = 0.8,
        extraAntiMudDb = -0.5,
        extraVocalDb = 0.4
    ),
    STUDIO_MASTER(
        id = "studio_master",
        title = "录音室母带",
        badge = "Hi-Res",
        subtitle = "还原录音室监听级通透纯净，去除低中频浑浊提升解析",
        extraSpatialWidth = 0.05,
        extraRoomMix = 0.015,
        extraAirDb = 1.1,
        extraAntiMudDb = -0.9,
        extraVocalDb = 0.7
    ),
    LOSSLESS_DIRECT(
        id = "lossless_direct",
        title = "无损原声直通",
        badge = "Bit-Perfect",
        subtitle = "32-bit Float 零染色直出，完整保留 FLAC 原始动态",
        extraSpatialWidth = 0.0,
        extraRoomMix = 0.0,
        extraAirDb = 0.0,
        extraAntiMudDb = 0.0,
        extraVocalDb = 0.0
    );

    companion object {
        fun fromId(id: String?): SoundQualityMode =
            entries.firstOrNull { it.id == id } ?: STUDIO_MASTER
    }
}

/**
 * Output transducer acoustic compensation calibrated gently so commercial FLAC
 * never clips or loses clarity across headphones and phone speakers.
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
        label = "入耳耳机",
        subBassDeltaDb = 0.4,
        harmonicDelta = 0.02,
        antiMudDeltaDb = -0.3,
        vocalDeltaDb = 0.2,
        airDeltaDb = 0.4,
        widthMultiplier = 1.04
    ),
    OVER_EAR(
        id = "over_ear",
        label = "头戴耳机",
        subBassDeltaDb = 0.0,
        harmonicDelta = 0.0,
        antiMudDeltaDb = 0.0,
        vocalDeltaDb = 0.15,
        airDeltaDb = 0.25,
        widthMultiplier = 0.96
    ),
    SPEAKER(
        id = "speaker",
        label = "外放扬声器",
        subBassDeltaDb = 1.0,
        harmonicDelta = 0.08,
        antiMudDeltaDb = -0.8,
        vocalDeltaDb = 0.7,
        airDeltaDb = 0.8,
        widthMultiplier = 1.10
    );

    companion object {
        fun fromId(id: String?): OutputDeviceProfile =
            entries.firstOrNull { it.id == id } ?: EARBUDS_TWS
    }
}

/**
 * 10 Audiophile-Calibrated Sound Presets designed for lossless FLAC without distortion,
 * matching the 2-column "音效" preset grid with zero paywalls.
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
    val roomAmbience: Float,
    val warmthFactor: Float = 0f,
    val bodyMidDb: Double = 0.0
) {
    SMART_MASTER(
        id = "smart_master",
        title = "智能音效",
        shortTitle = "智能音效",
        subtitle = "旗舰平衡调校，饱满通透不失真",
        badge = "MASTER",
        bassBoost = 0.48f,
        vocalClarity = 0.56f,
        spatialWidth = 0.46f,
        airDetail = 0.58f,
        roomAmbience = 0.22f,
        warmthFactor = 0.05f,
        bodyMidDb = 0.3
    ),
    SURROUND_360(
        id = "surround_360",
        title = "360环绕",
        shortTitle = "360环绕",
        subtitle = "多角度超大声场体验",
        badge = "360°",
        bassBoost = 0.42f,
        vocalClarity = 0.52f,
        spatialWidth = 0.88f,
        airDetail = 0.72f,
        roomAmbience = 0.74f,
        warmthFactor = 0.0f,
        bodyMidDb = -0.2
    ),
    SUPER_BASS(
        id = "super_bass",
        title = "超重低音",
        shortTitle = "超重低音",
        subtitle = "48Hz 紧致深潜，澎湃不轰头",
        badge = "BASS+",
        bassBoost = 0.86f,
        vocalClarity = 0.44f,
        spatialWidth = 0.42f,
        airDetail = 0.50f,
        roomAmbience = 0.16f,
        warmthFactor = 0.12f,
        bodyMidDb = -0.4
    ),
    VOCAL_PURE(
        id = "vocal_pure",
        title = "清澈人声",
        shortTitle = "清澈人声",
        subtitle = "更具穿透力的贴耳人声体验",
        badge = "VOCAL",
        bassBoost = 0.22f,
        vocalClarity = 0.88f,
        spatialWidth = 0.34f,
        airDetail = 0.68f,
        roomAmbience = 0.14f,
        warmthFactor = 0.0f,
        bodyMidDb = 0.9
    ),
    AUDIO_3D(
        id = "audio_3d",
        title = "3D音效",
        shortTitle = "3D音效",
        subtitle = "足不出户享受立体环绕现场",
        badge = "3D",
        bassBoost = 0.46f,
        vocalClarity = 0.50f,
        spatialWidth = 0.94f,
        airDetail = 0.78f,
        roomAmbience = 0.82f,
        warmthFactor = 0.0f,
        bodyMidDb = -0.3
    ),
    HIFI_LIVE(
        id = "hifi_live",
        title = "HIFI现场",
        shortTitle = "HIFI现场",
        subtitle = "音乐厅自然早反射，亲临现场",
        badge = "LIVE",
        bassBoost = 0.44f,
        vocalClarity = 0.62f,
        spatialWidth = 0.72f,
        airDetail = 0.84f,
        roomAmbience = 0.64f,
        warmthFactor = 0.04f,
        bodyMidDb = 0.2
    ),
    ELECTRONIC(
        id = "electronic",
        title = "动感电音",
        shortTitle = "动感电音",
        subtitle = "紧致鼓点瞬态，电子节拍张力",
        badge = "EDM",
        bassBoost = 0.78f,
        vocalClarity = 0.48f,
        spatialWidth = 0.70f,
        airDetail = 0.80f,
        roomAmbience = 0.28f,
        warmthFactor = 0.0f,
        bodyMidDb = -0.6
    ),
    ROCK_LIVE(
        id = "rock_live",
        title = "摇滚音效",
        shortTitle = "摇滚音效",
        subtitle = "再现饱含激情的乐器分离与节奏",
        badge = "ROCK",
        bassBoost = 0.64f,
        vocalClarity = 0.72f,
        spatialWidth = 0.56f,
        airDetail = 0.68f,
        roomAmbience = 0.34f,
        warmthFactor = 0.08f,
        bodyMidDb = 0.8
    ),
    VINYL_RETRO(
        id = "vinyl_retro",
        title = "复古唱片",
        shortTitle = "复古唱片",
        subtitle = "黑胶温暖韵味，顺滑耐听质感",
        badge = "VINYL",
        bassBoost = 0.52f,
        vocalClarity = 0.52f,
        spatialWidth = 0.32f,
        airDetail = 0.22f,
        roomAmbience = 0.26f,
        warmthFactor = 0.42f,
        bodyMidDb = 1.0
    ),
    ORIGINAL(
        id = "original",
        title = "关闭音效",
        shortTitle = "原声",
        subtitle = "零染色原音直出",
        badge = "DIRECT",
        bassBoost = 0f,
        vocalClarity = 0f,
        spatialWidth = 0f,
        airDetail = 0f,
        roomAmbience = 0f,
        warmthFactor = 0f,
        bodyMidDb = 0.0
    );

    companion object {
        fun fromId(id: String?): DspPreset = when (id) {
            "soda_master" -> SMART_MASTER
            "spatial_hall" -> SURROUND_360
            "deep_pulse" -> SUPER_BASS
            "vinyl_warmth" -> VINYL_RETRO
            else -> entries.firstOrNull { it.id == id } ?: SMART_MASTER
        }
    }
}

data class DspConfig(
    val enabled: Boolean = true,
    val temporaryBypass: Boolean = false,
    val qualityMode: SoundQualityMode = SoundQualityMode.SPATIAL_ATMOS,
    val preset: DspPreset = DspPreset.SMART_MASTER,
    val outputDevice: OutputDeviceProfile = OutputDeviceProfile.EARBUDS_TWS,
    val bassBoost: Float = DspPreset.SMART_MASTER.bassBoost,
    val vocalClarity: Float = DspPreset.SMART_MASTER.vocalClarity,
    val spatialWidth: Float = DspPreset.SMART_MASTER.spatialWidth,
    val airDetail: Float = DspPreset.SMART_MASTER.airDetail,
    val loudnessLevel: Float = DspPreset.SMART_MASTER.roomAmbience, // Controls Spatial Room Ambience & Air Depth
    val warmthFactor: Float = DspPreset.SMART_MASTER.warmthFactor
) {
    /**
     * Active whenever not temporarily bypassed, and either a sound effect preset is enabled
     * or a non-direct SoundQualityMode (全景声 / 录音室母带) is active.
     */
    val isEffectivelyActive: Boolean
        get() = !temporaryBypass && (
            (enabled && preset != DspPreset.ORIGINAL) ||
                qualityMode != SoundQualityMode.LOSSLESS_DIRECT
            )

    private val presetActive: Boolean
        get() = enabled && preset != DspPreset.ORIGINAL

    fun withPreset(newPreset: DspPreset): DspConfig = copy(
        enabled = newPreset != DspPreset.ORIGINAL,
        preset = newPreset,
        bassBoost = newPreset.bassBoost,
        vocalClarity = newPreset.vocalClarity,
        spatialWidth = newPreset.spatialWidth,
        airDetail = newPreset.airDetail,
        loudnessLevel = newPreset.roomAmbience,
        warmthFactor = newPreset.warmthFactor
    )

    fun withQualityMode(mode: SoundQualityMode): DspConfig = if (mode == SoundQualityMode.LOSSLESS_DIRECT) {
        copy(
            qualityMode = mode,
            enabled = false,
            preset = DspPreset.ORIGINAL,
            bassBoost = 0f,
            vocalClarity = 0f,
            spatialWidth = 0f,
            airDetail = 0f,
            loudnessLevel = 0f,
            warmthFactor = 0f
        )
    } else {
        copy(qualityMode = mode)
    }

    // Tight 48Hz sub-bass low-shelf: deep punch without muddying 180Hz-250Hz
    val subBassGainDb: Double
        get() = if (!isEffectivelyActive) 0.0 else {
            val base = if (presetActive) bassBoost * 3.8 else 0.3
            (base + outputDevice.subBassDeltaDb).coerceIn(-1.5, 5.2)
        }

    // Surgical 230Hz anti-mud carve: instantly lifts veil off vocals & acoustic instruments
    val antiMudCutDb: Double
        get() = if (!isEffectivelyActive) 0.0 else {
            val base = if (presetActive) (-vocalClarity * 1.6 - bassBoost * 0.65 + warmthFactor * 0.9) else 0.0
            (base + qualityMode.extraAntiMudDb + outputDevice.antiMudDeltaDb).coerceIn(-3.6, 0.8)
        }

    // Gentle 900Hz musical body contour
    val bodyContourDb: Double
        get() = if (!isEffectivelyActive || !presetActive) 0.0 else preset.bodyMidDb.coerceIn(-1.2, 1.4)

    // Audiophile 3.0kHz vocal presence & detail sweet spot (never harsh 1.8kHz honk)
    val vocalPresenceDb: Double
        get() = if (!isEffectivelyActive) 0.0 else {
            val base = if (presetActive) vocalClarity * 2.5 else 0.0
            (base + qualityMode.extraVocalDb + outputDevice.vocalDeltaDb).coerceIn(-0.8, 3.8)
        }

    // Subtle 6.5kHz de-harshing polish for fatigue-free Hi-Res listening
    val sibilanceTameDb: Double
        get() = if (!isEffectivelyActive) 0.0 else (-0.45 - warmthFactor * 1.4).coerceIn(-2.4, 0.0)

    // Silky 13.5kHz air shelf: crystalline Hi-Res sheen & micro-detail
    val airShelfDb: Double
        get() = if (!isEffectivelyActive) 0.0 else {
            val base = if (presetActive) ((airDetail - 0.15f) * 3.4 - warmthFactor * 1.8) else 0.0
            (base + qualityMode.extraAirDb + outputDevice.airDeltaDb).coerceIn(-2.2, 4.4)
        }

    // Clean band-limited (<85Hz) 2nd-harmonic sub-bass warmth (strictly gentle, zero distortion)
    val harmonicBassDrive: Double
        get() = if (!isEffectivelyActive || !presetActive) 0.0 else {
            (bassBoost * 0.10 + outputDevice.harmonicDelta).coerceIn(0.0, 0.18)
        }

    // Mono-bass-anchored (>150Hz) Mid/Side stereo soundstage width
    val sideWidthGain: Double
        get() = if (!isEffectivelyActive) 1.0 else {
            val baseWidth = if (presetActive) spatialWidth * 0.34 else 0.0
            (1.0 + (baseWidth + qualityMode.extraSpatialWidth) * outputDevice.widthMultiplier)
                .coerceIn(0.92, 1.48)
        }

    // Real 4-tap prime-length damped stereo early reflections wet mix (creates true 3D room immersion!)
    val roomReflectionMix: Double
        get() = if (!isEffectivelyActive) 0.0 else {
            val base = if (presetActive) loudnessLevel * 0.145 else 0.0
            (base + qualityMode.extraRoomMix).coerceIn(0.0, 0.18)
        }

    // Gentle loudness-matched output trim so enhanced FLAC always feels effortless and never quieter
    val makeupGainLinear: Double
        get() = if (!isEffectivelyActive) 1.0 else 1.06

    /**
     * Synthesizes a smooth 64-point logarithmic frequency response curve (25Hz..18kHz, dB)
     * matching the active 6-band mastering parametric filter bank.
     */
    fun computeCurvePoints(pointCount: Int = 64): List<Float> {
        if (!isEffectivelyActive) return List(pointCount) { 0f }
        val minLog = ln(25.0)
        val maxLog = ln(18000.0)
        return List(pointCount) { i ->
            val t = i.toDouble() / (pointCount - 1).coerceAtLeast(1)
            val freq = exp(minLog + (maxLog - minLog) * t)
            var db = 0.0
            db += subBassGainDb / (1.0 + (freq / 58.0).pow(2.2))
            db += antiMudCutDb * bell(freq, 230.0, 0.52)
            db += bodyContourDb * bell(freq, 900.0, 0.65)
            db += vocalPresenceDb * bell(freq, 3000.0, 0.62)
            db += sibilanceTameDb * bell(freq, 6500.0, 0.38)
            db += airShelfDb / (1.0 + (11500.0 / freq).pow(2.2))
            db.toFloat().coerceIn(-6f, 8f)
        }
    }

    private fun bell(freq: Double, center: Double, widthOctaves: Double): Double {
        val d = ln(freq / center) / widthOctaves
        return exp(-0.5 * d * d)
    }
}
