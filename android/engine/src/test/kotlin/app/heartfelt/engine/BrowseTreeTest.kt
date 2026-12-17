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
        assertEquals(listOf("Start praying", "Sets", "Tags", "Settings"), t.titles())
        assertEquals(listOf("Today's reading", "All prayers in order", "All prayers shuffled"), t.titles("pray"))
        assertEquals(listOf("Morning"), t.titles("sets"))
        assertEquals(listOf("Family"), t.titles("tags"))
    }

    @Test fun emptyGroupsAreLeftOut() {
        assertEquals(listOf("Start praying", "Settings"), tree().titles())
    }

    @Test fun setsFollowTheirPositionAndTagsAreAlphabetical() {
        val t = tree(cache(
            sets = listOf(CachedName("s2", "ct:B", 2), CachedName("s1", "ct:A", 1)),
            tags = listOf(CachedName("t1", "ct:zebra"), CachedName("t2", "ct:Apple")),
        ))
        assertEquals(listOf("A", "B"), t.titles("sets"))
        assertEquals(listOf("Apple", "zebra"), t.titles("tags"))
    }

    @Test fun undecryptableNamesAreSkipped() {
        val t = tree(cache(sets = listOf(CachedName("s1", "BAD", 0), CachedName("s2", "ct:Good", 1))))
        assertEquals(listOf("Good"), t.titles("sets"))
    }

    @Test fun onlyFoldersAtTheTopLevel() {
        val t = tree(cache(sets = listOf(CachedName("s1", "ct:S", 0))))
        assertTrue(t.children(BrowseTree.ROOT)!!.all { it.browsable && !it.playable })
    }

    @Test fun resolvesMediaIds() {
        val t = tree(cache(sets = listOf(CachedName("s1", "ct:S", 0)), tags = listOf(CachedName("t1", "ct:T"))))
        assertEquals(PlayRequest.Pray(Source.All, false), t.resolve("all"))
        assertEquals(PlayRequest.Pray(Source.All, true), t.resolve("shuffle"))
        assertEquals(PlayRequest.Pray(Source.TodaysReading, false), t.resolve("reading"))
        fun options(group: String) = t.children(t.children(group)!!.single().id)!!.map { t.resolve(it.id) }
        assertEquals(listOf(PlayRequest.Pray(Source.InSet("s1"), false), PlayRequest.Pray(Source.InSet("s1"), true)), options("sets"))
        assertEquals(listOf(PlayRequest.Pray(Source.WithTag("t1"), false), PlayRequest.Pray(Source.WithTag("t1"), true)), options("tags"))
        assertNull(t.resolve("set:nope"))
        assertNull(t.resolve("junk"))
    }

    @Test fun notSignedInListsASingleMessage() {
        val t = tree(n = null)
        val only = t.children("pray")!!.single()
        assertEquals(NOTICE_NEEDS_SIGN_IN, only.title)
        assertTrue(only.playable)
        assertEquals(PlayRequest.Notice(NOTICE_NEEDS_SIGN_IN), t.resolve(only.id))
    }

    @Test fun noCacheListsASingleMessage() {
        val t = tree(c = null)
        assertEquals(PlayRequest.Notice(NOTICE_NEEDS_SYNC), t.resolve(t.children("pray")!!.single().id))
    }

    @Test fun emptyBookListsASingleMessage() {
        val t = tree(cache(prayers = listOf(prayer("p", "x", answered = true))))
        assertEquals(listOf(NOTICE_NOTHING_TO_PRAY), t.titles("pray"))
    }

    @Test fun unknownParentHasNoChildren() {
        assertNull(tree().children("set:s1"))
    }

    @Test fun settingsFolderShowsEachSwitchAndItsState() {
        val t = BrowseTree(cache(), names, DeviceSettings(carText = true, musicOn = false))
        assertEquals(
            listOf("Show words being read: On", "Read titles only: Off", "Music in the car: Off", "Shuffle music: Off", "Shuffle prayers: Off"),
            t.titles("settings"),
        )
    }

    @Test fun pickingASettingResolvesToAToggle() {
        val t = tree()
        assertEquals(PlayRequest.Toggle(CarSetting.Music), t.resolve("setting:music"))
        assertNull(t.resolve("setting:nonsense"))
        assertEquals(DeviceSettings(musicOn = false), DeviceSettings().toggled(CarSetting.Music))
        assertEquals(DeviceSettings(), DeviceSettings().toggled(CarSetting.Words).toggled(CarSetting.Words))
    }

    @Test fun settingsStayReachableBeforeSignIn() {
        val t = tree(c = null, n = null)
        assertTrue("Settings" in t.titles())
        assertEquals(5, t.children("settings")!!.size)
    }

    @Test fun settingsRoundTripThroughJson() {
        val s = DeviceSettings(titlesOnly = true, carText = true, musicOn = false, musicShuffle = true, musicTrack = "3.m4a")
        assertEquals(s, DeviceSettings.parse(s.toJson()))
    }

    private val reading = DailyReading(
        ReadingSection("votd", "John 3:16", listOf(Verse("16", "x"))),
        listOf(ReadingSection("gospel", "Luke 1:1", listOf(Verse("1", "y"))), ReadingSection("psalm", "Psalm 23", listOf(Verse("1", "z")))),
    )

    @Test fun todaysReadingOffersItsParts() {
        val t = tree(cache().copy(dailyReading = reading))
        assertTrue(t.children("pray")!!.first().browsable)
        assertEquals(listOf("Whole reading", "Verse of the day", "Psalm: Psalm 23", "Gospel: Luke 1:1"), t.titles("readingmenu"))
        assertEquals(PlayRequest.Pray(Source.TodaysReading, false), t.resolve("reading"))
        assertEquals(PlayRequest.Pray(Source.ReadingPart("psalm"), false), t.resolve("reading:psalm"))
    }

    @Test fun withNoReadingCachedItStillOffersTheWholeVerseAndBibleReadings() {
        assertEquals(listOf("Whole reading", "Verse of the day", "Bible readings"), tree().titles("readingmenu"))
        assertEquals(PlayRequest.Pray(Source.ReadingPart("lectionary"), false), tree().resolve("reading:lectionary"))
    }
}
