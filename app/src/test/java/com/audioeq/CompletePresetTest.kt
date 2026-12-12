package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.AudioProfile
import com.audioeq.audio.EnhancerConfig
import com.audioeq.data.EqRepository
import com.audioeq.data.EqualizerDatabaseHelper
import com.audioeq.data.PresetSoundCodec
import com.audioeq.model.EqPreset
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
class CompletePresetTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun EqRepository.dialInMySound() {
        updateEnhancerConfig {
            it.copy(
                profile = AudioProfile.MUSIC,
                bassEnabled = true, bassBoostDb = 2.4f,
                dialogueEnhancerEnabled = true, dialogueAmount = 6,
                subwooferEnabled = true, subwooferIntensity = 0.5f, subwooferCrossoverHz = 90f,
                roomAmount = 0.4f
            )
        }
        updateCurrentRouteProfile {
            it.copy(tiltBassDb = 2f, tiltTrebleDb = 1f, iso226ContourEnabled = true, levelerEnabled = true, levelerBoostDb = 4f)
        }
        setDeviceIntensity(1.3f)
    }

    @Test
    fun `custom preset restores the complete sound`() {
        val repo = EqRepository(context)
        repo.dialInMySound()
        val saved = repo.saveNewCustomPreset("SpaceOne", List(10) { 3f }, 0f, 0f)

        // change everything, then load the preset again
        repo.updateEnhancerConfig { EnhancerConfig() }
        repo.updateCurrentRouteProfile { it.copy(tiltBassDb = 0f, iso226ContourEnabled = false, levelerEnabled = false) }
        repo.setDeviceIntensity(1f)

        val reloaded = EqRepository(context)
        reloaded.applyPreset(reloaded.presets.value.first { it.id == saved.id })
        val e = reloaded.enhancerConfig.value
        assertEquals(AudioProfile.MUSIC, e.profile)
        assertEquals(2.4f, e.bassBoostDb)
        assertEquals(6, e.dialogueAmount)
        assertTrue(e.subwooferEnabled)
        assertEquals(90f, e.subwooferCrossoverHz)
        assertEquals(0.4f, e.roomAmount)
        val p = reloaded.currentRouteProfile.value
        assertEquals(2f, p.tiltBassDb)
        assertTrue(p.iso226ContourEnabled)
        assertTrue(p.levelerEnabled)
        assertEquals(4f, p.levelerBoostDb)
        assertEquals(1.3f, reloaded.deviceIntensity.value)
        assertEquals(List(10) { 3f }, p.bandGainsDb)
    }

    @Test
    fun `built-in and old presets only change the curve`() {
        val repo = EqRepository(context)
        repo.dialInMySound()
        repo.applyPreset(repo.presets.value.first { it.id == "flat" })
        assertEquals(AudioProfile.MUSIC, repo.enhancerConfig.value.profile)
        assertTrue(repo.currentRouteProfile.value.levelerEnabled)

        val old = EqPreset(id = "user_old", name = "Old", gainsDb = List(10) { 1f }, isCustom = true)
        repo.applyPreset(old)
        assertEquals(AudioProfile.MUSIC, repo.enhancerConfig.value.profile)
        assertEquals(List(10) { 1f }, repo.currentRouteProfile.value.bandGainsDb)
    }

    @Test
    fun `overwriting a preset also stores the current sound`() {
        val repo = EqRepository(context)
        val saved = repo.saveNewCustomPreset("Mine", List(10) { 0f }, 0f, 0f)
        assertFalse(saved.sound!!.enhancer.subwooferEnabled)
        repo.dialInMySound()
        repo.overwriteCustomPreset(saved.id, null, List(10) { 2f }, 0f, 0f)
        val stored = EqRepository(context).presets.value.first { it.id == saved.id }
        assertTrue(stored.sound!!.enhancer.subwooferEnabled)
        assertTrue(stored.sound!!.levelerEnabled)
    }

    @Test
    fun `complete presets travel in the settings backup`() {
        val repo = EqRepository(context)
        repo.dialInMySound()
        val saved = repo.saveNewCustomPreset("SpaceOne", List(10) { 3f }, 0f, 0f)
        val backup = repo.exportSettingsJson("test")
        context.deleteDatabase(EqualizerDatabaseHelper.DATABASE_NAME)
        EqRepository(context).importSettingsJson(backup)
        val restored = EqRepository(context).presets.value.first { it.id == saved.id }
        assertEquals(AudioProfile.MUSIC, restored.sound?.enhancer?.profile)
    }

    @Test
    fun `codec tolerates missing or broken data`() {
        assertNull(PresetSoundCodec.fromJson(null))
        assertNull(PresetSoundCodec.fromJson("not json"))
        val partial = PresetSoundCodec.fromJson("""{"profile":"VIDEO","bassBoostDb":3}""")!!
        assertEquals(AudioProfile.VIDEO, partial.enhancer.profile)
        assertEquals(3f, partial.enhancer.bassBoostDb)
        assertEquals(6f, partial.levelerBoostDb)
    }

    @Test
    fun `deleting the active preset keeps the current sound`() {
        val repo = EqRepository(context)
        val saved = repo.saveNewCustomPreset("Mein Klang", List(10) { 2f }, 0f, 0f)
        repo.applyPreset(repo.presets.value.first { it.id == saved.id })
        assertEquals("Mein Klang", repo.presets.value.first { it.id == saved.id }.name)
        repo.deleteCustomPreset(saved.id)
        assertTrue(repo.presets.value.none { it.id == saved.id })
        assertEquals(List(10) { 2f }, repo.currentRouteProfile.value.bandGainsDb)
        assertEquals("custom", repo.currentRouteProfile.value.presetId)
    }

    @Test
    fun `each device keeps its own standard preset and deleting the preset clears it`() {
        val repo = EqRepository(context)
        val saved = repo.saveNewCustomPreset("c10", List(10) { 1f }, 0f, 0f)
        repo.switchOutputRoute(com.audioeq.model.OutputRoute.BLUETOOTH, "bt:C10")
        repo.setDeviceDefaultPreset(saved.id)
        assertEquals(saved.id, repo.deviceDefaultPresetId.value)

        repo.switchOutputRoute(com.audioeq.model.OutputRoute.SPEAKER, "speaker:builtin")
        assertEquals("the speaker has no standard", null, repo.deviceDefaultPresetId.value)

        repo.switchOutputRoute(com.audioeq.model.OutputRoute.BLUETOOTH, "bt:C10")
        assertEquals(saved.id, repo.deviceDefaultPresetId.value)

        repo.deleteCustomPreset(saved.id)
        assertEquals(null, repo.deviceDefaultPresetId.value)
        assertEquals(null, repo.deviceDefaultPresetIdFor("bt:C10"))
    }
}
