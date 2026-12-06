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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taniku.app.data.HistoryItem
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.buildCombinedHistory
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.hitungLabaRugi
import com.taniku.app.data.text
import com.taniku.app.data.totalPanenForMusim
import com.taniku.app.ui.components.AktivitasFormDialog
import com.taniku.app.ui.components.MusimFormDialog
import com.taniku.app.ui.components.MusimSwitcherDialog
import com.taniku.app.ui.components.PanenFormDialog
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeScreen(repo: TanikuRepository, state: UiState, onNavigate: (String) -> Unit) {
    val revision = state.revision
    val musim = remember(revision) { repo.activeMusim() }
    val history = remember(revision) { buildCombinedHistory(repo.data) }

    var showSwitcher by remember { mutableStateOf(false) }
    var musimFormLahanId by remember { mutableStateOf<Long?>(null) }
    var showAktivitasForm by remember { mutableStateOf(false) }
    var showPanenForm by remember { mutableStateOf(false) }

    val musimId = musim?.optLong("id")
    val labaRugi = remember(revision, musimId) { musimId?.let { hitungLabaRugi(repo.data, it) } }
    val panenTotal = remember(revision, musimId) { musimId?.let { totalPanenForMusim(repo.data, it) } ?: 0.0 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            if (musim == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("🌱", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Belum ada musim tanam aktif", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Mulai dengan menambahkan lahan & musim tanam",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onNavigate("lahan") }) { Text("Kelola Lahan") }
                    }
                }
            } else {
                val lahan = repo.lahanById(musim.optLong("lahanId"))
                val hariBerjalan = remember(musim.optLong("id")) {
                    val tgl = musim.text("tglMulai")
                    val diff = try {
                        val start = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(tgl)?.time ?: 0L
                        ((System.currentTimeMillis() - start) / 86_400_000L).toInt()
                    } catch (e: Exception) {
                        0
                    }
                    if (diff > 0) diff else 1
                }
                Surface(
                    onClick = { showSwitcher = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${musim.text("komoditas")} · ${lahan?.text("nama") ?: "?"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Mulai ${formatTanggal(musim.text("tglMulai"))} · Hari ke-$hariBerjalan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (lahan?.optBoolean("contoh", false) == true) {
                                Text(
                                    "Data contoh untuk uji tampilan, bukan data hasil penelitian lapangan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = "Ganti musim aktif",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        if (musim != null) {
            val (biaya, _, laba) = labaRugi ?: Triple(0.0, 0.0, 0.0)
            val panen = panenTotal
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(
                        label = "💸 Biaya",
                        value = formatRupiah(biaya),
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.error,
                    )
                    MetricCard(
                        label = "🌾 Panen",
                        value = "${com.taniku.app.data.formatAngka(panen)} kg",
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.primary,
                    )
                    MetricCard(
                        label = if (laba >= 0) "📈 Laba" else "📉 Rugi",
                        value = formatRupiah(kotlin.math.abs(laba)),
                        container = if (laba >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        content = if (laba >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        item {
            Text(
                "Riwayat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (history.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("📝", style = MaterialTheme.typography.headlineMedium)
                    Text("Belum ada riwayat tercatat", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(history.take(100)) { item -> HistoryRow(item) }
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

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { showAktivitasForm = true }, modifier = Modifier.weight(1f)) {
                    Text("+ Catat Aktivitas")
                }
                OutlinedButton(onClick = { showPanenForm = true }, modifier = Modifier.weight(1f)) {
                    Text("+ Catat Panen")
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

@Composable
private fun MetricCard(
    label: String,
    value: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(shape = RoundedCornerShape(12.dp), color = container, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = content,
                modifier = Modifier.weight(1f),
            )
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HistoryRow(item: HistoryItem) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    when (item.type) {
                        "panen" -> {
                            Spacer(Modifier.width(6.dp))
                            com.taniku.app.ui.components.Chip("Panen")
                        }
                        "jual" -> {
                            Spacer(Modifier.width(6.dp))
                            com.taniku.app.ui.components.Chip("Jual")
                        }
                        "lahan" -> {
                            Spacer(Modifier.width(6.dp))
                            com.taniku.app.ui.components.Chip("Lahan", MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Text(
                    "${formatTanggal(item.tanggal)} · ${item.subtitle.ifEmpty { "-" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                item.amount?.let { formatRupiah(it) } ?: "-",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    item.type == "jual" -> MaterialTheme.colorScheme.primary
                    item.amount != null -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
