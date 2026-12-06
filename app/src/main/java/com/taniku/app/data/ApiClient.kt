package com.taniku.app.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Sesi akun yang tersimpan di perangkat. */
data class Auth(
    val token: String = "",
    val refreshToken: String = "",
    val userId: Long = 0,
    val email: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("token", token)
        put("refreshToken", refreshToken)
        put("userId", userId)
        put("email", email)
    }

    companion object {
        fun fromJson(raw: String?): Auth? {
            if (raw.isNullOrBlank()) return null
            return try {
                val json = JSONObject(raw)
                val token = json.optString("token")
                val userId = json.optLong("userId", 0)
                if (token.isEmpty() || userId == 0L) null
                else Auth(token, json.optString("refreshToken"), userId, json.optString("email"))
            } catch (e: Exception) {
                null
            }
        }
    }
}

class ApiException(message: String, val code: String?, val status: Int) : Exception(message)

/**
 * Klien REST Taniku. Sinkron (dipanggil dari Dispatchers.IO), dengan
 * refresh token otomatis sekali saat server membalas UNAUTHORIZED.
 */
class ApiClient(
    private val baseUrl: String,
    private val authProvider: () -> Auth?,
    private val authUpdater: (Auth) -> Unit,
    private val onServerTime: (Long) -> Unit,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        // Batas total satu request agar UI tidak menggantung saat jaringan
        // setengah terhubung (mis. host yang tidak merespons).
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val refreshLock = Any()

    fun request(
        path: String,
        payload: JSONObject? = null,
        method: String? = null,
        skipRefresh: Boolean = false,
    ): JSONObject {
        val useMethod = method ?: if (payload != null) "POST" else "GET"
        val builder = Request.Builder().url(baseUrl.trimEnd('/') + path)
        val auth = authProvider()
        if (auth != null && auth.token.isNotEmpty()) {
            // InfinityFree membuang header Authorization, jadi pakai header custom.
            builder.header("X-Taniku-Token", auth.token)
            builder.header("Authorization", "Bearer ${auth.token}")
        }
        if (payload != null) {
            builder.method(useMethod, payload.toString().toRequestBody(mediaType))
        } else {
            builder.method(useMethod, null)
        }

        val response = try {
            client.newCall(builder.build()).execute()
        } catch (e: Exception) {
            throw ApiException("Tidak dapat terhubung ke server", null, 0)
        }

        response.use { res ->
            val body = res.body?.string().orEmpty()
            val contentType = res.header("Content-Type").orEmpty()
            if (!contentType.contains("json", ignoreCase = true)) {
                throw ApiException("Respons server tidak valid", "INVALID_RESPONSE", res.code)
            }
            val json = try {
                JSONObject(body)
            } catch (e: Exception) {
                throw ApiException("Respons server tidak valid", "INVALID_RESPONSE", res.code)
            }
            applyServerTime(json)
            if (!res.isSuccessful || json.optBoolean("ok", true).not()) {
                val code = if (json.has("code")) json.optString("code") else null
                if (code == "UNAUTHORIZED" && !skipRefresh && auth != null) {
                    if (refreshSession()) return request(path, payload, useMethod, skipRefresh = true)
                }
                throw ApiException(
                    json.optString("message", "Permintaan gagal (${res.code})"),
                    code,
                    res.code,
                )
            }
            return json
        }
    }

    private fun refreshSession(): Boolean = synchronized(refreshLock) {
        val current = authProvider() ?: return false
        if (current.refreshToken.isEmpty()) return false
        return try {
            val response = request(
                "/auth.php",
                JSONObject().put("action", "refresh").put("refreshToken", current.refreshToken),
                "POST",
                skipRefresh = true,
            )
            val newToken = response.optString("token")
            if (newToken.isEmpty()) {
                false
            } else {
                authUpdater(
                    current.copy(
                        token = newToken,
                        refreshToken = response.optString("refreshToken", current.refreshToken),
                    ),
                )
                true
            }
        } catch (e: ApiException) {
            false
        }
    }

    private fun applyServerTime(json: JSONObject) {
        if (!json.has("serverTime")) return
        val serverSeconds = json.optDouble("serverTime", Double.NaN)
        if (serverSeconds.isFinite()) onServerTime(serverSeconds.toLong())
    }

    /** GET teks biasa (mis. version.json) memakai klien yang sama. */
    fun getText(url: String): Pair<String, String> {
        val response = try {
            client.newCall(Request.Builder().url(url).get().build()).execute()
        } catch (e: Exception) {
            throw ApiException("Tidak dapat terhubung ke server", null, 0)
        }
        response.use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw ApiException("Permintaan gagal (${res.code})", null, res.code)
            return body to res.header("Content-Type").orEmpty()
        }
    }
}
