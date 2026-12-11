package com.taniku.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.taniku.app.data.ThemeMode
import com.taniku.app.data.ThemePalette
import com.taniku.app.ui.theme.colorSchemeFor
import com.taniku.app.ui.theme.spec

/** Pilihan mode (terang/gelap) dan palet warna, termasuk Monet dan palet ramah buta warna. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSheet(
    mode: ThemeMode,
    palette: ThemePalette,
    onMode: (ThemeMode) -> Unit,
    onPalette: (ThemePalette) -> Unit,
    largeText: Boolean = false,
    highContrast: Boolean = false,
    onLargeText: (Boolean) -> Unit = {},
    onHighContrast: (Boolean) -> Unit = {},
    onFieldMode: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val groups = remember {
        ThemePalette.values()
            .filter { it != ThemePalette.DINAMIS || Build.VERSION.SDK_INT >= 31 }
            .groupBy { it.spec().group }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                "Tema & warna",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Mode")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        ThemeMode.SYSTEM to "Ikuti sistem",
                        ThemeMode.LIGHT to "Terang",
                        ThemeMode.DARK to "Gelap",
                        ThemeMode.AMOLED to "AMOLED",
                    ).forEach { (m, label) ->
                        FilterChip(selected = mode == m, onClick = { onMode(m) }, label = { Text(label) })
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Ukuran teks")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !largeText,
                        onClick = { onLargeText(false) },
                        label = { Text("Normal") },
                    )
                    FilterChip(
                        selected = largeText,
                        onClick = { onLargeText(true) },
                        label = { Text("Besar") },
                    )
                }
                Text(
                    "Besar memperbesar semua teks untuk bacaan yang nyaman di bawah matahari.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Kontras")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !highContrast,
                        onClick = { onHighContrast(false) },
                        label = { Text("Normal") },
                    )
                    FilterChip(
                        selected = highContrast,
                        onClick = { onHighContrast(true) },
                        label = { Text("Tinggi") },
                    )
                }
                androidx.compose.material3.OutlinedButton(
                    onClick = onFieldMode,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mode Lapangan")
                }
                Text(
                    "Tema terang + teks besar + kontras tinggi, nyaman dibaca di bawah matahari.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            groups.forEach { (group, items) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(group.title)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items.forEachIndexed { index, item ->
                            PaletteRow(
                                palette = item,
                                selected = item == palette,
                                dark = dark,
                                shape = groupedShape(index, items.size, outer = 24.dp),
                                onClick = { onPalette(item) },
                                context = context,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun PaletteRow(
    palette: ThemePalette,
    selected: Boolean,
    dark: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    context: android.content.Context,
) {
    val spec = palette.spec()
    val scheme = remember(palette, dark) { colorSchemeFor(palette, dark, context) }
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Swatch(scheme)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(spec.label, style = MaterialTheme.typography.titleSmall)
                spec.note?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selected) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Dipilih",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun Swatch(scheme: ColorScheme) {
    val ring = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.width(68.dp).height(28.dp)) {
        listOf(scheme.primary, scheme.tertiary, scheme.primaryContainer).forEachIndexed { i, c ->
            Box(
                Modifier
                    .offset(x = (20 * i).dp)
                    .size(28.dp)
                    .background(c, CircleShape)
                    .border(2.dp, ring, CircleShape),
            )
        }
    }
}
