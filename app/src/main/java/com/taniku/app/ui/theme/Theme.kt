package com.taniku.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val TanikuGreen = Color(0xFF2E7D32)
val TanikuGreenDark = Color(0xFF1B5E20)
val TanikuGreenLight = Color(0xFF66BB6A)

private val LightColors = lightColorScheme(
    primary = TanikuGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F5E9),
    onPrimaryContainer = TanikuGreenDark,
    secondary = Color(0xFF388E3C),
    secondaryContainer = Color(0xFFC8E6C9),
    onSecondaryContainer = Color(0xFF0B3D12),
    background = Color(0xFFF0F4F0),
    surface = Color.White,
    surfaceVariant = Color(0xFFF2F6F2),
    onSurfaceVariant = Color(0xFF5B665C),
    error = Color(0xFFD32F2F),
    errorContainer = Color(0xFFFDECEC),
    outline = Color(0xFFD5DDD5),
)

private val DarkColors = darkColorScheme(
    primary = TanikuGreenLight,
    onPrimary = Color(0xFF0B1E10),
    primaryContainer = Color(0xFF1B3324),
    onPrimaryContainer = Color(0xFFB7E4BC),
    secondary = Color(0xFF43A047),
    secondaryContainer = Color(0xFF1E3A24),
    onSecondaryContainer = Color(0xFFC8E6C9),
    background = Color(0xFF121814),
    surface = Color(0xFF1E2621),
    surfaceVariant = Color(0xFF232C26),
    onSurfaceVariant = Color(0xFFA8B8AD),
    error = Color(0xFFEF5350),
    errorContainer = Color(0xFF3B1E1E),
    outline = Color(0xFF33443A),
)

private val TanikuShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun TanikuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = TanikuShapes,
        content = content,
    )
}
