package com.audioeq.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Plays the hearing test stimulus in a loop until stopped (idea: tronx2100):
 * "beep-beep-beep" (3 × 220 ms warble tone, pitch wobbling ±5 %), then 0.8–1.3 s silence (random, so no
 * rhythm can be "expected"), soft fades, on one ear only. Pulsed warble tones are what audiologists use
 * with tinnitus: they are much easier to tell apart from a steady ringing than a plain sine tone. A catch trial ([HearingTrial.levelDb] == null) loops silence with the same timing.
 * Float PCM keeps very soft levels clean.
 */
class ToneLoopPlayer(private val random: Random = Random.Default) {

    private val sampleRate = 48_000
    private val pulseFrames = sampleRate * 220 / 1000
    private val gapFrames = sampleRate * 120 / 1000
    private val fadeFrames = sampleRate * 20 / 1000

    private companion object {
        const val PULSES = 3
        const val WARBLE_DEPTH = 0.05
        const val WARBLE_RATE_HZ = 5.0
    }
    @Volatile private var running = false
    private var thread: Thread? = null
    private var track: AudioTrack? = null

    /**
     * [bothEars] + [continuous] = steady reference tone for setting the volume (changes are heard
     * immediately while turning the volume knob).
     */
    fun play(trial: HearingTrial, bothEars: Boolean = false, continuous: Boolean = false) {
        stop()
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(sampleRate / 5 * 2 * 4)
            .build()
        track = t
        OwnAudioSessions.add(t.audioSessionId)
        running = true
        t.play()
        thread = Thread({
            if (continuous) steady(t, trial, bothEars) else loop(t, trial, bothEars)
        }, "hearing-test-tone").apply { start() }
    }

    /** Plain steady sine tone with a soft start, until stopped. */
    private fun steady(t: AudioTrack, trial: HearingTrial, bothEars: Boolean) {
        val amplitude = trial.levelDb?.let { 10.0.pow(it / 20.0).toFloat() } ?: 0f
        val leftGain = if (bothEars || trial.ear == Ear.LEFT) 1f else 0f
        val rightGain = if (bothEars || trial.ear == Ear.RIGHT) 1f else 0f
        val omega = 2.0 * PI * trial.frequencyHz / sampleRate
        val block = sampleRate / 10
        var phase = 0.0
        var written = 0L
        while (running) {
            val buf = FloatArray(block * 2)
            for (n in 0 until block) {
                val env = if (written + n < fadeFrames * 5) (written + n).toDouble() / (fadeFrames * 5) else 1.0
                val s = (sin(phase) * env).toFloat() * amplitude
                phase += omega
                buf[n * 2] = s * leftGain
                buf[n * 2 + 1] = s * rightGain
            }
            written += block
            if (runCatching { t.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1) < 0) return
        }
    }

    private fun loop(t: AudioTrack, trial: HearingTrial, bothEars: Boolean) {
        val amplitude = trial.levelDb?.let { 10.0.pow(it / 20.0).toFloat() } ?: 0f
        val leftGain = if (bothEars || trial.ear == Ear.LEFT) 1f else 0f
        val rightGain = if (bothEars || trial.ear == Ear.RIGHT) 1f else 0f
        var phase = 0.0
        // short random lead-in, then "beep-beep-beep" / silence cycles
        writeSilence(t, (sampleRate * (0.3 + random.nextDouble() * 0.4)).toInt())
        while (running) {
            for (pulse in 0 until PULSES) {
                if (!running) break
                val buf = FloatArray(pulseFrames * 2)
                for (n in 0 until pulseFrames) {
                    val env = when {
                        n < fadeFrames -> 0.5 * (1.0 - cos(PI * n / fadeFrames))
                        n >= pulseFrames - fadeFrames -> 0.5 * (1.0 - cos(PI * (pulseFrames - n) / fadeFrames))
                        else -> 1.0
                    }
                    // warble tone: pitch wobbles ±5 % at 5 Hz – easy to tell apart from a steady tinnitus
                    val time = (pulse * (pulseFrames + gapFrames) + n).toDouble() / sampleRate
                    val freq = trial.frequencyHz * (1.0 + WARBLE_DEPTH * sin(2.0 * PI * WARBLE_RATE_HZ * time))
                    phase += 2.0 * PI * freq / sampleRate
                    val s = (sin(phase) * env).toFloat() * amplitude
                    buf[n * 2] = s * leftGain
                    buf[n * 2 + 1] = s * rightGain
                }
                if (runCatching { t.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1) < 0) return
                if (pulse < PULSES - 1) writeSilence(t, gapFrames)
            }
            writeSilence(t, (sampleRate * (0.8 + random.nextDouble() * 0.5)).toInt())
        }
    }

    private fun writeSilence(t: AudioTrack, frames: Int) {
        val chunk = FloatArray(sampleRate / 10 * 2)
        var left = frames
        while (running && left > 0) {
            val n = minOf(left, chunk.size / 2)
            if (runCatching { t.write(chunk, 0, n * 2, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1) < 0) break
            left -= n
        }
    }

    fun stop() {
        running = false
        val t = track
        // pause first so a blocking write returns, then let the thread end before releasing
        t?.let { runCatching { it.pause(); it.flush() } }
        thread?.let { runCatching { it.join(500) } }
        thread = null
        t?.let {
            OwnAudioSessions.remove(it.audioSessionId)
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        track = null
    }
}
