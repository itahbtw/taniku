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
fun LahanFormDialog(repo: TanikuRepository, editId: Long?, onDismiss: () -> Unit) {
    val existing = remember(editId) { editId?.let { repo.lahanById(it) } }
    var nama by rememberSaveable { mutableStateOf(existing?.text("nama") ?: "") }
    var luas by rememberSaveable {
        mutableStateOf(existing?.num("luas")?.takeIf { it > 0 }?.let { jsNumber(it) } ?: "")
    }
    var lokasi by rememberSaveable { mutableStateOf(existing?.text("lokasi") ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    FormDialog(
        title = if (editId != null) "Edit Lahan" else "Tambah Lahan",
        onDismiss = onDismiss,
        onDelete = if (editId != null) ({ showDeleteConfirm = true }) else null,
    ) {
        if (showDeleteConfirm && editId != null) {
            val musimList = repo.lahanMusim(editId)
            val musimIds = musimList.map { it.idOf() }.toSet()
            val ikutan = buildList {
                if (musimList.isNotEmpty()) add("${musimList.size} musim tanam")
                val aktivitas = repo.aktivitasList().count { it.optLong("musimId") in musimIds }
                val panen = repo.panenList().count { it.optLong("musimId") in musimIds }
                if (aktivitas > 0) add("$aktivitas aktivitas")
                if (panen > 0) add("$panen data panen")
            }
            val adaMusimAktif = musimList.any { it.optString("status") == "aktif" }
            val pesan = if (ikutan.isEmpty()) {
                "Hapus lahan \"${nama}\"? Tindakan ini tidak bisa dibatalkan."
            } else {
                "Hapus lahan \"${nama}\" beserta ${ikutan.joinToString(", ")}? Tindakan ini tidak bisa dibatalkan."
            } + if (adaMusimAktif) {
                "\n\nTutup musim tanam yang masih aktif terlebih dahulu sebelum menghapus lahan ini."
            } else {
                ""
            }
            ConfirmDialog(
                title = "Hapus Lahan?",
                message = pesan,
                confirmText = "Hapus Lahan",
                confirmEnabled = !adaMusimAktif,
                onConfirm = {
                    val errorHapus = repo.deleteLahan(editId)
                    if (errorHapus != null) {
                        repo.message(errorHapus, com.taniku.app.data.ToastType.ERROR)
                    } else {
                        onDismiss()
                    }
                },
                onDismiss = { showDeleteConfirm = false },
            )
        }

        LabeledField("Nama Lahan *", nama, { nama = it }, placeholder = "Contoh: Kebun Cabai Wonorejo")
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabeledField(
                "Luas (m²) *", luas, { luas = it },
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Number,
            )
            LabeledField(
                "Lokasi *", lokasi, { lokasi = it },
                modifier = Modifier.weight(1f),
                placeholder = "Desa, Kec.",
            )
        }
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
                val message = repo.saveLahan(editId, nama, parseNumber(luas), lokasi)
                if (message == null) onDismiss() else error = message
            },
        )
    }
}

// ============ FORM MUSIM ============
