package slooth.parley.config

import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import slooth.parley.translation.Languages
import slooth.parley.translation.TranslationManager
import me.shedaniel.clothconfig2.api.ConfigBuilder
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

class ParleyModMenu : ModMenuApi {

    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> =
        ConfigScreenFactory { parent -> buildScreen(parent) }

    private fun buildScreen(parent: Screen): Screen {
        return try {
            buildClothConfigScreen(parent)
        } catch (t: Throwable) {
            // Cloth Config missing OR an API mismatch — log loudly and show a vanilla fallback
            // so the click always produces a visible result instead of doing nothing.
            System.err.println("[Parley] Could not build Cloth Config screen: ${t::class.simpleName}: ${t.message}")
            t.printStackTrace()
            ParleyFallbackScreen(parent)
        }
    }

    private fun buildClothConfigScreen(parent: Screen): Screen {
        val cfg = ParleyConfig.instance

        val builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.literal("Parley — Chat Translator"))
            .setSavingRunnable {
                ParleyConfig.save()
                TranslationManager.clearCache()
            }
            .setTransparentBackground(true)

        val entryBuilder = builder.entryBuilder()

        // ── GENERAL ──────────────────────────────────────────────────────────
        val general = builder.getOrCreateCategory(Component.literal("\u00a7bGeneral"))

        general.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Enable Parley"), cfg.enabled)
                .setDefaultValue(true)
                .setYesNoTextSupplier { if (it) Component.literal("\u00a7aOn") else Component.literal("\u00a7cOff") }
                .setTooltip(Component.literal("Master switch for the entire mod."))
                .setSaveConsumer { cfg.enabled = it }
                .build()
        )

        // Target language: dropdown populated from Languages.ALL
        val languageCodes = Languages.ALL.map { it.first }
        general.addEntry(
            entryBuilder.startStringDropdownMenu(
                Component.literal("Target Language"),
                cfg.targetLanguage,
            )
                .setDefaultValue("en")
                .setSelections(languageCodes)
                .setSuggestionMode(false)
                .setTooltip(Component.literal(
                    "Language to translate INTO.\n" +
                    "Type to filter. Run /parley languages to see codes + names."
                ))
                .setSaveConsumer { cfg.targetLanguage = it.trim().lowercase() }
                .build()
        )

        general.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Translate Player Chat"), cfg.translatePlayerChat)
                .setDefaultValue(true)
                .setTooltip(Component.literal("Auto-translate messages from other players."))
                .setSaveConsumer { cfg.translatePlayerChat = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Translate System Messages"), cfg.translateSystemMessages)
                .setDefaultValue(false)
                .setTooltip(Component.literal("Translate non-player text — server broadcasts, death messages, etc."))
                .setSaveConsumer { cfg.translateSystemMessages = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startStrField(Component.literal("Outgoing Translation Prefix"), cfg.outgoingTranslatePrefix)
                .setDefaultValue(">")
                .setTooltip(Component.literal("Start a normal chat message with this prefix to translate and send it. Example: > hello. Leave blank to disable."))
                .setSaveConsumer { cfg.outgoingTranslatePrefix = it.trim().take(8) }
                .build()
        )
        general.addEntry(
            entryBuilder.startStringDropdownMenu(
                Component.literal("Outgoing Language"),
                cfg.outgoingTargetLanguage.ifBlank { "same" },
            )
                .setDefaultValue("same")
                .setSelections(listOf("same") + Languages.ALL.map { it.first })
                .setSuggestionMode(false)
                .setTooltip(Component.literal("Language sent by the prefix. 'same' uses Target Language. Use Spanish here while reading Spanish chat in English."))
                .setSaveConsumer { cfg.outgoingTargetLanguage = if (it.equals("same", true)) "" else it.trim().lowercase() }
                .build()
        )
        general.addEntry(
            entryBuilder.startIntSlider(Component.literal("Min Message Length"), cfg.minMessageLength, 1, 20)
                .setDefaultValue(4)
                .setTooltip(Component.literal("Skip messages shorter than this — avoids translating 'lol', 'ok', etc."))
                .setSaveConsumer { cfg.minMessageLength = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Skip Same Language"), cfg.skipSameLanguage)
                .setDefaultValue(true)
                .setTooltip(Component.literal("Don't display a translation when the API detects the message is already in your target language."))
                .setSaveConsumer { cfg.skipSameLanguage = it }
                .build()
        )
        general.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Skip Non-language Messages"), cfg.useHeuristicPrefilter)
                .setDefaultValue(true)
                .setTooltip(Component.literal("Skip emoji-only, number-only, and punctuation-only messages. Text in any language is still translated."))
                .setSaveConsumer { cfg.useHeuristicPrefilter = it }
                .build()
        )

        // ── PROVIDER ─────────────────────────────────────────────────────────
        val provider = builder.getOrCreateCategory(Component.literal("\u00a7eProvider"))

        provider.addEntry(
            entryBuilder.startEnumSelector(
                Component.literal("Translation Provider"),
                ParleyConfig.ProviderType::class.java,
                cfg.provider
            )
                .setDefaultValue(ParleyConfig.ProviderType.GOOGLE)
                .setEnumNameProvider { e ->
                    when (e as ParleyConfig.ProviderType) {
                        ParleyConfig.ProviderType.GOOGLE -> Component.literal("\u00a7aGoogle Translate \u00a77(no key)")
                        ParleyConfig.ProviderType.DEEPL -> Component.literal("\u00a7bDeepL \u00a77(API key)")
                        ParleyConfig.ProviderType.LIBRE_TRANSLATE -> Component.literal("\u00a7dLibreTranslate \u00a77(self-host or public)")
                    }
                }
                .setTooltip(Component.literal(
                    "Google: compatibility endpoint without a key, official Cloud API with one.\n" +
                    "DeepL: high quality, free tier (500k chars/month).\n" +
                    "LibreTranslate: open source, self-host or use a public instance."
                ))
                .setSaveConsumer { cfg.provider = it }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Component.literal("LibreTranslate URL"), cfg.libreTranslateUrl)
                .setDefaultValue("https://libretranslate.com")
                .setTooltip(Component.literal(
                    "Public instances:\n" +
                    "https://translate.terraprint.co\n" +
                    "https://lt.vern.cc\n" +
                    "Self-host: github.com/LibreTranslate/LibreTranslate"
                ))
                .setSaveConsumer { cfg.libreTranslateUrl = it.trimEnd('/') }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Component.literal("LibreTranslate API Key"), cfg.libreTranslateApiKey)
                .setDefaultValue("")
                .setTooltip(Component.literal("Leave blank for public instances that don't require a key."))
                .setSaveConsumer { cfg.libreTranslateApiKey = it.trim() }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Component.literal("DeepL API Key"), cfg.deepLApiKey)
                .setDefaultValue("")
                .setTooltip(Component.literal("Get a free key at deepl.com/pro-api. Free keys end in ':fx'."))
                .setSaveConsumer { cfg.deepLApiKey = it.trim() }
                .build()
        )
        provider.addEntry(
            entryBuilder.startStrField(Component.literal("Google Translate API Key"), cfg.googleApiKey)
                .setDefaultValue("")
                .setTooltip(Component.literal("Optional. Uses the official Google Cloud Translate API when set. Leave blank to use the compatibility endpoint."))
                .setSaveConsumer { cfg.googleApiKey = it.trim() }
                .build()
        )

        // ── DISPLAY ──────────────────────────────────────────────────────────
        val display = builder.getOrCreateCategory(Component.literal("\u00a7dDisplay"))

        display.addEntry(
            entryBuilder.startEnumSelector(
                Component.literal("Indicator Style"),
                ParleyConfig.IndicatorStyle::class.java,
                cfg.indicatorStyle
            )
                .setDefaultValue(ParleyConfig.IndicatorStyle.GLOBE_EMOJI)
                .setEnumNameProvider { e ->
                    when (e as ParleyConfig.IndicatorStyle) {
                        ParleyConfig.IndicatorStyle.GLOBE_EMOJI -> Component.literal("\u00a7b[\uD83C\uDF10 JA]")
                        ParleyConfig.IndicatorStyle.BRACKET -> Component.literal("\u00a7b[JA\u2192EN]")
                        ParleyConfig.IndicatorStyle.MINIMAL -> Component.literal("\u00a77(JA)")
                    }
                }
                .setTooltip(Component.literal("How the source-language badge is rendered before the translated line."))
                .setSaveConsumer { cfg.indicatorStyle = it }
                .build()
        )
        display.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Show Confidence Score"), cfg.showConfidence)
                .setDefaultValue(false)
                .setTooltip(Component.literal("Show language-detection confidence (e.g. 99%). LibreTranslate only."))
                .setSaveConsumer { cfg.showConfidence = it }
                .build()
        )
        display.addEntry(
            entryBuilder.startStrField(Component.literal("Translation Color"), cfg.translationColor)
                .setDefaultValue("\u00a7b")
                .setTooltip(Component.literal("Minecraft \u00a7-code for translated text. e.g. \u00a7b aqua, \u00a7e yellow, \u00a7f white."))
                .setSaveConsumer { cfg.translationColor = it }
                .build()
        )
        display.addEntry(
            entryBuilder.startStrField(Component.literal("Indicator Color"), cfg.indicatorColor)
                .setDefaultValue("\u00a78")
                .setTooltip(Component.literal("Color for the [\uD83C\uDF10 XX] badge brackets."))
                .setSaveConsumer { cfg.indicatorColor = it }
                .build()
        )

        // ── ADVANCED ─────────────────────────────────────────────────────────
        val advanced = builder.getOrCreateCategory(Component.literal("\u00a76Advanced"))

        advanced.addEntry(
            entryBuilder.startIntSlider(Component.literal("Cache Size"), cfg.cacheSize, 50, 500)
                .setDefaultValue(200)
                .setTooltip(Component.literal("Max translations to remember. Larger = more RAM."))
                .setSaveConsumer { cfg.cacheSize = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startIntSlider(Component.literal("Request Timeout (ms)"), cfg.requestTimeoutMs, 1000, 15000)
                .setDefaultValue(5000)
                .setTooltip(Component.literal("Abort an API request that takes longer than this."))
                .setSaveConsumer { cfg.requestTimeoutMs = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startIntSlider(Component.literal("Max Queue Size"), cfg.maxQueueSize, 5, 50)
                .setDefaultValue(15)
                .setTooltip(Component.literal("Max concurrent pending translations. Excess are dropped silently."))
                .setSaveConsumer { cfg.maxQueueSize = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startBooleanToggle(Component.literal("Enabled on All Servers"), cfg.enabledOnAllServers)
                .setDefaultValue(true)
                .setTooltip(Component.literal("If off, only translate on servers in the whitelist below."))
                .setSaveConsumer { cfg.enabledOnAllServers = it }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startStrList(Component.literal("Disabled Servers"), cfg.disabledServers)
                .setDefaultValue(emptyList())
                .setTooltip(Component.literal("Server addresses where Parley is always OFF. Substring match."))
                .setSaveConsumer { cfg.disabledServers = it.toMutableList() }
                .build()
        )
        advanced.addEntry(
            entryBuilder.startStrList(Component.literal("Enabled Servers (Whitelist)"), cfg.enabledServers)
                .setDefaultValue(emptyList())
                .setTooltip(Component.literal("Used only when 'Enabled on All Servers' is OFF."))
                .setSaveConsumer { cfg.enabledServers = it.toMutableList() }
                .build()
        )

        return builder.build()
    }
}
