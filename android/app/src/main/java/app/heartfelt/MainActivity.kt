package app.heartfelt

import android.os.Bundle
import com.getcapacitor.BridgeActivity

class MainActivity : BridgeActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        registerPlugin(KeystorePlugin::class.java) // must precede super.onCreate
        super.onCreate(savedInstanceState)
    }
}
