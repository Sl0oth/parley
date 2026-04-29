package slooth.parley.translation.providers

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class DeepLProvider(
    private val apiKey: String,
    private val timeoutMs: Int = 5000
) : TranslationProvider {

    // DeepL free keys end in ":fx", paid use api.deepl.com
    private val baseUrl = if (apiKey.endsWith(":fx"))
        "https://api-free.deepl.com/v2"
    else
        "https://api.deepl.com/v2"

    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(timeoutMs.toLong()))
        .build()
    private val gson = Gson()

    override suspend fun translate(text: String, targetLang: String, sourceLang: String): TranslationProvider.TranslationResult? {
        // DeepL uses uppercase lang codes; omit source_lang for auto-detect
        val params = buildString {
            append("text=${java.net.URLEncoder.encode(text.take(500), "UTF-8")}")
            append("&target_lang=${targetLang.uppercase()}")
        }

        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create("$baseUrl/translate"))
                .header("Authorization", "DeepL-Auth-Key $apiKey")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(params))
                .timeout(Duration.ofMillis(timeoutMs.toLong()))
                .build()

            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) return null

            val json = gson.fromJson(response.body(), JsonObject::class.java)
            val translationObj = json.getAsJsonArray("translations")?.get(0)?.asJsonObject ?: return null
            val translated = translationObj.get("text")?.asString ?: return null
            val detected = translationObj.get("detected_source_language")?.asString?.lowercase() ?: "?"

            TranslationProvider.TranslationResult(translated, detected)
        } catch (e: Exception) { null }
    }
}
