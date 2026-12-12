package com.taniku.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.size
import com.taniku.app.ui.components.FilterButton
import com.taniku.app.ui.components.RowIconButton
import com.taniku.app.ui.components.parseNumberOrNull
import com.taniku.app.ui.components.PageTitle
import com.taniku.app.ui.components.groupedShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.idOf
import com.taniku.app.data.num
import com.taniku.app.data.text
import com.taniku.app.ui.components.SearchField
import com.taniku.app.ui.components.Chip
import com.taniku.app.ui.components.ConfirmDialog
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.FormDialog
import com.taniku.app.ui.components.LahanFormDialog
import com.taniku.app.ui.components.MusimFormDialog
import com.taniku.app.ui.components.SelectField
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.taniku.app.ui.components.BackToTopButton

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun LahanScreen(repo: TanikuRepository, state: UiState, snackbarVisible: Boolean = false) {
    val revision = state.revision
    var search by rememberSaveable { mutableStateOf("") }
    var filterLokasi by rememberSaveable { mutableStateOf("") }
    var filterKomoditas by rememberSaveable { mutableStateOf("") }
    var filterLuasMin by rememberSaveable { mutableStateOf("") }
    var filterLuasMax by rememberSaveable { mutableStateOf("") }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var musimLahanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var closeMusimId by rememberSaveable { mutableStateOf<Long?>(null) }

    val all = remember(revision) { repo.lahanList() }
    val komoditasList = remember(revision) {
        repo.musimList().map { it.text("komoditas").trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val filtered = remember(revision, search, filterLokasi, filterKomoditas, filterLuasMin, filterLuasMax) {
        all.filter { lahan ->
            val komoditasLahan = repo.musimList()
                .filter { it.optLong("lahanId") == lahan.idOf() }
                .map { it.text("komoditas") }
            val query = search.lowercase()
            val matchSearch = query.isEmpty() ||
                (listOf(lahan.text("nama"), lahan.text("lokasi"), lahan.num("luas").toString()) + komoditasLahan)
                    .joinToString(" ").lowercase().contains(query)
            val matchLokasi = filterLokasi.isEmpty() ||
                lahan.text("lokasi").lowercase().contains(filterLokasi.lowercase())
            val matchKomoditas = filterKomoditas.isEmpty() ||
                komoditasLahan.any { it.equals(filterKomoditas, ignoreCase = true) }
            val min = parseNumberOrNull(filterLuasMin)
            val max = parseNumberOrNull(filterLuasMax)
            val matchLuas = (min == null || lahan.num("luas") >= min) && (max == null || lahan.num("luas") <= max)
            matchSearch && matchLokasi && matchKomoditas && matchLuas
        }
    }
    val hasFilter = filterLokasi.isNotEmpty() || filterKomoditas.isNotEmpty() ||
        filterLuasMin.isNotEmpty() || filterLuasMax.isNotEmpty()
    val isFiltering = search.isNotEmpty() || hasFilter

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        PageTitle("Lahan")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SearchField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Cari lahan...",
                modifier = Modifier.weight(1f),
            )
            FilterButton(active = hasFilter, onClick = { showFilter = true })
            Button(
                onClick = { editId = null; showForm = true },
                modifier = Modifier.height(52.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.width(18.dp))
                Text("Lahan")
            }
        }

        if (hasFilter) {
            val luasTeks = when {
                filterLuasMin.isNotEmpty() && filterLuasMax.isNotEmpty() -> "$filterLuasMin–$filterLuasMax m²"
                filterLuasMin.isNotEmpty() -> "≥ $filterLuasMin m²"
                filterLuasMax.isNotEmpty() -> "≤ $filterLuasMax m²"
                else -> ""
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Menampilkan", style = MaterialTheme.typography.bodySmall, maxLines = 1, softWrap = false)
                FlowRow(
                    Modifier.weight(1f).padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (filterLokasi.isNotEmpty()) {
                        Chip(filterLokasi)
                    }
                    if (filterKomoditas.isNotEmpty()) {
                        Chip(filterKomoditas)
                    }
                    if (luasTeks.isNotEmpty()) {
                        Chip(luasTeks)
                    }
                }
                Text("${filtered.size} dari ${all.size}", style = MaterialTheme.typography.bodySmall, maxLines = 1, softWrap = false)
                TextButton(onClick = {
                    filterLokasi = ""
                    filterKomoditas = ""
                    filterLuasMin = ""
                    filterLuasMax = ""
                }) { Text("Hapus") }
            }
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
                        title = if (isFiltering) "Tidak ada lahan yang cocok" else "Belum ada lahan",
                        subtitle = if (isFiltering) "Coba ubah pencarian atau filter." else "Tap \"+ Lahan\" untuk menambahkan.",
                        icon = if (isFiltering) "🔍" else "🌱",
                    )
                }
            }
            itemsIndexed(filtered, key = { index, item -> item.idOf().takeIf { it != 0L } ?: "idx-$index" }) { index, lahan ->
                val id = lahan.idOf()
                val musim = remember(revision, id) { repo.lahanMusim(id) }
                val aktif = musim.find { it.text("status") == "aktif" }
                val musimIds = musim.map { it.idOf() }.toSet()
                val aktivitasCount = remember(revision, id) {
                    repo.aktivitasList().count { it.optLong("musimId") in musimIds }
                }
                val panenCount = remember(revision, id) {
                    repo.panenList().count { it.optLong("musimId") in musimIds }
                }
                Surface(
                    shape = groupedShape(index, filtered.size, outer = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Text(
                                        lahan.text("nama"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    if (lahan.optBoolean("contoh", false)) {
                                        Spacer(Modifier.width(6.dp))
                                        Chip("Data contoh", MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                Text(
                                    lahan.text("lokasi").ifEmpty { "-" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                                Text(
                                    "$aktivitasCount aktivitas · $panenCount panen",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${formatAngka(lahan.num("luas"))} m²",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "${musim.size} musim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(Modifier.offset(x = 8.dp)) {
                                    RowIconButton(Icons.Filled.Edit, "Edit") { editId = id; showForm = true }
                                    RowIconButton(Icons.Filled.Delete, "Hapus") { deleteId = id }
                                }
                            }
                        }
                        if (aktif != null) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Chip("Aktif")
                                            Spacer(Modifier.width(6.dp))
                                            Text(aktif.text("komoditas"), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text(
                                            "Sejak ${formatTanggal(aktif.text("tglMulai"))}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { closeMusimId = aktif.idOf() },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        ),
                                    ) { Text("Tutup") }
                                }
                            }
                        } else {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = { musimLahanId = id },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("+ Buat Musim Tanam") }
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

    if (showForm) {
        LahanFormDialog(repo, editId, onDismiss = { showForm = false; editId = null })
    }
    musimLahanId?.let { lahanId ->
        MusimFormDialog(repo, lahanId, onDismiss = { musimLahanId = null })
    }
    deleteId?.let { id ->
        val lahan = repo.lahanById(id)
        val musimList = repo.lahanMusim(id)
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
            "Hapus lahan \"${lahan?.text("nama")}\"? Tindakan ini tidak bisa dibatalkan."
        } else {
            "Hapus lahan \"${lahan?.text("nama")}\" beserta ${ikutan.joinToString(", ")}? Tindakan ini tidak bisa dibatalkan."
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
                val error = repo.deleteLahan(id)
                if (error != null) {
                    repo.message(error, com.taniku.app.data.ToastType.ERROR)
                }
            },
            onDismiss = { deleteId = null },
        )
    }
    closeMusimId?.let { id ->
        ConfirmDialog(
            title = "Tutup Musim Tanam?",
            message = "Tutup musim tanam ini? Data tetap tersimpan.",
            confirmText = "Tutup Musim",
            danger = false,
            onConfirm = { repo.closeMusim(id) },
            onDismiss = { closeMusimId = null },
        )
    }

    if (showFilter) {
        val lokasiOptions = remember(revision) {
            listOf("" to "Semua lokasi") + repo.lahanList()
                .map { it.text("lokasi").trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sorted()
                .map { it to it }
        }
        FormDialog(title = "Filter Lahan", onDismiss = { showFilter = false }) {
            SelectField("Lokasi", lokasiOptions, filterLokasi, { filterLokasi = it })
            Spacer(Modifier.height(4.dp))
            SelectField(
                "Komoditas",
                listOf("" to "Semua komoditas") + komoditasList.map { it to it },
                filterKomoditas,
                { filterKomoditas = it },
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.taniku.app.ui.components.LabeledField(
                    "Min (m²)", filterLuasMin, { filterLuasMin = it },
                    modifier = Modifier.weight(1f),
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                )
                com.taniku.app.ui.components.LabeledField(
                    "Maks (m²)", filterLuasMax, { filterLuasMax = it },
                    modifier = Modifier.weight(1f),
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                )
            }
            TextButton(
                onClick = {
                    filterLokasi = ""
                    filterKomoditas = ""
                    filterLuasMin = ""
                    filterLuasMax = ""
                    search = ""
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Reset filter") }
        }
    }
}
