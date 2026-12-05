package com.audioeq

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.audioeq.audio.MusicAppTracker
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionParserTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        MusicAppTracker.updateNotificationMediaPackages(context, emptySet(), playing = false)
    }

    // real Android 16 (Motorola) output: TomTom speaks through Google TTS as a navigation prompt
    private val audio = """
  players:
  AudioPlaybackConfiguration piid:19551 deviceIds:[3] type:android.media.AudioTrack u/pid:10260/19031 state:started attr:AudioAttributes: usage=USAGE_ASSISTANCE_NAVIGATION_GUIDANCE content=CONTENT_TYPE_SPEECH flags=0x800 tags= bundle=null sessionId:82049 mutedState:none  FormatInfo{isSpatialized=false, channelMask=0x1, sampleRate=24000}
    """.trimIndent()

    private val flinger = """
  1 Tracks of which 1 are active
    Type     Id Active Client(pid/uid) Session Port Id S  Flags   Format Chn mask  SRate ST Usg CT  G db  L dB  R dB  VS dB  PortVol dB  PortMuted   Server FrmCnt  FrmRdy F Underruns  Flushed BitPerfect InternalMute   Latency
           2140    yes   19031/  10260   82049    4096 A  0x600 00000001 00000001  24000  0  12  1   -25   -20   -20     0           -6      false 00010E09  22560       0 f         0        0      false        false   39.39 k
    """.trimIndent()

    @Test
    fun `a navigation voice is never taken as music - not even by guessing`() {
        // a media notification of another app used to be blamed for unknown sessions
        MusicAppTracker.updateNotificationMediaPackages(context, setOf("net.programmierecke.radiodroid2"), playing = true)
        val found = MusicAppTracker.parseMusicSessionsFromDumpsys(context, audio, flinger)
        assertTrue(found.toString(), found.none { it.sessionId == 82049 })
    }

    @Test
    fun `flinger table without usage info does not guess an owner`() {
        MusicAppTracker.updateNotificationMediaPackages(context, setOf("net.programmierecke.radiodroid2"), playing = true)
        val found = MusicAppTracker.parseMusicSessionsFromDumpsys(context, "", flinger)
        assertTrue(found.toString(), found.none { it.packageName == "net.programmierecke.radiodroid2" })
    }
}
