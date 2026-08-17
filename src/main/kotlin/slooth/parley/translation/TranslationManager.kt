package slooth.parley.translation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import net.minecraft.client.Minecraft
import slooth.parley.config.ParleyConfig
import slooth.parley.translation.providers.DeepLProvider
import slooth.parley.translation.providers.GoogleProvider
import slooth.parley.translation.providers.LibreTranslateProvider
import slooth.parley.translation.providers.TranslationProvider
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object TranslationManager {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val cache = TranslationCache()

    @Volatile private var rateLimitedUntil = 0L
    private val pendingCount = AtomicInteger(0)
    private val inFlight = ConcurrentHashMap.newKeySet<RequestKey>()

    private data class RequestKey(val provider: String, val targetLanguage: String, val text: String)

    private fun getProvider(
        providerType: ParleyConfig.ProviderType,
        libreTranslateUrl: String,
        libreTranslateApiKey: String,
        deepLApiKey: String,
        googleApiKey: String,
        requestTimeoutMs: Int
    ): TranslationProvider = when (providerType) {
            ParleyConfig.ProviderType.LIBRE_TRANSLATE ->
                LibreTranslateProvider(libreTranslateUrl, libreTranslateApiKey, requestTimeoutMs)
            ParleyConfig.ProviderType.DEEPL ->
                DeepLProvider(deepLApiKey, requestTimeoutMs)
            ParleyConfig.ProviderType.GOOGLE ->
                GoogleProvider(googleApiKey, requestTimeoutMs)
        }

    private fun requestKey(provider: String, targetLanguage: String, text: String) =
        RequestKey(provider, targetLanguage.lowercase(), text)

    /**
     * Submit a background translation. Results are delivered on the client thread.
     * Duplicate messages share one request, and overload is dropped rather than freezing chat.
     */
    fun translate(
        rawText: String,
        onResult: (TranslationProvider.TranslationResult) -> Unit,
        onRateLimited: (() -> Unit)? = null,
        /** Called when the text should be shown without a translation. */
        onUntranslated: (() -> Unit)? = null
    ): Boolean {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.cleanForTranslation(rawText)
        if (cleanText.isEmpty() || cleanText.length > MAX_INPUT_LENGTH) return false

        val providerName = cfg.provider.name
        val targetLanguage = cfg.targetLanguage
        val skipSameLanguage = cfg.skipSameLanguage
        val queueSize = cfg.maxQueueSize
        val rateLimitCooldownMs = cfg.rateLimitCooldownMs
        val service = getProvider(
            cfg.provider, cfg.libreTranslateUrl, cfg.libreTranslateApiKey,
            cfg.deepLApiKey, cfg.googleApiKey, cfg.requestTimeoutMs
        )
        cache.setMaxSize(cfg.cacheSize)
        cache.get(providerName, cleanText, targetLanguage)?.let { cached ->
            if (shouldDisplay(cached, cleanText, targetLanguage, skipSameLanguage)) {
                Minecraft.getInstance().execute { onResult(cached) }
            } else {
                Minecraft.getInstance().execute { onUntranslated?.invoke() }
            }
            return true
        }

        if (System.currentTimeMillis() < rateLimitedUntil) {
            Minecraft.getInstance().execute {
                onRateLimited?.invoke()
                onUntranslated?.invoke()
            }
            return true
        }

        val key = requestKey(providerName, targetLanguage, cleanText)
        // Do not hide a duplicate chat message while another identical request is running.
        // The normal Minecraft message will remain visible for that edge case.
        if (!inFlight.add(key)) return false
        if (pendingCount.incrementAndGet() > queueSize) {
            pendingCount.decrementAndGet()
            inFlight.remove(key)
            return false
        }

        scope.launch {
            try {
                val result = service.translate(cleanText, targetLanguage)
                if (result != null) {
                    cache.put(providerName, cleanText, targetLanguage, result)
                    if (shouldDisplay(result, cleanText, targetLanguage, skipSameLanguage)) {
                        Minecraft.getInstance().execute { onResult(result) }
                    } else {
                        Minecraft.getInstance().execute { onUntranslated?.invoke() }
                    }
                } else {
                    Minecraft.getInstance().execute { onUntranslated?.invoke() }
                }
            } catch (_: TranslationProvider.RateLimitException) {
                rateLimitedUntil = System.currentTimeMillis() + rateLimitCooldownMs
                Minecraft.getInstance().execute {
                    onRateLimited?.invoke()
                    onUntranslated?.invoke()
                }
            } catch (_: Exception) {
                Minecraft.getInstance().execute { onUntranslated?.invoke() }
            } finally {
                pendingCount.decrementAndGet()
                inFlight.remove(key)
            }
        }
        return true
    }

    /** Translate explicitly requested text and always report success or failure. */
    fun forceTranslate(
        rawText: String,
        targetLanguage: String = ParleyConfig.instance.targetLanguage,
        onResult: (TranslationProvider.TranslationResult) -> Unit,
        onFailure: (() -> Unit)? = null
    ) {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.cleanForTranslation(rawText)
        if (cleanText.isEmpty() || cleanText.length > MAX_INPUT_LENGTH) {
            Minecraft.getInstance().execute { onFailure?.invoke() }
            return
        }

        val providerName = cfg.provider.name
        val rateLimitCooldownMs = cfg.rateLimitCooldownMs
        val service = getProvider(
            cfg.provider, cfg.libreTranslateUrl, cfg.libreTranslateApiKey,
            cfg.deepLApiKey, cfg.googleApiKey, cfg.requestTimeoutMs
        )
        cache.setMaxSize(cfg.cacheSize)
        cache.get(providerName, cleanText, targetLanguage)?.let { cached ->
            Minecraft.getInstance().execute { onResult(cached) }
            return
        }
        if (System.currentTimeMillis() < rateLimitedUntil) {
            Minecraft.getInstance().execute { onFailure?.invoke() }
            return
        }

        scope.launch {
            try {
                val result = service.translate(cleanText, targetLanguage)
                if (result == null) {
                    Minecraft.getInstance().execute { onFailure?.invoke() }
                } else {
                    cache.put(providerName, cleanText, targetLanguage, result)
                    Minecraft.getInstance().execute { onResult(result) }
                }
            } catch (_: TranslationProvider.RateLimitException) {
                rateLimitedUntil = System.currentTimeMillis() + rateLimitCooldownMs
                Minecraft.getInstance().execute { onFailure?.invoke() }
            } catch (_: Exception) {
                Minecraft.getInstance().execute { onFailure?.invoke() }
            }
        }
    }

    fun clearCache() = cache.clear()
    fun isRateLimited() = System.currentTimeMillis() < rateLimitedUntil

    private fun shouldDisplay(
        result: TranslationProvider.TranslationResult,
        originalText: String,
        targetLanguage: String,
        skipSameLanguage: Boolean
    ): Boolean {
        if (!skipSameLanguage) return true
        val unchanged = result.translatedText.trim().equals(originalText.trim(), ignoreCase = true)
        val sourceIsTarget = result.detectedSourceLang.equals(targetLanguage, ignoreCase = true)
        return !unchanged && !sourceIsTarget
    }

    fun configurationProblem(targetLanguage: String = ParleyConfig.instance.targetLanguage): String? {
        val cfg = ParleyConfig.instance
        return when (cfg.provider) {
            ParleyConfig.ProviderType.DEEPL ->
                if (cfg.deepLApiKey.isBlank()) "DeepL needs an API key. Add one in Mod Menu or switch to Google."
                else if (!DeepLProvider.supportsTargetLanguage(targetLanguage))
                    "DeepL cannot translate into ${targetLanguage.uppercase()}. Choose another language or switch to Google."
                else null
            else -> null
        }
    }

    private const val MAX_INPUT_LENGTH = 500
}
