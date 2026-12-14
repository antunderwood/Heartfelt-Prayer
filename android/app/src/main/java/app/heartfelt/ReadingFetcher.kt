package app.heartfelt

import android.content.Context
import app.heartfelt.engine.CacheParser
import app.heartfelt.engine.DailyReading
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * Fetches today's reading straight from the site. The reading is public, so no key or login is needed.
 * The cache only holds a reading if the phone app was opened online today; in the car it is often stale.
 * Blocking: call from a background thread. Null on any failure.
 */
object ReadingFetcher {
    fun fetch(context: Context, date: String): DailyReading? = try {
        val base = JSONObject(context.assets.open("capacitor.config.json").bufferedReader().use { it.readText() })
            .getJSONObject("server").getString("url").trimEnd('/')
        val conn = URL("$base/api/reading?date=$date").openConnection() as HttpURLConnection
        conn.connectTimeout = 6000
        conn.readTimeout = 8000
        try {
            if (conn.responseCode == 200) CacheParser.parseReading(conn.inputStream.bufferedReader().use { it.readText() }) else null
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        android.util.Log.w("HeartfeltReading", "fetch failed", e)
        null
    }
}
