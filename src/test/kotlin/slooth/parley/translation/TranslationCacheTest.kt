package slooth.parley.translation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import slooth.parley.translation.providers.TranslationProvider

class TranslationCacheTest {

    @Test
    fun `cache separates providers and full messages`() {
        val cache = TranslationCache(2)
        val google = TranslationProvider.TranslationResult("hello", "ja")
        val deepL = TranslationProvider.TranslationResult("hi", "ja")
        val first = "x".repeat(101) + "a"
        val second = "x".repeat(101) + "b"

        cache.put("GOOGLE", first, "en", google)
        cache.put("DEEPL", first, "en", deepL)

        assertSame(google, cache.get("GOOGLE", first, "en"))
        assertSame(deepL, cache.get("DEEPL", first, "en"))
        assertNull(cache.get("GOOGLE", second, "en"))
    }

    @Test
    fun `cache honors its configured lru capacity`() {
        val cache = TranslationCache(2)
        val result = TranslationProvider.TranslationResult("one", "ja")
        cache.put("GOOGLE", "one", "en", result)
        cache.put("GOOGLE", "two", "en", result)
        cache.get("GOOGLE", "one", "en")
        cache.put("GOOGLE", "three", "en", result)

        assertEquals(2, cache.size())
        assertNull(cache.get("GOOGLE", "two", "en"))
        assertSame(result, cache.get("GOOGLE", "one", "en"))
    }
}
