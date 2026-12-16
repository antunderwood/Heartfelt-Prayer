package app.heartfelt

import android.content.Context
import app.heartfelt.engine.DeviceSettings
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

private const val PREFS = "heartfelt_device"
private const val ENTRY = "settings"

/** Per-device settings as last mirrored by the phone UI; defaults when never set. */
fun deviceSettings(context: Context): DeviceSettings =
    DeviceSettings.parse(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ENTRY, null))

/** Keep a change made in the car, so the phone can read it back the next time it opens. */
fun saveDeviceSettings(context: Context, settings: DeviceSettings) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ENTRY, settings.toJson()).apply()
}

/** Receives privacy and music choices from src/lib/devicesettings.ts. The service reads them at the start of each session. */
@CapacitorPlugin(name = "HeartfeltSettings")
class DeviceSettingsPlugin : Plugin() {
    @PluginMethod
    fun set(call: PluginCall) {
        val json = call.getString("json") ?: return call.reject("json required")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ENTRY, json).apply()
        call.resolve()
    }

    /** What the native side holds now, which includes anything changed from the car; json is null if never set. */
    @PluginMethod
    fun get(call: PluginCall) {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ENTRY, null)
        call.resolve(JSObject().put("json", json))
    }
}
