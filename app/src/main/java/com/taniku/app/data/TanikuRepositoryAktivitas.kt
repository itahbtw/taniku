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


fun TanikuRepository.aktivitasList(): List<JSONObject> = data.optJSONArray(Collections.AKTIVITAS)?.objects() ?: emptyList()

fun TanikuRepository.aktivitasById(id: Long): JSONObject? = aktivitasList().find { it.idOf() == id }

fun TanikuRepository.aktivitasForMusim(musimId: Long): List<JSONObject> =
    aktivitasList().filter { toNumber(it.opt("musimId")).toLong() == musimId }
        .sortedByDescending { it.text("tanggal") }

fun TanikuRepository.aktivitasAll(): List<JSONObject> {
    val musimIds = musimList().filter { m -> lahanList().any { it.idOf() == toNumber(m.opt("lahanId")).toLong() } }
        .map { it.idOf() }.toSet()
    return aktivitasList().filter { toNumber(it.opt("musimId")).toLong() in musimIds }
        .sortedByDescending { it.text("tanggal") }
}

fun TanikuRepository.saveAktivitas(editId: Long?, fields: JSONObject): String? {
    val jenis = fields.optString("jenis").trim()
    val kategori = fields.optString("kategori").trim()
    val tanggal = fields.optString("tanggal")
    val nominal = toNumber(fields.opt("nominal"))
    val jumlah = toNumber(fields.opt("jumlah"))
    val satuan = fields.optString("satuan").trim()
    if (jenis.isEmpty() || kategori.isEmpty()) return "Isi jenis dan kategori aktivitas"
    if (jumlah > 0 && satuan.isEmpty()) return "Isi satuan untuk jumlah tersebut"
    if (!jumlah.isFinite() || jumlah < 0) return "Jumlah tidak valid"
    // Nominal boleh 0 untuk semua aktivitas: kerja sendiri tanpa bantuan
    // tenaga kerja bayar, atau sarana dari stok Saprotan (biaya barangnya
    // tidak dihitung lagi di sini).
    val saranaClean = fields.optString("sarana").trim()
    if (!nominal.isFinite() || nominal < 0) return "Biaya tidak valid"
    if (tanggal > today()) return "Tanggal tidak boleh masa depan"

    val clean = JSONObject().apply {
        put("musimId", fields.optLong("musimId"))
        put("tanggal", tanggal)
        put("jenis", jenis)
        put("sarana", saranaClean)
        putNumber("jumlah", jumlah)
        put("satuan", satuan)
        put("kategori", kategori)
        putNumber("nominal", nominal)
        put("catatan", fields.optString("catatan").trim())
    }
    if (rowTooLong(clean)) return "Teks terlalu panjang (maksimal 500 karakter)"
    val target = if (editId != null) {
        val existing = aktivitasById(editId) ?: return "Aktivitas tidak ditemukan"
        clean.keys().asSequence().forEach { key -> existing.put(key, clean.opt(key)) }
        existing
    } else {
        JSONObject().put("id", nextId(Collections.AKTIVITAS)).apply {
            clean.keys().asSequence().forEach { key -> put(key, clean.opt(key)) }
        }.also { data.getJSONArray(Collections.AKTIVITAS).put(it) }
    }
    target.remove("saprotanId")
    target.remove("saprotanJumlah")
    val sarana = target.text("sarana")
    if (sarana.isNotEmpty() && jumlah > 0) {
        val match = saprotanList().find {
            it.text("nama").equals(sarana, ignoreCase = true) &&
                it.text("satuan").equals(satuan, ignoreCase = true)
        }
        if (match != null) {
            target.put("saprotanId", match.idOf())
            target.putNumber("saprotanJumlah", jumlah)
            val sisa = stokEfektif(match)
            if (sisa < 0) {
                toast(
                    "Stok ${match.text("nama")} tidak cukup (sisa ${jsNumber(sisa)} ${match.text("satuan")}) — pemakaian tetap dicatat",
                    ToastType.INFO,
                )
            } else {
                toast(
                    "Stok ${match.text("nama")} dikurangi ${jsNumber(jumlah)} ${match.text("satuan")}",
                    ToastType.SUCCESS,
                )
            }
        } else if (!bolehTanpaSaprotan(sarana)) {
            val namaAda = saprotanList().firstOrNull {
                it.text("nama").equals(sarana, ignoreCase = true)
            }
            toast(
                if (namaAda != null) {
                    "Satuan $satuan tidak cocok dengan stok ${namaAda.text("nama")} (${namaAda.text("satuan")})"
                } else {
                    "Sarana \"$sarana\" belum ada di stok Saprotan"
                },
                ToastType.INFO,
            )
        }
    }
    saveData()
    return null
}

private fun TanikuRepository.bolehTanpaSaprotan(nama: String): Boolean {
    val n = nama.trim().lowercase()
    return n == "air" || n.startsWith("air ") || n.contains("tenaga kerja") || n == "tenaga"
}

fun TanikuRepository.duplicateAktivitas(id: Long): String? {
    val a = aktivitasById(id) ?: return "Aktivitas tidak ditemukan"
    return saveAktivitas(
        null,
        JSONObject().apply {
            put("musimId", a.optLong("musimId"))
            put("tanggal", today())
            put("jenis", a.text("jenis"))
            put("sarana", a.text("sarana"))
            putNumber("jumlah", a.num("jumlah"))
            put("satuan", a.text("satuan"))
            put("kategori", a.text("kategori"))
            putNumber("nominal", a.num("nominal"))
            put("catatan", a.text("catatan"))
        },
    )
}

fun TanikuRepository.deleteAktivitas(id: Long) {
    val record = aktivitasById(id) ?: return
    removeRows(Collections.AKTIVITAS, { it.idOf() == id })
    undoKey = Collections.AKTIVITAS
    undoRecord = record.deepCopy()
    saveData()
    toast("Aktivitas dihapus", ToastType.SUCCESS, undoable = true)
}

// ============ CRUD PANEN ============
