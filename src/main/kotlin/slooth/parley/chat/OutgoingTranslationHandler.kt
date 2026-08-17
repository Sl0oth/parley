package slooth.parley.chat

import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import slooth.parley.config.ParleyConfig
import slooth.parley.translation.LanguageUtil
import slooth.parley.translation.TranslationManager

/** Intercepts a configured chat prefix, translates the rest asynchronously, then sends only the result. */
object OutgoingTranslationHandler {

    fun register() {
        ClientSendMessageEvents.ALLOW_CHAT.register { message ->
            val cfg = ParleyConfig.instance
            val prefix = cfg.outgoingTranslatePrefix
            if (!cfg.enabled || prefix.isBlank() || !message.startsWith(prefix)) return@register true

            val sourceText = LanguageUtil.cleanForTranslation(message.removePrefix(prefix))
            if (sourceText.isEmpty()) {
                feedback("§c[Parley] Type a message after $prefix to translate it.")
                return@register false
            }

            val targetLanguage = cfg.outgoingTargetLanguage.ifBlank { cfg.targetLanguage }
            TranslationManager.configurationProblem(targetLanguage)?.let { problem ->
                feedback("§c[Parley] $problem")
                return@register false
            }

            feedback("§7[Parley] Translating…")
            TranslationManager.forceTranslate(
                rawText = sourceText,
                targetLanguage = targetLanguage,
                onResult = { result ->
                    val translated = chatSafeMessage(result.translatedText)
                    val player = Minecraft.getInstance().player
                    if (player == null || translated.isEmpty()) {
                        feedback("§c[Parley] Translation could not be sent.")
                    } else {
                        player.connection.sendChat(translated)
                    }
                },
                onFailure = { feedback("§c[Parley] Translation failed. Check your provider or connection.") }
            )

            // The prefixed source text must never reach the server.
            false
        }
    }

    private fun feedback(message: String) {
        Minecraft.getInstance().gui.getChat().addClientSystemMessage(Component.literal(message))
    }

    private fun chatSafeMessage(text: String): String {
        val clean = text
            .replace(Regex("(?i)§[0-9a-fk-or]"), "")
            .replace(Regex("[\\u0000-\\u001F\\u007F]+"), " ")
            .trim()
        if (clean.codePointCount(0, clean.length) <= MAX_CHAT_CODE_POINTS) return clean
        val end = clean.offsetByCodePoints(0, MAX_CHAT_CODE_POINTS - 1)
        return clean.substring(0, end).trimEnd() + "…"
    }

    private const val MAX_CHAT_CODE_POINTS = 256
}
