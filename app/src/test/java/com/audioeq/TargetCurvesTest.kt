package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.TargetCurves
import com.audioeq.data.EqRepository
import com.audioeq.data.EqualizerDatabaseHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TargetCurvesTest {

    private val bands = DoubleArray(31) { 20.0 * Math.pow(2.0, it / 3.0) }

    @Test
    fun `neutral changes nothing`() {
        assertNull(TargetCurves.curve31(TargetCurves.NEUTRAL, bands))
    }

    @Test
    fun `natural lifts the bass and softens the top, mids stay`() {
        val g = { f: Double -> TargetCurves.gainDb(TargetCurves.NATURAL, f) }
        assertTrue(g(40.0) > 3.0)
        assertTrue(abs(g(1000.0)) < 0.5)
        assertTrue(g(16000.0) < -1.5)
    }

    @Test
    fun `warm has more bass and a softer top than natural, clear lifts presence only`() {
        assertTrue(TargetCurves.gainDb(TargetCurves.WARM, 120.0) > TargetCurves.gainDb(TargetCurves.NATURAL, 120.0))
        assertTrue(TargetCurves.gainDb(TargetCurves.WARM, 8000.0) < TargetCurves.gainDb(TargetCurves.NATURAL, 8000.0))
        val clear = { f: Double -> TargetCurves.gainDb(TargetCurves.CLEAR, f) }
        assertTrue(clear(2800.0) > 2.5)
        assertTrue(abs(clear(100.0)) < 0.3)
    }

    @Test
    fun `all targets stay gentle`() {
        for (t in 1..3) TargetCurves.curve31(t, bands)!!.forEach { assertTrue("target $t $it", abs(it) <= 5.01) }
    }

    @Test
    fun `sound target is stored per device and survives backup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        val repo = EqRepository(context)
        repo.updateCurrentRouteProfile { it.copy(targetCurve = TargetCurves.WARM) }
        assertEquals(TargetCurves.WARM, EqRepository(context).currentRouteProfile.value.targetCurve)
        val backup = repo.exportSettingsJson("test")
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        EqRepository(context).importSettingsJson(backup)
        assertEquals(TargetCurves.WARM, EqRepository(context).currentRouteProfile.value.targetCurve)
    }
}
