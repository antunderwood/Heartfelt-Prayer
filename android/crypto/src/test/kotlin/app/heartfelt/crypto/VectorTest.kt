package app.heartfelt.crypto

import org.json.JSONArray
import org.json.JSONObject
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class VectorTest {
    private val v = JSONObject(javaClass.getResource("/vectors.json")!!.readText())
    private val C = HeartfeltCrypto
    private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }

    @Test fun passwordPathDerivesAuthKeyAndUnwrapsAccountKey() {
        for (c in v.getJSONArray("passwordCases").objs()) {
            val k = C.deriveKeys(c.getString("password"), c.getString("kdfSaltB64"), c.getInt("iterations"))
            assertEquals(c.getString("expectedAuthKeyB64"), k.authKeyB64, c.getString("label"))
            val ak = C.unwrapAccountKey(k.encKey, c.getString("wrappedAccountKeyB64"))
            assertEquals(c.getString("expectedAccountKeyB64"), C.b64(ak), c.getString("label"))
        }
    }

    @Test fun recoveryPathNormalisesPhraseAndUnwraps() {
        for (c in v.getJSONArray("recoveryCases").objs()) {
            val k = C.deriveRecoveryKeys(c.getString("phraseInput"), c.getString("recoverySaltB64"))
            assertEquals(c.getString("expectedAuthKeyB64"), k.authKeyB64)
            assertEquals(c.getString("expectedAccountKeyB64"), C.b64(C.unwrapAccountKey(k.encKey, c.getString("wrappedAccountKeyB64"))))
        }
    }

    @Test fun decryptsPrayers() {
        val ak = C.unb64(v.getString("accountKeyB64"))
        for (c in v.getJSONArray("prayerCases").objs()) {
            val got = C.decryptContent(ak, c.getString("wrappedDekB64"), c.getString("ciphertextB64"))
            val want = JSONObject(c.getString("expectedJson"))
            assertEquals(want.getString("title"), got.title)
            assertEquals(want.getString("body"), got.body)
            assertEquals(if (want.has("answeredNote") && !want.isNull("answeredNote")) want.getString("answeredNote") else null, got.answeredNote)
        }
    }

    @Test fun decryptsTagAndSetNames() {
        val ak = C.unb64(v.getString("accountKeyB64"))
        for (c in v.getJSONArray("nameCases").objs()) assertEquals(c.getString("expected"), C.decryptName(ak, c.getString("blobB64")))
    }

    @Test fun tamperedCiphertextAndWrongKeyAreRejected() {
        val ak = C.unb64(v.getString("accountKeyB64"))
        val dek = v.getString("tamperedWrappedDekB64")
        assertFailsWith<Exception> { C.decryptContent(ak, dek, v.getString("tamperedCiphertextB64")) }
        assertFailsWith<Exception> { C.decryptContent(ByteArray(32), dek, v.getJSONArray("prayerCases").getJSONObject(0).getString("ciphertextB64")) }
    }

    @Test fun handRolledPbkdf2MatchesJdkProvider() {
        val salt = ByteArray(16) { it.toByte() }
        val want = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec("pässwörd".toCharArray(), salt, 5000, 256)).encoded
        assertContentEquals(want, C.pbkdf2Sha256("pässwörd".toByteArray(), salt, 5000))
    }

    @Test fun hkdfOutputIs32Bytes() {
        // Correctness of HKDF is proven end to end by the web-generated vectors above.
        assertEquals(32, C.hkdf(ByteArray(22) { 0x0b }, ByteArray(0), "enc").size)
    }

    @Test fun nullAnsweredNoteIsNull() {
        val ak = C.unb64(v.getString("accountKeyB64"))
        val c = v.getJSONArray("prayerCases").getJSONObject(2)
        assertNull(C.decryptContent(ak, c.getString("wrappedDekB64"), c.getString("ciphertextB64")).answeredNote)
    }
}
