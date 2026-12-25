package com.taniku.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.taniku.app.data.BackupException
import com.taniku.app.data.BackupPreview
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.ToastType
import com.taniku.app.data.exportCsv
import com.taniku.app.data.inspectBackup
import com.taniku.app.ui.components.BackupPasswordDialog
import com.taniku.app.ui.components.ConfirmDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dialog ekspor/impor cadangan; state dan launcher tetap dimiliki pemanggil. */
@Composable
internal fun BackupDialogs(
    repo: TanikuRepository,
    pendingExport: Boolean,
    pendingImportRaw: String?,
    pendingImport: Triple<String, BackupPreview, String>?,
    backupError: String?,
    onExportPassword: (String) -> Unit,
    onExportDismiss: () -> Unit,
    onImportResolved: (Triple<String, BackupPreview, String>) -> Unit,
    onImportRawChange: (String?) -> Unit,
    onBackupErrorChange: (String?) -> Unit,
    onRestoreConfirm: (String, String) -> Unit,
    onRestoreDismiss: () -> Unit,
    csvRequest: Int = 0,
    onCsvHandled: () -> Unit = {},
) {
    // Ekspor CSV empat berkas berurutan lewat pemilih dokumen sistem.
    var csvRemaining by remember { mutableStateOf<List<String>>(emptyList()) }
    var csvNext by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val csvContext = LocalContext.current
    fun csvFileName(kind: String): String =
        "taniku-$kind-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".csv"
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        val kind = csvRemaining.firstOrNull()
        if (kind == null) return@rememberLauncherForActivityResult
        if (uri == null) {
            csvRemaining = emptyList()
            onCsvHandled()
            return@rememberLauncherForActivityResult
        }
        try {
            val bytes = repo.exportCsv(kind).toByteArray(Charsets.UTF_8)
            val stream = csvContext.contentResolver.openOutputStream(uri)
                ?: throw java.io.IOException("Tidak dapat membuka file tujuan")
            stream.use { it.write(bytes) }
            repo.message("CSV $kind tersimpan", ToastType.SUCCESS)
        } catch (e: Exception) {
            repo.message("Gagal menyimpan CSV: ${e.message}", ToastType.ERROR)
        }
        val rest = csvRemaining.drop(1)
        csvRemaining = rest
        if (rest.isNotEmpty()) {
            csvNext?.invoke(csvFileName(rest.first()))
        } else {
            onCsvHandled()
        }
    }
    csvNext = { name -> csvLauncher.launch(name) }
    LaunchedEffect(csvRequest) {
        if (csvRequest > 0 && csvRemaining.isEmpty()) {
            csvRemaining = listOf("lahan", "aktivitas", "panen", "saprotan")
            csvLauncher.launch(csvFileName("lahan"))
        }
    }

    if (pendingExport) {
        BackupPasswordDialog(
            title = "Cadangkan Data",
            message = "Isi kata sandi jika file cadangan ingin dikunci. Kosongkan untuk file biasa.",
            onConfirm = { password -> onExportPassword(password) },
            onDismiss = onExportDismiss,
        )
    }
    pendingImportRaw?.let { raw ->
        BackupPasswordDialog(
            title = "Pulihkan Cadangan",
            message = "Masukkan kata sandi cadangan jika file terkunci.",
            error = backupError,
            onErrorChange = { onBackupErrorChange(null) },
            onConfirm = { password ->
                try {
                    onImportResolved(Triple(raw, repo.inspectBackup(raw, password), password))
                } catch (e: BackupException) {
                    // Snackbar berada di belakang dialog modal; tampilkan di dialog.
                    onBackupErrorChange(e.message ?: "File cadangan tidak valid")
                }
            },
            onDismiss = { onImportRawChange(null); onBackupErrorChange(null) },
        )
    }
    pendingImport?.let { (raw, preview, password) ->
        val tanggal = remember(preview.exportedAt) {
            if (preview.exportedAt > 0) {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("id-ID"))
                    .format(Date(preview.exportedAt))
            } else {
                "-"
            }
        }
        ConfirmDialog(
            title = "Pulihkan Cadangan?",
            message = buildString {
                append("Cadangan dibuat ").append(tanggal)
                if (preview.versionName.isNotBlank()) append(" (versi ").append(preview.versionName).append(")")
                if (preview.accountEmail.isNotBlank()) append("\nAkun: ").append(preview.accountEmail)
                append("\nIsi: ").append(preview.lahan).append(" lahan, ").append(preview.musim)
                    .append(" musim, ").append(preview.aktivitas).append(" aktivitas, ")
                    .append(preview.panen).append(" panen.")
                append("\n\nIsi cadangan akan digabung dengan data akun yang sedang aktif, lalu disinkronkan.")
            },
            confirmText = "Pulihkan",
            onConfirm = { onRestoreConfirm(raw, password) },
            onDismiss = onRestoreDismiss,
        )
    }
}
