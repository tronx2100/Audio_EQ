package com.audioeq.ui

import android.content.Context
import android.media.AudioManager
import com.audioeq.audio.AudioEngineController
import com.audioeq.audio.Ear
import com.audioeq.audio.HearingTestEngine
import com.audioeq.audio.HearingTestResult
import com.audioeq.audio.HearingTrial
import com.audioeq.audio.ToneLoopPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the hearing test screen shows. */
data class HearingTestUiState(
    val phase: Phase = Phase.CLOSED,
    val progress: Float = 0f,
    val questionNumber: Int = 0,
    /** media volume the test started with (to detect changes) */
    val startVolume: Int = 0,
    val maxVolume: Int = 15,
    val currentVolume: Int = 0,
    val result: HearingTestResult? = null
) {
    enum class Phase { CLOSED, INTRO, SET_VOLUME, SIDE_CHECK, SIDE_WRONG, TESTING, VOLUME_CHANGED, RESULT }
}

/**
 * Runs one hearing test session: side check, randomized yes/no questions with the looping tone,
 * pause on volume change, and the result. While it runs, all EQ effects are bypassed so they cannot
 * colour the test tones.
 */
class HearingTestController(
    context: Context,
    private val engineController: AudioEngineController,
    private val onFinished: (HearingTestResult) -> Unit
) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val player = ToneLoopPlayer()
    private var engine: HearingTestEngine? = null

    private val _state = MutableStateFlow(HearingTestUiState())
    val state: StateFlow<HearingTestUiState> = _state.asStateFlow()

    private fun volume() = runCatching { audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
    private fun maxVolume() = runCatching { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(15)

    fun open() {
        _state.value = HearingTestUiState(
            phase = HearingTestUiState.Phase.INTRO,
            maxVolume = maxVolume(),
            currentVolume = volume()
        )
    }

    /** Refreshes the volume shown on the intro screen. */
    fun refreshVolume() {
        _state.value = _state.value.copy(currentVolume = volume(), maxVolume = maxVolume())
    }

    /**
     * Step 1: set the volume on the phone or the headset so the reference beep is clear but comfortable.
     * (Works with Bluetooth headsets that have their own volume – no "set it to half" needed.)
     */
    fun startVolumeSetup() {
        engineController.setHearingTestBypass(true)
        _state.value = _state.value.copy(phase = HearingTestUiState.Phase.SET_VOLUME)
        // steady, clearly audible 1 kHz tone (idea: tronx2100) – changes are heard right away
        player.play(HearingTrial(Ear.LEFT, 1000, HearingTestEngine.REFERENCE_DB), bothEars = true, continuous = true)
    }

    /** Step 2: is the headset worn the right way round? Plays the reference beep on the left only. */
    fun startSideCheck() {
        engineController.setHearingTestBypass(true)
        _state.value = _state.value.copy(phase = HearingTestUiState.Phase.SIDE_CHECK)
        player.play(HearingTrial(Ear.LEFT, 1000, HearingTestEngine.REFERENCE_DB))
    }

    fun answerSide(heardOnLeft: Boolean) {
        player.stop()
        if (heardOnLeft) {
            startTest()
        } else {
            _state.value = _state.value.copy(phase = HearingTestUiState.Phase.SIDE_WRONG)
        }
    }

    private fun startTest() {
        val e = HearingTestEngine()
        engine = e
        val v = volume()
        _state.value = _state.value.copy(
            phase = HearingTestUiState.Phase.TESTING,
            startVolume = v,
            currentVolume = v,
            progress = 0f,
            questionNumber = 1
        )
        playCurrent()
    }

    private fun playCurrent() {
        val trial = engine?.currentTrial() ?: return
        player.play(trial)
    }

    fun answer(heard: Boolean) {
        val e = engine ?: return
        if (_state.value.phase != HearingTestUiState.Phase.TESTING) return
        // a changed volume would make the answers incomparable
        val v = volume()
        if (v != _state.value.startVolume) {
            player.stop()
            _state.value = _state.value.copy(phase = HearingTestUiState.Phase.VOLUME_CHANGED, currentVolume = v)
            return
        }
        player.stop()
        e.answer(heard)
        if (e.isFinished) {
            finish(e)
        } else {
            _state.value = _state.value.copy(progress = e.progress, questionNumber = e.answered + 1)
            playCurrent()
        }
    }

    /** Continue after the volume was set back to the starting value. */
    fun resumeAfterVolume(): Boolean {
        val v = volume()
        _state.value = _state.value.copy(currentVolume = v)
        if (v != _state.value.startVolume) return false
        _state.value = _state.value.copy(phase = HearingTestUiState.Phase.TESTING)
        playCurrent()
        return true
    }

    private fun finish(e: HearingTestEngine) {
        engineController.setHearingTestBypass(false)
        val r = e.result() ?: return
        _state.value = _state.value.copy(phase = HearingTestUiState.Phase.RESULT, progress = 1f, result = r)
        onFinished(r)
    }

    /** Show a stored result without testing. */
    fun showResult(result: HearingTestResult) {
        _state.value = HearingTestUiState(phase = HearingTestUiState.Phase.RESULT, result = result, progress = 1f)
    }

    fun close() {
        player.stop()
        engineController.setHearingTestBypass(false)
        engine = null
        _state.value = HearingTestUiState()
    }
}
