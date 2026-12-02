package com.audioeq.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.PresetReverb
import java.util.UUID

/**
 * "Room": a subtle small-room reverb, simply on or off (idea: tronx2100).
 *
 * Android's reverbs are *auxiliary* effects by default, which other apps would have to feed themselves.
 * The *insert* implementation of the preset reverb hooks directly into a session like our EQ. Tested
 * on device: the insert *environmental* reverb reports active but renders nothing audible, the insert
 * *preset* reverb works, but on the test device only the small room was audible (medium/large made no
 * difference) – so the control is a plain switch with the small room.
 *
 * Creation: the public [PresetReverb] class directly where Android picks the insert implementation;
 * otherwise the hidden constructor places the insert implementation into the session's chain and the
 * public class attaches to it (higher priority → control), so the official setPreset() works
 * (hidden setParameter() overloads are blocked on newer Android).
 */
object RoomReverb {

    const val OFF = 0
    const val SMALL = 1

    /** AOSP "reverb_pre_ins" (libreverbwrapper). */
    val INSERT_PRESET_REVERB_UUID: UUID = UUID.fromString("172cdf00-a3bc-11df-a72f-0002a5d5c51b")

    private const val TAG = "AudioEqRoom"

    /** Stored amount (0..1, kept as a float for compatibility) → on (small room) or off. */
    fun stepFor(amount: Float): Int = if (amount > 0.01f) SMALL else OFF

    /** Switch state → stored amount. */
    fun amountFor(on: Boolean): Float = if (on) 0.33f else 0f

    fun presetFor(@Suppress("UNUSED_PARAMETER") step: Int): Short = PresetReverb.PRESET_SMALLROOM

    private val ctor by lazy {
        runCatching {
            AudioEffect::class.java.getConstructor(
                UUID::class.java, UUID::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
            ).apply { isAccessible = true }
        }.getOrNull()
    }

    /** Creates the insert preset reverb on [sessionId], or null if the device does not allow it. */
    fun create(sessionId: Int): PresetReverb? {
        fun publicInsert(priority: Int): PresetReverb? {
            val r = runCatching { PresetReverb(priority, sessionId) }.getOrNull() ?: return null
            if (runCatching { r.descriptor.uuid == INSERT_PRESET_REVERB_UUID }.getOrDefault(false)) return r
            runCatching { r.release() }
            return null
        }
        publicInsert(0)?.let { return it }
        val placeholder = runCatching {
            ctor?.newInstance(AudioEffect.EFFECT_TYPE_PRESET_REVERB, INSERT_PRESET_REVERB_UUID, 0, sessionId) as? AudioEffect
        }.getOrNull()
        if (placeholder == null) {
            android.util.Log.i(TAG, "session $sessionId: insert reverb unavailable")
            return null
        }
        val attached = publicInsert(1)
        runCatching { placeholder.release() }
        if (attached == null) android.util.Log.i(TAG, "session $sessionId: could not attach to insert reverb")
        return attached
    }

    fun apply(fx: PresetReverb, step: Int) {
        runCatching { fx.preset = presetFor(step) }
            .onFailure { android.util.Log.w(TAG, "setPreset failed: ${it.message}") }
    }
}
