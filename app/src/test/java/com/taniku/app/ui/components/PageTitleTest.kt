package com.taniku.app.ui.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class PageTitleTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun judulHalamanDikenaliSebagaiHeading() {
        compose.setContent {
            TanikuTheme { PageTitle("Lahan") }
        }

        compose.onNodeWithText("Lahan")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
