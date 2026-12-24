package com.taniku.app.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class SelectedCardBorderTest {
    @Test
    fun `kartu terpilih berbatas 2dp`() {
        assertEquals(2.dp, selectedCardBorderWidth(selected = true))
    }

    @Test
    fun `kartu tidak terpilih tanpa border`() {
        assertEquals(0.dp, selectedCardBorderWidth(selected = false))
    }
}
