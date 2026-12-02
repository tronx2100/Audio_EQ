package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.HearingTestResult
import com.audioeq.data.EqRepository
import com.audioeq.data.EqualizerDatabaseHelper
import com.audioeq.model.OutputRoute
import com.audioeq.ui.components.hearingSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HearingProfileStoreTest {

    private lateinit var context: Context
    private val freqs = listOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000)
    private val sample = HearingTestResult(
        frequenciesHz = freqs,
        leftThresholdsDb = listOf(-60f, -65f, -70f, -70f, -65f, -65f, -50f, -45f),
        rightThresholdsDb = listOf(-60f, -65f, -70f, -70f, -65f, -65f, -62f, -60f),
        leftNotReached = List(8) { false },
        rightNotReached = List(8) { false },
        catchTrials = 12,
        catchFalseYes = 0,
        measuredAtMs = 1_796_000_000_000L
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `hearing profile is stored per headset`() {
        val repo = EqRepository(context)
        repo.switchOutputRoute(OutputRoute.BLUETOOTH, "bt:AA:BB")
        assertNull(repo.hearingProfile.value)
        repo.saveHearingTestResult("My Buds", sample)
        assertEquals("My Buds", repo.hearingProfile.value?.deviceLabel)

        // another headset has its own (empty) profile, switching back brings it again
        repo.switchOutputRoute(OutputRoute.HEADPHONES, "wired:3.5mm")
        assertNull(repo.hearingProfile.value)
        repo.switchOutputRoute(OutputRoute.BLUETOOTH, "bt:AA:BB")
        val back = repo.hearingProfile.value
        assertNotNull(back)
        assertEquals(sample.leftThresholdsDb, back!!.result.leftThresholdsDb)
        assertEquals(12, back.result.catchTrials)
        assertEquals(sample.measuredAtMs, back.result.measuredAtMs)
    }

    @Test
    fun `correction level is stored per headset and survives a new measurement and backup`() {
        val repo = EqRepository(context)
        repo.switchOutputRoute(OutputRoute.BLUETOOTH, "bt:AA:BB")
        repo.saveHearingTestResult("My Buds", sample)
        assertEquals(0, repo.hearingProfile.value?.correctionLevel)
        repo.setHearingCorrectionLevel(2)
        assertEquals(2, repo.hearingProfile.value?.correctionLevel)
        // measuring again keeps the chosen level
        repo.saveHearingTestResult("My Buds", sample.copy(measuredAtMs = sample.measuredAtMs + 1000))
        assertEquals(2, repo.hearingProfile.value?.correctionLevel)
        val backup = repo.exportSettingsJson("test")
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        EqRepository(context).importSettingsJson(backup)
        val restored = EqRepository(context).also { it.switchOutputRoute(OutputRoute.BLUETOOTH, "bt:AA:BB") }
        assertEquals(2, restored.hearingProfile.value?.correctionLevel)
    }

    @Test
    fun `hearing profile travels in the settings backup`() {
        val repo = EqRepository(context)
        repo.switchOutputRoute(OutputRoute.BLUETOOTH, "bt:AA:BB")
        repo.saveHearingTestResult("My Buds", sample)
        val backup = repo.exportSettingsJson("test")

        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        val fresh = EqRepository(context)
        fresh.importSettingsJson(backup)
        val restored = EqRepository(context).also { it.switchOutputRoute(OutputRoute.BLUETOOTH, "bt:AA:BB") }
        assertEquals(sample.rightThresholdsDb, restored.hearingProfile.value?.result?.rightThresholdsDb)
    }

    @Test
    fun `a small low dip and a big high loss get separate sentences`() {
        val r = sample.copy(
            leftThresholdsDb = listOf(-55f, -65f, -70f, -60f, -45f, -30f, -30f, -30f)
        )
        val lines = hearingSummary(r).filter { it.startsWith("Left ear") }
        assertTrue(lines.any { it == "Left ear: at 250 Hz you hear about 15 dB less than in your best range." })
        assertTrue(lines.any { it == "Left ear: from 3 kHz to 8 kHz you hear about 35 dB less than in your best range." })
    }

    @Test
    fun `summary explains the weak left high tones in plain words`() {
        // left: 6 kHz 20 dB, 8 kHz 25 dB worse; 250 Hz is 10 dB worse on both ears = normal, not mentioned
        val lines = hearingSummary(sample)
        assertTrue(lines.any { it.startsWith("Left ear: from 6 kHz to 8 kHz you hear about") })
        assertTrue(lines.any { it == "Right ear: hears evenly across all tones." })
        assertTrue(lines.last().startsWith("Very reliable"))
    }
}
