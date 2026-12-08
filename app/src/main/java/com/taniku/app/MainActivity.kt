package com.taniku.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.taniku.app.data.LocalStore
import com.taniku.app.ui.AppRoot
import com.taniku.app.work.UpdateWorker
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val resetToken = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleDeepLink(intent)
        scheduleUpdateCheck()
        requestNotificationPermission()

        // Tentukan tema sebelum Compose agar tidak ada kilatan putih saat
        // aplikasi dibuka dalam mode gelap.
        val store = LocalStore(this)
        val dark = when (store.get("taniku_theme")) {
            "dark", "amoled" -> true
            "light" -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        setTheme(if (dark) R.style.AppTheme_Dark else R.style.AppTheme)
        window.setBackgroundDrawable(
            ColorDrawable(if (dark) Color.parseColor("#121814") else Color.WHITE),
        )

        enableEdgeToEdge()
        // enableEdgeToEdge memilih ikon bar dari tema sistem, sedangkan tema
        // aplikasi bisa berbeda (tersimpan sendiri). Samakan agar ikon status
        // bar selalu kontras dengan latar aplikasi.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        setContent {
            val vm: TanikuViewModel = viewModel()
            AppRoot(
                vm,
                resetToken = resetToken.value,
                onResetTokenHandled = { resetToken.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun scheduleUpdateCheck() {
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "taniku-update-check",
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private fun requestNotificationPermission() {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "https" || data.host != "taniku.alwaysdata.net") return
        val token = data.getQueryParameter("reset")
            ?: if (data.path?.trimEnd('/') == "/reset") {
                data.getQueryParameter("token")
            } else {
                null
            }
        if (!token.isNullOrBlank()) resetToken.value = token
    }
}
