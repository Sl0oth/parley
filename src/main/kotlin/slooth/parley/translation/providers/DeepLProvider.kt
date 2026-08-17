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

    private val client = HTTP_CLIENT
    private val gson = Gson()

    override suspend fun translate(text: String, targetLang: String, sourceLang: String): TranslationProvider.TranslationResult? {
        val deepLTarget = targetCode(targetLang) ?: return null
        // DeepL uses provider-specific uppercase codes; omit source_lang for auto-detect.
        val params = buildString {
            append("text=${java.net.URLEncoder.encode(text, "UTF-8")}")
            append("&target_lang=$deepLTarget")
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
            if (response.statusCode() == 429) throw TranslationProvider.RateLimitException()
            if (response.statusCode() != 200) return null

            val json = gson.fromJson(response.body(), JsonObject::class.java)
            val translationObj = json.getAsJsonArray("translations")?.get(0)?.asJsonObject ?: return null
            val translated = translationObj.get("text")?.asString ?: return null
            val detected = translationObj.get("detected_source_language")?.asString?.lowercase() ?: "?"

            TranslationProvider.TranslationResult(translated, detected)
        } catch (e: TranslationProvider.RateLimitException) { throw e }
        catch (_: Exception) { null }
    }

    companion object {
        val HTTP_CLIENT: HttpClient = HttpClient.newBuilder().build()

        val TARGET_CODES = mapOf(
            "ar" to "AR", "bg" to "BG", "cs" to "CS", "da" to "DA", "de" to "DE",
            "el" to "EL", "en" to "EN-US", "es" to "ES", "et" to "ET", "fi" to "FI",
            "fr" to "FR", "hu" to "HU", "id" to "ID", "it" to "IT", "ja" to "JA",
            "ko" to "KO", "lt" to "LT", "lv" to "LV", "nl" to "NL", "no" to "NB",
            "pl" to "PL", "pt" to "PT-PT", "ro" to "RO", "ru" to "RU", "sk" to "SK",
            "sl" to "SL", "sv" to "SV", "tr" to "TR", "uk" to "UK", "zh" to "ZH-HANS",
            "zh-tw" to "ZH-HANT"
        )

        fun supportsTargetLanguage(code: String) = code.lowercase() in TARGET_CODES
    }

    private fun targetCode(code: String) = TARGET_CODES[code.lowercase()]
}
