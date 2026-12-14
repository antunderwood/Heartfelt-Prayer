package app.heartfelt.engine

import kotlin.random.Random
import kotlin.test.*

class DeviceSettingsTest {
    @Test fun parsesWhatTheWebSends() {
        val s = DeviceSettings.parse("""{"pacing":"manual","titlesOnly":true,"musicOn":true,"musicShuffle":true,"musicTrack":"4.m4a"}""")
        assertEquals(DeviceSettings(Pacing.Manual, true, true, true, "4.m4a"), s)
    }

    @Test fun garbageAndMissingFieldsFallBackToTheDefaults() {
        assertEquals(DeviceSettings(), DeviceSettings.parse("nope"))
        assertEquals(DeviceSettings(), DeviceSettings.parse(null))
        assertEquals(DeviceSettings(), DeviceSettings.parse("""{"pacing":"weird","musicTrack":"../../etc"}"""))
    }

    @Test fun mapsToSessionSettings() {
        val s = DeviceSettings(Pacing.Manual, titlesOnly = true).toSessionSettings(shuffle = true)
        assertEquals(SessionSettings(Pacing.Manual, titlesOnly = true, shuffle = true), s)
    }

    @Test fun titlesOnlyIsAudiblyHonouredByTheEngine() {
        val cache = SessionCache(prayers = listOf(prayer("a", "Alpha", "secret body")))
        val s = session(cache, settings = DeviceSettings(titlesOnly = true).toSessionSettings())
        assertEquals(listOf("Alpha"), s.next()!!.spoken())
    }
}

class FocusPolicyTest {
    private val p = FocusPolicy()

    @Test fun transientLossPausesAndGainResumes() {
        assertEquals(FocusAction.Pause, p.onChange(FocusChange.LossTransient, playing = true))
        assertEquals(FocusAction.Resume, p.onChange(FocusChange.Gain, playing = false))
    }

    @Test fun navigationPromptsPauseToo() {
        assertEquals(FocusAction.Pause, p.onChange(FocusChange.LossTransientCanDuck, playing = true))
        assertEquals(FocusAction.Resume, p.onChange(FocusChange.Gain, playing = false))
    }

    @Test fun permanentLossPausesWithoutAutoResume() {
        assertEquals(FocusAction.Pause, p.onChange(FocusChange.Loss, playing = true))
        assertEquals(FocusAction.None, p.onChange(FocusChange.Gain, playing = false))
    }

    @Test fun userPausedSessionStaysPausedAfterACall() {
        p.onChange(FocusChange.LossTransient, playing = true)
        p.userPaused()
        assertEquals(FocusAction.None, p.onChange(FocusChange.Gain, playing = false))
    }

    @Test fun lossWhileAlreadyPausedDoesNothingAndDoesNotResumeLater() {
        assertEquals(FocusAction.None, p.onChange(FocusChange.LossTransient, playing = false))
        assertEquals(FocusAction.None, p.onChange(FocusChange.Gain, playing = false))
    }

    @Test fun nestedInterruptionsStillResumeOnce() {
        p.onChange(FocusChange.LossTransient, playing = true)
        assertEquals(FocusAction.None, p.onChange(FocusChange.LossTransientCanDuck, playing = false))
        assertEquals(FocusAction.Resume, p.onChange(FocusChange.Gain, playing = false))
    }
}

class MusicPolicyTest {
    @Test fun duckedWhileTheVoiceSpeaks() {
        assertTrue(MusicPolicy.volume(speaking = true) < MusicPolicy.volume(speaking = false))
        assertTrue(MusicPolicy.volume(speaking = true) > 0f)
    }

    @Test fun musicPlaysWhileASessionIsLive() {
        val live = setOf(PlayerState.Speaking, PlayerState.Pausing, PlayerState.AwaitingAdvance)
        PlayerState.entries.forEach { assertEquals(it in live, MusicPolicy.shouldPlay(it), "$it") }
    }

    @Test fun musicStaysLiveThroughPausesAndEndsWithTheSession() {
        val live = setOf(PlayerState.Speaking, PlayerState.Pausing, PlayerState.AwaitingAdvance, PlayerState.Paused)
        PlayerState.entries.forEach { assertEquals(it in live, MusicPolicy.sessionLive(it), "$it") }
    }

    private val tracks = listOf("1.m4a", "2.m4a", "3.m4a")

    @Test fun advancesInOrderAndWrapsSoLongSessionsNeverGoSilent() {
        assertEquals("2.m4a", MusicPolicy.nextTrack(tracks, "1.m4a", false, Random(1)))
        assertEquals("1.m4a", MusicPolicy.nextTrack(tracks, "3.m4a", false, Random(1)))
    }

    @Test fun shuffleNeverRepeatsTheTrackThatJustEnded() {
        repeat(50) { assertNotEquals("2.m4a", MusicPolicy.nextTrack(tracks, "2.m4a", true, Random(it))) }
    }

    @Test fun singleTrackLoops() {
        assertEquals("1.m4a", MusicPolicy.nextTrack(listOf("1.m4a"), "1.m4a", true, Random(1)))
    }

    @Test fun unknownCurrentTrackStartsFromTheFirst() {
        assertEquals("1.m4a", MusicPolicy.nextTrack(tracks, "zzz", false, Random(1)))
    }
}
