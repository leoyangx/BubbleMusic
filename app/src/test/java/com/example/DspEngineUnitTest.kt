package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.core.dsp.SodaMasteringAudioProcessor
import com.example.core.dsp.SoundQualityMode
import com.example.core.dsp.StereoBiquadFilter
import com.example.data.local.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class DspEngineUnitTest {

    @Test
    fun `biquad filters remain numerically finite and stable across full sweep`() {
        val filter = StereoBiquadFilter()
        filter.configureLowShelf(48000, 48.0, 3.8, 0.78)
        for (i in 0 until 2048) {
            val sample = sin(2.0 * PI * 55.0 * i / 48000.0) * 0.5
            val outL = filter.processLeft(sample)
            val outR = filter.processRight(sample)
            assertTrue("Left output must stay finite", outL.isFinite())
            assertTrue("Right output must stay finite", outR.isFinite())
            assertTrue("Output should stay bounded", abs(outL) < 4.0)
        }

        filter.configureHighPass(48000, 20.0, 0.707)
        filter.reset()
        var dcTail = 0.0
        for (i in 0 until 8192) {
            dcTail = filter.processLeft(1.0)
        }
        assertTrue("20Hz high-pass must attenuate DC offset", abs(dcTail) < 0.05)
    }

    @Test
    fun `dsp config quality modes, bypass, and transducer profiles compute valid curves`() {
        val master = DspConfig().withPreset(DspPreset.SMART_MASTER)
        assertTrue(master.isEffectivelyActive)
        val masterCurve = master.computeCurvePoints(64)
        assertEquals(64, masterCurve.size)
        assertTrue("Master preset should lift sub-bass cleanly", masterCurve.first() > 0.8f)

        val bypass = master.copy(temporaryBypass = true)
        assertFalse(bypass.isEffectivelyActive)
        assertTrue("Temporary bypass must flatten EQ curve to 0 dB", bypass.computeCurvePoints(32).all { it == 0f })

        val direct = master.withQualityMode(SoundQualityMode.LOSSLESS_DIRECT)
        assertFalse("LOSSLESS_DIRECT should disable DSP coloring", direct.isEffectivelyActive)

        val surround = master.withQualityMode(SoundQualityMode.SPATIAL_ATMOS).withPreset(DspPreset.SURROUND_360)
        assertTrue("360 surround should activate early reflections", surround.roomReflectionMix > 0.08)

        val speaker = master.copy(outputDevice = OutputDeviceProfile.SPEAKER)
        assertTrue(
            "Speaker profile should apply stronger harmonic sub-bass compensation than over-ear",
            speaker.harmonicBassDrive > master.copy(outputDevice = OutputDeviceProfile.OVER_EAR).harmonicBassDrive
        )
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `mastering processor natively handles 24-bit 96kHz Hi-Res FLAC to clean TPDF-dithered 16-bit PCM`() {
        val processor = SodaMasteringAudioProcessor()
        processor.updateConfig(
            DspConfig(
                enabled = true,
                qualityMode = SoundQualityMode.SPATIAL_ATMOS,
                preset = DspPreset.SMART_MASTER
            )
        )
        val outFormat = processor.configure(AudioFormat(96000, 2, C.ENCODING_PCM_24BIT))
        assertEquals(C.ENCODING_PCM_16BIT, outFormat.encoding)
        assertEquals(96000, outFormat.sampleRate)
        assertEquals(2, outFormat.channelCount)
        processor.flush()

        val frames = 1024
        val input = ByteBuffer.allocateDirect(frames * 2 * 3).order(ByteOrder.LITTLE_ENDIAN)
        var drySumSq = 0.0
        for (i in 0 until frames) {
            val l = (sin(2.0 * PI * 440.0 * i / 96000.0) * 0.45)
            val r = (sin(2.0 * PI * 660.0 * i / 96000.0) * 0.45)
            drySumSq += (l * l + r * r) * 0.5
            putInt24LE(input, (l * 8388607.0).toInt())
            putInt24LE(input, (r * 8388607.0).toInt())
        }
        input.flip()

        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(frames * 2 * 2, output.remaining())

        var wetSumSq = 0.0
        var maxPeak = 0.0
        for (i in 0 until frames) {
            val outL = output.short.toDouble() / 32768.0
            val outR = output.short.toDouble() / 32768.0
            maxPeak = maxOf(maxPeak, abs(outL), abs(outR))
            if (i >= frames / 2) {
                wetSumSq += (outL * outL + outR * outR) * 0.5
            }
        }
        val dryRms = sqrt(drySumSq / frames)
        val wetRms = sqrt(wetSumSq / (frames / 2))
        assertTrue("Brickwall limiter must keep peaks <= 0.998", maxPeak <= 0.998)
        assertTrue("Loudness-matched FLAC output must not drop significantly quieter than dry ($wetRms vs $dryRms)", wetRms >= dryRms * 0.85)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `processor stays byte-aligned across split 24-bit buffers and survives BIG_ENDIAN float NaN spikes`() {
        val processor = SodaMasteringAudioProcessor()
        processor.updateConfig(DspConfig(enabled = true, preset = DspPreset.SMART_MASTER))

        // 1. Split 24-bit stereo frame across two queueInput calls (3 bytes + 3 bytes = 1 stereo frame)
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_24BIT))
        processor.flush()
        val raw = ByteArray(12) // 2 stereo 24-bit frames
        val b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        putInt24LE(b, (0.25 * 8388607.0).toInt())
        putInt24LE(b, (-0.25 * 8388607.0).toInt())
        putInt24LE(b, (0.30 * 8388607.0).toInt())
        putInt24LE(b, (-0.30 * 8388607.0).toInt())

        // Send 5 bytes (incomplete frame), then remaining 7 bytes -> must produce exactly 2 frames (8 bytes)
        processor.queueInput(ByteBuffer.wrap(raw, 0, 5))
        assertEquals(0, processor.output.remaining())
        processor.queueInput(ByteBuffer.wrap(raw, 5, 7))
        assertEquals(8, processor.output.remaining())

        // 2. 32-bit float PCM wrapped in a BIG_ENDIAN ByteBuffer (like raw NIO direct buffers) + NaN/Inf spike
        processor.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush()
        val floatFrames = 1024
        val leFloatBytes = ByteBuffer.allocate(floatFrames * 8).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until floatFrames) {
            val l = if (i == 10) Float.NaN else (sin(2.0 * PI * 440.0 * i / 48000.0) * 0.35).toFloat()
            val r = if (i == 11) Float.POSITIVE_INFINITY else (sin(2.0 * PI * 440.0 * i / 48000.0) * 0.35).toFloat()
            leFloatBytes.putFloat(l)
            leFloatBytes.putFloat(r)
        }
        // Deliberately wrap the LE bytes in a BIG_ENDIAN ByteBuffer to verify order-independence
        val hostileBuf = ByteBuffer.wrap(leFloatBytes.array()).order(ByteOrder.BIG_ENDIAN)
        processor.queueInput(hostileBuf)
        val out = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(floatFrames * 4, out.remaining())
        var sumSq = 0.0
        for (i in 0 until floatFrames) {
            val sL = out.short.toDouble() / 32768.0
            val sR = out.short.toDouble() / 32768.0
            if (i >= floatFrames / 2) {
                sumSq += (sL * sL + sR * sR) * 0.5
            }
        }
        val rms = sqrt(sumSq / (floatFrames / 2))
        assertTrue("Clean sine RMS should be preserved without static or NaN collapse (rms=$rms)", rms in 0.15..0.55)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `processor cleanly downmixes 192kHz 6-channel surround Hi-Res FLAC to stereo`() {
        val processor = SodaMasteringAudioProcessor()
        processor.updateConfig(DspConfig(enabled = true, preset = DspPreset.HIFI_LIVE))
        val outFmt = processor.configure(AudioFormat(192000, 6, C.ENCODING_PCM_24BIT_BIG_ENDIAN))
        assertEquals(2, outFmt.channelCount)
        assertEquals(192000, outFmt.sampleRate)
        assertEquals(C.ENCODING_PCM_16BIT, outFmt.encoding)
        processor.flush()

        val frames = 512
        val input = ByteBuffer.allocate(frames * 6 * 3)
        for (i in 0 until frames) {
            val v = (sin(2.0 * PI * 500.0 * i / 192000.0) * 0.4 * 8388607.0).toInt()
            repeat(6) { putInt24BE(input, v) }
        }
        input.flip()
        processor.queueInput(input)
        val out = processor.output
        assertEquals(frames * 4, out.remaining())
    }

    private fun putInt24LE(buf: ByteBuffer, value: Int) {
        buf.put((value and 0xFF).toByte())
        buf.put(((value ushr 8) and 0xFF).toByte())
        buf.put(((value ushr 16) and 0xFF).toByte())
    }

    private fun putInt24BE(buf: ByteBuffer, value: Int) {
        buf.put(((value ushr 16) and 0xFF).toByte())
        buf.put(((value ushr 8) and 0xFF).toByte())
        buf.put((value and 0xFF).toByte())
    }

    @Test
    fun `lrc parser sorts multi-timestamp lines and resolves active lyric accurately`() {
        val raw = """
            [00:08.50]第二句
            [00:01.20][00:15.00]副歌循环
            [00:04.00]第一句
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(4, lines.size)
        assertEquals("副歌循环", lines[0].text)
        assertEquals(1200L, lines[0].timeMs)
        assertEquals("第一句", lines[1].text)
        assertEquals("第二句", lines[2].text)
        assertEquals("副歌循环", lines[3].text)

        assertEquals(1, LrcParser.activeLineIndex(lines, 4200L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 9000L))
    }
}
