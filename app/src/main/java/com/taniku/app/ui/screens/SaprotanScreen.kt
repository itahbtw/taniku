package com.taniku.app.ui.screens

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
import com.taniku.app.ui.components.RowIconButton
import com.taniku.app.ui.components.DialogActions
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.FormDialog
import com.taniku.app.ui.components.LabeledField
import org.json.JSONObject
import androidx.compose.material3.FilterChip
import com.taniku.app.ui.components.PageTitle
import com.taniku.app.ui.components.SearchField
import com.taniku.app.ui.components.SelectField
import com.taniku.app.ui.components.groupedShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.taniku.app.ui.components.BackToTopButton
import com.taniku.app.ui.components.parseNumberOrNull
import com.taniku.app.ui.components.Chip
import com.taniku.app.data.formatTanggal

private val KATEGORI_SAPROTAN = listOf("Pupuk", "Pestisida", "Benih", "Alat", "Lainnya")

@Composable
fun SaprotanScreen(repo: TanikuRepository, state: UiState, snackbarVisible: Boolean = false) {
    val revision = state.revision
    var search by rememberSaveable { mutableStateOf("") }
    var filterKategori by rememberSaveable { mutableStateOf("") }
    var filterStok by rememberSaveable { mutableStateOf("") }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var adjustId by rememberSaveable { mutableStateOf<Long?>(null) }
    var adjustMode by rememberSaveable { mutableStateOf("tambah") }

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
            val stokEfektif = repo.stokEfektif(row)
            val habis = stokEfektif <= 0
            val menipis = !habis && row.num("stokMin") > 0 && stokEfektif <= row.num("stokMin")
            val cocokStok = when (filterStok) {
                "menipis" -> menipis
                "habis" -> habis
                else -> true
            }
            cocokCari && cocokKategori && cocokStok
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }

    Box(Modifier.fillMaxSize()) {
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
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.width(18.dp))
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
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        title = if (search.isNotBlank() || hasFilter) "Saprotan tidak ditemukan" else "Belum ada saprotan",
                        subtitle = if (search.isNotBlank() || hasFilter) "Coba ubah pencarian atau filter." else "Tap \"+ Stok\" untuk menambah pupuk, pestisida, atau benih.",
                        icon = "📦",
                    )
                }
            }
            itemsIndexed(filtered, key = { _, item -> item.idOf() }) { index, row ->
                val stok = repo.stokEfektif(row)
                val minimum = row.num("stokMin")
                val menipis = minimum > 0 && stok <= minimum
                Surface(
                    shape = groupedShape(index, filtered.size, outer = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    row.text("nama"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (stok <= 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Chip("Habis", MaterialTheme.colorScheme.error)
                                } else if (menipis) {
                                    Spacer(Modifier.width(6.dp))
                                    Chip("Menipis", MaterialTheme.colorScheme.tertiary)
                                }
                            }
                            Text(
                                "Stok ${formatAngka(stok)} ${row.text("satuan")}" +
                                    if (minimum > 0) " · min ${formatAngka(minimum)}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (menipis || stok <= 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                "${row.text("kategori").ifEmpty { "Lainnya" }} · Diperbarui " +
                                    formatTanggal(row.text("updatedAt").ifEmpty { row.text("createdAt") }.take(10)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (row.num("harga") > 0) {
                                Text(
                                    formatRupiah(row.num("harga")),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "/${row.text("satuan")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(Modifier.offset(x = 8.dp)) {
                                RowIconButton(Icons.Filled.Edit, "Edit") { editId = row.idOf(); showForm = true }
                                RowIconButton(Icons.Filled.Delete, "Hapus") { deleteId = row.idOf() }
                            }
                        }
                    }
                            Spacer(Modifier.height(6.dp))
                            // Bar = sisa stok terhadap stok awal (kapasitas),
                            // bukan terhadap minimum, agar penipisan terlihat.
                            val dasar = if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
                                row.num("stokDasar")
                            } else {
                                stok
                            }
                            val sisa = when {
                                dasar > 0 -> (stok / dasar).coerceIn(0.0, 1.0).toFloat()
                                minimum > 0 -> (stok / minimum).coerceIn(0.0, 1.0).toFloat()
                                else -> 0f
                            }
                            LinearProgressIndicator(
                                progress = { sisa },
                                drawStopIndicator = {},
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
                            Text(
                                "Sisa ${formatAngka(stok)} dari stok awal ${formatAngka(dasar)} ${row.text("satuan")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            ) {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { adjustId = row.idOf(); adjustMode = "tambah" },
                                    modifier = Modifier.weight(1f),
                                ) { Text("+ Stok masuk") }
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { adjustId = row.idOf(); adjustMode = "kurang" },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Kurangi stok") }
                            }
                    }
                }
            }
        }
    }
        BackToTopButton(
            visible = showBackToTop,
            lifted = snackbarVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            onClick = { scope.launch { listState.animateScrollToItem(0) } },
        )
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
    adjustId?.let { id ->
        val row = repo.saprotanById(id)
        if (row != null) {
            SaprotanAdjustDialog(
                repo = repo,
                row = row,
                mode = adjustMode,
                onModeChange = { adjustMode = it },
                onDismiss = { adjustId = null },
            )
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
        val tertaut = remember(id) { repo.saprotanLinkedCount(id) }
        ConfirmDialog(
            title = "Hapus Saprotan?",
            message = "Hapus \"${row?.text("nama") ?: "item ini"}\" dari daftar stok?" +
                if (tertaut > 0) {
                    "\n\n$tertaut aktivitas tercatat memakai saprotan ini; riwayat aktivitasnya tetap ada."
                } else {
                    ""
                },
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
    var stok by rememberSaveable { mutableStateOf(existing?.let { repo.stokEfektif(it) }?.let { jsNumber(it) } ?: "") }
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
                    stok = parseNumberOrNull(stok) ?: 0.0,
                    stokMin = parseNumberOrNull(stokMin) ?: 0.0,
                    harga = parseNumberOrNull(harga) ?: 0.0,
                )
                if (message == null) onDismiss() else error = message
            },
        )
    }
}

@Composable
private fun SaprotanAdjustDialog(
    repo: com.taniku.app.data.TanikuRepository,
    row: org.json.JSONObject,
    mode: String,
    onModeChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var jumlah by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog(title = "Sesuaikan Stok — ${row.text("nama")}", onDismiss = onDismiss) {
        Text(
            "Stok saat ini: ${jsNumber(repo.stokEfektif(row))} ${row.text("satuan")}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == "tambah",
                onClick = { onModeChange("tambah") },
                label = { Text("Stok masuk") },
            )
            FilterChip(
                selected = mode == "kurang",
                onClick = { onModeChange("kurang") },
                label = { Text("Stok keluar") },
            )
            FilterChip(
                selected = mode == "atur",
                onClick = { onModeChange("atur") },
                label = { Text("Atur ke angka") },
            )
        }
        Spacer(Modifier.height(8.dp))
        LabeledField(
            "Jumlah (${row.text("satuan")})",
            jumlah,
            { jumlah = it },
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
        )
        Text(
            when (mode) {
                "kurang" -> "Stok dasar dikurangi jumlah ini (tidak bisa di bawah total pemakaian tercatat)."
                "atur" -> "Stok efektif akan menjadi angka ini."
                else -> "Stok dasar ditambah jumlah ini."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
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
                val qty = parseNumberOrNull(jumlah)
                val message = if (qty == null || qty <= 0) {
                    "Jumlah harus lebih dari 0"
                } else {
                    repo.adjustSaprotanStock(row.idOf(), mode, qty)
                }
                if (message == null) onDismiss() else error = message
            },
        )
    }
}
