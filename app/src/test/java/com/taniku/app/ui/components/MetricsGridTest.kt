package com.taniku.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Payments
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.taniku.app.ui.theme.TanikuTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MetricsGridTest {
    @get:Rule
    val compose = createComposeRule()

    private fun item(label: String) = MetricItem(
        label = label,
        icon = Icons.Filled.Payments,
        value = "Rp 0",
        sub = "0 aktivitas",
        onClick = {},
    )

    private fun render(count: Int) {
        compose.setContent {
            TanikuTheme {
                Box(Modifier.width(320.dp)) {
                    MetricsGrid((1..count).map { item("Metrik $it") })
                }
            }
        }
    }

    private fun assertWidth(index: Int, expected: Dp) {
        val b = compose.onNodeWithTag("metric-$index").getUnclippedBoundsInRoot()
        val w = b.right - b.left
        assertEquals(expected.value, w.value, 1f)
    }

    @Test
    fun `satu kartu selebar baris`() {
        render(1)
        compose.onNodeWithTag("metric-0").assertIsDisplayed()
        assertWidth(0, 320.dp)
    }

    @Test
    fun `tiga kartu, kartu terakhir selebar baris`() {
        render(3)
        (0..2).forEach { compose.onNodeWithTag("metric-$it").assertIsDisplayed() }
        assertWidth(0, 159.dp)
        assertWidth(1, 159.dp)
        assertWidth(2, 320.dp)
    }

    @Test
    fun `empat kartu dua kolom`() {
        render(4)
        (0..3).forEach { compose.onNodeWithTag("metric-$it").assertIsDisplayed() }
        assertWidth(0, 159.dp)
        assertWidth(3, 159.dp)
    }

    @Test
    fun `enam kartu dua kolom`() {
        render(6)
        (0..5).forEach { compose.onNodeWithTag("metric-$it").assertIsDisplayed() }
        assertWidth(0, 159.dp)
        assertWidth(5, 159.dp)
    }

    private fun assertShape(index: Int, count: Int, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float) {
        val expected = RoundedCornerShape(topStart.dp, topEnd.dp, bottomEnd.dp, bottomStart.dp)
        assertEquals("kartu #$index dari $count", expected, groupedMetricShape(index, count))
    }

    @Test
    fun `bentuk grup satu kartu kedua sudut bawah 28`() {
        assertShape(0, 1, 6f, 6f, 28f, 28f)
    }

    @Test
    fun `bentuk grup dua kartu sudut luar bawah 28`() {
        assertShape(0, 2, 6f, 6f, 6f, 28f)
        assertShape(1, 2, 6f, 6f, 28f, 6f)
    }

    @Test
    fun `bentuk grup tiga kartu terakhir melebar penuh`() {
        assertShape(0, 3, 6f, 6f, 6f, 6f)
        assertShape(1, 3, 6f, 6f, 6f, 6f)
        assertShape(2, 3, 6f, 6f, 28f, 28f)
    }

    @Test
    fun `bentuk grup empat kartu sudut luar bawah 28`() {
        assertShape(0, 4, 6f, 6f, 6f, 6f)
        assertShape(1, 4, 6f, 6f, 6f, 6f)
        assertShape(2, 4, 6f, 6f, 6f, 28f)
        assertShape(3, 4, 6f, 6f, 28f, 6f)
    }

    @Test
    fun `bentuk grup lima dan enam kartu baris terakhir`() {
        assertShape(2, 5, 6f, 6f, 6f, 6f)
        assertShape(4, 5, 6f, 6f, 28f, 28f)
        assertShape(4, 6, 6f, 6f, 6f, 28f)
        assertShape(5, 6, 6f, 6f, 28f, 6f)
        assertShape(0, 6, 6f, 6f, 6f, 6f)
    }
}
