package slooth.parley.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import java.io.File

data class ParleyConfig(
    var enabled: Boolean = true,
    var targetLanguage: String = "en",
    var provider: ProviderType = ProviderType.GOOGLE,
    var libreTranslateUrl: String = "https://libretranslate.com",
    var libreTranslateApiKey: String = "",
    var deepLApiKey: String = "",
    var googleApiKey: String = "",

    // Display
    var showOriginal: Boolean = true,
    var originalStyle: OriginalStyle = OriginalStyle.INLINE,
    var indicatorStyle: IndicatorStyle = IndicatorStyle.GLOBE_EMOJI,
    var showConfidence: Boolean = false,
    var translationColor: String = "§b",
    var indicatorColor: String = "§8",

    // Behavior
    var translatePlayerChat: Boolean = true,
    var translateSystemMessages: Boolean = false,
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
    enum class OriginalStyle {
        INLINE,
        APPEND,
        REPLACE
    }
    enum class IndicatorStyle {
        GLOBE_EMOJI,
        BRACKET,
        MINIMAL
    }

    companion object {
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
        }

        fun save() {
            configFile.parentFile?.mkdirs()
            configFile.writeText(GSON.toJson(instance))
        }
    }
}
