package com.taniku.app.data

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Enkripsi cadangan JSON dengan PBKDF2-SHA256 + AES-GCM. */
object BackupCrypto {
    const val FORMAT = 2
    private const val ITERATIONS = 210_000
    private const val MIN_ITERATIONS = 100_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BYTES = 16
    private const val KEY_BITS = 256

    fun isEncrypted(raw: String): Boolean = try {
        val outer = JSONObject(raw)
        outer.optInt("format") == FORMAT && outer.optBoolean("encrypted")
    } catch (e: Exception) {
        false
    }

    fun encrypt(plain: String, password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("app", "taniku")
            put("format", FORMAT)
            put("encrypted", true)
            put("kdf", "PBKDF2-SHA256")
            put("iterations", ITERATIONS)
            put("salt", b64(salt))
            put("iv", b64(iv))
            put("cipher", "AES-GCM")
            put("payload", b64(encrypted))
        }.toString(2)
    }

    fun decrypt(raw: String, password: String): String {
        if (password.isBlank()) throw BackupException("Cadangan terkunci. Masukkan kata sandi.")
        val outer = try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw BackupException("File cadangan tidak valid")
        }
        if (outer.optString("app") != "taniku" || outer.optInt("format") != FORMAT) {
            throw BackupException("Format cadangan tidak didukung")
        }
        if (
            !outer.optBoolean("encrypted") ||
            outer.optString("kdf") != "PBKDF2-SHA256" ||
            outer.optString("cipher") != "AES-GCM"
        ) {
            throw BackupException("Algoritma enkripsi cadangan tidak didukung")
        }

        val iterations = outer.optInt("iterations", ITERATIONS)
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw BackupException("Parameter keamanan cadangan tidak valid")
        }

        try {
            val salt = Base64.decode(outer.getString("salt"), Base64.NO_WRAP)
            val iv = Base64.decode(outer.getString("iv"), Base64.NO_WRAP)
            val payload = Base64.decode(outer.getString("payload"), Base64.NO_WRAP)
            if (
                salt.size != SALT_BYTES ||
                iv.size != IV_BYTES ||
                payload.size < GCM_TAG_BYTES
            ) {
                throw BackupException("File cadangan tidak valid")
            }

            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return String(cipher.doFinal(payload), Charsets.UTF_8)
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupException("Kata sandi cadangan salah atau file rusak")
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val passwordChars = password.toCharArray()
        val spec = PBEKeySpec(passwordChars, salt, iterations, KEY_BITS)
        try {
            val encodedKey = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
            return try {
                SecretKeySpec(encodedKey, "AES")
            } finally {
                encodedKey.fill(0)
            }
        } finally {
            spec.clearPassword()
            passwordChars.fill('\u0000')
        }
    }

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
