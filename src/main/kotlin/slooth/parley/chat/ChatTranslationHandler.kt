package slooth.parley.chat

import slooth.parley.config.ParleyConfig
import slooth.parley.translation.LanguageUtil
import slooth.parley.translation.TranslationManager
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

object ChatTranslationHandler {

    // Suppress duplicate rate-limit warnings within one cooldown window
    private var lastRateLimitWarnTime = 0L
    private var lastConfigurationWarnTime = 0L

    fun register() {
        ClientReceiveMessageEvents.ALLOW_CHAT.register { decoratedMessage, signedMessage, sender, chatType, _ ->
            if (!ParleyConfig.instance.enabled || !ParleyConfig.instance.translatePlayerChat) return@register true

            val playerName = sender?.name ?: ""
            // signedContent is the actual message typed by the player. Passing the decorated
            // chat line made language detection see ranks, usernames, and server formatting.
            val rawText = signedMessage?.signedContent() ?: decoratedMessage.string
            val decoratedContent = signedMessage?.decoratedContent() ?: Component.literal(rawText)
            !queueMessage(
                decoratedMessage,
                rawText,
                playerName,
                translatedMessage = { result ->
                    TranslationRenderer.translatedPlayerMessage(chatType, decoratedContent, rawText, result)
                }
            )
        }

        ClientReceiveMessageEvents.ALLOW_GAME.register { message, _ ->
            if (!ParleyConfig.instance.enabled || !ParleyConfig.instance.translateSystemMessages) return@register true

            // Include overlays/action-bar messages as well: this toggle is intentionally all server text.
            !queueMessage(message, message.string, "")
        }
    }

    /** @return true when Minecraft should defer its own rendering of [original]. */
    private fun queueMessage(
        original: Component,
        rawText: String,
        playerName: String,
        translatedMessage: ((slooth.parley.translation.providers.TranslationProvider.TranslationResult) -> Component)? = null
    ): Boolean {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.cleanForTranslation(rawText)
        if (cleanText.isEmpty() || cleanText.startsWith("/")) return false

        val override = if (playerName.isNotEmpty()) PlayerTranslateMemory.getOverride(playerName)
        else PlayerTranslateMemory.PlayerOverride.DEFAULT
        if (override == PlayerTranslateMemory.PlayerOverride.NEVER) return false

        val localPlayer = Minecraft.getInstance().player?.gameProfile?.name
        if (playerName.isNotEmpty() && playerName.equals(localPlayer, ignoreCase = true)) return false

        // ALWAYS is a genuine override: it also bypasses the usual short-message filter.
        if (override != PlayerTranslateMemory.PlayerOverride.ALWAYS && cleanText.length < cfg.minMessageLength) return false
        if (override != PlayerTranslateMemory.PlayerOverride.ALWAYS && cfg.useHeuristicPrefilter &&
            LanguageUtil.isNonLanguageMessage(cleanText)) return false

        if (!isEnabledOnCurrentServer(cfg)) return false

        TranslationManager.configurationProblem()?.let { problem ->
            val now = System.currentTimeMillis()
            if (now - lastConfigurationWarnTime > CONFIGURATION_WARN_COOLDOWN_MS) {
                lastConfigurationWarnTime = now
                Minecraft.getInstance().gui.getChat().addClientSystemMessage(Component.literal("§c[Parley] $problem"))
            }
            return false
        }

        val id = OrderedTranslationQueue.enqueue(original, rawText, playerName, translatedMessage) ?: return false
        val accepted = TranslationManager.translate(
            rawText = cleanText,
            onResult = { result ->
                OrderedTranslationQueue.complete(id, result)
            },
            onRateLimited = {
                val now = System.currentTimeMillis()
                if (now - lastRateLimitWarnTime > cfg.rateLimitCooldownMs) {
                    lastRateLimitWarnTime = now
                    val warn = Component.literal("§c[Parley] Rate limited. Pausing translations for ${cfg.rateLimitCooldownMs / 1000}s.")
                    Minecraft.getInstance().gui.getChat().addClientSystemMessage(warn)
                }
            },
            onUntranslated = { OrderedTranslationQueue.complete(id, null) }
        )
        if (!accepted) OrderedTranslationQueue.cancel(id)
        return accepted
    }

    private fun isEnabledOnCurrentServer(cfg: ParleyConfig): Boolean {
        val currentServer = Minecraft.getInstance().getCurrentServer()?.ip?.lowercase()
        if (currentServer == null) return cfg.enabledOnAllServers

        fun matches(entries: List<String>) = entries.any { entry ->
            currentServer == entry || currentServer.startsWith("$entry:")
        }

        if (matches(cfg.disabledServers)) return false
        return cfg.enabledOnAllServers || matches(cfg.enabledServers)
    }

    private const val CONFIGURATION_WARN_COOLDOWN_MS = 30_000L
}
