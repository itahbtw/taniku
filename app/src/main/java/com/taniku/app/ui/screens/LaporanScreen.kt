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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.taniku.app.ui.theme.LocalChartColors
import com.taniku.app.ui.components.PageTitle
import com.taniku.app.ui.components.BackToTopButton
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.taniku.app.data.num
import com.taniku.app.data.pendapatanOf
import com.taniku.app.data.salesOf
import com.taniku.app.data.text
import com.taniku.app.ui.components.BarComparisonChart
import com.taniku.app.ui.components.EmptyState
import com.taniku.app.ui.components.SelectField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.taniku.app.data.activeMusim
import com.taniku.app.data.aktivitasForMusim
import com.taniku.app.data.lahanById
import com.taniku.app.data.musimById
import com.taniku.app.data.musimList
import com.taniku.app.data.panenForMusim
import com.taniku.app.data.saprotanById

private val CHART_COLORS_LIGHT = listOf(
    Color(0xFF2E7D32), Color(0xFFF57C00), Color(0xFFD32F2F), Color(0xFF1976D2),
    Color(0xFF8E24AA), Color(0xFF0097A7), Color(0xFFFBC02D), Color(0xFF5D4037),
    Color(0xFFC2185B), Color(0xFF3949AB), Color(0xFF00897B), Color(0xFF558B2F),
)

@Composable
fun LaporanScreen(
    repo: TanikuRepository,
    state: UiState,
    focus: String = "semua",
    onBack: () -> Unit = {},
    onKelolaLahan: () -> Unit = {},
    snackbarVisible: Boolean = false,
) {
    val revision = state.revision
    val musimList = remember(revision) { repo.musimList() }
    var selectedMusimId by rememberSaveable { mutableStateOf<Long?>(null) }
    val musimAktif = remember(revision) { repo.activeMusim() }
    val musim = selectedMusimId?.let { repo.musimById(it) } ?: musimAktif
    if (musim == null) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            LaporanHeader(onBack)
            EmptyState(
                "Belum ada musim tanam aktif",
                "Mulai musim tanam dari Beranda atau menu Lahan untuk melihat laporan.",
                "📊",
                actionLabel = "Kelola Lahan",
                onAction = onKelolaLahan,
            )
        }
        return
    }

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
                    rows += "${s.text("pembeli").ifEmpty { "Pembeli" }} (${com.taniku.app.data.formatAngka(qty)} ${s.text("satuan").ifEmpty { p.text("satuan") }})" to
                        qty * s.optDouble("hargaSatuan", 0.0)
                }
            }
        }
        rows
    }
    val biayaByKategori = remember(revision, musimId) {
        val map = LinkedHashMap<String, Double>()
        aktivitas.forEach { a ->
            val sid = a.optLong("saprotanId")
            val nilaiStok = if (sid > 0) {
                a.num("saprotanJumlah") * (repo.saprotanById(sid)?.num("harga") ?: 0.0)
            } else {
                0.0
            }
            val total = a.optDouble("nominal", 0.0) + nilaiStok
            map[a.text("kategori")] = (map[a.text("kategori")] ?: 0.0) + total
        }
        map
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printing by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val showBackToTop by remember { derivedStateOf { scrollState.value > 600 } }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
    ) {
        LaporanHeader(onBack)
        if (musimList.size > 1) {
            val aktifId = musimAktif?.idOf() ?: -1L
            SelectField(
                "Musim",
                musimList.map { m ->
                    val lahanNama = repo.lahanById(m.optLong("lahanId"))?.text("nama") ?: "-"
                    m.idOf().toString() to "${m.text("komoditas")} · $lahanNama (${m.text("tglMulai").take(4)})" +
                        if (m.idOf() == aktifId) " · aktif" else ""
                },
                musim.idOf().toString(),
                { selectedMusimId = it.toLongOrNull() },
            )
            Spacer(Modifier.height(8.dp))
        }
        if (focus != "semua") {
            Text(
                "Fokus: " + when (focus) {
                    "biaya" -> "Biaya"
                    "panen" -> "Panen"
                    "penjualan" -> "Penjualan"
                    "laba" -> "Laba/Rugi"
                    else -> focus
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp)) {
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

                val totalPanenQty = remember(revision, musimId) { panen.sumOf { it.optDouble("kuantitas", 0.0) } }
                val primarySatuan = remember(revision, musimId) { panen.firstOrNull()?.text("satuan")?.ifEmpty { "kg" } ?: "kg" }
                val pricePoints = remember(revision, musimId) {
                    buildList {
                        panen.forEach { p ->
                            salesOf(p).forEach { s ->
                                val qty = s.optDouble("kuantitasJual", 0.0)
                                val harga = s.optDouble("hargaSatuan", 0.0)
                                if (qty > 0 && harga > 0) {
                                    add(
                                        Triple(
                                            s.text("tglJual").ifEmpty { p.text("tglPanen") },
                                            qty,
                                            harga,
                                        ),
                                    )
                                }
                            }
                        }
                    }.sortedBy { it.first }
                }
                if (totalPanenQty > 0 || pricePoints.isNotEmpty()) {
                    val sumQty = pricePoints.sumOf { it.second }
                    val sumVal = pricePoints.sumOf { it.second * it.third }
                    val hpp = if (totalPanenQty > 0) biaya / totalPanenQty else null
                    val avgHarga = if (sumQty > 0) sumVal / sumQty else null
                    val minHarga = pricePoints.minOfOrNull { it.third }
                    val maxHarga = pricePoints.maxOfOrNull { it.third }
                    val marginPct = if (pendapatan > 0) Math.round((laba / pendapatan) * 100).toInt() else null

                    Spacer(Modifier.height(18.dp))
                    LaporanSectionTitle("Analitik Panen & Harga")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsTile(
                            label = "Biaya / $primarySatuan",
                            value = hpp?.let { formatRupiah(it) } ?: "-",
                            modifier = Modifier.weight(1f),
                        )
                        AnalyticsTile(
                            label = "Rata-rata jual / $primarySatuan",
                            value = avgHarga?.let { formatRupiah(it) } ?: "-",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsTile(
                            label = "Rentang harga",
                            value = if (minHarga != null && maxHarga != null) {
                                "${formatRupiah(minHarga)} – ${formatRupiah(maxHarga)}"
                            } else {
                                "-"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        AnalyticsTile(
                            label = "Margin laba",
                            value = marginPct?.let { "$it%" } ?: "-",
                            valueColor = if (marginPct != null && marginPct < 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pricePoints.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Tren Harga Jual / $primarySatuan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        PriceTrendChart(pricePoints.map { it.first to it.third })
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
        BackToTopButton(
            visible = showBackToTop,
            lifted = snackbarVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            onClick = { scope.launch { scrollState.animateScrollTo(0) } },
        )
    }
}

@Composable
private fun LaporanHeader(onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Beranda")
        }
        PageTitle("Laporan", Modifier.padding(start = 2.dp))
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
    val palette = LocalChartColors.current
    val totalValue = entries.sumOf { it.second }
    val total = totalValue.takeIf { it > 0 } ?: 1.0
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 24.dp.toPx()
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
                    "TOTAL BIAYA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatRupiah(totalValue),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        formatRupiah(entry.second),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${Math.round(entry.second / total * 100)}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette[index % palette.size],
                    )
                }
            }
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

@Composable
private fun AnalyticsTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PriceTrendChart(points: List<Pair<String, Double>>) {
    if (points.size < 2) return
    val lineColor = MaterialTheme.colorScheme.primary
    val fillColor = lineColor.copy(alpha = 0.14f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val minPrice = points.minOf { it.second }
    val maxPrice = points.maxOf { it.second }
    val span = (maxPrice - minPrice).takeIf { it > 0 } ?: 1.0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Maks: ${formatRupiah(maxPrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Min: ${formatRupiah(minPrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                val padX = 10.dp.toPx()
                val padY = 12.dp.toPx()
                val w = (size.width - padX * 2).coerceAtLeast(1f)
                val h = (size.height - padY * 2).coerceAtLeast(1f)

                drawLine(gridColor, Offset(padX, padY), Offset(size.width - padX, padY), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(padX, padY + h / 2), Offset(size.width - padX, padY + h / 2), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(padX, padY + h), Offset(size.width - padX, padY + h), strokeWidth = 1.dp.toPx())

                val coords = points.mapIndexed { idx, (_, price) ->
                    val x = padX + (w * idx / (points.size - 1))
                    val norm = ((price - minPrice) / span).toFloat()
                    val y = padY + h * (1f - norm)
                    Offset(x, y)
                }

                val fillPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(coords.first().x, padY + h)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, padY + h)
                    close()
                }
                drawPath(fillPath, fillColor)

                val linePath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) lineTo(coords[i].x, coords[i].y)
                }
                drawPath(linePath, lineColor, style = Stroke(width = 2.5.dp.toPx()))

                coords.forEach { pt ->
                    drawCircle(lineColor, radius = 4.dp.toPx(), center = pt)
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    formatTanggal(points.first().first),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatTanggal(points.last().first),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
