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
