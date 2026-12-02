package com.audioeq.data

import com.audioeq.audio.AudioProfile
import com.audioeq.audio.EnhancerConfig
import com.audioeq.model.PresetSound
import org.json.JSONObject

/** JSON (de)serialisation of the "complete sound" stored with a custom preset. */
object PresetSoundCodec {

    fun toJson(s: PresetSound): String {
        val e = s.enhancer
        return JSONObject().apply {
            put("v", 1)
            put("profile", e.profile.name)
            put("bassEnabled", e.bassEnabled)
            put("bassBoostDb", e.bassBoostDb.toDouble())
            put("virtualBassEnabled", e.virtualBassEnabled)
            put("virtualBassStrength", e.virtualBassStrength.toDouble())
            put("deepBassEnabled", e.deepBassEnabled)
            put("dialogueEnabled", e.dialogueEnhancerEnabled)
            put("dialogueAmount", e.dialogueAmount)
            put("surroundEnabled", e.surroundEnabled)
            put("surroundWidth", e.surroundWidth.toDouble())
            put("subwooferEnabled", e.subwooferEnabled)
            put("subwooferIntensity", e.subwooferIntensity.toDouble())
            put("subwooferSubOctaveMix", e.subwooferSubOctaveMix.toDouble())
            put("subwooferAutoLoudness", e.subwooferAutoLoudness)
            put("subwooferCrossoverHz", e.subwooferCrossoverHz.toDouble())
            put("roomAmount", e.roomAmount.toDouble())
            put("tiltBassDb", s.tiltBassDb.toDouble())
            put("tiltTrebleDb", s.tiltTrebleDb.toDouble())
            put("intensity", s.intensity.toDouble())
            put("volumeContour", s.volumeContourEnabled)
            put("levelerEnabled", s.levelerEnabled)
            put("levelerStrength", s.levelerStrength)
            put("levelerBoostDb", s.levelerBoostDb.toDouble())
        }.toString()
    }

    /** null for missing/invalid data (old presets store only the EQ curve). */
    fun fromJson(json: String?): PresetSound? {
        if (json.isNullOrBlank()) return null
        return try {
            val o = JSONObject(json)
            val d = EnhancerConfig()
            val profile = runCatching { AudioProfile.valueOf(o.optString("profile")) }.getOrDefault(d.profile)
            PresetSound(
                enhancer = EnhancerConfig(
                    profile = profile,
                    bassEnabled = o.optBoolean("bassEnabled", d.bassEnabled),
                    bassBoostDb = o.optDouble("bassBoostDb", d.bassBoostDb.toDouble()).toFloat(),
                    virtualBassEnabled = o.optBoolean("virtualBassEnabled", d.virtualBassEnabled),
                    virtualBassStrength = o.optDouble("virtualBassStrength", d.virtualBassStrength.toDouble()).toFloat(),
                    deepBassEnabled = o.optBoolean("deepBassEnabled", d.deepBassEnabled),
                    dialogueEnhancerEnabled = o.optBoolean("dialogueEnabled", d.dialogueEnhancerEnabled),
                    dialogueAmount = o.optInt("dialogueAmount", d.dialogueAmount),
                    surroundEnabled = o.optBoolean("surroundEnabled", d.surroundEnabled),
                    surroundWidth = o.optDouble("surroundWidth", d.surroundWidth.toDouble()).toFloat(),
                    subwooferEnabled = o.optBoolean("subwooferEnabled", d.subwooferEnabled),
                    subwooferIntensity = o.optDouble("subwooferIntensity", d.subwooferIntensity.toDouble()).toFloat(),
                    subwooferSubOctaveMix = o.optDouble("subwooferSubOctaveMix", d.subwooferSubOctaveMix.toDouble()).toFloat(),
                    subwooferAutoLoudness = o.optBoolean("subwooferAutoLoudness", d.subwooferAutoLoudness),
                    subwooferCrossoverHz = o.optDouble("subwooferCrossoverHz", d.subwooferCrossoverHz.toDouble()).toFloat(),
                    roomAmount = o.optDouble("roomAmount", d.roomAmount.toDouble()).toFloat()
                ),
                tiltBassDb = o.optDouble("tiltBassDb", 0.0).toFloat(),
                tiltTrebleDb = o.optDouble("tiltTrebleDb", 0.0).toFloat(),
                intensity = o.optDouble("intensity", 1.0).toFloat(),
                volumeContourEnabled = o.optBoolean("volumeContour", false),
                levelerEnabled = o.optBoolean("levelerEnabled", false),
                levelerStrength = o.optInt("levelerStrength", 2),
                levelerBoostDb = o.optDouble("levelerBoostDb", 6.0).toFloat()
            )
        } catch (_: Exception) {
            null
        }
    }
}
