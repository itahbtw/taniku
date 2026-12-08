package com.taniku.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val FAQ = listOf(
    "Mulai dari mana?" to
        "Buka menu Lahan, tambahkan lahan, lalu buat musim tanam. Setelah itu aktivitas dan panen bisa dicatat dari Home.",
    "Apa itu musim aktif?" to
        "Musim yang dipakai untuk kartu ringkasan di Home. Kamu bisa menggantinya dengan menekan kartu Musim aktif.",
    "Kenapa data tidak sinkron?" to
        "Pastikan internet tersambung dan akun sudah masuk. Buka Menu lalu Sinkron sekarang. Data tetap tersimpan lokal meski sinkron gagal.",
    "Apa arti badge Offline?" to
        "Aplikasi sedang memakai data lokal. Saat koneksi kembali, perubahan akan dicoba disinkronkan lagi.",
    "Bagaimana mencadangkan data?" to
        "Buka Menu, pilih Cadangkan data. Kamu bisa mengunci file cadangan dengan kata sandi. Simpan file di tempat yang aman.",
    "Bagaimana ikut beta?" to
        "Buka Menu, pilih Cek update aplikasi, lalu aktifkan Ikut beta di dalam dialog update.",
    "Kenapa angka besar tidak tampil?" to
        "Pastikan memakai versi terbaru. Kartu ringkasan sudah dirancang menampilkan nominal sampai miliaran.",
)

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    FormDialog(title = "Bantuan & FAQ", onDismiss = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                "Panduan singkat untuk pengguna baru.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        }
    }
}
