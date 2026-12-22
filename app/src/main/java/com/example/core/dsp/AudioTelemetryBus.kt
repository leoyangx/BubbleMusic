package com.example.core.dsp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioTelemetry(
    val bassEnergy: Float = 0f,
    val vocalEnergy: Float = 0f,
    val airEnergy: Float = 0f,
    val rmsLevel: Float = 0f,
    val peakLevel: Float = 0f,
    val dynamicGainDb: Float = 0f,
    val limiterAttenuationDb: Float = 0f,
    val bands: List<Float> = List(24) { 0f }
)

/**
 * Real-time zero-permission audio telemetry bus driven directly by the Media3 PCM
 * mastering processor. Powers cover-reactive fluid aura, vinyl halo, waveform bloom,
 * and live gain-reduction metering without requiring RECORD_AUDIO permission.
 */
object AudioTelemetryBus {
    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    fun publish(
        bassEnergy: Float,
        vocalEnergy: Float,
        airEnergy: Float,
        rmsLevel: Float,
        peakLevel: Float,
        dynamicGainDb: Float,
        limiterAttenuationDb: Float,
        bands: FloatArray
    ) {
        _telemetry.value = AudioTelemetry(
            bassEnergy = bassEnergy.coerceIn(0f, 1f),
            vocalEnergy = vocalEnergy.coerceIn(0f, 1f),
            airEnergy = airEnergy.coerceIn(0f, 1f),
            rmsLevel = rmsLevel.coerceIn(0f, 1f),
            peakLevel = peakLevel.coerceIn(0f, 1f),
            dynamicGainDb = dynamicGainDb.coerceIn(-6f, 8f),
            limiterAttenuationDb = limiterAttenuationDb.coerceIn(0f, 6f),
            bands = bands.map { it.coerceIn(0f, 1f) }
        )
    }

    fun reset() {
        _telemetry.value = AudioTelemetry()
    }
}
