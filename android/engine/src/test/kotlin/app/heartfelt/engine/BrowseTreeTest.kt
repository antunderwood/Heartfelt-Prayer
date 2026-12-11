package app.heartfelt.engine

import kotlin.test.*

class BrowseTreeTest {
    private val names = NameDecryptor { if (it == "BAD") error("tamper") else it.removePrefix("ct:") }

    private fun cache(
        prayers: List<CachedPrayer> = listOf(prayer("p1", "One")),
        sets: List<CachedName> = emptyList(),
        tags: List<CachedName> = emptyList(),
    ) = SessionCache(prayers = prayers, sets = sets, tags = tags)

    private fun tree(c: SessionCache? = cache(), n: NameDecryptor? = names) = BrowseTree(c, n)
    private fun BrowseTree.titles(id: String = BrowseTree.ROOT) = children(id)!!.map { it.title }

    @Test fun rootMirrorsThePrayPage() {
        val t = tree(cache(sets = listOf(CachedName("s1", "ct:Morning", 0)), tags = listOf(CachedName("t1", "ct:Family"))))
        assertEquals(listOf("Today's reading", "All prayers", "Shuffle all prayers", "Sets", "Tags"), t.titles())
        assertEquals(listOf("All prayers", "All prayers (shuffled)", "Morning", "Morning (shuffled)"), t.titles("sets"))
        assertEquals(listOf("Family", "Family (shuffled)"), t.titles("tags"))
    }

    @Test fun emptyGroupsAreLeftOut() {
        assertEquals(listOf("Today's reading", "All prayers", "Shuffle all prayers"), tree().titles())
    }

    @Test fun setsFollowTheirPositionAndTagsAreAlphabetical() {
        val t = tree(cache(
            sets = listOf(CachedName("s2", "ct:B", 2), CachedName("s1", "ct:A", 1)),
            tags = listOf(CachedName("t1", "ct:zebra"), CachedName("t2", "ct:Apple")),
        ))
        assertEquals(listOf("All prayers", "All prayers (shuffled)", "A", "A (shuffled)", "B", "B (shuffled)"), t.titles("sets"))
        assertEquals(listOf("Apple", "Apple (shuffled)", "zebra", "zebra (shuffled)"), t.titles("tags"))
    }

    @Test fun undecryptableNamesAreSkipped() {
        val t = tree(cache(sets = listOf(CachedName("s1", "BAD", 0), CachedName("s2", "ct:Good", 1))))
        assertEquals(listOf("All prayers", "All prayers (shuffled)", "Good", "Good (shuffled)"), t.titles("sets"))
    }

    @Test fun playableAndBrowsableFlags() {
        val t = tree(cache(sets = listOf(CachedName("s1", "ct:S", 0))))
        val root = t.children(BrowseTree.ROOT)!!
        assertTrue(root.first { it.title == "All prayers" }.playable)
        assertFalse(root.first { it.title == "All prayers" }.browsable)
        assertTrue(root.first { it.title == "Sets" }.browsable)
        assertFalse(root.first { it.title == "Sets" }.playable)
    }

    @Test fun resolvesMediaIds() {
        val t = tree(cache(sets = listOf(CachedName("s1", "ct:S", 0)), tags = listOf(CachedName("t1", "ct:T"))))
        assertEquals(PlayRequest.Pray(Source.All, false), t.resolve("all"))
        assertEquals(PlayRequest.Pray(Source.All, true), t.resolve("shuffle"))
        assertEquals(PlayRequest.Pray(Source.TodaysReading, false), t.resolve("reading"))
        assertEquals(PlayRequest.Pray(Source.InSet("s1"), false), t.resolve(t.children("sets")!![2].id))
        assertEquals(PlayRequest.Pray(Source.InSet("s1"), true), t.resolve(t.children("sets")!![3].id))
        assertEquals(PlayRequest.Pray(Source.WithTag("t1"), false), t.resolve(t.children("tags")!!.first().id))
        assertEquals(PlayRequest.Pray(Source.WithTag("t1"), true), t.resolve(t.children("tags")!!.last().id))
        assertNull(t.resolve("set:nope"))
        assertNull(t.resolve("junk"))
    }

    @Test fun notSignedInListsASingleMessage() {
        val t = tree(n = null)
        val only = t.children(BrowseTree.ROOT)!!.single()
        assertEquals(NOTICE_NEEDS_SIGN_IN, only.title)
        assertTrue(only.playable)
        assertEquals(PlayRequest.Notice(NOTICE_NEEDS_SIGN_IN), t.resolve(only.id))
    }

    @Test fun noCacheListsASingleMessage() {
        val t = tree(c = null)
        assertEquals(PlayRequest.Notice(NOTICE_NEEDS_SYNC), t.resolve(t.children(BrowseTree.ROOT)!!.single().id))
    }

    @Test fun emptyBookListsASingleMessage() {
        val t = tree(cache(prayers = listOf(prayer("p", "x", answered = true))))
        assertEquals(listOf(NOTICE_NOTHING_TO_PRAY), t.titles())
    }

    @Test fun unknownParentHasNoChildren() {
        assertNull(tree().children("set:s1"))
    }
}
