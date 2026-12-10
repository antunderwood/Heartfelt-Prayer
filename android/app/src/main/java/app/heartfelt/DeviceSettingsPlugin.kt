package app.heartfelt

import android.content.Context
import app.heartfelt.engine.DeviceSettings
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

private const val PREFS = "heartfelt_device"
private const val ENTRY = "settings"

/** Per-device settings as last mirrored by the phone UI; defaults when never set. */
fun deviceSettings(context: Context): DeviceSettings =
    DeviceSettings.parse(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ENTRY, null))

/** Receives pacing, privacy and music choices from src/lib/devicesettings.ts. The service reads them at the start of each session. */
@CapacitorPlugin(name = "HeartfeltSettings")
class DeviceSettingsPlugin : Plugin() {
    @PluginMethod
    fun set(call: PluginCall) {
        val json = call.getString("json") ?: return call.reject("json required")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ENTRY, json).apply()
        call.resolve()
    }
}
