package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.MusicAppTracker
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppFilterTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        MusicAppTracker.setSelectedMusicPackages(emptySet())
        MusicAppTracker.setExcludedMusicPackages(emptySet())
        MusicAppTracker.setIncludeNonMusicApps(false)
        MusicAppTracker.updateNotificationMediaPackages(context, emptySet(), playing = false)
    }

    @Test
    fun `navigation and messengers are no music apps in automatic mode`() {
        for (pkg in listOf("com.tomtom.gplay.navapp", "com.whatsapp", "com.waze", "org.thoughtcrime.securesms")) {
            assertFalse(pkg, MusicAppTracker.isMusicAppPackage(context, pkg))
        }
        assertTrue(MusicAppTracker.isMusicAppPackage(context, "com.spotify.music"))
        assertTrue(MusicAppTracker.isMusicAppPackage(context, "net.programmierecke.radiodroid2"))
    }

    @Test
    fun `whitelist means only ticked apps - and a tick wins`() {
        MusicAppTracker.setSelectedMusicPackages(setOf("net.programmierecke.radiodroid2", "com.tomtom.gplay.navapp"))
        assertTrue(MusicAppTracker.isMusicAppPackage(context, "net.programmierecke.radiodroid2"))
        assertTrue("explicitly ticked", MusicAppTracker.isMusicAppPackage(context, "com.tomtom.gplay.navapp"))
        assertFalse("not ticked", MusicAppTracker.isMusicAppPackage(context, "com.spotify.music"))
    }

    @Test
    fun `fallback to the global mix needs an allowed music playback`() {
        MusicAppTracker.updateNotificationMediaPackages(context, setOf("com.whatsapp"), playing = true)
        assertFalse(MusicAppTracker.hasAllowedActivePlayback(context))
        MusicAppTracker.updateNotificationMediaPackages(context, setOf("com.spotify.music"), playing = true)
        assertTrue(MusicAppTracker.hasAllowedActivePlayback(context))
    }

    @Test
    fun `blacklisted apps never get effects`() {
        MusicAppTracker.setExcludedMusicPackages(setOf("net.programmierecke.radiodroid2"))
        assertFalse(MusicAppTracker.isMusicAppPackage(context, "net.programmierecke.radiodroid2"))
        assertTrue(MusicAppTracker.isMusicAppPackage(context, "com.spotify.music"))
    }

    @Test
    fun `blacklist switched on in the app replaces an old whitelist`() {
        val prefs = context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putBoolean("selected_music_packages_v2_clean", true)
            .putStringSet("selected_music_packages", setOf("com.spotify.music"))
            .commit()
        val repo = com.audioeq.data.EqRepository(context)
        assertTrue(repo.excludedPackages.value.isEmpty())
        assertTrue("old whitelist gone", MusicAppTracker.selectedMusicPackages.value.isEmpty())
        repo.toggleExcludedPackage("com.tomtom.speedcams.android.map")
        assertTrue(MusicAppTracker.excludedMusicPackages.value.contains("com.tomtom.speedcams.android.map"))
        assertTrue(com.audioeq.data.EqRepository(context).excludedPackages.value.contains("com.tomtom.speedcams.android.map"))
        repo.toggleExcludedPackage("com.tomtom.speedcams.android.map")
        assertTrue(repo.excludedPackages.value.isEmpty())
    }
}
