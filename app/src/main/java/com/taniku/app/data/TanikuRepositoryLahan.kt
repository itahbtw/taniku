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


// ============ QUERY UNTUK UI ============

fun TanikuRepository.lahanList(): List<JSONObject> = data.optJSONArray(Collections.LAHAN)?.objects() ?: emptyList()

fun TanikuRepository.musimList(): List<JSONObject> = data.optJSONArray(Collections.MUSIM)?.objects() ?: emptyList()

fun TanikuRepository.lahanById(id: Long): JSONObject? = lahanById(data, id)

fun TanikuRepository.musimById(id: Long): JSONObject? = musimById(data, id)

fun TanikuRepository.lahanMusim(lahanId: Long): List<JSONObject> = musimList().filter { toNumber(it.opt("lahanId")).toLong() == lahanId }

fun TanikuRepository.activeMusim(): JSONObject? {
    val lahanIds = lahanList().map { it.idOf() }.toSet()
    val aktifList = musimList().filter {
        toNumber(it.opt("lahanId")).toLong() in lahanIds && it.optString("status") == "aktif"
    }
    if (aktifList.isEmpty()) return null
    return aktifList.find { it.idOf() == activeMusimId } ?: aktifList.first()
}

fun TanikuRepository.selectMusim(musimId: Long?) {
    activeMusimId = musimId
    if (musimId == null) store.remove(StorageKeys.ACTIVE_MUSIM) else store.set(StorageKeys.ACTIVE_MUSIM, musimId.toString())
    bump(selectedMusimId = musimId)
}

// ============ CRUD LAHAN ============

fun TanikuRepository.saveLahan(editId: Long?, nama: String, luas: Double, lokasi: String): String? {
    val cleanNama = nama.trim()
    val cleanLokasi = lokasi.trim()
    if (cleanNama.isEmpty() || !luas.isFinite() || luas <= 0 || cleanLokasi.isEmpty()) {
        return "Lengkapi data dengan benar"
    }
    if (cleanNama.toByteArray(Charsets.UTF_8).size > 500 ||
        cleanLokasi.toByteArray(Charsets.UTF_8).size > 500
    ) {
        return "Teks terlalu panjang (maksimal 500 karakter)"
    }
    if (lahanList().any { it.idOf() != (editId ?: 0L) && it.text("nama").lowercase() == cleanNama.lowercase() }) {
        return "Nama lahan sudah ada"
    }
    if (editId != null) {
        val existing = lahanById(editId) ?: return "Lahan tidak ditemukan"
        existing.put("nama", cleanNama)
        existing.putNumber("luas", luas)
        existing.put("lokasi", cleanLokasi)
    } else {
        data.getJSONArray(Collections.LAHAN).put(
            JSONObject().apply {
                put("id", nextId(Collections.LAHAN))
                put("nama", cleanNama)
                putNumber("luas", luas)
                put("lokasi", cleanLokasi)
                put("createdAt", today())
            },
        )
    }
    saveData()
    return null
}

fun TanikuRepository.deleteLahan(id: Long): String? {
    val lahan = lahanById(id) ?: return null
    val lahanMusimList = lahanMusim(id)
    if (lahanMusimList.any { it.optString("status") == "aktif" }) {
        return "Tidak bisa hapus: tutup musim tanam aktif terlebih dahulu"
    }
    val musimIds = lahanMusimList.map { it.idOf() }.toSet()
    removeRows(Collections.MUSIM, { toNumber(it.opt("lahanId")).toLong() == id })
    removeRows(Collections.AKTIVITAS, { toNumber(it.opt("musimId")).toLong() in musimIds })
    removeRows(Collections.PANEN, { toNumber(it.opt("musimId")).toLong() in musimIds })
    removeRows(Collections.LAHAN, { it.idOf() == id })
    resetSelectedMusim(musimIds)
    saveData()
    return null
}

// ============ CRUD SAPROTAN ============

// ============ CRUD MUSIM ============

fun TanikuRepository.saveMusim(lahanId: Long, komoditas: String, tglMulai: String): String? {
    val cleanKomoditas = komoditas.trim()
    if (cleanKomoditas.isEmpty() || tglMulai.isEmpty()) return "Lengkapi data"
    if (cleanKomoditas.toByteArray(Charsets.UTF_8).size > 500) return "Komoditas terlalu panjang"
    if (tglMulai > today()) return "Tanggal mulai tidak boleh masa depan"
    if (musimList().any { toNumber(it.opt("lahanId")).toLong() == lahanId && it.optString("status") == "aktif" }) {
        return "Lahan sudah punya musim aktif"
    }
    data.getJSONArray(Collections.MUSIM).put(
        JSONObject().apply {
            put("id", nextId(Collections.MUSIM))
            put("lahanId", lahanId)
            put("komoditas", cleanKomoditas)
            put("tglMulai", tglMulai)
            put("tglSelesai", JSONObject.NULL)
            put("status", "aktif")
        },
    )
    saveData()
    return null
}

fun TanikuRepository.closeMusim(id: Long) {
    val musim = musimById(id) ?: return
    musim.put("status", "selesai")
    musim.put("tglSelesai", today())
    resetSelectedMusim(setOf(id))
    saveData()
}

private fun TanikuRepository.resetSelectedMusim(musimIds: Set<Long>) {
    if (activeMusimId != null && activeMusimId in musimIds) {
        activeMusimId = null
        store.remove(StorageKeys.ACTIVE_MUSIM)
    }
}

// ============ CRUD AKTIVITAS ============

/** Server menolak field teks > 500 byte; cegah record lokal meracuni batch sync. */
