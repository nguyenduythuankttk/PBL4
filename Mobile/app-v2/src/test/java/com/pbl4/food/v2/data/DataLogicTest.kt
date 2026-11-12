package com.pbl4.food.v2.data

import com.pbl4.food.v2.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phần logic không cần Android: đọc giờ server, trạng thái camera, bảng dịch lỗi. */
class DataLogicTest {

    @Test
    fun parsesGoTimeWithNanosAndOffset() {
        // 2026-11-13 00:12:34 giờ Việt Nam = 2026-11-12 17:12:34 UTC
        val expected = parseServerTime("2026-11-12T17:12:34Z")
        assertEquals(expected, parseServerTime("2026-11-13T00:12:34.123456789+07:00"))
        assertEquals(1_794_503_554_000L, expected)
    }

    @Test
    fun badTimeIsNull() {
        assertNull(parseServerTime("hôm qua"))
        assertNull(parseServerTime(""))
    }

    @Test
    fun deviceOnlineWithinWindow() {
        val now = 1_000_000_000L
        assertTrue(Device(1, "Cam", now - 60_000).isOnline(now))
        assertFalse(Device(1, "Cam", now - Device.ONLINE_WINDOW_MS).isOnline(now))
        assertFalse(Device(1, "Cam", null).isOnline(now))
    }

    @Test
    fun errorMessagesMatchExactServerStrings() {
        assertEquals(R.string.error_invalid_login, ErrorMessages.of(ApiException(401, "invalid email or password")))
        assertEquals(R.string.error_network, ErrorMessages.of(ApiException(0, HttpClient.NETWORK)))
        assertEquals(R.string.error_ai_unavailable, ErrorMessages.of(ApiException(502, "AI service unavailable")))
        // chuỗi lạ: dịch theo mã HTTP
        assertEquals(R.string.error_not_found, ErrorMessages.of(ApiException(404, "something new")))
        assertEquals(R.string.error_server, ErrorMessages.of(ApiException(500, "")))
        assertEquals(R.string.error_server, ErrorMessages.of(IllegalStateException()))
    }
}
