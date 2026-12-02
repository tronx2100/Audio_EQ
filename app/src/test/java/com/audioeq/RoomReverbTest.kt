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
    fun `room is a simple switch with the small room`() {
        assertEquals(RoomReverb.OFF, RoomReverb.stepFor(0f))
        assertEquals(RoomReverb.SMALL, RoomReverb.stepFor(RoomReverb.amountFor(true)))
        assertEquals(RoomReverb.OFF, RoomReverb.stepFor(RoomReverb.amountFor(false)))
        // older stored values (slider / medium / large) simply mean "on"
        assertEquals(RoomReverb.SMALL, RoomReverb.stepFor(0.9f))
        assertEquals(android.media.audiofx.PresetReverb.PRESET_SMALLROOM, RoomReverb.presetFor(RoomReverb.SMALL))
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
