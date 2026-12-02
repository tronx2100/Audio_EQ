package com.audioeq.audio

import android.content.Context

/**
 * Hearing protection choices for the privileged (ADB/Shizuku, Root) modes.
 *
 * Earlier versions silently disabled Android's safe-media-volume warning and force-stopped the phone
 * maker's sound apps as soon as a privileged mode was active. Both now require an explicit opt-in;
 * the default is the safe choice. These are per-device consents and are not part of settings backups.
 */
object HearingProtection {

    private const val PREFS = "audio_eq_preferences_v5"

    const val KEY_ALLOW_SAFE_VOLUME_BYPASS = "hp_allow_safe_volume_bypass"
    const val KEY_STOP_OTHER_EQS = "hp_stop_other_equalizers"
    /** Android's audio_safe_volume_state before this app changed it (null = unknown). */
    const val KEY_ORIGINAL_SAFE_VOLUME_STATE = "hp_original_safe_volume_state"
    /** true while Android's warning may still be switched off by this app and has to be restored. */
    const val KEY_RESTORE_PENDING = "hp_safe_volume_restore_pending"

    /** Keys that must never travel in a settings backup. */
    val DEVICE_ONLY_KEYS = setOf(
        KEY_ALLOW_SAFE_VOLUME_BYPASS,
        KEY_STOP_OTHER_EQS,
        KEY_ORIGINAL_SAFE_VOLUME_STATE,
        KEY_RESTORE_PENDING
    )

    data class Choices(
        val allowSafeVolumeBypass: Boolean,
        val stopOtherEqualizers: Boolean
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(context: Context): Choices {
        val p = prefs(context)
        return Choices(
            allowSafeVolumeBypass = p.getBoolean(KEY_ALLOW_SAFE_VOLUME_BYPASS, false),
            stopOtherEqualizers = p.getBoolean(KEY_STOP_OTHER_EQS, false)
        )
    }

    fun setAllowSafeVolumeBypass(context: Context, allow: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALLOW_SAFE_VOLUME_BYPASS, allow).apply()
    }

    fun setStopOtherEqualizers(context: Context, stop: Boolean) {
        prefs(context).edit().putBoolean(KEY_STOP_OTHER_EQS, stop).apply()
    }

    /**
     * Restore is pending by default: versions before this feature may already have switched the
     * warning off without asking, so the first privileged sync puts it back unless the user opted in.
     */
    fun isRestorePending(context: Context): Boolean = prefs(context).getBoolean(KEY_RESTORE_PENDING, true)

    fun setRestorePending(context: Context, pending: Boolean) {
        prefs(context).edit().putBoolean(KEY_RESTORE_PENDING, pending).apply()
    }

    fun originalSafeVolumeState(context: Context): String? =
        prefs(context).getString(KEY_ORIGINAL_SAFE_VOLUME_STATE, null)

    fun rememberOriginalSafeVolumeState(context: Context, state: String?) {
        val clean = state?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return
        val p = prefs(context)
        if (p.getString(KEY_ORIGINAL_SAFE_VOLUME_STATE, null) == null) {
            p.edit().putString(KEY_ORIGINAL_SAFE_VOLUME_STATE, clean).apply()
        }
    }

    fun clearOriginalSafeVolumeState(context: Context) {
        prefs(context).edit().remove(KEY_ORIGINAL_SAFE_VOLUME_STATE).apply()
    }
}
