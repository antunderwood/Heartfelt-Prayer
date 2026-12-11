package app.heartfelt.engine

const val NOTICE_NEEDS_SIGN_IN = "Open Heartfelt on your phone and sign in to pray in the car."
const val NOTICE_NEEDS_SYNC = "Open Heartfelt on your phone once to load your prayers."

data class BrowseNode(val id: String, val title: String, val playable: Boolean, val browsable: Boolean)

sealed interface PlayRequest {
    data class Pray(val source: Source, val shuffle: Boolean) : PlayRequest
    /** Speak one message, used when the car is not set up yet. */
    data class Notice(val text: String) : PlayRequest
}

/**
 * The Android Auto browse tree, mirroring the Pray page: Today's reading, All, Shuffle, each Set,
 * each Tag. [cache] is null when nothing has been synced; [names] is null when the Account key is
 * not on this phone. Names are decrypted here, per browse, and not kept.
 */
class BrowseTree(private val cache: SessionCache?, private val names: NameDecryptor?) {
    companion object {
        const val ROOT = "root"
        private const val SETS = "sets"
        private const val TAGS = "tags"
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

    fun children(parentId: String): List<BrowseNode>? = when (parentId) {
        ROOT -> notice?.let { listOf(BrowseNode(NOTICE + it, it, playable = true, browsable = false)) } ?: buildList {
            add(BrowseNode("reading", "Today's reading", playable = true, browsable = false))
            add(BrowseNode("all", "All prayers", playable = true, browsable = false))
            add(BrowseNode("shuffle", "Shuffle all prayers", playable = true, browsable = false))
            if (sets.isNotEmpty()) add(BrowseNode(SETS, "Sets", playable = false, browsable = true))
            if (tags.isNotEmpty()) add(BrowseNode(TAGS, "Tags", playable = false, browsable = true))
        }
        SETS -> if (notice == null) allPrayers() + sets.map { (id, n) -> BrowseNode("set:$id", n, playable = true, browsable = false) } else null
        TAGS -> if (notice == null) tags.map { (id, n) -> BrowseNode("tag:$id", n, playable = true, browsable = false) } else null
        else -> null
    }

    /** Auto may show only the folders, so "All prayers" also lives at the top of Sets. */
    private fun allPrayers() = listOf(BrowseNode("all", "All prayers", playable = true, browsable = false))

    fun resolve(mediaId: String): PlayRequest? = when {
        mediaId.startsWith(NOTICE) -> PlayRequest.Notice(mediaId.removePrefix(NOTICE))
        notice != null -> null
        mediaId == "all" -> PlayRequest.Pray(Source.All, false)
        mediaId == "shuffle" -> PlayRequest.Pray(Source.All, true)
        mediaId == "reading" -> PlayRequest.Pray(Source.TodaysReading, false)
        mediaId.startsWith("set:") -> mediaId.removePrefix("set:").takeIf { id -> sets.any { it.first == id } }
            ?.let { PlayRequest.Pray(Source.InSet(it), false) }
        mediaId.startsWith("tag:") -> mediaId.removePrefix("tag:").takeIf { id -> tags.any { it.first == id } }
            ?.let { PlayRequest.Pray(Source.WithTag(it), false) }
        else -> null
    }
}
