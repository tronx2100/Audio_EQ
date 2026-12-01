package com.audioeq.audio

/**
 * Loudness leveler: evens out quiet and loud sources (radio stations, apps, tracks).
 *
 * No metering in the app and no RECORD_AUDIO: when enabled, the final DynamicsProcessing limiter
 * stage is re-tuned into a slow, linked broadband compressor with make-up gain. The level detection
 * happens inside the audio effect itself.
 *
 * Static curve above [Settings.thresholdDb]: out = T + (in − T) / R + G, below: out = in + G.
 * The parameters are chosen so that even +12 dBFS internal level (strong EQ boost) stays below
 * full scale, so the stage still protects against clipping like the regular limiter.
 */
object LoudnessLeveler {

    const val STRENGTH_GENTLE = 1
    const val STRENGTH_NORMAL = 2
    const val STRENGTH_STRONG = 3
    const val DEFAULT_STRENGTH = STRENGTH_NORMAL

    data class Settings(
        val attackMs: Float,
        val releaseMs: Float,
        val ratio: Float,
        val thresholdDb: Float,
        val postGainDb: Float
    )

    fun settingsFor(strength: Int): Settings = when (strength.coerceIn(STRENGTH_GENTLE, STRENGTH_STRONG)) {
        STRENGTH_GENTLE -> Settings(attackMs = 10f, releaseMs = 1500f, ratio = 2f, thresholdDb = -22f, postGainDb = 4f)
        STRENGTH_STRONG -> Settings(attackMs = 8f, releaseMs = 2200f, ratio = 4f, thresholdDb = -30f, postGainDb = 13f)
        else -> Settings(attackMs = 10f, releaseMs = 1800f, ratio = 3f, thresholdDb = -26f, postGainDb = 9f)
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
