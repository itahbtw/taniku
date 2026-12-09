package com.taniku.app.data

import android.util.Base64
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupCryptoTest {

    @Test
    fun encryptDecryptRoundTrip() {
        val plain = """{"app":"taniku","data":{"lahan":[]}}"""
        val encrypted = BackupCrypto.encrypt(plain, "kata-sandi-uji")

        assertEquals(true, BackupCrypto.isEncrypted(encrypted))
        assertEquals(plain, BackupCrypto.decrypt(encrypted, "kata-sandi-uji"))
    }

    @Test
    fun rejectsIterationsOutsideSafeRange() {
        val tooFew = encryptedEnvelope(iterations = 99_999)
        val tooMany = encryptedEnvelope(iterations = 1_000_001)

        assertThrows(BackupException::class.java) {
            BackupCrypto.decrypt(tooFew, "kata-sandi-uji")
        }
        assertThrows(BackupException::class.java) {
            BackupCrypto.decrypt(tooMany, "kata-sandi-uji")
        }
    }

    @Test
    fun rejectsUnsupportedEncryptionAlgorithms() {
        val unsupportedKdf = encryptedEnvelope(kdf = "PBKDF2-SHA1")
        val unsupportedCipher = encryptedEnvelope(cipher = "AES-CBC")

        assertThrows(BackupException::class.java) {
            BackupCrypto.decrypt(unsupportedKdf, "kata-sandi-uji")
        }
        assertThrows(BackupException::class.java) {
            BackupCrypto.decrypt(unsupportedCipher, "kata-sandi-uji")
        }
    }

    @Test
    fun rejectsInvalidSaltAndNonceLengths() {
        val shortSalt = encryptedEnvelope(salt = ByteArray(15))
        val shortIv = encryptedEnvelope(iv = ByteArray(11))

        assertThrows(BackupException::class.java) {
            BackupCrypto.decrypt(shortSalt, "kata-sandi-uji")
        }
        assertThrows(BackupException::class.java) {
            BackupCrypto.decrypt(shortIv, "kata-sandi-uji")
        }
    }

    private fun encryptedEnvelope(
        iterations: Int = 210_000,
        kdf: String = "PBKDF2-SHA256",
        cipher: String = "AES-GCM",
        salt: ByteArray = ByteArray(16),
        iv: ByteArray = ByteArray(12),
        payload: ByteArray = ByteArray(16),
    ): String = JSONObject().apply {
        put("app", "taniku")
        put("format", BackupCrypto.FORMAT)
        put("encrypted", true)
        put("kdf", kdf)
        put("iterations", iterations)
        put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
        put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
        put("cipher", cipher)
        put("payload", Base64.encodeToString(payload, Base64.NO_WRAP))
    }.toString()
}
