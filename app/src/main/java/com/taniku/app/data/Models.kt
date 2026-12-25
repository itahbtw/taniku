package com.taniku.app.data

import org.json.JSONArray
import org.json.JSONObject

object Collections {
    const val LAHAN = "lahan"
    const val MUSIM = "musimTanam"
    const val AKTIVITAS = "aktivitas"
    const val PANEN = "panen"
    const val SAPROTAN = "saprotan"
    const val RIWAYAT_STOK = "riwayatStok"
    val ALL = listOf(LAHAN, MUSIM, AKTIVITAS, PANEN, SAPROTAN, RIWAYAT_STOK)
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

    data.optJSONArray(Collections.SAPROTAN)?.objects()?.forEach { s ->
        s.putNumber("id", toNumber(s.opt("id")))
        s.put("nama", toText(s.opt("nama")))
        s.put("kategori", toText(s.opt("kategori")))
        s.put("satuan", toText(s.opt("satuan")))
        s.putNumber("stok", toNumber(s.opt("stok")))
        s.putNumber("stokMin", toNumber(s.opt("stokMin")))
        s.putNumber("harga", toNumber(s.opt("harga")))
        // Migrasi ke stok turunan: stokDasar = stok tersimpan lama + total
        // pemakaian dari aktivitas tertaut, agar stok efektif tidak berubah
        // saat beralih dari model stok manual ke model turunan.
        if (!s.has("stokDasar") || s.opt("stokDasar") == JSONObject.NULL) {
            val terpakai = data.optJSONArray(Collections.AKTIVITAS)?.objects()
                ?.filter { it.optLong("saprotanId") == s.idOf() }
                ?.sumOf { toNumber(it.opt("saprotanJumlah")) } ?: 0.0
            s.putNumber("stokDasar", s.num("stok") + terpakai)
        }
    }

    data.optJSONArray(Collections.RIWAYAT_STOK)?.objects()?.forEach { r ->
        r.putNumber("id", toNumber(r.opt("id")))
        r.putNumber("saprotanId", toNumber(r.opt("saprotanId")))
        r.put("nama", toText(r.opt("nama")))
        r.put("kategori", toText(r.opt("kategori")))
        r.put("tanggal", toText(r.opt("tanggal")))
        r.put("jenis", toText(r.opt("jenis")))
        r.putNumber("jumlah", toNumber(r.opt("jumlah")))
        r.put("satuan", toText(r.opt("satuan")))
        r.putNumber("hargaSatuan", toNumber(r.opt("hargaSatuan")))
        r.putNumber("totalHarga", toNumber(r.opt("totalHarga")))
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
                        put("satuan", toText(s.opt("satuan")).ifEmpty { toText(p.opt("satuan")) })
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

/** Total pemakaian tiap saprotan dari aktivitas yang masih tercatat. */
fun saprotanUsageById(data: JSONObject): Map<Long, Double> =
    data.optJSONArray(Collections.AKTIVITAS)?.objects()
        ?.groupBy { it.optLong("saprotanId") }
        ?.mapValues { (_, rows) -> rows.sumOf { toNumber(it.opt("saprotanJumlah")) } }
        ?: emptyMap()

/**
 * Stok efektif = stok dasar − pemakaian aktivitas tertaut. Dengan model ini
 * pemakaian antar perangkat tidak saling menimpa: aktivitas adalah sumber
 * kebenaran pemakaian, bukan field stok yang diedit bersamaan.
 */
/**
 * Item Saprotan yang relevan untuk satu jenis aktivitas. Kategori kosong
 * berarti jenis itu tidak memakai stok (pengairan/panen manual); jenis
 * lain/custom menampilkan semua agar tidak membatasi pencatatan manual.
 */
fun saprotanUntukJenis(items: List<JSONObject>, jenis: String): List<JSONObject> {
    val kategori = when (jenis.trim()) {
        "Pemupukan" -> setOf("pupuk")
        "Penyemprotan", "Penyiangan" -> setOf("pestisida")
        "Penanaman" -> setOf("benih", "alat")
        "Pengairan", "Panen" -> return emptyList()
        else -> return items
    }
    return items.filter { it.text("kategori").trim().lowercase() in kategori }
}

/** Kapasitas bar stok Saprotan; harus identik dengan saprotanKapasitasOf() di web. */
fun saprotanKapasitasOf(row: JSONObject): Double {
    val k = row.num("stokKapasitas")
    if (k > 0.0) return k
    return if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
        row.num("stokDasar")
    } else {
        row.num("stok")
    }
}

/** Stok tersedia untuk item tertentu; saat mengedit aktivitas, pemakaian
 *  record itu sendiri ditambahkan kembali karena sudah terpotong dari stok
 *  efektif. Harus identik dengan stokTersediaUntukItem() di web. */
fun stokTersediaUntukItem(data: JSONObject, row: JSONObject, existing: JSONObject?): Double {
    val own = if (existing != null && existing.optLong("saprotanId") == row.idOf()) {
        existing.num("saprotanJumlah")
    } else {
        0.0
    }
    return stokEfektifSaprotan(data, row) + own
}

fun stokEfektifSaprotan(data: JSONObject, row: JSONObject): Double {
    val dasar = if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
        row.num("stokDasar")
    } else {
        row.num("stok")
    }
    return dasar - (saprotanUsageById(data)[row.idOf()] ?: 0.0)
}

/** Urutkan Saprotan dari yang terakhir diubah; harus sama dengan sortSaprotanByUpdated() di web. */
fun sortSaprotanByUpdated(list: List<JSONObject>): List<JSONObject> =
    list.sortedWith(
        compareByDescending<JSONObject> { it.text("updatedAt").ifEmpty { it.text("createdAt") } }
            .thenByDescending { it.idOf() },
    )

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
                put("satuan", p.text("satuan"))
            },
        )
    }
    return emptyList()
}

private val SATUAN_BERAT_KE_KG = mapOf("kg" to 1.0, "kuintal" to 100.0, "ton" to 1000.0)

fun faktorKeKg(satuan: String): Double? = SATUAN_BERAT_KE_KG[satuan.trim().lowercase()]

/** null berarti satuan tidak bisa dikonversi (mis. kg ke ikat). */
fun konversiJumlah(qty: Double, dari: String, ke: String): Double? {
    val a = faktorKeKg(dari)
    val b = faktorKeKg(ke)
    if (a != null && b != null) return qty * a / b
    return if (dari.trim().equals(ke.trim(), ignoreCase = true)) qty else null
}

fun satuanJualOf(sale: JSONObject, p: JSONObject): String =
    sale.text("satuan").trim().ifEmpty { p.text("satuan").trim().ifEmpty { "kg" } }

fun terjualPerSatuan(p: JSONObject): Map<String, Double> {
    val hasil = LinkedHashMap<String, Double>()
    salesOf(p).forEach { s ->
        val u = satuanJualOf(s, p)
        hasil[u] = (hasil[u] ?: 0.0) + s.num("kuantitasJual")
    }
    return hasil
}

fun terjualKeSatuan(p: JSONObject, satuan: String): Double =
    salesOf(p).sumOf { s ->
        konversiJumlah(s.num("kuantitasJual"), satuanJualOf(s, p), satuan) ?: 0.0
    }

fun terjualOf(p: JSONObject): Double =
    terjualKeSatuan(p, p.text("satuan").ifEmpty { "kg" })

fun sisaOf(p: JSONObject): Double = kotlin.math.max(0.0, p.num("kuantitas") - terjualOf(p))

fun pendapatanOf(p: JSONObject): Double =
    salesOf(p).sumOf { it.num("kuantitasJual") * it.num("hargaSatuan") }

// Urutan kecil agar dua ID yang dibuat pada milidetik yang sama tidak bentrok.
private var idSequence = (0..999).random()

fun nextId(
    key: String,
    data: JSONObject? = null,
    nowMs: Long = System.currentTimeMillis(),
    floorId: Long = 0L,
): Long {
    val arr = data?.optJSONArray(key)
    val maxExisting = if (arr != null && arr.length() > 0) {
        (0 until arr.length()).maxOf { toNumber(arr.optJSONObject(it)?.opt("id")).toLong() }
    } else 0L
    idSequence = (idSequence + 1) % 1000
    val remoteSafeId = nowMs * 1000 + idSequence
    return listOf(remoteSafeId, maxExisting + 1, floorId + 1).max()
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
                put("satuan", p.text("satuan"))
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
        put("satuan", data.optString("satuan").trim().ifEmpty { p.text("satuan") })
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
                put("satuan", row.optString("satuan").ifEmpty { p.text("satuan").ifEmpty { "kg" } })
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
    val sapById = data.optJSONArray(Collections.SAPROTAN)?.objects()
        ?.associateBy { it.idOf() } ?: emptyMap()
    val biaya = data.optJSONArray(Collections.AKTIVITAS)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?.sumOf { a ->
            // Biaya tunai/upah + nilai stok Saprotan yang terpakai
            // (mis. harga 2 liter Rp100.000, terpakai 1 liter -> biaya Rp50.000).
            val sid = a.optLong("saprotanId")
            val nilaiStok = if (sid > 0) {
                a.num("saprotanJumlah") * (sapById[sid]?.num("harga") ?: 0.0)
            } else {
                0.0
            }
            a.num("nominal") + nilaiStok
        } ?: 0.0
    val pendapatan = data.optJSONArray(Collections.PANEN)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?.sumOf { pendapatanOf(it) } ?: 0.0
    return Triple(biaya, pendapatan, pendapatan - biaya)
}

fun totalPanenForMusim(data: JSONObject, musimId: Long): Double =
    data.optJSONArray(Collections.PANEN)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?.sumOf { it.num("kuantitas") } ?: 0.0

/** Total panen yang aman ditampilkan: tidak mencampur satuan secara mentah. */
fun panenTotalLabel(data: JSONObject, musimId: Long): String {
    val rows = data.optJSONArray(Collections.PANEN)?.objects()
        ?.filter { toNumber(it.opt("musimId")).toLong() == musimId }
        ?: return "0 kg"
    if (rows.isEmpty()) return "0 kg"
    val bySatuan = LinkedHashMap<String, Double>()
    rows.forEach { row ->
        val satuan = row.text("satuan").trim().ifEmpty { "kg" }
        bySatuan[satuan] = (bySatuan[satuan] ?: 0.0) + row.num("kuantitas")
    }
    if (bySatuan.size == 1) {
        val (satuan, total) = bySatuan.entries.first()
        return "${formatAngka(total)} $satuan"
    }
    val konversi = mapOf("kg" to 1.0, "kuintal" to 100.0, "ton" to 1000.0)
    if (bySatuan.keys.all { it.lowercase() in konversi }) {
        val totalKg = bySatuan.entries.sumOf { (s, v) -> v * (konversi[s.lowercase()] ?: 1.0) }
        return "${formatAngka(totalKg)} kg"
    }
    return bySatuan.entries.joinToString(" • ") { (s, v) -> "${formatAngka(v)} $s" }
}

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

/** Waktu lengkap UTC, sejajar dengan new Date().toISOString() di web. */
fun nowStamp(): String {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
    fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return fmt.format(java.util.Date())
}

// ============ RIWAYAT GABUNGAN (HOME) ============

data class HistoryItem(
    val type: String, // aktivitas | panen | jual | lahan
    val tanggal: String,
    val title: String,
    val subtitle: String,
    val amount: Double?,
    val detail: String? = null,
    /** Kunci urut sekunder (id record berbasis waktu pembuatan); tidak ditampilkan. */
    val sortId: Long = 0,
)

fun buildCombinedHistory(data: JSONObject): List<HistoryItem> {
    val items = mutableListOf<HistoryItem>()
    val lahanList = data.optJSONArray(Collections.LAHAN)?.objects() ?: emptyList()
    val musimList = data.optJSONArray(Collections.MUSIM)?.objects() ?: emptyList()
    fun lahanOf(id: Long) = lahanList.find { it.idOf() == id }
    fun musimOf(id: Long) = musimList.find { it.idOf() == id }
    val sapById = data.optJSONArray(Collections.SAPROTAN)?.objects()
        ?.associateBy { it.idOf() } ?: emptyMap()

    data.optJSONArray(Collections.AKTIVITAS)?.objects()?.forEach { a ->
        val m = musimOf(toNumber(a.opt("musimId")).toLong()) ?: return@forEach
        val l = lahanOf(toNumber(m.opt("lahanId")).toLong()) ?: return@forEach
        val jumlah = a.num("jumlah")
        val subtitle = buildString {
            append(l.text("nama"))
            if (a.text("sarana").isNotEmpty()) append(" · ").append(a.text("sarana"))
            if (jumlah != 0.0) append(" · ").append(jsNumber(jumlah)).append(" ").append(a.text("satuan"))
        }
        // Nilai yang tampil = tunai/upah + stok terpakai, sama dengan kartu & Laporan.
        val sid = a.optLong("saprotanId")
        val nilaiStok = if (sid > 0) {
            a.num("saprotanJumlah") * (sapById[sid]?.num("harga") ?: 0.0)
        } else {
            0.0
        }
        items += HistoryItem(
            "aktivitas",
            a.text("tanggal"),
            a.text("jenis") + if (a.text("kategori").isNotEmpty()) " · " + a.text("kategori") else "",
            subtitle,
            a.num("nominal") + nilaiStok,
            sortId = a.idOf(),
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
            sortId = p.idOf(),
        )
        salesOf(p).forEach { s ->
            if (s.num("hargaSatuan") <= 0 && s.text("tglJual").isEmpty()) return@forEach
            items += HistoryItem(
                "jual",
                s.text("tglJual").ifEmpty { p.text("tglJual") }.ifEmpty { p.text("tglPanen") },
                "Jual " + (m?.text("komoditas") ?: ""),
                s.text("pembeli").ifEmpty { "-" } + " · " + jsNumber(s.num("kuantitasJual")) + " " +
                    satuanJualOf(s, p) + " × " + formatRupiah(s.num("hargaSatuan")),
                s.num("kuantitasJual") * s.num("hargaSatuan"),
                sortId = s.optLong("id", p.idOf()),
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
            sortId = l.idOf(),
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
            sortId = m.idOf(),
        )
        if (m.text("tglSelesai").isNotEmpty()) {
            items += HistoryItem(
                "lahan",
                m.text("tglSelesai"),
                "Musim selesai",
                m.text("komoditas").ifEmpty { "-" } + (l?.let { " · " + it.text("nama") } ?: ""),
                null,
                sortId = m.idOf(),
            )
        }
    }

    data.optJSONArray(Collections.RIWAYAT_STOK)?.objects()?.forEach { m ->
        val sidMov = m.optLong("saprotanId")
        if (sidMov > 0 && sidMov !in sapById) return@forEach
        items += HistoryItem(
            "saprotan",
            m.text("tanggal").ifEmpty { today() }.take(10),
            m.text("nama").ifEmpty { "Saprotan" },
            (if (m.text("jenis") == "masuk") "Stok masuk" else "Koreksi stok") +
                m.text("kategori").let { if (it.isNotEmpty()) " · $it" else "" },
            m.num("totalHarga"),
            detail = jsNumber(m.num("jumlah")) + " " + m.text("satuan"),
            sortId = m.idOf(),
        )
    }

    // Urut utama tanggal; pada tanggal yang sama yang paling baru dicatat
    // (id terbesar, berbasis waktu pembuatan) tampil lebih dulu.
    return items.sortedWith(
        compareByDescending<HistoryItem> { it.tanggal }.thenByDescending { it.sortId },
    )
}

// ============ EKSPOR CSV (sama dengan buildCsv di web) ============

/**
 * Escape satu bidang CSV (RFC 4180). Bila [spreadsheetText] dan teks diawali
 * =, +, -, atau @ (setelah spasi/tab), tambahkan awalan ' agar tidak dibaca
 * sebagai rumus spreadsheet (formula injection).
 */
fun csvEscape(value: String, spreadsheetText: Boolean = false): String {
    var v = value
    if (spreadsheetText && v.trimStart(' ', '\t').firstOrNull() in listOf('=', '+', '-', '@')) {
        v = "'" + v
    }
    return if (v.contains(',') || v.contains('"') || v.contains('\n') || v.contains('\r')) {
        "\"" + v.replace("\"", "\"\"") + "\""
    } else {
        v
    }
}

private fun csvRow(fields: List<String>): String = fields.joinToString(",")

/** CSV satu entitas (lahan/aktivitas/panen/saprotan), BOM UTF-8 + CRLF. */
fun buildCsv(data: JSONObject, kind: String): String {
    val lines = mutableListOf<String>()
    when (kind) {
        "lahan" -> {
            lines += csvRow(listOf("nama", "luas", "lokasi", "dibuat"))
            data.optJSONArray(Collections.LAHAN)?.objects()?.forEach { l ->
                lines += csvRow(
                    listOf(
                        csvEscape(l.text("nama"), true),
                        jsNumber(l.num("luas")),
                        csvEscape(l.text("lokasi"), true),
                        csvEscape(l.text("createdAt")),
                    )
                )
            }
        }
        "aktivitas" -> {
            lines += csvRow(listOf("tanggal", "jenis", "kategori", "sarana", "jumlah", "satuan", "nominal", "catatan", "lahan", "komoditas"))
            data.optJSONArray(Collections.AKTIVITAS)?.objects()?.forEach { a ->
                val m = musimById(data, a.optLong("musimId"))
                val l = m?.let { lahanById(data, it.optLong("lahanId")) }
                lines += csvRow(
                    listOf(
                        csvEscape(a.text("tanggal")),
                        csvEscape(a.text("jenis"), true),
                        csvEscape(a.text("kategori"), true),
                        csvEscape(a.text("sarana"), true),
                        jsNumber(a.num("jumlah")),
                        csvEscape(a.text("satuan"), true),
                        jsNumber(a.num("nominal")),
                        csvEscape(a.text("catatan"), true),
                        csvEscape(l?.text("nama") ?: "-", true),
                        csvEscape(m?.text("komoditas") ?: "-", true),
                    )
                )
            }
        }
        "panen" -> {
            lines += csvRow(listOf("tanggal", "komoditas", "lahan", "kuantitas", "satuan", "terjual", "jumlah_pembeli", "pendapatan"))
            data.optJSONArray(Collections.PANEN)?.objects()?.forEach { p ->
                val m = musimById(data, p.optLong("musimId"))
                val l = m?.let { lahanById(data, it.optLong("lahanId")) }
                lines += csvRow(
                    listOf(
                        csvEscape(p.text("tglPanen")),
                        csvEscape(m?.text("komoditas") ?: "-", true),
                        csvEscape(l?.text("nama") ?: "-", true),
                        jsNumber(p.num("kuantitas")),
                        csvEscape(p.text("satuan"), true),
                        jsNumber(terjualOf(p)),
                        jsNumber(salesOf(p).size.toDouble()),
                        jsNumber(pendapatanOf(p)),
                    )
                )
            }
        }
        "saprotan" -> {
            lines += csvRow(listOf("nama", "kategori", "satuan", "harga", "stok_efektif", "stok_minimal", "stok_kapasitas", "diperbarui"))
            data.optJSONArray(Collections.SAPROTAN)?.objects()?.forEach { r ->
                lines += csvRow(
                    listOf(
                        csvEscape(r.text("nama"), true),
                        csvEscape(r.text("kategori"), true),
                        csvEscape(r.text("satuan"), true),
                        jsNumber(r.num("harga")),
                        jsNumber(stokEfektifSaprotan(data, r)),
                        jsNumber(r.num("stokMin")),
                        jsNumber(saprotanKapasitasOf(r)),
                        csvEscape(r.text("updatedAt").ifEmpty { r.text("createdAt") }),
                    )
                )
            }
        }
        else -> return "\uFEFF"
    }
    return "\uFEFF" + lines.joinToString("\r\n") + "\r\n"
}
