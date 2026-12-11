package com.taniku.app.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class BackToTopButtonTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tombolKeAtasTampilDanBisaDiketukSaatTerlihat() {
        var clicks = 0
        compose.setContent {
            TanikuTheme {
                BackToTopButton(visible = true, onClick = { clicks++ })
            }
        }

        compose.onNodeWithText("Ke atas")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun tombolKeAtasTidakTampilSaatTidakTerlihat() {
        compose.setContent {
            TanikuTheme {
                BackToTopButton(visible = false, onClick = {})
            }
        }

        compose.onNodeWithText("Ke atas").assertDoesNotExist()
    }
}
