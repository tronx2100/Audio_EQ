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
 * ~1 s tone, then 0.8–1.3 s silence (random, so no rhythm can be "expected"), with soft 25 ms fades,
 * on one ear only. A catch trial ([HearingTrial.levelDb] == null) loops silence with the same timing.
 * Float PCM keeps very soft levels clean.
 */
class ToneLoopPlayer(private val random: Random = Random.Default) {

    private val sampleRate = 48_000
    @Volatile private var running = false
    private var thread: Thread? = null
    private var track: AudioTrack? = null

    fun play(trial: HearingTrial) {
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
        running = true
        t.play()
        thread = Thread({ loop(t, trial) }, "hearing-test-tone").apply { start() }
    }

    private fun loop(t: AudioTrack, trial: HearingTrial) {
        val amplitude = trial.levelDb?.let { 10.0.pow(it / 20.0).toFloat() } ?: 0f
        val leftGain = if (trial.ear == Ear.LEFT) 1f else 0f
        val rightGain = 1f - leftGain
        val fade = sampleRate * 25 / 1000
        val omega = 2.0 * PI * trial.frequencyHz / sampleRate
        var phase = 0.0
        // short random lead-in, then tone / silence cycles
        writeSilence(t, (sampleRate * (0.3 + random.nextDouble() * 0.4)).toInt())
        while (running) {
            val toneFrames = sampleRate // 1 s
            val buf = FloatArray(toneFrames * 2)
            for (n in 0 until toneFrames) {
                val env = when {
                    n < fade -> 0.5 * (1.0 - cos(PI * n / fade))
                    n >= toneFrames - fade -> 0.5 * (1.0 - cos(PI * (toneFrames - n) / fade))
                    else -> 1.0
                }
                val s = (sin(phase) * env).toFloat() * amplitude
                phase += omega
                buf[n * 2] = s * leftGain
                buf[n * 2 + 1] = s * rightGain
            }
            if (!running) break
            if (runCatching { t.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING) }.getOrDefault(-1) < 0) break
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
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        track = null
    }
}
