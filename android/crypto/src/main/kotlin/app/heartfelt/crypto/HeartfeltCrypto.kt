package app.heartfelt.crypto

import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Kotlin port of the decrypt side of src/lib/crypto.ts. Only javax.crypto primitives
 * (HmacSHA256, AES/GCM/NoPadding) are used, so it runs on Android (API 26+) and the JVM.
 *
 * PBKDF2 and HKDF are hand-rolled on top of HMAC on purpose: the provider-level
 * "PBKDF2WithHmacSHA256" has varied in how it encodes the password across Android versions.
 */
object HeartfeltCrypto {
    const val IV_BYTES = 12
    private const val TAG_BITS = 128

    data class DerivedKeys(val encKey: ByteArray, val authKeyB64: String)
    data class PrayerContent(val title: String, val body: String, val answeredNote: String?)

    private fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        parts.forEach { mac.update(it) }
        return mac.doFinal()
    }

    /** PBKDF2-HMAC-SHA256, single 32-byte block (dkLen = hLen), RFC 8018. */
    fun pbkdf2Sha256(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        mac.update(salt)
        mac.update(byteArrayOf(0, 0, 0, 1))
        var u = mac.doFinal()
        val t = u.copyOf()
        for (i in 1 until iterations) {
            u = mac.doFinal(u)
            for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
        }
        return t
    }

    /** HKDF-SHA256 (RFC 5869) expand to 32 bytes. An empty salt means HashLen zero bytes. */
    fun hkdf(ikm: ByteArray, salt: ByteArray, info: String): ByteArray {
        val prk = hmac(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
        return hmac(prk, info.toByteArray(Charsets.UTF_8), byteArrayOf(1)) // T(1) covers 32 bytes
    }

    private fun split(ikm: ByteArray, salt: ByteArray) =
        DerivedKeys(hkdf(ikm, salt, "enc"), b64(hkdf(ikm, salt, "auth")))

    /** Password path: PBKDF2(600k) then HKDF with empty salt. Mirrors deriveKeys(). */
    fun deriveKeys(password: String, kdfSaltB64: String, iterations: Int): DerivedKeys {
        val master = pbkdf2Sha256(utf8Strict(password), unb64(kdfSaltB64), iterations)
        return split(master, ByteArray(0))
    }

    /** Recovery path. Mirrors deriveRecoveryKeys(): trim, lowercase, collapse whitespace. */
    fun deriveRecoveryKeys(phrase: String, recoverySaltB64: String): DerivedKeys {
        val normalised = phrase.trim().lowercase().split(Regex("\\s+")).joinToString(" ")
        return split(normalised.toByteArray(Charsets.UTF_8), unb64(recoverySaltB64))
    }

    /** Blob layout is iv(12) || ciphertext||tag, base64. Throws on auth failure. */
    fun decryptBytes(key: ByteArray, blobB64: String): ByteArray {
        val blob = unb64(blobB64)
        require(blob.size > IV_BYTES) { "blob too short" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, blob, 0, IV_BYTES))
        return cipher.doFinal(blob, IV_BYTES, blob.size - IV_BYTES)
    }

    fun unwrapAccountKey(encKey: ByteArray, wrappedB64: String): ByteArray = decryptBytes(encKey, wrappedB64)

    fun decryptContent(accountKey: ByteArray, wrappedDekB64: String, ciphertextB64: String): PrayerContent {
        val dek = decryptBytes(accountKey, wrappedDekB64)
        val json = JSONObject(utf8Strict(decryptBytes(dek, ciphertextB64)))
        return PrayerContent(
            title = json.getString("title"),
            body = json.getString("body"),
            answeredNote = if (json.isNull("answeredNote")) null else json.optString("answeredNote")
        )
    }

    fun decryptName(accountKey: ByteArray, blobB64: String): String = utf8Strict(decryptBytes(accountKey, blobB64))

    private fun utf8Strict(s: String): ByteArray = s.toByteArray(Charsets.UTF_8)

    private fun utf8Strict(b: ByteArray): String =
        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString()

    fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)
    fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
}
