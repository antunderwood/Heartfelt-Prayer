package app.heartfelt

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Holds the Account key only as AES-GCM ciphertext under a non-exportable Keystore key (no biometric gate). */
object KeyVault {
    private const val ALIAS = "heartfelt_account_key"
    private const val PREFS = "heartfelt_keyvault"
    private const val ENTRY = "wrapped"

    private fun wrappingKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    fun store(context: Context, raw: ByteArray) {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, wrappingKey()) }
        val blob = c.iv + c.doFinal(raw) // 12-byte IV, then ciphertext+tag
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(ENTRY, Base64.encodeToString(blob, Base64.NO_WRAP)).apply()
    }

    /** For the Auto service (ticket #7). Null when nothing is stored. */
    fun load(context: Context): ByteArray? {
        val s = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ENTRY, null) ?: return null
        val blob = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(128, blob, 0, 12)) }
        return c.doFinal(blob, 12, blob.size - 12)
    }

    fun wipe(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
    }
}

@CapacitorPlugin(name = "HeartfeltKeystore")
class KeystorePlugin : Plugin() {
    @PluginMethod
    fun store(call: PluginCall) {
        val key = call.getString("key") ?: return call.reject("key required")
        runCatching { KeyVault.store(context, Base64.decode(key, Base64.DEFAULT)) }
            .onSuccess { call.resolve() }.onFailure { call.reject(it.message) }
    }

    @PluginMethod
    fun wipe(call: PluginCall) {
        runCatching { KeyVault.wipe(context) }
            .onSuccess { call.resolve() }.onFailure { call.reject(it.message) }
    }
}
