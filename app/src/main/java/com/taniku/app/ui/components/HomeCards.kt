package com.taniku.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.taniku.app.data.HistoryItem
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.text
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.taniku.app.data.lahanById

internal data class HeroMetrics(
    val biaya: Double,
    val panenLabel: String,
    val pendapatan: Double,
    val laba: Double,
    val jumlahAktivitas: Int,
    val jumlahPanen: Int,
    val jumlahPembeli: Int,
)

internal data class MetricItem(
    val label: String,
    val icon: ImageVector,
    val value: String,
    val sub: String,
    val valueColor: Color? = null,
    val coachKey: String? = null,
    val onClick: () -> Unit,
)

/** Bentuk berkelompok mengikuti web: sudut luar bawah baris terakhir 28dp, sisanya 6dp. */
internal fun groupedMetricShape(index: Int, count: Int): RoundedCornerShape {
    val lastRow = (count - 1) / 2
    val row = index / 2
    val col = index % 2
    val inLastRow = count > 0 && row == lastRow
    val itemsInLastRow = if (count > 0) count - lastRow * 2 else 0
    val bottomStart = if (inLastRow && col == 0) 28.dp else 6.dp
    val bottomEnd = if (inLastRow && (col == 1 || itemsInLastRow == 1)) 28.dp else 6.dp
    return RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 6.dp,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )
}

/** Grid metrik dua kolom; jumlah kartu tidak dibatasi empat. */
@Composable
internal fun MetricsGrid(items: List<MetricItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.withIndex().chunked(2).forEach { chunk ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                chunk.forEach { (index, item) ->
                    StatTile(
                        label = item.label,
                        icon = item.icon,
                        value = item.value,
                        sub = item.sub,
                        modifier = Modifier.weight(1f).testTag("metric-$index"),
                        shape = groupedMetricShape(index, items.size),
                        onClick = item.onClick,
                        valueColor = item.valueColor ?: MaterialTheme.colorScheme.onSurface,
                        coachKey = item.coachKey,
                    )
                }
            }
        }
    }
}

@Composable
internal fun MusimHero(
    repo: TanikuRepository,
    musim: org.json.JSONObject?,
    metrics: HeroMetrics?,
    onSwitch: () -> Unit,
    onKelolaLahan: () -> Unit,
    onOpenLaporan: (String) -> Unit,
) {
    if (musim == null) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().coachTarget("hero"),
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
            val metricItems = listOf(
                MetricItem(
                    label = "Biaya",
                    icon = Icons.Filled.Payments,
                    value = formatRupiah(metrics.biaya),
                    sub = "${metrics.jumlahAktivitas} aktivitas",
                    coachKey = "statBiaya",
                    onClick = { onOpenLaporan("biaya") },
                ),
                MetricItem(
                    label = "Panen",
                    icon = Icons.Filled.Agriculture,
                    value = metrics.panenLabel,
                    sub = "${metrics.jumlahPanen} catatan",
                    valueColor = MaterialTheme.colorScheme.primary,
                    onClick = { onOpenLaporan("panen") },
                ),
                MetricItem(
                    label = "Penjualan",
                    icon = Icons.Filled.ShoppingCart,
                    value = formatRupiah(metrics.pendapatan),
                    sub = "${metrics.jumlahPembeli} pembeli",
                    onClick = { onOpenLaporan("penjualan") },
                ),
                MetricItem(
                    label = if (metrics.laba >= 0) "Laba" else "Rugi",
                    icon = if (metrics.laba >= 0) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    value = formatRupiah(kotlin.math.abs(metrics.laba)),
                    sub = margin,
                    valueColor = if (metrics.laba >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    onClick = { onOpenLaporan("laba") },
                ),
            )
            MetricsGrid(metricItems)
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
internal fun StatTile(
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
    coachKey: String? = null,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clip(shape)
            .let { if (coachKey != null) it.coachTarget(coachKey) else it }
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Column(Modifier.padding(12.dp)) {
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
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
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
internal fun MusimHeroTile(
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
        modifier = Modifier.fillMaxWidth().coachTarget("hero"),
    ) {
        val heroHeight = (112 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp
        BoxWithConstraints(Modifier.fillMaxWidth().height(heroHeight)) {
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
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Musim aktif",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = "Ganti musim aktif",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Landscape,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(12.dp))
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
internal fun HistoryRowModern(item: HistoryItem, shape: Shape) {
    val (icon, tint) = when (item.type) {
        "panen" -> Icons.Filled.Agriculture to MaterialTheme.colorScheme.tertiary
        "jual" -> Icons.Filled.Payments to MaterialTheme.colorScheme.primary
        "lahan" -> Icons.Filled.Landscape to MaterialTheme.colorScheme.onSurfaceVariant
        "saprotan" -> Icons.Filled.Inventory2 to MaterialTheme.colorScheme.secondary
        else -> Icons.Filled.Description to MaterialTheme.colorScheme.error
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
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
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
                color = tint,
            )
        }
    }
}
