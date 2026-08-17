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
 * Uses the official Google Cloud API when a key is configured, otherwise a compatibility endpoint.
 */
class GoogleProvider(
    private val apiKey: String = "",
    private val timeoutMs: Int = 5000
) : TranslationProvider {

    private val client = HTTP_CLIENT
    private val gson = Gson()

    override suspend fun translate(text: String, targetLang: String, sourceLang: String): TranslationProvider.TranslationResult? {
        val sl = if (sourceLang == "auto") "auto" else sourceLang
        val q = URLEncoder.encode(text, "UTF-8")
        val url = if (apiKey.isBlank()) {
            // Compatibility fallback for players who have not configured a Cloud key.
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=$targetLang&dt=t&q=$q"
        } else {
            "https://translation.googleapis.com/language/translate/v2" +
                "?key=${URLEncoder.encode(apiKey, "UTF-8")}" +
                (if (sl == "auto") "" else "&source=$sl") +
                "&target=$targetLang&format=text&q=$q"
        }

        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", "Mozilla/5.0")
                .GET()
                .timeout(Duration.ofMillis(timeoutMs.toLong()))
                .build()

            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() == 429) throw TranslationProvider.RateLimitException()
            if (response.statusCode() != 200) return null

            if (apiKey.isNotBlank()) {
                val root = gson.fromJson(response.body(), com.google.gson.JsonObject::class.java)
                val translation = root.getAsJsonObject("data")
                    ?.getAsJsonArray("translations")
                    ?.firstOrNull()
                    ?.asJsonObject ?: return null
                return TranslationProvider.TranslationResult(
                    translation.get("translatedText")?.asString ?: return null,
                    translation.get("detectedSourceLanguage")?.asString ?: sl
                )
            }

            // Unauthenticated compatibility response: [ [ ["translated","original",...], ... ], null, "detectedLang", ... ]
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
        } catch (e: TranslationProvider.RateLimitException) { throw e }
        catch (_: Exception) { null }
    }

    private companion object {
        val HTTP_CLIENT: HttpClient = HttpClient.newBuilder().build()
    }
}
