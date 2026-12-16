package app.heartfelt.engine

import kotlin.test.*

class FakeSpeaker : Speaker {
    val spoken = mutableListOf<String>()
    var stops = 0
    private var done: (() -> Unit)? = null
    override fun speak(text: String, onDone: () -> Unit) { spoken += text; done = onDone }
    override fun stop() { stops++; done = null }
    /** Natural end of the current utterance. */
    fun finish() { val d = done; done = null; d!!() }
    val speaking get() = done != null
}

class FakeScheduler : Scheduler {
    var pending: Pair<Long, () -> Unit>? = null
    override fun schedule(millis: Long, task: () -> Unit): Cancelable {
        val mine = millis to task
        pending = mine
        return Cancelable { if (pending === mine) pending = null }
    }
    fun fire() { val p = pending!!; pending = null; p.second() }
}

class SessionPlayerTest {
    private val speaker = FakeSpeaker()
    private val scheduler = FakeScheduler()
    private val events = mutableListOf<Pair<PlayerState, String?>>()
    private val player = SessionPlayer(speaker, scheduler) { s, t -> events += s to t }

    private val cache = SessionCache(prayers = listOf(prayer("a", "Alpha", "a body"), prayer("b", "Beta", "b body")))
    private fun open(titlesOnly: Boolean = false) =
        session(cache, settings = SessionSettings(titlesOnly = titlesOnly))

    @Test fun timedSessionSpeaksPausesAndAdvances() {
        player.start(open())
        assertEquals(listOf("Alpha"), speaker.spoken)
        speaker.finish(); assertEquals(listOf("Alpha", "a body"), speaker.spoken)
        speaker.finish(); assertEquals(PlayerState.Pausing, player.state)
        scheduler.fire(); assertEquals("Beta", speaker.spoken.last())
        speaker.finish(); speaker.finish()
        assertEquals(PlayerState.Pausing, player.state) // the last prayer waits out its pause too
        scheduler.fire()
        assertEquals(PlayerState.Finished, player.state)
    }

    @Test fun nowPlayingIsTheUnitTitle() {
        player.start(open())
        assertEquals("Alpha", events.last().second)
    }

    @Test fun nextWhilePausedReadsThatPrayerThenHolds() {
        player.start(open()); speaker.finish() // speaking Alpha's body
        player.pause()
        player.next()
        assertEquals("Beta", speaker.spoken.last()) // it is read straight away
        assertEquals(PlayerState.Speaking, player.state)
        speaker.finish(); speaker.finish() // title, then body
        assertEquals(PlayerState.Paused, player.state) // and it does not move on by itself
        assertNull(scheduler.pending)
    }

    @Test fun playAfterAHeldPrayerCarriesOnAutomatically() {
        player.start(open()); player.pause()
        player.previous() // Alpha, read once and held
        speaker.finish(); speaker.finish()
        assertEquals(PlayerState.Paused, player.state)
        player.resume()
        assertEquals("Beta", speaker.spoken.last())
        speaker.finish(); speaker.finish()
        assertEquals(PlayerState.Pausing, player.state) // auto-advance is back
    }

    @Test fun previousWhilePausedReadsTheEarlierPrayer() {
        player.start(open()); speaker.finish(); speaker.finish(); scheduler.fire() // now on Beta
        player.pause()
        player.previous()
        assertEquals("Alpha", speaker.spoken.last())
        assertEquals(PlayerState.Speaking, player.state)
    }

    @Test fun nextWhilePausedPastTheEndFinishes() {
        player.start(open()); player.pause()
        player.next(); speaker.finish(); speaker.finish() // Beta, held
        player.next()
        assertEquals(PlayerState.Finished, player.state)
    }

    @Test fun theLastSentenceStaysOnScreenThroughThePause() {
        player.start(open()); speaker.finish(); speaker.finish()
        assertEquals(PlayerState.Pausing, player.state)
        assertEquals("a body", player.spoken)
        player.stop()
        assertNull(player.spoken)
    }

    @Test fun nextSkipsTheRestOfThePrayer() {
        player.start(open())
        player.next()
        assertEquals("Beta", speaker.spoken.last())
        assertTrue(speaker.stops > 0)
    }

    @Test fun nextDuringPauseSkipsTheWait() {
        player.start(open()); speaker.finish(); speaker.finish()
        player.next()
        assertNull(scheduler.pending)
        assertEquals("Beta", speaker.spoken.last())
    }

    @Test fun previousReplaysEarlierPrayer() {
        player.start(open())
        speaker.finish(); speaker.finish(); player.next()
        player.previous()
        assertEquals("Alpha", speaker.spoken.last())
    }

    @Test fun pauseStopsVoiceAndResumeRepeatsTheUtterance() {
        player.start(open())
        speaker.finish() // now speaking the body
        player.pause()
        assertEquals(PlayerState.Paused, player.state)
        assertFalse(speaker.speaking)
        player.resume()
        assertEquals(PlayerState.Speaking, player.state)
        assertEquals(listOf("Alpha", "a body", "a body"), speaker.spoken)
    }

    @Test fun pauseDuringTimedPauseCancelsTheTimer() {
        player.start(open()); speaker.finish(); speaker.finish()
        player.pause()
        assertNull(scheduler.pending)
        player.resume()
        assertEquals(PlayerState.Pausing, player.state)
        scheduler.fire()
        assertEquals("Beta", speaker.spoken.last())
    }

    @Test fun staleSpeechCallbackAfterNextIsIgnored() {
        player.start(open())
        val staleDone = speakerDone()
        player.next()
        staleDone() // old utterance reports completion late
        assertEquals(listOf("Alpha", "Beta"), speaker.spoken)
    }

    // The fake only keeps the latest callback; grab Alpha's before it is replaced.
    private fun speakerDone(): () -> Unit {
        val field = FakeSpeaker::class.java.getDeclaredField("done").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST") val d = field.get(speaker) as () -> Unit
        return d
    }

    @Test fun stopGoesIdleAndSilencesEverything() {
        player.start(open()); player.stop()
        assertEquals(PlayerState.Idle, player.state)
        assertFalse(speaker.speaking)
    }

    @Test fun emptySessionFinishesAtOnce() {
        player.start(session(SessionCache(), settings = SessionSettings()))
        // the engine speaks a "nothing to pray" notice, then ends
        assertEquals(NOTICE_NOTHING_TO_PRAY, speaker.spoken.single())
        speaker.finish()
        assertEquals(PlayerState.Finished, player.state)
    }

    @Test fun speakNoticeSpeaksOnceThenFinishes() {
        player.startNotice("Hello")
        assertEquals("Hello", speaker.spoken.single())
        speaker.finish()
        assertEquals(PlayerState.Finished, player.state)
    }

    @Test fun commandsWhenIdleDoNothing() {
        player.next(); player.previous(); player.pause(); player.resume()
        assertEquals(PlayerState.Idle, player.state)
    }
}
