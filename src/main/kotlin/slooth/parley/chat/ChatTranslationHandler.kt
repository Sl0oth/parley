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

    fun register() {
        ClientReceiveMessageEvents.CHAT.register { message, _, sender, _, _ ->
            if (!ParleyConfig.instance.enabled) return@register
            if (!ParleyConfig.instance.translatePlayerChat) return@register

            val playerName = sender?.name ?: ""
            handleMessage(message.string, playerName)
        }

        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (overlay) return@register
            if (!ParleyConfig.instance.enabled) return@register
            if (!ParleyConfig.instance.translateSystemMessages) return@register

            handleMessage(message.string, "")
        }
    }

    private fun handleMessage(rawText: String, playerName: String) {
        val cfg = ParleyConfig.instance
        val cleanText = LanguageUtil.stripMinecraftFormatting(rawText).trim()

        if (cleanText.length < cfg.minMessageLength) return
        if (cleanText.startsWith("/")) return

        if (playerName.isNotEmpty()) {
            val override = PlayerTranslateMemory.getOverride(playerName)
            if (override == PlayerTranslateMemory.PlayerOverride.NEVER) return

            val skipHeuristic = override == PlayerTranslateMemory.PlayerOverride.ALWAYS

            if (!skipHeuristic && cfg.useHeuristicPrefilter) {
                val latinTargets = setOf("en", "es", "fr", "de", "it", "pt", "nl", "pl", "sv", "da", "fi", "no")
                if (cfg.targetLanguage.lowercase() in latinTargets && LanguageUtil.isLikelyLatin(cleanText)) {
                    return
                }
            }
        } else {
            if (cfg.useHeuristicPrefilter) {
                val latinTargets = setOf("en", "es", "fr", "de", "it", "pt", "nl", "pl")
                if (cfg.targetLanguage.lowercase() in latinTargets && LanguageUtil.isLikelyLatin(cleanText)) {
                    return
                }
            }
        }

        val currentServer = Minecraft.getInstance().getCurrentServer()?.ip ?: ""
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
                    val warn = Component.literal("§c[Parley] Rate limited. Pausing translations for ${cfg.rateLimitCooldownMs / 1000}s.")
                    Minecraft.getInstance().gui.getChat().addClientSystemMessage(warn)
                }
            }
        )
    }
}
