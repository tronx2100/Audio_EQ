package com.audioeq.audio

import android.media.audiofx.AudioEffect
import android.os.Handler

/**
 * One optional insert effect (3D surround, room …) on one audio session, driven purely by a
 * *desired state*: `null` = off, otherwise a settings key that [applySettings] turns into effect
 * parameters.
 *
 * Why this exists: the Android/NXP effects do not reliably take parameters while they are disabled,
 * and a switched-off effect does not reliably come back. The old engine wrote "strength 0" on switch
 * off, set the new strength while the effect was still off and only then enabled it – the effect
 * reported "enabled" but ran with strength 0 until a slider was moved. Rules here:
 *  - off = the effect is released completely (never a disabled-but-alive instance)
 *  - on = created fresh, ENABLED FIRST, then parameters, then once more after a short settle time
 *  - every reconcile checks the real effect (control + enabled); a lost effect is rebuilt
 *  - [invalidate] (output device changed, session re-attached) rebuilds it from scratch
 * All calls happen on the engine's DSP thread.
 */
internal class FxSlot<T : AudioEffect>(
    private val name: String,
    private val sid: Int,
    private val handler: Handler,
    private val create: (sid: Int) -> T?,
    private val applySettings: (fx: T, key: Int) -> Unit,
    /**
     * Optional: makes the effect really take [key] although it already "has" it. The NXP
     * virtualizer ignores an unchanged strength after it was hooked into the chain – it only
     * became audible once the slider sent a *different* value. The nudge sets a neighbour value;
     * [NUDGE_GAP_MS] later the real settings follow. The gap matters: the effect only looks at its
     * values once per audio block (~43 ms), two quick calls look like "unchanged" to it.
     */
    private val nudge: ((fx: T, key: Int) -> Unit)? = null
) {
    var effect: T? = null
        private set
    var appliedKey: Int? = null
        private set
    private var createFailures = 0
    private var generation = 0
    /** until then the effect is still settling and is not judged by the health check */
    private var settledAt = 0L

    fun reconcile(wantKey: Int?) {
        if (wantKey == null) {
            if (effect != null) release("off")
            createFailures = 0
            return
        }
        effect?.let {
            if (android.os.SystemClock.elapsedRealtime() >= settledAt && !isHealthy(it)) {
                release("lost (control or enabled state)")
            }
        }

        val current = effect
        if (current == null) {
            if (createFailures >= MAX_CREATE_FAILURES) return
            val fresh = runCatching { create(sid) }.getOrNull()
            if (fresh == null) {
                createFailures++
                log("create failed ($createFailures)")
                return
            }
            createFailures = 0
            runCatching { fresh.enabled = true }
            runCatching { applySettings(fresh, wantKey) }
            effect = fresh
            appliedKey = wantKey
            val gen = ++generation
            settledAt = android.os.SystemClock.elapsedRealtime() + SETTLE_DELAY_MS + REARM_GAP_MS + 400L
            // settle: the effect only takes everything for sure once it runs inside the chain, so
            // it is re-armed once. Off and on need a short gap – an immediate off/on leaves it off.
            handler.postDelayed({
                if (generation == gen && effect === fresh) {
                    runCatching { fresh.enabled = false }
                    handler.postDelayed({
                        val key = appliedKey
                        if (generation == gen && effect === fresh && key != null) {
                            runCatching {
                                fresh.enabled = true
                                applySettings(fresh, key)
                            }
                            nudgeThenApply(fresh, gen)
                            log("settled key=$key enabled=${runCatching { fresh.enabled }.getOrNull()}")
                        }
                    }, REARM_GAP_MS)
                }
            }, SETTLE_DELAY_MS)
            // second refresh once playback surely runs through the new chain
            if (nudge != null) {
                handler.postDelayed({
                    val key = appliedKey
                    if (generation == gen && effect === fresh && key != null) {
                        nudgeThenApply(fresh, gen)
                        log("refreshed key=$key")
                    }
                }, LATE_REFRESH_MS)
            }
            log("created key=$wantKey")
            return
        }
        if (appliedKey != wantKey) {
            // only ever set while enabled (see class doc)
            if (!runCatching { current.enabled }.getOrDefault(false)) runCatching { current.enabled = true }
            runCatching { applySettings(current, wantKey) }
            appliedKey = wantKey
        }
    }

    private fun nudgeThenApply(fx: T, gen: Int) {
        val n = nudge ?: return
        val key = appliedKey ?: return
        runCatching { n(fx, key) }
        handler.postDelayed({
            val k = appliedKey
            if (generation == gen && effect === fx && k != null) runCatching { applySettings(fx, k) }
        }, NUDGE_GAP_MS)
    }

    /** Next reconcile rebuilds the effect from scratch (device change, lost session, …). */
    fun invalidate(reason: String) {
        if (effect != null) release(reason)
        createFailures = 0
    }

    fun release(reason: String) {
        generation++
        effect?.let { fx -> runCatching { fx.enabled = false }; runCatching { fx.release() } }
        if (effect != null) log("released: $reason")
        effect = null
        appliedKey = null
    }

    fun describe(): String {
        val fx = effect ?: return "$name=off"
        val en = runCatching { fx.enabled }.getOrNull()
        val ctl = runCatching { fx.hasControl() }.getOrNull()
        return "$name=on(key=$appliedKey en=$en ctl=$ctl)"
    }

    private fun isHealthy(fx: AudioEffect): Boolean =
        runCatching { fx.hasControl() && fx.enabled }.getOrDefault(false)

    private fun log(msg: String) = android.util.Log.i(TAG, "session $sid $name: $msg")

    companion object {
        const val TAG = "AudioEqFx"
        const val SETTLE_DELAY_MS = 600L
        const val REARM_GAP_MS = 150L
        const val LATE_REFRESH_MS = 2000L
        const val NUDGE_GAP_MS = 150L
        const val MAX_CREATE_FAILURES = 3
    }
}

/** Gain planning: keeps boosted bass out of the final limiter (which would duck everything). */
object GainPlan {
    /** highest band counted as bass: 20·2^(10/3) ≈ 200 Hz */
    const val BASS_LAST_BAND = 10

    /** bass boost that may pass untouched (the bass compressor band catches peaks of this size) */
    const val BASS_ALLOWANCE_DB = 4.0

    /** share of the excess taken back – full compensation would make bass boosts pointless */
    const val BASS_TRIM_SHARE = 0.6

    /**
     * How far typical music sits below its main bass (60–100 Hz) in the lowest bands 20/25/31/40/50 Hz:
     * a boost down there raises the real peaks much less than the slider value says.
     */
    private val SUB_BASS_FLOOR_DB = doubleArrayOf(-9.0, -7.0, -4.0, -2.0, -1.0)

    const val MAX_TRIM_DB = 9.0

    /**
     * Negative input gain (dB) so that a big bass boost does not drive the limiter: everything above
     * [BASS_ALLOWANCE_DB] of total bass gain (curve peak + positive input gain) is mostly taken back.
     */
    /**
     * How much louder typical music gets through [target31] plus [inputGainDb] (dB, energy mean).
     * Bass bands count triple: music carries much of its energy there. Used so the loudness
     * leveler judges the source, not our own boost (else boosted bass ducks it on every kick and
     * it creeps back up in every pause).
     */
    fun programGainDb(target31: DoubleArray, inputGainDb: Double): Double {
        var sum = 0.0
        var weight = 0.0
        for (k in target31.indices) {
            val w = if (k <= BASS_LAST_BAND) 3.0 else 1.0
            sum += w * Math.pow(10.0, target31[k] / 10.0)
            weight += w
        }
        if (weight <= 0.0) return inputGainDb
        return 10.0 * kotlin.math.log10(sum / weight) + inputGainDb
    }

    fun bassHeadroomTrimDb(targetL31: DoubleArray, targetR31: DoubleArray, positiveInputGainDb: Double): Double {
        var peak = 0.0
        for (k in 0..BASS_LAST_BAND) {
            val floor = SUB_BASS_FLOOR_DB.getOrElse(k) { 0.0 }
            peak = maxOf(peak, targetL31.getOrElse(k) { 0.0 } + floor, targetR31.getOrElse(k) { 0.0 } + floor)
        }
        val excess = peak + positiveInputGainDb.coerceAtLeast(0.0) - BASS_ALLOWANCE_DB
        if (excess <= 0.0) return 0.0
        return -(excess * BASS_TRIM_SHARE).coerceAtMost(MAX_TRIM_DB)
    }
}
