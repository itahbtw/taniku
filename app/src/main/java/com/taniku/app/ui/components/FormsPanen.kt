package com.taniku.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.idOf
import com.taniku.app.data.saprotanUntukJenis
import com.taniku.app.data.jsNumber
import com.taniku.app.data.konversiJumlah
import com.taniku.app.data.num
import com.taniku.app.data.salesOf
import com.taniku.app.data.today
import com.taniku.app.data.text
import org.json.JSONObject
import com.taniku.app.data.activeMusim
import com.taniku.app.data.aktivitasById
import com.taniku.app.data.aktivitasList
import com.taniku.app.data.deleteAktivitas
import com.taniku.app.data.deleteLahan
import com.taniku.app.data.deletePanen
import com.taniku.app.data.lahanById
import com.taniku.app.data.lahanList
import com.taniku.app.data.lahanMusim
import com.taniku.app.data.musimById
import com.taniku.app.data.musimList
import com.taniku.app.data.panenById
import com.taniku.app.data.panenList
import com.taniku.app.data.resetPenjualan
import com.taniku.app.data.saprotanList
import com.taniku.app.data.saveAktivitas
import com.taniku.app.data.saveLahan
import com.taniku.app.data.saveMusim
import com.taniku.app.data.savePanen
import com.taniku.app.data.selectMusim
import com.taniku.app.data.stokTersediaUntukItem



private val SATUAN_PANEN = listOf("kg", "ton", "kuintal", "ikat")

private val saleRowSaver = androidx.compose.runtime.saveable.Saver<
    androidx.compose.runtime.snapshots.SnapshotStateList<SaleRow>,
    List<Any>
>(
    save = { rows ->
        rows.flatMap { listOf<Any>(it.key, it.id ?: 0L, it.pembeli, it.tglJual, it.kuantitasJual, it.hargaSatuan, it.satuan) }
    },
    restore = { saved ->
        mutableStateListOf<SaleRow>().apply {
            saved.chunked(7).forEach { chunk ->
                val idValue = chunk.getOrNull(1) as? Long ?: 0L
                add(
                    SaleRow(
                        key = chunk.getOrNull(0) as? Long ?: 0L,
                        id = idValue.takeIf { it != 0L },
                        pembeli = chunk.getOrNull(2) as? String ?: "",
                        tglJual = chunk.getOrNull(3) as? String ?: "",
                        kuantitasJual = chunk.getOrNull(4) as? String ?: "",
                        hargaSatuan = chunk.getOrNull(5) as? String ?: "",
                        satuan = chunk.getOrNull(6) as? String ?: "",
                    ),
                )
            }
        }
    },
)

private data class SaleRow(
    val key: Long,
    val id: Long?,
    val pembeli: String = "",
    val tglJual: String = "",
    val kuantitasJual: String = "",
    val hargaSatuan: String = "",
    val satuan: String = "",
)
private val JENIS_AKTIVITAS = listOf(
    "Pemupukan", "Penyiangan", "Penyemprotan", "Pengairan", "Penanaman", "Lainnya",
)
private val KATEGORI_BIAYA = listOf(
    "Benih", "Pupuk", "Pestisida", "Tenaga kerja", "Alat", "Transportasi", "Lainnya",
)
private val SATUAN_AKTIVITAS = listOf("kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton")

@Composable
fun PanenFormDialog(
    repo: TanikuRepository,
    editId: Long?,
    onDismiss: () -> Unit,
    onNavigateLahan: () -> Unit = {},
) {
    val existing = remember(editId) { editId?.let { repo.panenById(it) } }
    val activeMusimList = remember(editId) {
        val active = repo.musimList().filter { it.text("status") == "aktif" }
        val edited = existing?.let { p -> repo.musimById(p.optLong("musimId")) }
        if (edited != null && active.none { it.optLong("id") == edited.optLong("id") }) {
            listOf(edited) + active
        } else active
    }

    if (activeMusimList.isEmpty()) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Belum ada musim tanam aktif") },
            text = {
                Text(
                    if (repo.lahanList().isEmpty()) {
                        "Tambahkan lahan dan musim tanam dulu di menu Lahan."
                    } else {
                        "Buat musim tanam dulu di menu Lahan."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { onDismiss(); onNavigateLahan() }) { Text("Kelola Lahan") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        )
        return
    }

    fun musimLabel(m: JSONObject): String {
        val lahan = repo.lahanById(m.optLong("lahanId"))
        return "${m.text("komoditas")} · ${lahan?.text("nama") ?: "-"}"
    }

    val existingSales = remember(editId) { existing?.let { salesOf(it) } ?: emptyList() }
    val hasExistingSales = existingSales.isNotEmpty()

    var musimId by rememberSaveable {
        mutableStateOf((existing?.optLong("musimId") ?: activeMusimList.first().optLong("id")).toString())
    }
    var tglPanen by rememberSaveable { mutableStateOf(existing?.text("tglPanen") ?: today()) }
    var kuantitas by rememberSaveable {
        mutableStateOf(existing?.num("kuantitas")?.takeIf { it > 0 }?.let { jsNumber(it) } ?: "")
    }
    val satuanOptions = remember(existing) {
        val list = SATUAN_PANEN.toMutableList()
        val selected = existing?.text("satuan").orEmpty()
        if (selected.isNotEmpty() && selected !in list) list.add(selected)
        list
    }
    var satuan by rememberSaveable { mutableStateOf(existing?.text("satuan") ?: satuanOptions.first()) }
    var sudahDijual by rememberSaveable { mutableStateOf(hasExistingSales) }
    val rows = rememberSaveable(inputs = arrayOf(editId), saver = saleRowSaver) {
        mutableStateListOf<SaleRow>().apply {
            existingSales.forEachIndexed { index, sale ->
                add(
                    SaleRow(
                        key = index.toLong(),
                        id = sale.optLong("id").takeIf { it != 0L },
                        pembeli = sale.text("pembeli"),
                        tglJual = sale.text("tglJual").ifEmpty { today() },
                        kuantitasJual = sale.num("kuantitasJual").takeIf { it > 0 }?.let { jsNumber(it) } ?: "",
                        hargaSatuan = sale.num("hargaSatuan").takeIf { it > 0 }?.let { jsNumber(it) } ?: "",
                        satuan = sale.text("satuan").ifEmpty { satuan },
                    ),
                )
            }
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val totalQty = rows.sumOf {
        konversiJumlah(parseNumber(it.kuantitasJual), it.satuan.ifEmpty { satuan }, satuan) ?: 0.0
    }
    val totalRupiah = rows.sumOf { parseNumber(it.kuantitasJual) * parseNumber(it.hargaSatuan) }
    val sisa = parseNumber(kuantitas) - totalQty
    val satuanLain = rows
        .filter { konversiJumlah(parseNumber(it.kuantitasJual), it.satuan.ifEmpty { satuan }, satuan) == null }
        .groupBy { it.satuan.ifEmpty { satuan } }
        .mapValues { (_, list) -> list.sumOf { parseNumber(it.kuantitasJual) } }

    fun addRow() {
        val sisaSekarang = parseNumber(kuantitas) - rows.sumOf {
            konversiJumlah(parseNumber(it.kuantitasJual), it.satuan.ifEmpty { satuan }, satuan) ?: 0.0
        }
        rows.add(
            SaleRow(
                key = (rows.maxOfOrNull { it.key } ?: -1L) + 1,
                id = null,
                tglJual = today(),
                kuantitasJual = if (sisaSekarang > 0) jsNumber(sisaSekarang) else "",
                satuan = satuan,
            ),
        )
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    FormDialog(
        title = if (editId != null) "Edit Panen & Penjualan" else "Catat Panen & Penjualan",
        onDismiss = onDismiss,
        onDelete = if (editId != null) ({ showDeleteConfirm = true }) else null,
    ) {
        if (showDeleteConfirm && editId != null) {
            val musim = repo.musimById(musimId.toLongOrNull() ?: 0L)
            val lahan = musim?.let { repo.lahanById(it.optLong("lahanId")) }
            ConfirmDialog(
                title = "Hapus Data Panen?",
                message = "Hapus data panen ${musim?.text("komoditas") ?: ""} tanggal ${formatTanggal(tglPanen)}" +
                    (lahan?.let { " di " + it.text("nama") } ?: "") + "? Tindakan ini tidak bisa dibatalkan.",
                confirmText = "Hapus Panen",
                onConfirm = { repo.deletePanen(editId); onDismiss() },
                onDismiss = { showDeleteConfirm = false },
            )
        }

        SelectField(
            "Lahan & Musim *",
            activeMusimList.map { it.optLong("id").toString() to musimLabel(it) },
            musimId,
            { musimId = it },
        )
        Spacer(Modifier.height(4.dp))
        SectionTitle("Data Panen")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("Tanggal Panen *", tglPanen, { tglPanen = it }, modifier = Modifier.weight(1f), maxToday = true)
            LabeledField(
                "Kuantitas *", kuantitas, { kuantitas = it },
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Decimal,
                placeholder = "1000",
            )
        }
        Spacer(Modifier.height(4.dp))
        SelectField(
            "Satuan *",
            satuanOptions.map { it to it },
            satuan,
            { satuan = it },
            enabled = !hasExistingSales,
        )
        if (hasExistingSales) {
            Text(
                "Satuan tidak bisa diubah karena sudah ada penjualan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(4.dp))
        SectionTitle("Penjualan")
        if (!hasExistingSales) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = sudahDijual, onCheckedChange = { checked ->
                    sudahDijual = checked
                    if (checked && rows.isEmpty()) addRow()
                })
                Text("Jual sekarang / sudah dijual", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Text(
                "Sudah dijual ke ${rows.size} pembeli · total ${formatRupiah(totalRupiah)}. " +
                    "Ubah rincian di bawah bila ada perubahan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (sudahDijual) {
            rows.forEachIndexed { index, row ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Pembeli ${index + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { rows.removeAt(index) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Hapus pembeli")
                            }
                        }
                        LabeledField("Pembeli *", row.pembeli, { rows[index] = row.copy(pembeli = it) }, placeholder = "Nama pembeli / pengepul")
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DateField(
                                "Tanggal Jual *", row.tglJual, { rows[index] = row.copy(tglJual = it) },
                                modifier = Modifier.weight(1f), maxToday = true, minValue = tglPanen,
                            )
                            LabeledField(
                                "Kuantitas *", row.kuantitasJual, { rows[index] = row.copy(kuantitasJual = it) },
                                modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        SelectField(
                            "Satuan jual", SATUAN_PANEN.map { it to it }, row.satuan.ifEmpty { satuan },
                            { rows[index] = row.copy(satuan = it) },
                        )
                        Spacer(Modifier.height(4.dp))
                        LabeledField(
                            "Harga per ${row.satuan.ifEmpty { satuan }} (Rp) *", row.hargaSatuan,
                            { rows[index] = row.copy(hargaSatuan = it) },
                            keyboardType = KeyboardType.Number, placeholder = "5500",
                        )
                    }
                }
            }
            TextButton(onClick = { addRow() }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Tambah pembeli")
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(10.dp)) {
                    SummaryRow("Total kuantitas", "${formatAngka(totalQty)} $satuan")
                    SummaryRow("Total penjualan", formatRupiah(totalRupiah))
                    SummaryRow("Sisa setelah dijual", "${formatAngka(kotlin.math.max(0.0, sisa))} $satuan")
                    if (satuanLain.isNotEmpty()) {
                        Text(
                            "Satuan lain tidak dihitung ke sisa: " +
                                satuanLain.entries.joinToString(" + ") { (u, v) -> "${formatAngka(v)} $u" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (sisa < -1e-9) {
                        Text(
                            "Total kuantitas melebihi hasil panen.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (hasExistingSales && editId != null) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Batalkan semua penjualan")
                }
            }
        }

        if (error != null) {
            Text(
                error!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        DialogActions(
            onCancel = onDismiss,
            onSubmit = {
                val salesJson = rows.map { row ->
                    JSONObject().apply {
                        put("id", row.id ?: JSONObject.NULL)
                        put("tglJual", row.tglJual)
                        put("pembeli", row.pembeli)
                        put("kuantitasJual", parseNumber(row.kuantitasJual))
                        put("hargaSatuan", parseNumber(row.hargaSatuan))
                        put("satuan", row.satuan.ifEmpty { satuan })
                    }
                }
                val message = repo.savePanen(
                    editId = editId,
                    musimId = musimId.toLongOrNull() ?: 0L,
                    tglPanen = tglPanen,
                    kuantitas = parseNumber(kuantitas),
                    satuan = satuan,
                    sudahDijual = sudahDijual,
                    salesRows = salesJson,
                )
                if (message == null) onDismiss() else error = message
            },
        )
    }

    if (confirmReset && editId != null) {
        ConfirmDialog(
            title = "Batalkan Semua Penjualan?",
            message = "Semua catatan pembeli untuk panen ini akan dihapus dan hasil panen dianggap belum dijual.",
            confirmText = "Batalkan Penjualan",
            onConfirm = {
                repo.resetPenjualan(editId)
                onDismiss()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

// ============ DIALOG PILIH MUSIM ============
