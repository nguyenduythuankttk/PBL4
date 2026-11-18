package com.pbl4.food.v2.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TranslationTemplateTest {
    private fun markers(template: TranslationTemplate): List<String> =
        Regex("ZXQPH\\d+QXZ").findAll(template.protectedText).map { it.value }.toList()

    @Test
    fun indexedArgumentsMayReorderWithoutChangingTheirValues() {
        val template = TranslationTemplate("Đã thử %1\$d trên %2\$d món")
        val tokens = markers(template)
        val restored = template.restore("Out of ${tokens[1]} dishes, tried ${tokens[0]}")
        assertNotNull(restored)
        assertEquals("Out of 30 dishes, tried 4", String.format(Locale.US, restored!!, 4, 30))
        assertFalse(template.protectedText.contains('%'))
    }

    @Test
    fun protectsRepeatedArgumentsPaddingPrecisionAndLiteralPercent() {
        val original = "%1\$s · %1\$s · %2\$02d · %3\$.1f%%"
        val template = TranslationTemplate(original)
        val restored = template.restore(template.protectedText)
        assertEquals(original, restored)
        assertEquals("A · A · 07 · 4.2%", String.format(Locale.US, restored!!, "A", 7, 4.2))
    }

    @Test
    fun rejectsMissingDuplicateMutatedAndUnknownTokens() {
        val template = TranslationTemplate("Món %1\$s: %2\$d")
        val tokens = markers(template)
        assertNull(template.restore("Dish ${tokens[0]}"))
        assertNull(template.restore("Dish ${tokens[0]} ${tokens[0]} ${tokens[1]}"))
        assertNull(template.restore("Dish ${tokens[0].lowercase()} ${tokens[1]}"))
        assertNull(template.restore("${tokens[0]} ${tokens[1]} ZXQPH99QXZ"))
    }

    @Test
    fun rejectsNewFormatterArgumentsInjectedByProvider() {
        val template = TranslationTemplate("Món %1\$s")
        assertNull(template.restore(template.protectedText + " %2\$d"))
    }

    @Test
    fun implicitArgumentsCannotBeReorderedEvenWhenTheirTypesAreIdentical() {
        val template = TranslationTemplate("%s tới %s")
        val tokens = markers(template)
        assertNull(template.restore("${tokens[1]} from ${tokens[0]}"))
        val restored = template.restore("${tokens[0]} to ${tokens[1]}")
        assertEquals("A to B", String.format(Locale.US, restored!!, "A", "B"))
    }

    @Test
    fun relativeArgumentsCannotMoveBeforeTheirPredecessor() {
        val template = TranslationTemplate("%1\$s và %<s")
        val tokens = markers(template)
        assertNull(template.restore("${tokens[1]} and ${tokens[0]}"))
        assertEquals("A and A", String.format(Locale.US, template.restore("${tokens[0]} and ${tokens[1]}")!!, "A"))
    }

    @Test
    fun plainTranslationsStillRejectEmptyResults() {
        val template = TranslationTemplate("Xin chào")
        assertEquals("Hello", template.restore("Hello"))
        assertNull(template.restore("   "))
    }

    @Test
    fun percentInUserTextIsNotAPlaceholder() {
        // Google turned "giảm 50ZXQPH0QXZôm nay" into "...a 50% h discount today" when "% h" was protected.
        for (text in listOf("Quán này giảm 50% hôm nay", "Ngon 100% luôn nha")) {
            val template = TranslationTemplate(text)
            assertEquals(text, template.protectedText)
            assertEquals("50% off today", template.restore("50% off today"))
        }
    }
}
