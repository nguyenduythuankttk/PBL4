package com.pbl4.food

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Lề và khung tính theo kích thước cửa sổ thật; số dp trong code là cỡ trên máy rộng 411dp */
class FrameTest {
    private fun assertDp(expected: Dp, actual: Dp) = assertEquals(expected.value, actual.value, 0.01f)

    @Test
    fun phone411dpKeepsTheSizesWrittenInCode() {
        val f = Frame(411.dp, 900.dp)
        assertEquals(1f, f.scale, 0.0001f)
        assertDp(16.dp, f.gutter)
        assertDp(280.dp, f.hero)
    }

    @Test
    fun narrowerPhoneGetsProportionallySmallerMarginsAndFrames() {
        val honor = Frame(369.dp, 820.dp) // HONOR AMM-AN00: 1200 px / mật độ 3.25
        assertEquals(0.898f, honor.scale, 0.001f)
        assertDp(14.37.dp, honor.gutter)
        assertDp(251.39.dp, honor.hero)
    }

    @Test
    fun scaleStopsAt80PercentOnTinyPhones() {
        assertEquals(0.8f, Frame(300.dp, 640.dp).scale, 0.0001f)
    }

    @Test
    fun wideWindowCapsContentAt600dpAndScaleAt120Percent() {
        val tablet = Frame(900.dp, 1200.dp)
        assertDp(600.dp, tablet.contentWidth)
        assertEquals(1.2f, tablet.scale, 0.0001f)
    }

    @Test
    fun heroNeverTakesMoreThan40PercentOfTheHeight() {
        val landscape = Frame(820.dp, 369.dp)
        assertDp(147.6.dp, landscape.hero)
    }
}
