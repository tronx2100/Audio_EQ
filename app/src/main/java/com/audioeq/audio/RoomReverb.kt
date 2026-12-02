package com.audioeq.audio

import android.media.audiofx.AudioEffect
import android.media.audiofx.EnvironmentalReverb
import java.util.UUID

/**
 * "Room": a single subtle reverb control (idea: tronx2100). Even 100 % only sounds like a small warm
 * room, never like a hall.
 *
 * Android's standard reverb is an *auxiliary* effect by default, which other apps would have to feed
 * themselves. The *insert* implementation of the same library hooks directly into a session like our
 * EQ; it is created with its explicit implementation UUID through the (hidden) AudioEffect constructor
 * the engine already uses for the hardware DSP.
 */
object RoomReverb {

    /** AOSP "reverb_env_ins" (libreverbwrapper). */
    val INSERT_ENV_REVERB_UUID: UUID = UUID.fromString("c7a511a0-a3bb-11df-860e-0002a5d5c51b")

    data class Params(
        val roomLevelMb: Short,
        val roomHfLevelMb: Short,
        val decayTimeMs: Int,
        val decayHfRatioPermille: Short,
        val reflectionsLevelMb: Short,
        val reflectionsDelayMs: Int,
        val reverbLevelMb: Short,
        val reverbDelayMs: Int,
        val diffusionPermille: Short,
        val densityPermille: Short
    )

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** Parameters for an amount 0..1 (0 = off; caller disables the effect). */
    fun paramsFor(amount: Float): Params {
        val t = amount.coerceIn(0f, 1f)
        return Params(
            roomLevelMb = lerp(-4200f, -1500f, t).toInt().toShort(),
            roomHfLevelMb = -1500,                     // damped highs = warm, no hiss
            decayTimeMs = lerp(400f, 1100f, t).toInt(),
            decayHfRatioPermille = 500,
            reflectionsLevelMb = lerp(-3000f, -1600f, t).toInt().toShort(),
            reflectionsDelayMs = 10,
            reverbLevelMb = lerp(-3000f, -1500f, t).toInt().toShort(),
            reverbDelayMs = 20,
            diffusionPermille = 1000,
            densityPermille = 1000
        )
    }

    private val ctor by lazy {
        runCatching {
            AudioEffect::class.java.getConstructor(
                UUID::class.java, UUID::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
            ).apply { isAccessible = true }
        }.getOrNull()
    }
    private val setShort by lazy {
        runCatching {
            AudioEffect::class.java.getMethod("setParameter", Int::class.javaPrimitiveType, Short::class.javaPrimitiveType)
                .apply { isAccessible = true }
        }.getOrNull()
    }
    private val setInt by lazy {
        runCatching {
            AudioEffect::class.java.getMethod("setParameter", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
        }.getOrNull()
    }

    /** Creates the insert reverb on [sessionId], or null if the device/framework does not allow it. */
    fun create(sessionId: Int): AudioEffect? = runCatching {
        ctor?.newInstance(AudioEffect.EFFECT_TYPE_ENV_REVERB, INSERT_ENV_REVERB_UUID, 0, sessionId) as? AudioEffect
    }.getOrNull()

    fun apply(fx: AudioEffect, p: Params) {
        fun s(param: Int, v: Short) = runCatching { setShort?.invoke(fx, param, v) }
        fun i(param: Int, v: Int) = runCatching { setInt?.invoke(fx, param, v) }
        s(EnvironmentalReverb.PARAM_ROOM_LEVEL, p.roomLevelMb)
        s(EnvironmentalReverb.PARAM_ROOM_HF_LEVEL, p.roomHfLevelMb)
        i(EnvironmentalReverb.PARAM_DECAY_TIME, p.decayTimeMs)
        s(EnvironmentalReverb.PARAM_DECAY_HF_RATIO, p.decayHfRatioPermille)
        s(EnvironmentalReverb.PARAM_REFLECTIONS_LEVEL, p.reflectionsLevelMb)
        i(EnvironmentalReverb.PARAM_REFLECTIONS_DELAY, p.reflectionsDelayMs)
        s(EnvironmentalReverb.PARAM_REVERB_LEVEL, p.reverbLevelMb)
        i(EnvironmentalReverb.PARAM_REVERB_DELAY, p.reverbDelayMs)
        s(EnvironmentalReverb.PARAM_DIFFUSION, p.diffusionPermille)
        s(EnvironmentalReverb.PARAM_DENSITY, p.densityPermille)
    }
}
