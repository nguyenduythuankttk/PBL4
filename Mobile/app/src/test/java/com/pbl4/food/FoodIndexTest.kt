package com.pbl4.food

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FoodIndexTest {
    @Test
    fun catalogIsReloadedOnceMaxAgePasses() = runBlocking {
        var now = 1_000_000L // như elapsedRealtime: không bắt đầu từ 0
        var loads = 0
        val cache = Expiring(maxAgeMs = 60_000, now = { now }) { ++loads }
        assertEquals(1, cache.get())
        now = 1_059_999
        assertEquals(1, cache.get())
        now = 1_060_000
        assertEquals(2, cache.get())
        now = 1_119_999 // tuổi tính từ lần tải gần nhất
        assertEquals(2, cache.get())
    }

    @Test
    fun staleUntilLoadedAgainAfterMaxAgeOrInvalidate() = runBlocking {
        var now = 1_000_000L
        val cache = Expiring(maxAgeMs = 60_000, now = { now }) { "catalog" }
        assertTrue(cache.stale)
        cache.get()
        assertFalse(cache.stale)
        now = 1_060_000
        assertTrue(cache.stale)
        cache.get()
        assertFalse(cache.stale)
        cache.invalidate()
        assertTrue(cache.stale)
    }

    @Test
    fun refreshAndInvalidateReloadEvenWhenFresh() = runBlocking {
        var loads = 0
        val cache = Expiring(maxAgeMs = 60_000, now = { 0L }) { ++loads }
        cache.get()
        assertEquals(2, cache.get(refresh = true))
        cache.invalidate()
        assertEquals(3, cache.get())
    }

    private fun store(id: Long) = Store(id, "Quán $id", "Đà Nẵng", null, emptyList(), 16.0, 108.0, "06:00", "22:00", true, 0.0, 0)
    private fun item(foodId: Long) = MenuItem(foodId, "Món $foodId", "M", BigDecimal("40000"), true)

    @Test
    fun deletedStoreIsSkippedInsteadOfFailingTheFoodPage() = runBlocking {
        val menus = mapOf(1L to listOf(item(7), item(8)), 3L to listOf(item(7)))
        val got = menusWith(7, listOf(store(1), store(2), store(3))) { id ->
            menus[id] ?: throw ApiException(404, "Không tìm thấy quán.")
        }
        assertEquals(listOf(1L to listOf(item(7)), 3L to listOf(item(7))), got.map { (s, items) -> s.id to items })
    }

    @Test
    fun otherErrorsStillFailTheFoodPage() {
        val e = assertThrows(ApiException::class.java) {
            runBlocking { menusWith(7, listOf(store(1))) { throw ApiException(0, "Không kết nối được máy chủ.") } }
        }
        assertEquals(0, e.status)
    }
}
