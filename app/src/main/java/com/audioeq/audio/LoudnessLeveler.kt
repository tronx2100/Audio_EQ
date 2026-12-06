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
 * stations get louder. Ratio 3:1 (was 5:1, which pumped with bass).
 *
 * Earlier versions offered three strengths (ratio 4/5/7); they differed by less than 0.5 dB and
 * were removed. The stored `levelerStrength` value is kept for compatibility but ignored.
 */
object LoudnessLeveler {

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

    // calm leveling: 3:1 with a lower threshold rides the level more gently than 5:1 (which ducked
    // the whole mix on every bass hit) and still shrinks an 8 dB station gap to ~2.7 dB;
    // 1 s release recovers without a long "swelling" in pauses
    private const val RATIO = 3f
    private const val RELEASE_MS = 1000f
    private const val ATTACK_MS = 5f

    fun clampBoost(boostDb: Float): Float = boostDb.coerceIn(MIN_BOOST_DB, MAX_BOOST_DB)

    /** Upper bound for the volume offset: below that the boost is fully on anyway. */
    const val MAX_VOLUME_OFFSET_DB = 30f

    /**
     * Converts the media volume (dB, ≤ 0) into its attenuation (≥ 0, 0.5 dB steps). The global mix
     * (Legacy) sees the signal after the volume control, app sessions (Shizuku/Root) before it.
     */
    fun volumeOffsetFor(volumeDb: Float): Float {
        if (volumeDb.isNaN()) return 0f
        val att = (-volumeDb).coerceIn(0f, MAX_VOLUME_OFFSET_DB)
        return (att * 2f).roundToInt() / 2f
    }

    /**
     * [volumeOffsetDb]: shift of the threshold. 0 for app sessions (they see the source level);
     * minus the volume attenuation for the global mix, which sees the already attenuated signal.
     * Both then judge the source level the same way.
     */
    fun settingsFor(boostDb: Float = DEFAULT_BOOST_DB, volumeOffsetDb: Float = 0f): Settings {
        val g = clampBoost(boostDb)
        val threshold = -g * RATIO / (RATIO - 1f) + volumeOffsetDb.coerceIn(-MAX_VOLUME_OFFSET_DB, MAX_VOLUME_OFFSET_DB)
        return Settings(
            // short attack: no overshoot past full scale (there is no stage after this one)
            attackMs = ATTACK_MS,
            releaseMs = RELEASE_MS,
            ratio = RATIO,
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
