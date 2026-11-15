package com.pbl4.food.v2.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Kiểm tra màu theo công thức độ tương phản WCAG 2; số liệu tính từ bảng màu spec 1.14 (đo từ mockup). */
class ContrastTest {
    private val c = DefaultBumpColors

    private fun luminance(color: Color): Double {
        fun channel(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    @Test
    fun contentOnEveryBackgroundReachesNormalTextMinimum() {
        listOf(c.brick, c.turmeric, c.sun, c.moss, c.paper, c.indigo, c.ink).forEach { bg ->
            val fg = c.contentOn(bg)
            assertTrue("chữ $fg trên nền $bg chỉ đạt ${ratio(fg, bg)}", ratio(fg, bg) >= 4.5)
        }
    }

    @Test
    fun textOnTurmericIsInkNeverPaper() {
        assertEquals(c.ink, c.contentOn(c.turmeric))
        assertTrue(ratio(c.paper, c.turmeric) < 3.0) // 2,05:1, spec cấm
    }

    @Test
    fun tokensMatchSpecContrastTable() {
        assertEquals(15.18, ratio(c.ink, c.paper), 0.01)
        assertEquals(13.56, ratio(c.paper, c.indigo), 0.01)
        assertEquals(7.40, ratio(c.ink, c.turmeric), 0.01)
        assertEquals(5.97, ratio(c.paper, c.moss), 0.01)
        assertEquals(5.72, ratio(c.paper, c.brick), 0.01)
        assertEquals(2.05, ratio(c.paper, c.turmeric), 0.01)
    }
}
