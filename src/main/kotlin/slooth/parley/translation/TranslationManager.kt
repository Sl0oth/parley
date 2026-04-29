package slooth.parley.translation

import slooth.parley.config.ParleyConfig
import slooth.parley.translation.providers.DeepLProvider
import slooth.parley.translation.providers.GoogleProvider
import slooth.parley.translation.providers.LibreTranslateProvider
import slooth.parley.translation.providers.TranslationProvider
import kotlinx.coroutines.*
import net.minecraft.client.Minecraft

object TranslationManager {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val cache = TranslationCache()

    private var rateLimitedUntil: Long = 0L
    private var pendingCount = 0

    private fun getProvider(): TranslationProvider {
        val cfg = ParleyConfig.instance
        return when (cfg.provider) {
            ParleyConfig.ProviderType.LIBRE_TRANSLATE ->
                LibreTranslateProvider(cfg.libreTranslateUrl, cfg.libreTranslateApiKey, cfg.requestTimeoutMs)
            ParleyConfig.ProviderType.DEEPL ->
                DeepLProvider(cfg.deepLApiKey, cfg.requestTimeoutMs)
            ParleyConfig.ProviderType.GOOGLE ->
                GoogleProvider(cfg.requestTimeoutMs)
        }
    }

    /**
     * Submit a translation request. Calls [onResult] on the main thread when done.
     * Silently drops if queue is full or rate-limited.
     */
    fun translate(
        rawText: String,
        onResult: (TranslationProvider.TranslationResult) -> Unit,
        onRateLimited: (() -> Unit)? = null
    ) {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.stripMinecraftFormatting(rawText)

        val cached = cache.get(cleanText, cfg.targetLanguage)
        if (cached != null) {
            Minecraft.getInstance().execute { onResult(cached) }
            return
        }

        if (System.currentTimeMillis() < rateLimitedUntil) return

        if (pendingCount >= cfg.maxQueueSize) return

        pendingCount++
        scope.launch {
            try {
                val result = getProvider().translate(cleanText, cfg.targetLanguage)
                if (result != null) {
                    val isSame = result.translatedText.trim().equals(cleanText.trim(), ignoreCase = true)
                    val isTargetLang = result.detectedSourceLang.lowercase() == cfg.targetLanguage.lowercase()

                    if (!isSame && !isTargetLang) {
                        cache.put(cleanText, cfg.targetLanguage, result)
                        Minecraft.getInstance().execute { onResult(result) }
                    }
                }
            } catch (e: LibreTranslateProvider.RateLimitException) {
                rateLimitedUntil = System.currentTimeMillis() + cfg.rateLimitCooldownMs
                Minecraft.getInstance().execute { onRateLimited?.invoke() }
            } catch (_: Exception) {
                // Silently fail
            } finally {
                pendingCount--
            }
        }
    }

    /**
     * Translate unconditionally — used for the /parley translate command.
     * Skips heuristic short-circuits and always reports a result or failure.
     */
    fun forceTranslate(
        rawText: String,
        onResult: (TranslationProvider.TranslationResult) -> Unit,
        onFailure: (() -> Unit)? = null
    ) {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.stripMinecraftFormatting(rawText)

        val cached = cache.get(cleanText, cfg.targetLanguage)
        if (cached != null) {
            Minecraft.getInstance().execute { onResult(cached) }
            return
        }

        scope.launch {
            try {
                val result = getProvider().translate(cleanText, cfg.targetLanguage)
                if (result != null) {
                    cache.put(cleanText, cfg.targetLanguage, result)
                    Minecraft.getInstance().execute { onResult(result) }
                } else {
                    Minecraft.getInstance().execute { onFailure?.invoke() }
                }
            } catch (_: Exception) {
                Minecraft.getInstance().execute { onFailure?.invoke() }
            }
        }
    }

    fun clearCache() = cache.clear()
    fun isRateLimited() = System.currentTimeMillis() < rateLimitedUntil
}
