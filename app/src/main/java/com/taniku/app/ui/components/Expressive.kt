package com.taniku.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sudut luar besar dan sudut dalam kecil, ciri kartu berkelompok Material 3 Expressive. */
val ExpressiveOuter: Dp = 28.dp
val ExpressiveInner: Dp = 6.dp

/**
 * Bentuk item dalam satu kelompok: item pertama membulat di atas, item terakhir
 * membulat di bawah, item tengah hanya bersudut kecil.
 */
fun groupedShape(
    index: Int,
    count: Int,
    outer: Dp = ExpressiveOuter,
    inner: Dp = ExpressiveInner,
): Shape {
    val first = index == 0
    val last = index == count - 1
    return RoundedCornerShape(
        topStart = if (first) outer else inner,
        topEnd = if (first) outer else inner,
        bottomEnd = if (last) outer else inner,
        bottomStart = if (last) outer else inner,
    )
}

/** Judul besar di puncak layar, gaya Material 3 Expressive. */
@Composable
fun PageTitle(
    text: String,
    modifier: Modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 2.dp),
) {
    Text(
        text,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.semantics { heading() },
    )
}
