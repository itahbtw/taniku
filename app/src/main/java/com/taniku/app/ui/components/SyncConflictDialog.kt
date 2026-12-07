package com.taniku.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SyncConflictDialog(
    message: String,
    onRetry: () -> Unit,
    onUseServer: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konflik Sinkronisasi") },
        text = {
            Column {
                Text(message)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Sinkron ulang akan menggabungkan data lagi. Pakai data server akan membuang perubahan lokal yang belum terkirim.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onRetry) { Text("Sinkron ulang") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onUseServer) { Text("Pakai server") }
                TextButton(onClick = onDismiss) { Text("Nanti") }
            }
        },
    )
}
