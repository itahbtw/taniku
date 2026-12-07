package com.taniku.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.taniku.app.data.ThemePalette

enum class PaletteGroup(val title: String) {
    DINAMIS("Dinamis"),
    WARNA("Warna"),
    AKSESIBEL("Ramah buta warna"),
}

data class PaletteSpec(
    val label: String,
    val group: PaletteGroup,
    val seed: Color? = null,
    val tertiarySeed: Color? = null,
    val errorColor: Color? = null,
    val colorBlindSafe: Boolean = false,
    val monochrome: Boolean = false,
    val note: String? = null,
)

fun ThemePalette.spec(): PaletteSpec = when (this) {
    ThemePalette.DINAMIS -> PaletteSpec(
        "Warna wallpaper (Monet)", PaletteGroup.DINAMIS,
        note = "Mengikuti wallpaper, Android 12 ke atas",
    )
    ThemePalette.HIJAU -> PaletteSpec("Hijau Taniku", PaletteGroup.WARNA)
    ThemePalette.BIRU -> PaletteSpec("Biru", PaletteGroup.WARNA, seed = Color(0xFF1E6FD9))
    ThemePalette.TEAL -> PaletteSpec("Teal", PaletteGroup.WARNA, seed = Color(0xFF00897B))
    ThemePalette.ORANYE -> PaletteSpec("Oranye", PaletteGroup.WARNA, seed = Color(0xFFE0701A))
    ThemePalette.MERAH_MUDA -> PaletteSpec("Merah muda", PaletteGroup.WARNA, seed = Color(0xFFD6336C))
    ThemePalette.UNGU -> PaletteSpec("Ungu", PaletteGroup.WARNA, seed = Color(0xFF7E57C2))
    ThemePalette.CB_MERAH_HIJAU -> PaletteSpec(
        "Biru dan oranye", PaletteGroup.AKSESIBEL,
        seed = Color(0xFF0072B2),
        tertiarySeed = Color(0xFFE69F00),
        errorColor = Color(0xFFD55E00),
        colorBlindSafe = true,
        note = "Untuk sulit membedakan merah dan hijau",
    )
    ThemePalette.CB_TRITAN -> PaletteSpec(
        "Teal dan merah", PaletteGroup.AKSESIBEL,
        seed = Color(0xFF00838F),
        tertiarySeed = Color(0xFFC2185B),
        errorColor = Color(0xFFD32F2F),
        colorBlindSafe = true,
        note = "Untuk sulit membedakan biru dan kuning",
    )
    ThemePalette.MONOKROM -> PaletteSpec(
        "Monokrom kontras tinggi", PaletteGroup.AKSESIBEL,
        seed = Color(0xFF455A64),
        errorColor = Color(0xFFB3261E),
        colorBlindSafe = true,
        monochrome = true,
        note = "Tanpa warna, hanya terang dan gelap",
    )
}

private fun hsl(c: Color): FloatArray = FloatArray(3).also { ColorUtils.colorToHSL(c.toArgb(), it) }

private fun tone(h: Float, s: Float, l: Float): Color = Color(
    ColorUtils.HSLToColor(
        floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f)),
    ),
)

/** Membangkitkan skema warna terang/gelap dari warna benih palet. */
fun generateColorScheme(palette: ThemePalette, dark: Boolean): ColorScheme {
    val spec = palette.spec()
    val seed = requireNotNull(spec.seed) { "Palet ${palette.name} tidak punya warna benih" }
    val seedHsl = hsl(seed)
    val h = seedHsl[0]
    val s = if (spec.monochrome) 0f else seedHsl[1].coerceIn(0.35f, 0.85f)
    val ht = spec.tertiarySeed?.let { hsl(it)[0] } ?: (h + 55f)
    val err = spec.errorColor ?: Color(0xFFBA1A1A)
    val eh = hsl(err)[0]
    val es = hsl(err)[1].coerceIn(0.4f, 0.95f)

    return if (!dark) {
        val pl = if (spec.monochrome) 0.15f else if (h in 20f..70f) 0.40f else 0.34f
        lightColorScheme(
            primary = tone(h, s, pl),
            onPrimary = Color.White,
            primaryContainer = tone(h, s * 0.7f, 0.88f),
            onPrimaryContainer = tone(h, s, 0.14f),
            secondary = tone(h, s * 0.30f, 0.38f),
            onSecondary = Color.White,
            secondaryContainer = tone(h, s * 0.32f, 0.89f),
            onSecondaryContainer = tone(h, s * 0.40f, 0.14f),
            tertiary = tone(ht, s * 0.85f, 0.40f),
            onTertiary = Color.White,
            tertiaryContainer = tone(ht, s * 0.7f, 0.88f),
            onTertiaryContainer = tone(ht, s, 0.14f),
            background = tone(h, s * 0.20f, 0.96f),
            onBackground = tone(h, s * 0.25f, 0.10f),
            surface = tone(h, s * 0.15f, 0.985f),
            onSurface = tone(h, s * 0.25f, 0.10f),
            surfaceVariant = tone(h, s * 0.20f, 0.92f),
            onSurfaceVariant = tone(h, s * 0.15f, 0.36f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = tone(h, s * 0.18f, 0.97f),
            surfaceContainer = tone(h, s * 0.18f, 0.955f),
            surfaceContainerHigh = tone(h, s * 0.18f, 0.93f),
            surfaceContainerHighest = tone(h, s * 0.18f, 0.91f),
            outline = tone(h, s * 0.12f, 0.76f),
            outlineVariant = tone(h, s * 0.12f, 0.88f),
            error = err,
            onError = Color.White,
            errorContainer = tone(eh, es, 0.90f),
            onErrorContainer = tone(eh, es, 0.15f),
        )
    } else {
        darkColorScheme(
            primary = tone(h, s * 0.9f, if (spec.monochrome) 0.88f else 0.78f),
            onPrimary = tone(h, s, 0.14f),
            primaryContainer = tone(h, s * 0.6f, 0.26f),
            onPrimaryContainer = tone(h, s * 0.8f, 0.90f),
            secondary = tone(h, s * 0.30f, 0.78f),
            onSecondary = tone(h, s * 0.40f, 0.14f),
            secondaryContainer = tone(h, s * 0.30f, 0.26f),
            onSecondaryContainer = tone(h, s * 0.40f, 0.90f),
            tertiary = tone(ht, s * 0.8f, 0.78f),
            onTertiary = tone(ht, s, 0.14f),
            tertiaryContainer = tone(ht, s * 0.6f, 0.26f),
            onTertiaryContainer = tone(ht, s * 0.8f, 0.90f),
            background = tone(h, s * 0.16f, 0.07f),
            onBackground = tone(h, s * 0.12f, 0.90f),
            surface = tone(h, s * 0.16f, 0.09f),
            onSurface = tone(h, s * 0.12f, 0.90f),
            surfaceVariant = tone(h, s * 0.14f, 0.20f),
            onSurfaceVariant = tone(h, s * 0.12f, 0.72f),
            surfaceContainerLowest = tone(h, s * 0.16f, 0.06f),
            surfaceContainerLow = tone(h, s * 0.16f, 0.095f),
            surfaceContainer = tone(h, s * 0.16f, 0.115f),
            surfaceContainerHigh = tone(h, s * 0.16f, 0.15f),
            surfaceContainerHighest = tone(h, s * 0.16f, 0.19f),
            outline = tone(h, s * 0.08f, 0.45f),
            outlineVariant = tone(h, s * 0.08f, 0.25f),
            error = tone(eh, es, 0.72f),
            onError = tone(eh, es, 0.14f),
            errorContainer = tone(eh, es * 0.7f, 0.25f),
            onErrorContainer = tone(eh, es, 0.90f),
        )
    }
}

val ChartColorsDefault = listOf(
    Color(0xFF2E7D32), Color(0xFFF57C00), Color(0xFFD32F2F), Color(0xFF1976D2),
    Color(0xFF8E24AA), Color(0xFF0097A7), Color(0xFFFBC02D), Color(0xFF5D4037),
    Color(0xFFC2185B), Color(0xFF3949AB), Color(0xFF00897B), Color(0xFF558B2F),
)

/** Palet Okabe-Ito: dirancang agar tetap terbedakan untuk berbagai jenis buta warna. */
val ChartColorsSafe = listOf(
    Color(0xFF0072B2), Color(0xFFE69F00), Color(0xFF56B4E9), Color(0xFFD55E00),
    Color(0xFFCC79A7), Color(0xFF009E73), Color(0xFFF0E442), Color(0xFF404040),
)

val LocalChartColors = staticCompositionLocalOf { ChartColorsDefault }
