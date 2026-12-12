package com.taniku.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.taniku.app.BuildConfig
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.UiState
import com.taniku.app.data.text
import androidx.compose.ui.input.nestedscroll.nestedScroll

fun openUrl(context: Context, url: String): Boolean {
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (e: Exception) {
        false
    }
}

// ============ AUTH ============

@Composable
fun AuthDialog(
    repo: TanikuRepository,
    busy: Boolean,
    message: String?,
    toast: com.taniku.app.data.ToastMessage?,
    onDismiss: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf("login") } // login | register | forgot
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }

    FormDialog(title = "Akun Taniku", onDismiss = onDismiss) {
        ToastBanner(toast)
        if (message != null) {
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (mode != "forgot") {
            Text(
                "Masuk agar data tersinkron otomatis antar perangkat. Aplikasi tetap bisa dipakai tanpa akun.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { mode = "login" },
                    modifier = Modifier.weight(1f),
                    enabled = mode != "login",
                ) { Text("Masuk") }
                Button(
                    onClick = { mode = "register" },
                    modifier = Modifier.weight(1f),
                    enabled = mode != "register",
                ) { Text("Daftar") }
            }
            Spacer(Modifier.height(12.dp))
        }

        LabeledField("Email", email, { email = it }, keyboardType = KeyboardType.Email, placeholder = "nama@email.com")
        if (mode == "register") {
            Spacer(Modifier.height(8.dp))
            LabeledField("Nama (opsional)", name, { name = it }, placeholder = "Nama kamu")
        }
        if (mode != "forgot") {
            Spacer(Modifier.height(8.dp))
            PasswordField("Kata sandi", password, { password = it }, placeholder = "Minimal 8 karakter")
        }
        if (mode == "register") {
            Spacer(Modifier.height(8.dp))
            PasswordField("Konfirmasi kata sandi", confirmation, { confirmation = it }, placeholder = "Ulangi kata sandi")
        }
        if (mode == "login") {
            TextButton(onClick = { mode = "forgot" }) { Text("Lupa kata sandi?") }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                when (mode) {
                    "login" -> repo.login(email, password)
                    "register" -> repo.register(email, password, confirmation, name)
                    "forgot" -> {
                        // Kembali ke login hanya bila request benar-benar terkirim.
                        repo.forgotPassword(email) { mode = "login" }
                    }
                }
            },
            enabled = !busy && email.isNotBlank() && (mode == "forgot" || password.isNotEmpty()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                when {
                    busy -> "Memproses…"
                    mode == "login" -> "Masuk"
                    mode == "register" -> "Buat Akun"
                    else -> "Kirim Tautan Reset"
                },
            )
        }
        if (mode == "forgot") {
            TextButton(onClick = { mode = "login" }, modifier = Modifier.fillMaxWidth()) {
                Text("Kembali ke Masuk")
            }
        }

        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.OutlinedButton(
            onClick = {
                repo.skipAuth()
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Lanjutkan tanpa akun", fontWeight = FontWeight.SemiBold)
                Text(
                    "Data hanya tersimpan di perangkat ini",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Data kamu hanya dapat diakses dengan akun ini.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ResetPasswordDialog(
    repo: TanikuRepository,
    busy: Boolean,
    token: String,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    var password by rememberSaveable(token) { mutableStateOf("") }
    var confirmation by rememberSaveable(token) { mutableStateOf("") }

    FormDialog(title = "Ganti Kata Sandi", onDismiss = onDismiss) {
        Text(
            "Masukkan kata sandi baru untuk akun Taniku kamu.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        PasswordField(
            "Kata sandi baru",
            password,
            { password = it },
            placeholder = "Minimal 8 karakter",
        )
        Spacer(Modifier.height(8.dp))
        PasswordField(
            "Konfirmasi kata sandi",
            confirmation,
            { confirmation = it },
            placeholder = "Ulangi kata sandi",
        )
        if (confirmation.isNotEmpty() && confirmation != password) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Konfirmasi kata sandi tidak sama",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                repo.resetPassword(token, password, confirmation) { onDone() }
            },
            enabled = !busy && password.length >= 8 && confirmation == password,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (busy) "Menyimpan…" else "Simpan Kata Sandi")
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Batal")
        }
    }
}

@Composable
fun VerifyEmailDialog(
    email: String,
    message: String?,
    onResend: () -> Unit,
    onVerified: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Verifikasi Email") },
        text = {
            Column {
                Text("Tautan verifikasi sudah dikirim ke $email.")
                Spacer(Modifier.height(6.dp))
                Text("Buka email tersebut dan klik tombol Verifikasi Email. Cek juga folder Spam/Promosi.")
                if (message != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Setelah terverifikasi, masuk kembali di aplikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onVerified) { Text("Sudah Verifikasi") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onResend) { Text("Kirim Ulang") }
                TextButton(onClick = onClose) { Text("Nanti") }
            }
        },
    )
}

// ============ MENU ============

private data class MenuEntry(
    val icon: ImageVector,
    val label: String,
    val subtitle: String? = null,
    val color: Color? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(
    state: UiState,
    onDismiss: () -> Unit,
    onOpenAccount: () -> Unit,
    onSync: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenTheme: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: () -> Unit,
) {
    val loggedIn = state.auth != null
    val groups = buildList<List<MenuEntry>> {
        add(
            listOf(
                MenuEntry(
                    Icons.Filled.AccountCircle,
                    "Akun & Sinkronisasi",
                    state.auth?.email ?: "Belum masuk",
                ) { onDismiss(); onOpenAccount() },
                MenuEntry(
                    Icons.Filled.Refresh,
                    "Sinkron sekarang",
                    if (loggedIn) state.syncMessage else null,
                ) { onDismiss(); onSync() },
            ),
        )
        add(
            listOf(
                MenuEntry(Icons.Filled.FileDownload, "Cadangkan data") { onDismiss(); onExport() },
                MenuEntry(Icons.Filled.FileUpload, "Pulihkan data") { onDismiss(); onImport() },
            ),
        )
        add(
            listOf(
                MenuEntry(Icons.Filled.Palette, "Tema & warna", "Mode, Monet, dan palet ramah buta warna") {
                    onDismiss()
                    onOpenTheme()
                },
            ),
        )
        add(
            listOf(
                MenuEntry(Icons.Filled.SystemUpdate, "Cek update aplikasi") { onDismiss(); onCheckUpdate() },
                MenuEntry(Icons.AutoMirrored.Filled.HelpOutline, "Bantuan & FAQ", "Panduan singkat pemakaian") {
                    onDismiss()
                    onOpenHelp()
                },
                MenuEntry(Icons.Filled.Info, "Tentang Taniku") { onDismiss(); onOpenAbout() },
            ),
        )
        if (loggedIn) {
            add(
                listOf(
                    MenuEntry(
                        Icons.AutoMirrored.Filled.Logout,
                        "Keluar akun",
                        color = MaterialTheme.colorScheme.error,
                    ) { onDismiss(); onLogout() },
                ),
            )
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .nestedScroll(rememberSheetContentScrollConnection())
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            groups.forEach { entries ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    entries.forEachIndexed { index, entry ->
                        MenuRow(entry, groupedShape(index, entries.size, outer = 24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(entry: MenuEntry, shape: androidx.compose.ui.graphics.Shape) {
    val tint = entry.color ?: MaterialTheme.colorScheme.primary
    val textColor = entry.color ?: MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = entry.onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(entry.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.label, color = textColor, style = MaterialTheme.typography.titleSmall)
                entry.subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ============ AKUN & PENGATURAN ============

@Composable
fun AccountDialog(repo: TanikuRepository, state: UiState, onDismiss: () -> Unit) {
    val auth = state.auth ?: return
    var screen by rememberSaveable { mutableStateOf("main") } // main | settings | delete

    when (screen) {
        "settings" -> AccountSettingsDialog(
            repo = repo,
            state = state,
            onBack = { screen = "main" },
            onDelete = { screen = "delete" },
            onClose = onDismiss,
        )
        "delete" -> DeleteAccountDialog(
            repo = repo,
            toast = state.toast,
            onBack = { screen = "settings" },
            onClose = onDismiss,
        )
        else -> FormDialog(title = "Akun & Sinkronisasi", onDismiss = onDismiss) {
            ToastBanner(state.toast)
            Text(
                "Masuk sebagai ${auth.email}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Status sinkronisasi", style = MaterialTheme.typography.labelSmall)
                    Text(state.syncMessage, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { screen = "settings" },
                    modifier = Modifier.weight(1f),
                ) { Text("Pengaturan") }
                androidx.compose.material3.OutlinedButton(
                    onClick = { repo.logout() },
                    modifier = Modifier.weight(1f),
                ) { Text("Keluar") }
            }
        }
    }
}

@Composable
private fun AccountSettingsDialog(
    repo: TanikuRepository,
    state: UiState,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var oldPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var newEmail by rememberSaveable { mutableStateOf("") }
    var emailPassword by rememberSaveable { mutableStateOf("") }
    var confirmLogoutAll by remember { mutableStateOf(false) }

    FormDialog(title = "Pengaturan Akun", onDismiss = onClose) {
        ToastBanner(state.toast)
        Text("Ganti kata sandi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        PasswordField("Kata sandi lama", oldPassword, { oldPassword = it })
        Spacer(Modifier.height(6.dp))
        PasswordField("Kata sandi baru", newPassword, { newPassword = it })
        Spacer(Modifier.height(6.dp))
        PasswordField("Konfirmasi kata sandi baru", confirmPassword, { confirmPassword = it })
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                // Field hanya dibersihkan bila server menerima perubahan.
                repo.changePassword(oldPassword, newPassword, confirmPassword) {
                    oldPassword = ""
                    newPassword = ""
                    confirmPassword = ""
                }
            },
            enabled = !state.busy && oldPassword.isNotEmpty() &&
                newPassword.length >= 8 && newPassword == confirmPassword,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Simpan Kata Sandi") }

        Spacer(Modifier.height(20.dp))
        Text("Ganti email", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        LabeledField("Email baru", newEmail, { newEmail = it }, keyboardType = KeyboardType.Email, placeholder = "nama@email.com")
        Spacer(Modifier.height(6.dp))
        PasswordField("Kata sandi saat ini", emailPassword, { emailPassword = it })
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.OutlinedButton(
            onClick = {
                repo.changeEmail(newEmail, emailPassword) {
                    newEmail = ""
                    emailPassword = ""
                }
            },
            enabled = !state.busy && newEmail.isNotBlank() && emailPassword.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Kirim Verifikasi") }

        Spacer(Modifier.height(20.dp))
        Text("Sesi & akun", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.OutlinedButton(
            onClick = { confirmLogoutAll = true },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Keluar dari semua perangkat") }
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
            ),
        ) { Text("Hapus akun") }

        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Kembali") }
    }

    if (confirmLogoutAll) {
        ConfirmDialog(
            title = "Keluar dari Semua Perangkat?",
            message = "Semua sesi akun ini akan diakhiri, termasuk di perangkat ini.",
            confirmText = "Keluar Semua",
            onConfirm = { repo.logoutAllDevices() },
            onDismiss = { confirmLogoutAll = false },
        )
    }
}

@Composable
private fun DeleteAccountDialog(
    repo: TanikuRepository,
    toast: com.taniku.app.data.ToastMessage?,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }

    FormDialog(title = "Hapus Akun", onDismiss = onClose) {
        ToastBanner(toast)
        Text(
            "Akun beserta seluruh data di server akan dihapus permanen. Salinan data akun ini di perangkat juga dibersihkan. Tindakan ini tidak bisa dibatalkan.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        PasswordField("Kata sandi", password, { password = it })
        Spacer(Modifier.height(8.dp))
        LabeledField("Ketik \"hapus akun\" untuk konfirmasi", confirmation, { confirmation = it })
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { showConfirm = true },
            enabled = password.isNotEmpty() && confirmation.trim().lowercase() == "hapus akun",
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Hapus Akun Saya") }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Batal") }
    }

    if (showConfirm) {
        ConfirmDialog(
            title = "Hapus Akun Permanen?",
            message = "Data akun dan seluruh catatan usahataninya akan dihapus. Lanjutkan?",
            confirmText = "Ya, Hapus",
            onConfirm = { repo.deleteAccount(password, confirmation) },
            onDismiss = { showConfirm = false },
        )
    }
}

// ============ WELCOME / UPDATE / ABOUT ============

@Composable
fun WelcomeDialog(onLogin: () -> Unit, onSkip: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Selamat datang di Taniku") },
        text = {
            Column {
                Text(
                    "Catat lahan, aktivitas, biaya, dan panen seperti biasa. Masuk dengan akun agar data tersinkron otomatis dan bisa dibuka dari perangkat lain.",
                )
                Spacer(Modifier.height(10.dp))
                Text("Langkah awal:", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Text("1. Tambahkan lahan.", style = MaterialTheme.typography.bodySmall)
                Text("2. Buat musim tanam dan pilih komoditas.", style = MaterialTheme.typography.bodySmall)
                Text("3. Catat aktivitas serta panen dari Home.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button(onClick = onLogin) { Text("Masuk / Daftar") } },
        dismissButton = { TextButton(onClick = onSkip) { Text("Lanjutkan tanpa akun") } },
    )
}

@Composable
fun UpdateDialog(
    versionName: String,
    notes: String,
    changes: List<String>,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Tersedia") },
        text = {
            Column {
                Text("Versi terbaru $versionName tersedia.")
                if (changes.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Changelog", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    changes.forEach {
                        Text("• $it", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (notes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(notes, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { Button(onClick = onDownload) { Text("Unduh APK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Nanti") } },
    )
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    FormDialog(title = "Tentang Taniku", onDismiss = onDismiss) {
        Text(
            "Taniku membantu mencatat lahan, musim tanam, aktivitas, biaya, panen, dan laporan laba-rugi usahatani cabai. Data tersinkron otomatis lewat akun.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Versi aplikasi", style = MaterialTheme.typography.labelSmall)
                Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        AboutLink("🌐", "Website Taniku", BuildConfig.SITE_URL) { openUrl(context, it) }
        AboutLink("💾", "Repository GitHub", "https://github.com/itahbtw/taniku") { openUrl(context, it) }
        AboutLink("⬇️", "Unduh APK terbaru", "https://github.com/itahbtw/taniku/releases/latest") { openUrl(context, it) }
        AboutLink("🐞", "Lapor masalah", "https://github.com/itahbtw/taniku/issues") { openUrl(context, it) }
        AboutLink("👤", "Pengembang", "https://github.com/itahbtw") { openUrl(context, it) }
        Spacer(Modifier.height(8.dp))
        Text(
            "Dibuat sebagai aplikasi pencatatan usahatani. Kode sumber tersedia di GitHub.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
