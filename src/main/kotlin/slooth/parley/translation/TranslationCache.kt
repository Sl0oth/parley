package slooth.parley.translation

import slooth.parley.translation.providers.TranslationProvider
class TranslationCache(maxSize: Int = 200) {

    private data class CacheKey(
        val provider: String,
        val targetLanguage: String,
        val text: String
    )

    private var maxSize = maxSize.coerceIn(MIN_SIZE, MAX_SIZE)
    private val cache = object : LinkedHashMap<CacheKey, TranslationProvider.TranslationResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<CacheKey, TranslationProvider.TranslationResult>) =
            size > this@TranslationCache.maxSize
    }

    @Synchronized
    fun get(provider: String, text: String, targetLang: String): TranslationProvider.TranslationResult? =
        cache[CacheKey(provider, targetLang.lowercase(), text)]

    @Synchronized
    fun put(provider: String, text: String, targetLang: String, result: TranslationProvider.TranslationResult) {
        cache[CacheKey(provider, targetLang.lowercase(), text)] = result
    }

    @Synchronized
    fun setMaxSize(value: Int) {
        maxSize = value.coerceIn(MIN_SIZE, MAX_SIZE)
        while (cache.size > maxSize) cache.entries.iterator().run { next(); remove() }
    }

    @Synchronized fun clear() = cache.clear()
    @Synchronized fun size() = cache.size

    private companion object {
        const val MIN_SIZE = 1
        const val MAX_SIZE = 10_000
    }
}
