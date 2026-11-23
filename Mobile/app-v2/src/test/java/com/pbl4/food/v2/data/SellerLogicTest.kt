package com.pbl4.food.v2.data

import com.pbl4.food.v2.ui.seller.formatPrice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Chủ quán: giờ mở cửa gõ tay -> "HH:MM" server nhận; giá menu hiện có dấu chấm ngăn nghìn. */
class SellerLogicTest {
    @Test
    fun normalizesTypedOpeningHours() {
        assertEquals("06:05", normalizeTime("6:5"))
        assertEquals("06:00", normalizeTime("6h"))
        assertEquals("22:30", normalizeTime(" 22.30 "))
        assertEquals("24:00", normalizeTime("24:00")) // server cho đóng cửa lúc 24:00
        assertNull(normalizeTime("24:30"))
        assertNull(normalizeTime("7"))
        assertNull(normalizeTime("ab:cd"))
    }

    @Test
    fun formatsMenuPrice() {
        assertEquals("25.000 đ", formatPrice("25000"))
        assertEquals("1.250.000 đ", formatPrice("1250000.00"))
        assertEquals("abc", formatPrice("abc"))
    }
}
