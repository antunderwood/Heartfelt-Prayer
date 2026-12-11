package app.heartfelt.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AllSourceTest {
    private val cache = SessionCache(
        prayers = listOf(
            prayer("a", "Healing for Sam", position = 0),
            prayer("b", "Old one", position = 1, answered = true),
            prayer("c", "Shelved", position = 2, archived = true),
            prayer("d", "Wisdom", position = 3),
        )
    )

    @Test fun excludesAnsweredAndArchived() {
        val titles = session(cache).drain().map { it.spoken().first() }
        assertEquals(listOf("Healing for Sam", "Wisdom"), titles)
    }

    @Test fun yieldsTitleThenBody() {
        val unit = session(cache).next()!!
        assertEquals(listOf("Healing for Sam", "body of Healing for Sam"), unit.spoken())
        assertEquals(SpeechKind.Title, (unit[0] as SessionItem.Speak).kind)
        assertEquals(SpeechKind.Body, (unit[1] as SessionItem.Speak).kind)
    }

    @Test fun ordersByPosition() {
        val c = SessionCache(prayers = listOf(prayer("x", "Second", position = 5), prayer("y", "First", position = 1)))
        assertEquals(listOf("First", "Second"), session(c).drain().map { it.spoken().first() })
    }

    @Test fun pauseIsThirtySecondsWhateverTheLength() {
        val c = SessionCache(
            prayers = listOf(
                prayer("a", "Short", "hi", 0),
                prayer("b", "Long", "word ".repeat(400), 1),
                prayer("c", "Last", "x", 2),
            )
        )
        val pauses = session(c).drain().take(2).map { u -> u.filterIsInstance<SessionItem.Pause>().single().millis }
        assertEquals(listOf(30_000L, 30_000L), pauses)
    }

    @Test fun noTrailingPauseAfterTheLastPrayer() {
        val units = session(cache).drain()
        assertTrue(units.last().none { it is SessionItem.Pause })
    }

    @Test fun emptyBodySpeaksOnlyTheTitle() {
        val c = SessionCache(prayers = listOf(prayer("a", "Just a title", body = "  ")))
        assertEquals(listOf("Just a title"), session(c).next()!!.spoken())
    }

    @Test fun veryLongBodyIsSplitWithNothingLost() {
        val body = (1..2000).joinToString(" ") { "Sentence number $it ends here." }
        val c = SessionCache(prayers = listOf(prayer("a", "Long", body)))
        val bodyChunks = session(c).next()!!.filterIsInstance<SessionItem.Speak>().filter { it.kind == SpeechKind.Body }
        assertTrue(bodyChunks.size > 1)
        assertTrue(bodyChunks.all { it.text.length <= MAX_UTTERANCE_CHARS })
        assertEquals(body, bodyChunks.joinToString(" ") { it.text })
    }

    @Test fun unbrokenTextWithoutSpacesStillSplitsOnCodePointBoundaries() {
        val body = "🙏".repeat(5000)
        val c = SessionCache(prayers = listOf(prayer("a", "Emoji", body)))
        val chunks = session(c).next()!!.filter { it is SessionItem.Speak && it.kind == SpeechKind.Body }
            .map { (it as SessionItem.Speak).text }
        assertTrue(chunks.all { it.length <= MAX_UTTERANCE_CHARS })
        assertEquals(body, chunks.joinToString(""))
    }

    @Test fun unicodePassesThroughIntact() {
        val c = SessionCache(prayers = listOf(prayer("a", "Zoë's 日本語 🙏", "Ça va? Ünïcödé — “quoted”")))
        assertEquals(listOf("Zoë's 日本語 🙏", "Ça va? Ünïcödé — “quoted”"), session(c).next()!!.spoken())
    }

    @Test fun tamperedRecordIsSkippedWithNoticeAndSessionContinues() {
        val c = SessionCache(
            prayers = listOf(
                prayer("a", "First", position = 0),
                CachedPrayer("b", "b", "BAD", 1, answered = false, archived = false),
                prayer("c", "Third", position = 2),
            )
        )
        val units = session(c).drain()
        assertEquals(3, units.size)
        val notice = units[1].filterIsInstance<SessionItem.Speak>().single()
        assertEquals(SpeechKind.Notice, notice.kind)
        assertEquals("Third", units[2].spoken().first())
    }

    @Test fun nothingToPraySpeaksANoticeInsteadOfStalling() {
        val units = session(SessionCache()).drain()
        assertEquals(listOf(NOTICE_NOTHING_TO_PRAY), units.single().spoken())
    }
}
