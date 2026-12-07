package com.taniku.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.taniku.app.data.text
import com.taniku.app.data.totalPanenForMusim
import com.taniku.app.ui.components.AktivitasFormDialog
import com.taniku.app.ui.components.MusimFormDialog
import com.taniku.app.ui.components.MusimSwitcherDialog
import com.taniku.app.ui.components.PanenFormDialog
import com.taniku.app.ui.components.komoditasFotoRes
import java.text.SimpleDateFormat
import java.util.Locale

private data class HeroMetrics(
    val biaya: Double,
    val panen: Double,
    val pendapatan: Double,
    val laba: Double,
    val jumlahAktivitas: Int,
    val jumlahPanen: Int,
    val jumlahPembeli: Int,
)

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
            )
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

@Composable
private fun MusimHero(
    repo: TanikuRepository,
    musim: org.json.JSONObject?,
    metrics: HeroMetrics?,
    onSwitch: () -> Unit,
    onKelolaLahan: () -> Unit,
) {
    if (musim == null) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("🌱", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text("Belum ada musim tanam aktif", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Mulai dengan menambahkan lahan & musim tanam",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onKelolaLahan) { Text("Kelola Lahan") }
            }
        }
        return
    }

    val lahan = repo.lahanById(musim.optLong("lahanId"))
    val hariBerjalan = remember(musim.optLong("id")) {
        val diff = try {
            val start = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(musim.text("tglMulai"))?.time ?: 0L
            ((System.currentTimeMillis() - start) / 86_400_000L).toInt()
        } catch (e: Exception) {
            0
        }
        if (diff > 0) diff else 1
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MusimHeroTile(
            komoditas = musim.text("komoditas"),
            lahanNama = lahan?.text("nama") ?: "?",
            mulai = "Mulai ${formatTanggal(musim.text("tglMulai"))} · hari ke-$hariBerjalan",
            onSwitch = onSwitch,
        )
        if (metrics != null) {
            val margin = if (metrics.pendapatan > 0) {
                "margin " + Math.round((metrics.laba / metrics.pendapatan) * 100) + "%"
            } else {
                "belum ada penjualan"
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                StatTile(
                    label = "Biaya",
                    icon = Icons.Filled.Payments,
                    value = formatRupiah(metrics.biaya),
                    sub = "${metrics.jumlahAktivitas} aktivitas",
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp),
                )
                StatTile(
                    label = "Panen",
                    icon = Icons.Filled.Agriculture,
                    value = "${formatAngka(metrics.panen)} kg",
                    sub = "${metrics.jumlahPanen} catatan",
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp),
                    valueColor = MaterialTheme.colorScheme.primary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                StatTile(
                    label = "Penjualan",
                    icon = Icons.Filled.ShoppingCart,
                    value = formatRupiah(metrics.pendapatan),
                    sub = "${metrics.jumlahPembeli} pembeli",
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp, 6.dp, 6.dp, 28.dp),
                )
                StatTile(
                    label = if (metrics.laba >= 0) "Laba" else "Rugi",
                    icon = if (metrics.laba >= 0) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                    value = formatRupiah(kotlin.math.abs(metrics.laba)),
                    sub = margin,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp, 6.dp, 28.dp, 6.dp),
                    valueColor = if (metrics.laba >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
        }
        if (lahan?.optBoolean("contoh", false) == true) {
            Text(
                "Data contoh untuk uji tampilan",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    icon: ImageVector,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    onClick: (() -> Unit)? = null,
    actionIcon: ImageVector? = null,
    sub2: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clip(shape).let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Column(Modifier.padding(start = 14.dp, end = 12.dp, top = 14.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (actionIcon != null) {
                    Icon(
                        actionIcon,
                        contentDescription = "Ganti musim aktif",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(32.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        value,
                        style = if (value.length >= 14) {
                            MaterialTheme.typography.labelMedium
                        } else {
                            MaterialTheme.typography.titleSmall
                        },
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        maxLines = 2,
                    )
                    Text(
                        sub,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (sub2 != null) {
                        Text(
                            sub2,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Kartu musim aktif lebar: foto komoditas di sisi kanan dengan gradasi yang
 * memudar ke kiri agar teks tetap terbaca.
 */
@Composable
private fun MusimHeroTile(
    komoditas: String,
    lahanNama: String,
    mulai: String,
    onSwitch: () -> Unit,
) {
    val foto = remember(komoditas) { komoditasFotoRes(komoditas) }
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        onClick = onSwitch,
        shape = RoundedCornerShape(28.dp, 28.dp, 6.dp, 6.dp),
        color = surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(112.dp)) {
            if (foto != null) {
                Image(
                    painterResource(foto),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.CenterEnd,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(maxWidth * 0.52f),
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.horizontalGradient(
                            0.00f to surface,
                            0.42f to surface,
                            0.64f to surface.copy(alpha = 0.94f),
                            0.84f to surface.copy(alpha = 0f),
                            1.00f to surface.copy(alpha = 0f),
                        )
                    )
                )
            }
            Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Musim aktif",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(surface.copy(alpha = 0.9f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = "Ganti musim aktif",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Grass,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            komoditas,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            lahanNama,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            mulai,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRowModern(item: HistoryItem, shape: Shape) {
    val (icon, tint) = when (item.type) {
        "panen" -> Icons.Filled.Agriculture to MaterialTheme.colorScheme.tertiary
        "jual" -> Icons.Filled.Payments to MaterialTheme.colorScheme.primary
        "lahan" -> Icons.Filled.Grass to MaterialTheme.colorScheme.secondary
        else -> Icons.Filled.EditNote to MaterialTheme.colorScheme.error
    }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                Text(
                    "${formatTanggal(item.tanggal)} · ${item.subtitle.ifEmpty { "-" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                item.amount?.let { formatRupiah(it) } ?: item.detail ?: "-",
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    item.type == "jual" -> MaterialTheme.colorScheme.primary
                    item.amount != null -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
