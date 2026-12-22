package com.example

import com.example.core.dsp.DspConfig
import com.example.core.dsp.DspPreset
import com.example.core.dsp.OutputDeviceProfile
import com.example.core.dsp.StereoBiquadFilter
import com.example.data.local.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DspEngineUnitTest {

    @Test
    fun `biquad filters remain numerically finite and stable across full sweep`() {
        val filter = StereoBiquadFilter()
        filter.configureLowShelf(44100, 68.0, 5.2, 0.72)
        for (i in 0 until 2048) {
            val sample = sin(2.0 * PI * 60.0 * i / 44100.0) * 0.5
            val outL = filter.processLeft(sample)
            val outR = filter.processRight(sample)
            assertTrue("Left output must stay finite", outL.isFinite())
            assertTrue("Right output must stay finite", outR.isFinite())
            assertTrue("Output should stay bounded", abs(outL) < 4.0)
        }

        filter.configureHighPass(44100, 22.0, 0.707)
        filter.reset()
        var dcTail = 0.0
        for (i in 0 until 8192) {
            dcTail = filter.processLeft(1.0)
        }
        assertTrue("22Hz high-pass must attenuate DC offset", abs(dcTail) < 0.05)
    }

    @Test
    fun `dsp config bypass and transducer profiles compute valid response curves`() {
        val master = DspConfig().withPreset(DspPreset.SODA_MASTER)
        assertTrue(master.isEffectivelyActive)
        val masterCurve = master.computeCurvePoints(64)
        assertEquals(64, masterCurve.size)
        assertTrue("Master preset should boost sub-bass", masterCurve.first() > 1.0f)

        val bypass = master.copy(temporaryBypass = true)
        assertFalse(bypass.isEffectivelyActive)
        assertTrue("Temporary bypass must flatten EQ curve to 0 dB", bypass.computeCurvePoints(32).all { it == 0f })

        val speaker = master.copy(outputDevice = OutputDeviceProfile.SPEAKER)
        assertTrue(
            "Speaker profile should apply stronger harmonic sub-bass compensation than over-ear",
            speaker.harmonicBassDrive > master.copy(outputDevice = OutputDeviceProfile.OVER_EAR).harmonicBassDrive
        )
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
