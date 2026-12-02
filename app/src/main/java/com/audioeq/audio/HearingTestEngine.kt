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
 * Each ear/frequency pair is found by halving the remaining level range on a 5 dB grid: the tone is
 * played in the middle of the range, "heard" means the threshold is at or below it, "not heard" means
 * above. Already measured neighbours (other ear at the same frequency, else neighbouring frequencies)
 * narrow the starting range to ±15 dB; if the answer falls outside, the range widens automatically.
 * Three pairs run at the same time in random order, plus a silent catch trial every 7–12 questions
 * for a reliability score, so the sequence cannot be predicted. About 55 questions for
 * 8 frequencies × 2 ears (half of a classic staircase), no time pressure.
 */
class HearingTestEngine(
    val frequenciesHz: List<Int> = DEFAULT_FREQUENCIES_HZ,
    private val random: Random = Random.Default
) {
    companion object {
        val DEFAULT_FREQUENCIES_HZ = listOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000)
        const val MIN_DB = -100f
        /** Safety cap: never louder than this (≈20 dB above the "clear but comfortable" reference). */
        const val MAX_DB = -10f
        /** Reference tone level used to set the volume before the test. */
        const val REFERENCE_DB = -30f
        /** A point this far away from its neighbours is asked again once (e.g. tinnitus mistaken for a beep). */
        const val OUTLIER_DB = 25f
        const val OUTLIER_EDGE_DB = 30f
        const val STEP_DB = 5f
        /** Range used when nothing is known yet (typical thresholds at half volume). */
        const val DEFAULT_LOW_DB = -85f
        const val DEFAULT_HIGH_DB = -35f
        const val PREDICTION_SPAN_DB = 15f
        const val EXPAND_DB = 20f
        const val ACTIVE_PAIRS = 3
        const val MAX_TRIALS_PER_PAIR = 14
        /** a silent catch trial comes after a random 7–12 questions → always ~5 of them */
        const val CATCH_GAP_MIN = 7
        const val CATCH_GAP_MAX = 12
    }

    private class Pair(val ear: Ear, val freqIndex: Int) {
        var started = false
        var lo = DEFAULT_LOW_DB
        var hi = DEFAULT_HIGH_DB
        /** true once a tone at [hi] was heard */
        var hiHeard = false
        /** true once a tone at lo − 5 dB was not heard (or lo is the floor) */
        var loConfirmed = false
        var softestHeard: Float? = null
        var trials = 0
        /** each further widening doubles the step (20, 40 dB …) so a wrong prediction is left quickly */
        var expansions = 0
        /** asked again once because it did not fit its neighbours; starts without prediction */
        var retested = false
        var thresholdDb: Float? = null
        var notReached = false
        val finished get() = thresholdDb != null
    }

    private val pairs = Ear.entries.flatMap { ear -> frequenciesHz.indices.map { Pair(ear, it) } }
    private val active = ArrayList<Pair>()
    private var current: Pair? = null
    private var currentTrial: HearingTrial? = null
    private var lastPair: Pair? = null
    private var lastWasCatch = false
    private var nextCatchAt = random.nextInt(CATCH_GAP_MIN, CATCH_GAP_MAX + 1)

    var catchTrials = 0
        private set
    var catchFalseYes = 0
        private set
    var answered = 0
        private set

    val isFinished: Boolean get() = pairs.all { it.finished }

    /** 0..1, based on finished ear/frequency pairs. */
    val progress: Float
        get() {
            val partial = pairs.sumOf { p -> if (p.finished) 1.0 else (p.trials / 4.0).coerceAtMost(0.9) }
            return (partial / pairs.size).toFloat()
        }

    private fun grid(db: Float) = (kotlin.math.round(db / STEP_DB) * STEP_DB).coerceIn(MIN_DB, MAX_DB)

    /** Threshold estimate from already finished pairs, or null if nothing useful is known yet. */
    private fun prediction(p: Pair): Float? {
        fun usable(o: Pair) = o.finished && !o.notReached
        pairs.firstOrNull { it !== p && it.freqIndex == p.freqIndex && usable(it) }?.let { return it.thresholdDb }
        val sameEar = pairs.filter { it.ear == p.ear && usable(it) && kotlin.math.abs(it.freqIndex - p.freqIndex) == 1 }
        if (sameEar.isNotEmpty()) return sameEar.mapNotNull { it.thresholdDb }.average().toFloat()
        val anyNeighbour = pairs.filter { usable(it) && kotlin.math.abs(it.freqIndex - p.freqIndex) == 1 }
        if (anyNeighbour.isNotEmpty()) return anyNeighbour.mapNotNull { it.thresholdDb }.average().toFloat()
        return null
    }

    private fun start(p: Pair) {
        p.started = true
        val pred = if (p.retested) null else prediction(p)
        if (pred != null) {
            p.lo = grid(pred - PREDICTION_SPAN_DB)
            p.hi = grid(pred + PREDICTION_SPAN_DB)
        } else {
            p.lo = DEFAULT_LOW_DB
            p.hi = DEFAULT_HIGH_DB
        }
    }

    private fun refillActive() {
        active.removeAll { it.finished }
        val waiting = pairs.filter { !it.started && !it.finished }.shuffled(random).toMutableList()
        while (active.size < ACTIVE_PAIRS && waiting.isNotEmpty()) {
            val p = waiting.removeAt(0)
            start(p)
            active += p
        }
    }

    /** Level to play next for a pair: middle of the remaining range (the upper end while it is unconfirmed). */
    private fun nextLevel(p: Pair): Float {
        if (p.lo >= p.hi) return p.hi
        val steps = ((p.hi - p.lo) / STEP_DB).toInt()
        return grid(p.lo + (steps / 2) * STEP_DB)
    }

    /** The question to ask now (stays the same until [answer] is called). */
    fun currentTrial(): HearingTrial? {
        currentTrial?.let { return it }
        if (isFinished) return null
        refillActive()
        val wantCatch = !lastWasCatch && answered >= nextCatchAt
        val candidates = if (active.size > 1) active.filter { it !== lastPair } else active.toList()
        val pick = candidates[random.nextInt(candidates.size)]
        current = pick
        val trial = HearingTrial(
            ear = pick.ear,
            frequencyHz = frequenciesHz[pick.freqIndex],
            levelDb = if (wantCatch) null else nextLevel(pick)
        )
        currentTrial = trial
        return trial
    }

    fun answer(heard: Boolean) {
        val trial = currentTrial() ?: return
        val p = current ?: return
        answered++
        currentTrial = null
        if (trial.isCatch) {
            nextCatchAt = answered + random.nextInt(CATCH_GAP_MIN, CATCH_GAP_MAX + 1)
            catchTrials++
            if (heard) catchFalseYes++
            lastWasCatch = true
            return
        }
        lastWasCatch = false
        lastPair = p
        p.trials++
        val level = trial.levelDb!!
        if (heard) {
            p.hi = level
            p.hiHeard = true
            p.softestHeard = minOf(p.softestHeard ?: level, level)
            if (level <= MIN_DB) {
                p.lo = MIN_DB
                p.loConfirmed = true
            } else if (level <= p.lo && !p.loConfirmed) {
                // heard even at the bottom of the range: the threshold is lower than expected
                p.lo = grid(level - EXPAND_DB * (1 shl p.expansions))
                p.expansions++
            }
        } else {
            p.lo = level + STEP_DB
            p.loConfirmed = true
            if (level >= MAX_DB) {
                p.thresholdDb = MAX_DB
                p.notReached = true
            } else if (level >= p.hi && !p.hiHeard) {
                // not heard even at the top of the range: the threshold is higher than expected
                p.hi = grid(level + EXPAND_DB * (1 shl p.expansions))
                p.expansions++
            }
        }
        if (!p.finished && p.lo >= p.hi && p.hiHeard && p.loConfirmed) {
            p.thresholdDb = p.hi
        }
        if (!p.finished && p.trials >= MAX_TRIALS_PER_PAIR) {
            p.thresholdDb = p.softestHeard ?: MAX_DB
            p.notReached = p.softestHeard == null
        }
        if (p.finished) {
            if (isFinished) scheduleRetests()
            refillActive()
        }
    }

    /**
     * Single answers can be wrong – with tinnitus a ringing may be taken for a beep. A point that is far
     * better or worse than its neighbours is therefore asked again once, from scratch.
     */
    private fun scheduleRetests() {
        for (ear in Ear.entries) {
            val list = pairs.filter { it.ear == ear }.sortedBy { it.freqIndex }
            val t = list.map { it.thresholdDb ?: return }
            list.forEachIndexed { i, p ->
                if (p.retested) return@forEachIndexed
                val neighbours = listOfNotNull(t.getOrNull(i - 1), t.getOrNull(i + 1))
                val limit = if (neighbours.size == 1) OUTLIER_EDGE_DB else OUTLIER_DB
                val deviation = kotlin.math.abs(t[i] - neighbours.average().toFloat())
                if (deviation > limit) {
                    p.retested = true
                    p.started = false
                    p.thresholdDb = null
                    p.notReached = false
                    p.trials = 0
                    p.expansions = 0
                    p.hiHeard = false
                    p.loConfirmed = false
                    p.softestHeard = null
                }
            }
        }
    }

    fun result(): HearingTestResult? {
        if (!isFinished) return null
        fun list(ear: Ear) = pairs.filter { it.ear == ear }.sortedBy { it.freqIndex }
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
