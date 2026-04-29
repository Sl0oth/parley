package slooth.parley.translation.providers

import com.google.gson.Gson
import com.google.gson.JsonArray
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Uses Google Translate's public endpoint — no API key required.
 * Same backend powering translate.google.com.
 */
class GoogleProvider(
    private val timeoutMs: Int = 5000
) : TranslationProvider {

    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(timeoutMs.toLong()))
        .build()
    private val gson = Gson()

    override suspend fun translate(text: String, targetLang: String, sourceLang: String): TranslationProvider.TranslationResult? {
        val sl = if (sourceLang == "auto") "auto" else sourceLang
        val q = URLEncoder.encode(text.take(500), "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single" +
                "?client=gtx&sl=$sl&tl=$targetLang&dt=t&q=$q"

        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "Mozilla/5.0")
                .GET()
                .timeout(Duration.ofMillis(timeoutMs.toLong()))
                .build()

            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) return null

            // Response: [ [ ["translated","original",...], ... ], null, "detectedLang", ... ]
            val root = gson.fromJson(response.body(), JsonArray::class.java)

            val segments = root.get(0).asJsonArray
            val translated = buildString {
                for (seg in segments) {
                    val piece = seg.asJsonArray.get(0)
                    if (!piece.isJsonNull) append(piece.asString)
                }
            }.trim()

            if (translated.isEmpty()) return null

            val detectedLang = root.get(2)?.let {
                if (it.isJsonNull) sl else it.asString
            } ?: sl

            TranslationProvider.TranslationResult(translated, detectedLang)
        } catch (e: Exception) { null }
    }
}
