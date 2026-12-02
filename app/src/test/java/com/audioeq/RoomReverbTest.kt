package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.RoomReverb
import com.audioeq.data.EqRepository
import com.audioeq.data.EqualizerDatabaseHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomReverbTest {

    @Test
    fun `room stays small and gets more present with the amount`() {
        val low = RoomReverb.paramsFor(0.1f)
        val high = RoomReverb.paramsFor(1f)
        assertTrue(high.decayTimeMs > low.decayTimeMs)
        assertTrue(high.reverbLevelMb > low.reverbLevelMb)
        // even at 100 % a small warm room: short decay, wet signal well below the dry one
        assertTrue(high.decayTimeMs <= 1200)
        assertTrue(high.reverbLevelMb <= -1000)
        assertTrue(high.roomHfLevelMb < 0)
    }

    @Test
    fun `room amount is stored per device`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        val repo = EqRepository(context)
        repo.updateEnhancerConfig { it.copy(roomAmount = 0.35f) }
        assertEquals(0.35f, EqRepository(context).enhancerConfig.value.roomAmount, 0.001f)
    }
}
