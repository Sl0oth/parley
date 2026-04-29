package slooth.parley.translation.providers

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class LibreTranslateProvider(
    private val baseUrl: String,
    private val apiKey: String = "",
    private val timeoutMs: Int = 5000
) : TranslationProvider {

    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(timeoutMs.toLong()))
        .build()
    private val gson = Gson()

    override suspend fun translate(text: String, targetLang: String, sourceLang: String): TranslationProvider.TranslationResult? {
        val body = JsonObject().apply {
            addProperty("q", text.take(500))
            addProperty("source", sourceLang)
            addProperty("target", targetLang)
            addProperty("format", "text")
            if (apiKey.isNotBlank()) addProperty("api_key", apiKey)
        }

        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create("${baseUrl.trimEnd('/')}/translate"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
                .timeout(Duration.ofMillis(timeoutMs.toLong()))
                .build()

            val response = client.send(request, HttpResponse.BodyHandlers.ofString())

            when (response.statusCode()) {
                200 -> {
                    val json = gson.fromJson(response.body(), JsonObject::class.java)
                    val translated = json.get("translatedText")?.asString ?: return null
                    val detectedLang = json.getAsJsonObject("detectedLanguage")
                        ?.get("language")?.asString ?: sourceLang
                    val confidence = json.getAsJsonObject("detectedLanguage")
                        ?.get("confidence")?.asFloat

                    TranslationProvider.TranslationResult(translated, detectedLang, confidence)
                }
                429 -> throw RateLimitException()
                else -> null
            }
        } catch (e: RateLimitException) { throw e }
        catch (e: Exception) { null }
    }

    class RateLimitException : Exception("Rate limited by LibreTranslate")
}
