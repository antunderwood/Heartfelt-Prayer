package app.heartfelt

import android.content.Context
import app.heartfelt.engine.CacheStore
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import java.io.File

/** Where the ciphertext cache lives. Not backed up: it is re-created whenever the app opens online. */
fun cacheStore(context: Context) = CacheStore(File(context.noBackupFilesDir, "cache"))

/** Receives the encrypted payload from the web layer (src/lib/nativecache.ts). Ciphertext only. */
@CapacitorPlugin(name = "HeartfeltCache")
class CachePlugin : Plugin() {
    @PluginMethod
    fun save(call: PluginCall) {
        val json = call.getString("json") ?: return call.reject("json required")
        runCatching { cacheStore(context).save(json) }
            .onSuccess { call.resolve() }.onFailure { call.reject(it.message) }
    }

    @PluginMethod
    fun clear(call: PluginCall) {
        runCatching { cacheStore(context).clear() }
            .onSuccess { call.resolve() }.onFailure { call.reject(it.message) }
    }
}
