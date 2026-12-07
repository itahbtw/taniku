package com.taniku.app.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.taniku.app.ui.theme.TanikuTheme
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
class SyncConflictDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tombolSinkronUlangMemanggilAksi() {
        var retry = false
        compose.setContent {
            TanikuTheme {
                SyncConflictDialog(
                    message = "Data berubah di perangkat lain.",
                    onRetry = { retry = true },
                    onUseServer = {},
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Konflik Sinkronisasi").assertIsDisplayed()
        compose.onNodeWithText("Sinkron ulang").performClick()
        assertTrue(retry)
    }
}
