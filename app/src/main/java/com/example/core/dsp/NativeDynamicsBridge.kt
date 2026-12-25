package com.example.core.dsp

/**
 * Software-limiter-only HAL bridge.
 *
 * Android's hardware-layer DynamicsProcessing AudioEffect is intentionally bypassed because
 * on many OEM AudioFlinger/HAL implementations, attaching a HAL audio effect alongside high-bitrate
 * 24-bit/96kHz FLAC streams introduces metallic static/buzzing artifacts. Peak safety and brickwall
 * limiting (-0.54 dBFS) are handled entirely in 64-bit Double precision inside
 * [SodaMasteringAudioProcessor] with zero HAL interference.
 */
class NativeDynamicsBridge {
    fun attachToSession(@Suppress("UNUSED_PARAMETER") audioSessionId: Int, @Suppress("UNUSED_PARAMETER") config: DspConfig) {
        // Intentionally no-op: limiting is performed cleanly in software by SodaMasteringAudioProcessor.
    }

    fun applyConfig(@Suppress("UNUSED_PARAMETER") config: DspConfig) {
        // Intentionally no-op.
    }

    fun release() {
        // Intentionally no-op.
    }
}
