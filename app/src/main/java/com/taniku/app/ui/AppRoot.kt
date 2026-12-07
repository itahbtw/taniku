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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.taniku.app.data.BackupException
import com.taniku.app.data.BackupPreview
import com.taniku.app.data.ThemeMode
import com.taniku.app.data.TanikuRepository
import com.taniku.app.data.ToastType
import com.taniku.app.data.UiState
import com.taniku.app.ui.components.AboutDialog
import com.taniku.app.ui.components.AccountDialog
import com.taniku.app.ui.components.AuthDialog
import com.taniku.app.ui.components.ConfirmDialog
import com.taniku.app.ui.components.MenuSheet
import com.taniku.app.ui.components.ResetPasswordDialog
import com.taniku.app.ui.components.UpdateDialog
import com.taniku.app.ui.components.VerifyEmailDialog
import com.taniku.app.ui.components.WelcomeDialog
import com.taniku.app.ui.components.openUrl
import com.taniku.app.ui.screens.AktivitasScreen
import com.taniku.app.ui.screens.HomeScreen
import com.taniku.app.ui.screens.LahanScreen
import com.taniku.app.ui.screens.LaporanScreen
import com.taniku.app.ui.screens.PanenScreen
import com.taniku.app.ui.theme.TanikuTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val NAV_ITEMS = listOf(
    NavItem("home", "Home", Icons.Filled.Home),
    NavItem("lahan", "Lahan", Icons.Filled.Grass),
    NavItem("aktivitas", "Aktivitas", Icons.Filled.EditNote),
    NavItem("panen", "Panen", Icons.Filled.Agriculture),
    NavItem("laporan", "Laporan", Icons.Filled.BarChart),
)

@Composable
fun AppRoot(
    vm: TanikuViewModel,
    resetToken: String? = null,
    onResetTokenHandled: () -> Unit = {},
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val dark = when (state.themeMode) {
        ThemeMode.DARK -> true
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
    TanikuTheme(darkTheme = dark) {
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
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf("home") }
    val history = remember { mutableStateListOf<String>() }

    fun navigate(target: String) {
        if (target == page) return
        history.add(page)
        page = target
    }

    BackHandler(enabled = history.isNotEmpty()) {
        page = history.removeAt(history.lastIndex)
    }

    var menuOpen by remember { mutableStateOf(false) }
    var accountOpen by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }
    var authOpen by remember { mutableStateOf(false) }
    var authMessage by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Pair<String, BackupPreview>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val content = repo.exportBackup()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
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
                    pendingImport = raw to repo.inspectBackup(raw)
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
                initial = state.auth?.email?.firstOrNull()?.uppercaseChar()?.toString(),
                onAccount = {
                    if (state.auth == null) authOpen = true else accountOpen = true
                },
                onMenu = { menuOpen = true },
            )
        },
        bottomBar = {
            FloatingNavBar(current = page, onSelect = ::navigate)
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Crossfade(targetState = page, animationSpec = tween(180), label = "halaman") { current ->
                when (current) {
                    "home" -> HomeScreen(repo, state, ::navigate)
                    "lahan" -> LahanScreen(repo, state)
                    "aktivitas" -> AktivitasScreen(repo, state)
                    "panen" -> PanenScreen(repo, state)
                    "laporan" -> LaporanScreen(repo, state)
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
            dark = dark,
            onDismiss = { menuOpen = false },
            onOpenAccount = {
                if (state.auth == null) authOpen = true else accountOpen = true
            },
            onSync = { repo.syncNow(manual = true) },
            onExport = {
                val name = "taniku-cadangan-" +
                    SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"
                exportLauncher.launch(name)
            },
            onImport = { importLauncher.launch(arrayOf("*/*")) },
            onToggleTheme = { repo.toggleTheme(dark) },
            onCheckUpdate = { repo.checkForUpdate(silent = false) },
            onOpenAbout = { aboutOpen = true },
            onLogout = { repo.logout() },
        )
    }
    if (accountOpen && state.auth != null) {
        AccountDialog(repo, state, onDismiss = { accountOpen = false })
    }
    if (aboutOpen) {
        AboutDialog(onDismiss = { aboutOpen = false })
    }
    state.update?.let { update ->
        UpdateDialog(
            versionName = update.versionName,
            notes = update.notes,
            onDownload = {
                openUrl(context, update.apkUrl)
                repo.dismissUpdate()
            },
            onDismiss = { repo.dismissUpdate() },
        )
    }

    pendingImport?.let { (raw, preview) ->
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
                append("\n\nData akun yang sedang aktif akan diganti dengan isi cadangan.")
            },
            confirmText = "Pulihkan",
            onConfirm = {
                val error = repo.importBackup(raw)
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

@Composable
private fun TanikuHeader(
    online: Boolean,
    initial: String?,
    onAccount: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.ic_sprout_mark),
            contentDescription = null,
            modifier = Modifier.size(36.dp, 28.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Taniku",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!online) {
            Spacer(Modifier.width(8.dp))
            OfflineBadge()
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onAccount) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (initial != null) {
                    Text(
                        initial,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = "Akun",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        IconButton(onClick = onMenu) {
            Icon(
                Icons.Filled.Menu,
                contentDescription = "Menu",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FloatingNavBar(current: String, onSelect: (String) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NAV_ITEMS.forEach { item ->
                val selected = current == item.route
                // Satu progres mengatur lebar label, padding, dan alpha agar
                // semuanya bergerak sinkron tanpa teks terpotong.
                val p by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    label = "nav-progress-${item.route}",
                )
                val container =
                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                val tint = lerp(
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    MaterialTheme.colorScheme.onPrimaryContainer,
                    p,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSelect(item.route) }
                        .background(container)
                        .padding(horizontal = (11 + 3 * p).dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(
                                    constraints.copy(
                                        minWidth = 0,
                                        maxWidth = Constraints.Infinity,
                                    ),
                                )
                                val w = (placeable.width * p).roundToInt()
                                layout(w, placeable.height) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .padding(start = 6.dp)
                            .graphicsLayer { alpha = ((p - 0.3f) / 0.7f).coerceIn(0f, 1f) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineBadge() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            "Offline",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
