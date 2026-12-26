package com.taniku.app.data

import org.json.JSONObject

data class PricePoint(
    val tanggal: String,
    val harga: Double,
    val label: String,
)

data class AnalitikPanen(
    val hasData: Boolean,
    val satuan: String,
    val totalPanen: Double,
    val hpp: Long?,
    val avgHarga: Long?,
    val minHarga: Double?,
    val maxHarga: Double?,
    val marginPct: Int?,
    val points: List<PricePoint>,
)

/**
 * Menghitung analitik panen & tren harga secara murni (tanpa dependensi Android).
 * Rumus dan semantik dijaga identik dengan `hitungAnalitikPanen` di web
 * (`web/js/parts/15-render-laporan.js`), dikunci oleh `tests/fixtures/analitik-contract.json`.
 */
fun hitungAnalitikPanen(
    panenList: List<JSONObject>,
    biaya: Double,
    pendapatan: Double,
    laba: Double,
): AnalitikPanen {
    val totalPanen = panenList.sumOf { it.optDouble("kuantitas", 0.0).takeIf { v -> !v.isNaN() } ?: 0.0 }
    val satuan = panenList.firstOrNull()?.text("satuan")?.ifEmpty { "kg" } ?: "kg"
    var sumQty = 0.0
    var sumVal = 0.0
    var minHarga: Double? = null
    var maxHarga: Double? = null
    val points = mutableListOf<PricePoint>()

    panenList.forEach { p ->
        val tglPanen = p.text("tglPanen")
        salesOf(p).forEach { s ->
            val qty = s.optDouble("kuantitasJual", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val harga = s.optDouble("hargaSatuan", 0.0).takeIf { !it.isNaN() } ?: 0.0
            if (qty > 0 && harga > 0) {
                sumQty += qty
                sumVal += qty * harga
                if (minHarga == null || harga < minHarga!!) minHarga = harga
                if (maxHarga == null || harga > maxHarga!!) maxHarga = harga
                points += PricePoint(
                    tanggal = s.text("tglJual").ifEmpty { tglPanen },
                    harga = harga,
                    label = s.text("pembeli").ifEmpty { "Pembeli" },
                )
            }
        }
    }

    points.sortBy { it.tanggal }

    return AnalitikPanen(
        hasData = totalPanen > 0 || points.isNotEmpty(),
        satuan = satuan,
        totalPanen = totalPanen,
        hpp = if (totalPanen > 0) Math.round(biaya / totalPanen) else null,
        avgHarga = if (sumQty > 0) Math.round(sumVal / sumQty) else null,
        minHarga = minHarga,
        maxHarga = maxHarga,
        marginPct = if (pendapatan > 0) Math.round((laba / pendapatan) * 100.0).toInt() else null,
        points = points,
    )
}
