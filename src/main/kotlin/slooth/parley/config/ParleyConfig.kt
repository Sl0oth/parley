package slooth.parley.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import slooth.parley.translation.Languages
import java.io.File
import java.net.URI

data class ParleyConfig(
    var enabled: Boolean = true,
    var targetLanguage: String = "en",
    var provider: ProviderType = ProviderType.GOOGLE,
    var libreTranslateUrl: String = "https://libretranslate.com",
    var libreTranslateApiKey: String = "",
    var deepLApiKey: String = "",
    var googleApiKey: String = "",

    // Display
    var indicatorStyle: IndicatorStyle = IndicatorStyle.GLOBE_EMOJI,
    var showConfidence: Boolean = false,
    var translationColor: String = "§b",
    var indicatorColor: String = "§8",

    // Behavior
    var translatePlayerChat: Boolean = true,
    var translateSystemMessages: Boolean = false,
    var outgoingTranslatePrefix: String = ">",
    /** Blank means use [targetLanguage], preserving the simple one-language default. */
    var outgoingTargetLanguage: String = "",
    var minMessageLength: Int = 4,
    var skipSameLanguage: Boolean = true,
    var useHeuristicPrefilter: Boolean = true,

    // Per-server
    var enabledOnAllServers: Boolean = true,
    var enabledServers: MutableList<String> = mutableListOf(),
    var disabledServers: MutableList<String> = mutableListOf(),

    // Advanced
    var cacheSize: Int = 200,
    var requestTimeoutMs: Int = 5000,
    var maxQueueSize: Int = 15,
    var rateLimitCooldownMs: Long = 10_000L
) {
    enum class ProviderType { LIBRE_TRANSLATE, DEEPL, GOOGLE }
    enum class IndicatorStyle {
        GLOBE_EMOJI,
        BRACKET,
        MINIMAL
    }

    companion object {
        private const val MAX_PREFIX_LENGTH = 8
        val GSON: Gson = GsonBuilder().setPrettyPrinting().create()
        private val configFile: File get() = FabricLoader.getInstance()
            .configDir.resolve("parley.json").toFile()

        var instance: ParleyConfig = ParleyConfig()
            private set

        fun load() {
            instance = if (configFile.exists()) {
                try { GSON.fromJson(configFile.readText(), ParleyConfig::class.java) ?: ParleyConfig() }
                catch (e: Exception) { ParleyConfig() }
            } else { ParleyConfig() }
            instance.normalize()
        }

        fun save() {
            instance.normalize()
            configFile.parentFile?.mkdirs()
            configFile.writeText(GSON.toJson(instance))
        }
    }

    private fun normalize() {
        targetLanguage = Languages.canonicalCode(targetLanguage) ?: "en"
        outgoingTargetLanguage = outgoingTargetLanguage.takeIf { it.isNotBlank() }
            ?.let { Languages.canonicalCode(it) } ?: ""
        libreTranslateUrl = normalizedHttpUrl(libreTranslateUrl) ?: "https://libretranslate.com"
        minMessageLength = minMessageLength.coerceIn(1, 500)
        cacheSize = cacheSize.coerceIn(1, 10_000)
        requestTimeoutMs = requestTimeoutMs.coerceIn(1_000, 60_000)
        maxQueueSize = maxQueueSize.coerceIn(1, 100)
        rateLimitCooldownMs = rateLimitCooldownMs.coerceIn(1_000L, 300_000L)
        outgoingTranslatePrefix = outgoingTranslatePrefix.trim().take(MAX_PREFIX_LENGTH)
            .takeUnless { it.startsWith("/") } ?: ""
        translationColor = validLegacyColor(translationColor, "§b")
        indicatorColor = validLegacyColor(indicatorColor, "§8")
        enabledServers = enabledServers.cleanServerEntries()
        disabledServers = disabledServers.cleanServerEntries()
    }

    private fun List<String>.cleanServerEntries() =
        asSequence().map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().toMutableList()

    private fun validLegacyColor(value: String, default: String): String {
        val trimmed = value.trim().lowercase()
        return if (trimmed.matches(Regex("§[0-9a-f]"))) trimmed else default
    }

    private fun normalizedHttpUrl(value: String): String? = try {
        val url = value.trim().trimEnd('/')
        val uri = URI(url)
        if ((uri.scheme.equals("https", true) || uri.scheme.equals("http", true)) && !uri.host.isNullOrBlank()) url else null
    } catch (_: Exception) {
        null
    }
}
