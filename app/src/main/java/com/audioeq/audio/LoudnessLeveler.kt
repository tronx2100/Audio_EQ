package com.audioeq.audio

import kotlin.math.roundToInt

/**
 * Loudness leveler: lifts quiet sources (radio stations, apps, tracks) towards the level of loud
 * ones, while loud sources stay as they are ("upward" levelling).
 *
 * No metering in the app and no RECORD_AUDIO: when enabled, the final DynamicsProcessing limiter
 * stage is re-tuned. Its post gain lifts everything by [boostDb]; its threshold is placed so that
 * a full-scale signal (0 dBFS) is pulled back by exactly that amount:
 *
 *   T = −boost · R / (R − 1)   ⇒   out(0 dBFS) = 0 dBFS
 *
 * Below T (quiet sources) the signal is raised by the full boost, above T the gain fades out until
 * it reaches 0 dB at full scale. Loud, already mastered radio therefore keeps its level, quiet
 * stations get louder. Above 0 dBFS the stage is at least as strict as the original 4:1 limiter (ratios 4, 5, 7).
 */
object LoudnessLeveler {

    const val STRENGTH_GENTLE = 1
    const val STRENGTH_NORMAL = 2
    const val STRENGTH_STRONG = 3
    const val DEFAULT_STRENGTH = STRENGTH_NORMAL

    const val MIN_BOOST_DB = 0f
    const val MAX_BOOST_DB = 12f
    const val DEFAULT_BOOST_DB = 6f

    data class Settings(
        val attackMs: Float,
        val releaseMs: Float,
        val ratio: Float,
        val thresholdDb: Float,
        val postGainDb: Float
    )

    private data class Character(val ratio: Float, val releaseMs: Float)

    /** Strength = how sharply the boost fades out towards loud material, plus how calmly it rides. */
    private fun characterFor(strength: Int): Character = when (strength.coerceIn(STRENGTH_GENTLE, STRENGTH_STRONG)) {
        STRENGTH_GENTLE -> Character(ratio = 4f, releaseMs = 2000f)
        STRENGTH_STRONG -> Character(ratio = 7f, releaseMs = 1200f)
        else -> Character(ratio = 5f, releaseMs = 1500f)
    }

    fun clampBoost(boostDb: Float): Float = boostDb.coerceIn(MIN_BOOST_DB, MAX_BOOST_DB)

    /** Upper bound for the volume offset: below that the boost is fully on anyway. */
    const val MAX_VOLUME_OFFSET_DB = 30f

    /**
     * Converts the media volume (dB, ≤ 0) into the leveler offset (≥ 0, 0.5 dB steps). The global
     * mix (Legacy) sees the signal after the volume control, app sessions (Shizuku/Root) before it;
     * with this offset both judge loudness the same way.
     */
    fun volumeOffsetFor(volumeDb: Float): Float {
        if (volumeDb.isNaN()) return 0f
        val att = (-volumeDb).coerceIn(0f, MAX_VOLUME_OFFSET_DB)
        return (att * 2f).roundToInt() / 2f
    }

    /**
     * [volumeOffsetDb]: attenuation the volume control applies AFTER this stage (app sessions);
     * 0 for the global mix, which already sees the attenuated signal.
     */
    fun settingsFor(strength: Int, boostDb: Float = DEFAULT_BOOST_DB, volumeOffsetDb: Float = 0f): Settings {
        val c = characterFor(strength)
        val g = clampBoost(boostDb)
        val threshold = -g * c.ratio / (c.ratio - 1f) + volumeOffsetDb.coerceIn(0f, MAX_VOLUME_OFFSET_DB)
        return Settings(
            // fast attack: no overshoot on transients; long release: calm, no pumping
            attackMs = 2f,
            releaseMs = c.releaseMs,
            ratio = c.ratio,
            thresholdDb = threshold,
            postGainDb = g
        )
    }

    /** Steady-state output level for a given input level (dBFS) – used for tests and reasoning. */
    fun staticOutputDb(inputDb: Float, s: Settings): Float {
        val compressed = if (inputDb > s.thresholdDb) {
            s.thresholdDb + (inputDb - s.thresholdDb) / s.ratio
        } else {
            inputDb
        }
        return compressed + s.postGainDb
    }
}
