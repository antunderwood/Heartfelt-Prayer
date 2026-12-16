package app.heartfelt.engine

const val NOTICE_NEEDS_SIGN_IN = "Open Heartfelt on your phone and sign in to pray in the car."
const val NOTICE_NEEDS_SYNC = "Open Heartfelt on your phone once to load your prayers."

data class BrowseNode(val id: String, val title: String, val playable: Boolean, val browsable: Boolean)

sealed interface PlayRequest {
    data class Pray(val source: Source, val shuffle: Boolean) : PlayRequest
    /** Flip one car setting; nothing is spoken or started. */
    data class Toggle(val setting: CarSetting) : PlayRequest
    /** Speak one message, used when the car is not set up yet. */
    data class Notice(val text: String) : PlayRequest
}

/**
 * The Android Auto browse tree, mirroring the Pray page: Today's reading, All, Shuffle, each Set,
 * each Tag. [cache] is null when nothing has been synced; [names] is null when the Account key is
 * not on this phone. Names are decrypted here, per browse, and not kept.
 */
class BrowseTree(private val cache: SessionCache?, private val names: NameDecryptor?, private val settings: DeviceSettings = DeviceSettings()) {
    companion object {
        const val ROOT = "root"
        private const val SETS = "sets"
        private const val TAGS = "tags"
        private const val PRAY = "pray"
        private const val READING = "readingmenu"
        const val SETTINGS = "settings"
        private const val SETTING = "setting:"
        private const val DIR = "dir:"
        private const val SHUFFLED = ":shuffled"
        private const val NOTICE = "notice:"
    }

    private val notice: String? = when {
        names == null -> NOTICE_NEEDS_SIGN_IN
        cache == null -> NOTICE_NEEDS_SYNC
        cache.prayers.none { !it.answered && !it.archived } -> NOTICE_NOTHING_TO_PRAY
        else -> null
    }

    private val sets by lazy { named(cache?.sets.orEmpty().sortedBy { it.position }) }
    private val tags by lazy { named(cache?.tags.orEmpty()).sortedBy { it.second.lowercase() } }

    /** Pairs of id to decrypted name; entries that fail to decrypt are skipped. */
    private fun named(list: List<CachedName>): List<Pair<String, String>> =
        list.mapNotNull { n -> runCatching { n.id to names!!.decryptName(n.nameCt) }.getOrNull() }

    /** Android Auto shows only folders at the top level, so every playable entry sits inside one. */
    fun children(parentId: String): List<BrowseNode>? = when {
        parentId == ROOT -> buildList {
            add(folder(PRAY, "Start praying"))
            if (notice == null && sets.isNotEmpty()) add(folder(SETS, "Sets"))
            if (notice == null && tags.isNotEmpty()) add(folder(TAGS, "Tags"))
            add(folder(SETTINGS, "Settings"))
        }
        parentId == SETTINGS -> CarSetting.entries.map { play(SETTING + it.id, "${it.label}: ${if (settings.isOn(it)) "On" else "Off"}") }
        parentId == PRAY -> notice?.let { listOf(play(NOTICE + it, it)) }
            ?: listOf(folder(READING, "Today's reading"), play("all", "All prayers in order"), play("shuffle", "All prayers shuffled"))
        notice != null -> null
        parentId == READING -> readingChoices()
        parentId == SETS -> sets.map { (id, n) -> folder("$DIR" + "set:$id", n) }
        parentId == TAGS -> tags.map { (id, n) -> folder("$DIR" + "tag:$id", n) }
        parentId.startsWith(DIR) -> parentId.removePrefix(DIR).takeIf { resolve(it) != null }
            ?.let { listOf(play(it, "Pray in order"), play(it + SHUFFLED, "Pray shuffled")) }
        else -> null
    }

    /** What to pray from today's reading: all of it, the verse, or each Bible reading the cache knows about. */
    private fun readingChoices(): List<BrowseNode> = buildList {
        add(play("reading", "Whole reading"))
        add(play("reading:verse", "Verse of the day"))
        val sections = ordered(cache?.dailyReading)
        if (sections.isEmpty()) add(play("reading:lectionary", "Bible readings"))
        else sections.forEach { add(play("reading:${it.type}", "${sectionLabel(it.type)}: ${it.citation}")) }
    }

    private fun folder(id: String, title: String) = BrowseNode(id, title, playable = false, browsable = true)

    private fun play(id: String, title: String) = BrowseNode(id, title, playable = true, browsable = false)

    fun resolve(mediaId: String): PlayRequest? = when {
        mediaId.startsWith(SETTING) -> CarSetting.entries.firstOrNull { it.id == mediaId.removePrefix(SETTING) }?.let { PlayRequest.Toggle(it) }
        mediaId.startsWith(NOTICE) -> PlayRequest.Notice(mediaId.removePrefix(NOTICE))
        notice != null -> null
        mediaId == "all" -> PlayRequest.Pray(Source.All, false)
        mediaId == "shuffle" -> PlayRequest.Pray(Source.All, true)
        mediaId == "reading" -> PlayRequest.Pray(Source.TodaysReading, false)
        mediaId.startsWith("reading:") -> PlayRequest.Pray(Source.ReadingPart(mediaId.removePrefix("reading:")), false)
        mediaId.startsWith("set:") -> mediaId.removePrefix("set:").removeSuffix(SHUFFLED).takeIf { id -> sets.any { it.first == id } }
            ?.let { PlayRequest.Pray(Source.InSet(it), mediaId.endsWith(SHUFFLED)) }
        mediaId.startsWith("tag:") -> mediaId.removePrefix("tag:").removeSuffix(SHUFFLED).takeIf { id -> tags.any { it.first == id } }
            ?.let { PlayRequest.Pray(Source.WithTag(it), mediaId.endsWith(SHUFFLED)) }
        else -> null
    }
}
