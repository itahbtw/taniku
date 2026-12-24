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
private val JENIS_AKTIVITAS = listOf(
    "Pemupukan", "Penyiangan", "Penyemprotan", "Pengairan", "Penanaman", "Lainnya",
)
private val KATEGORI_BIAYA = listOf(
    "Benih", "Pupuk", "Pestisida", "Tenaga kerja", "Alat", "Transportasi", "Lainnya",
)
private val SATUAN_AKTIVITAS = listOf("kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton")

/** Kategori biaya awal yang masuk akal untuk jenis aktivitas tertentu (form baru). */
private fun kategoriDefaultUntukJenis(jenis: String): String = when (jenis) {
    "Pemupukan" -> "Pupuk"
    "Penyemprotan", "Penyiangan" -> "Pestisida"
    "Penanaman" -> "Benih"
    "Pengairan" -> "Tenaga kerja"
    else -> KATEGORI_BIAYA.first()
}

// ============ FORM LAHAN ============

@Composable
fun LahanFormDialog(repo: TanikuRepository, editId: Long?, onDismiss: () -> Unit) {
    val existing = remember(editId) { editId?.let { repo.lahanById(it) } }
    var nama by rememberSaveable { mutableStateOf(existing?.text("nama") ?: "") }
    var luas by rememberSaveable {
        mutableStateOf(existing?.num("luas")?.takeIf { it > 0 }?.let { jsNumber(it) } ?: "")
    }
    var lokasi by rememberSaveable { mutableStateOf(existing?.text("lokasi") ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    FormDialog(
        title = if (editId != null) "Edit Lahan" else "Tambah Lahan",
        onDismiss = onDismiss,
        onDelete = if (editId != null) ({ showDeleteConfirm = true }) else null,
    ) {
        if (showDeleteConfirm && editId != null) {
            val musimList = repo.lahanMusim(editId)
            val musimIds = musimList.map { it.idOf() }.toSet()
            val ikutan = buildList {
                if (musimList.isNotEmpty()) add("${musimList.size} musim tanam")
                val aktivitas = repo.aktivitasList().count { it.optLong("musimId") in musimIds }
                val panen = repo.panenList().count { it.optLong("musimId") in musimIds }
                if (aktivitas > 0) add("$aktivitas aktivitas")
                if (panen > 0) add("$panen data panen")
            }
            val adaMusimAktif = musimList.any { it.optString("status") == "aktif" }
            val pesan = if (ikutan.isEmpty()) {
                "Hapus lahan \"${nama}\"? Tindakan ini tidak bisa dibatalkan."
            } else {
                "Hapus lahan \"${nama}\" beserta ${ikutan.joinToString(", ")}? Tindakan ini tidak bisa dibatalkan."
            } + if (adaMusimAktif) {
                "\n\nTutup musim tanam yang masih aktif terlebih dahulu sebelum menghapus lahan ini."
            } else {
                ""
            }
            ConfirmDialog(
                title = "Hapus Lahan?",
                message = pesan,
                confirmText = "Hapus Lahan",
                confirmEnabled = !adaMusimAktif,
                onConfirm = {
                    val errorHapus = repo.deleteLahan(editId)
                    if (errorHapus != null) {
                        repo.message(errorHapus, com.taniku.app.data.ToastType.ERROR)
                    } else {
                        onDismiss()
                    }
                },
                onDismiss = { showDeleteConfirm = false },
            )
        }

        LabeledField("Nama Lahan *", nama, { nama = it }, placeholder = "Contoh: Kebun Cabai Wonorejo")
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledField(
                "Luas (m²) *", luas, { luas = it },
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number,
            )
            LabeledField(
                "Lokasi *", lokasi, { lokasi = it },
                modifier = Modifier.weight(1f),
                placeholder = "Desa, Kec.",
            )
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
                val message = repo.saveLahan(editId, nama, parseNumber(luas), lokasi)
                if (message == null) onDismiss() else error = message
            },
        )
    }
}

// ============ FORM MUSIM ============

@Composable
fun MusimFormDialog(repo: TanikuRepository, lahanId: Long, onDismiss: () -> Unit) {
    val lahan = remember(lahanId) { repo.lahanById(lahanId) }
    var komoditasPilihan by rememberSaveable { mutableStateOf("") }
    var komoditasLainnya by rememberSaveable { mutableStateOf("") }
    var tglMulai by rememberSaveable { mutableStateOf(today()) }
    var error by remember { mutableStateOf<String?>(null) }

    FormDialog(title = "Buat Musim Tanam", onDismiss = onDismiss) {
        Text(
            "Lahan: ${lahan?.text("nama") ?: "-"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        SelectField(
            label = "Komoditas *",
            options = KOMODITAS_PILIHAN.map { it to it },
            selected = komoditasPilihan,
            onSelect = {
                komoditasPilihan = it
                if (it != "Lainnya") komoditasLainnya = ""
            },
        )
        if (komoditasPilihan == "Lainnya") {
            Spacer(Modifier.height(4.dp))
            LabeledField(
                "Nama komoditas *",
                komoditasLainnya,
                { komoditasLainnya = it },
                placeholder = "Contoh: Kacang Panjang",
            )
        }
        Spacer(Modifier.height(4.dp))
        DateField("Tanggal Mulai *", tglMulai, { tglMulai = it }, maxToday = true)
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
                val komoditas =
                    if (komoditasPilihan == "Lainnya") komoditasLainnya else komoditasPilihan
                val message = repo.saveMusim(lahanId, komoditas, tglMulai)
                if (message == null) onDismiss() else error = message
            },
        )
    }
}

// ============ FORM AKTIVITAS ============

@Composable
fun AktivitasFormDialog(
    repo: TanikuRepository,
    editId: Long?,
    onDismiss: () -> Unit,
    onNavigateLahan: () -> Unit = {},
) {
    val existing = remember(editId) { editId?.let { repo.aktivitasById(it) } }
    val activeMusimList = remember(editId) {
        val active = repo.musimList().filter { it.text("status") == "aktif" }
        val edited = existing?.let { a -> repo.musimById(a.optLong("musimId")) }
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

    var musimId by rememberSaveable {
        mutableStateOf((existing?.optLong("musimId") ?: activeMusimList.first().optLong("id")).toString())
    }
    var tanggal by rememberSaveable { mutableStateOf(existing?.text("tanggal") ?: today()) }
    val existingJenis = existing?.text("jenis").orEmpty()
    val existingKategori = existing?.text("kategori").orEmpty()
    val jenisCustom = existing != null && existingJenis.isNotEmpty() && existingJenis !in JENIS_AKTIVITAS
    val kategoriCustom = existing != null && existingKategori.isNotEmpty() && existingKategori !in KATEGORI_BIAYA
    var jenis by rememberSaveable {
        mutableStateOf(
            when {
                jenisCustom -> "Lainnya"
                existingJenis.isNotEmpty() -> existingJenis
                else -> JENIS_AKTIVITAS.first()
            },
        )
    }
    var jenisLain by rememberSaveable { mutableStateOf(if (jenisCustom) existingJenis else "") }
    var kategori by rememberSaveable {
        mutableStateOf(
            when {
                kategoriCustom -> "Lainnya"
                existingKategori.isNotEmpty() -> existingKategori
                else -> kategoriDefaultUntukJenis(JENIS_AKTIVITAS.first())
            },
        )
    }
    var kategoriLain by rememberSaveable { mutableStateOf(if (kategoriCustom) existingKategori else "") }
    var sarana by rememberSaveable { mutableStateOf(existing?.text("sarana") ?: "") }
    var jumlah by rememberSaveable {
        mutableStateOf(existing?.num("jumlah")?.takeIf { it > 0 }?.let { jsNumber(it) } ?: "")
    }
    val existingSatuan = existing?.text("satuan").orEmpty()
    var satuanPilihan by rememberSaveable {
        mutableStateOf(
            when {
                existingSatuan in SATUAN_AKTIVITAS -> existingSatuan
                existingSatuan.isNotEmpty() -> "Lainnya"
                else -> SATUAN_AKTIVITAS.first()
            },
        )
    }
    var satuanLain by rememberSaveable {
        mutableStateOf(
            if (existingSatuan.isNotEmpty() && existingSatuan !in SATUAN_AKTIVITAS) existingSatuan else "",
        )
    }
    var nominal by rememberSaveable {
        mutableStateOf(existing?.num("nominal")?.takeIf { it > 0 }?.let { jsNumber(it) } ?: "")
    }
    var catatan by rememberSaveable { mutableStateOf(existing?.text("catatan") ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val saprotanList = remember { repo.saprotanList() }
    var saprotanId by rememberSaveable { mutableStateOf(existing?.optLong("saprotanId") ?: 0L) }
    val saprotanDipilih = saprotanList.firstOrNull { it.idOf() == saprotanId }
    val satuanEfektif = if (satuanPilihan == "Lainnya") satuanLain.trim() else satuanPilihan
    val kategoriEfektif = if (kategori == "Lainnya") kategoriLain.trim() else kategori
    val isTenagaKerja = sarana.lowercase().contains("tenaga kerja") ||
        sarana.trim().lowercase() == "tenaga"
    val jenisEfektif = if (jenis == "Lainnya") jenisLain.trim() else jenis
    val saprotanRelevan = saprotanUntukJenis(saprotanList, jenisEfektif)
    val saprotanAktif = saprotanId != 0L && saprotanRelevan.any { it.idOf() == saprotanId }
    val kategoriManualTerkunci = existing == null && !saprotanAktif &&
        (isTenagaKerja || jenisEfektif in listOf("Pemupukan", "Penyemprotan", "Penyiangan", "Penanaman", "Pengairan"))
    val kategoriTampil = when {
        saprotanAktif -> kategoriEfektif
        kategoriManualTerkunci && isTenagaKerja -> "Tenaga kerja"
        kategoriManualTerkunci -> kategoriDefaultUntukJenis(jenisEfektif)
        else -> kategoriEfektif
    }
    fun pilihSarana(value: String) {
        sarana = value
        val dipilih = saprotanList.firstOrNull { it.idOf() == saprotanId }
        if (dipilih != null && !value.trim().equals(dipilih.text("nama"), ignoreCase = true)) {
            saprotanId = 0L
        }
    }
    val saprotanCocok = saprotanList.firstOrNull {
        it.text("nama").equals(sarana.trim(), ignoreCase = true) &&
            it.text("satuan").equals(satuanEfektif, ignoreCase = true) &&
            satuanEfektif.isNotEmpty()
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    FormDialog(
        title = if (editId != null) "Edit Aktivitas" else "Catat Aktivitas",
        onDismiss = onDismiss,
        onDelete = if (editId != null) ({ showDeleteConfirm = true }) else null,
    ) {
        if (showDeleteConfirm && editId != null) {
            val lahan = repo.musimById(musimId.toLongOrNull() ?: 0L)?.let { repo.lahanById(it.optLong("lahanId")) }
            ConfirmDialog(
                title = "Hapus Aktivitas?",
                message = "Hapus aktivitas \"${jenisEfektif}\"${lahan?.let { " di " + it.text("nama") } ?: ""}? Tindakan ini tidak bisa dibatalkan.",
                confirmText = "Hapus Aktivitas",
                onConfirm = { repo.deleteAktivitas(editId); onDismiss() },
                onDismiss = { showDeleteConfirm = false },
            )
        }

        SelectField(
            label = "Lahan & Musim *",
            options = activeMusimList.map { it.optLong("id").toString() to musimLabel(it) },
            selected = musimId,
            onSelect = { musimId = it },
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectField(
                "Jenis Aktivitas *",
                JENIS_AKTIVITAS.map { it to it },
                jenis,
                { value ->
                    jenis = value
                    if (existing == null && value in listOf("Pemupukan", "Penyemprotan", "Penyiangan", "Penanaman", "Pengairan")) {
                        kategori = kategoriDefaultUntukJenis(value)
                    }
                },
                modifier = Modifier.weight(1f),
            )
            DateField("Tanggal *", tanggal, { tanggal = it }, modifier = Modifier.weight(1f), maxToday = true)
        }
        if (jenis == "Lainnya") {
            Spacer(Modifier.height(4.dp))
            LabeledField("Tulis jenis aktivitas", jenisLain, { jenisLain = it })
        }
        Spacer(Modifier.height(4.dp))
        if (saprotanRelevan.isNotEmpty()) {
            SelectField(
                "Saprotan (dari stok)",
                listOf("0" to "Tidak pakai stok") +
                    saprotanRelevan.map {
                        it.idOf().toString() to "${it.text("nama")} — stok ${jsNumber(repo.stokTersediaUntukItem(it, existing))} ${it.text("satuan")}"
                    },
                if (saprotanRelevan.any { it.idOf() == saprotanDipilih?.idOf() }) {
                    (saprotanDipilih?.idOf() ?: 0L).toString()
                } else {
                    "0"
                },
                { value ->
                    val id = value.toLongOrNull() ?: 0L
                    saprotanId = id
                    val item = saprotanList.firstOrNull { it.idOf() == id }
                    if (item != null) {
                        sarana = item.text("nama")
                        val kategoriItem = item.text("kategori").trim()
                        val kategoriDikenal = KATEGORI_BIAYA.firstOrNull { it.equals(kategoriItem, ignoreCase = true) }
                        if (kategoriDikenal != null) {
                            kategori = kategoriDikenal
                        } else if (kategoriItem.isNotEmpty()) {
                            kategori = "Lainnya"
                            kategoriLain = kategoriItem
                        }
                        val satuanItem = item.text("satuan")
                        if (satuanItem in SATUAN_AKTIVITAS) {
                            satuanPilihan = satuanItem
                        } else {
                            satuanPilihan = "Lainnya"
                            satuanLain = satuanItem
                        }
                    }
                },
            )
            Spacer(Modifier.height(4.dp))
        }
        if (saprotanRelevan.isEmpty() && saprotanList.isNotEmpty() &&
            (jenisEfektif == "Pengairan" || jenisEfektif == "Panen")
        ) {
            Text(
                "Tidak ada saprotan terkait jenis ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!saprotanAktif) {
                LabeledField(
                    "Sarana",
                    sarana,
                    { pilihSarana(it) },
                    modifier = Modifier.weight(1f),
                    placeholder = "Pupuk Urea",
                )
            }
            LabeledField("Jumlah", jumlah, { jumlah = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
        }
        if (saprotanCocok != null && !isTenagaKerja) {
            val tersedia = repo.stokTersediaUntukItem(saprotanCocok, existing)
            val lewat = parseNumber(jumlah) > tersedia && parseNumber(jumlah) > 0
            Text(
                "Stok tersedia: ${jsNumber(tersedia)} ${saprotanCocok.text("satuan")}" +
                    if (lewat) " — jumlah melebihi stok!" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (lewat) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (!saprotanAktif) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectField(
                    "Satuan",
                    (SATUAN_AKTIVITAS + "Lainnya").map { it to it },
                    satuanPilihan,
                    { satuanPilihan = it },
                    modifier = Modifier.weight(1f),
                )
                if (kategoriManualTerkunci) {
                    LabeledField("Kategori Biaya *", kategoriTampil, {}, modifier = Modifier.weight(1f), readOnly = true)
                } else {
                    SelectField(
                        "Kategori Biaya *",
                        KATEGORI_BIAYA.map { it to it },
                        kategori,
                        { kategori = it },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (satuanPilihan == "Lainnya" && !saprotanAktif) {
            Spacer(Modifier.height(4.dp))
            LabeledField("Tulis satuan", satuanLain, { satuanLain = it }, placeholder = "mis. karung")
        }
        if (kategori == "Lainnya" && !saprotanAktif && !kategoriManualTerkunci) {
            Spacer(Modifier.height(4.dp))
            LabeledField("Tulis kategori biaya", kategoriLain, { kategoriLain = it })
        }
        Spacer(Modifier.height(4.dp))
        LabeledField(
            label = when {
                isTenagaKerja -> "Upah tenaga kerja (Rp) — isi 0 bila tenaga sendiri"
                saprotanCocok != null -> "Upah tenaga kerja (Rp) — opsional"
                else -> "Biaya (Rp) — isi 0 bila tanpa biaya"
            },
            value = nominal,
            onValueChange = { nominal = it },
            keyboardType = KeyboardType.Number,
            placeholder = if (saprotanCocok != null && !isTenagaKerja) "0" else "150000",
        )
        if (saprotanCocok != null && !isTenagaKerja) {
            Text(
                "Hanya upah — boleh kosong bila tanpa upah.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        LabeledField("Catatan", catatan, { catatan = it }, singleLine = false, placeholder = "Opsional")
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
                val fields = JSONObject().apply {
                    put("musimId", musimId.toLongOrNull() ?: 0L)
                    put("tanggal", tanggal)
                    put("jenis", if (jenis == "Lainnya") jenisLain.trim() else jenis)
                    put("sarana", sarana)
                    put("jumlah", parseNumber(jumlah))
                    put("satuan", if (satuanPilihan == "Lainnya") satuanLain.trim() else satuanPilihan)
                    put("kategori", kategoriTampil)
                    put("nominal", parseNumber(nominal))
                    put("catatan", catatan)
                }
                val message = repo.saveAktivitas(editId, fields)
                if (message == null) onDismiss() else error = message
            },
        )
    }
}

// ============ FORM PANEN & PENJUALAN ============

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

@Composable
fun MusimSwitcherDialog(
    repo: TanikuRepository,
    onDismiss: () -> Unit,
    onCreateMusim: (Long) -> Unit,
) {
    val lahanList = repo.lahanList()
    FormDialog(title = "Pilih Lahan & Musim Aktif", onDismiss = onDismiss) {
        if (lahanList.isEmpty()) {
            EmptyState("Belum ada lahan", "Tambahkan lahan dulu di menu Lahan.", "🌱")
        } else {
            lahanList.forEach { lahan ->
                val aktif = repo.lahanMusim(lahan.idOf()).find { it.text("status") == "aktif" }
                Surface(
                    onClick = {
                        if (aktif != null) {
                            repo.selectMusim(aktif.optLong("id"))
                            onDismiss()
                        } else {
                            onDismiss()
                            onCreateMusim(lahan.idOf())
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (aktif != null && aktif.optLong("id") == repo.activeMusim()?.optLong("id")) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lahan.text("nama"), fontWeight = FontWeight.SemiBold)
                            Text(
                                if (aktif != null) {
                                    "${aktif.text("komoditas")} · mulai ${formatTanggal(aktif.text("tglMulai"))}"
                                } else {
                                    "Belum ada musim aktif"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(if (aktif != null) "›" else "+ Buat", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))
            Text(
                "Data di Beranda (biaya, panen, laba) mengikuti musim yang dipilih.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
