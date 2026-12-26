package com.taniku.app.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.taniku.app.data.AnalitikPanen
import com.taniku.app.data.PricePoint
import com.taniku.app.ui.theme.TanikuTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnalitikPanenSectionTest {
    @get:Rule
    val compose = createComposeRule()

    private fun render(analitik: AnalitikPanen) {
        compose.setContent {
            TanikuTheme {
                AnalitikPanenSection(analitik)
            }
        }
    }

    @Test
    fun `tanpa penjualan tren harga jual tidak tampil`() {
        render(
            AnalitikPanen(
                hasData = true,
                satuan = "kg",
                totalPanen = 100.0,
                hpp = 15000L,
                avgHarga = null,
                minHarga = null,
                maxHarga = null,
                marginPct = null,
                points = emptyList(),
            ),
        )
        compose.onNodeWithText("ANALITIK PANEN & HARGA").assertIsDisplayed()
        compose.onNodeWithText("Tren Harga Jual / kg").assertDoesNotExist()
    }

    @Test
    fun `satu penjualan berharga tren harga jual tidak tampil`() {
        render(
            AnalitikPanen(
                hasData = true,
                satuan = "kg",
                totalPanen = 50.0,
                hpp = 10000L,
                avgHarga = 25000L,
                minHarga = 25000.0,
                maxHarga = 25000.0,
                marginPct = 50,
                points = listOf(PricePoint("2026-02-02", 25000.0, "Pasar Induk")),
            ),
        )
        compose.onNodeWithText("ANALITIK PANEN & HARGA").assertIsDisplayed()
        compose.onNodeWithText("Tren Harga Jual / kg").assertDoesNotExist()
    }

    @Test
    fun `dua penjualan berharga tren harga jual tampil`() {
        render(
            AnalitikPanen(
                hasData = true,
                satuan = "kg",
                totalPanen = 100.0,
                hpp = 20000L,
                avgHarga = 28000L,
                minHarga = 20000.0,
                maxHarga = 30000.0,
                marginPct = 29,
                points = listOf(
                    PricePoint("2026-03-01", 20000.0, "Tengkulak A"),
                    PricePoint("2026-03-05", 30000.0, "Tengkulak B"),
                ),
            ),
        )
        compose.onNodeWithText("ANALITIK PANEN & HARGA").assertIsDisplayed()
        compose.onNodeWithText("Tren Harga Jual / kg").assertIsDisplayed()
    }
}
