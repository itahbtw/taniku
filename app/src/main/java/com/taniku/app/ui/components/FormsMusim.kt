package com.taniku.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.formatAngka
import com.taniku.app.data.formatRupiah
import com.taniku.app.data.formatTanggal
import com.taniku.app.data.idOf
import com.taniku.app.data.saprotanUntukJenis
import com.taniku.app.data.jsNumber
import com.taniku.app.data.konversiJumlah
import com.taniku.app.data.num
import com.taniku.app.data.salesOf
import com.taniku.app.data.today
import com.taniku.app.data.text
import org.json.JSONObject
import com.taniku.app.data.activeMusim
import com.taniku.app.data.aktivitasById
import com.taniku.app.data.aktivitasList
import com.taniku.app.data.deleteAktivitas
import com.taniku.app.data.deleteLahan
import com.taniku.app.data.deletePanen
import com.taniku.app.data.lahanById
import com.taniku.app.data.lahanList
import com.taniku.app.data.lahanMusim
import com.taniku.app.data.musimById
import com.taniku.app.data.musimList
import com.taniku.app.data.panenById
import com.taniku.app.data.panenList
import com.taniku.app.data.resetPenjualan
import com.taniku.app.data.saprotanList
import com.taniku.app.data.saveAktivitas
import com.taniku.app.data.saveLahan
import com.taniku.app.data.saveMusim
import com.taniku.app.data.savePanen
import com.taniku.app.data.selectMusim
import com.taniku.app.data.stokTersediaUntukItem


private val SATUAN_PANEN = listOf("kg", "ton", "kuintal", "ikat")
private val JENIS_AKTIVITAS = listOf(
    "Pemupukan", "Penyiangan", "Penyemprotan", "Pengairan", "Penanaman", "Lainnya",
)
private val KATEGORI_BIAYA = listOf(
    "Benih", "Pupuk", "Pestisida", "Tenaga kerja", "Alat", "Transportasi", "Lainnya",
)
private val SATUAN_AKTIVITAS = listOf("kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton")

@Composable
fun MusimFormDialog(repo: TanikuRepository, lahanId: Long, onDismiss: () -> Unit) {
    val lahan = remember(lahanId) { repo.lahanById(lahanId) }
    var komoditasPilihan by rememberSaveable { mutableStateOf("") }
    var komoditasLainnya by rememberSaveable { mutableStateOf("") }
    var tglMulai by rememberSaveable { mutableStateOf(today()) }
    var error by remember { mutableStateOf<String?>(null) }

    FormDialog(title = "Buat Musim Tanam", onDismiss = onDismiss) {
        Text(
            "Lahan: ${lahan?.text("nama") ?: "-"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        SelectField(
            label = "Komoditas *",
            options = KOMODITAS_PILIHAN.map { it to it },
            selected = komoditasPilihan,
            onSelect = {
                komoditasPilihan = it
                if (it != "Lainnya") komoditasLainnya = ""
            },
        )
        if (komoditasPilihan == "Lainnya") {
            Spacer(Modifier.height(4.dp))
            LabeledField(
                "Nama komoditas *",
                komoditasLainnya,
                { komoditasLainnya = it },
                placeholder = "Contoh: Kacang Panjang",
            )
        }
        Spacer(Modifier.height(4.dp))
        DateField("Tanggal Mulai *", tglMulai, { tglMulai = it }, maxToday = true)
        if (error != null) {
            Text(
                error!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        DialogActions(
            onCancel = onDismiss,
            onSubmit = {
                val komoditas =
                    if (komoditasPilihan == "Lainnya") komoditasLainnya else komoditasPilihan
                val message = repo.saveMusim(lahanId, komoditas, tglMulai)
                if (message == null) onDismiss() else error = message
            },
        )
    }
}

// ============ FORM AKTIVITAS ============

@Composable
fun MusimSwitcherDialog(
    repo: TanikuRepository,
    onDismiss: () -> Unit,
    onCreateMusim: (Long) -> Unit,
) {
    val lahanList = repo.lahanList()
    FormDialog(title = "Pilih Lahan & Musim Aktif", onDismiss = onDismiss) {
        if (lahanList.isEmpty()) {
            EmptyState("Belum ada lahan", "Tambahkan lahan dulu di menu Lahan.", "🌱")
        } else {
            lahanList.forEach { lahan ->
                val aktif = repo.lahanMusim(lahan.idOf()).find { it.text("status") == "aktif" }
                Surface(
                    onClick = {
                        if (aktif != null) {
                            repo.selectMusim(aktif.optLong("id"))
                            onDismiss()
                        } else {
                            onDismiss()
                            onCreateMusim(lahan.idOf())
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (aktif != null && aktif.optLong("id") == repo.activeMusim()?.optLong("id")) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(lahan.text("nama"), fontWeight = FontWeight.SemiBold)
                            Text(
                                if (aktif != null) {
                                    "${aktif.text("komoditas")} · mulai ${formatTanggal(aktif.text("tglMulai"))}"
                                } else {
                                    "Belum ada musim aktif"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(if (aktif != null) "›" else "+ Buat", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))
            Text(
                "Data di Beranda (biaya, panen, laba) mengikuti musim yang dipilih.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
