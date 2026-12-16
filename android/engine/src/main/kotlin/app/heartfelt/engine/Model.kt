package app.heartfelt.engine

/** Decrypted prayer text. The engine never sees keys; it is handed a [PrayerDecryptor]. */
data class PrayerText(val title: String, val body: String)

/** Throws on a tampered, corrupt or wrong-key record. */
fun interface PrayerDecryptor {
    fun decrypt(wrappedDek: String, ciphertext: String): PrayerText
}

/** One cached prayer row. Content stays ciphertext until the moment it is spoken. */
data class CachedPrayer(
    val id: String,
    val wrappedDek: String,
    val ciphertext: String,
    val position: Int,
    val answered: Boolean,
    val archived: Boolean,
)

/** A Tag or Set as cached: its name is still ciphertext. [position] is 0 for tags. */
data class CachedName(val id: String, val nameCt: String, val position: Int = 0)

/** Throws on a tampered, corrupt or wrong-key name. */
fun interface NameDecryptor {
    fun decryptName(nameCt: String): String
}

data class TagLink(val prayerId: String, val tagId: String)
data class SetLink(val setId: String, val prayerId: String, val position: Int)

/** A verse. */
data class Verse(val v: String, val t: String)

/** Mirrors the shape returned by /api/reading. */
data class ReadingSection(val type: String, val citation: String, val verses: List<Verse>)

/** Verse of the day and the day's lectionary readings, as cached. Either part can be missing. */
data class DailyReading(val verseOfDay: ReadingSection?, val readings: List<ReadingSection>?)

/** Everything the engine reads from the phone's ciphertext cache. */
data class SessionCache(
    val prayers: List<CachedPrayer> = emptyList(),
    val prayerTags: List<TagLink> = emptyList(),
    val setPrayers: List<SetLink> = emptyList(),
    /** Reading section prefs, as on the web: type to enabled, missing means enabled. */
    val readingPrefs: Map<String, Boolean> = emptyMap(),
    val dailyReading: DailyReading? = null,
    /** Date (yyyy-MM-dd, as the web sent it) that [dailyReading] belongs to. */
    val readingDate: String? = null,
    val tags: List<CachedName> = emptyList(),
    val sets: List<CachedName> = emptyList(),
    /** Epoch millis the phone last refreshed this cache; null when built by hand. */
    val syncedAt: Long? = null,
)

sealed interface Source {
    data object All : Source
    data class InSet(val setId: String) : Source
    data class WithTag(val tagId: String) : Source
    data object TodaysReading : Source
    /** One part of today's reading chosen by hand: "verse", "lectionary" (all Bible readings) or one section type such as "psalm". */
    data class ReadingPart(val key: String) : Source
}

val Source.isReading: Boolean get() = this is Source.TodaysReading || this is Source.ReadingPart

data class SessionSettings(
    val titlesOnly: Boolean = false,
    val shuffle: Boolean = false,
)

enum class SpeechKind { Title, Body, Reading, Notice }

sealed interface SessionItem {
    data class Speak(val text: String, val kind: SpeechKind) : SessionItem
    /** Silence before the next unit. */
    data class Pause(val millis: Long) : SessionItem
}
