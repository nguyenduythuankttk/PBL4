package com.pbl4.food.v2.data

import java.util.Locale

fun normalizedLanguageTag(tag: String): String = Locale.forLanguageTag(tag.replace('_', '-')).toLanguageTag()
    .takeUnless { it == "und" } ?: "vi"

fun resolveLanguage(selection: String, systemTag: String): String =
    normalizedLanguageTag(if (selection == "system") systemTag else selection)

data class TranslationKey(val source: String, val target: String, val text: String)

/** Protect placeholders BEFORE sending text: interpolated emails/keys never leave the app. */
class TranslationTemplate(val original: String) {
    // No space flag: user text like "50% hôm nay" must not lose the "h" to a "% h" placeholder (no app string uses it).
    // ponytail: "%" glued to a letter in user text ("100%ngon") still counts as a placeholder; protect only
    // string-resource templates if that shows up.
    private val placeholders = Regex("%(?:\\d+\\$)?[-#+0,(<]*\\d*(?:\\.\\d+)?(?:[tT][a-zA-Z]|[a-zA-Z%])")
    private val values = mutableListOf<String>()
    val protectedText: String = placeholders.replace(original) {
        val token = "ZXQPH${values.size}QXZ"
        values += it.value
        token
    }

    fun restore(translated: String): String? {
        // Implicit or relative argument indices depend on order, even when both placeholders are "%s".
        // Explicit positions (%1$s, %2$d) can safely move to match the target language's grammar.
        val requiresOriginalOrder = values.any { value ->
            '<' in value || (!Regex("^%\\d+\\$").containsMatchIn(value) && !value.endsWith('%') && value != "%n")
        }
        if (requiresOriginalOrder) {
            val markers = Regex("ZXQPH\\d+QXZ").findAll(translated).map { it.value }.toList()
            if (markers != values.indices.map { "ZXQPH${it}QXZ" }) return null
        }
        var result = translated
        values.forEachIndexed { index, value ->
            val token = "ZXQPH${index}QXZ"
            if (Regex(Regex.escape(token)).findAll(result).count() != 1) return null
            result = result.replace(token, value)
        }
        if (Regex("ZXQPH\\d+QXZ").containsMatchIn(result)) return null
        // Reject provider damage instead of crashing String.format or substituting the wrong value.
        if (placeholders.findAll(result).map { it.value }.toList().sorted() != values.sorted()) return null
        return result.takeIf { it.isNotBlank() }
    }
}

fun needsTranslation(text: String, source: String, target: String): Boolean =
    Locale.forLanguageTag(source).language != Locale.forLanguageTag(target).language && text.any { it.isLetter() }

/** Bound API payloads without splitting Unicode code points; preserve the original whitespace. */
internal fun splitTranslationText(text: String, maxBytes: Int = 4_000): List<String> {
    if (text.toByteArray(Charsets.UTF_8).size <= maxBytes) return listOf(text)
    val chunks = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = start
        var bytes = 0
        var boundary = start
        while (end < text.length) {
            val codePoint = text.codePointAt(end)
            val length = Character.charCount(codePoint)
            val size = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8).size
            if (bytes + size > maxBytes) break
            bytes += size
            end += length
            if (Character.isWhitespace(codePoint)) boundary = end
        }
        if (end < text.length && boundary > start) end = boundary
        if (end == start) end = start + Character.charCount(text.codePointAt(start))
        chunks += text.substring(start, end)
        start = end
    }
    return chunks
}
