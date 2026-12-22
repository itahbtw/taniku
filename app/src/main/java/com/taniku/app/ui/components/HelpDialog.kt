package com.taniku.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taniku.app.BuildConfig

private val FAQ = listOf(
    "Mulai dari mana?" to
        "Buka menu Lahan, tambahkan lahan, lalu buat musim tanam. Setelah itu aktivitas, panen, dan stok saprotan bisa dicatat dari Beranda dan tab Saprotan.",
    "Apa itu musim aktif?" to
        "Musim yang dipakai untuk kartu ringkasan di Beranda. Kamu bisa menggantinya dengan menekan kartu Musim aktif. Ketuk kartu Biaya, Panen, Penjualan, atau Laba untuk langsung membuka Laporan dengan fokusnya.",
    "Apa itu Saprotan?" to
        "Stok sarana produksi — pupuk, pestisida, benih/bibit, dan alat — yang tercatat di tab Saprotan. Setiap item punya kategori, stok, stok minimum, dan harga beli per satuan.",
    "Kenapa stok berkurang sendiri?" to
        "Stok berkurang otomatis saat dipakai di aktivitas yang tertaut (pemilih Saprotan di form aktivitas hanya menampilkan item yang relevan dengan jenisnya). Stok juga bisa dikoreksi lewat tombol pensil, misalnya karena rusak saat penyimpanan.",
    "Benih atau bibit, satuannya apa?" to
        "Cabai dan tomat ditanam dari bibit (disemai dulu, lalu dipindah), dihitung per batang. Padi dan jagung dari benih per kg. Bawang merah konvensional dari umbi bibit per kg.",
    "Kenapa biaya aktivitas Rp0 tapi tetap ada biayanya di Laporan?" to
        "Aktivitas yang memakai stok Saprotan hanya mencatat upah tenaga kerja (boleh Rp0 bila dikerjakan sendiri). Nilai barang yang terpakai tetap dihitung sebagai biaya produksi di Laporan dari harga beli per item — misalnya terpakai 1 liter dari harga 2 liter Rp100.000, biayanya Rp50.000.",
    "Teks terlalu kecil dibaca di kebun?" to
        "Sesuaikan Ukuran font di Pengaturan Android (Setelan > Tampilan > Ukuran font) — aplikasi mengikutinya otomatis. Di bawah matahari terik, mode Gelap di Menu > Tema & warna juga bisa membantu.",
    "Kenapa data tidak sinkron?" to
        "Pastikan internet tersambung dan akun sudah masuk. Buka Menu > Akun & Sinkronisasi, lalu ketuk Sinkron sekarang. Data tetap tersimpan lokal meski sinkron gagal.",
    "Apa arti badge Offline?" to
        "Aplikasi sedang memakai data lokal. Saat koneksi kembali, perubahan akan dicoba disinkronkan lagi.",
    "Bagaimana mencadangkan data?" to
        "Buka Menu, pilih Cadangkan data. Kamu bisa mengunci file cadangan dengan kata sandi. Simpan file di tempat yang aman.",
    "Bagaimana ikut beta?" to
        "Buka Menu, pilih Cek update aplikasi, lalu aktifkan Ikut beta di dalam dialog update.",
)

@Composable
fun HelpDialog(onDismiss: () -> Unit, onReplayTour: () -> Unit = {}) {
    FormDialog(title = "Bantuan & FAQ", onDismiss = onDismiss) {
        Column {
            Text(
                "Langkah awal: tambahkan lahan, buat musim tanam, lalu catat aktivitas, panen, dan stok saprotan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onDismiss(); onReplayTour() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Putar ulang tur") }
            FAQ.forEach { (question, answer) ->
                Spacer(Modifier.height(14.dp))
                Text(question, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(3.dp))
                Text(
                    answer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("Tentang Taniku")
            Text(
                "Taniku membantu mencatat lahan, musim tanam, aktivitas, biaya, panen, dan laporan laba-rugi usahatani cabai. Data tersinkron otomatis lewat akun.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Versi aplikasi", style = MaterialTheme.typography.labelSmall)
                    Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(4.dp))
            val context = LocalContext.current
            AboutLink("🌐", "Website Taniku", BuildConfig.SITE_URL) { openUrl(context, it) }
            AboutLink("💾", "Repository GitHub", "https://github.com/itahbtw/taniku") { openUrl(context, it) }
            AboutLink("⬇️", "Unduh APK terbaru", "https://github.com/itahbtw/taniku/releases/latest") { openUrl(context, it) }
            AboutLink("🐞", "Lapor masalah", "https://github.com/itahbtw/taniku/issues") { openUrl(context, it) }
            AboutLink("👤", "Pengembang", "https://github.com/itahbtw") { openUrl(context, it) }
            Spacer(Modifier.height(4.dp))
            Text(
                "Dibuat sebagai aplikasi pencatatan usahatani. Kode sumber tersedia di GitHub.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutLink(icon: String, label: String, url: String, onOpen: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen(url) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
