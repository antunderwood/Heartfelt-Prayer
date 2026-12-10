package app.heartfelt.engine

import java.io.File
import kotlin.test.*

class CacheParserTest {
    private val json = """
    {"version":1,"syncedAt":42,
     "prayers":[{"id":"p1","wrapped_dek":"d1","ciphertext":"c1","position":2,"answered_at":null,"archived":0},
                {"id":"p2","wrapped_dek":"d2","ciphertext":"c2","position":1,"answered_at":1700,"archived":1}],
     "tags":[{"id":"t1","name_ct":"tn"}],
     "sets":[{"id":"s1","name_ct":"sn","position":3}],
     "prayerTags":[{"prayer_id":"p1","tag_id":"t1"}],
     "setPrayers":[{"set_id":"s1","prayer_id":"p1","position":0}],
     "readingPrefs":{"showLectionary":false,"psalm":true},
     "reading":{"date":"2026-12-10",
       "readings":[{"type":"psalm","citation":"Psalm 1","verses":[{"v":"1","t":"Blessed"}]}],
       "verseOfDay":{"type":"verse_of_day","citation":"John 3:16","verses":[{"v":"16","t":"For God"}]}}}
    """

    @Test fun parsesEverythingTheEngineReads() {
        val c = CacheParser.parse(json)!!
        assertEquals(listOf("p1", "p2"), c.prayers.map { it.id })
        assertEquals(CachedPrayer("p2", "d2", "c2", 1, answered = true, archived = true), c.prayers[1])
        assertEquals(listOf(CachedName("t1", "tn")), c.tags)
        assertEquals(listOf(CachedName("s1", "sn", 3)), c.sets)
        assertEquals(listOf(TagLink("p1", "t1")), c.prayerTags)
        assertEquals(listOf(SetLink("s1", "p1", 0)), c.setPrayers)
        assertEquals(mapOf("showLectionary" to false, "psalm" to true), c.readingPrefs)
        assertEquals("2026-12-10", c.readingDate)
        assertEquals("Psalm 1", c.dailyReading!!.readings!!.single().citation)
        assertEquals("For God", c.dailyReading!!.verseOfDay!!.verses.single().t)
        assertEquals(42L, c.syncedAt)
    }

    @Test fun missingReadingIsNull() {
        val c = CacheParser.parse("""{"prayers":[],"tags":[],"sets":[],"prayerTags":[],"setPrayers":[],"readingPrefs":{},"reading":null}""")!!
        assertNull(c.dailyReading); assertNull(c.readingDate)
    }

    @Test fun garbageIsNullNotACrash() {
        assertNull(CacheParser.parse("not json"))
        assertNull(CacheParser.parse(""))
    }

    @Test fun readingOnlyCountsForItsOwnDay() {
        val c = CacheParser.parse(json)!!
        assertNotNull(c.forDate("2026-12-10").dailyReading)
        assertNull(c.forDate("2026-12-11").dailyReading)
    }

    @Test fun storeRoundTripsAtomicallyAndClears() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val store = CacheStore(dir)
        assertNull(store.load())
        store.save(json)
        assertEquals(2, store.load()!!.prayers.size)
        store.save("""{"prayers":[]}""")
        assertEquals(0, store.load()!!.prayers.size)
        store.clear()
        assertNull(store.load())
        assertEquals(emptyList<File>(), dir.listFiles()!!.toList())
    }

    @Test fun store_keepsOldCacheWhenNewPayloadIsGarbage() {
        val store = CacheStore(kotlin.io.path.createTempDirectory().toFile())
        store.save(json)
        assertFailsWith<IllegalArgumentException> { store.save("garbage") }
        assertEquals(2, store.load()!!.prayers.size)
    }
}
