package app.heartfelt

import android.os.Bundle
import com.getcapacitor.BridgeActivity

class MainActivity : BridgeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        registerPlugin(KeystorePlugin::class.java) // plugins must register before super.onCreate
        registerPlugin(CachePlugin::class.java)
        registerPlugin(DeviceSettingsPlugin::class.java)
        super.onCreate(savedInstanceState)
    }
}
