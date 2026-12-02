package com.audioeq.audio

import kotlin.math.exp
import kotlin.math.ln

/**
 * Sound targets ("Klangziel"): ears do not like a perfectly flat response. These gentle, headphone-
 * agnostic curves are added on top of the hearing correction (and under the user's own preset):
 *
 * - NEUTRAL  flat, for purists (no change)
 * - NATURAL  inspired by listener-preference research (Harman target): bass shelf below ~100 Hz,
 *            gently falling top end – what most people like best
 * - WARM     more bass up to ~150 Hz and a softer top end – relaxed, also nice with tinnitus
 * - CLEAR    a presence lift at 2–4 kHz for voices and detail
 *
 * Shapes are smooth shelves/bells on a log-frequency axis, kept mild because the headphone's own
 * response is unknown.
 */
object TargetCurves {

    const val NEUTRAL = 0
    const val NATURAL = 1
    const val WARM = 2
    const val CLEAR = 3

    private fun lowShelf(f: Double, fc: Double, gainDb: Double, width: Double = 0.55) =
        gainDb / (1.0 + exp((ln(f) - ln(fc)) / width))

    private fun highShelf(f: Double, fc: Double, gainDb: Double, width: Double = 0.55) =
        gainDb / (1.0 + exp(-(ln(f) - ln(fc)) / width))

    private fun peak(f: Double, fc: Double, gainDb: Double, octaves: Double): Double {
        val x = (ln(f) - ln(fc)) / (ln(2.0) * octaves / 2.0)
        return gainDb * exp(-x * x)
    }

    /** Gain in dB at frequency [f] for the given target. */
    fun gainDb(target: Int, f: Double): Double = when (target) {
        NATURAL -> lowShelf(f, 105.0, 4.0) + highShelf(f, 8000.0, -2.0)
        WARM -> lowShelf(f, 150.0, 5.0) + highShelf(f, 4000.0, -3.0)
        CLEAR -> peak(f, 2800.0, 3.0, 1.6)
        else -> 0.0
    }

    /** The target sampled on the engine's 31 bands, or null for NEUTRAL. */
    fun curve31(target: Int, bandHz: DoubleArray): DoubleArray? {
        if (target == NEUTRAL || target !in NATURAL..CLEAR) return null
        return DoubleArray(bandHz.size) { gainDb(target, bandHz[it]) }
    }
}
