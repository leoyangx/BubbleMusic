package com.example.core.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * 6-Stage Studio Real-Time Media3 PCM Mastering Processor:
 *   Stage 1: 22Hz Sub-Rumble High-Pass DC Cleaner
 *   Stage 2: 5-Band Psychoacoustic Parametric Filter Bank + Transducer Compensation
 *   Stage 3: Sub-Bass Harmonic Exciter (<115Hz warm harmonic enrichment for compact drivers)
 *   Stage 4: Mono-Bass-Anchored Mid/Side Stereo Soundstage Widener
 *   Stage 5: Smooth RMS Adaptive Loudness Normalizer + Optional Analog Tube Warmth
 *   Stage 6: Transparent Soft-Knee Analog Limiter + 128-pt Radix-2 FFT 24-Band Telemetry
 */
@OptIn(UnstableApi::class)
class SodaMasteringAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var config: DspConfig = DspConfig()

    @Volatile
    private var coeffsDirty: Boolean = true

    private var sampleRate: Int = 44100
    private var channelCount: Int = 2

    private val dcBlockerFilter = StereoBiquadFilter()
    private val subBassFilter = StereoBiquadFilter()
    private val antiMudFilter = StereoBiquadFilter()
    private val vocalFilter = StereoBiquadFilter()
    private val sibilanceFilter = StereoBiquadFilter()
    private val airFilter = StereoBiquadFilter()

    private var subLpL = 0.0
    private var subLpR = 0.0
    private var sideLowState = 0.0
    private var subAlpha = 0.015
    private var sideAlpha = 0.019

    private var rmsEnvelope = 0.14
    private var smoothAutoGain = 1.0
    private var activeBlend = 1.0
    private var windowPeak = 0.0
    private var windowLimiterGr = 0.0

    // 128-point Radix-2 FFT for rich 24-band spectrum telemetry
    private val fftSize = 128
    private val fftInput = DoubleArray(fftSize)
    private val fftReal = DoubleArray(fftSize)
    private val fftImag = DoubleArray(fftSize)
    private val hannWindow = DoubleArray(fftSize) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))
    }
    private var fftWriteIdx = 0
    private var decimationCounter = 0
    private var samplesSincePublish = 0
    private val smoothedBands = FloatArray(24)
    private var smoothedBass = 0f
    private var smoothedVocal = 0f
    private var smoothedAir = 0f

    fun updateConfig(newConfig: DspConfig) {
        config = newConfig
        coeffsDirty = true
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        if (inputAudioFormat.channelCount != 1 && inputAudioFormat.channelCount != 2) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        subAlpha = (1.0 - exp(-2.0 * PI * 115.0 / sampleRate)).coerceIn(0.001, 0.5)
        sideAlpha = (1.0 - exp(-2.0 * PI * 140.0 / sampleRate)).coerceIn(0.001, 0.5)
        coeffsDirty = true
        return inputAudioFormat
    }

    override fun onFlush() {
        dcBlockerFilter.reset()
        subBassFilter.reset()
        antiMudFilter.reset()
        vocalFilter.reset()
        sibilanceFilter.reset()
        airFilter.reset()
        subLpL = 0.0
        subLpR = 0.0
        sideLowState = 0.0
        rmsEnvelope = 0.14
        smoothAutoGain = 1.0
        windowPeak = 0.0
        windowLimiterGr = 0.0
        fftWriteIdx = 0
        samplesSincePublish = 0
    }

    override fun onReset() {
        onFlush()
        AudioTelemetryBus.reset()
    }

    private fun refreshCoefficients(cfg: DspConfig) {
        dcBlockerFilter.configureHighPass(sampleRate, 22.0, 0.707)
        subBassFilter.configureLowShelf(sampleRate, 68.0, cfg.subBassGainDb, 0.72)
        antiMudFilter.configurePeaking(sampleRate, 240.0, cfg.antiMudCutDb, 1.15)
        vocalFilter.configurePeaking(sampleRate, 1850.0, cfg.vocalPresenceDb, 0.85)
        sibilanceFilter.configurePeaking(sampleRate, 5200.0, cfg.sibilanceTameDb, 1.50)
        airFilter.configureHighShelf(sampleRate, 12000.0, cfg.airShelfDb, 0.70)
        coeffsDirty = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val cfg = config
        if (coeffsDirty) {
            refreshCoefficients(cfg)
        }

        val outBuffer = replaceOutputBuffer(remaining)
        val isStereo = channelCount == 2
        val frameBytes = channelCount * 2
        val frameCount = remaining / frameBytes

        val targetBlend = if (cfg.isEffectivelyActive) 1.0 else 0.0
        val blendStep = 1.0 / (sampleRate * 0.016).coerceAtLeast(1.0)

        val harmonicDrive = cfg.harmonicBassDrive
        val sideGain = cfg.sideWidthGain
        val targetRms = cfg.targetRmsLinear
        val loudnessAmt = cfg.loudnessLevel.toDouble()
        val warmth = cfg.warmthFactor.toDouble()

        val rmsAttack = 1.0 - exp(-1.0 / (sampleRate * 0.24))
        val rmsRelease = 1.0 - exp(-1.0 / (sampleRate * 0.82))
        val gainSmooth = 1.0 - exp(-1.0 / (sampleRate * 0.34))
        val publishInterval = (sampleRate / 34).coerceAtLeast(512)

        for (frame in 0 until frameCount) {
            val dryL = inputBuffer.short.toDouble() / 32768.0
            val dryR = if (isStereo) inputBuffer.short.toDouble() / 32768.0 else dryL

            activeBlend = when {
                activeBlend < targetBlend -> min(targetBlend, activeBlend + blendStep)
                activeBlend > targetBlend -> max(targetBlend, activeBlend - blendStep)
                else -> targetBlend
            }

            var outL = dryL
            var outR = dryR

            if (activeBlend > 0.0005) {
                // Stage 1 & 2: High-Pass DC Cleaner + 5-Band Parametric Mastering EQ
                var wetL = dcBlockerFilter.processLeft(dryL)
                wetL = subBassFilter.processLeft(wetL)
                wetL = antiMudFilter.processLeft(wetL)
                wetL = vocalFilter.processLeft(wetL)
                wetL = sibilanceFilter.processLeft(wetL)
                wetL = airFilter.processLeft(wetL)

                var wetR = if (isStereo) {
                    var r = dcBlockerFilter.processRight(dryR)
                    r = subBassFilter.processRight(r)
                    r = antiMudFilter.processRight(r)
                    r = vocalFilter.processRight(r)
                    r = sibilanceFilter.processRight(r)
                    airFilter.processRight(r)
                } else {
                    wetL
                }

                // Stage 3: Psychoacoustic Sub-Bass Harmonic Exciter (<115Hz)
                if (harmonicDrive > 0.005) {
                    subLpL += subAlpha * (wetL - subLpL)
                    subLpR += subAlpha * (wetR - subLpR)
                    val satL = tanh(subLpL * 2.5) - subLpL
                    val satR = tanh(subLpR * 2.5) - subLpR
                    wetL += satL * harmonicDrive
                    wetR += satR * harmonicDrive
                }

                // Stage 4: Mono-Bass-Anchored M/S Stereo Soundstage Widener
                if (isStereo && abs(sideGain - 1.0) > 0.005) {
                    val mid = (wetL + wetR) * 0.5
                    val side = (wetL - wetR) * 0.5
                    sideLowState += sideAlpha * (side - sideLowState)
                    val sideHigh = side - sideLowState
                    val shapedSide = sideLowState * 0.35 + sideHigh * sideGain
                    wetL = mid + shapedSide
                    wetR = mid - shapedSide
                }

                // Stage 5: Adaptive RMS Loudness Normalizer + Tube Warmth
                val instantRms = sqrt((wetL * wetL + wetR * wetR) * 0.5 + 1e-9)
                val alphaEnv = if (instantRms > rmsEnvelope) rmsAttack else rmsRelease
                rmsEnvelope += alphaEnv * (instantRms - rmsEnvelope)

                val desiredGain = if (loudnessAmt > 0.01 && rmsEnvelope > 0.016) {
                    val rawRatio = targetRms / rmsEnvelope
                    val blended = 1.0 + (rawRatio - 1.0) * (0.45 + 0.45 * loudnessAmt)
                    blended.coerceIn(0.68, 1.98)
                } else {
                    1.0
                }
                smoothAutoGain += gainSmooth * (desiredGain - smoothAutoGain)

                wetL *= smoothAutoGain
                wetR *= smoothAutoGain

                if (warmth > 0.05) {
                    val drive = 1.0 + warmth * 0.48
                    wetL = tanh(wetL * drive) / tanh(drive)
                    wetR = tanh(wetR * drive) / tanh(drive)
                }

                // Stage 6: Soft-Knee Analog Peak Limiter with Gain Reduction Tracking
                val prePeak = max(abs(wetL), abs(wetR))
                wetL = softLimit(wetL)
                wetR = softLimit(wetR)
                val postPeak = max(abs(wetL), abs(wetR))
                if (prePeak > postPeak && prePeak > 0.01) {
                    val grDb = 20.0 * log10(prePeak / postPeak.coerceAtLeast(1e-5))
                    if (grDb > windowLimiterGr) windowLimiterGr = grDb
                }

                outL = dryL * (1.0 - activeBlend) + wetL * activeBlend
                outR = dryR * (1.0 - activeBlend) + wetR * activeBlend
            }

            val curPeak = max(abs(outL), abs(outR))
            if (curPeak > windowPeak) windowPeak = curPeak

            val pcmL = (outL.coerceIn(-0.999, 0.999) * 32767.0).toInt().toShort()
            outBuffer.putShort(pcmL)
            if (isStereo) {
                val pcmR = (outR.coerceIn(-0.999, 0.999) * 32767.0).toInt().toShort()
                outBuffer.putShort(pcmR)
            }

            // Decimated mono stream (~11kHz effective) feeding 128-point Radix-2 FFT
            val mono = (outL + outR) * 0.5
            decimationCounter++
            if (decimationCounter >= 4) {
                decimationCounter = 0
                fftInput[fftWriteIdx] = mono
                fftWriteIdx = (fftWriteIdx + 1) % fftSize
            }

            samplesSincePublish++
            if (samplesSincePublish >= publishInterval) {
                samplesSincePublish = 0
                publishTelemetry(if (activeBlend > 0.5) smoothAutoGain else 1.0)
                windowPeak *= 0.65
                windowLimiterGr *= 0.5
            }
        }

        outBuffer.flip()
    }

    private fun softLimit(x: Double): Double {
        val ax = abs(x)
        val threshold = 0.76
        if (ax <= threshold) return x
        val excess = ax - threshold
        val shaped = threshold + (0.975 - threshold) * tanh(excess / (0.975 - threshold))
        return if (x >= 0.0) shaped else -shaped
    }

    private fun publishTelemetry(appliedGain: Double) {
        for (i in 0 until fftSize) {
            val srcIdx = (fftWriteIdx + i) % fftSize
            fftReal[i] = fftInput[srcIdx] * hannWindow[i]
            fftImag[i] = 0.0
        }
        computeRadix2Fft(fftReal, fftImag)

        var bassSum = 0f
        var vocalSum = 0f
        var airSum = 0f
        for (b in 0 until 24) {
            val binStart = 1 + (b * 58) / 24
            val binEnd = (1 + ((b + 1) * 58) / 24).coerceAtLeast(binStart + 1).coerceAtMost(62)
            var magSum = 0.0
            for (k in binStart until binEnd) {
                magSum += sqrt(fftReal[k] * fftReal[k] + fftImag[k] * fftImag[k])
            }
            val avgMag = magSum / (binEnd - binStart)
            val normalized = (ln(1.0 + avgMag * 2.1) / 2.55).toFloat().coerceIn(0f, 1f)
            val prev = smoothedBands[b]
            smoothedBands[b] = if (normalized > prev) {
                prev * 0.30f + normalized * 0.70f
            } else {
                prev * 0.78f + normalized * 0.22f
            }
            when {
                b <= 5 -> bassSum += smoothedBands[b]
                b in 6..16 -> vocalSum += smoothedBands[b]
                else -> airSum += smoothedBands[b]
            }
        }

        smoothedBass = smoothedBass * 0.52f + (bassSum / 6f) * 0.48f
        smoothedVocal = smoothedVocal * 0.58f + (vocalSum / 11f) * 0.42f
        smoothedAir = smoothedAir * 0.58f + (airSum / 7f) * 0.42f

        val gainDb = (20.0 * log10(appliedGain.coerceAtLeast(0.1))).toFloat()
        val rmsVis = (rmsEnvelope * 2.9).toFloat().coerceIn(0f, 1f)

        AudioTelemetryBus.publish(
            bassEnergy = smoothedBass,
            vocalEnergy = smoothedVocal,
            airEnergy = smoothedAir,
            rmsLevel = rmsVis,
            peakLevel = windowPeak.toFloat().coerceIn(0f, 1f),
            dynamicGainDb = gainDb,
            limiterAttenuationDb = windowLimiterGr.toFloat().coerceIn(0f, 6f),
            bands = smoothedBands
        )
    }

    private fun computeRadix2Fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
