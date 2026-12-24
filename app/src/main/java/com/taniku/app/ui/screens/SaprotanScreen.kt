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
@OptIn(ExperimentalFoundationApi::class)
fun SaprotanScreen(repo: TanikuRepository, state: UiState, snackbarVisible: Boolean = false) {
    val revision = state.revision
    var search by rememberSaveable { mutableStateOf("") }
    var filterKategori by rememberSaveable { mutableStateOf("") }
    var filterStok by rememberSaveable { mutableStateOf("") }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDelete by remember { mutableStateOf(false) }

    val all = remember(revision) { sortSaprotanByUpdated(repo.saprotanList()) }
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
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.width(18.dp))
                Text("Item")
            }
        }


        if (selectionMode) {
            SelectionBar(
                count = selectedIds.size,
                onCancel = { selectionMode = false; selectedIds = emptySet() },
                onDelete = { showBulkDelete = true },
                total = filtered.size,
                onSelectAll = { selectedIds = filtered.map { it.idOf() }.toSet() },
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        title = if (search.isNotBlank() || hasFilter) "Saprotan tidak ditemukan" else "Belum ada saprotan",
                        subtitle = if (search.isNotBlank() || hasFilter) "Coba ubah pencarian atau filter." else "Tap \"+ Item\" untuk menambah pupuk, pestisida, atau benih.",
                        icon = "📦",
                        actionLabel = if (search.isNotBlank() || hasFilter) null else "+ Item",
                        onAction = if (search.isNotBlank() || hasFilter) null else ({ editId = null; showForm = true }),
                    )
                }
            }
            itemsIndexed(filtered, key = { _, item -> item.idOf() }) { index, row ->
                val stok = repo.stokEfektif(row)
                val minimum = row.num("stokMin")
                val menipis = minimum > 0 && stok <= minimum
                val cardShape = groupedShape(index, filtered.size, outer = 24.dp)
                val isSelected = row.idOf() in selectedIds
                Surface(
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .then(Modifier.border(selectedCardBorderWidth(isSelected), MaterialTheme.colorScheme.primary, cardShape))
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - row.idOf() else selectedIds + row.idOf()
                                } else {
                                    editId = row.idOf(); showForm = true
                                }
                            },
                            onLongClick = {
                                selectionMode = true
                                selectedIds = selectedIds + row.idOf()
                            },
                        ),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Text(
                                        row.text("nama"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f, fill = false),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Chip(row.text("kategori").ifEmpty { "Lainnya" })
                                }
                                Text(
                                    buildAnnotatedString {
                                        append("Stok ")
                                        tebal(formatAngka(stok))
                                        append(" ${row.text("satuan")}")
                                        if (minimum > 0) {
                                            append(" · min ")
                                            tebal(formatAngka(minimum))
                                        }
                                        append(" · ")
                                        append(formatTanggal(row.text("updatedAt").ifEmpty { row.text("createdAt") }.take(10)))
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (menipis || stok <= 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 2,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (row.num("harga") > 0) {
                                    Text(
                                        formatRupiah(row.num("harga")),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        "/${row.text("satuan")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        // Bar = sisa stok terhadap kapasitas terakhir saat diisi,
                        // agar terlihat penuh lagi setelah restock.
                        val dasar = repo.saprotanKapasitas(row)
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
                            buildAnnotatedString {
                                append("Sisa ")
                                tebal(formatAngka(stok))
                                append(" dari kapasitas ")
                                tebal(formatAngka(dasar))
                                append(" ${row.text("satuan")}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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

    if (showBulkDelete) {
        ConfirmDialog(
            title = "Hapus item terpilih?",
            message = "${selectedIds.size} item akan dihapus. Tindakan ini tidak bisa dibatalkan.",
            confirmText = "Hapus",
            onConfirm = {
                selectedIds.forEach { repo.deleteSaprotan(it) }
                selectedIds = emptySet()
                selectionMode = false
                showBulkDelete = false
            },
            onDismiss = { showBulkDelete = false },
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
            Spacer(Modifier.height(4.dp))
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
}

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
