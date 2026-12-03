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
    private val boosts = listOf(0f, 3f, 6f, 9f, 12f)

    @Test
    fun `loud full-scale sources keep their level`() {
        for (st in strengths) for (b in boosts) {
            val s = LoudnessLeveler.settingsFor(st, b)
            val out = LoudnessLeveler.staticOutputDb(0f, s)
            assertTrue("strength $st boost $b: 0 dBFS -> $out", abs(out) < 0.01f)
        }
    }

    @Test
    fun `quiet sources are lifted by the chosen boost`() {
        for (st in strengths) for (b in boosts) {
            val s = LoudnessLeveler.settingsFor(st, b)
            // a source well below the threshold gets the full boost
            val quiet = s.thresholdDb - 6f
            assertEquals(quiet + b, LoudnessLeveler.staticOutputDb(quiet, s), 0.01f)
        }
    }

    @Test
    fun `gain never goes negative below full scale`() {
        // the leveler must never make anything quieter (that was the bug with the first design)
        for (st in strengths) for (b in boosts) {
            val s = LoudnessLeveler.settingsFor(st, b)
            var level = -60f
            while (level <= 0f) {
                assertTrue(
                    "strength $st boost $b at $level dBFS",
                    LoudnessLeveler.staticOutputDb(level, s) >= level - 0.01f
                )
                level += 0.5f
            }
        }
    }

    @Test
    fun `shrinks the gap between a quiet and a loud station`() {
        // radio peaks: loud station ~ -1 dBFS, quiet station ~ -9 dBFS
        val s = LoudnessLeveler.settingsFor(LoudnessLeveler.STRENGTH_NORMAL, 6f)
        val gap = LoudnessLeveler.staticOutputDb(-1f, s) - LoudnessLeveler.staticOutputDb(-9f, s)
        assertTrue("gap $gap should be ~3 dB instead of 8 dB", gap < 3.5f)
    }

    @Test
    fun `above full scale it is not worse than the original 4-to-1 limiter`() {
        // original limiter: ceiling -0.2 dB, ratio 4
        fun original(inDb: Float) = if (inDb > -0.2f) -0.2f + (inDb + 0.2f) / 4f else inDb
        for (st in strengths) for (b in boosts) {
            val s = LoudnessLeveler.settingsFor(st, b)
            for (inDb in listOf(1f, 3f, 6f)) {
                val out = LoudnessLeveler.staticOutputDb(inDb, s)
                assertTrue("strength $st boost $b at +$inDb: $out", out <= original(inDb) + 0.25f)
            }
        }
    }

    @Test
    fun `boost and strength are clamped`() {
        assertEquals(0f, LoudnessLeveler.clampBoost(-5f))
        assertEquals(12f, LoudnessLeveler.clampBoost(40f))
        assertEquals(LoudnessLeveler.settingsFor(1, 6f), LoudnessLeveler.settingsFor(-5, 6f))
        assertEquals(LoudnessLeveler.settingsFor(3, 6f), LoudnessLeveler.settingsFor(99, 6f))
    }

    @Test
    fun `leveler setting is stored per device and survives backup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE).edit().clear().commit()

        val repo = EqRepository(context)
        val initial = repo.currentRouteProfile.value
        assertFalse("off by default", initial.levelerEnabled)
        assertEquals(6f, initial.levelerBoostDb)
        repo.updateCurrentRouteProfile { it.copy(levelerEnabled = true, levelerStrength = 3, levelerBoostDb = 8.5f) }

        val reloaded = EqRepository(context).currentRouteProfile.value
        assertTrue(reloaded.levelerEnabled)
        assertEquals(3, reloaded.levelerStrength)
        assertEquals(8.5f, reloaded.levelerBoostDb)

        val backup = repo.exportSettingsJson("test")
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        val fresh = EqRepository(context)
        assertFalse(fresh.currentRouteProfile.value.levelerEnabled)
        fresh.importSettingsJson(backup)
        val restored = EqRepository(context).currentRouteProfile.value
        assertTrue(restored.levelerEnabled)
        assertEquals(3, restored.levelerStrength)
        assertEquals(8.5f, restored.levelerBoostDb)
    }

    @Test
    fun `app sessions before the volume control level like the global mix after it`() {
        // Legacy: the stage sees the signal after the volume control (here −12 dB).
        // Shizuku: the stage sees it before; the volume is applied afterwards.
        val volumeDb = -12f
        val legacy = LoudnessLeveler.settingsFor(2, 6f)
        val shizuku = LoudnessLeveler.settingsFor(2, 6f, LoudnessLeveler.volumeOffsetFor(volumeDb))
        for (sourceDb in listOf(-30f, -18f, -9f, -3f, 0f)) {
            val heardLegacy = LoudnessLeveler.staticOutputDb(sourceDb + volumeDb, legacy)
            val heardShizuku = LoudnessLeveler.staticOutputDb(sourceDb, shizuku) + volumeDb
            assertTrue("source $sourceDb: $heardLegacy vs $heardShizuku", abs(heardLegacy - heardShizuku) < 0.01f)
        }
    }

    @Test
    fun `volume offset is clamped and rounded`() {
        assertEquals(0f, LoudnessLeveler.volumeOffsetFor(0f))
        assertEquals(0f, LoudnessLeveler.volumeOffsetFor(Float.NaN))
        assertEquals(12.5f, LoudnessLeveler.volumeOffsetFor(-12.4f))
        assertEquals(LoudnessLeveler.MAX_VOLUME_OFFSET_DB, LoudnessLeveler.volumeOffsetFor(Float.NEGATIVE_INFINITY))
        assertEquals(0f, LoudnessLeveler.volumeOffsetFor(3f))
    }
}
