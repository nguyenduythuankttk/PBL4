package com.pbl4.food.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationSplitTest {
    @Test
    fun preservesEveryCharacterAndWhitespaceAcrossUtf8Boundaries() {
        val original = "  Bún bò Huế 🍜\n漢字🙂 ăn ngon\t".repeat(8)
        val chunks = splitTranslationText(original, maxBytes = 17)
        assertTrue(chunks.size > 1)
        assertEquals(original, chunks.joinToString(""))
        chunks.forEach { chunk ->
            assertTrue(chunk.toByteArray(Charsets.UTF_8).size <= 17)
            assertEquals(chunk, chunk.toByteArray(Charsets.UTF_8).toString(Charsets.UTF_8))
        }
    }

    @Test
    fun supplementaryUnicodeCodePointsAreNeverSplitInHalf() {
        val original = "🍜🙂漢字".repeat(10)
        val chunks = splitTranslationText(original, maxBytes = 4)
        assertEquals(original, chunks.joinToString(""))
        chunks.forEach { chunk ->
            assertFalse(Character.isLowSurrogate(chunk.first()))
            assertFalse(Character.isHighSurrogate(chunk.last()))
            assertTrue(chunk.toByteArray(Charsets.UTF_8).size <= 4)
        }
    }

    @Test
    fun prefersWordBoundariesAndKeepsTheirSeparatingWhitespace() {
        assertEquals(listOf("hello ", "world ", "sample"), splitTranslationText("hello world sample", maxBytes = 11))
    }

    @Test
    fun shortAndEmptyTextRemainUnchanged() {
        assertEquals(listOf(""), splitTranslationText(""))
        assertEquals(listOf("  Phở\n"), splitTranslationText("  Phở\n"))
        assertEquals(listOf("🍜"), splitTranslationText("🍜", maxBytes = 4))
    }
}
