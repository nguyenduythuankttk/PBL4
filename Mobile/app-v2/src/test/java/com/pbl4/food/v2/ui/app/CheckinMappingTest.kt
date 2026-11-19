package com.pbl4.food.v2.ui.app

import com.pbl4.food.v2.data.CheckinItem
import com.pbl4.food.v2.data.FoodBrief
import com.pbl4.food.v2.data.Scan
import com.pbl4.food.v2.data.parseServerTime
import com.pbl4.food.v2.ui.components.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

/** A5: bưu thiếp + Dấu chân Trang 11 từ GET /checkins (Q1 17/11). */
class CheckinMappingTest {
    private val foods = listOf(
        FoodBrief(1, "Bún bò Huế", "bun_bo_hue"),
        FoodBrief(2, "Bánh xèo", "banh_xeo"),
        FoodBrief(3, "Phở", "pho"),
    )
    private val vn = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

    private fun scan(id: Long, foodId: Long, at: String, recognized: Boolean = true, confirmed: Long? = null) =
        Scan(id, null, null, listOf(Candidate("x", 0.9f, foodId)), recognized, 0.6f, null, parseServerTime(at), "Phone", confirmed)

    private fun checkin(storeId: Long, method: String, at: String, scanId: Long? = null, foodLabel: String? = null) =
        CheckinItem(storeId, "Quán $storeId", 16.05, 108.2, method, at, scanId, foodLabel)

    private val scans = listOf( // mới trước như GET /scans
        scan(3, 3, "2026-11-17T10:01:00Z"), // sau giờ check-in
        scan(2, 2, "2026-11-17T09:58:00Z"),
        scan(1, 1, "2026-11-17T09:50:00Z"),
    )

    @Test
    fun qrCheckinHasNoSticker() {
        assertNull(checkinFoodLabel(checkin(1, "qr", "2026-11-17T10:00:00Z"), scans, foods))
    }

    @Test
    fun serverFieldsWinOverGuess() {
        assertEquals("pho", checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:00:00Z", foodLabel = "pho"), scans, foods))
        assertEquals("bun_bo_hue", checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:00:00Z", scanId = 1), scans, foods))
        // scan_id có nhưng lượt quét đã trôi khỏi lịch sử -> không đoán bừa
        assertNull(checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:00:00Z", scanId = 99), scans, foods))
    }

    @Test
    fun guessTakesLatestScanBeforeCheckin() {
        assertEquals("banh_xeo", checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:00:00Z"), scans, foods))
        // server Go trả giờ có múi +07:00 và phần lẻ giây
        assertEquals("banh_xeo", checkinFoodLabel(checkin(1, "scan", "2026-11-17T17:00:00.123+07:00"), scans, foods))
    }

    @Test
    fun guessSkipsOldAndUnrecognizedScans() {
        assertNull(checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:30:00Z"), scans, foods)) // quét cách > 10 phút
        val unsure = listOf(scan(5, 2, "2026-11-17T09:59:00Z", recognized = false), scan(4, 1, "2026-11-17T09:57:00Z"))
        assertEquals("bun_bo_hue", checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:00:00Z"), unsure, foods))
        // dưới ngưỡng nhưng người dùng đã xác nhận món -> dùng món xác nhận
        val confirmed = listOf(scan(6, 2, "2026-11-17T09:59:00Z", recognized = false, confirmed = 3))
        assertEquals("pho", checkinFoodLabel(checkin(1, "scan", "2026-11-17T10:00:00Z"), confirmed, foods))
        assertNull(checkinFoodLabel(checkin(1, "scan", "giờ sai"), scans, foods))
    }

    @Test
    fun postcardsAndFootprintsNewestFirstInLocalDate() {
        val list = listOf( // GET /checkins: cũ trước
            checkin(7, "qr", "2026-11-12T03:00:00Z"),
            checkin(8, "scan", "2026-11-16T20:00:00Z"), // 03:00 ngày 17/11 giờ Việt Nam
        )
        val cards = buildPostcards(list, listOf(scan(9, 1, "2026-11-16T19:59:00Z")), foods, vn)
        assertEquals(listOf("Quán 8", "Quán 7"), cards.map { it.storeName })
        assertEquals(listOf("17/11/2026", "12/11/2026"), cards.map { it.note })
        assertEquals(listOf("bun_bo_hue", null), cards.map { it.foodLabel })
        assertEquals(listOf(8, 7), cards.map { it.stallVariant })

        val steps = buildFootprints(list, vn)
        assertEquals(listOf(8L, 7L), steps.map { it.storeId })
        assertEquals(listOf("17/11", "12/11"), steps.map { it.dateText })
        assertEquals("", buildFootprints(listOf(checkin(1, "qr", "")), vn).single().dateText)
    }
}
