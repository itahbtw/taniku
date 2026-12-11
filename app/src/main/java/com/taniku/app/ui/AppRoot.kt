package com.taniku.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import com.taniku.app.ui.components.ThemeSheet
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taniku.app.R
import com.taniku.app.TanikuViewModel
import com.taniku.app.BuildConfig
import com.taniku.app.data.BackupException
import com.taniku.app.data.BackupPreview
import com.taniku.app.data.ThemeMode
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.ToastType
import com.taniku.app.data.UiState
import com.taniku.app.ui.components.AboutDialog
import com.taniku.app.ui.components.FloatingNavBar
import com.taniku.app.ui.components.HelpDialog
import com.taniku.app.ui.components.TanikuHeader
import com.taniku.app.ui.components.AccountDialog
import com.taniku.app.ui.components.AuthDialog
import com.taniku.app.ui.components.BackupPasswordDialog
import com.taniku.app.ui.components.ConfirmDialog
import com.taniku.app.ui.components.MenuSheet
import com.taniku.app.ui.components.OnboardingDialog
import com.taniku.app.ui.components.ResetPasswordDialog
import com.taniku.app.ui.components.SyncConflictDialog
import com.taniku.app.ui.components.UpdateDialog
import com.taniku.app.ui.components.UpdateSheet
import com.taniku.app.ui.components.VerifyEmailDialog
import com.taniku.app.ui.components.WelcomeDialog
import com.taniku.app.ui.components.openUrl
import com.taniku.app.ui.screens.AktivitasScreen
import com.taniku.app.ui.screens.HomeScreen
import com.taniku.app.ui.screens.LahanScreen
import com.taniku.app.ui.screens.LaporanScreen
import com.taniku.app.ui.screens.PanenScreen
import com.taniku.app.ui.screens.SaprotanScreen
import com.taniku.app.ui.theme.TanikuTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppRoot(
    vm: TanikuViewModel,
    resetToken: String? = null,
    onResetTokenHandled: () -> Unit = {},
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val dark = when (state.themeMode) {
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    // Ikuti tema aplikasi saat pengguna mengganti tema di menu.
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    LaunchedEffect(dark) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    TanikuTheme(
        darkTheme = dark,
        palette = state.themePalette,
        largeText = state.largeText,
        highContrast = state.highContrast,
        amoled = state.themeMode == ThemeMode.AMOLED,
    ) {
        if (!state.ready) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            MainScaffold(vm.repo, state, dark, resetToken, onResetTokenHandled)
        }
    }
}

@Composable
private fun MainScaffold(
    repo: TanikuRepository,
    state: UiState,
    dark: Boolean,
    resetToken: String?,
    onResetTokenHandled: () -> Unit,
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val snackbarVisible by remember { derivedStateOf { snackbar.currentSnackbarData != null } }
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf("home") }
    var laporanFocus by rememberSaveable { mutableStateOf("semua") }
    val saveableStateHolder = rememberSaveableStateHolder()

    fun navigate(target: String) {
        if (target == page) return
        page = target
    }

    // Kembali dari halaman mana pun langsung ke Home; dari Home, kembali keluar aplikasi.
    BackHandler(enabled = page != "home") {
        page = "home"
    }

    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var themeOpen by rememberSaveable { mutableStateOf(false) }
    var updateOpen by rememberSaveable { mutableStateOf(false) }
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var helpOpen by rememberSaveable { mutableStateOf(false) }
    var authOpen by rememberSaveable { mutableStateOf(false) }
    var authMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Triple<String, BackupPreview, String>?>(null) }
    var pendingImportRaw by rememberSaveable { mutableStateOf<String?>(null) }
    var backupError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExport by rememberSaveable { mutableStateOf(false) }
    var backupPassword by rememberSaveable { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val content = repo.exportBackup(backupPassword)
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw java.io.IOException("Tidak dapat membuka file tujuan")
                    stream.use { it.write(content.toByteArray()) }
                }
                repo.message("Cadangan tersimpan", ToastType.SUCCESS)
            } catch (e: Exception) {
                repo.message("Gagal menyimpan cadangan: ${e.message}", ToastType.ERROR)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
                if (raw == null) {
                    repo.message("Gagal membaca file cadangan", ToastType.ERROR)
                } else {
                    pendingImportRaw = raw
                }
            } catch (e: BackupException) {
                repo.message(e.message ?: "File cadangan tidak valid", ToastType.ERROR)
            } catch (e: Exception) {
                repo.message("Gagal membaca file: ${e.message}", ToastType.ERROR)
            }
        }
    }

    LaunchedEffect(state.auth?.userId) {
        if (state.auth != null) {
            authOpen = false
            authMessage = null
            repo.dismissAuthPrompt()
        } else {
            accountOpen = false
        }
    }
    LaunchedEffect(state.pendingVerificationEmail) {
        if (state.pendingVerificationEmail != null) authOpen = false
    }
    LaunchedEffect(state.authPrompt) {
        state.authPrompt?.let {
            authMessage = it
            authOpen = true
        }
    }
    LaunchedEffect(state.toast?.id) {
        val toast = state.toast ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = toast.text,
            actionLabel = if (toast.undoable) "Urungkan" else null,
            withDismissAction = false,
            duration = if (toast.undoable) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) repo.undoLastDelete()
        repo.consumeToast(toast.id)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> repo.setForeground(true)
                Lifecycle.Event.ON_STOP -> repo.setForeground(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TanikuHeader(
                online = state.online,
                onMenu = { menuOpen = true },
            )
        },
        bottomBar = {
            FloatingNavBar(
                current = if (page == "laporan") "home" else page,
                onSelect = ::navigate,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Crossfade(targetState = page, animationSpec = tween(180), label = "halaman") { current ->
                saveableStateHolder.SaveableStateProvider(current) {
                    when (current) {
                        "home" -> HomeScreen(
                            repo,
                            state,
                            ::navigate,
                            onOpenLaporan = {
                                laporanFocus = it
                                navigate("laporan")
                            },
                            snackbarVisible = snackbarVisible,
                        )
                        "lahan" -> LahanScreen(repo, state, snackbarVisible = snackbarVisible)
                        "aktivitas" -> AktivitasScreen(repo, state, snackbarVisible = snackbarVisible)
                        "panen" -> PanenScreen(repo, state, snackbarVisible = snackbarVisible)
                        "saprotan" -> SaprotanScreen(repo, state, snackbarVisible = snackbarVisible)
                        "laporan" -> LaporanScreen(
                            repo,
                            state,
                            laporanFocus,
                            onBack = { page = "home" },
                            snackbarVisible = snackbarVisible,
                        )
                    }
                }
            }
        }
    }

    if (state.showWelcome && resetToken == null) {
        WelcomeDialog(
            onLogin = {
                repo.dismissWelcome()
                authOpen = true
            },
            onSkip = { repo.skipAuth() },
        )
    }
    if (state.showOnboarding) {
        OnboardingDialog(onFinish = { repo.finishOnboarding() })
    }
    if (authOpen) {
        AuthDialog(
            repo = repo,
            busy = state.busy,
            message = authMessage,
            toast = state.toast,
            onDismiss = {
                authOpen = false
                authMessage = null
                repo.dismissAuthPrompt()
            },
        )
    }
    resetToken?.let { token ->
        ResetPasswordDialog(
            repo = repo,
            busy = state.busy,
            token = token,
            onDone = {
                onResetTokenHandled()
                authOpen = true
            },
            onDismiss = onResetTokenHandled,
        )
    }
    state.syncConflict?.let { conflict ->
        SyncConflictDialog(
            message = conflict.message,
            onRetry = { repo.retrySyncAfterConflict() },
            onUseServer = { repo.useServerAfterConflict() },
            onDismiss = { repo.dismissSyncConflict() },
        )
    }
    state.pendingVerificationEmail?.let { email ->
        VerifyEmailDialog(
            email = email,
            message = null,
            onResend = { repo.resendVerification(email) },
            onVerified = {
                repo.clearPendingVerification()
                authOpen = true
            },
            onClose = { repo.clearPendingVerification() },
        )
    }
    if (menuOpen) {
        MenuSheet(
            state = state,
            onDismiss = { menuOpen = false },
            onOpenAccount = {
                if (state.auth == null) authOpen = true else accountOpen = true
            },
            onSync = { repo.syncNow(manual = true) },
            onExport = { pendingExport = true },
            onImport = { importLauncher.launch(arrayOf("*/*")) },
            onOpenTheme = { themeOpen = true },
            onCheckUpdate = { updateOpen = true },
            onOpenHelp = { helpOpen = true },
            onOpenAbout = { aboutOpen = true },
            onLogout = { repo.logout() },
        )
    }
    if (themeOpen) {
        ThemeSheet(
            mode = state.themeMode,
            palette = state.themePalette,
            onMode = { repo.setThemeMode(it) },
            onPalette = { repo.setThemePalette(it) },
            largeText = state.largeText,
            highContrast = state.highContrast,
            onLargeText = { repo.setLargeText(it) },
            onHighContrast = { repo.setHighContrast(it) },
            onFieldMode = {
                repo.setThemeMode(ThemeMode.LIGHT)
                repo.setLargeText(true)
                repo.setHighContrast(true)
            },
            onDismiss = { themeOpen = false },
        )
    }
    if (updateOpen) {
        UpdateSheet(
            versionName = BuildConfig.VERSION_NAME,
            betaChannel = state.betaChannel,
            onBeta = { repo.setBetaChannel(it) },
            onCheck = {
                updateOpen = false
                repo.checkForUpdate(silent = false)
            },
            onDismiss = { updateOpen = false },
        )
    }
    if (accountOpen && state.auth != null) {
        AccountDialog(repo, state, onDismiss = { accountOpen = false })
    }
    if (aboutOpen) {
        AboutDialog(onDismiss = { aboutOpen = false })
    }
    if (helpOpen) {
        HelpDialog(onDismiss = { helpOpen = false })
    }
    state.update?.let { update ->
        UpdateDialog(
            versionName = update.versionName,
            notes = update.notes,
            changes = update.changes,
            onDownload = {
                if (openUrl(context, update.apkUrl)) {
                    repo.dismissUpdate()
                } else {
                    repo.message("Tidak dapat membuka tautan unduhan", ToastType.ERROR)
                }
            },
            onDismiss = { repo.dismissUpdate() },
        )
    }

    if (pendingExport) {
        BackupPasswordDialog(
            title = "Cadangkan Data",
            message = "Isi kata sandi jika file cadangan ingin dikunci. Kosongkan untuk file biasa.",
            onConfirm = { password ->
                backupPassword = password
                pendingExport = false
                val name = "taniku-cadangan-" +
                    SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"
                exportLauncher.launch(name)
            },
            onDismiss = { pendingExport = false },
        )
    }
    pendingImportRaw?.let { raw ->
        BackupPasswordDialog(
            title = "Pulihkan Cadangan",
            message = "Masukkan kata sandi cadangan jika file terkunci.",
            error = backupError,
            onErrorChange = { backupError = null },
            onConfirm = { password ->
                try {
                    pendingImport = Triple(raw, repo.inspectBackup(raw, password), password)
                    pendingImportRaw = null
                    backupError = null
                } catch (e: BackupException) {
                    // Snackbar berada di belakang dialog modal; tampilkan di dialog.
                    backupError = e.message ?: "File cadangan tidak valid"
                }
            },
            onDismiss = { pendingImportRaw = null; backupError = null },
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
            onConfirm = {
                val error = repo.importBackup(raw, password)
                if (error != null) {
                    repo.message(error, ToastType.ERROR)
                } else {
                    repo.message("Data dipulihkan", ToastType.SUCCESS)
                }
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
        )
    }
}
