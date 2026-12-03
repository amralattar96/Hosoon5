package com.alhusun.khamsa

import androidx.compose.ui.graphics.Color
import com.alhusun.khamsa.ui.ThemeTints
import org.junit.Assert.assertTrue
import org.junit.Test

/** Acceptance test 5: every tint keeps the page text at contrast ≥ 4.5:1, in day and night, soft and medium. */
class ThemeTintsTest {
    private val dayText = Color(0xFF1A1A1A)
    private val nightText = Color(0xFFF2EAD6)

    @Test fun everyTintKeepsTextReadable() {
        for (dark in listOf(false, true)) for (medium in listOf(false, true)) for (i in 0 until 8) {
            val c = ThemeTints.contrast(ThemeTints.tint(i, dark, medium), if (dark) nightText else dayText)
            assertTrue("dark=$dark medium=$medium slot=$i contrast=$c", c >= 4.5)
        }
    }

    @Test fun eightDistinctTintsPerPalette() {
        for (dark in listOf(false, true)) for (medium in listOf(false, true))
            assertTrue((0 until 8).map { ThemeTints.tint(it, dark, medium) }.distinct().size == 8)
    }
}
