package com.pbl4.food.v2.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationRepositoryTest {
    private class MemoryCache : TranslationCache {
        val values = linkedMapOf<TranslationKey, String>()
        override fun get(key: TranslationKey): String? = values[key]
        override fun putAll(values: Map<TranslationKey, String>) { this.values.putAll(values) }
    }

    private data class Call(val source: String, val target: String, val texts: List<String>)

    private suspend fun awaitSettled(repository: TranslationRepository) {
        withTimeout(3_000) { repository.state.first { it.pending.isEmpty() } }
    }

    @Test
    fun duplicateRequestsCoalesceBeforeAndDuringAnInflightBatch() = runBlocking {
        val cache = MemoryCache()
        val started = CompletableDeferred<Unit>()
        val response = CompletableDeferred<List<String?>>()
        val calls = mutableListOf<Call>()
        val repository = TranslationRepository(cache, { source, target, texts ->
            calls += Call(source, target, texts)
            started.complete(Unit)
            response.await()
        }, this)
        val key = TranslationKey("vi", "en", "Xin chào")
        repository.activate("en")
        repeat(5) { repository.request(key) }
        withTimeout(3_000) { started.await() }
        repeat(5) { repository.request(key) }
        assertEquals(listOf(Call("vi", "en", listOf("Xin chào"))), calls)
        assertEquals(setOf(key), repository.state.value.pending)
        response.complete(listOf("Hello"))
        awaitSettled(repository)
        assertEquals(mapOf(key to "Hello"), cache.values)
        assertEquals("Hello", repository.state.value.values[key])
    }

    @Test
    fun batchesKeepSourceAndTargetSeparateAndPreserveResultOrder() = runBlocking {
        val cache = MemoryCache()
        val calls = mutableListOf<Call>()
        val repository = TranslationRepository(cache, { source, target, texts ->
            calls += Call(source, target, texts)
            texts.map { "$target:$it" }
        }, this)
        val keys = listOf(
            TranslationKey("vi", "en", "Một"),
            TranslationKey("ja", "en", "料理"),
            TranslationKey("vi", "ja", "Hai"),
            TranslationKey("vi", "en", "Ba"),
        )
        repository.activate("en")
        keys.forEach(repository::request)
        awaitSettled(repository)
        assertEquals(listOf(
            Call("vi", "en", listOf("Một", "Ba")),
            Call("ja", "en", listOf("料理")),
            Call("vi", "ja", listOf("Hai")),
        ), calls)
        keys.forEach { key -> assertEquals("${key.target}:${key.text}", repository.state.value.values[key]) }
    }

    @Test
    fun transportAndItemFailuresStayUncachedUntilManualRetrySucceeds() = runBlocking {
        val cache = MemoryCache()
        var attempts = 0
        val repository = TranslationRepository(cache, { _, _, _ ->
            attempts++
            when (attempts) {
                1 -> throw IllegalStateException("offline")
                2 -> listOf(null)
                else -> listOf("Hello")
            }
        }, this)
        val key = TranslationKey("vi", "en", "Xin chào")
        repository.activate("en")
        repository.request(key)
        awaitSettled(repository)
        assertEquals(setOf(key), repository.state.value.failed)
        assertTrue(cache.values.isEmpty())
        repository.request(key) // Recomposition must not loop against a failing provider.
        assertEquals(1, attempts)
        repository.retry()
        awaitSettled(repository)
        assertEquals(setOf(key), repository.state.value.failed)
        assertTrue(cache.values.isEmpty())
        repository.retry()
        awaitSettled(repository)
        assertEquals(3, attempts)
        assertTrue(repository.state.value.failed.isEmpty())
        assertEquals(mapOf(key to "Hello"), cache.values)
    }

    @Test
    fun malformedResultCountFailsTheBatchInsteadOfAssigningResultsToWrongKeys() = runBlocking {
        val cache = MemoryCache()
        val repository = TranslationRepository(cache, { _, _, _ -> listOf("Only one") }, this)
        val keys = listOf(TranslationKey("vi", "en", "Một"), TranslationKey("vi", "en", "Hai"))
        repository.activate("en")
        keys.forEach(repository::request)
        awaitSettled(repository)
        assertEquals(keys.toSet(), repository.state.value.failed)
        assertTrue(repository.state.value.values.isEmpty())
        assertTrue(cache.values.isEmpty())
    }

    @Test
    fun switchingLanguageDropsQueuedWorkButInflightResultKeepsItsOriginalKey() = runBlocking {
        val cache = MemoryCache()
        val englishStarted = CompletableDeferred<Unit>()
        val japaneseStarted = CompletableDeferred<Unit>()
        val englishResponse = CompletableDeferred<List<String?>>()
        val japaneseResponse = CompletableDeferred<List<String?>>()
        val repository = TranslationRepository(cache, { _, target, _ ->
            if (target == "en") {
                englishStarted.complete(Unit)
                englishResponse.await()
            } else {
                japaneseStarted.complete(Unit)
                japaneseResponse.await()
            }
        }, this)
        val english = TranslationKey("vi", "en", "Xin chào")
        val abandoned = TranslationKey("vi", "en", "Tạm biệt")
        val japanese = english.copy(target = "ja")
        repository.activate("en")
        repository.request(english)
        withTimeout(3_000) { englishStarted.await() }
        repository.request(abandoned)
        repository.activate("ja")
        repository.request(japanese)
        assertFalse(abandoned in repository.state.value.pending)
        englishResponse.complete(listOf("Hello"))
        withTimeout(3_000) { japaneseStarted.await() }
        assertEquals("Hello", repository.state.value.values[english])
        assertFalse(japanese in repository.state.value.values)
        japaneseResponse.complete(listOf("こんにちは"))
        awaitSettled(repository)
        assertEquals("こんにちは", repository.state.value.values[japanese])
        assertFalse(abandoned in repository.state.value.values)
        assertFalse(abandoned in repository.state.value.failed)
    }

    @Test
    fun identicalResponseIsStoredSoTheNextLaunchSkipsTheNetwork() = runBlocking {
        val cache = MemoryCache()
        var calls = 0
        val repository = TranslationRepository(cache, { _, _, texts -> calls++; texts }, this)
        val key = TranslationKey("vi", "en", "Camera")
        repository.activate("en")
        repository.request(key)
        awaitSettled(repository)
        repository.request(key)
        assertEquals("Camera", repository.state.value.values[key])
        assertEquals(1, calls)
        assertEquals(mapOf(key to "Camera"), cache.values)
        assertEquals("Camera", TranslationRepository(cache, { _, _, _ -> error("network") }, this).cached(key))
    }

    @Test
    fun cacheHitPublishesWithoutCallingTransport() = runBlocking {
        val cache = MemoryCache()
        val key = TranslationKey("vi", "en", "Xin chào")
        cache.values[key] = "Hello"
        var calls = 0
        val repository = TranslationRepository(cache, { _, _, _ -> calls++; listOf("Unexpected") }, this)
        repository.activate("en")
        repository.request(key)
        delay(100)
        assertEquals(0, calls)
        assertEquals("Hello", repository.state.value.values[key])
        assertTrue(repository.state.value.pending.isEmpty())
    }

    @Test
    fun batchesRespectBothItemCountAndUtf8ByteLimits() = runBlocking {
        val calls = mutableListOf<Call>()
        val repository = TranslationRepository(MemoryCache(), { source, target, texts ->
            calls += Call(source, target, texts)
            texts.map { "Translated:$it" }
        }, this)
        val texts = (1..15).map { "Món $it" } + (1..6).map { "á".repeat(2_490) + it }
        repository.activate("en")
        texts.forEach { repository.request(TranslationKey("vi", "en", it)) }
        awaitSettled(repository)
        assertTrue(calls.size > 1)
        assertEquals(12, calls.first().texts.size)
        assertEquals(texts, calls.flatMap { it.texts })
        calls.forEach { call ->
            assertTrue(call.texts.size <= 12)
            assertTrue(call.texts.sumOf { it.toByteArray(Charsets.UTF_8).size } <= 24_000)
        }
        assertEquals(texts.size, repository.state.value.values.size)
    }

    @Test
    fun oversizedProtectedTextFailsAloneAndDoesNotPoisonValidSiblings() = runBlocking {
        val cache = MemoryCache()
        val sent = mutableListOf<String>()
        val repository = TranslationRepository(cache, { _, _, texts -> sent += texts; listOf("Valid") }, this)
        val oversized = TranslationKey("vi", "en", "%s".repeat(800))
        val valid = TranslationKey("vi", "en", "Hợp lệ")
        assertTrue(oversized.text.toByteArray(Charsets.UTF_8).size < 4_000)
        assertTrue(TranslationTemplate(oversized.text).protectedText.toByteArray(Charsets.UTF_8).size > 6_000)
        repository.activate("en")
        repository.request(oversized)
        repository.request(valid)
        awaitSettled(repository)
        assertEquals(listOf("Hợp lệ"), sent)
        assertEquals(setOf(oversized), repository.state.value.failed)
        assertEquals(mapOf(valid to "Valid"), cache.values)
        assertEquals("Valid", repository.state.value.values[valid])
    }
}
