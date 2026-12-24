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


fun TanikuRepository.panenList(): List<JSONObject> = data.optJSONArray(Collections.PANEN)?.objects() ?: emptyList()

fun TanikuRepository.panenById(id: Long): JSONObject? = panenList().find { it.idOf() == id }

fun TanikuRepository.panenForMusim(musimId: Long): List<JSONObject> =
    panenList().filter { toNumber(it.opt("musimId")).toLong() == musimId }
        .sortedByDescending { it.text("tglPanen") }

fun TanikuRepository.panenAll(): List<JSONObject> {
    val musimIds = musimList().filter { m -> lahanList().any { it.idOf() == toNumber(m.opt("lahanId")).toLong() } }
        .map { it.idOf() }.toSet()
    return panenList().filter { toNumber(it.opt("musimId")).toLong() in musimIds }
        .sortedByDescending { it.text("tglPanen") }
}

// ============ CRUD PANEN ============

fun TanikuRepository.savePanen(
    editId: Long?,
    musimId: Long,
    tglPanen: String,
    kuantitas: Double,
    satuan: String,
    sudahDijual: Boolean,
    salesRows: List<JSONObject>,
): String? {
    if (!kuantitas.isFinite() || kuantitas <= 0) return "Kuantitas harus > 0"
    if (tglPanen.isEmpty()) return "Tanggal panen wajib diisi"
    if (tglPanen > today()) return "Tanggal tidak boleh masa depan"
    if (satuan.toByteArray(Charsets.UTF_8).size > 500) return "Satuan terlalu panjang"

    if (sudahDijual) {
        if (salesRows.isEmpty()) return "Tambahkan minimal satu pembeli atau hilangkan centang 'Jual sekarang'"
        var totalQty = 0.0
        salesRows.forEach { row ->
            if (row.optString("pembeli").isBlank()) return "Nama pembeli wajib diisi"
            if (row.optString("tglJual").isEmpty()) return "Tanggal jual wajib diisi"
            val qty = toNumber(row.opt("kuantitasJual"))
            val harga = toNumber(row.opt("hargaSatuan"))
            if (!qty.isFinite() || qty <= 0) return "Kuantitas dijual harus > 0"
            if (!harga.isFinite() || harga <= 0) return "Harga harus > 0"
            if (row.optString("pembeli").toByteArray(Charsets.UTF_8).size > 200) {
                return "Nama pembeli terlalu panjang (maksimal 200 karakter)"
            }
            if (row.optString("tglJual") < tglPanen) return "Tanggal jual harus ≥ tanggal panen"
            if (row.optString("tglJual") > today()) return "Tanggal jual tidak boleh masa depan"
            val konv = konversiJumlah(qty, row.optString("satuan").ifEmpty { satuan }, satuan)
            if (konv != null) totalQty += konv
        }
        if (!totalQty.isFinite()) return "Kuantitas dijual tidak valid"
        if (totalQty > kuantitas + 1e-9) {
            return "Total kuantitas melebihi hasil panen (${jsNumber(kuantitas)} $satuan)"
        }
    }

    val existing = editId?.let { panenById(it) }
    if (editId != null && existing == null) return "Data panen tidak ditemukan"
    val target = existing ?: JSONObject().also { data.getJSONArray(Collections.PANEN).put(it) }
    if (existing == null) target.put("id", nextId(Collections.PANEN))
    target.put("musimId", musimId)
    target.put("tglPanen", tglPanen)
    target.putNumber("kuantitas", kuantitas)
    target.put("satuan", satuan)
    if (!sudahDijual) {
        target.remove("penjualan")
        target.put("tglJual", "")
        target.put("pembeli", "")
        target.putNumber("hargaSatuan", 0.0)
    } else {
        applySalesRows(target, salesRows)
    }
    saveData()
    return null
}

fun TanikuRepository.resetPenjualan(panenId: Long) {
    val panen = panenById(panenId) ?: return
    panen.remove("penjualan")
    panen.put("tglJual", "")
    panen.put("pembeli", "")
    panen.putNumber("hargaSatuan", 0.0)
    saveData()
    toast("Penjualan dibatalkan", ToastType.SUCCESS)
}

fun TanikuRepository.deletePanen(id: Long) {
    val record = panenById(id) ?: return
    removeRows(Collections.PANEN, { it.idOf() == id })
    undoKey = Collections.PANEN
    undoRecord = record.deepCopy()
    saveData()
    toast("Data panen dihapus", ToastType.SUCCESS, undoable = true)
}
