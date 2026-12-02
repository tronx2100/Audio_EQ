package com.audioeq

import com.audioeq.audio.HearingCorrection
import com.audioeq.audio.HearingTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HearingCorrectionTest {

    private val freqs = listOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000)

    // shaped like a real measurement: best at 1 kHz, steep loss from 2-3 kHz (relative values)
    private val measured = HearingTestResult(
        frequenciesHz = freqs,
        leftThresholdsDb = listOf(-55f, -60f, -70f, -55f, -40f, -20f, -30f, -25f),
        rightThresholdsDb = listOf(-50f, -60f, -70f, -50f, -40f, -25f, -15f, -30f),
        leftNotReached = List(8) { false },
        rightNotReached = List(8) { false },
        catchTrials = 5,
        catchFalseYes = 0
    )

    @Test
    fun `off and missing result give no correction`() {
        assertNull(HearingCorrection.toHearingCurve(measured, HearingCorrection.LEVEL_OFF))
        assertNull(HearingCorrection.toHearingCurve(null, HearingCorrection.LEVEL_MEDIUM))
    }

    @Test
    fun `each level stays within its cap and is never negative`() {
        val caps = mapOf(1 to 6f, 2 to 8f, 3 to 10f)
        for ((level, cap) in caps) {
            val c = HearingCorrection.toHearingCurve(measured, level)!!
            (c.leftEarBoostDb + c.rightEarBoostDb).forEach {
                assertTrue("level $level boost $it", it in 0f..cap)
            }
        }
    }

    @Test
    fun `higher level means at least as much boost everywhere`() {
        val g = HearingCorrection.toHearingCurve(measured, 1)!!
        val m = HearingCorrection.toHearingCurve(measured, 2)!!
        val s = HearingCorrection.toHearingCurve(measured, 3)!!
        for (i in freqs.indices) {
            assertTrue(m.leftEarBoostDb[i] >= g.leftEarBoostDb[i] - 0.01f)
            assertTrue(s.leftEarBoostDb[i] >= m.leftEarBoostDb[i] - 0.01f)
        }
    }

    @Test
    fun `best range stays untouched and the high tones are lifted`() {
        val c = HearingCorrection.toHearingCurve(measured, HearingCorrection.LEVEL_MEDIUM)!!
        val i1k = freqs.indexOf(1000)
        val i6k = freqs.indexOf(6000)
        assertTrue("1 kHz ${c.leftEarBoostDb[i1k]}", c.leftEarBoostDb[i1k] < 1.5f)
        assertEquals(8f, c.leftEarBoostDb[i6k], 0.01f)
    }

    @Test
    fun `250 Hz counts only half`() {
        // 15 dB at 250 Hz on the left: medium would be 7.5 dB, halved and smoothed → clearly smaller
        val c = HearingCorrection.toHearingCurve(measured, HearingCorrection.LEVEL_MEDIUM)!!
        assertTrue("250 Hz ${c.leftEarBoostDb[0]}", c.leftEarBoostDb[0] < 4f)
    }

    @Test
    fun `small differences are ignored`() {
        val flat = measured.copy(
            leftThresholdsDb = List(8) { if (it % 2 == 0) -70f else -66f },
            rightThresholdsDb = List(8) { -68f }
        )
        assertNull(HearingCorrection.toHearingCurve(flat, HearingCorrection.LEVEL_STRONG))
    }

    @Test
    fun `phone speaker uses the same average on both sides`() {
        val c = HearingCorrection.toHearingCurve(measured, HearingCorrection.LEVEL_MEDIUM, speakerRoute = true)!!
        assertEquals(c.leftEarBoostDb, c.rightEarBoostDb)
    }

    @Test
    fun `loudness trim is small for a high-tone boost and zero without correction`() {
        val bands = DoubleArray(31) { 20.0 * Math.pow(2.0, it / 3.0) }       // 20 Hz … 20 kHz, 1/3 octave
        val without = DoubleArray(31)
        val highBoost = DoubleArray(31) { if (bands[it] >= 2000.0) 10.0 else 0.0 }
        val trim = HearingCorrection.loudnessTrimDb(highBoost, without, highBoost, without, bands)
        assertTrue("trim $trim should be modest", trim < -0.5 && trim > -3.5)
        assertEquals(0.0, HearingCorrection.loudnessTrimDb(without, without, without, without, bands), 0.001)
        val broadBoost = DoubleArray(31) { 4.0 }
        assertEquals(-4.0, HearingCorrection.loudnessTrimDb(broadBoost, without, broadBoost, without, bands), 0.01)
    }
}
