package com.taniku.app.ui.screens

import com.taniku.app.data.num
import com.taniku.app.ui.components.Dot

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.taniku.app.ui.components.groupedShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.taniku.app.data.HistoryItem
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.buildCombinedHistory
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.hitungLabaRugi
import com.taniku.app.data.salesOf
import com.taniku.app.data.text
import com.taniku.app.data.panenTotalLabel
import com.taniku.app.ui.components.AktivitasFormDialog
import com.taniku.app.ui.components.LahanFormDialog
import com.taniku.app.ui.components.HeroMetrics
import com.taniku.app.ui.components.HistoryRowModern
import com.taniku.app.ui.components.MusimHero
import com.taniku.app.ui.components.MusimFormDialog
import com.taniku.app.ui.components.MusimSwitcherDialog
import com.taniku.app.ui.components.PanenFormDialog
import com.taniku.app.ui.components.komoditasFotoRes
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import java.text.SimpleDateFormat
import java.util.Locale
import com.taniku.app.ui.components.BackToTopButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.filled.Inventory2
import com.taniku.app.ui.components.coachTarget

@Composable
fun HomeScreen(
    repo: TanikuRepository,
    state: UiState,
    onNavigate: (String) -> Unit,
    onOpenLaporan: (String) -> Unit,
    snackbarVisible: Boolean = false,
) {
    val revision = state.revision
    val musim = remember(revision) { repo.activeMusim() }
    val history = remember(revision) { buildCombinedHistory(repo.data) }

    var showSwitcher by rememberSaveable { mutableStateOf(false) }
    var musimFormLahanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAktivitasForm by rememberSaveable { mutableStateOf(false) }
    var showPanenForm by rememberSaveable { mutableStateOf(false) }
    var quickOpen by rememberSaveable { mutableStateOf(false) }
    var showLahanForm by rememberSaveable { mutableStateOf(false) }
    var showSaprotanForm by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }


    val musimId = musim?.optLong("id")
    val heroMetrics = remember(revision, musimId) {
        musimId?.let { id ->
            val (biaya, pendapatan, laba) = hitungLabaRugi(repo.data, id)
            val panenList = repo.panenForMusim(id)
            HeroMetrics(
                biaya = biaya,
                panenLabel = panenTotalLabel(repo.data, id),
                pendapatan = pendapatan,
                laba = laba,
                jumlahAktivitas = repo.aktivitasForMusim(id).size,
                jumlahPanen = panenList.size,
                jumlahPembeli = panenList.sumOf { salesOf(it).size },
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
        val saprotanPerhatian = remember(revision) {
            repo.saprotanList()
                .filter { row ->
                    val stok = repo.stokEfektif(row)
                    stok <= 0 || (row.num("stokMin") > 0 && stok <= row.num("stokMin"))
                }
                .sortedWith(compareBy({ if (repo.stokEfektif(it) <= 0) 0 else 1 }, { repo.stokEfektif(it) }))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
        item {
            Box(Modifier.padding(bottom = 6.dp)) {
            MusimHero(
                repo = repo,
                musim = musim,
                metrics = heroMetrics,
                onSwitch = { showSwitcher = true },
                onKelolaLahan = { onNavigate("lahan") },
                onOpenLaporan = onOpenLaporan,
            )
            }
        }

        if (saprotanPerhatian.isNotEmpty()) {
            item {
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text(
                        "Perlu perhatian",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                    )
                    saprotanPerhatian.take(3).forEach { row ->
                        val stok = repo.stokEfektif(row)
                        Surface(
                            onClick = { onNavigate("saprotan") },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Dot(MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        row.text("nama"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "Stok ${formatAngka(stok)} ${row.text("satuan")}" +
                                            if (row.num("stokMin") > 0) " · min ${formatAngka(row.num("stokMin"))}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (saprotanPerhatian.size > 3) {
                        TextButton(onClick = { onNavigate("saprotan") }) {
                            Text("dan ${saprotanPerhatian.size - 3} lainnya")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Riwayat",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
            )
        }
        if (history.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("📝", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Belum ada riwayat tercatat",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val shown = history.take(100)
            itemsIndexed(shown) { index, item ->
                HistoryRowModern(item, groupedShape(index, shown.size, outer = 24.dp))
            }
            if (history.size > 100) {
                item {
                    Text(
                        "Menampilkan 100 dari ${history.size} riwayat. Data lengkap ada di menu Aktivitas dan Panen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
        Column(
            Modifier.align(Alignment.BottomEnd).padding(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            AnimatedVisibility(visible = quickOpen) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExtendedFloatingActionButton(
                        onClick = { quickOpen = false; showLahanForm = true },
                        icon = { Icon(Icons.Filled.Landscape, contentDescription = null) },
                        text = { Text("Lahan") },
                    )
                    ExtendedFloatingActionButton(
                        onClick = { quickOpen = false; showAktivitasForm = true },
                        icon = { Icon(Icons.Filled.Description, contentDescription = null) },
                        text = { Text("Aktivitas") },
                    )
                    ExtendedFloatingActionButton(
                        onClick = { quickOpen = false; showPanenForm = true },
                        icon = { Icon(Icons.Filled.Agriculture, contentDescription = null) },
                        text = { Text("Panen") },
                    )
                    ExtendedFloatingActionButton(
                        onClick = { quickOpen = false; showSaprotanForm = true },
                        icon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
                        text = { Text("Saprotan") },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            val fabRotation by animateFloatAsState(
                targetValue = if (quickOpen) 45f else 0f,
                animationSpec = tween(200),
                label = "fab-rotate",
            )
            FloatingActionButton(
                onClick = { quickOpen = !quickOpen },
                modifier = Modifier.coachTarget("fab"),
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = if (quickOpen) "Tutup aksi cepat" else "Catat cepat",
                    modifier = Modifier.rotate(fabRotation),
                )
            }
        }
        }
    }

    if (showSwitcher) {
        MusimSwitcherDialog(
            repo = repo,
            onDismiss = { showSwitcher = false },
            onCreateMusim = { lahanId -> musimFormLahanId = lahanId },
        )
    }
    musimFormLahanId?.let { lahanId ->
        MusimFormDialog(repo, lahanId, onDismiss = { musimFormLahanId = null })
    }
    if (showSaprotanForm) {
        SaprotanFormDialog(repo, null, onDismiss = { showSaprotanForm = false })
    }
    if (showLahanForm) {
        LahanFormDialog(repo, null, onDismiss = { showLahanForm = false })
    }
    if (showAktivitasForm) {
        AktivitasFormDialog(
            repo, null,
            onDismiss = { showAktivitasForm = false },
            onNavigateLahan = { onNavigate("lahan") },
        )
    }
    if (showPanenForm) {
        PanenFormDialog(
            repo, null,
            onDismiss = { showPanenForm = false },
            onNavigateLahan = { onNavigate("lahan") },
        )
    }
}
