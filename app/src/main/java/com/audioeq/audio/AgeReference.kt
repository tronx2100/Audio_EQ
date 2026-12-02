package com.audioeq.audio

/**
 * Typical hearing shape by age for the grey reference curve in the hearing chart (idea: tronx2100).
 *
 * Approximate age-related threshold shift after ISO 7029 (median, men and women averaged, rounded),
 * expressed relative to the best band like our own (uncalibrated) results. A guide value, not a norm
 * comparison.
 */
object AgeReference {
    val AGES = listOf(20, 30, 40, 50, 60, 70)
    const val DEFAULT_AGE = 40

    private val FREQS = listOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000)
    private val TABLE: Map<Int, List<Float>> = mapOf(
        20 to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        30 to listOf(0f, 0f, 0f, 1f, 1f, 2f, 2f, 3f),
        40 to listOf(0f, 0f, 1f, 2f, 4f, 5f, 7f, 8f),
        50 to listOf(0f, 0f, 1f, 3f, 6f, 9f, 12f, 15f),
        60 to listOf(0f, 0f, 1f, 5f, 10f, 15f, 20f, 25f),
        70 to listOf(0f, 0f, 2f, 9f, 17f, 24f, 31f, 39f)
    )

    /** Nearest supported age group. */
    fun normalize(age: Int): Int = AGES.minByOrNull { kotlin.math.abs(it - age) } ?: DEFAULT_AGE

    /** Typical "dB less than the best band" at [frequencyHz] for [age]. */
    fun relativeLossDb(age: Int, frequencyHz: Int): Float {
        val row = TABLE[normalize(age)] ?: return 0f
        val i = FREQS.indexOf(frequencyHz)
        return if (i >= 0) row[i] else 0f
    }
}
