package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.LoudnessLeveler
import com.audioeq.data.EqRepository
import com.audioeq.data.EqualizerDatabaseHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoudnessLevelerTest {

    private val strengths = listOf(
        LoudnessLeveler.STRENGTH_GENTLE,
        LoudnessLeveler.STRENGTH_NORMAL,
        LoudnessLeveler.STRENGTH_STRONG
    )

    @Test
    fun `never exceeds full scale even with strong EQ boost`() {
        for (st in strengths) {
            val s = LoudnessLeveler.settingsFor(st)
            // +12 dBFS internal level = maximum EQ band boost on a full-scale signal
            val out = LoudnessLeveler.staticOutputDb(12f, s)
            assertTrue("strength $st peaks at $out dBFS", out <= -0.5f)
        }
    }

    @Test
    fun `shrinks the gap between a quiet and a loud station`() {
        val quiet = -22f
        val loud = -10f
        var previousGap = loud - quiet
        for (st in strengths) {
            val s = LoudnessLeveler.settingsFor(st)
            val gap = LoudnessLeveler.staticOutputDb(loud, s) - LoudnessLeveler.staticOutputDb(quiet, s)
            assertTrue("strength $st gap $gap must be smaller than $previousGap", gap < previousGap)
            previousGap = gap
        }
        // "Normal": 12 dB difference becomes roughly 4 dB
        val n = LoudnessLeveler.settingsFor(LoudnessLeveler.STRENGTH_NORMAL)
        val gapNormal = LoudnessLeveler.staticOutputDb(loud, n) - LoudnessLeveler.staticOutputDb(quiet, n)
        assertTrue(abs(gapNormal - 4f) < 0.5f)
    }

    @Test
    fun `loud material is not made louder`() {
        for (st in strengths) {
            val s = LoudnessLeveler.settingsFor(st)
            assertTrue(LoudnessLeveler.staticOutputDb(-10f, s) <= -10f)
        }
    }

    @Test
    fun `out of range strength falls back safely`() {
        assertEquals(LoudnessLeveler.settingsFor(1), LoudnessLeveler.settingsFor(-5))
        assertEquals(LoudnessLeveler.settingsFor(3), LoudnessLeveler.settingsFor(99))
    }

    @Test
    fun `leveler setting is stored per device and survives backup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE).edit().clear().commit()

        val repo = EqRepository(context)
        assertFalse("off by default", repo.currentRouteProfile.value.levelerEnabled)
        repo.updateCurrentRouteProfile { it.copy(levelerEnabled = true, levelerStrength = 3) }

        val reloaded = EqRepository(context).currentRouteProfile.value
        assertTrue(reloaded.levelerEnabled)
        assertEquals(3, reloaded.levelerStrength)

        val backup = repo.exportSettingsJson("test")
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        val fresh = EqRepository(context)
        assertFalse(fresh.currentRouteProfile.value.levelerEnabled)
        fresh.importSettingsJson(backup)
        val restored = EqRepository(context).currentRouteProfile.value
        assertTrue(restored.levelerEnabled)
        assertEquals(3, restored.levelerStrength)
    }
}
