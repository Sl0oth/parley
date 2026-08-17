package slooth.parley.translation.providers

interface TranslationProvider {
    /**
     * Translate [text] into [targetLang].
     * [sourceLang] defaults to "auto" for auto-detection.
     * Returns null on failure (network error, rate limit, etc.)
     */
    suspend fun translate(text: String, targetLang: String, sourceLang: String = "auto"): TranslationResult?

    data class TranslationResult(
        val translatedText: String,
        val detectedSourceLang: String,
        val confidence: Float? = null
    )

    /** The remote service asked us to slow down. */
    class RateLimitException(message: String = "Translation provider rate limited the request") : Exception(message)
}
