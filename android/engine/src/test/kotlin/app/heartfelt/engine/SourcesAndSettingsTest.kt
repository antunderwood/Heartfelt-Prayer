package app.heartfelt.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourcesAndSettingsTest {
    private val cache = SessionCache(
        prayers = (1..8).map { prayer("p$it", "Prayer $it", position = it) }
            .map { if (it.id == "p3") it.copy(answered = true) else it },
        prayerTags = listOf(TagLink("p2", "t1"), TagLink("p3", "t1"), TagLink("p5", "t1"), TagLink("p1", "t2")),
        setPrayers = listOf(
            SetLink("s1", "p7", 0), SetLink("s1", "p2", 1), SetLink("s1", "p3", 2), SetLink("s1", "p4", 3),
            SetLink("s2", "p1", 0),
        ),
    )

    private fun titles(s: SpokenSession) = s.drain().map { it.spoken().first() }

    @Test fun setSourceUsesTheSetsOwnOrderAndSkipsAnswered() {
        assertEquals(listOf("Prayer 7", "Prayer 2", "Prayer 4"), titles(session(cache, Source.InSet("s1"))))
    }

    @Test fun tagSourceSelectsTaggedPrayersInPrayerOrder() {
        assertEquals(listOf("Prayer 2", "Prayer 5"), titles(session(cache, Source.WithTag("t1"))))
    }

    @Test fun unknownSetOrTagSpeaksTheNothingToPrayNotice() {
        assertEquals(listOf(NOTICE_NOTHING_TO_PRAY), titles(session(cache, Source.InSet("nope"))))
        assertEquals(listOf(NOTICE_NOTHING_TO_PRAY), titles(session(cache, Source.WithTag("nope"))))
    }

    @Test fun shuffleKeepsEveryPrayerExactlyOnce() {
        val shuffled = titles(session(cache, settings = SessionSettings(shuffle = true)))
        assertEquals(titles(session(cache)).sorted(), shuffled.sorted())
        assertEquals(shuffled.size, shuffled.toSet().size)
    }

    @Test fun shuffleVariesBetweenPasses() {
        val orders = (1..6).map { titles(session(cache, settings = SessionSettings(shuffle = true), random = Random(it))) }
        assertTrue(orders.toSet().size > 1)
        assertNotEquals(titles(session(cache)), orders.first())
    }

    @Test fun titlesOnlyNeverYieldsBodyText() {
        val units = session(cache, settings = SessionSettings(titlesOnly = true)).drain()
        assertTrue(units.flatten().filterIsInstance<SessionItem.Speak>().none { it.kind == SpeechKind.Body })
        assertEquals("Prayer 1", units.first().spoken().single())
    }

    @Test fun manualPacingAwaitsAdvanceInsteadOfTimedPauses() {
        val units = session(cache, settings = SessionSettings(pacing = Pacing.Manual)).drain()
        assertTrue(units.all { it.last() == SessionItem.AwaitAdvance })
        assertTrue(units.flatten().none { it is SessionItem.Pause })
    }

    @Test fun nextAndPreviousMoveThroughTheSession() {
        val s = session(cache, Source.WithTag("t1"))
        assertEquals("Prayer 2", s.next()!!.spoken().first())
        assertEquals("Prayer 5", s.next()!!.spoken().first())
        assertEquals("Prayer 2", s.previous()!!.spoken().first())
        assertEquals("Prayer 5", s.next()!!.spoken().first())
    }

    @Test fun previousAtTheStartRepeatsTheFirstPrayer() {
        val s = session(cache, Source.WithTag("t1"))
        assertEquals("Prayer 2", s.previous()!!.spoken().first())
        assertEquals("Prayer 2", s.previous()!!.spoken().first())
        assertEquals("Prayer 5", s.next()!!.spoken().first())
    }

    @Test fun nextAtTheEndFinishesAndPreviousStepsBack() {
        val s = session(cache, Source.WithTag("t1"))
        s.next(); s.next()
        assertNull(s.next())
        assertNull(s.next())
        assertEquals("Prayer 5", s.previous()!!.spoken().first())
    }
}
