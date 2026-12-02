package com.audioeq

import com.audioeq.audio.Ear
import com.audioeq.audio.HearingTestEngine
import com.audioeq.audio.HearingTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class HearingTestEngineTest {

    /** A simulated listener: hears a tone if its level is at or above the true threshold. */
    private fun runListener(
        seed: Int,
        trueLeft: List<Float>,
        trueRight: List<Float>,
        alwaysYes: Boolean = false
    ): Pair<HearingTestResult, Int> {
        val engine = HearingTestEngine(random = Random(seed))
        var questions = 0
        while (!engine.isFinished && questions < 1000) {
            val t = engine.currentTrial()!!
            val heard = when {
                alwaysYes -> true
                t.isCatch -> false
                else -> {
                    val idx = engine.frequenciesHz.indexOf(t.frequencyHz)
                    val truth = if (t.ear == Ear.LEFT) trueLeft[idx] else trueRight[idx]
                    t.levelDb!! >= truth
                }
            }
            engine.answer(heard)
            questions++
        }
        return engine.result()!! to questions
    }

    // typical: good mids, a dip at 6-8 kHz on the left ear
    private val left = listOf(-62f, -68f, -72f, -70f, -66f, -63f, -50f, -47f)
    private val right = listOf(-63f, -69f, -71f, -71f, -68f, -65f, -61f, -58f)

    @Test
    fun `finds thresholds within one 5 dB step`() {
        for (seed in 1..20) {
            val (r, _) = runListener(seed, left, right)
            for (i in left.indices) {
                assertTrue("seed $seed L$i ${r.leftThresholdsDb[i]} vs ${left[i]}", abs(r.leftThresholdsDb[i] - left[i]) <= 5f)
                assertTrue("seed $seed R$i ${r.rightThresholdsDb[i]} vs ${right[i]}", abs(r.rightThresholdsDb[i] - right[i]) <= 5f)
            }
        }
    }

    @Test
    fun `needs about half the questions of a classic staircase`() {
        val counts = (1..50).map { seed -> runListener(seed, left, right).second }
        assertTrue("average ${counts.average()}", counts.average() <= 58.0)
        assertTrue("max ${counts.maxOrNull()}", counts.maxOrNull()!! <= 70)
    }

    @Test
    fun `finds thresholds also far away from the typical range`() {
        // very good and very poor hearing must widen the range automatically
        val good = List(8) { -95f }
        val poor = List(8) { -20f }
        val (r, _) = runListener(4, good, poor)
        r.leftThresholdsDb.forEach { assertTrue("good $it", abs(it - -95f) <= 5f) }
        r.rightThresholdsDb.forEach { assertTrue("poor $it", abs(it - -20f) <= 5f) }
    }

    @Test
    fun `a phantom yes caused by tinnitus is caught by the re-check`() {
        // right ear cannot hear 6 or 8 kHz, but the ringing makes the listener say "yes" the first
        // two times at 8 kHz – the point looks far better than 6 kHz and is asked again
        val trueRight = listOf(-63f, -69f, -71f, -71f, -60f, -40f, -12f, -12f)
        val engine = HearingTestEngine(random = Random(21))
        var phantom = 2
        var n = 0
        while (!engine.isFinished && n < 1000) {
            val t = engine.currentTrial()!!
            val idx = engine.frequenciesHz.indexOf(t.frequencyHz)
            val heard = when {
                t.isCatch -> false
                t.ear == Ear.RIGHT && t.frequencyHz == 8000 && phantom > 0 -> { phantom--; true }
                t.ear == Ear.LEFT -> t.levelDb!! >= left[idx]
                else -> t.levelDb!! >= trueRight[idx]
            }
            engine.answer(heard)
            n++
        }
        val r = engine.result()!!
        assertTrue("8 kHz right ${r.rightThresholdsDb.last()}", abs(r.rightThresholdsDb.last() - -12f) <= 5f)
    }

    @Test
    fun `honest listener is rated reliable and catch trials are mixed in`() {
        val (r, _) = runListener(7, left, right)
        assertTrue("some catch trials expected", r.catchTrials >= 4)
        assertEquals(0, r.catchFalseYes)
        assertEquals(HearingTestResult.Reliability.HIGH, r.reliability)
    }

    @Test
    fun `always saying yes is detected`() {
        val (r, _) = runListener(3, left, right, alwaysYes = true)
        assertEquals(HearingTestResult.Reliability.LOW, r.reliability)
    }

    @Test
    fun `relative loss shows the weak left high frequencies`() {
        val (r, _) = runListener(11, left, right)
        val lossLeft8k = r.relativeLossDb(Ear.LEFT).last()
        val lossRight8k = r.relativeLossDb(Ear.RIGHT).last()
        assertTrue("left 8 kHz loss $lossLeft8k", lossLeft8k >= 20f)
        assertTrue(lossLeft8k > lossRight8k + 5f)
    }

    @Test
    fun `never plays louder than the safety cap and never repeats a pair twice in a row`() {
        val engine = HearingTestEngine(random = Random(5))
        var prev: Pair<Ear, Int>? = null
        var n = 0
        while (!engine.isFinished && n < 1000) {
            val t = engine.currentTrial()!!
            t.levelDb?.let { assertTrue(it <= HearingTestEngine.MAX_DB) }
            val key = t.ear to t.frequencyHz
            // the same pair may only repeat when it is the last one left
            if (!t.isCatch && prev == key) {
                assertTrue(engine.progress > 0.9f)
            }
            engine.answer(false) // nothing heard at all: deaf listener
            if (!t.isCatch) prev = key
            n++
        }
        val r = engine.result()!!
        assertTrue(r.leftNotReached.all { it } && r.rightNotReached.all { it })
    }
}
