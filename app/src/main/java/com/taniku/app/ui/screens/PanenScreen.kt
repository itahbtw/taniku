package com.taniku.app.ui.screens
import com.taniku.app.ui.components.coachTarget

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.size
import com.taniku.app.ui.components.FilterButton
import com.taniku.app.ui.components.PageTitle
import com.taniku.app.ui.components.RowIconButton
import com.taniku.app.ui.components.SelectionBar
import com.taniku.app.ui.components.groupedShape
import com.taniku.app.ui.components.tebal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.idOf
import com.taniku.app.data.pendapatanOf
import com.taniku.app.data.salesOf
import com.taniku.app.data.sisaOf
import com.taniku.app.data.terjualOf
import com.taniku.app.data.text
import com.taniku.app.ui.components.SearchField
import com.taniku.app.ui.components.Chip
import com.taniku.app.ui.components.ConfirmDialog
import com.taniku.app.ui.components.DateField
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.FormDialog
import com.taniku.app.ui.components.PanenFormDialog
import com.taniku.app.ui.components.SelectField
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.taniku.app.ui.components.BackToTopButton
import com.taniku.app.ui.components.selectedCardBorderWidth
import com.taniku.app.data.deletePanen
import com.taniku.app.data.lahanById
import com.taniku.app.data.lahanList
import com.taniku.app.data.musimById
import com.taniku.app.data.musimList
import com.taniku.app.data.panenAll

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun PanenScreen(repo: TanikuRepository, state: UiState, snackbarVisible: Boolean = false) {
    val revision = state.revision
    var search by rememberSaveable { mutableStateOf("") }
    var filterLahanId by rememberSaveable { mutableStateOf(0L) }
    var filterKomoditas by rememberSaveable { mutableStateOf("") }
    var dateFrom by rememberSaveable { mutableStateOf("") }
    var dateTo by rememberSaveable { mutableStateOf("") }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDelete by remember { mutableStateOf(false) }

    val semua = remember(revision) { repo.panenAll() }
    val lahanList = remember(revision) { repo.lahanList() }
    val filterLahan = remember(revision, filterLahanId) { lahanList.find { it.idOf() == filterLahanId } }
    val komoditasList = remember(revision) {
        repo.musimList().map { it.text("komoditas").trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }

    val filtered = remember(revision, search, filterLahanId, filterKomoditas, dateFrom, dateTo) {
        semua.filter { p ->
            val musim = repo.musimById(p.optLong("musimId"))
            val matchLahan = filterLahanId == 0L || musim?.optLong("lahanId") == filterLahanId
            val matchKomoditas = filterKomoditas.isEmpty() ||
                musim?.text("komoditas").equals(filterKomoditas, ignoreCase = true)
            val query = search.lowercase()
            val matchSearch = query.isEmpty() || buildString {
                append(p.text("satuan")).append(' ').append(formatTanggal(p.text("tglPanen")))
                append(' ').append(musim?.text("komoditas") ?: "")
                append(' ').append(repo.lahanById(musim?.optLong("lahanId") ?: 0L)?.text("nama") ?: "")
                salesOf(p).forEach { s ->
                    append(' ').append(s.text("pembeli")).append(' ').append(formatTanggal(s.text("tglJual")))
                }
            }.lowercase().contains(query)
            val matchDate = (dateFrom.isEmpty() || p.text("tglPanen") >= dateFrom) &&
                (dateTo.isEmpty() || p.text("tglPanen") <= dateTo)
            matchLahan && matchKomoditas && matchSearch && matchDate
        }
    }
    var limit by rememberSaveable { mutableStateOf(50) }
    val visible = filtered.take(limit)
    val hasFilter = filterLahanId != 0L || filterKomoditas.isNotEmpty() ||
        dateFrom.isNotEmpty() || dateTo.isNotEmpty()

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        PageTitle("Panen")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SearchField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Cari panen...",
                modifier = Modifier.weight(1f),
            )
            FilterButton(active = hasFilter, onClick = { showFilter = true })
            Button(
                onClick = { editId = null; showForm = true },
                modifier = Modifier.height(52.dp).coachTarget("panenAdd"),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.width(18.dp))
                Text("Catat")
            }
        }


        if (selectionMode) {
            SelectionBar(
                count = selectedIds.size,
                onCancel = { selectionMode = false; selectedIds = emptySet() },
                onDelete = { showBulkDelete = true },
                total = visible.size,
                onSelectAll = { selectedIds = visible.map { it.idOf() }.toSet() },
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
                    if (search.isNotEmpty() || hasFilter) {
                        EmptyState(
                            title = "Tidak ada panen yang cocok",
                            subtitle = "Coba ubah pencarian atau filter.",
                            icon = "🔍",
                        )
                    } else {
                        EmptyState(
                            "Belum ada panen tercatat",
                            "Tap \"+ Catat\" untuk mulai.",
                            "🌾",
                            actionLabel = "+ Catat",
                            onAction = { editId = null; showForm = true },
                        )
                    }
                }
            }
            itemsIndexed(visible, key = { index, item -> item.idOf().takeIf { it != 0L } ?: "idx-$index" }) { index, p ->
                val musim = repo.musimById(p.optLong("musimId"))
                val lahan = musim?.let { repo.lahanById(it.optLong("lahanId")) }
                val sales = salesOf(p)
                val terjual = terjualOf(p)
                val sisa = sisaOf(p)
                val total = pendapatanOf(p)
                val totalPanen = p.optDouble("kuantitas", 0.0)
                val persen = if (totalPanen > 0) (terjual / totalPanen).coerceIn(0.0, 1.0) else 0.0
                val habis = sales.isNotEmpty() && sisa <= 1e-9
                val status = when {
                    sales.isEmpty() -> "Belum dijual"
                    habis -> "Habis"
                    else -> "Sebagian"
                }
                val statusColor = when {
                    sales.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                    habis -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.tertiary
                }
                val cardShape = groupedShape(index, visible.size, outer = 24.dp)
                val isSelected = p.idOf() in selectedIds
                Surface(
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .then(
                            if (selectedCardBorderWidth(isSelected) > 0.dp) {
                                Modifier.border(selectedCardBorderWidth(isSelected), MaterialTheme.colorScheme.primary, cardShape)
                            } else Modifier
                        )
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) selectedIds - p.idOf() else selectedIds + p.idOf()
                                } else {
                                    editId = p.idOf(); showForm = true
                                }
                            },
                            onLongClick = {
                                selectionMode = true
                                selectedIds = selectedIds + p.idOf()
                            },
                        ),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        musim?.text("komoditas") ?: "Panen",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f, fill = false)
                                            .then(if (index == 0) Modifier.coachTarget("panenList") else Modifier),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Chip(status, statusColor)
                                }
                                Text(
                                    "Panen ${formatTanggal(p.text("tglPanen"))} · ${lahan?.text("nama") ?: "-"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatRupiah(total),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { persen.toFloat() },
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildAnnotatedString {
                                append("Terjual ")
                                tebal(formatAngka(terjual))
                                append(" dari ")
                                tebal(formatAngka(totalPanen))
                                append(" ${p.text("satuan")}")
                                if (sisa > 0 && sales.isNotEmpty()) {
                                    append(" · sisa ")
                                    tebal(formatAngka(sisa))
                                    append(" ${p.text("satuan")}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (sales.isEmpty()) {
                            Text(
                                "Belum ada pembeli",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
sales.firstOrNull()?.let { s ->
                                Column(Modifier.padding(vertical = 1.dp)) {
                                    if (s.text("pembeli").isNotEmpty()) {
                                        Text(
                                            s.text("pembeli"),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                        )
                                    }
                                    Text(
                                        "${formatTanggal(s.text("tglJual"))} · ${formatAngka(s.optDouble("kuantitasJual", 0.0))} ${s.text("satuan").ifEmpty { p.text("satuan") }} × ${formatRupiah(s.optDouble("hargaSatuan", 0.0))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                            if (sales.size > 1) {
                                Text(
                                    "+ ${sales.size - 1} pembeli lain",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (filtered.size > visible.size) {
                item {
                    OutlinedButton(onClick = { limit += 50 }, modifier = Modifier.fillMaxWidth()) {
                        Text("Tampilkan lebih banyak (${filtered.size - visible.size})")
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

    if (showForm) {
        PanenFormDialog(repo, editId, onDismiss = { showForm = false; editId = null })
    }
    if (showBulkDelete) {
        ConfirmDialog(
            title = "Hapus item terpilih?",
            message = "${selectedIds.size} item akan dihapus. Tindakan ini tidak bisa dibatalkan.",
            confirmText = "Hapus",
            onConfirm = {
                selectedIds.forEach { repo.deletePanen(it) }
                selectedIds = emptySet()
                selectionMode = false
                showBulkDelete = false
            },
            onDismiss = { showBulkDelete = false },
        )
    }
    if (showFilter) {
        val lahanOptions = remember(revision, filterLahanId) {
            val base = listOf(0L to "Semua lahan") + lahanList.map { it.idOf() to it.text("nama") }
            if (filterLahanId != 0L && filterLahan == null) {
                base + (filterLahanId to "Lahan terhapus")
            } else {
                base
            }
        }
        FormDialog(title = "Filter Panen", onDismiss = { showFilter = false }) {
            SelectField(
                "Lahan",
                lahanOptions.map { it.first.toString() to it.second },
                filterLahanId.toString(),
                { filterLahanId = it.toLongOrNull() ?: 0L },
            )
            Spacer(Modifier.height(4.dp))
            SelectField(
                "Komoditas",
                listOf("" to "Semua komoditas") + komoditasList.map { it to it },
                filterKomoditas,
                { filterKomoditas = it },
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("Dari", dateFrom, { value ->
                    dateFrom = value
                    if (dateTo.isNotEmpty() && value > dateTo) dateTo = value
                }, modifier = Modifier.weight(1f))
                DateField("Sampai", dateTo, { value ->
                    dateTo = value
                    if (dateFrom.isNotEmpty() && dateFrom > value) dateFrom = value
                }, modifier = Modifier.weight(1f))
            }
            TextButton(
                onClick = {
                    filterLahanId = 0L
                    filterKomoditas = ""
                    dateFrom = ""
                    dateTo = ""
                    search = ""
                    limit = 50
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Reset filter") }
        }
    }
}
