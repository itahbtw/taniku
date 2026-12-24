package com.taniku.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.sortSaprotanByUpdated
import com.taniku.app.data.jsNumber
import com.taniku.app.data.idOf
import com.taniku.app.data.num
import com.taniku.app.data.text
import com.taniku.app.ui.components.ConfirmDialog
import com.taniku.app.ui.components.RowIconButton
import com.taniku.app.ui.components.SelectionBar
import com.taniku.app.ui.components.DialogActions
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.FormDialog
import com.taniku.app.ui.components.LabeledField
import org.json.JSONObject
import com.taniku.app.ui.components.PageTitle
import com.taniku.app.ui.components.SearchField
import com.taniku.app.ui.components.SelectField
import com.taniku.app.ui.components.groupedShape
import com.taniku.app.ui.components.tebal
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.taniku.app.ui.components.BackToTopButton
import com.taniku.app.ui.components.parseNumberOrNull
import com.taniku.app.ui.components.Chip
import com.taniku.app.ui.components.selectedCardBorderWidth
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.deleteSaprotan
import com.taniku.app.data.saprotanById
import com.taniku.app.data.saprotanKapasitas
import com.taniku.app.data.saprotanLinkedCount
import com.taniku.app.data.saprotanList
import com.taniku.app.data.saveSaprotan
import com.taniku.app.data.stokEfektif
import com.taniku.app.data.tambahStokSaprotan

private val KATEGORI_SAPROTAN = listOf("Pupuk", "Pestisida", "Benih", "Alat", "Lainnya")
private val SATUAN_SAPROTAN = listOf("kg", "batang", "biji", "liter", "karung", "roll", "unit", "ton", "gram")

@Composable
internal fun SaprotanFormDialog(
    repo: TanikuRepository,
    editId: Long?,
    onDismiss: () -> Unit,
) {
    val existing = remember(editId) { editId?.let { repo.saprotanById(it) } }
    var nama by rememberSaveable { mutableStateOf(existing?.text("nama") ?: "") }
    val existingKategori = existing?.text("kategori") ?: "Pupuk"
    var kategoriPilihan by rememberSaveable {
        mutableStateOf(if (existingKategori in KATEGORI_SAPROTAN) existingKategori else "Lainnya")
    }
    var kategoriLain by rememberSaveable {
        mutableStateOf(if (existingKategori in KATEGORI_SAPROTAN) "" else existingKategori)
    }
    val existingSatuan = existing?.text("satuan") ?: "kg"
    var satuanPilihan by rememberSaveable {
        mutableStateOf(if (existingSatuan in SATUAN_SAPROTAN) existingSatuan else "Lainnya")
    }
    var satuanLain by rememberSaveable {
        mutableStateOf(if (existingSatuan in SATUAN_SAPROTAN) "" else existingSatuan)
    }
    var stok by rememberSaveable { mutableStateOf(existing?.let { repo.stokEfektif(it) }?.let { jsNumber(it) } ?: "") }
    var stokMin by rememberSaveable { mutableStateOf(existing?.num("stokMin")?.let { jsNumber(it) } ?: "") }
    var harga by rememberSaveable { mutableStateOf(existing?.num("harga")?.let { jsNumber(it) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val itemLama = remember(editId) { if (editId == null) repo.saprotanList() else emptyList() }
    var stokItemId by rememberSaveable { mutableStateOf(itemLama.firstOrNull()?.idOf()?.toString() ?: "") }
    var stokMasuk by rememberSaveable { mutableStateOf("") }
    var stokMasukHarga by rememberSaveable { mutableStateOf("") }
    var stokError by remember { mutableStateOf<String?>(null) }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    FormDialog(
        title = if (editId == null) "Tambah Saprotan" else "Edit Saprotan",
        onDismiss = onDismiss,
        onDelete = if (editId != null) ({ showDeleteConfirm = true }) else null,
    ) {
        if (showDeleteConfirm && editId != null) {
            val tertaut = repo.saprotanLinkedCount(editId)
            ConfirmDialog(
                title = "Hapus Saprotan?",
                message = "Hapus \"${nama}\" dari daftar stok?" +
                    if (tertaut > 0) {
                        "\n\n$tertaut aktivitas tercatat memakai saprotan ini; riwayat aktivitasnya tetap ada."
                    } else {
                        ""
                    },
                confirmText = "Hapus",
                onConfirm = { repo.deleteSaprotan(editId); onDismiss() },
                onDismiss = { showDeleteConfirm = false },
            )
        }

        if (editId == null && itemLama.isNotEmpty()) {
            Text(
                "Tambah stok item lama",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            SelectField(
                "Item",
                itemLama.map {
                    it.idOf().toString() to
                        "${it.text("nama")} · ${formatAngka(repo.stokEfektif(it))} ${it.text("satuan")}"
                },
                stokItemId,
                { stokItemId = it },
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledField(
                    "Jumlah masuk", stokMasuk, { stokMasuk = it },
                    modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal,
                )
                LabeledField(
                    "Harga beli", stokMasukHarga, { stokMasukHarga = it },
                    modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number,
                )
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val id = stokItemId.toLongOrNull() ?: 0L
                    val qty = parseNumberOrNull(stokMasuk) ?: 0.0
                    val hargaMasuk = parseNumberOrNull(stokMasukHarga) ?: 0.0
                    val message = repo.tambahStokSaprotan(id, qty, hargaMasuk)
                    if (message == null) onDismiss() else stokError = message
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Tambah stok")
            }
            if (stokError != null) {
                Text(
                    stokError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Atau buat item baru",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
        }
        LabeledField("Nama *", nama, { nama = it }, placeholder = "Contoh: Pupuk Urea")
        Spacer(Modifier.height(4.dp))
        SelectField(
            "Kategori",
            KATEGORI_SAPROTAN.map { it to it },
            kategoriPilihan,
            { value ->
                kategoriPilihan = value
                if (value != "Lainnya") kategoriLain = ""
            },
        )
        if (kategoriPilihan == "Lainnya") {
            Spacer(Modifier.height(4.dp))
            LabeledField("Nama kategori *", kategoriLain, { kategoriLain = it }, placeholder = "Contoh: Bahan bakar")
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectField(
                "Satuan *",
                (SATUAN_SAPROTAN + "Lainnya").map { it to it },
                satuanPilihan,
                { value ->
                    satuanPilihan = value
                    if (value != "Lainnya") satuanLain = ""
                },
                modifier = Modifier.weight(1f),
            )
            LabeledField("Harga", harga, { harga = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        if (satuanPilihan == "Lainnya") {
            Spacer(Modifier.height(4.dp))
            LabeledField("Satuan sendiri *", satuanLain, { satuanLain = it }, placeholder = "Contoh: sak")
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledField("Stok", stok, { stok = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            LabeledField("Stok minimum", stokMin, { stokMin = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        DialogActions(
            onCancel = onDismiss,
            onSubmit = {
                val message = repo.saveSaprotan(
                    editId = editId,
                    nama = nama,
                    kategori = if (kategoriPilihan == "Lainnya") kategoriLain.trim().ifEmpty { "Lainnya" } else kategoriPilihan,
                    satuan = if (satuanPilihan == "Lainnya") satuanLain.trim() else satuanPilihan,
                    stok = parseNumberOrNull(stok) ?: 0.0,
                    stokMin = parseNumberOrNull(stokMin) ?: 0.0,
                    harga = parseNumberOrNull(harga) ?: 0.0,
                )
                if (message == null) onDismiss() else error = message
            },
        )
    }
}
