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


fun TanikuRepository.saprotanList(): List<JSONObject> = data.optJSONArray(Collections.SAPROTAN)?.objects() ?: emptyList()

fun TanikuRepository.saprotanById(id: Long): JSONObject? = saprotanList().find { it.idOf() == id }

fun TanikuRepository.saprotanUsage(id: Long): Double = saprotanUsageById(data)[id] ?: 0.0

fun TanikuRepository.stokEfektif(row: JSONObject): Double = stokEfektifSaprotan(data, row)

fun TanikuRepository.stokTersediaUntukItem(row: JSONObject, existing: JSONObject?): Double =
    stokTersediaUntukItem(data, row, existing)

/** Kapasitas bar stok: level terakhir saat stok diisi (restock memperbaruinya). */

/** Kapasitas bar stok: level terakhir saat stok diisi (restock memperbaruinya). */
fun TanikuRepository.saprotanKapasitas(row: JSONObject): Double = saprotanKapasitasOf(row)

/** Catat pergerakan stok (masuk/koreksi) untuk riwayat; dipanggil dari simpan Saprotan. */

/** Catat pergerakan stok (masuk/koreksi) untuk riwayat; dipanggil dari simpan Saprotan. */
private fun TanikuRepository.catatPergerakanStok(row: JSONObject, delta: Double, harga: Double) {
    if (delta == 0.0) return
    val arr = data.optJSONArray(Collections.RIWAYAT_STOK)
        ?: JSONArray().also { data.put(Collections.RIWAYAT_STOK, it) }
    arr.put(JSONObject().apply {
        put("id", nextId(Collections.RIWAYAT_STOK))
        put("saprotanId", row.idOf())
        put("nama", row.text("nama"))
        put("kategori", row.text("kategori"))
        put("tanggal", today())
        put("jenis", if (delta > 0) "masuk" else "koreksi")
        putNumber("jumlah", delta)
        put("satuan", row.text("satuan"))
        putNumber("hargaSatuan", harga)
        putNumber("totalHarga", delta * harga)
    })
}

fun TanikuRepository.saprotanLinkedCount(id: Long): Int =
    aktivitasAll().count { it.optLong("saprotanId") == id }

// ============ CRUD SAPROTAN ============

fun TanikuRepository.saveSaprotan(
    editId: Long?,
    nama: String,
    kategori: String,
    satuan: String,
    stok: Double,
    stokMin: Double,
    harga: Double,
): String? {
    val cleanNama = nama.trim()
    val cleanSatuan = satuan.trim()
    if (cleanNama.isEmpty() || cleanSatuan.isEmpty() || !stok.isFinite() || stok < 0 ||
        !stokMin.isFinite() || stokMin < 0 || !harga.isFinite() || harga < 0
    ) {
        return "Lengkapi data dengan benar"
    }
    if (saprotanList().any {
            it.idOf() != (editId ?: 0L) && it.text("nama").lowercase() == cleanNama.lowercase()
        }
    ) {
        return "Nama saprotan sudah ada"
    }
    if (editId != null) {
        val row = saprotanById(editId) ?: return "Saprotan tidak ditemukan"
        val efektifSebelumnya = stokEfektif(row)
        val dasarLama = if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
            row.num("stokDasar")
        } else {
            row.num("stok")
        }
        row.put("nama", cleanNama)
        row.put("kategori", kategori.trim())
        row.put("satuan", cleanSatuan)
        val dasar = stok + saprotanUsage(editId)
        row.putNumber("stok", dasar)
        row.putNumber("stokDasar", dasar)
        // Perubahan stok lewat edit (restok atau koreksi) menetapkan kapasitas
        // baru ke angka hasil edit sehingga bar penuh lagi setelahnya;
        // edit yang tidak mengubah stok mempertahankan kapasitas terakhir.
        val kapasitas = when {
            stok != efektifSebelumnya -> stok
            row.has("stokKapasitas") && row.opt("stokKapasitas") != JSONObject.NULL -> row.num("stokKapasitas")
            else -> dasarLama
        }
        row.putNumber("stokKapasitas", kapasitas)
        row.putNumber("stokMin", stokMin)
        row.putNumber("harga", harga)
        row.put("updatedAt", nowStamp())
        catatPergerakanStok(row, stok - efektifSebelumnya, harga)
    } else {
        data.getJSONArray(Collections.SAPROTAN).put(
            JSONObject().apply {
                put("id", nextId(Collections.SAPROTAN))
                put("nama", cleanNama)
                put("kategori", kategori.trim())
                put("satuan", cleanSatuan)
                putNumber("stok", stok)
                putNumber("stokDasar", stok)
                putNumber("stokKapasitas", stok)
                putNumber("stokMin", stokMin)
                putNumber("harga", harga)
                put("createdAt", nowStamp())
                put("updatedAt", nowStamp())
            },
        )
    }
    if (editId == null) {
        val baru = saprotanList().firstOrNull { it.text("nama").equals(cleanNama, ignoreCase = true) }
        if (baru != null && stok > 0) catatPergerakanStok(baru, stok, harga)
    }
    saveData()
    return null
}

/** Menambah stok item lama tanpa membuka mode edit. */

/** Menambah stok item lama tanpa membuka mode edit. */
fun TanikuRepository.tambahStokSaprotan(id: Long, jumlah: Double, harga: Double): String? {
    if (!jumlah.isFinite() || jumlah <= 0) return "Jumlah masuk harus > 0"
    if (!harga.isFinite() || harga < 0) return "Harga tidak valid"
    val row = saprotanById(id) ?: return "Saprotan tidak ditemukan"
    val dasar = if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
        row.num("stokDasar")
    } else {
        row.num("stok")
    }
    val baru = dasar + jumlah
    row.putNumber("stokDasar", baru)
    row.putNumber("stok", baru)
    // Sama seperti edit stok: kapasitas mengikuti stok efektif terbaru
    // agar bar langsung penuh setelah stok ditambahkan.
    row.putNumber("stokKapasitas", baru - saprotanUsage(id))
    if (harga > 0) row.putNumber("harga", harga)
    row.put("updatedAt", nowStamp())
    catatPergerakanStok(row, jumlah, if (harga > 0) harga else row.num("harga"))
    saveData()
    return null
}

fun TanikuRepository.deleteSaprotan(id: Long) {
    removeRows(Collections.SAPROTAN) { it.idOf() == id }
    removeRows(Collections.RIWAYAT_STOK) { it.optLong("saprotanId") == id }
    saveData()
}

// ============ CRUD MUSIM ============
