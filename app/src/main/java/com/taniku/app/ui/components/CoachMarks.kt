package com.taniku.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.sp

/**
 * Peta posisi elemen target tur. Diisi lewat [coachTarget] pada elemen yang
 * menjadi sorotan; tur hanya menampilkan langkah yang targetnya terdaftar.
 */
object CoachMarkTargets {
    val positions = mutableStateMapOf<String, Rect>()
    var epoch by mutableIntStateOf(0)

    /** Hapus posisi lama dan picu ulang pendaftaran target pada komposisi berikutnya. */
    fun clear() {
        positions.clear()
        epoch++
    }
}

/** Penanda posisi elemen untuk Coach Marks (tour produk). */
fun Modifier.coachTarget(key: String): Modifier = composed {
    val epoch = CoachMarkTargets.epoch
    onGloballyPositioned { coordinates ->
        if (epoch == CoachMarkTargets.epoch) {
            CoachMarkTargets.positions[key] = coordinates.boundsInRoot()
        }
    }
}

private data class CoachStep(
    val key: String?,
    val page: String? = null,
    val title: String,
    val body: String,
    val tip: String = "",
    val flow: List<String> = emptyList(),
)

private val COACH_STEPS = listOf(
    CoachStep(
        key = null,
        title = "Selamat datang di Taniku",
        body = "Alur pencatatan usahatani cukup 4 langkah sederhana:",
        flow = listOf(
            "Lahan & Musim",
            "Aktivitas & Saprotan",
            "Panen & Penjualan",
            "Laporan Laba-Rugi",
        ),
        tip = "Tips: Semua data tersimpan otomatis di perangkat dan bisa dipakai saat offline.",
    ),
    CoachStep(
        key = "hero",
        page = "home",
        title = "Musim aktif",
        body = "Ini kartu musim yang sedang berjalan. Ketuk untuk mengganti musim aktif — semua ringkasan dan laporan mengikuti musim ini.",
        tip = "Tips: Kamu bisa mencatat beberapa lahan & musim sekaligus.",
    ),
    CoachStep(
        key = "statBiaya",
        page = "home",
        title = "Ringkasan musim aktif",
        body = "Empat kartu merangkum biaya, panen, penjualan, dan laba. Ketuk kartu untuk langsung membuka Laporan.",
        tip = "Tips: Pantau margin laba untuk menilai efektivitas biaya.",
    ),
    CoachStep(
        key = "fab",
        page = "home",
        title = "Catat cepat",
        body = "Tombol + membuka aksi cepat: catat Lahan, Aktivitas, Panen, dan Saprotan baru tanpa berpindah tab.",
        tip = "Tips: Pilih Lahan, Aktivitas, Panen, atau Saprotan untuk langsung membuka form pencatatan.",
    ),
    CoachStep(
        key = "lahanAdd",
        page = "lahan",
        title = "Tambah lahan",
        body = "Tombol + Lahan mendaftarkan lahan baru. Isi nama, luas, dan lokasi agar catatan aktivitas serta panen bisa dipilah per lahan.",
        tip = "Tips: Cari lahan atau buka Filter untuk menyaring daftar.",
    ),
    CoachStep(
        key = "lahanList",
        page = "lahan",
        title = "Daftar lahan & musim tanam",
        body = "Setelah ada lahan, tiap kartu menampilkan musim aktifnya. Tombol + Buat Musim Tanam memulai musim baru, sedangkan Tutup mengakhiri musim yang sudah selesai.",
        tip = "Tips: Tutup musim aktif lebih dulu sebelum menghapus lahannya.",
    ),
    CoachStep(
        key = "aktivitasAdd",
        page = "aktivitas",
        title = "Catat aktivitas & biaya",
        body = "Tombol + Catat mencatat pemupukan, penyiangan, penyemprotan, pengairan, atau tenaga kerja. Kolom pencarian dan Filter membantu menemukan catatan lama.",
        tip = "Tips: Pilih saprotan dari stok agar pemakaiannya terpotong otomatis.",
    ),
    CoachStep(
        key = "aktivitasList",
        page = "aktivitas",
        title = "Daftar aktivitas",
        body = "Setelah ada catatan, nominal di tiap kartu sudah termasuk nilai stok saprotan terpakai. Ketuk kartu untuk mengedit, atau tahan untuk memilih beberapa catatan; bila masih kosong, ketuk + Catat.",
        tip = "Tips: Nilai stok terpakai ikut dihitung ke total biaya produksi.",
    ),
    CoachStep(
        key = "panenAdd",
        page = "panen",
        title = "Catat panen & penjualan",
        body = "Tombol + Catat mencatat hasil panen sekaligus penjualan ke beberapa pembeli. Satu panen bisa dijual bertahap dengan satuan yang bisa dipilih.",
        tip = "Tips: Satuan yang tidak sebanding (mis. ikat vs kg) tidak dihitung ke sisa panen.",
    ),
    CoachStep(
        key = "panenList",
        page = "panen",
        title = "Sisa & progres panen",
        body = "Setelah ada panen, tiap kartu menampilkan sisa panen dan bilah progres penjualan. Ketuk kartu untuk menambah pembeli baru; bila masih kosong, ketuk + Catat.",
        tip = "Tips: Panen yang belum dijual tetap tercatat sebagai sisa panen.",
    ),
    CoachStep(
        key = "saprotanAdd",
        page = "saprotan",
        title = "Tambah item saprotan",
        body = "Tombol + Item menambah pupuk, pestisida, benih/bibit, atau alat beserta stok, stok minimum, dan harga satuan.",
        tip = "Tips: Gunakan Filter untuk melihat stok menipis atau kategori tertentu.",
    ),
    CoachStep(
        key = "saprotanList",
        page = "saprotan",
        title = "Stok & gerakan saprotan",
        body = "Setelah ada item, bilah stok menunjukkan sisa terhadap kapasitas. Stok berkurang otomatis saat dipakai di aktivitas, dan tombol Tambah stok mengisi ulang; bila masih kosong, ketuk + Item.",
        tip = "Tips: Badge stok menipis muncul saat sisa di bawah batas minimum.",
    ),
    CoachStep(
        key = "laporanSummary",
        page = "laporan",
        title = "Laporan laba-rugi",
        body = "Pilih musim tanam untuk melihat pendapatan, biaya produksi, dan laba/rugi, termasuk perbandingan Pendapatan vs Biaya.",
        tip = "Tips: Tombol Cetak menghasilkan PDF yang hanya berisi area laporan.",
    ),
    CoachStep(
        key = "laporanAnalytics",
        page = "laporan",
        title = "Analitik & ekspor",
        body = "Analitik Panen & Harga, Tren Harga Jual, serta grafik biaya dan pendapatan membantu menilai musim. Menu akun menyediakan Ekspor CSV dan Cetak Laporan.",
        tip = "Tips: Ekspor CSV menghasilkan empat berkas untuk Lahan, Aktivitas, Panen, dan Saprotan.",
    ),
    CoachStep(
        key = "bottomNav",
        title = "Pindah tab",
        body = "Lima tab di bawah membuka Beranda, Lahan, Aktivitas, Panen, dan Saprotan. Halaman Laporan dibuka dari kartu ringkasan Beranda.",
        tip = "Tips: Tab aktif ditandai pil hijau, bukan kotak persegi.",
    ),
    CoachStep(
        key = "menu",
        title = "Menu akun & tema",
        body = "Dari titik tiga ini ada akun dan sinkron, cadangan data, ekspor CSV, Tema & warna, bantuan, dan cek update.",
        tip = "Tips: Panduan ini bisa diulang kapan saja lewat menu Bantuan.",
    ),
)

/**
 * Tur produk dengan sorotan (coach marks): diawali kartu sambutan alur
 * pencatatan, lalu area di luar target digelapkan, target diterangi lubang
 * bercahaya yang bergerak halus antar langkah, dan kartu penjelasan
 * diposisikan otomatis berdasarkan tinggi terukur.
 */
@Composable
fun CoachMarkTour(
    onFinish: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val positions = CoachMarkTargets.positions
    val steps = COACH_STEPS
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var cardHeightPx by remember { mutableIntStateOf(0) }
    var targetReady by remember { mutableStateOf(true) }
    var lastPage by remember { mutableStateOf<String?>(null) }
    val index = stepIndex.coerceIn(0, steps.lastIndex)
    val current = steps[index]

    // Pindah ke halaman langkah sebelum menempatkan sorotan. Bersihkan posisi
    // lama pada perpindahan halaman agar tidak memakai boundsInRoot() basi,
    // lalu tunggu target baru terdaftar (bila tidak ada, kartu tengah dipakai).
    LaunchedEffect(index, current.page, current.key) {
        if (current.page != lastPage) {
            CoachMarkTargets.clear()
            lastPage = current.page
            if (current.page != null) onNavigate(current.page)
            targetReady = false
            val deadline = System.currentTimeMillis() + 500
            while (System.currentTimeMillis() < deadline) {
                if (current.key == null || CoachMarkTargets.positions.containsKey(current.key)) break
                delay(40)
            }
            targetReady = true
        } else {
            targetReady = true
        }
    }

    val finish: () -> Unit = {
        CoachMarkTargets.clear()
        onFinish()
    }
    val rawTarget = if (targetReady) current.key?.let { positions[it] } else null
    val density = LocalDensity.current
    val highlightColor = MaterialTheme.colorScheme.primary
    val dimColor = Color.Black.copy(alpha = 0.62f)
    val haloColor = highlightColor.copy(alpha = 0.28f)

    BackHandler { finish() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val padPx = with(density) { 8.dp.toPx() }
        val cardWidth = minOf(screenWidth - 32.dp, 350.dp)
        val cardReady = cardHeightPx > 0
        val measuredCardHeight = if (cardReady) with(density) { cardHeightPx.toDp() } else 0.dp
        val gap = 16.dp
        val rawTopDp = rawTarget?.let { with(density) { (it.top - padPx).coerceAtLeast(0f).toDp() } }
        val rawBottomDp = rawTarget?.let { with(density) { (it.bottom + padPx).toDp() } }
        val fitsAbove = rawTopDp != null && cardReady &&
            (rawTopDp - measuredCardHeight - gap) >= 16.dp
        val fitsBelow = rawBottomDp != null && cardReady &&
            (rawBottomDp + gap + measuredCardHeight) <= (screenHeight - 16.dp)
        // Bila kartu tidak muat tepat di atas/bawah tanpa menabrak sorotan,
        // tampilkan kartu tengah dengan redupan penuh (tanpa sorotan menyesatkan).
        val placeBelow = fitsBelow && (!fitsAbove || ((rawTopDp!! + rawBottomDp!!) / 2) < screenHeight / 2)
        val target = rawTarget?.takeIf { fitsAbove || fitsBelow }

        val targetLeftPx = target?.let { (it.left - padPx).coerceAtLeast(0f) } ?: 0f
        val targetTopPx = target?.let { (it.top - padPx).coerceAtLeast(0f) } ?: 0f
        val targetRightPx = target?.let { it.right + padPx } ?: 0f
        val targetBottomPx = target?.let { it.bottom + padPx } ?: 0f

        val animSpec = spring<Float>(stiffness = Spring.StiffnessMediumLow)
        val animLeft by animateFloatAsState(targetLeftPx, animSpec, label = "coachLeft")
        val animTop by animateFloatAsState(targetTopPx, animSpec, label = "coachTop")
        val animRight by animateFloatAsState(targetRightPx, animSpec, label = "coachRight")
        val animBottom by animateFloatAsState(targetBottomPx, animSpec, label = "coachBottom")

        Canvas(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null) { },
        ) {
            if (target == null) {
                drawRect(dimColor)
            } else {
                val r = 24.dp.toPx()
                val hole = Rect(animLeft, animTop, animRight, animBottom)
                val region = Path().apply {
                    addRect(Rect(0f, 0f, size.width, size.height))
                    addRoundRect(RoundRect(rect = hole, cornerRadius = CornerRadius(r, r)))
                    fillType = PathFillType.EvenOdd
                }
                drawPath(region, dimColor)
                drawRoundRect(
                    color = haloColor,
                    topLeft = Offset(hole.left - 3.dp.toPx(), hole.top - 3.dp.toPx()),
                    size = Size(hole.width + 6.dp.toPx(), hole.height + 6.dp.toPx()),
                    cornerRadius = CornerRadius(r + 3.dp.toPx(), r + 3.dp.toPx()),
                    style = Stroke(width = 6.dp.toPx()),
                )
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(hole.left, hole.top),
                    size = Size(hole.width, hole.height),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        val cardX = if (target == null) {
            (screenWidth - cardWidth) / 2
        } else {
            with(density) { targetLeftPx.toDp() }
                .coerceIn(16.dp, (screenWidth - cardWidth - 16.dp).coerceAtLeast(16.dp))
        }
        val cardY = if (target == null) {
            ((screenHeight - measuredCardHeight) / 2).coerceAtLeast(16.dp)
        } else if (placeBelow) {
            rawBottomDp!! + gap
        } else {
            rawTopDp!! - measuredCardHeight - gap
        }
        val animCardX by animateDpAsState(cardX, spring(stiffness = Spring.StiffnessMediumLow), label = "cardX")
        val animCardY by animateDpAsState(cardY, spring(stiffness = Spring.StiffnessMediumLow), label = "cardY")

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 10.dp,
            modifier = Modifier
                .alpha(if (cardReady) 1f else 0f)
                .offset(x = animCardX, y = animCardY)
                .widthIn(max = cardWidth)
                .clip(RoundedCornerShape(22.dp))
                .onSizeChanged { cardHeightPx = it.height },
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        current.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${index + 1} / ${steps.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    current.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (current.flow.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        current.flow.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                pair.forEachIndexed { colIdx, label ->
                                    val num = rowIdx * 2 + colIdx + 1
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        ) {
                                            Text(
                                                "$num",
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (current.tip.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            current.tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    steps.indices.forEach { i ->
                        val active = i == index
                        val done = i < index
                        val dotWidth by animateDpAsState(if (active) 20.dp else 7.dp, label = "dotW")
                        val dotColor = when {
                            active -> MaterialTheme.colorScheme.primary
                            done -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(width = dotWidth, height = 7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable { stepIndex = i },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = finish,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) { Text("Lewati", maxLines = 1) }
                    Spacer(Modifier.weight(1f))
                    if (index > 0) {
                        TextButton(
                            onClick = { stepIndex-- },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) { Text("Kembali", maxLines = 1) }
                    }
                    Button(
                        onClick = {
                            if (index == steps.lastIndex) finish() else stepIndex++
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        Text(
                            when (index) {
                                0 -> "Mulai Tur"
                                steps.lastIndex -> "Selesai"
                                else -> "Selanjutnya"
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
