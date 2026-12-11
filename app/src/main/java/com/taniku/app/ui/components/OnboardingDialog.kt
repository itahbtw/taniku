package com.taniku.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private data class OnboardingStep(val icon: String, val title: String, val body: String)

private val ONBOARDING_STEPS = listOf(
    OnboardingStep(
        "🏠",
        "Home",
        "Di Home kamu melihat musim aktif, biaya, panen, penjualan, dan laba. Tombol + di kanan bawah membuka aksi cepat Lahan, Aktivitas, Panen, dan Saprotan. Tombol Ke atas di tengah bawah membawamu kembali ke atas daftar.",
    ),
    OnboardingStep(
        "🌱",
        "Lahan & musim",
        "Buka tab Lahan untuk menambah lahan, membuat musim tanam, memilih komoditas, dan menutup musim yang sudah selesai.",
    ),
    OnboardingStep(
        "📦",
        "Saprotan",
        "Catat stok pupuk, pestisida, benih/bibit, dan alat di tab Saprotan. Stok berkurang otomatis saat dipakai di aktivitas, dan nilainya masuk biaya produksi di Laporan. Bibit cabai/tomat dihitung per batang.",
    ),
    OnboardingStep(
        "🔎",
        "Cari & filter",
        "Gunakan kolom cari dan tombol filter. Tombol × menghapus pencarian. Saat filter aktif, tombol filter terisi dan ringkasan filter muncul di bawah pencarian.",
    ),
    OnboardingStep(
        "📊",
        "Laporan",
        "Laporan merangkum pendapatan dan biaya produksi — termasuk nilai stok Saprotan yang terpakai — dari musim aktif. Ketuk kartu Biaya, Panen, Penjualan, atau Laba di Home untuk langsung membuka fokusnya, dan cetak laporan PDF dari tombol bawah.",
    ),
    OnboardingStep(
        "☰",
        "Menu",
        "Menu kanan atas berisi akun, sinkron, cadangan, tema, bantuan, update, dan pilihan beta. Di Tema & warna ada Ukuran teks dan Kontras untuk bacaan yang nyaman di bawah matahari. Cadangkan data sebelum berganti perangkat.",
    ),
)

@Composable
fun OnboardingDialog(onFinish: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    val current = ONBOARDING_STEPS[step]
    val last = step == ONBOARDING_STEPS.lastIndex
    AlertDialog(
        onDismissRequest = onFinish,
        icon = { Text(current.icon, style = MaterialTheme.typography.headlineMedium) },
        title = { Text(current.title) },
        text = {
            Column {
                Text(current.body)
                Spacer(Modifier.height(12.dp))
                Text(
                    "${step + 1} dari ${ONBOARDING_STEPS.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (last) onFinish() else step++
                },
            ) { Text(if (last) "Mulai" else "Selanjutnya") }
        },
        dismissButton = {
            TextButton(onClick = onFinish) { Text("Lewati") }
        },
    )
}
