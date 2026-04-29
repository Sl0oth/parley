# Parley — Minecraft Chat Translator Mod
## Full One-Shot Coding Plan for Claude Code

---

## Overview

**Mod Name:** Parley  
**Mod ID:** `parley`  
**Author:** Slooth  
**Description:** Real-time chat translation that detects foreign-language messages and shows the translation inline, keeping the original visible.  
**Platform:** Fabric, Minecraft 1.21.1, Kotlin  
**Environment:** Client-side only  

### What makes Parley different from existing mods
- **Dual-line inline display** — original message stays untouched, translated line appears directly below it with a colored indicator badge. No replacement, no popup overlay.
- **Per-player memory** — right-click a player name in chat to toggle auto-translate for that specific player forever.
- **Source language badge** — shows `[🌐 JA]` so you always know what language was detected.
- **Smart skip heuristic** — runs Unicode block analysis before making any API call to avoid wasting requests on already-English messages.
- **LibreTranslate default** — free, no API key required on public instances. DeepL and Google as optional providers.
- **Translation confidence** — optionally show LibreTranslate's confidence score beside the indicator.

---

## Gradle Setup

### `gradle.properties`
```properties
org.gradle.jvmargs=-Xmx1G
minecraft_version=1.21.1
yarn_mappings=1.21.1+build.3
loader_version=0.16.9
fabric_version=0.104.0+1.21.1
mod_version=1.0.0
maven_group=dev.slooth
archives_base_name=parley
cloth_config_version=15.0.127
mod_menu_version=11.0.3
kotlin_version=2.0.0
fabric_kotlin_version=1.12.0+kotlin.2.0.0
```

### `build.gradle.kts` — key dependencies
```kotlin
dependencies {
    minecraft("com.mojang:minecraft:${project.extra["minecraft_version"]}")
    mappings("net.fabricmc:yarn:${project.extra["yarn_mappings"]}:v2")
    modImplementation("net.fabricmc:fabric-loader:${project.extra["loader_version"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${project.extra["fabric_version"]}")
    modImplementation("net.fabricmc:fabric-language-kotlin:${project.extra["fabric_kotlin_version"]}")
    modImplementation("me.shedaniel.cloth:cloth-config-fabric:${project.extra["cloth_config_version"]}")
    modCompileOnly("com.terraformersmc:modmenu:${project.extra["mod_menu_version"]}")
    // Gson is bundled with Minecraft — no extra dep needed
}
```

---

## Complete File Structure

```
src/
├── main/
│   ├── kotlin/dev/slooth/parley/
│   │   ├── ParleyClient.kt                  # Client entrypoint — registers events, keybinds, tick
│   │   ├── config/
│   │   │   ├── ParleyConfig.kt              # Config data class + load/save (Gson → config/parley.json)
│   │   │   └── ParleyModMenu.kt             # ModMenu integration — builds Cloth Config screen
│   │   ├── translation/
│   │   │   ├── TranslationManager.kt        # Singleton — async translation, queue, rate limit handling
│   │   │   ├── TranslationCache.kt          # LRU cache (LinkedHashMap, thread-safe)
│   │   │   ├── LanguageUtil.kt              # Unicode block heuristics — fast pre-API skip logic
│   │   │   └── providers/
│   │   │       ├── TranslationProvider.kt   # Interface + TranslationResult data class
│   │   │       ├── LibreTranslateProvider.kt
│   │   │       ├── DeepLProvider.kt
│   │   │       └── GoogleProvider.kt
│   │   ├── chat/
│   │   │   ├── ChatTranslationHandler.kt    # Fabric event hooks — intercepts incoming messages
│   │   │   ├── PlayerTranslateMemory.kt     # Per-player force-translate / ignore map (persisted)
│   │   │   └── TranslationRenderer.kt       # Formats and injects translated line into ChatHud
│   │   └── mixin/
│   │       └── (no mixins required for v1.0 — use Fabric events only)
│   └── resources/
│       ├── fabric.mod.json
│       ├── parley.mixins.json               # Empty mixin list for now
│       └── assets/parley/lang/en_us.json    # All translatable strings
```

---

## `fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "parley",
  "version": "${version}",
  "name": "Parley",
  "description": "Real-time chat translation. Detects and translates foreign messages inline, keeping the original visible.",
  "authors": ["Slooth"],
  "contact": {
    "homepage": "https://modrinth.com/mod/parley",
    "issues": "https://github.com/slooth/parley/issues"
  },
  "license": "MIT",
  "icon": "assets/parley/icon.png",
  "environment": "client",
  "entrypoints": {
    "client": ["dev.slooth.parley.ParleyClient"],
    "modmenu": ["dev.slooth.parley.config.ParleyModMenu"]
  },
  "mixins": [],
  "depends": {
    "fabricloader": ">=0.16.9",
    "minecraft": "~1.21.1",
    "java": ">=21",
    "fabric-language-kotlin": "*",
    "fabric": "*"
  },
  "suggests": {
    "modmenu": "*",
    "cloth-config": "*"
  }
}
```

---

## Component Specs

---

### `ParleyConfig.kt`

Data class. Saved as JSON to `config/parley.json`. Load/save via Gson. Expose as a companion object singleton (`ParleyConfig.instance`). Call `load()` in `ParleyClient.onInitializeClient()`.

```kotlin
package dev.slooth.parley.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import java.io.File

data class ParleyConfig(
    var enabled: Boolean = true,
    var targetLanguage: String = "en",
    var provider: ProviderType = ProviderType.LIBRE_TRANSLATE,
    var libreTranslateUrl: String = "https://libretranslate.com",
    var libreTranslateApiKey: String = "",
    var deepLApiKey: String = "",
    var googleApiKey: String = "",

    // Display
    var showOriginal: Boolean = true,
    var originalStyle: OriginalStyle = OriginalStyle.INLINE,
    var indicatorStyle: IndicatorStyle = IndicatorStyle.GLOBE_EMOJI,
    var showConfidence: Boolean = false,
    var translationColor: String = "§b",   // aqua — the color for the translated text line
    var indicatorColor: String = "§8",     // dark gray for the bracket

    // Behavior
    var translatePlayerChat: Boolean = true,
    var translateSystemMessages: Boolean = false,
    var minMessageLength: Int = 4,
    var skipSameLanguage: Boolean = true,
    var useHeuristicPrefilter: Boolean = true,

    // Per-server
    var enabledOnAllServers: Boolean = true,
    var enabledServers: MutableList<String> = mutableListOf(),  // if enabledOnAllServers=false, whitelist
    var disabledServers: MutableList<String> = mutableListOf(), // always-off blacklist

    // Advanced
    var cacheSize: Int = 200,
    var requestTimeoutMs: Int = 5000,
    var maxQueueSize: Int = 15,
    var rateLimitCooldownMs: Long = 10_000L
) {
    enum class ProviderType { LIBRE_TRANSLATE, DEEPL, GOOGLE }
    enum class OriginalStyle {
        INLINE,        // Original line stays, translation added as second line below
        APPEND,        // Single line: original + (translation) in gray at end
        REPLACE        // Replace original with translation (§8original§r appended in gray)
    }
    enum class IndicatorStyle {
        GLOBE_EMOJI,   // [🌐 JA]
        BRACKET,       // [JA→EN]
        MINIMAL        // (JA)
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
```

---

### `TranslationProvider.kt` (interface)

```kotlin
package dev.slooth.parley.translation.providers

interface TranslationProvider {
    /**
     * Translate [text] into [targetLang].
     * [sourceLang] defaults to "auto" for auto-detection.
     * Returns null on failure (network error, rate limit, etc.)
     */
    suspend fun translate(text: String, targetLang: String, sourceLang: String = "auto"): TranslationResult?

    data class TranslationResult(
        val translatedText: String,
        val detectedSourceLang: String,   // e.g. "ja", "zh", "es"
        val confidence: Float? = null     // 0.0–1.0 if provider returns it
    )
}
```

---

### `LibreTranslateProvider.kt`

Uses `java.net.http.HttpClient` (no extra dependency). POST to `{baseUrl}/translate`.

```kotlin
package dev.slooth.parley.translation.providers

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
```

---

### `DeepLProvider.kt`

```kotlin
package dev.slooth.parley.translation.providers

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
        // DeepL uses uppercase lang codes, no "auto" — omit source_lang for auto-detect
        val params = buildString {
            append("text=${java.net.URLEncoder.encode(text.take(500), "UTF-8")}")
            append("&target_lang=${targetLang.uppercase()}")
            // Omit source_lang to let DeepL auto-detect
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
```

---

### `GoogleProvider.kt`

```kotlin
package dev.slooth.parley.translation.providers

import com.google.gson.Gson
import com.google.gson.JsonObject
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class GoogleProvider(
    private val apiKey: String,
    private val timeoutMs: Int = 5000
) : TranslationProvider {

    private val client = HttpClient.newBuilder().build()
    private val gson = Gson()

    override suspend fun translate(text: String, targetLang: String, sourceLang: String): TranslationProvider.TranslationResult? {
        val body = JsonObject().apply {
            addProperty("q", text.take(500))
            addProperty("target", targetLang)
            addProperty("format", "text")
            if (sourceLang != "auto") addProperty("source", sourceLang)
        }

        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create("https://translation.googleapis.com/language/translate/v2?key=$apiKey"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
                .timeout(Duration.ofMillis(timeoutMs.toLong()))
                .build()

            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) return null

            val json = gson.fromJson(response.body(), JsonObject::class.java)
            val translationObj = json.getAsJsonObject("data")
                ?.getAsJsonArray("translations")?.get(0)?.asJsonObject ?: return null
            val translated = translationObj.get("translatedText")?.asString ?: return null
            val detected = translationObj.get("detectedSourceLanguage")?.asString?.lowercase() ?: "?"

            TranslationProvider.TranslationResult(translated, detected)
        } catch (e: Exception) { null }
    }
}
```

---

### `TranslationCache.kt`

```kotlin
package dev.slooth.parley.translation

import dev.slooth.parley.translation.providers.TranslationProvider
import java.util.Collections

class TranslationCache(private val maxSize: Int = 200) {

    private val cache: MutableMap<String, TranslationProvider.TranslationResult> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, TranslationProvider.TranslationResult>(16, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: Map.Entry<String, TranslationProvider.TranslationResult>
                ) = size > maxSize
            }
        )

    fun get(text: String, targetLang: String): TranslationProvider.TranslationResult? =
        cache["$targetLang:${text.take(100)}"]

    fun put(text: String, targetLang: String, result: TranslationProvider.TranslationResult) {
        cache["$targetLang:${text.take(100)}"] = result
    }

    fun clear() = cache.clear()
    fun size() = cache.size
}
```

---

### `LanguageUtil.kt`

Fast heuristic — runs before any API call to skip obviously-unnecessary translations.

```kotlin
package dev.slooth.parley.translation

object LanguageUtil {

    // Returns true if text is very likely already in a Latin-script language
    // (i.e., safe to skip if target is English/French/Spanish/etc.)
    fun isLikelyLatin(text: String): Boolean {
        if (text.isBlank()) return true
        val stripped = stripMinecraftFormatting(text).trim()
        if (stripped.isEmpty()) return true
        val latinCount = stripped.count { c ->
            Character.UnicodeBlock.of(c).let { block ->
                block == Character.UnicodeBlock.BASIC_LATIN ||
                block == Character.UnicodeBlock.LATIN_1_SUPPLEMENT ||
                block == Character.UnicodeBlock.LATIN_EXTENDED_A ||
                block == Character.UnicodeBlock.LATIN_EXTENDED_B
            }
        }
        return (latinCount.toFloat() / stripped.length) > 0.80f
    }

    // Returns true if text definitely has CJK, Cyrillic, Arabic, etc.
    fun hasNonLatinScript(text: String): Boolean {
        return text.any { c ->
            val block = Character.UnicodeBlock.of(c)
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B ||
            block == Character.UnicodeBlock.HIRAGANA ||
            block == Character.UnicodeBlock.KATAKANA ||
            block == Character.UnicodeBlock.HANGUL_SYLLABLES ||
            block == Character.UnicodeBlock.CYRILLIC ||
            block == Character.UnicodeBlock.ARABIC ||
            block == Character.UnicodeBlock.THAI ||
            block == Character.UnicodeBlock.GREEK
        }
    }

    // Strip §-codes before sending to translation API
    fun stripMinecraftFormatting(text: String): String =
        text.replace(Regex("§[0-9a-fk-or]"), "")

    // Returns detected script category as a hint (for logging/debug)
    fun getScriptHint(text: String): String {
        return when {
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS } -> "CJK"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.HIRAGANA } -> "JA"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.KATAKANA } -> "JA"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.HANGUL_SYLLABLES } -> "KO"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.CYRILLIC } -> "CYRILLIC"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.ARABIC } -> "ARABIC"
            else -> "LATIN"
        }
    }
}
```

---

### `TranslationManager.kt`

Singleton. Manages provider selection, async queue, rate limiting, cache.

```kotlin
package dev.slooth.parley.translation

import dev.slooth.parley.config.ParleyConfig
import dev.slooth.parley.translation.providers.*
import kotlinx.coroutines.*
import net.minecraft.client.MinecraftClient

object TranslationManager {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val cache = TranslationCache()

    // Rate limit state
    private var rateLimitedUntil: Long = 0L

    // Pending queue counter
    private var pendingCount = 0

    private fun getProvider(): TranslationProvider {
        val cfg = ParleyConfig.instance
        return when (cfg.provider) {
            ParleyConfig.ProviderType.LIBRE_TRANSLATE ->
                LibreTranslateProvider(cfg.libreTranslateUrl, cfg.libreTranslateApiKey, cfg.requestTimeoutMs)
            ParleyConfig.ProviderType.DEEPL ->
                DeepLProvider(cfg.deepLApiKey, cfg.requestTimeoutMs)
            ParleyConfig.ProviderType.GOOGLE ->
                GoogleProvider(cfg.googleApiKey, cfg.requestTimeoutMs)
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

        // Check cache first
        val cached = cache.get(cleanText, cfg.targetLanguage)
        if (cached != null) {
            MinecraftClient.getInstance().execute { onResult(cached) }
            return
        }

        // Drop if rate-limited
        if (System.currentTimeMillis() < rateLimitedUntil) {
            return
        }

        // Drop if queue full
        if (pendingCount >= cfg.maxQueueSize) return

        pendingCount++
        scope.launch {
            try {
                val result = getProvider().translate(cleanText, cfg.targetLanguage)
                if (result != null) {
                    // Skip if translation is essentially the same as input (already correct language)
                    val isSame = result.translatedText.trim().equals(cleanText.trim(), ignoreCase = true)
                    val isTargetLang = result.detectedSourceLang.lowercase() == cfg.targetLanguage.lowercase()

                    if (!isSame && !isTargetLang) {
                        cache.put(cleanText, cfg.targetLanguage, result)
                        MinecraftClient.getInstance().execute { onResult(result) }
                    }
                }
            } catch (e: LibreTranslateProvider.RateLimitException) {
                rateLimitedUntil = System.currentTimeMillis() + cfg.rateLimitCooldownMs
                MinecraftClient.getInstance().execute { onRateLimited?.invoke() }
            } catch (_: Exception) {
                // Silently fail — don't spam errors
            } finally {
                pendingCount--
            }
        }
    }

    fun clearCache() = cache.clear()
    fun isRateLimited() = System.currentTimeMillis() < rateLimitedUntil
}
```

---

### `PlayerTranslateMemory.kt`

Remembers per-player overrides. Persisted to `config/parley-players.json`.

```kotlin
package dev.slooth.parley.chat

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import net.fabricmc.loader.api.FabricLoader
import java.io.File

object PlayerTranslateMemory {

    enum class PlayerOverride { ALWAYS, NEVER, DEFAULT }

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val file: File get() = FabricLoader.getInstance()
        .configDir.resolve("parley-players.json").toFile()

    // Map of playerName -> override
    private val overrides: MutableMap<String, PlayerOverride> = mutableMapOf()

    fun load() {
        if (!file.exists()) return
        try {
            val type = object : TypeToken<Map<String, String>>() {}.type
            val raw: Map<String, String> = gson.fromJson(file.readText(), type) ?: return
            overrides.clear()
            raw.forEach { (k, v) ->
                try { overrides[k] = PlayerOverride.valueOf(v) } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    fun save() {
        file.parentFile?.mkdirs()
        file.writeText(gson.toJson(overrides.mapValues { it.value.name }))
    }

    fun getOverride(playerName: String): PlayerOverride =
        overrides[playerName] ?: PlayerOverride.DEFAULT

    fun setOverride(playerName: String, override: PlayerOverride) {
        if (override == PlayerOverride.DEFAULT) overrides.remove(playerName)
        else overrides[playerName] = override
        save()
    }

    fun cycle(playerName: String) {
        val current = getOverride(playerName)
        val next = when (current) {
            PlayerOverride.DEFAULT -> PlayerOverride.ALWAYS
            PlayerOverride.ALWAYS -> PlayerOverride.NEVER
            PlayerOverride.NEVER -> PlayerOverride.DEFAULT
        }
        setOverride(playerName, next)
    }
}
```

---

### `TranslationRenderer.kt`

Formats and injects the translated line into ChatHud.

```kotlin
package dev.slooth.parley.chat

import dev.slooth.parley.config.ParleyConfig
import dev.slooth.parley.translation.providers.TranslationProvider
import net.minecraft.client.MinecraftClient
import net.minecraft.text.Text

object TranslationRenderer {

    /**
     * Injects a formatted translation line into the chat HUD.
     * This appears as a second line directly below the original message.
     */
    fun injectTranslation(result: TranslationProvider.TranslationResult) {
        val cfg = ParleyConfig.instance
        val sourceLang = result.detectedSourceLang.uppercase()
        val targetLang = cfg.targetLanguage.uppercase()

        val indicator = buildIndicator(sourceLang, targetLang, result.confidence, cfg)
        val translatedLine = when (cfg.originalStyle) {
            ParleyConfig.OriginalStyle.INLINE -> {
                // Two-line mode: translated line goes below original
                "  $indicator ${cfg.translationColor}${result.translatedText}"
            }
            ParleyConfig.OriginalStyle.APPEND -> {
                // This branch is handled differently — see ChatTranslationHandler
                "  $indicator ${cfg.translationColor}${result.translatedText}"
            }
            ParleyConfig.OriginalStyle.REPLACE -> {
                // This branch is handled differently — see ChatTranslationHandler
                "$indicator ${cfg.translationColor}${result.translatedText}"
            }
        }

        val text = Text.literal(translatedLine)
        MinecraftClient.getInstance().inGameHud.chatHud.addMessage(text)
    }

    private fun buildIndicator(
        sourceLang: String,
        targetLang: String,
        confidence: Float?,
        cfg: ParleyConfig
    ): String {
        val ic = cfg.indicatorColor  // e.g. §8
        val confidenceSuffix = if (cfg.showConfidence && confidence != null)
            " §7${(confidence * 100).toInt()}%"
        else ""

        return when (cfg.indicatorStyle) {
            ParleyConfig.IndicatorStyle.GLOBE_EMOJI ->
                "${ic}[§b🌐 $sourceLang$ic]§r$confidenceSuffix"
            ParleyConfig.IndicatorStyle.BRACKET ->
                "${ic}[§b$sourceLang→$targetLang$ic]§r$confidenceSuffix"
            ParleyConfig.IndicatorStyle.MINIMAL ->
                "${ic}(§7$sourceLang§r${ic})§r$confidenceSuffix"
        }
    }
}
```

---

### `ChatTranslationHandler.kt`

Registers Fabric chat events and dispatches translation.

```kotlin
package dev.slooth.parley.chat

import dev.slooth.parley.config.ParleyConfig
import dev.slooth.parley.translation.LanguageUtil
import dev.slooth.parley.translation.TranslationManager
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.text.Text

object ChatTranslationHandler {

    // Track last rate-limit warning to avoid spam (show max once per cooldown period)
    private var lastRateLimitWarnTime = 0L

    fun register() {
        ClientReceiveMessageEvents.CHAT.register { message, _, sender, _, _ ->
            if (!ParleyConfig.instance.enabled) return@register
            if (!ParleyConfig.instance.translatePlayerChat) return@register

            val playerName = sender?.name ?: ""
            handleMessage(message.string, playerName)
        }

        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (overlay) return@register  // Skip action bar messages
            if (!ParleyConfig.instance.enabled) return@register
            if (!ParleyConfig.instance.translateSystemMessages) return@register

            handleMessage(message.string, "")
        }
    }

    private fun handleMessage(rawText: String, playerName: String) {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.stripMinecraftFormatting(rawText).trim()

        // Skip too-short messages
        if (cleanText.length < cfg.minMessageLength) return

        // Skip commands
        if (cleanText.startsWith("/")) return

        // Check per-player override
        if (playerName.isNotEmpty()) {
            val override = PlayerTranslateMemory.getOverride(playerName)
            if (override == PlayerTranslateMemory.PlayerOverride.NEVER) return
            // ALWAYS override skips the heuristic below
            val skipHeuristic = override == PlayerTranslateMemory.PlayerOverride.ALWAYS

            if (!skipHeuristic && cfg.useHeuristicPrefilter) {
                // If target is a Latin-script language and message is already Latin, skip
                val latinTargets = setOf("en", "es", "fr", "de", "it", "pt", "nl", "pl", "sv", "da", "fi", "no")
                if (cfg.targetLanguage.lowercase() in latinTargets && LanguageUtil.isLikelyLatin(cleanText)) {
                    return
                }
            }
        } else {
            // System message: still apply heuristic
            if (cfg.useHeuristicPrefilter) {
                val latinTargets = setOf("en", "es", "fr", "de", "it", "pt", "nl", "pl")
                if (cfg.targetLanguage.lowercase() in latinTargets && LanguageUtil.isLikelyLatin(cleanText)) {
                    return
                }
            }
        }

        // Check server-specific enable/disable
        val currentServer = MinecraftClient.getInstance().currentServerEntry?.address ?: ""
        if (currentServer.isNotEmpty()) {
            if (cfg.disabledServers.any { currentServer.contains(it, ignoreCase = true) }) return
            if (!cfg.enabledOnAllServers &&
                cfg.enabledServers.none { currentServer.contains(it, ignoreCase = true) }) return
        }

        TranslationManager.translate(
            rawText = cleanText,
            onResult = { result ->
                TranslationRenderer.injectTranslation(result)
            },
            onRateLimited = {
                val now = System.currentTimeMillis()
                if (now - lastRateLimitWarnTime > cfg.rateLimitCooldownMs) {
                    lastRateLimitWarnTime = now
                    val warn = Text.literal("§c[Parley] Rate limited. Pausing translations for ${cfg.rateLimitCooldownMs / 1000}s.")
                    MinecraftClient.getInstance().inGameHud.chatHud.addMessage(warn)
                }
            }
        )
    }
}
```

---

### `ParleyClient.kt`

Main client entrypoint. Wires everything together.

```kotlin
package dev.slooth.parley

import dev.slooth.parley.chat.ChatTranslationHandler
import dev.slooth.parley.chat.PlayerTranslateMemory
import dev.slooth.parley.config.ParleyConfig
import dev.slooth.parley.translation.TranslationManager
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.minecraft.client.MinecraftClient
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW

@Environment(EnvType.CLIENT)
class ParleyClient : ClientModInitializer {

    companion object {
        lateinit var toggleKey: KeyBinding
        lateinit var clearCacheKey: KeyBinding
    }

    override fun onInitializeClient() {
        // Load config and player memory
        ParleyConfig.load()
        PlayerTranslateMemory.load()

        // Register chat events
        ChatTranslationHandler.register()

        // Register keybindings
        toggleKey = KeyBindingHelper.registerKeyBinding(
            KeyBinding("key.parley.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.parley")
        )
        clearCacheKey = KeyBindingHelper.registerKeyBinding(
            KeyBinding("key.parley.clear_cache", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.parley")
        )

        // Tick handler for keybind processing
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (toggleKey.wasPressed()) {
                ParleyConfig.instance.enabled = !ParleyConfig.instance.enabled
                ParleyConfig.save()
                val status = if (ParleyConfig.instance.enabled) "§aParley enabled" else "§cParley disabled"
                client.inGameHud.chatHud.addMessage(Text.literal("[Parley] $status"))
            }
            while (clearCacheKey.wasPressed()) {
                TranslationManager.clearCache()
                client.inGameHud.chatHud.addMessage(Text.literal("§7[Parley] Translation cache cleared."))
            }
        }
    }
}
```

---

### `ParleyModMenu.kt`

ModMenu integration with full Cloth Config screen. Guard with try/catch in case Cloth Config isn't installed.

```kotlin
package dev.slooth.parley.config

import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import dev.slooth.parley.translation.TranslationManager
import me.shedaniel.clothconfig2.api.ConfigBuilder
import net.minecraft.client.gui.screen.Screen
import net.minecraft.text.Text

class ParleyModMenu : ModMenuApi {

    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> {
        return ConfigScreenFactory { parent -> buildScreen(parent) }
    }

    private fun buildScreen(parent: Screen): Screen {
        return try {
            buildClothConfigScreen(parent)
        } catch (e: NoClassDefFoundError) {
            // Cloth Config not installed
            parent
        }
    }

    private fun buildClothConfigScreen(parent: Screen): Screen {
        val builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Text.literal("Parley — Chat Translator"))
            .setSavingRunnable {
                ParleyConfig.save()
                // Rebuild cache size if changed
                TranslationManager.clearCache()
            }

        val cfg = ParleyConfig.instance
        val entryBuilder = builder.entryBuilder()

        // ── GENERAL ──────────────────────────────────────────────────────
        val general = builder.getOrCreateCategory(Text.literal("General"))

        general.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Enable Parley"), cfg.enabled)
                .setDefaultValue(true)
                .setTooltip(Text.literal("Toggle translation on/off. Also bindable via keybind."))
                .setSaveConsumer { cfg.enabled = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startStrField(Text.literal("Target Language"), cfg.targetLanguage)
                .setDefaultValue("en")
                .setTooltip(Text.literal("BCP-47 language code to translate INTO.\nExamples: en, es, fr, de, ja, zh, ko, ru, ar, pt, tr, uk, vi"))
                .setSaveConsumer { cfg.targetLanguage = it.trim().lowercase() }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Translate Player Chat"), cfg.translatePlayerChat)
                .setDefaultValue(true)
                .setSaveConsumer { cfg.translatePlayerChat = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Translate System Messages"), cfg.translateSystemMessages)
                .setDefaultValue(false)
                .setTooltip(Text.literal("Translate non-player messages (server broadcasts, death messages, etc.)"))
                .setSaveConsumer { cfg.translateSystemMessages = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startIntSlider(Text.literal("Min Message Length"), cfg.minMessageLength, 1, 20)
                .setDefaultValue(4)
                .setTooltip(Text.literal("Don't translate messages shorter than this. Avoids translating 'lol', 'ok', etc."))
                .setSaveConsumer { cfg.minMessageLength = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Skip Same Language"), cfg.skipSameLanguage)
                .setDefaultValue(true)
                .setTooltip(Text.literal("Don't show a translation if the API detects the message is already in your target language."))
                .setSaveConsumer { cfg.skipSameLanguage = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Use Heuristic Pre-filter"), cfg.useHeuristicPrefilter)
                .setDefaultValue(true)
                .setTooltip(Text.literal("Quickly skip obviously Latin-script messages before hitting the API. Saves API calls."))
                .setSaveConsumer { cfg.useHeuristicPrefilter = it }
                .build()
        )

        // ── PROVIDER ─────────────────────────────────────────────────────
        val provider = builder.getOrCreateCategory(Text.literal("Provider"))

        provider.addEntry(
            entryBuilder.startEnumSelector(
                Text.literal("Translation Provider"),
                ParleyConfig.ProviderType::class.java,
                cfg.provider
            )
                .setDefaultValue(ParleyConfig.ProviderType.LIBRE_TRANSLATE)
                .setTooltip(Text.literal("LibreTranslate: free, no key on public instances.\nDeepL: high quality, free tier available.\nGoogle: broad language support, requires billing."))
                .setSaveConsumer { cfg.provider = it }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Text.literal("LibreTranslate URL"), cfg.libreTranslateUrl)
                .setDefaultValue("https://libretranslate.com")
                .setTooltip(Text.literal("Public instances (no key needed):\nhttps://translate.terraprint.co\nhttps://lt.vern.cc\nSelf-host: github.com/LibreTranslate/LibreTranslate"))
                .setSaveConsumer { cfg.libreTranslateUrl = it.trimEnd('/') }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Text.literal("LibreTranslate API Key"), cfg.libreTranslateApiKey)
                .setDefaultValue("")
                .setTooltip(Text.literal("Leave blank for public instances that don't require a key."))
                .setSaveConsumer { cfg.libreTranslateApiKey = it.trim() }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Text.literal("DeepL API Key"), cfg.deepLApiKey)
                .setDefaultValue("")
                .setTooltip(Text.literal("Get a free key at deepl.com/pro-api (500k chars/month free). Free keys end in ':fx'."))
                .setSaveConsumer { cfg.deepLApiKey = it.trim() }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Text.literal("Google Translate API Key"), cfg.googleApiKey)
                .setDefaultValue("")
                .setTooltip(Text.literal("Requires a Google Cloud project with Translation API enabled."))
                .setSaveConsumer { cfg.googleApiKey = it.trim() }
                .build()
        )

        // ── DISPLAY ───────────────────────────────────────────────────────
        val display = builder.getOrCreateCategory(Text.literal("Display"))

        display.addEntry(
            entryBuilder.startEnumSelector(
                Text.literal("Original Message Style"),
                ParleyConfig.OriginalStyle::class.java,
                cfg.originalStyle
            )
                .setDefaultValue(ParleyConfig.OriginalStyle.INLINE)
                .setTooltip(Text.literal(
                    "INLINE: Original stays, translated line appears below.\n" +
                    "APPEND: Single line — original + (translated) in gray.\n" +
                    "REPLACE: Show only translation with original in gray after."
                ))
                .setSaveConsumer { cfg.originalStyle = it }
                .build()
        )
        display.addEntry(
            entryBuilder.startEnumSelector(
                Text.literal("Indicator Style"),
                ParleyConfig.IndicatorStyle::class.java,
                cfg.indicatorStyle
            )
                .setDefaultValue(ParleyConfig.IndicatorStyle.GLOBE_EMOJI)
                .setTooltip(Text.literal(
                    "GLOBE_EMOJI: [🌐 JA]\n" +
                    "BRACKET: [JA→EN]\n" +
                    "MINIMAL: (JA)"
                ))
                .setSaveConsumer { cfg.indicatorStyle = it }
                .build()
        )
        display.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Show Confidence Score"), cfg.showConfidence)
                .setDefaultValue(false)
                .setTooltip(Text.literal("Show LibreTranslate's language detection confidence (e.g. 99%). Only works with LibreTranslate."))
                .setSaveConsumer { cfg.showConfidence = it }
                .build()
        )

        // ── ADVANCED ──────────────────────────────────────────────────────
        val advanced = builder.getOrCreateCategory(Text.literal("Advanced"))

        advanced.addEntry(
            entryBuilder.startIntSlider(Text.literal("Cache Size"), cfg.cacheSize, 50, 500)
                .setDefaultValue(200)
                .setTooltip(Text.literal("Max translated messages to remember. Larger = more RAM usage."))
                .setSaveConsumer { cfg.cacheSize = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startIntSlider(Text.literal("Request Timeout (ms)"), cfg.requestTimeoutMs, 1000, 15000)
                .setDefaultValue(5000)
                .setSaveConsumer { cfg.requestTimeoutMs = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startIntSlider(Text.literal("Max Queue Size"), cfg.maxQueueSize, 5, 50)
                .setDefaultValue(15)
                .setTooltip(Text.literal("Max simultaneous pending translation requests. Excess are silently dropped."))
                .setSaveConsumer { cfg.maxQueueSize = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startBooleanToggle(Text.literal("Enabled on All Servers"), cfg.enabledOnAllServers)
                .setDefaultValue(true)
                .setTooltip(Text.literal("If false, only translate on servers in the Enabled Servers list below."))
                .setSaveConsumer { cfg.enabledOnAllServers = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startStrList(Text.literal("Disabled Servers"), cfg.disabledServers)
                .setDefaultValue(emptyList())
                .setTooltip(Text.literal("Server IPs where translation is always OFF. One per line. Partial match (e.g. 'hypixel.net')."))
                .setSaveConsumer { cfg.disabledServers = it.toMutableList() }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startStrList(Text.literal("Enabled Servers (Whitelist)"), cfg.enabledServers)
                .setDefaultValue(emptyList())
                .setTooltip(Text.literal("Only used if 'Enabled on All Servers' is OFF. One per line."))
                .setSaveConsumer { cfg.enabledServers = it.toMutableList() }
                .build()
        )

        return builder.build()
    }
}
```

---

### `en_us.json`

```json
{
  "key.categories.parley": "Parley",
  "key.parley.toggle": "Toggle Parley",
  "key.parley.clear_cache": "Clear Translation Cache",

  "parley.config.title": "Parley — Chat Translator",

  "parley.indicator.globe": "[🌐 %s]",
  "parley.indicator.bracket": "[%s→%s]",
  "parley.indicator.minimal": "(%s)",

  "parley.status.enabled": "§a[Parley] Translation enabled.",
  "parley.status.disabled": "§c[Parley] Translation disabled.",
  "parley.status.ratelimited": "§c[Parley] Rate limited. Pausing for %ss.",
  "parley.status.cache_cleared": "§7[Parley] Cache cleared.",

  "parley.player.always": "§b[Parley] Always translating §e%s§b.",
  "parley.player.never": "§b[Parley] Ignoring translations from §e%s§b.",
  "parley.player.default": "§b[Parley] Reset translation for §e%s§b."
}
```

---

## Edge Cases — Handle All of These

| Case | Handling |
|------|----------|
| HTTP 429 rate limit | Set `rateLimitedUntil`, show one chat warning, suppress further warnings until cooldown ends |
| Network timeout / exception | Silently fail, log to console only |
| Translation ≈ original (already correct language) | Compare trimmed strings; if equal or within 3 chars, skip injecting |
| Message is only §-codes / empty after strip | Skip |
| Message starts with `/` | Skip (command) |
| Message length < minMessageLength | Skip |
| Action bar / overlay messages | `if (overlay) return` in GAME event |
| API returns detected lang = target lang | Skip injection |
| Cloth Config not installed | Wrap ModMenu screen builder in try/catch NoClassDefFoundError, return parent screen |
| LibreTranslate on some instances requires API key | Field in config, clear note in tooltip |
| DeepL free vs paid endpoint | Auto-select based on whether key ends in `:fx` |
| Very long message (>500 chars) | Truncate to 500 before sending, note is logged |

---

## What the Chat Looks Like

### INLINE mode (default)
```
<Player> こんにちは！みんな元気？
  §8[§b🌐 JA§8]§r Hello! Is everyone doing well?
```

### INLINE mode with confidence
```
<Player> こんにちは！みんな元気？
  §8[§b🌐 JA§8]§r §799%§r Hello! Is everyone doing well?
```

### BRACKET indicator
```
<Player> こんにちは！
  §8[§bJA→EN§8]§r Hello!
```

### MINIMAL indicator
```
<Player> こんにちは！
  §8(§7JA§8)§r Hello!
```

### Cyrillic example
```
<Игрок> Привет всем!
  §8[§b🌐 RU§8]§r Hello everyone!
```

---

## Build Notes

- Target Java 21, `sourceCompatibility = JavaVersion.VERSION_21`
- The `parley.mixins.json` file should have an empty `mixins` array — no mixins needed for v1.0
- Test with a local LibreTranslate Docker instance to avoid rate limits during dev: `docker run -ti --rm -p 5000:5000 libretranslate/libretranslate`
- Then set LibreTranslate URL to `http://localhost:5000` in config
- The `PlayerTranslateMemory.cycle()` function is hooked via a chat click event or command `/parley player <name>` — implement a `/parley` command for this in v1.0 since chat click events require a Mixin in 1.21.1

---

## `/parley` Command (in-game)

Register via `ClientCommandRegistrationCallback`:

```
/parley               → show status (enabled, provider, target lang, cache size)
/parley toggle        → same as keybind toggle
/parley player <name> → cycle PlayerTranslateMemory for that player (DEFAULT → ALWAYS → NEVER → DEFAULT)
/parley cache clear   → clear translation cache
/parley test <text>   → translate [text] and show result in chat immediately
```

---

## Summary of Settings

| Setting | Type | Default | Description |
|---------|------|---------|-------------|
| enabled | bool | true | Master on/off |
| targetLanguage | string | "en" | BCP-47 code to translate into |
| provider | enum | LIBRE_TRANSLATE | Which API to use |
| libreTranslateUrl | string | libretranslate.com | Base URL |
| libreTranslateApiKey | string | "" | Optional key |
| deepLApiKey | string | "" | DeepL key |
| googleApiKey | string | "" | Google key |
| showOriginal | bool | true | Keep original line visible |
| originalStyle | enum | INLINE | How to display original vs translation |
| indicatorStyle | enum | GLOBE_EMOJI | Badge style |
| showConfidence | bool | false | Show detection confidence % |
| translationColor | string | §b | Color code for translated text |
| indicatorColor | string | §8 | Color code for indicator bracket |
| translatePlayerChat | bool | true | Translate player messages |
| translateSystemMessages | bool | false | Translate system/server messages |
| minMessageLength | int | 4 | Skip messages shorter than this |
| skipSameLanguage | bool | true | Skip if already in target language |
| useHeuristicPrefilter | bool | true | Fast skip before API call |
| enabledOnAllServers | bool | true | Translate everywhere vs whitelist |
| enabledServers | list | [] | Whitelist (if enabledOnAllServers=false) |
| disabledServers | list | [] | Always-off blacklist |
| cacheSize | int | 200 | LRU cache entries |
| requestTimeoutMs | int | 5000 | API timeout |
| maxQueueSize | int | 15 | Max pending requests |
| rateLimitCooldownMs | long | 10000 | Pause after rate limit (ms) |
