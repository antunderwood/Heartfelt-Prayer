package app.heartfelt.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TodaysReadingTest {
    private val votd = ReadingSection("votd", "John 3:16", listOf(Verse("16", "For God so loved the world.")))
    private val gospel = ReadingSection("gospel", "Luke 1:1-2", listOf(Verse("1", "Many have undertaken"), Verse("2", "just as handed down.")))
    private val psalm = ReadingSection("psalm", "Psalm 23", listOf(Verse("1", "The Lord is my shepherd.")))
    private val daily = DailyReading(votd, listOf(gospel, psalm))

    private fun spoken(prefs: Map<String, Boolean> = emptyMap(), d: DailyReading? = daily) =
        session(SessionCache(readingPrefs = prefs, dailyReading = d), Source.TodaysReading).drain().flatMap { it.spoken() }

    @Test fun speaksVerseOfTheDayThenLectionaryInCanonicalOrder() {
        assertEquals(
            listOf(
                "Verse of the day. John 3:16", "For God so loved the world.",
                "Psalm. Psalm 23", "The Lord is my shepherd.",
                "Gospel. Luke 1:1-2", "Many have undertaken just as handed down.",
            ),
            spoken(),
        )
    }

    @Test fun lectionaryIsSkippedWhenThePreferenceIsOff() {
        val out = spoken(mapOf("showLectionary" to false))
        assertEquals(listOf("Verse of the day. John 3:16", "For God so loved the world."), out)
    }

    @Test fun verseIsSkippedWhenThePreferenceIsOff() {
        assertTrue(spoken(mapOf("showVerseOfDay" to false)).none { it.startsWith("Verse of the day") })
    }

    @Test fun disabledSectionsAreSkipped() {
        assertTrue(spoken(mapOf("psalm" to false)).none { it.startsWith("Psalm") })
    }

    @Test fun neitherPartOnFallsBackToLectionary() {
        val out = spoken(mapOf("showVerseOfDay" to false, "showLectionary" to false))
        assertTrue(out.any { it.startsWith("Gospel") })
    }

    @Test fun missingReadingDataGivesANoticeNotAStall() {
        val units = session(SessionCache(), Source.TodaysReading).drain()
        assertEquals(listOf(NOTICE_NO_READING), units.single().spoken())
        val partial = spoken(d = DailyReading(null, null))
        assertEquals(listOf(NOTICE_NO_READING), partial)
    }

    @Test fun parsesAFreshApiReadingResponse() {
        val json = """{"readings":[{"type":"gospel","citation":"Luke 1:1","verses":[{"v":"1","t":"Many"}]}],
            "verseOfDay":{"type":"votd","citation":"John 3:16","verses":[{"v":"16","t":"For God"}]}}"""
        val d = CacheParser.parseReading(json)
        assertTrue(d.hasContent())
        assertEquals("Luke 1:1", d!!.readings!!.single().citation)
        assertEquals("John 3:16", d.verseOfDay!!.citation)
    }

    @Test fun nullReadingsAndGarbageCountAsNoContent() {
        assertTrue(!CacheParser.parseReading("""{"readings":null,"verseOfDay":null}""").hasContent())
        assertTrue(CacheParser.parseReading("not json") == null)
        assertTrue(!(null as DailyReading?).hasContent())
    }

    @Test fun aPickedPartPlaysOnlyThatPart() {
        assertEquals(listOf("Verse of the day. John 3:16", "For God so loved the world."), spokenPart("verse"))
        assertEquals(listOf("Psalm. Psalm 23", "The Lord is my shepherd."), spokenPart("psalm"))
        assertEquals(4, spokenPart("lectionary").size) // gospel and psalm, no verse of the day
    }

    @Test fun aPickedPartIgnoresSettingsThatHideIt() {
        val hidden = mapOf("showVerseOfDay" to false, "psalm" to false)
        assertEquals(2, spokenPart("verse", hidden).size)
        assertEquals(2, spokenPart("psalm", hidden).size)
    }

    private fun spokenPart(key: String, prefs: Map<String, Boolean> = emptyMap()) =
        session(SessionCache(readingPrefs = prefs, dailyReading = daily), Source.ReadingPart(key)).drain().flatMap { it.spoken() }
}
