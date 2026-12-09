package com.taniku.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.jsNumber
import com.taniku.app.data.idOf
import com.taniku.app.data.num
import com.taniku.app.data.text
import com.taniku.app.ui.components.ConfirmDialog
import com.taniku.app.ui.components.DialogActions
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.FormDialog
import com.taniku.app.ui.components.LabeledField
import com.taniku.app.ui.components.PageTitle
import com.taniku.app.ui.components.SearchField
import com.taniku.app.ui.components.SelectField
import com.taniku.app.ui.components.groupedShape

private val KATEGORI_SAPROTAN = listOf("Pupuk", "Pestisida", "Benih", "Alat", "Lainnya")

@Composable
fun SaprotanScreen(repo: TanikuRepository, state: UiState) {
    val revision = state.revision
    var search by rememberSaveable { mutableStateOf("") }
    var filterKategori by rememberSaveable { mutableStateOf("") }
    var filterStok by rememberSaveable { mutableStateOf("") }
    var showFilter by remember { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<Long?>(null) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    var expandedHistoryId by rememberSaveable { mutableStateOf<Long?>(null) }

    val all = remember(revision) { repo.saprotanList() }
    val kategoriList = remember(revision) {
        all.map { it.text("kategori").trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val hasFilter = filterKategori.isNotEmpty() || filterStok.isNotEmpty()
    val filtered = remember(revision, search, filterKategori, filterStok) {
        val q = search.trim().lowercase()
        all.filter { row ->
            val cocokCari = q.isEmpty() || listOf(row.text("nama"), row.text("kategori"), row.text("satuan"))
                .joinToString(" ").lowercase().contains(q)
            val cocokKategori = filterKategori.isEmpty() ||
                row.text("kategori").equals(filterKategori, ignoreCase = true)
            val habis = row.num("stok") <= 0
            val menipis = !habis && row.num("stokMin") > 0 && row.num("stok") <= row.num("stokMin")
            val cocokStok = when (filterStok) {
                "menipis" -> menipis
                "habis" -> habis
                else -> true
            }
            cocokCari && cocokKategori && cocokStok
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageTitle("Saprotan")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SearchField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Cari saprotan...",
                modifier = Modifier.weight(1f),
            )
            com.taniku.app.ui.components.FilterButton(active = hasFilter, onClick = { showFilter = true })
            Button(
                onClick = { editId = null; showForm = true },
                modifier = Modifier.height(52.dp),
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(androidx.compose.material3.ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(androidx.compose.material3.ButtonDefaults.IconSpacing))
                Text("Stok")
            }
        }

        if (hasFilter) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Menampilkan", style = MaterialTheme.typography.bodySmall)
                if (filterKategori.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    com.taniku.app.ui.components.Chip(filterKategori)
                }
                if (filterStok.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    com.taniku.app.ui.components.Chip(if (filterStok == "habis") "Habis" else "Menipis")
                }
                Text(" ${filtered.size} dari ${all.size}", style = MaterialTheme.typography.bodySmall)
                androidx.compose.material3.TextButton(
                    onClick = { filterKategori = ""; filterStok = "" },
                ) { Text("Hapus") }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        title = if (search.isNotBlank()) "Saprotan tidak ditemukan" else "Belum ada saprotan",
                        subtitle = if (search.isNotBlank()) "Coba kata kunci lain." else "Tap \"+ Stok\" untuk menambah pupuk, pestisida, atau benih.",
                        icon = "📦",
                    )
                }
            }
            itemsIndexed(filtered, key = { _, item -> item.idOf() }) { index, row ->
                val stok = row.num("stok")
                val minimum = row.num("stokMin")
                val menipis = minimum > 0 && stok <= minimum
                Surface(
                    shape = groupedShape(index, filtered.size, outer = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(row.text("nama"), fontWeight = FontWeight.SemiBold)
                            Text(
                                "${row.text("kategori").ifEmpty { "Lainnya" }} · ${row.text("satuan")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Stok ${formatAngka(row.num("stok"))} ${row.text("satuan")}" +
                                    if (minimum > 0) " · min ${formatAngka(row.num("stokMin"))}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (menipis) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            val sisa = when {
                                minimum > 0 -> (stok / minimum).coerceIn(0.0, 1.0).toFloat()
                                stok > 0 -> 1f
                                else -> 0f
                            }
                            LinearProgressIndicator(
                                progress = { sisa },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (menipis || stok <= 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                            if (row.num("harga") > 0) {
                                Text(formatRupiah(row.num("harga")), style = MaterialTheme.typography.labelSmall)
                            }
                            val riwayat = row.optJSONArray("riwayatStok")
                            if (riwayat != null && riwayat.length() > 0) {
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        expandedHistoryId = if (expandedHistoryId == row.idOf()) null else row.idOf()
                                    },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                ) {
                                    Text(if (expandedHistoryId == row.idOf()) "Tutup riwayat" else "Riwayat stok (${riwayat.length()})")
                                }
                                if (expandedHistoryId == row.idOf()) {
                                    for (i in (0 until riwayat.length()).toList().asReversed().take(5)) {
                                        val mutasi = riwayat.optJSONObject(i) ?: continue
                                        val masuk = mutasi.text("jenis") == "masuk"
                                        Text(
                                            (if (masuk) "+ " else "− ") +
                                                formatAngka(mutasi.num("jumlah")) + " " + row.text("satuan") +
                                                " · " + mutasi.text("sumber") + " · " + mutasi.text("tanggal"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (masuk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    if (riwayat.length() > 5) {
                                        Text("Menampilkan 5 mutasi terbaru", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { editId = row.idOf(); showForm = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { deleteId = row.idOf() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showFilter) {
        FormDialog(title = "Filter Saprotan", onDismiss = { showFilter = false }) {
            SelectField(
                "Kategori",
                listOf("" to "Semua kategori") + kategoriList.map { it to it },
                filterKategori,
                { filterKategori = it },
            )
            Spacer(Modifier.height(10.dp))
            SelectField(
                "Status stok",
                listOf("" to "Semua", "menipis" to "Menipis", "habis" to "Habis"),
                filterStok,
                { filterStok = it },
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.TextButton(
                onClick = {
                    filterKategori = ""
                    filterStok = ""
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Reset filter") }
        }
    }
    if (showForm) {
        SaprotanFormDialog(
            repo = repo,
            editId = editId,
            onDismiss = { showForm = false },
        )
    }
    deleteId?.let { id ->
        val row = remember(id) { repo.saprotanById(id) }
        ConfirmDialog(
            title = "Hapus Saprotan?",
            message = "Hapus \"${row?.text("nama") ?: "item ini"}\" dari daftar stok?",
            confirmText = "Hapus",
            onConfirm = {
                repo.deleteSaprotan(id)
                deleteId = null
            },
            onDismiss = { deleteId = null },
        )
    }
}

@Composable
private fun SaprotanFormDialog(
    repo: TanikuRepository,
    editId: Long?,
    onDismiss: () -> Unit,
) {
    val existing = remember(editId) { editId?.let { repo.saprotanById(it) } }
    var nama by rememberSaveable { mutableStateOf(existing?.text("nama") ?: "") }
    var kategori by rememberSaveable { mutableStateOf(existing?.text("kategori") ?: "Pupuk") }
    var satuan by rememberSaveable { mutableStateOf(existing?.text("satuan") ?: "kg") }
    var stok by rememberSaveable { mutableStateOf(existing?.num("stok")?.let { jsNumber(it) } ?: "") }
    var stokMin by rememberSaveable { mutableStateOf(existing?.num("stokMin")?.let { jsNumber(it) } ?: "") }
    var harga by rememberSaveable { mutableStateOf(existing?.num("harga")?.let { jsNumber(it) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    FormDialog(title = if (editId == null) "Tambah Saprotan" else "Edit Saprotan", onDismiss = onDismiss) {
        LabeledField("Nama *", nama, { nama = it }, placeholder = "Contoh: Pupuk Urea")
        Spacer(Modifier.height(8.dp))
        SelectField(
            "Kategori",
            KATEGORI_SAPROTAN.map { it to it },
            kategori,
            { kategori = it },
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledField("Satuan *", satuan, { satuan = it }, modifier = Modifier.weight(1f), placeholder = "kg / liter")
            LabeledField("Harga", harga, { harga = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledField("Stok", stok, { stok = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            LabeledField("Stok minimum", stokMin, { stokMin = it }, modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        DialogActions(
            onCancel = onDismiss,
            onSubmit = {
                val message = repo.saveSaprotan(
                    editId = editId,
                    nama = nama,
                    kategori = kategori,
                    satuan = satuan,
                    stok = stok.toDoubleOrNull() ?: 0.0,
                    stokMin = stokMin.toDoubleOrNull() ?: 0.0,
                    harga = harga.toDoubleOrNull() ?: 0.0,
                )
                if (message == null) onDismiss() else error = message
            },
        )
    }
}
