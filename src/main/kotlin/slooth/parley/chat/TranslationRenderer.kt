package slooth.parley.chat

import slooth.parley.config.ParleyConfig
import slooth.parley.translation.providers.TranslationProvider
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentContents
import net.minecraft.network.chat.ChatType
import net.minecraft.network.chat.contents.PlainTextContents
import net.minecraft.network.chat.contents.TranslatableContents

object TranslationRenderer {

    /**
     * Injects a formatted translation line into the chat HUD directly below the original message.
     */
    fun injectTranslation(result: TranslationProvider.TranslationResult, senderName: String = "") {
        val cfg = ParleyConfig.instance
        val sourceLang = result.detectedSourceLang.uppercase()
        val targetLang = cfg.targetLanguage.uppercase()

        val indicator = buildIndicator(sourceLang, targetLang, result.confidence, cfg)
        // Fabric's receive event runs after the original message enters the chat HUD.
        // Keep the original untouched and add one clearly marked client-side translation line.
        val sender = senderName.takeIf { it.isNotBlank() }?.let { "§7↳ §f$it§7 " } ?: "  "
        val translatedLine = "$sender$indicator ${cfg.translationColor}${result.translatedText}"

        val text = Component.literal(translatedLine)
        Minecraft.getInstance().gui.getChat().addClientSystemMessage(text)
    }

    /**
     * Replaces the server message with its translation. The server's rank/name formatting
     * remains intact; only the actual message body changes and receives the globe prefix.
     */
    fun translatedMessage(
        original: Component,
        originalText: String,
        result: TranslationProvider.TranslationResult,
    ): Component {
        val cfg = ParleyConfig.instance
        val indicator = buildIndicator(
            result.detectedSourceLang.uppercase(),
            cfg.targetLanguage.uppercase(),
            result.confidence,
            cfg
        )
        val replacement = replaceFirstText(original, originalText, result.translatedText)
        val message = Component.literal("$indicator ").append(replacement.component)
        return message
    }

    /**
     * Player chat is two layers: the server's decorated message (ranks/prefixes) and
     * Minecraft's chat-type decoration (sender name). Rebuild both layers so neither
     * loses its colour when the typed text is replaced.
     */
    fun translatedPlayerMessage(
        chatType: ChatType.Bound,
        decoratedContent: Component,
        originalText: String,
        result: TranslationProvider.TranslationResult
    ): Component {
        val cfg = ParleyConfig.instance
        val indicator = buildIndicator(
            result.detectedSourceLang.uppercase(),
            cfg.targetLanguage.uppercase(),
            result.confidence,
            cfg
        )
        val content = replaceFirstText(decoratedContent, originalText, result.translatedText).component
        return Component.literal("$indicator ").append(chatType.decorate(content))
    }

    private data class ReplacedComponent(val component: Component, val replaced: Boolean)

    /** Rebuild just enough of Minecraft's component tree to retain server formatting. */
    private fun replaceFirstText(component: Component, needle: String, replacement: String): ReplacedComponent {
        var replaced = false

        fun rebuild(current: Component): Component {
            val contents = current.contents
            val newContents: ComponentContents = when (contents) {
                is PlainTextContents -> {
                    val text = contents.text()
                    if (!replaced && text.contains(needle)) {
                        replaced = true
                        PlainTextContents.create(text.replaceFirst(needle, replacement))
                    } else contents
                }
                is TranslatableContents -> {
                    val args = contents.args.map { arg ->
                        when {
                            !replaced && arg is String && arg.contains(needle) -> {
                                replaced = true
                                arg.replaceFirst(needle, replacement)
                            }
                            arg is Component -> rebuild(arg)
                            else -> arg
                        }
                    }.toTypedArray()
                    if (args.contentEquals(contents.args)) contents
                    else TranslatableContents(contents.key, contents.fallback, args)
                }
                else -> contents
            }
            return Component.empty().append(net.minecraft.network.chat.MutableComponent.create(newContents).setStyle(current.style)).also { copy ->
                current.siblings.forEach { copy.append(rebuild(it)) }
            }
        }

        val rebuilt = rebuild(component)
        // Some server decorations do not expose the typed body as a component child. In that
        // case show the translated message by itself instead of leaking the original language.
        return if (replaced) ReplacedComponent(rebuilt, true)
        else ReplacedComponent(Component.literal(replacement), false)
    }

    private fun buildIndicator(
        sourceLang: String,
        targetLang: String,
        confidence: Float?,
        cfg: ParleyConfig
    ): String {
        val ic = cfg.indicatorColor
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
