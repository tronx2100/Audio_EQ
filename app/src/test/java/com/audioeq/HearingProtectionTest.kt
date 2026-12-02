package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.HearingProtection
import com.audioeq.data.EqRepository
import com.audioeq.data.EqualizerDatabaseHelper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HearingProtectionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `safe defaults - nothing is switched off without consent`() {
        val c = HearingProtection.read(context)
        assertFalse(c.allowSafeVolumeBypass)
        assertFalse(c.stopOtherEqualizers)
        // older versions may have disabled the warning silently, so a restore is pending at first
        assertTrue(HearingProtection.isRestorePending(context))
    }

    @Test
    fun `original value is remembered only once and ignores empty values`() {
        HearingProtection.rememberOriginalSafeVolumeState(context, "null")
        assertNull(HearingProtection.originalSafeVolumeState(context))
        HearingProtection.rememberOriginalSafeVolumeState(context, "3")
        HearingProtection.rememberOriginalSafeVolumeState(context, "1")
        assertEquals("3", HearingProtection.originalSafeVolumeState(context))
        HearingProtection.clearOriginalSafeVolumeState(context)
        assertNull(HearingProtection.originalSafeVolumeState(context))
    }

    @Test
    fun `repository exposes and stores the choices`() {
        val repo = EqRepository(context)
        repo.setAllowSafeVolumeBypass(true)
        repo.setStopOtherEqualizers(true)
        assertTrue(repo.hearingProtection.value.allowSafeVolumeBypass)
        val reloaded = EqRepository(context).hearingProtection.value
        assertTrue(reloaded.allowSafeVolumeBypass)
        assertTrue(reloaded.stopOtherEqualizers)
    }

    @Test
    fun `consents never travel in a settings backup`() {
        val repo = EqRepository(context)
        repo.setAllowSafeVolumeBypass(true)
        repo.setStopOtherEqualizers(true)
        HearingProtection.rememberOriginalSafeVolumeState(context, "3")
        val prefs = JSONObject(repo.exportSettingsJson("test")).getJSONObject("preferences")
        for (key in HearingProtection.DEVICE_ONLY_KEYS) {
            assertFalse("$key must not be exported", prefs.has(key))
        }
    }
}
