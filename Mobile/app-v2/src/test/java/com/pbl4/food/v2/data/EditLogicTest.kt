package com.pbl4.food.v2.data

import com.pbl4.food.v2.ui.components.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Logic phần dữ liệu lượt G (15/11): số điện thoại E.164, 3 món đoán tiếp theo, chip "Gần đây". */
class EditLogicTest {

    @Test
    fun vietnamesePhoneToE164() {
        assertEquals("+84901234567", toE164("0901234567"))
        assertEquals("+84901234567", toE164("0901 234 567"))
        assertEquals("+84901234567", toE164("090-123-4567"))
        assertEquals("+84901234567", toE164("84901234567"))
        assertEquals("+84901234567", toE164("+84901234567"))
        assertEquals("+819012345678", toE164("+81 90 1234 5678"))
    }

    @Test
    fun e164Validation() {
        assertTrue(isE164(toE164("0901234567")))
        assertTrue(isE164("+819012345678"))
        assertFalse(isE164(toE164("12345")))
        assertFalse(isE164(toE164("0")))
        assertFalse(isE164("+0901234567"))
        assertFalse(isE164("+8490123456789012"))
    }

    @Test
    fun phoneShownForEditing() {
        assertEquals("0901234567", phoneForInput("+84901234567"))
        assertEquals("+819012345678", phoneForInput("+819012345678"))
        assertEquals("", phoneForInput(null))
    }

    private fun scan(vararg ids: Long) = Scan(
        id = 7, deviceId = null, imageUrl = null,
        results = ids.mapIndexed { i, id -> Candidate("Món $id", 0.9f - i * 0.1f, id) },
        recognized = true, threshold = 0.6f, framesConfirmed = 5, createdAtMillis = null,
    )

    @Test
    fun nextGuessesSkipShownDishAndTakeThree() {
        assertEquals(listOf(2L, 3L, 4L), nextGuesses(scan(1, 2, 3, 4, 5)).map { it.foodId })
        assertEquals(listOf(2L), nextGuesses(scan(1, 2)).map { it.foodId })
        assertTrue(nextGuesses(scan(1)).isEmpty())
    }

    @Test
    fun nextGuessesDropDuplicatesAndUnknownIds() {
        assertEquals(listOf(2L, 3L, 4L), nextGuesses(scan(1, 2, 2, 0, 3, 4)).map { it.foodId })
    }

    @Test
    fun recentKeywordsDistinctNewestFirst() {
        val rows = listOf("Phở", "bún bò", "phở ", "Bún bò", "  ", "mì quảng", "bánh xèo", "cao lầu", "nem lụi")
            .mapIndexed { i, k -> SearchEntry(i.toLong(), k) }
        assertEquals(listOf("Phở", "bún bò", "mì quảng", "bánh xèo", "cao lầu"), recentKeywords(rows))
        assertEquals(listOf("Phở", "bún bò"), recentKeywords(rows, limit = 2))
        assertTrue(recentKeywords(emptyList()).isEmpty())
    }
}
