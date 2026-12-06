package com.taniku.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taniku.app.data.LaporanModel
import com.taniku.app.data.PdfReport
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.hitungLabaRugi
import com.taniku.app.data.idOf
import com.taniku.app.data.pendapatanOf
import com.taniku.app.data.salesOf
import com.taniku.app.data.text
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.SelectField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CHART_COLORS_LIGHT = listOf(
    Color(0xFF2E7D32), Color(0xFFF57C00), Color(0xFFD32F2F), Color(0xFF1976D2),
    Color(0xFF8E24AA), Color(0xFF0097A7), Color(0xFFFBC02D), Color(0xFF5D4037),
    Color(0xFFC2185B), Color(0xFF3949AB), Color(0xFF00897B), Color(0xFF558B2F),
)

@Composable
fun LaporanScreen(repo: TanikuRepository, state: UiState) {
    val revision = state.revision
    val allMusim = remember(revision) {
        repo.musimList().filter { m -> repo.lahanList().any { it.idOf() == m.optLong("lahanId") } }
    }
    if (allMusim.isEmpty()) {
        EmptyState("Belum ada musim tanam untuk dilaporkan", "Tambahkan lahan dan musim tanam dulu.", "📊")
        return
    }

    var selectedId by rememberSaveable { mutableStateOf(0L) }
    val musim = allMusim.find { it.idOf() == selectedId } ?: allMusim.first()
    val musimId = musim.idOf()
    val lahan = repo.lahanById(musim.optLong("lahanId"))

    val (biaya, pendapatan, laba) = remember(revision, musimId) { hitungLabaRugi(repo.data, musimId) }
    val aktivitas = remember(revision, musimId) { repo.aktivitasForMusim(musimId) }
    val panen = remember(revision, musimId) { repo.panenForMusim(musimId) }

    val barisPenjualan = remember(revision, musimId) {
        val rows = mutableListOf<Pair<String, Double>>()
        panen.forEach { p ->
            val sales = salesOf(p)
            if (sales.isEmpty()) {
                rows += "Belum dijual · ${com.taniku.app.data.formatAngka(p.optDouble("kuantitas", 0.0))} ${p.text("satuan")}" to 0.0
            } else {
                sales.forEach { s ->
                    val qty = s.optDouble("kuantitasJual", 0.0)
                    rows += "${s.text("pembeli").ifEmpty { "Pembeli" }} (${com.taniku.app.data.formatAngka(qty)} ${p.text("satuan")})" to
                        qty * s.optDouble("hargaSatuan", 0.0)
                }
            }
        }
        rows
    }
    val biayaByKategori = remember(revision, musimId) {
        val map = LinkedHashMap<String, Double>()
        aktivitas.forEach { a -> map[a.text("kategori")] = (map[a.text("kategori")] ?: 0.0) + a.optDouble("nominal", 0.0) }
        map
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printing by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        SelectField(
            "Pilih Musim Tanam",
            allMusim.map {
                val l = repo.lahanById(it.optLong("lahanId"))
                it.idOf().toString() to "${it.text("komoditas")} · ${l?.text("nama") ?: "-"} (${if (it.text("status") == "aktif") "Aktif" else "Selesai"})"
            },
            musimId.toString(),
            { selectedId = it.toLongOrNull() ?: 0L },
        )
        Spacer(Modifier.height(12.dp))

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("LAPORAN LABA-RUGI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${musim.text("komoditas")} · ${lahan?.text("nama") ?: "-"}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Musim ${musim.text("tglMulai").take(4)} · ${formatTanggal(musim.text("tglMulai"))} s.d. ${if (musim.text("tglSelesai").isNotEmpty()) formatTanggal(musim.text("tglSelesai")) else "sekarang"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(12.dp))

                LaporanSectionTitle("Pendapatan")
                if (barisPenjualan.isEmpty()) {
                    LaporanRow("Belum ada penjualan", "Rp 0", muted = true)
                } else {
                    barisPenjualan.forEach { (label, value) -> LaporanRow(label, formatRupiah(value)) }
                }
                LaporanRow("Total Pendapatan", formatRupiah(pendapatan), bold = true, valueColor = MaterialTheme.colorScheme.primary)

                Spacer(Modifier.height(14.dp))
                LaporanSectionTitle("Biaya Produksi")
                if (biayaByKategori.isEmpty()) {
                    LaporanRow("Belum ada biaya", "Rp 0", muted = true)
                } else {
                    biayaByKategori.forEach { (kategori, value) -> LaporanRow(kategori, formatRupiah(value)) }
                }
                LaporanRow("Total Biaya", formatRupiah(biaya), bold = true, valueColor = MaterialTheme.colorScheme.error)

                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (laba >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (laba >= 0) "Laba Bersih" else "Rugi", style = MaterialTheme.typography.labelLarge)
                        Text(
                            formatRupiah(laba),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (laba >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text("Grafik Biaya per Kategori", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                if (biayaByKategori.isEmpty()) {
                    Text("Belum ada data biaya", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    DoughnutChart(biayaByKategori.entries.map { it.key to it.value })
                }

                Spacer(Modifier.height(18.dp))
                Text("Perbandingan Pendapatan vs Biaya", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                BarComparisonChart(pendapatan, biaya)
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (printing) return@Button
                printing = true
                val model = LaporanModel(
                    komoditas = musim.text("komoditas"),
                    lahanNama = lahan?.text("nama") ?: "-",
                    tglMulai = musim.text("tglMulai"),
                    tglSelesai = musim.text("tglSelesai").ifEmpty { null },
                    pendapatanRows = barisPenjualan,
                    totalPendapatan = pendapatan,
                    biayaRows = biayaByKategori.toList(),
                    totalBiaya = biaya,
                    laba = laba,
                )
                scope.launch {
                    try {
                        val file = withContext(Dispatchers.IO) { PdfReport.build(context, model) }
                        PdfReport.print(context, file, "Taniku - Laporan")
                    } catch (e: Exception) {
                        repo.message("Gagal membuat laporan: ${e.message}", com.taniku.app.data.ToastType.ERROR)
                    } finally {
                        printing = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Print, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Cetak Laporan")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LaporanSectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun LaporanRow(
    label: String,
    value: String,
    bold: Boolean = false,
    muted: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else valueColor,
        )
    }
}

@Composable
private fun DoughnutChart(entries: List<Pair<String, Double>>) {
    val palette = CHART_COLORS_LIGHT
    val totalValue = entries.sumOf { it.second }
    val total = totalValue.takeIf { it > 0 } ?: 1.0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 22.dp.toPx()
                val diameter = size.minDimension - stroke
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                var start = -90f
                entries.forEachIndexed { index, entry ->
                    val sweep = (entry.second / total * 360f).toFloat()
                    drawArc(
                        color = palette[index % palette.size],
                        startAngle = start,
                        sweepAngle = kotlin.math.max(sweep - 2f, 0.5f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke),
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "TOTAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatRupiah(totalValue),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entries.forEachIndexed { index, entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(palette[index % palette.size], RoundedCornerShape(3.dp)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        entry.first,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${Math.round(entry.second / total * 100)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(formatRupiah(entry.second), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BarComparisonChart(pendapatan: Double, biaya: Double) {
    val maxValue = kotlin.math.max(pendapatan, biaya).takeIf { it > 0 } ?: 1.0
    val incomeColor = MaterialTheme.colorScheme.primary
    val costColor = MaterialTheme.colorScheme.error
    val labelColor = MaterialTheme.colorScheme.onSurface
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Column {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val barWidth = size.width / 6f
            val gap = (size.width - barWidth * 2) / 3f
            val chartBottom = size.height - 10f
            val chartHeight = size.height - 38f
            drawLine(
                color = gridColor,
                start = Offset(0f, chartBottom),
                end = Offset(size.width, chartBottom),
                strokeWidth = 1.5f,
            )
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = 11.sp.toPx()
                color = labelColor.toArgb()
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD,
                )
            }
            listOf(
                Triple(pendapatan, incomeColor, 1),
                Triple(biaya, costColor, 2),
            ).forEach { (value, color, position) ->
                val height = (value / maxValue * chartHeight).toFloat()
                val left = gap + (position - 1) * (barWidth + gap)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, chartBottom - height),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                )
                drawContext.canvas.nativeCanvas.drawText(
                    formatRupiah(value),
                    left + barWidth / 2,
                    chartBottom - height - 8.dp.toPx(),
                    paint,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            LegendItem("Pendapatan", incomeColor, formatRupiah(pendapatan))
            Spacer(Modifier.width(24.dp))
            LegendItem("Biaya", costColor, formatRupiah(biaya))
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(5.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
