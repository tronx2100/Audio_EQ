package com.audioeq.audio

import kotlin.random.Random

/** Which ear a tone is played to. */
enum class Ear { LEFT, RIGHT }

/** One question of the test: a tone at [levelDb] (dBFS) to [ear], or silence for a catch trial. */
data class HearingTrial(
    val ear: Ear,
    val frequencyHz: Int,
    /** null = catch trial: nothing is played, an honest answer is "no". */
    val levelDb: Float?
) {
    val isCatch: Boolean get() = levelDb == null
}

/** Result of a finished test. Thresholds are dBFS (relative: the headset is not calibrated). */
data class HearingTestResult(
    val frequenciesHz: List<Int>,
    val leftThresholdsDb: List<Float>,
    val rightThresholdsDb: List<Float>,
    /** true where the tone was not heard even at the loudest allowed level. */
    val leftNotReached: List<Boolean>,
    val rightNotReached: List<Boolean>,
    val catchTrials: Int,
    val catchFalseYes: Int,
    val measuredAtMs: Long = System.currentTimeMillis()
) {
    fun thresholds(ear: Ear) = if (ear == Ear.LEFT) leftThresholdsDb else rightThresholdsDb

    /** Best (lowest) threshold over both ears – the reference for "how much less do I hear". */
    val bestThresholdDb: Float get() = (leftThresholdsDb + rightThresholdsDb).minOrNull() ?: 0f

    /** dB worse than the best value, per frequency (0 = best hearing). */
    fun relativeLossDb(ear: Ear): List<Float> = thresholds(ear).map { it - bestThresholdDb }

    enum class Reliability { HIGH, OK, LOW }

    val reliability: Reliability
        get() {
            if (catchTrials == 0) return Reliability.OK
            val rate = catchFalseYes.toFloat() / catchTrials
            return when {
                catchFalseYes == 0 -> Reliability.HIGH
                rate <= 0.2f -> Reliability.OK
                else -> Reliability.LOW
            }
        }
}

/**
 * Yes/no hearing test with random order (idea: tronx2100).
 *
 * Instead of the full frequency × level matrix (≈224 questions) each ear/frequency pair runs its own
 * adaptive staircase (Hughson-Westlake style, 5 dB grid): heard → 10 dB softer, not heard → 5 dB louder.
 * After the first hit on the way up, one check 5 dB softer follows: not heard → threshold bracketed
 * (5 dB accuracy) – this saves about two questions per pair compared to waiting for a second ascending
 * hit, which is still accepted as well. All staircases are interleaved
 * at random and silent catch trials are mixed in, so the order cannot be predicted and guessing shows up
 * in the reliability score. No timing: the person can take as long as they like for every answer.
 */
class HearingTestEngine(
    val frequenciesHz: List<Int> = DEFAULT_FREQUENCIES_HZ,
    private val random: Random = Random.Default,
    private val catchProbability: Float = 0.12f
) {
    companion object {
        val DEFAULT_FREQUENCIES_HZ = listOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000)
        const val START_DB = -40f
        const val MIN_DB = -100f
        /** Safety cap: never louder than this. */
        const val MAX_DB = -15f
        const val STEP_DOWN_DB = 10f
        const val STEP_UP_DB = 5f
        const val MAX_TRIALS_PER_STAIRCASE = 16
    }

    private class Staircase(val ear: Ear, val freqIndex: Int) {
        var level = START_DB
        var lastAnswerHeard: Boolean? = null
        val ascendingHits = HashMap<Float, Int>()
        val heardLevels = ArrayList<Float>()
        var notHeardAtMax = 0
        var heardAtMin = 0
        var trials = 0
        /** level of the first ascending hit, waiting for the "5 dB softer" check */
        var confirmLevel: Float? = null
        var thresholdDb: Float? = null
        var notReached = false
        val finished get() = thresholdDb != null
    }

    private val staircases = Ear.entries.flatMap { ear ->
        frequenciesHz.indices.map { Staircase(ear, it) }
    }
    private var current: Staircase? = null
    private var currentTrial: HearingTrial? = null
    private var lastKey: Staircase? = null
    private var lastWasCatch = false

    var catchTrials = 0
        private set
    var catchFalseYes = 0
        private set
    var answered = 0
        private set

    val isFinished: Boolean get() = staircases.all { it.finished }

    /** 0..1, based on finished ear/frequency pairs. */
    val progress: Float
        get() {
            val partial = staircases.sumOf { s ->
                if (s.finished) 1.0 else (s.trials.toDouble() / 7.0).coerceAtMost(0.9)
            }
            return (partial / staircases.size).toFloat()
        }

    /** The question to ask now (stays the same until [answer] is called). */
    fun currentTrial(): HearingTrial? {
        currentTrial?.let { return it }
        if (isFinished) return null
        val wantCatch = !lastWasCatch && answered > 0 && random.nextFloat() < catchProbability
        val open = staircases.filter { !it.finished }
        val candidates = if (open.size > 1) open.filter { it !== lastKey } else open
        val pick = candidates[random.nextInt(candidates.size)]
        current = pick
        val trial = HearingTrial(
            ear = pick.ear,
            frequencyHz = frequenciesHz[pick.freqIndex],
            levelDb = if (wantCatch) null else pick.level
        )
        currentTrial = trial
        return trial
    }


    fun answer(heard: Boolean) {
        val trial = currentTrial() ?: return
        val s = current ?: return
        answered++
        currentTrial = null
        if (trial.isCatch) {
            catchTrials++
            if (heard) catchFalseYes++
            lastWasCatch = true
            return
        }
        lastWasCatch = false
        lastKey = s
        s.trials++
        val ascending = s.lastAnswerHeard == false
        val pendingConfirm = s.confirmLevel
        if (pendingConfirm != null) {
            s.confirmLevel = null
            s.lastAnswerHeard = heard
            if (!heard) {
                s.thresholdDb = pendingConfirm
                return
            }
            // heard even 5 dB softer: keep descending from here
            s.heardLevels += s.level
            s.level = (s.level - STEP_DOWN_DB).coerceAtLeast(MIN_DB)
            return
        }
        if (heard) {
            s.heardLevels += s.level
            if (ascending) {
                val hits = (s.ascendingHits[s.level] ?: 0) + 1
                s.ascendingHits[s.level] = hits
                if (hits >= 2) {
                    s.thresholdDb = s.level
                } else if (s.level - STEP_UP_DB >= MIN_DB) {
                    s.confirmLevel = s.level
                    s.lastAnswerHeard = true
                    s.level -= STEP_UP_DB
                    return
                }
            }
            if (s.level <= MIN_DB) {
                s.heardAtMin++
                if (s.heardAtMin >= 2) s.thresholdDb = MIN_DB
            }
            s.level = (s.level - STEP_DOWN_DB).coerceAtLeast(MIN_DB)
        } else {
            if (s.level >= MAX_DB) {
                s.notHeardAtMax++
                if (s.notHeardAtMax >= 2) {
                    s.thresholdDb = MAX_DB
                    s.notReached = true
                }
            }
            s.level = (s.level + STEP_UP_DB).coerceAtMost(MAX_DB)
        }
        s.lastAnswerHeard = heard
        if (!s.finished && s.trials >= MAX_TRIALS_PER_STAIRCASE) {
            // fallback: softest level that was heard at all, otherwise "not reached"
            val softest = s.heardLevels.minOrNull()
            s.thresholdDb = softest ?: MAX_DB
            s.notReached = softest == null
        }
    }

    fun result(): HearingTestResult? {
        if (!isFinished) return null
        fun list(ear: Ear) = staircases.filter { it.ear == ear }.sortedBy { it.freqIndex }
        return HearingTestResult(
            frequenciesHz = frequenciesHz,
            leftThresholdsDb = list(Ear.LEFT).map { it.thresholdDb!! },
            rightThresholdsDb = list(Ear.RIGHT).map { it.thresholdDb!! },
            leftNotReached = list(Ear.LEFT).map { it.notReached },
            rightNotReached = list(Ear.RIGHT).map { it.notReached },
            catchTrials = catchTrials,
            catchFalseYes = catchFalseYes
        )
    }
}
