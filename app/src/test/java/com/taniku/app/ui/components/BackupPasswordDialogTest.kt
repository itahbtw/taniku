package com.taniku.app.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
class BackupPasswordDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun mengirimKataSandiYangDiisi() {
        var hasil: String? = null
        compose.setContent {
            TanikuTheme {
                BackupPasswordDialog(
                    title = "Cadangkan Data",
                    message = "Isi kata sandi bila perlu.",
                    onConfirm = { hasil = it },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Cadangkan Data").assertIsDisplayed()
        compose.onNodeWithText("Kata sandi (opsional)").performTextInput("sandi-uji")
        compose.onNodeWithText("Lanjut").performClick()

        assertEquals("sandi-uji", hasil)
    }
}
