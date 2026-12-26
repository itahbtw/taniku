package com.taniku.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.taniku.app.data.BackupException
import com.taniku.app.data.BackupPreview
import com.taniku.app.data.TanikuRepository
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
) {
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
