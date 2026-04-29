package slooth.parley.translation

import slooth.parley.translation.providers.TranslationProvider
import java.util.Collections

class TranslationCache(private val maxSize: Int = 200) {

    private val cache: MutableMap<String, TranslationProvider.TranslationResult> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, TranslationProvider.TranslationResult>(16, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: Map.Entry<String, TranslationProvider.TranslationResult>
                ) = size > maxSize
            }
        )

    fun get(text: String, targetLang: String): TranslationProvider.TranslationResult? =
        cache["$targetLang:${text.take(100)}"]

    fun put(text: String, targetLang: String, result: TranslationProvider.TranslationResult) {
        cache["$targetLang:${text.take(100)}"] = result
    }

    fun clear() = cache.clear()
    fun size() = cache.size
}
