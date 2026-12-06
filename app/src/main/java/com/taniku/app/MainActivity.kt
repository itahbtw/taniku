package com.taniku.app

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.taniku.app.data.LocalStore
import com.taniku.app.ui.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Tentukan tema sebelum Compose agar tidak ada kilatan putih saat
        // aplikasi dibuka dalam mode gelap.
        val store = LocalStore(this)
        val dark = when (store.get("taniku_theme")) {
            "dark" -> true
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
            AppRoot(vm)
        }
    }
}
