package com.taniku.app.data

import org.json.JSONArray
import org.json.JSONObject

object Collections {
    const val LAHAN = "lahan"
    const val MUSIM = "musimTanam"
    const val AKTIVITAS = "aktivitas"
    const val PANEN = "panen"
    const val SAPROTAN = "saprotan"
    val ALL = listOf(LAHAN, MUSIM, AKTIVITAS, PANEN, SAPROTAN)
}

fun emptyData(): JSONObject = JSONObject().apply {
    Collections.ALL.forEach { put(it, JSONArray()) }
}

fun uidOf(key: String, id: Long): String = "$key:$id"

/**
 * Normalisasi bentuk data dari server/perangkat lama, setara dengan
 * normalizeDataShape() versi web. Field yang tidak dikenal dibiarkan
 * (kecuali pada objek penjualan) agar tidak ada data yang hilang saat sinkron.
 */
fun normalizeDataShape(input: JSONObject?): JSONObject {
    val src = input ?: JSONObject()
    val data = JSONObject()
    Collections.ALL.forEach { key ->
        val out = JSONArray()
        src.optJSONArray(key)?.objects()?.forEach { out.put(it) }
        data.put(key, out)
    }

    data.optJSONArray(Collections.LAHAN)?.objects()?.forEach { l ->
        l.remove("userId")
        l.putNumber("id", toNumber(l.opt("id")))
        l.putNumber("luas", toNumber(l.opt("luas")))
        l.put("nama", toText(l.opt("nama")))
        l.put("lokasi", toText(l.opt("lokasi")))
    }

    data.optJSONArray(Collections.MUSIM)?.objects()?.forEach { m ->
        m.putNumber("id", toNumber(m.opt("id")))
        m.putNumber("lahanId", toNumber(m.opt("lahanId")))
        m.put("komoditas", toText(m.opt("komoditas")))
        m.put("tglMulai", toText(m.opt("tglMulai")))
        val selesai = m.opt("tglSelesai")
        m.put("tglSelesai", if (selesai == null || selesai == JSONObject.NULL || toText(selesai).isEmpty()) JSONObject.NULL else toText(selesai))
        if (m.optString("status") != "aktif" && m.optString("status") != "selesai") {
            m.put("status", "aktif")
        }
    }

    data.optJSONArray(Collections.AKTIVITAS)?.objects()?.forEach { a ->
        a.putNumber("id", toNumber(a.opt("id")))
        a.putNumber("musimId", toNumber(a.opt("musimId")))
        a.put("tanggal", toText(a.opt("tanggal")))
        a.put("jenis", toText(a.opt("jenis")))
        a.put("sarana", toText(a.opt("sarana")))
        a.putNumber("jumlah", toNumber(a.opt("jumlah")))
        a.put("satuan", toText(a.opt("satuan")))
        a.put("kategori", toText(a.opt("kategori")))
        a.putNumber("nominal", toNumber(a.opt("nominal")))
        a.put("catatan", toText(a.opt("catatan")))
    }

    data.optJSONArray(Collections.PANEN)?.objects()?.forEach { p ->
        p.putNumber("id", toNumber(p.opt("id")))
        p.putNumber("musimId", toNumber(p.opt("musimId")))
        p.put("tglPanen", toText(p.opt("tglPanen")))
        p.putNumber("kuantitas", toNumber(p.opt("kuantitas")))
        p.put("satuan", toText(p.opt("satuan")))
        p.put("tglJual", toText(p.opt("tglJual")))
        p.put("pembeli", toText(p.opt("pembeli")))
        p.putNumber("hargaSatuan", toNumber(p.opt("hargaSatuan")))

        val sales = p.optJSONArray("penjualan")
        if (sales != null) {
            val clean = JSONArray()
            sales.objects().forEach { s ->
                clean.put(
                    JSONObject().apply {
                        putNumber("id", toNumber(s.opt("id")))
                        putNumber("penjualanId", toNumber(s.opt("penjualanId")))
                        val panenId = toNumber(s.opt("panenId"))
                        putNumber("panenId", if (panenId != 0.0) panenId else toNumber(p.opt("id")))
                        put("tglJual", toText(s.opt("tglJual")))
                        put("pembeli", toText(s.opt("pembeli")))
                        putNumber("kuantitasJual", toNumber(s.opt("kuantitasJual")))
                        putNumber("hargaSatuan", toNumber(s.opt("hargaSatuan")))
                    },
                )
            }
            if (clean.length() == 0) p.remove("penjualan") else p.put("penjualan", clean)
        } else {
            p.remove("penjualan")
        }
    }
    return data
}

/**
 * True bila jumlah pemakaian tidak melebihi stok yang tersedia.
 * Nilai non-finite dan negatif selalu ditolak.
 */
fun stokCukupUntukPemakaian(stokTersedia: Double, jumlah: Double): Boolean =
    stokTersedia.isFinite() && jumlah.isFinite() && stokTersedia >= 0.0 && jumlah > 0.0 &&
        jumlah <= stokTersedia + 1e-9

/** Mencatat mutasi stok agar penambahan, pengurangan, dan koreksi manual dapat diaudit. */
fun catatMutasiSaprotan(
    saprotan: JSONObject,
    perubahan: Double,
    tanggal: String,
    sumber: String,
    catatan: String = "",
) {
    if (!perubahan.isFinite() || perubahan == 0.0) return
    val riwayat = saprotan.optJSONArray("riwayatStok") ?: JSONArray().also {
        saprotan.put("riwayatStok", it)
    }
    riwayat.put(JSONObject().apply {
        put("id", nextId("mutasiSaprotan"))
        put("tanggal", tanggal)
        put("jenis", if (perubahan > 0) "masuk" else "keluar")
        putNumber("jumlah", kotlin.math.abs(perubahan))
        putNumber("stokAkhir", saprotan.num("stok"))
        put("sumber", sumber)
        put("catatan", catatan)
    })
}

/** Stok perlu diisi ulang bila habis atau sudah menyentuh batas minimum positif. */
fun stokPerluDiisi(saprotan: JSONObject): Boolean {
    val stok = saprotan.num("stok")
    val minimum = saprotan.num("stokMin")
    return stok.isFinite() && minimum.isFinite() && stok <= 0.0 ||
        (stok.isFinite() && minimum.isFinite() && minimum > 0.0 && stok <= minimum)
}

/** True bila stok masih dirujuk oleh aktivitas sehingga penghapusannya akan memutus riwayat pemakaian. */
fun saprotanMasihDipakai(saprotanId: Long, aktivitas: JSONArray): Boolean =
    saprotanId > 0 && aktivitas.objects().any { row ->
        row.optLong("saprotanId", 0L) == saprotanId && toNumber(row.opt("saprotanJumlah")) > 0.0
    }

// ============ PENJUALAN (multi-pembeli) ============

/** Daftar penjualan sebuah panen; data lama satu pembeli tetap terbaca. */
fun salesOf(p: JSONObject): List<JSONObject> {
    val sales = p.optJSONArray("penjualan")
    if (sales != null && sales.length() > 0) return sales.objects()
    if (p.num("hargaSatuan") > 0 || p.text("tglJual").isNotEmpty()) {
        return listOf(
            JSONObject().apply {
                putNumber("kuantitasJual", p.num("kuantitas"))
                putNumber("hargaSatuan", p.num("hargaSatuan"))
                put("pembeli", p.text("pembeli"))
                put("tglJual", p.text("tglJual"))
            },
        )
    }
    return emptyList()
}

fun terjualOf(p: JSONObject): Double = salesOf(p).sumOf { it.num("kuantitasJual") }

fun sisaOf(p: JSONObject): Double = kotlin.math.max(0.0, p.num("kuantitas") - terjualOf(p))

fun pendapatanOf(p: JSONObject): Double =
    salesOf(p).sumOf { it.num("kuantitasJual") * it.num("hargaSatuan") }

// Urutan kecil agar dua ID yang dibuat pada milidetik yang sama tidak bentrok.
private var idSequence = (0..999).random()

fun nextId(key: String, data: JSONObject? = null): Long {
    val arr = data?.optJSONArray(key)
    val maxExisting = if (arr != null && arr.length() > 0) {
        (0 until arr.length()).maxOf { toNumber(arr.optJSONObject(it)?.opt("id")).toLong() }
    } else 0L
    idSequence = (idSequence + 1) % 1000
    val remoteSafeId = System.currentTimeMillis() * 1000 + idSequence
    return kotlin.math.max(remoteSafeId, maxExisting + 1)
}

/**
 * Menambahkan satu pembeli ke data panen. Penjualan model lama (satu pembeli)
 * dimigrasikan dulu agar tidak hilang saat pembeli berikutnya ditambahkan.
 */
fun tambahPenjualan(p: JSONObject, data: JSONObject): JSONObject {
    if (p.optJSONArray("penjualan") == null) p.put("penjualan", JSONArray())
    val sales = p.getJSONArray("penjualan")
    if (sales.length() == 0 && (p.num("hargaSatuan") > 0 || p.text("tglJual").isNotEmpty())) {
        sales.put(
            JSONObject().apply {
                putNumber("id", nextId("penjualan"))
                putNumber("penjualanId", nextId("penjualan"))
                putNumber("panenId", p.num("id"))
                put("tglJual", p.text("tglJual"))
                put("pembeli", p.text("pembeli"))
                putNumber("kuantitasJual", p.num("kuantitas"))
                putNumber("hargaSatuan", p.num("hargaSatuan"))
            },
        )
    }
    val sale = JSONObject().apply {
        putNumber("id", nextId("penjualan"))
        putNumber("penjualanId", nextId("penjualan"))
        putNumber("panenId", p.num("id"))
        put("tglJual", data.optString("tglJual"))
        put("pembeli", data.optString("pembeli").trim())
        putNumber("kuantitasJual", toNumber(data.opt("kuantitasJual")))
        putNumber("hargaSatuan", toNumber(data.opt("hargaSatuan")))
    }
    sales.put(sale)
    // Data lama dibersihkan agar tidak dihitung dua kali.
    p.put("tglJual", "")
    p.put("pembeli", "")
    p.putNumber("hargaSatuan", 0.0)
    return sale
}

/**
 * Mengganti seluruh daftar penjualan panen dari baris form. ID penjualan lama
 * dipertahankan bila baris berasal dari penjualan yang sudah ada.
 */
fun applySalesRows(p: JSONObject, rows: List<JSONObject>): JSONArray {
    val existingById = HashMap<String, JSONObject>()
    p.optJSONArray("penjualan")?.objects()?.forEach { s ->
        existingById[s.opt("id").let { toText(it) }] = s
    }
    val result = JSONArray()
    rows.forEach { row ->
        val old = row.opt("id")?.takeIf { it != JSONObject.NULL }?.let { existingById[toText(it)] }
        result.put(
            JSONObject().apply {
                putNumber("id", if (old != null) toNumber(old.opt("id")) else nextId("penjualan").toDouble())
                putNumber("penjualanId", if (old != null) toNumber(old.opt("penjualanId")) else nextId("penjualan").toDouble())
                putNumber("panenId", p.num("id"))
                put("tglJual", row.optString("tglJual"))
                put("pembeli", row.optString("pembeli"))
                putNumber("kuantitasJual", toNumber(row.opt("kuantitasJual")))
                putNumber("hargaSatuan", toNumber(row.opt("hargaSatuan")))
            },
        )
    }
    p.put("penjualan", result)
    p.put("tglJual", "")
    p.put("pembeli", "")
    p.putNumber("hargaSatuan", 0.0)
    return result
}

// ============ QUERY BANTU ============

fun musimById(data: JSONObject, id: Long): JSONObject? =
    data.optJSONArray(Collections.MUSIM)?.objects()?.find { it.idOf() == id }

fun lahanById(data: JSONObject, id: Long): JSONObject? =
    data.optJSONArray(Collections.LAHAN)?.objects()?.find { it.idOf() == id }

fun hitungLabaRugi(data: JSONObject, musimId: Long): Triple<Double, Double, Double> {
    val biaya = data.optJSONArray(Collections.AKTIVITAS)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?.sumOf { it.num("nominal") } ?: 0.0
    val pendapatan = data.optJSONArray(Collections.PANEN)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?.sumOf { pendapatanOf(it) } ?: 0.0
    return Triple(biaya, pendapatan, pendapatan - biaya)
}

fun totalPanenForMusim(data: JSONObject, musimId: Long): Double =
    data.optJSONArray(Collections.PANEN)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?.sumOf { it.num("kuantitas") } ?: 0.0

fun formatTanggal(s: String?): String {
    if (s.isNullOrBlank()) return "-"
    val parts = s.take(10).split("-")
    if (parts.size != 3) return s
    return "${parts[2].padStart(2, '0')}/${parts[1].padStart(2, '0')}/${parts[0]}"
}

fun formatAngka(n: Double): String {
    val rounded = Math.round(n * 100.0) / 100.0
    val negative = rounded < 0
    val abs = kotlin.math.abs(rounded)
    val whole = Math.floor(abs).toLong()
    val decimals = Math.round((abs - whole) * 100)
    val grouped = whole.toString().reversed().chunked(3).joinToString(".").reversed()
    val text = if (decimals == 0L) grouped else "$grouped,${decimals.toString().padStart(2, '0')}"
    return if (negative) "-$text" else text
}

fun formatRupiah(n: Double): String = "Rp " + formatAngka(Math.round(n).toDouble())

fun today(): String {
    val cal = java.util.Calendar.getInstance()
    return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
}

// ============ RIWAYAT GABUNGAN (HOME) ============

data class HistoryItem(
    val type: String, // aktivitas | panen | jual | lahan
    val tanggal: String,
    val title: String,
    val subtitle: String,
    val amount: Double?,
    val detail: String? = null,
)

fun buildCombinedHistory(data: JSONObject): List<HistoryItem> {
    val items = mutableListOf<HistoryItem>()
    val lahanList = data.optJSONArray(Collections.LAHAN)?.objects() ?: emptyList()
    val musimList = data.optJSONArray(Collections.MUSIM)?.objects() ?: emptyList()
    fun lahanOf(id: Long) = lahanList.find { it.idOf() == id }
    fun musimOf(id: Long) = musimList.find { it.idOf() == id }

    data.optJSONArray(Collections.AKTIVITAS)?.objects()?.forEach { a ->
        val m = musimOf(toNumber(a.opt("musimId")).toLong()) ?: return@forEach
        val l = lahanOf(toNumber(m.opt("lahanId")).toLong()) ?: return@forEach
        val jumlah = a.num("jumlah")
        val subtitle = buildString {
            append(l.text("nama"))
            if (a.text("sarana").isNotEmpty()) append(" · ").append(a.text("sarana"))
            if (jumlah != 0.0) append(" · ").append(jsNumber(jumlah)).append(" ").append(a.text("satuan"))
        }
        items += HistoryItem(
            "aktivitas",
            a.text("tanggal"),
            a.text("jenis") + if (a.text("kategori").isNotEmpty()) " · " + a.text("kategori") else "",
            subtitle,
            a.num("nominal"),
        )
    }

    data.optJSONArray(Collections.PANEN)?.objects()?.forEach { p ->
        val m = musimOf(toNumber(p.opt("musimId")).toLong())
        val l = m?.let { lahanOf(toNumber(it.opt("lahanId")).toLong()) }
        items += HistoryItem(
            "panen",
            p.text("tglPanen"),
            "Panen " + (m?.text("komoditas") ?: ""),
            l?.text("nama") ?: "-",
            null,
            detail = jsNumber(p.num("kuantitas")) + " " + p.text("satuan"),
        )
        salesOf(p).forEach { s ->
            if (s.num("hargaSatuan") <= 0 && s.text("tglJual").isEmpty()) return@forEach
            items += HistoryItem(
                "jual",
                s.text("tglJual").ifEmpty { p.text("tglJual") }.ifEmpty { p.text("tglPanen") },
                "Jual " + (m?.text("komoditas") ?: ""),
                s.text("pembeli").ifEmpty { "-" } + " · " + jsNumber(s.num("kuantitasJual")) + " " +
                    p.text("satuan") + " × " + formatRupiah(s.num("hargaSatuan")),
                s.num("kuantitasJual") * s.num("hargaSatuan"),
            )
        }
    }

    lahanList.forEach { l ->
        items += HistoryItem(
            "lahan",
            l.text("createdAt").ifEmpty { today() }.take(10),
            "Lahan dibuat",
            l.text("nama") + if (l.num("luas") > 0) " · " + jsNumber(l.num("luas")) + " m²" else "",
            null,
        )
    }
    musimList.forEach { m ->
        val l = lahanOf(toNumber(m.opt("lahanId")).toLong())
        items += HistoryItem(
            "lahan",
            m.text("tglMulai"),
            "Musim mulai",
            m.text("komoditas").ifEmpty { "-" } + (l?.let { " · " + it.text("nama") } ?: ""),
            null,
        )
        if (m.text("tglSelesai").isNotEmpty()) {
            items += HistoryItem(
                "lahan",
                m.text("tglSelesai"),
                "Musim selesai",
                m.text("komoditas").ifEmpty { "-" } + (l?.let { " · " + it.text("nama") } ?: ""),
                null,
            )
        }
    }

    data.optJSONArray(Collections.SAPROTAN)?.objects()?.forEach { s ->
        items += HistoryItem(
            "saprotan",
            s.text("updatedAt").ifEmpty { s.text("createdAt") }.ifEmpty { today() }.take(10),
            s.text("nama").ifEmpty { "Saprotan" },
            "Saprotan" + s.text("kategori").let { if (it.isNotEmpty()) " · $it" else "" },
            null,
            detail = jsNumber(s.num("stok")) + " " + s.text("satuan"),
        )
    }

    return items.sortedByDescending { it.tanggal }
}
