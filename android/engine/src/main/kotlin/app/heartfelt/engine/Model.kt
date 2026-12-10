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
)

sealed interface Source {
    data object All : Source
    data class InSet(val setId: String) : Source
    data class WithTag(val tagId: String) : Source
    data object TodaysReading : Source
}

enum class Pacing { Timed, Manual }

data class SessionSettings(
    val pacing: Pacing = Pacing.Timed,
    val titlesOnly: Boolean = false,
    val shuffle: Boolean = false,
)

enum class SpeechKind { Title, Body, Reading, Notice }

sealed interface SessionItem {
    data class Speak(val text: String, val kind: SpeechKind) : SessionItem
    /** Silence before the next unit (Timed pacing). */
    data class Pause(val millis: Long) : SessionItem
    /** Stop and wait for next or previous (Manual pacing). */
    data object AwaitAdvance : SessionItem
}
