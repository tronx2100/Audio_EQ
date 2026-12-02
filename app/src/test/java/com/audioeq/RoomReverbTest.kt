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
    fun `steps map to small medium large rooms and back`() {
        assertEquals(RoomReverb.OFF, RoomReverb.stepFor(0f))
        for (step in 1..3) assertEquals(step, RoomReverb.stepFor(RoomReverb.amountFor(step)))
        assertEquals(android.media.audiofx.PresetReverb.PRESET_SMALLROOM, RoomReverb.presetFor(RoomReverb.SMALL))
        assertEquals(android.media.audiofx.PresetReverb.PRESET_LARGEROOM, RoomReverb.presetFor(RoomReverb.LARGE))
        // old slider values land on the nearest step
        assertEquals(RoomReverb.SMALL, RoomReverb.stepFor(0.3f))
        assertEquals(RoomReverb.LARGE, RoomReverb.stepFor(0.9f))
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
