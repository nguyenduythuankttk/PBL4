package com.pbl4.food.v2.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PercentTest {
    @Test
    fun roundsConfidenceToWholePercent() {
        assertEquals(87, percentOf(0.87f))
        assertEquals(64, percentOf(0.644f))
        assertEquals(65, percentOf(0.645f))
    }

    @Test
    fun clampsOutOfRangeValues() {
        assertEquals(0, percentOf(0.004f))
        assertEquals(0, percentOf(-0.1f))
        assertEquals(100, percentOf(1.2f))
    }
}
