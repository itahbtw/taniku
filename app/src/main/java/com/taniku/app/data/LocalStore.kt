package com.taniku.app.data

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * Penyimpanan key-value ala localStorage. Nilai JSON besar (data petani,
 * metadata sinkron, snapshot) disimpan sebagai file di penyimpanan internal
 * aplikasi agar tidak membebani SharedPreferences.
 */
class LocalStore(context: Context) {
    private val dir = File(context.filesDir, "taniku_store").apply { mkdirs() }
    private val legacyPrefs: SharedPreferences =
        context.getSharedPreferences("taniku_prefs", Context.MODE_PRIVATE)

    private fun fileFor(key: String): File =
        File(dir, key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")

    @Synchronized
    fun get(key: String): String? {
        val file = fileFor(key)
        return if (file.isFile) file.readText() else null
    }

    @Synchronized
    fun set(key: String, value: String) {
        val file = fileFor(key)
        val tmp = File(dir, file.name + ".tmp")
        tmp.writeText(value)
        if (!tmp.renameTo(file)) {
            file.writeText(value)
            tmp.delete()
        }
    }

    @Synchronized
    fun remove(key: String) {
        fileFor(key).delete()
    }

    /**
     * Impor data dari APK WebView lama: jembatan JS menyimpan semua key di
     * SharedPreferences "taniku_prefs" dengan prefix "web_". Nilai kosong
     * diabaikan karena artinya key sudah dihapus.
     */
    @Synchronized
    fun migrateLegacyPrefs(): Int {
        var count = 0
        val editor = legacyPrefs.edit()
        legacyPrefs.all.forEach { (rawKey, value) ->
            if (!rawKey.startsWith("web_")) return@forEach
            // Salinan legacy dibuang setelah migrasi: kalau dibiarkan, key yang
            // sudah dihapus aplikasi (mis. sesi saat logout) akan dibuat ulang
            // dari salinan beku ini pada setiap cold start.
            editor.remove(rawKey)
            if (value !is String || value.isEmpty()) return@forEach
            val key = rawKey.removePrefix("web_")
            if (get(key) == null) {
                set(key, value)
                count++
            }
        }
        editor.apply()
        return count
    }
}
