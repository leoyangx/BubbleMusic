package com.example.core.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Double-precision stereo 2nd-order IIR biquad filter implementing the
 * Robert Bristow-Johnson (RBJ) Audio EQ Cookbook using Transposed Direct Form II
 * for minimal quantization noise and high numerical stability at low frequencies.
 */
class StereoBiquadFilter {
    @Volatile private var b0 = 1.0
    @Volatile private var b1 = 0.0
    @Volatile private var b2 = 0.0
    @Volatile private var a1 = 0.0
    @Volatile private var a2 = 0.0

    private var z1L = 0.0
    private var z2L = 0.0
    private var z1R = 0.0
    private var z2R = 0.0

    fun reset() {
        z1L = 0.0
        z2L = 0.0
        z1R = 0.0
        z2R = 0.0
    }

    fun configureHighPass(sampleRate: Int, freqHz: Double, q: Double = 0.707) {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val f0 = freqHz.coerceIn(12.0, sr * 0.45)
        val w0 = 2.0 * PI * f0 / sr
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.2))

        val nb0 = (1.0 + cosW0) / 2.0
        val nb1 = -(1.0 + cosW0)
        val nb2 = (1.0 + cosW0) / 2.0
        val na0 = 1.0 + alpha
        val na1 = -2.0 * cosW0
        val na2 = 1.0 - alpha
        setNormalized(nb0, nb1, nb2, na0, na1, na2)
    }

    fun configureLowShelf(sampleRate: Int, freqHz: Double, gainDb: Double, slope: Double = 0.72) {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val f0 = freqHz.coerceIn(20.0, sr * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f0 / sr
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val nb0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val nb1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val nb2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val na0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val na1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val na2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        setNormalized(nb0, nb1, nb2, na0, na1, na2)
    }

    fun configureHighShelf(sampleRate: Int, freqHz: Double, gainDb: Double, slope: Double = 0.72) {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val f0 = freqHz.coerceIn(20.0, sr * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f0 / sr
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val nb0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val nb1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val nb2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val na0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val na1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val na2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
        setNormalized(nb0, nb1, nb2, na0, na1, na2)
    }

    fun configurePeaking(sampleRate: Int, freqHz: Double, gainDb: Double, q: Double) {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val f0 = freqHz.coerceIn(20.0, sr * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f0 / sr
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.2))

        val nb0 = 1.0 + alpha * a
        val nb1 = -2.0 * cosW0
        val nb2 = 1.0 - alpha * a
        val na0 = 1.0 + alpha / a
        val na1 = -2.0 * cosW0
        val na2 = 1.0 - alpha / a
        setNormalized(nb0, nb1, nb2, na0, na1, na2)
    }

    private fun setNormalized(nb0: Double, nb1: Double, nb2: Double, na0: Double, na1: Double, na2: Double) {
        if (na0 == 0.0 || !na0.isFinite()) return
        b0 = nb0 / na0
        b1 = nb1 / na0
        b2 = nb2 / na0
        a1 = na1 / na0
        a2 = na2 / na0
    }

    fun processLeft(input: Double): Double {
        val out = b0 * input + z1L
        z1L = b1 * input - a1 * out + z2L
        z2L = b2 * input - a2 * out
        return if (out.isFinite()) out else 0.0
    }

    fun processRight(input: Double): Double {
        val out = b0 * input + z1R
        z1R = b1 * input - a1 * out + z2R
        z2R = b2 * input - a2 * out
        return if (out.isFinite()) out else 0.0
    }
}
