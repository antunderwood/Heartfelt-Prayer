package app.heartfelt.engine

import kotlin.random.Random

/** Android's TextToSpeech rejects input over ~4000 chars; stay well under. */
const val MAX_UTTERANCE_CHARS = 3000

const val NOTICE_UNREADABLE = "A prayer could not be read and was skipped."
const val NOTICE_NO_READING = "Today's reading is not available."
const val NOTICE_NOTHING_TO_PRAY = "There are no prayers to pray."

/** Silence after each unit while playing. */
const val UNIT_PAUSE_MILLIS = 30_000L

/**
 * Turns cached ciphertext plus settings into a [SpokenSession]. Pure Kotlin, no Android types;
 * decryption is injected so it is testable on a plain JVM. Content is decrypted lazily, one unit
 * at a time, as the session reaches it.
 */
class SpokenSessionEngine(private val decryptor: PrayerDecryptor, private val random: Random = Random.Default) {

    fun open(cache: SessionCache, source: Source, settings: SessionSettings): SpokenSession {
        var units: List<() -> List<SessionItem>> = when (source) {
            Source.TodaysReading, is Source.ReadingPart -> readingUnits(cache, source)
            else -> prayerUnits(cache, source)
        }
        // Shuffle a pass without repeats; reading is a fixed order.
        if (settings.shuffle && !source.isReading) units = units.shuffled(random)
        return SpokenSession(units, settings)
    }

    private fun prayerUnits(cache: SessionCache, source: Source): List<() -> List<SessionItem>> {
        val prayable = cache.prayers.filter { !it.answered && !it.archived }
        val ordered: List<CachedPrayer> = when (source) {
            Source.All -> prayable.sortedBy { it.position }
            is Source.InSet -> {
                val byId = prayable.associateBy { it.id }
                cache.setPrayers.filter { it.setId == source.setId }.sortedBy { it.position }
                    .mapNotNull { byId[it.prayerId] }
            }
            is Source.WithTag -> {
                val tagged = cache.prayerTags.filter { it.tagId == source.tagId }.map { it.prayerId }.toSet()
                prayable.filter { it.id in tagged }.sortedBy { it.position }
            }
            Source.TodaysReading, is Source.ReadingPart -> error("unreachable")
        }
        if (ordered.isEmpty()) return listOf { listOf(SessionItem.Speak(NOTICE_NOTHING_TO_PRAY, SpeechKind.Notice)) }
        return ordered.map { p -> { prayerItems(p) } }
    }

    private fun prayerItems(p: CachedPrayer): List<SessionItem> = try {
        val text = decryptor.decrypt(p.wrappedDek, p.ciphertext)
        val title = text.title.trim().ifEmpty { if (text.body.isBlank()) "Untitled prayer" else "" }
        buildList {
            if (title.isNotEmpty()) add(SessionItem.Speak(title, SpeechKind.Title))
            splitForSpeech(text.body).forEach { add(SessionItem.Speak(it, SpeechKind.Body)) }
        }
    } catch (e: Exception) {
        listOf(SessionItem.Speak(NOTICE_UNREADABLE, SpeechKind.Notice))
    }

    private fun readingUnits(cache: SessionCache, source: Source): List<() -> List<SessionItem>> {
        val daily = cache.dailyReading
        val units = mutableListOf<List<SessionItem>>()
        val part = (source as? Source.ReadingPart)?.key
        if (part == null) {
            // the whole reading follows the person's Settings choices
            val mode = dailyReadingMode(cache.readingPrefs)
            if (mode != ReadingMode.Full) daily?.verseOfDay?.let { units += readingItems("Verse of the day", it) }
            if (mode != ReadingMode.Verse) {
                ordered(daily).filter { cache.readingPrefs[it.type] != false }.forEach { units += readingItems(sectionLabel(it.type), it) }
            }
        } else {
            // a part picked in the car is wanted whatever Settings hide
            if (part == "verse") daily?.verseOfDay?.let { units += readingItems("Verse of the day", it) }
            else ordered(daily).filter { part == "lectionary" || it.type == part }.forEach { units += readingItems(sectionLabel(it.type), it) }
        }
        if (units.isEmpty()) units += listOf(listOf(SessionItem.Speak(NOTICE_NO_READING, SpeechKind.Notice)))
        return units.map { items -> { items } }
    }

    private fun readingItems(label: String, r: ReadingSection): List<SessionItem> = buildList {
        add(SessionItem.Speak("$label. ${r.citation}", SpeechKind.Title))
        splitForSpeech(r.verses.joinToString(" ") { it.t.trim() }).forEach { add(SessionItem.Speak(it, SpeechKind.Reading)) }
    }
}

/**
 * A cursor over a prayer session. [next] and [previous] return the speech items for one unit
 * (one prayer, or one reading), each ending with a pause before the next.
 */
class SpokenSession internal constructor(
    private val units: List<() -> List<SessionItem>>,
    private val settings: SessionSettings,
) {
    private var index = -1
    val size: Int get() = units.size

    /** The next unit, or null once the session is finished. */
    fun next(): List<SessionItem>? {
        if (index >= units.size) return null
        index++
        return if (index >= units.size) null else render(index)
    }

    /** The previous unit; at the start, repeats the first unit. Null only for an empty session. */
    fun previous(): List<SessionItem>? {
        if (units.isEmpty()) return null
        index = (index - 1).coerceIn(0, units.size - 1)
        return render(index)
    }

    private fun render(i: Int): List<SessionItem> {
        var items = units[i]()
        if (settings.titlesOnly) items = items.filterNot { it is SessionItem.Speak && it.kind == SpeechKind.Body }
        val trailer: SessionItem? = when {
            // the last prayer waits out its pause too; a lone notice has nothing to wait for
            items.any { it is SessionItem.Speak && it.kind != SpeechKind.Notice } -> SessionItem.Pause(UNIT_PAUSE_MILLIS)
            else -> null
        }
        return if (trailer == null) items else items + trailer
    }
}

/** Split text into chunks of at most [MAX_UTTERANCE_CHARS], preferring sentence then word boundaries. */
fun splitForSpeech(text: String, max: Int = MAX_UTTERANCE_CHARS): List<String> {
    val rest = text.trim()
    if (rest.isEmpty()) return emptyList()
    val out = mutableListOf<String>()
    var start = 0
    while (start < rest.length) {
        if (rest.length - start <= max) { out += rest.substring(start); break }
        var end = start + max
        if (Character.isHighSurrogate(rest[end - 1])) end-- // keep surrogate pairs whole
        val window = rest.substring(start, end)
        val sentenceEnd = window.indexOfLast { it == '.' || it == '!' || it == '?' }
            .takeIf { it >= 0 && it + 1 < window.length && window[it + 1].isWhitespace() }
        val cut = when {
            sentenceEnd != null && sentenceEnd > max / 2 -> start + sentenceEnd + 1
            window.indexOfLast { it.isWhitespace() }.let { it > max / 2 } -> start + window.indexOfLast { it.isWhitespace() }
            else -> end
        }
        out += rest.substring(start, cut).trim()
        start = cut
        while (start < rest.length && rest[start].isWhitespace()) start++
    }
    return out.filter { it.isNotEmpty() }
}

// ---- Today's reading preferences: mirrors src/lib/prefs.ts ----

enum class ReadingMode { Verse, Full, Both }

/** Both parts default on; if neither is on, fall back to the fuller reading (as the web does). */
fun dailyReadingMode(prefs: Map<String, Boolean>): ReadingMode {
    val verse = prefs["showVerseOfDay"] != false
    val full = prefs["showLectionary"] != false
    return when {
        verse && full -> ReadingMode.Both
        verse -> ReadingMode.Verse
        else -> ReadingMode.Full
    }
}

/** The day's lectionary sections in reading order. */
fun ordered(daily: DailyReading?): List<ReadingSection> =
    daily?.readings.orEmpty().sortedBy { SECTION_ORDER.indexOf(it.type).let { i -> if (i < 0) 99 else i } }

private val SECTION_ORDER = listOf(
    "first", "old_testament", "psalm", "morning_psalm", "evening_psalm", "second", "new_testament", "gospel",
)

fun sectionLabel(type: String): String = when (type) {
    "first" -> "First Reading"
    "old_testament" -> "Old Testament"
    "psalm" -> "Psalm"
    "morning_psalm" -> "Morning Psalm"
    "evening_psalm" -> "Evening Psalm"
    "second" -> "Second Reading"
    "new_testament" -> "New Testament"
    "gospel" -> "Gospel"
    else -> type.replace('_', ' ').split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}
