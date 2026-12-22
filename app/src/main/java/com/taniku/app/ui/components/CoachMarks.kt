package com.taniku.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Peta posisi elemen target tur. Diisi lewat [coachTarget] pada elemen yang
 * menjadi sorotan; tur hanya menampilkan langkah yang targetnya terdaftar.
 */
object CoachMarkTargets {
    val positions = mutableStateMapOf<String, Rect>()
}

/** Penanda posisi elemen untuk Coach Marks (tour produk). */
fun Modifier.coachTarget(key: String): Modifier = onGloballyPositioned { coordinates ->
    CoachMarkTargets.positions[key] = coordinates.boundsInRoot()
}

private data class CoachStep(val key: String, val title: String, val body: String)

private val COACH_STEPS = listOf(
    CoachStep(
        "hero",
        "Musim aktif",
        "Ini kartu musim yang sedang berjalan. Ketuk untuk mengganti musim aktif — semua ringkasan dan laporan mengikuti musim ini.",
    ),
    CoachStep(
        "statBiaya",
        "Biaya, panen, penjualan, laba",
        "Empat kartu ini ringkasan musim aktif. Ketuk Biaya, Panen, Penjualan, atau Laba untuk langsung membuka Laporan dengan fokusnya.",
    ),
    CoachStep(
        "fab",
        "Catat cepat",
        "Tombol + membuka aksi cepat: catat Lahan, Aktivitas, Panen, dan Saprotan baru tanpa berpindah tab.",
    ),
    CoachStep(
        "navSaprotan",
        "Saprotan",
        "Di tab ini stok pupuk, pestisida, benih/bibit, dan alat tercatat. Stok berkurang otomatis saat dipakai di aktivitas.",
    ),
    CoachStep(
        "menu",
        "Menu akun & tema",
        "Dari titik tiga ini ada akun dan sinkron, cadangan data, Tema & warna (mode terang/gelap dan pilihan warna), bantuan, dan cek update.",
    ),
)

/**
 * Tur produk dengan sorotan (coach marks): area di luar target digelapkan,
 * target diterangi lubang bercahaya, dan penjelasan menempel di dekatnya.
 */
@Composable
fun CoachMarkTour(onFinish: () -> Unit) {
    // Baca peta posisi agar komposisi mengikuti target yang terdaftar.
    val positions = CoachMarkTargets.positions
    val steps = COACH_STEPS.filter { positions.containsKey(it.key) }
    if (steps.isEmpty()) return

    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    val index = stepIndex.coerceIn(0, steps.lastIndex)
    val current = steps[index]
    val target = positions[current.key] ?: return
    val density = LocalDensity.current
    val highlightColor = MaterialTheme.colorScheme.primary
    val dimColor = Color.Black.copy(alpha = 0.62f)

    BackHandler { onFinish() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val pad = 8.dp
        val targetLeft = with(density) { target.left.toDp() } - pad
        val targetTop = with(density) { target.top.toDp() } - pad
        val targetRight = with(density) { target.right.toDp() } + pad
        val targetBottom = with(density) { target.bottom.toDp() } + pad

        Canvas(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null) { },
        ) {
            // Gelapkan seluruh layar, lalu buka lubang di sekitar target (XOR).
            val region = Path().apply {
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    RoundRect(
                        rect = androidx.compose.ui.geometry.Rect(
                            targetLeft.toPx(),
                            targetTop.toPx(),
                            targetRight.toPx(),
                            targetBottom.toPx(),
                        ),
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    ),
                )
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            }
            drawPath(region, dimColor)
            drawRoundRect(
                color = highlightColor,
                topLeft = Offset(targetLeft.toPx(), targetTop.toPx()),
                size = Size(
                    (targetRight - targetLeft).toPx(),
                    (targetBottom - targetTop).toPx(),
                ),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        val cardWidth = minOf(screenWidth - 32.dp, 340.dp)
        val estimatedCardHeight = 230.dp
        val placeBelow = targetTop < screenHeight / 2
        val cardX = targetLeft.coerceIn(16.dp, (screenWidth - cardWidth - 16.dp).coerceAtLeast(16.dp))
        val cardY = if (placeBelow) {
            (targetBottom + 12.dp).coerceAtMost(screenHeight - estimatedCardHeight - 16.dp)
        } else {
            (targetTop - estimatedCardHeight - 12.dp).coerceAtLeast(16.dp)
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 8.dp,
            modifier = Modifier
                .offset(x = cardX, y = cardY)
                .widthIn(max = cardWidth)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(
                        current.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${index + 1}/${steps.size}",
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
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = onFinish,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                    ) { Text("Lewati", maxLines = 1) }
                    Spacer(Modifier.weight(1f))
                    if (index > 0) {
                        TextButton(
                            onClick = { stepIndex-- },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        ) { Text("Kembali", maxLines = 1) }
                    }
                    Button(
                        onClick = {
                            if (index == steps.lastIndex) onFinish() else stepIndex++
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    ) {
                        Text(
                            if (index == steps.lastIndex) "Mulai" else "Selanjutnya",
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
