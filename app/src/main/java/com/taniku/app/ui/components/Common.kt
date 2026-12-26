package com.taniku.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.taniku.app.data.today

// ============ FORMAT ============

/** Lebar border kartu daftar terpilih: 2dp bila terpilih, 0dp (tanpa border) bila tidak. */
fun selectedCardBorderWidth(selected: Boolean): Dp =
    if (selected) 2.dp else 0.dp

/** Tambahkan teks angka dengan bobot semibold ke AnnotatedString;
 *  ukuran huruf tidak berubah, hanya angkanya yang lebih menonjol. */
fun AnnotatedString.Builder.tebal(text: String) {
    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(text) }
}

/**
 * Baca angka format Indonesia: titik = pemisah ribuan, koma = desimal.
 * "150.000" -> 150000, "1,5" -> 1.5, "1.234,56" -> 1234.56. Nilai non-finite
 * (teks "NaN"/"Infinity") dianggap tidak valid.
 */
fun parseNumberOrNull(text: String): Double? {
    var s = text.trim().replace("\u00A0", "").replace(" ", "")
    if (s.isEmpty()) return null
    val negative = s.startsWith("-")
    if (negative) s = s.drop(1)
    val hasComma = ',' in s
    val hasDot = '.' in s
    val normalized = when {
        hasComma && hasDot -> s.replace(".", "").replace(",", ".")
        hasComma -> s.replace(",", ".")
        hasDot -> {
            val parts = s.split(".")
            val thousandPattern = parts.size > 1 &&
                parts[0].isNotEmpty() && parts[0].all(Char::isDigit) &&
                parts.drop(1).all { it.length == 3 && it.all(Char::isDigit) }
            if (thousandPattern) parts.joinToString("") else s
        }
        else -> s
    }
    val value = (if (negative) "-$normalized" else normalized).toDoubleOrNull() ?: return null
    return value.takeIf { it.isFinite() }
}

fun parseNumber(text: String): Double = parseNumberOrNull(text) ?: 0.0

// ============ KOMPONEN UMUM ============

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(vertical = 8.dp),
    )
}

@Composable
fun EmptyState(
    title: String,
    subtitle: String? = null,
    icon: String = "🌱",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionModifier: Modifier = Modifier,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 36.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAction, modifier = actionModifier) { Text(actionLabel) }
        }
    }
}

@Composable
fun Chip(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.width(size.dp).height(size.dp).clip(CircleShape).background(color))
}

@Composable
fun SelectField(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val labelText = options.firstOrNull { it.first == selected }?.second ?: selected
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = labelText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            maxLines = 1,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = {
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(enabled = enabled) { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxToday: Boolean = false,
    minValue: String? = null,
) {
    var showPicker by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            maxLines = 1,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { showPicker = true })
    }
    if (showPicker) {
        val utc = remember { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") } }
        fun parseUtc(date: String): Long? = try {
            if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) utc.parse(date)?.time else null
        } catch (e: Exception) {
            null
        }
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = parseUtc(value) ?: parseUtc(today()) ?: System.currentTimeMillis(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val day = utc.format(java.util.Date(utcTimeMillis))
                    if (maxToday && day > today()) return false
                    if (minValue != null && minValue.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && day < minValue) return false
                    return true
                }

                override fun isSelectableYear(year: Int): Boolean = true
            },
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onChange(utc.format(java.util.Date(it))) }
                        showPicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showPicker = false }) { Text("Batal") }
            },
        ) {
            androidx.compose.material3.DatePicker(state = state, showModeToggle = false)
        }
    }
}

@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    singleLine: Boolean = true,
    placeholder: String? = null,
    readOnly: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (visible) {
            androidx.compose.ui.text.input.VisualTransformation.None
        } else {
            androidx.compose.ui.text.input.PasswordVisualTransformation()
        },
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(if (visible) "Sembunyi" else "Lihat")
            }
        },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Dialog form ala bottom sheet: tinggi hampir penuh, konten bisa digulir,
 * dan ikut menyesuaikan saat keyboard muncul.
 */
@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().imePadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 8.dp, top = 2.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (onDelete != null) {
                            IconButton(onClick = onDelete) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Hapus",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup")
                        }
                    }
                    HorizontalDivider()
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(start = 12.dp, end = 12.dp, top = 12.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 12.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
fun ToastBanner(toast: com.taniku.app.data.ToastMessage?) {
    if (toast == null) return
    val container = when (toast.type) {
        com.taniku.app.data.ToastType.ERROR -> MaterialTheme.colorScheme.errorContainer
        com.taniku.app.data.ToastType.SUCCESS -> MaterialTheme.colorScheme.primaryContainer
        com.taniku.app.data.ToastType.INFO -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when (toast.type) {
        com.taniku.app.data.ToastType.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        com.taniku.app.data.ToastType.SUCCESS -> MaterialTheme.colorScheme.onPrimaryContainer
        com.taniku.app.data.ToastType.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = container, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            toast.text,
            modifier = Modifier.padding(10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = content,
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Ya, Lanjutkan",
    cancelText: String = "Batal",
    danger: Boolean = true,
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                enabled = confirmEnabled,
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                colors = if (danger) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancelText) } },
    )
}

@Composable
fun DialogActions(
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
    submitLabel: String = "Simpan",
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        androidx.compose.material3.OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f),
        ) { Text("Batal") }
        Button(onClick = onSubmit, enabled = enabled, modifier = Modifier.weight(1f)) {
            Text(submitLabel)
        }
    }
}

/** Tombol pill "Ke atas" di tengah bawah; naik saat Snackbar tampil. */
@Composable
fun BackToTopButton(
    visible: Boolean,
    lifted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bottomPadding by animateDpAsState(
        targetValue = if (lifted) 84.dp else 16.dp,
        label = "back-to-top-padding",
    )
    Box(modifier) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier.padding(bottom = bottomPadding),
        ) {
            ExtendedFloatingActionButton(onClick = onClick) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Ke atas")
            }
        }
    }
}

/**
 * Koneksi nested-scroll konten ModalBottomSheet: menelan sisa scroll ke atas
 * (fling melewati batas bawah daftar) agar sheet tidak ikut tertarik/jitter.
 * Tarik ke bawah untuk menutup tetap diteruskan ke sheet bawaan.
 */
@Composable
fun rememberSheetContentScrollConnection(): NestedScrollConnection = remember {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset = if (available.y < 0f) available else Offset.Zero

        override suspend fun onPostFling(
            consumed: Velocity,
            available: Velocity,
        ): Velocity = if (available.y < 0f) available else Velocity.Zero
    }
}

/** Bilah mode pilih-banyak: batal di kiri, jumlah terpilih, dan hapus di kanan. */
@Composable
fun SelectionBar(count: Int, onCancel: () -> Unit, onDelete: () -> Unit, total: Int = 0, onSelectAll: (() -> Unit)? = null) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.Close, contentDescription = "Batalkan pilihan")
            }
            Text(
                "$count dipilih",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (onSelectAll != null && count < total) {
                TextButton(onClick = onSelectAll) { Text("Pilih semua") }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Hapus terpilih",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** Tombol aksi baris dengan ukuran dan padding seragam. */
@Composable
fun RowIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Tombol filter dengan status aktif yang tetap berada di dalam lingkaran. */
@Composable
fun FilterButton(active: Boolean, onClick: () -> Unit) {
    val description = if (active) "Filter aktif" else "Filter"
    if (active) {
        FilledIconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Filled.FilterList, contentDescription = description)
        }
    } else {
        FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Filled.FilterList, contentDescription = description)
        }
    }
}

/**
 * Kolom cari ringkas (40dp) agar setinggi tombol toolbar. Memakai
 * BasicTextField sehingga tidak ada padding bawaan text field yang
 * memotong teks pada tinggi kecil.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(52.dp),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Hapus pencarian",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BarComparisonChart(pendapatan: Double, biaya: Double) {
    val maxValue = kotlin.math.max(pendapatan, biaya).takeIf { it > 0 } ?: 1.0
    val incomeColor = MaterialTheme.colorScheme.primary
    val costColor = MaterialTheme.colorScheme.error
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BarRow("Pendapatan", pendapatan, maxValue, incomeColor)
        BarRow("Biaya", biaya, maxValue, costColor)
    }
}

@Composable
fun BarRow(label: String, value: Double, maxValue: Double, color: Color) {
    val fraction = (value / maxValue).toFloat().coerceIn(0f, 1f)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                com.taniku.app.data.formatRupiah(value),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color),
            )
        }
    }
}

