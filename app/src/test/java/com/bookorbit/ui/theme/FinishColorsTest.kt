package com.bookorbit.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.luminance
import com.bookorbit.core.settings.AppFinish
import org.junit.Assert.*
import org.junit.Test

class FinishColorsTest {
    @Test
    fun `each finish changes the global surface and keeps primary text readable`() {
        for (dark in listOf(false, true)) {
            val base = if (dark) darkColorScheme() else lightColorScheme()
            val schemes = AppFinish.entries.map { finishColors(base, it, dark, false) }
            assertTrue(schemes.map { it.background }.toSet().size >= 4)
            assertEquals(19, AppFinish.entries.count { it.isReferenceFinish })
            schemes.forEach { colors ->
                val a = colors.primary.luminance()
                val b = colors.onPrimary.luminance()
                assertTrue("primary contrast", (maxOf(a, b) + .05f) / (minOf(a, b) + .05f) >= 4.5f)
            }
        }
    }

    @Test
    fun `wallpaper accent remains user controlled while finish changes surfaces`() {
        val base = lightColorScheme()
        val paper = finishColors(base, AppFinish.PAPER, false, true)
        assertEquals(base.primary, paper.primary)
        assertEquals(base.onPrimary, paper.onPrimary)
        assertNotEquals(base.background, paper.background)
    }
}
