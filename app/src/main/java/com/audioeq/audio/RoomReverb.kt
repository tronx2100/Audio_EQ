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
    private val setIntBytes by lazy {
        runCatching {
            AudioEffect::class.java.getMethod("setParameter", Int::class.javaPrimitiveType, ByteArray::class.java)
                .apply { isAccessible = true }
        }.getOrNull()
    }
    private val setBytesBytes by lazy {
        runCatching {
            AudioEffect::class.java.getMethod("setParameter", ByteArray::class.java, ByteArray::class.java)
                .apply { isAccessible = true }
        }.getOrNull()
    }
    private fun le16(v: Short) = byteArrayOf((v.toInt() and 0xff).toByte(), ((v.toInt() shr 8) and 0xff).toByte())
    private fun le32(v: Int) = byteArrayOf(
        (v and 0xff).toByte(), ((v shr 8) and 0xff).toByte(), ((v shr 16) and 0xff).toByte(), ((v shr 24) and 0xff).toByte()
    )
    private val setInt by lazy {
        runCatching {
            AudioEffect::class.java.getMethod("setParameter", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
        }.getOrNull()
    }

    /**
     * Creates the insert reverb on [sessionId], or null if the device/framework does not allow it.
     * Preferred: the public [EnvironmentalReverb] class – for app sessions Android picks the insert
     * implementation and the official setters work (hidden setParameter() may be blocked silently).
     * Fallback: explicit insert UUID through the hidden constructor.
     */
    fun create(sessionId: Int): AudioEffect? {
        fun publicInsert(priority: Int): EnvironmentalReverb? {
            val r = runCatching { EnvironmentalReverb(priority, sessionId) }.getOrNull() ?: return null
            val isInsert = runCatching { r.descriptor.uuid == INSERT_ENV_REVERB_UUID }.getOrDefault(false)
            if (isInsert) return r
            runCatching { r.release() }
            return null
        }
        // 1) the public class directly (works where Android picks the insert implementation itself)
        publicInsert(0)?.let {
            android.util.Log.i(TAG, "session $sessionId: public EnvironmentalReverb (insert)")
            return it
        }
        // 2) the hidden constructor places the insert implementation in the session's chain; the public
        //    class then attaches to that existing effect (with a higher priority to get control) and its
        //    official setters work – hidden setParameter() overloads are blocked on newer Android.
        val placeholder = runCatching {
            ctor?.newInstance(AudioEffect.EFFECT_TYPE_ENV_REVERB, INSERT_ENV_REVERB_UUID, 0, sessionId) as? AudioEffect
        }.getOrNull()
        if (placeholder == null) {
            android.util.Log.i(TAG, "session $sessionId: insert reverb unavailable")
            return null
        }
        val attached = publicInsert(1)
        if (attached != null) {
            runCatching { placeholder.release() }
            android.util.Log.i(TAG, "session $sessionId: public EnvironmentalReverb attached to insert reverb (control=${runCatching { attached.hasControl() }.getOrDefault(false)})")
            return attached
        }
        android.util.Log.i(TAG, "session $sessionId: only hidden-constructor reverb (params may not apply)")
        return placeholder
    }

    private const val TAG = "AudioEqRoom"

    fun apply(fx: AudioEffect, p: Params) {
        if (fx is EnvironmentalReverb) {
            // official API – reliable on every device
            runCatching {
                fx.roomLevel = p.roomLevelMb
                fx.roomHFLevel = p.roomHfLevelMb
                fx.decayTime = p.decayTimeMs
                fx.decayHFRatio = p.decayHfRatioPermille
                fx.reflectionsLevel = p.reflectionsLevelMb
                fx.reflectionsDelay = p.reflectionsDelayMs
                fx.reverbLevel = p.reverbLevelMb
                fx.reverbDelay = p.reverbDelayMs
                fx.diffusion = p.diffusionPermille
                fx.density = p.densityPermille
            }.onFailure { android.util.Log.w(TAG, "setting reverb params failed: ${it.message}") }
            return
        }
        // hidden setParameter overloads are blocked one by one on some Android versions: use whichever
        // is reachable (typed → int+bytes → bytes+bytes), values little-endian as the native side expects
        val path = when {
            setShort != null && setInt != null -> "typed"
            setIntBytes != null -> "int+bytes"
            setBytesBytes != null -> "bytes+bytes"
            else -> null
        }
        if (path == null) {
            android.util.Log.w(TAG, "no setParameter variant accessible – reverb stays silent")
            return
        }
        if (path != "typed") {
            fun put(param: Int, value: ByteArray) = runCatching {
                if (setIntBytes != null) setIntBytes?.invoke(fx, param, value)
                else setBytesBytes?.invoke(fx, le32(param), value)
            }.onFailure { android.util.Log.w(TAG, "param $param failed: ${it.message}") }
            put(EnvironmentalReverb.PARAM_ROOM_LEVEL, le16(p.roomLevelMb))
            put(EnvironmentalReverb.PARAM_ROOM_HF_LEVEL, le16(p.roomHfLevelMb))
            put(EnvironmentalReverb.PARAM_DECAY_TIME, le32(p.decayTimeMs))
            put(EnvironmentalReverb.PARAM_DECAY_HF_RATIO, le16(p.decayHfRatioPermille))
            put(EnvironmentalReverb.PARAM_REFLECTIONS_LEVEL, le16(p.reflectionsLevelMb))
            put(EnvironmentalReverb.PARAM_REFLECTIONS_DELAY, le32(p.reflectionsDelayMs))
            put(EnvironmentalReverb.PARAM_REVERB_LEVEL, le16(p.reverbLevelMb))
            put(EnvironmentalReverb.PARAM_REVERB_DELAY, le32(p.reverbDelayMs))
            put(EnvironmentalReverb.PARAM_DIFFUSION, le16(p.diffusionPermille))
            put(EnvironmentalReverb.PARAM_DENSITY, le16(p.densityPermille))
            android.util.Log.i(TAG, "reverb params set via $path")
            return
        }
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
