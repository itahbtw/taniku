package com.taniku.app.ui.screens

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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.taniku.app.data.stokPerluDiisi
import com.taniku.app.data.text
import com.taniku.app.data.totalPanenForMusim
import com.taniku.app.ui.components.AktivitasFormDialog
import com.taniku.app.ui.components.HeroMetrics
import com.taniku.app.ui.components.HistoryRowModern
import com.taniku.app.ui.components.MusimHero
import com.taniku.app.ui.components.MusimFormDialog
import com.taniku.app.ui.components.MusimSwitcherDialog
import com.taniku.app.ui.components.PanenFormDialog
import com.taniku.app.ui.components.komoditasFotoRes
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeScreen(
    repo: TanikuRepository,
    state: UiState,
    onNavigate: (String) -> Unit,
    onOpenLaporan: (String) -> Unit,
) {
    val revision = state.revision
    val musim = remember(revision) { repo.activeMusim() }
    val history = remember(revision) { buildCombinedHistory(repo.data) }
    val stokMenipis = remember(revision) { repo.saprotanList().filter(::stokPerluDiisi) }

    var showSwitcher by remember { mutableStateOf(false) }
    var musimFormLahanId by remember { mutableStateOf<Long?>(null) }
    var showAktivitasForm by remember { mutableStateOf(false) }
    var showPanenForm by remember { mutableStateOf(false) }

    val musimId = musim?.optLong("id")
    val heroMetrics = remember(revision, musimId) {
        musimId?.let { id ->
            val (biaya, pendapatan, laba) = hitungLabaRugi(repo.data, id)
            val panenList = repo.panenForMusim(id)
            HeroMetrics(
                biaya = biaya,
                panen = totalPanenForMusim(repo.data, id),
                pendapatan = pendapatan,
                laba = laba,
                jumlahAktivitas = repo.aktivitasForMusim(id).size,
                jumlahPanen = panenList.size,
                jumlahPembeli = panenList.sumOf { salesOf(it).size },
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
        item {
            Box(Modifier.padding(bottom = 10.dp)) {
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

        if (stokMenipis.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)
                        .clickable { onNavigate("saprotan") },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "${stokMenipis.size} stok perlu diperhatikan",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            stokMenipis.take(3).joinToString(" · ") { it.text("nama") } +
                                if (stokMenipis.size > 3) " · +${stokMenipis.size - 3} lainnya" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            "Buka daftar saprotan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        item {
            Row(Modifier.padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Riwayat",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onNavigate("aktivitas") }) {
                    Text("Semua catatan")
                }
            }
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
        // Aksi cepat selalu terlihat, berapa pun panjang riwayat.
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { showAktivitasForm = true }, modifier = Modifier.weight(1f)) {
                    Text("+ Aktivitas")
                }
                FilledTonalButton(onClick = { showPanenForm = true }, modifier = Modifier.weight(1f)) {
                    Text("+ Panen")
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
