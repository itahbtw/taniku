package com.taniku.app.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.taniku.app.ui.theme.TanikuTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppBarsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun navigasiMenampilkanSemuaMenuDanMemilihHalaman() {
        var dipilih: String? = null
        compose.setContent {
            TanikuTheme {
                FloatingNavBar(current = "home", onSelect = { dipilih = it })
            }
        }

        listOf("Beranda", "Lahan", "Aktivitas", "Panen", "Saprotan").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Saprotan").performClick()
        assertEquals("saprotan", dipilih)
    }

    @Test
    fun headerMenampilkanStatusOfflineDanTombolMenu() {
        var menuDibuka = false
        compose.setContent {
            TanikuTheme {
                TanikuHeader(online = false, onMenu = { menuDibuka = true })
            }
        }

        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithContentDescription("Menu").performClick()
        assertTrue(menuDibuka)
    }
}
