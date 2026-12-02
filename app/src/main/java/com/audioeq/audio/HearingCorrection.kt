package com.audioeq.audio

import com.audioeq.model.PersonalHearingCurve

/**
 * Adaptive mode: turns a hearing test result into a gentle per-ear EQ layer that sits *under* the
 * user's own sound profile. It deliberately does not invert the measured loss (that would be shrill,
 * eat all headroom and can stress a tinnitus ear) but compensates only part of it, like hearing aids:
 *
 * - reference = the best measured value over both ears (only "hearing less" is compensated)
 * - differences below 5 dB are measurement noise → no change
 * - level Gentle 33 % (max +6 dB), Medium 50 % (max +8 dB), Strong 66 % (max +10 dB)
 * - 250 Hz counts half (room noise during the test, not the ear)
 * - very large losses are tapered instead of boosted further
 * - never negative; the engine interpolates the points smoothly onto its 31 bands
 * - on the phone speaker both ears hear both channels → average of both ears
 */
object HearingCorrection {

    const val LEVEL_OFF = 0
    const val LEVEL_GENTLE = 1
    const val LEVEL_MEDIUM = 2
    const val LEVEL_STRONG = 3

    private const val DEADBAND_DB = 5f
    private const val LOW_FREQ_HZ = 250
    private const val LOW_FREQ_WEIGHT = 0.5f
    private const val TAPER_FROM_DB = 60f
    private const val TAPER_RANGE_DB = 40f

    data class Level(val fraction: Float, val maxBoostDb: Float)

    fun levelSpec(level: Int): Level? = when (level) {
        LEVEL_GENTLE -> Level(0.33f, 6f)
        LEVEL_MEDIUM -> Level(0.50f, 8f)
        LEVEL_STRONG -> Level(0.66f, 10f)
        else -> null
    }

    /** Boost per measured frequency for one ear (dB, ≥ 0). */
    private fun earBoosts(result: HearingTestResult, ear: Ear, spec: Level): List<Float> {
        val loss = result.relativeLossDb(ear)
        val raw = loss.mapIndexed { i, l ->
            if (l < DEADBAND_DB) return@mapIndexed 0f
            var g = l * spec.fraction
            if (result.frequenciesHz[i] <= LOW_FREQ_HZ) g *= LOW_FREQ_WEIGHT
            if (l > TAPER_FROM_DB) {
                // a very large loss is hardly helped by more gain: fade the cap down to half
                val t = ((l - TAPER_FROM_DB) / TAPER_RANGE_DB).coerceIn(0f, 1f)
                g = minOf(g, spec.maxBoostDb * (1f - 0.5f * t))
            }
            g
        }
        // no extra neighbour smoothing: it would spill boost into the best range; the engine already
        // interpolates the 8 points smoothly (log frequency) onto its 31 bands
        return raw.map { it.coerceIn(0f, spec.maxBoostDb) }
    }

    /** Share of the extra peak boost that is given back as headroom (the rest is caught by the limiter). */
    const val HEADROOM_SHARE = 0.8
    const val MAX_HEADROOM_TRIM_DB = 9.0

    /**
     * Input gain reduction (≤ 0 dB) that makes room for the hearing correction: the boosts are added on
     * top of the user's own curve, so without it loud music clips and sounds distorted. Uses the largest
     * extra boost the correction adds over all bands and both channels; the same trim is used on both
     * channels to keep the balance.
     */
    fun headroomTrimDb(
        withL: DoubleArray, withoutL: DoubleArray,
        withR: DoubleArray, withoutR: DoubleArray
    ): Double {
        var extra = 0.0
        for (k in withL.indices) extra = maxOf(extra, withL[k] - withoutL[k])
        for (k in withR.indices) extra = maxOf(extra, withR[k] - withoutR[k])
        return -(extra * HEADROOM_SHARE).coerceIn(0.0, MAX_HEADROOM_TRIM_DB)
    }

    /**
     * Correction as a per-ear hearing curve for the engine, or null when off / no result.
     * [speakerRoute] = both ears hear both channels → average of the ears on both sides.
     */
    fun toHearingCurve(result: HearingTestResult?, level: Int, speakerRoute: Boolean = false): PersonalHearingCurve? {
        result ?: return null
        val spec = levelSpec(level) ?: return null
        var left = earBoosts(result, Ear.LEFT, spec)
        var right = earBoosts(result, Ear.RIGHT, spec)
        if (speakerRoute) {
            val avg = left.indices.map { (left[it] + right[it]) / 2f }
            left = avg
            right = avg
        }
        if ((left + right).all { it < 0.05f }) return null
        return PersonalHearingCurve(
            enabled = true,
            frequenciesHz = result.frequenciesHz,
            leftEarBoostDb = left,
            rightEarBoostDb = right
        )
    }
}
