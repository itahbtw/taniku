package com.taniku.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.taniku.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean


// ============ CADANGAN & PEMULIHAN DATA ============

/** Ekspor CSV per entitas (lahan/aktivitas/panen/saprotan) dari data lokal. */
fun TanikuRepository.exportCsv(kind: String): String = buildCsv(data, kind)

/** Menyusun file cadangan JSON dari state akun yang sedang aktif. */
fun TanikuRepository.exportBackup(password: String = ""): String {
    val plain = JSONObject().apply {
        put("app", "taniku")
        put("format", 1)
        put("exportedAt", System.currentTimeMillis())
        put("versionName", BuildConfig.VERSION_NAME)
        put("accountEmail", auth?.email ?: "")
        put("data", data.deepCopy())
        put("meta", meta.deepCopy())
        put("base", JSONObject().apply {
            put("version", base.version)
            put("data", base.data.deepCopy())
            put("meta", base.meta.deepCopy())
        })
    }.toString(2)
    return if (password.isBlank()) plain else BackupCrypto.encrypt(plain, password)
}

private fun TanikuRepository.readBackupJson(raw: String, password: String): JSONObject {
    if (BackupCrypto.isEncrypted(raw)) {
        return try {
            JSONObject(BackupCrypto.decrypt(raw, password))
        } catch (e: Exception) {
            throw BackupException(e.message ?: "Cadangan tidak bisa dibuka")
        }
    }
    return try {
        JSONObject(raw)
    } catch (e: Exception) {
        throw BackupException("File cadangan tidak valid")
    }
}

/** Membaca ringkasan cadangan tanpa mengubah data apa pun. */

/** Membaca ringkasan cadangan tanpa mengubah data apa pun. */
fun TanikuRepository.inspectBackup(raw: String, password: String = ""): BackupPreview {
    val json = readBackupJson(raw, password)
    if (json.optString("app") != "taniku") throw BackupException("File ini bukan cadangan Taniku")
    val payload = json.optJSONObject("data") ?: throw BackupException("File cadangan tidak berisi data")
    val normalized = normalizeDataShape(payload)
    return BackupPreview(
        exportedAt = json.optLong("exportedAt"),
        accountEmail = json.optString("accountEmail"),
        versionName = json.optString("versionName"),
        lahan = normalized.optJSONArray(Collections.LAHAN)?.length() ?: 0,
        musim = normalized.optJSONArray(Collections.MUSIM)?.length() ?: 0,
        aktivitas = normalized.optJSONArray(Collections.AKTIVITAS)?.length() ?: 0,
        panen = normalized.optJSONArray(Collections.PANEN)?.length() ?: 0,
    )
}

/**
 * Mengganti data akun aktif dengan isi cadangan. Metadata sinkron ikut
 * dipulihkan agar perubahan yang belum terkirim tetap terdeteksi.
 * Mengembalikan pesan error, atau null bila berhasil.
 */

/**
 * Mengganti data akun aktif dengan isi cadangan. Metadata sinkron ikut
 * dipulihkan agar perubahan yang belum terkirim tetap terdeteksi.
 * Mengembalikan pesan error, atau null bila berhasil.
 */
fun TanikuRepository.importBackup(raw: String, password: String = ""): String? {
    try {
        inspectBackup(raw, password)
    } catch (e: BackupException) {
        return e.message
    }
    val json = try {
        readBackupJson(raw, password)
    } catch (e: Exception) {
        return e.message ?: "File cadangan tidak valid"
    }
    // Cadangan milik akun lain tidak boleh menyatu ke akun ini.
    val backupEmail = json.optString("accountEmail").trim()
    val currentEmail = auth?.email?.trim().orEmpty()
    if (backupEmail.isNotBlank() && currentEmail.isBlank()) {
        return "Cadangan ini milik akun $backupEmail. Masuk dengan akun tersebut dulu untuk memulihkannya."
    }
    if (backupEmail.isNotBlank() && currentEmail.isNotBlank() &&
        !backupEmail.equals(currentEmail, ignoreCase = true)
    ) {
        return "Cadangan ini milik akun lain ($backupEmail), bukan akun yang sedang aktif ($currentEmail)."
    }
    val normalized = normalizeDataShape(json.optJSONObject("data"))
    val importedMeta = json.optJSONObject("meta")?.deepCopy() ?: JSONObject()

    // ID hilang/duplikat pada file lama diperbaiki agar tidak bentrok
    // (kunci LazyColumn dan metadata sync mengandalkan ID unik).
    Collections.ALL.forEach { key ->
        val rows = normalized.optJSONArray(key)?.objects() ?: return@forEach
        var maxId = rows.maxOf { it.idOf() }
        val seen = mutableSetOf<Long>()
        rows.forEach { row ->
            val id = row.idOf()
            if (id == 0L || !seen.add(id)) {
                maxId += 1
                row.put("id", maxId)
                seen.add(maxId)
            }
        }
    }

    // Lengkapi metadata yang tidak ada di file lama.
    Collections.ALL.forEach { key ->
        normalized.optJSONArray(key)?.objects()?.forEach { row ->
            val uid = uidOf(key, row.idOf())
            if (importedMeta.optJSONObject(uid) == null) {
                val timestamp = serverNow()
                val fields = JSONObject()
                row.keys().asSequence().forEach { field ->
                    if (field != "id") fields.put(field, timestamp)
                }
                importedMeta.put(uid, JSONObject().apply {
                    put("u", timestamp)
                    put("d", 0)
                    put("f", fields)
                })
            }
        }
    }

    val baseJson = json.optJSONObject("base")
    data = normalized
    meta = importedMeta
    savedData = data.deepCopy()
    base = if (baseJson != null) {
        BaseState(
            version = baseJson.optInt("version", 0),
            data = baseJson.optJSONObject("data") ?: emptyData(),
            meta = baseJson.optJSONObject("meta") ?: JSONObject(),
        )
    } else {
        BaseState()
    }
    syncGeneration++
    persistData()
    persistMeta()
    persistBase()
    persistSnapshot()
    scheduleSync()
    bump()
    return null
}

// ============ UPDATE APLIKASI ============
