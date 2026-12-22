package com.example.core.dsp

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import android.util.Log

/**
 * Complementary API 28+ HAL DynamicsProcessing bridge adding 4-band Multi-Band
 * Compression (MBC) glue + brickwall safety limiter with graceful degradation.
 */
class NativeDynamicsBridge {
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var attachedSessionId: Int = 0

    fun attachToSession(audioSessionId: Int, config: DspConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || audioSessionId == 0) return
        if (attachedSessionId == audioSessionId && dynamicsProcessing != null) {
            applyConfig(config)
            return
        }
        release()
        try {
            val dpConfig = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, false, 0, true, 4, false, 0, true
            ).build()
            dynamicsProcessing = DynamicsProcessing(0, audioSessionId, dpConfig)
            attachedSessionId = audioSessionId
            applyConfig(config)
        } catch (t: Throwable) {
            Log.w("NativeDynamicsBridge", "HAL DynamicsProcessing unavailable: ${t.message}")
            release()
        }
    }

    fun applyConfig(config: DspConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val dp = dynamicsProcessing ?: return
        try {
            val active = config.isEffectivelyActive
            dp.enabled = active
            if (!active) return

            val glue = config.loudnessLevel
            val cutoffs = floatArrayOf(160f, 650f, 3500f, 20000f)
            val thresholds = floatArrayOf(
                -18f - config.bassBoost * 4f,
                -20f,
                -19f - config.vocalClarity * 3f,
                -22f
            )
            val ratios = floatArrayOf(
                1.6f + glue * 1.1f,
                1.4f + glue * 0.6f,
                1.5f + glue * 0.9f,
                1.4f + glue * 0.7f
            )
            val postGains = floatArrayOf(
                0.8f * config.bassBoost,
                0.0f,
                0.6f * config.vocalClarity,
                0.7f * config.airDetail
            )

            for (i in 0 until 4) {
                val band = DynamicsProcessing.MbcBand(
                    true, cutoffs[i], if (i == 0) 14f else 8f, if (i == 0) 120f else 85f,
                    ratios[i], thresholds[i], 8f, -78f, 1.0f, 0f, postGains[i]
                )
                dp.setMbcBandAllChannelsTo(i, band)
            }
            val limiter = DynamicsProcessing.Limiter(true, true, 0, 2f, 45f, 10f, -0.6f, 0f)
            dp.setLimiterAllChannelsTo(limiter)
        } catch (t: Throwable) {
            Log.w("NativeDynamicsBridge", "Failed applying DynamicsProcessing: ${t.message}")
        }
    }

    fun release() {
        try {
            dynamicsProcessing?.release()
        } catch (_: Throwable) {
        } finally {
            dynamicsProcessing = null
            attachedSessionId = 0
        }
    }
}
