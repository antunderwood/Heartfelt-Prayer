package app.heartfelt.engine

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Reads the payload the web layer hands to the HeartfeltCache plugin (see src/lib/nativecache.ts). */
object CacheParser {
    /** Null when [json] is not a cache payload. */
    fun parse(json: String): SessionCache? = try {
        val o = JSONObject(json)
        val reading = o.optJSONObject("reading")
        SessionCache(
            prayers = o.objects("prayers").map {
                CachedPrayer(
                    id = it.getString("id"),
                    wrappedDek = it.getString("wrapped_dek"),
                    ciphertext = it.getString("ciphertext"),
                    position = it.getInt("position"),
                    answered = !it.isNull("answered_at"),
                    archived = it.optInt("archived", 0) != 0,
                )
            },
            prayerTags = o.objects("prayerTags").map { TagLink(it.getString("prayer_id"), it.getString("tag_id")) },
            setPrayers = o.objects("setPrayers").map { SetLink(it.getString("set_id"), it.getString("prayer_id"), it.getInt("position")) },
            readingPrefs = o.optJSONObject("readingPrefs")?.let { p -> p.keys().asSequence().associateWith { k -> p.getBoolean(k) } }.orEmpty(),
            dailyReading = reading?.let { daily(it) },
            readingDate = reading?.optString("date")?.takeIf { it.isNotEmpty() },
            tags = o.objects("tags").map { CachedName(it.getString("id"), it.getString("name_ct")) },
            sets = o.objects("sets").map { CachedName(it.getString("id"), it.getString("name_ct"), it.optInt("position", 0)) },
            syncedAt = if (o.has("syncedAt")) o.getLong("syncedAt") else null,
        )
    } catch (e: Exception) {
        null
    }

    /** The body of GET /api/reading (`{readings, verseOfDay}`), fetched fresh when the cache has no reading for today. Null if unreadable. */
    fun parseReading(json: String): DailyReading? = try { daily(JSONObject(json)) } catch (e: Exception) { null }

    private fun daily(o: JSONObject) = DailyReading(
        verseOfDay = o.optJSONObject("verseOfDay")?.section(),
        readings = o.optJSONArray("readings")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).section() } },
    )

    private fun JSONObject.objects(key: String): List<JSONObject> =
        optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()

    private fun JSONObject.section() = ReadingSection(
        type = getString("type"),
        citation = getString("citation"),
        verses = optJSONArray("verses")?.let { a -> (0 until a.length()).map { Verse(a.getJSONObject(it).getString("v"), a.getJSONObject(it).getString("t")) } }.orEmpty(),
    )
}

/** Today's reading from an earlier day is stale: drop it rather than speak yesterday's. */
fun SessionCache.forDate(today: String): SessionCache =
    if (readingDate == today) this else copy(dailyReading = null)

/** True when there is something to speak: a verse or at least one lectionary section. */
fun DailyReading?.hasContent(): Boolean = this != null && (verseOfDay != null || !readings.isNullOrEmpty())

/** The ciphertext cache on disk. Written by the phone UI, read by the Auto service with the app closed. */
class CacheStore(private val dir: File) {
    private val file get() = File(dir, "cache.json")

    /** Validates before replacing, so a bad payload never clobbers a good cache. */
    fun save(json: String) {
        requireNotNull(CacheParser.parse(json)) { "not a cache payload" }
        dir.mkdirs()
        val tmp = File(dir, "cache.json.tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(file)) { file.delete(); check(tmp.renameTo(file)) { "could not replace cache" } }
    }

    fun load(): SessionCache? = file.takeIf { it.exists() }?.let { CacheParser.parse(it.readText()) }

    fun clear() {
        file.delete()
        File(dir, "cache.json.tmp").delete()
    }
}
