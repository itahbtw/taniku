package com.taniku.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.taniku.app.data.ThemePalette
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val TanikuGreen = Color(0xFF2E7D32)
val TanikuGreenDark = Color(0xFF1B5E20)
val TanikuGreenLight = Color(0xFF66BB6A)
val TanikuLime = Color(0xFFB7E07A)

private val LightColors = lightColorScheme(
    primary = Color(0xFF256B2C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EFD5),
    onPrimaryContainer = Color(0xFF0C3A12),
    secondary = Color(0xFF4C6A4F),
    secondaryContainer = Color(0xFFE0ECDE),
    onSecondaryContainer = Color(0xFF122916),
    tertiary = Color(0xFF7A5B22),
    tertiaryContainer = Color(0xFFFBEBC4),
    onTertiaryContainer = Color(0xFF3A2A05),
    background = Color(0xFFF4F7F2),
    onBackground = Color(0xFF17211A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF17211A),
    surfaceVariant = Color(0xFFEDF3EB),
    onSurfaceVariant = Color(0xFF5A665C),
    surfaceContainer = Color(0xFFF7FAF6),
    surfaceContainerHigh = Color(0xFFEFF5ED),
    outline = Color(0xFFD3E0D1),
    outlineVariant = Color(0xFFE2ECE0),
    error = Color(0xFFC5372F),
    errorContainer = Color(0xFFFBE4E2),
    onErrorContainer = Color(0xFF5C1511),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8EDB8C),
    onPrimary = Color(0xFF06350D),
    primaryContainer = Color(0xFF1D4A22),
    onPrimaryContainer = Color(0xFFC6F0C2),
    secondary = Color(0xFFA9C9A9),
    secondaryContainer = Color(0xFF243B26),
    onSecondaryContainer = Color(0xFFD6EED5),
    tertiary = Color(0xFFE7C87A),
    tertiaryContainer = Color(0xFF3D3316),
    onTertiaryContainer = Color(0xFFF7E4AE),
    background = Color(0xFF0F1511),
    onBackground = Color(0xFFE4EDE5),
    surface = Color(0xFF181F19),
    onSurface = Color(0xFFE4EDE5),
    surfaceVariant = Color(0xFF202A21),
    onSurfaceVariant = Color(0xFFA6B6A8),
    surfaceContainer = Color(0xFF151C16),
    surfaceContainerHigh = Color(0xFF1E2820),
    outline = Color(0xFF334235),
    outlineVariant = Color(0xFF28352A),
    error = Color(0xFFFF6B61),
    errorContainer = Color(0xFF4A1A17),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val TanikuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val TanikuTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.2.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp),
)

fun colorSchemeFor(palette: ThemePalette, dark: Boolean, context: Context): ColorScheme = when {
    palette == ThemePalette.DINAMIS && Build.VERSION.SDK_INT >= 31 ->
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    palette.spec().seed == null -> if (dark) DarkColors else LightColors
    else -> generateColorScheme(palette, dark)
}

@Composable
fun TanikuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.HIJAU,
    largeText: Boolean = false,
    highContrast: Boolean = false,
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scheme = remember(palette, darkTheme) { colorSchemeFor(palette, darkTheme, context) }
    val finalScheme = remember(scheme, highContrast, darkTheme, amoled) {
        var result = if (highContrast) scheme.withHighContrast(darkTheme) else scheme
        if (amoled) result = result.withAmoled()
        result
    }
    val chart = if (palette.spec().colorBlindSafe) ChartColorsSafe else ChartColorsDefault
    val fontScale = density.fontScale * if (largeText) 1.25f else 1f
    CompositionLocalProvider(
        LocalChartColors provides chart,
        LocalDensity provides Density(density.density, fontScale),
    ) {
        MaterialTheme(
            colorScheme = finalScheme,
            shapes = TanikuShapes,
            typography = TanikuTypography,
            content = content,
        )
    }
}

private fun ColorScheme.withAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF070907),
    surfaceContainer = Color(0xFF0B0E0B),
    surfaceContainerHigh = Color(0xFF111411),
    surfaceContainerHighest = Color(0xFF171B17),
)

private fun ColorScheme.withHighContrast(dark: Boolean): ColorScheme {
    val foreground = if (dark) Color.White else Color.Black
    return copy(
        onSurface = foreground,
        onBackground = foreground,
        onSurfaceVariant = if (dark) Color(0xFFE0E0E0) else Color(0xFF202020),
        outline = foreground,
        outlineVariant = if (dark) Color(0xFFBDBDBD) else Color(0xFF424242),
        surfaceVariant = if (dark) Color(0xFF101010) else Color(0xFFF0F0F0),
        background = if (dark) Color(0xFF000000) else Color.White,
        surface = if (dark) Color(0xFF000000) else Color.White,
    )
}
