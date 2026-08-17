package slooth.parley.command

import com.mojang.brigadier.arguments.StringArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import slooth.parley.chat.PlayerTranslateMemory
import slooth.parley.config.ParleyConfig
import slooth.parley.translation.Languages
import slooth.parley.translation.TranslationManager
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

object ParleyCommand {

    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                literal("parley")
                    .executes { ctx ->
                        val cfg = ParleyConfig.instance
                        val status = if (cfg.enabled) "§aenabled" else "§cdisabled"
                        ctx.source.sendFeedback(Component.literal(
                            "§b[Parley]§r $status §8| §7Provider: ${cfg.provider.name} | Read: ${cfg.targetLanguage} | Send: ${cfg.outgoingTargetLanguage.ifBlank { cfg.targetLanguage }} | System: ${if (cfg.translateSystemMessages) "on" else "off"} | Prefix: ${cfg.outgoingTranslatePrefix.ifBlank { "off" }} | Cache: ${TranslationManager.cache.size()}/${cfg.cacheSize}"
                        ))
                        1
                    }

                    // /parley toggle
                    .then(literal("toggle").executes { ctx ->
                        val cfg = ParleyConfig.instance
                        cfg.enabled = !cfg.enabled
                        ParleyConfig.save()
                        val msg = if (cfg.enabled) "§a[Parley] Translation enabled." else "§c[Parley] Translation disabled."
                        ctx.source.sendFeedback(Component.literal(msg))
                        1
                    })

                    // /parley system [on|off|status] — server broadcasts, tellraw, death messages, and action bars.
                    .then(literal("system")
                        .executes { ctx -> toggleMessageType(ctx.source, systemMessages = true) }
                        .then(literal("on").executes { ctx -> setMessageType(ctx.source, systemMessages = true, enabled = true) })
                        .then(literal("off").executes { ctx -> setMessageType(ctx.source, systemMessages = true, enabled = false) })
                        .then(literal("status").executes { ctx -> sendMessageTypeStatus(ctx.source, systemMessages = true); 1 })
                    )

                    // /parley players [on|off|status] — ordinary player chat received from a server.
                    .then(literal("players")
                        .executes { ctx -> toggleMessageType(ctx.source, systemMessages = false) }
                        .then(literal("on").executes { ctx -> setMessageType(ctx.source, systemMessages = false, enabled = true) })
                        .then(literal("off").executes { ctx -> setMessageType(ctx.source, systemMessages = false, enabled = false) })
                        .then(literal("status").executes { ctx -> sendMessageTypeStatus(ctx.source, systemMessages = false); 1 })
                    )

                    // /parley prefix <prefix> | /parley prefix off
                    .then(literal("prefix")
                        .executes { ctx ->
                            val prefix = ParleyConfig.instance.outgoingTranslatePrefix.ifBlank { "off" }
                            ctx.source.sendFeedback(Component.literal("§b[Parley]§r Outgoing translation prefix: §e$prefix§b."))
                            1
                        }
                        .then(literal("off").executes { ctx ->
                            ParleyConfig.instance.outgoingTranslatePrefix = ""
                            ParleyConfig.save()
                            ctx.source.sendFeedback(Component.literal("§b[Parley]§r Outgoing translation prefix disabled."))
                            1
                        })
                        .then(argument("value", StringArgumentType.greedyString())
                            .executes { ctx ->
                                val prefix = StringArgumentType.getString(ctx, "value").trim()
                                if (prefix.isEmpty() || prefix.startsWith("/")) {
                                    ctx.source.sendFeedback(Component.literal("§c[Parley] Use a short non-command prefix, such as §e>§c or §e!!§c."))
                                    return@executes 0
                                }
                                ParleyConfig.instance.outgoingTranslatePrefix = prefix.take(8)
                                ParleyConfig.save()
                                ctx.source.sendFeedback(Component.literal("§b[Parley]§r Outgoing translation prefix set to §e${prefix.take(8)}§b."))
                                1
                            }
                        )
                    )

                    // /parley outgoing <code|same> — choose the language sent by the prefix.
                    .then(literal("outgoing")
                        .executes { ctx ->
                            val cfg = ParleyConfig.instance
                            val language = cfg.outgoingTargetLanguage.ifBlank { "same as ${cfg.targetLanguage}" }
                            ctx.source.sendFeedback(Component.literal("§b[Parley]§r Outgoing language: §e$language§b."))
                            1
                        }
                        .then(literal("same").executes { ctx ->
                            ParleyConfig.instance.outgoingTargetLanguage = ""
                            ParleyConfig.save()
                            ctx.source.sendFeedback(Component.literal("§b[Parley]§r Outgoing language now follows the reading language."))
                            1
                        })
                        .then(argument("code", StringArgumentType.word())
                            .executes { ctx ->
                                val requested = StringArgumentType.getString(ctx, "code")
                                val code = Languages.canonicalCode(requested)
                                if (code == null) {
                                    ctx.source.sendFeedback(Component.literal("§c[Parley] Unknown language §e$requested§c. Use §f/parley languages <filter>§c."))
                                    return@executes 0
                                }
                                ParleyConfig.instance.outgoingTargetLanguage = code
                                ParleyConfig.save()
                                TranslationManager.clearCache()
                                ctx.source.sendFeedback(Component.literal("§b[Parley]§r Outgoing language set to §e${code.uppercase()}§b."))
                                1
                            }
                        )
                    )

                    // /parley server [on|off] — control Parley for the current multiplayer server.
                    .then(literal("server")
                        .executes { ctx ->
                            sendCurrentServerStatus(ctx.source)
                            1
                        }
                        .then(literal("on").executes { ctx ->
                            setCurrentServerEnabled(ctx.source, true)
                        })
                        .then(literal("off").executes { ctx ->
                            setCurrentServerEnabled(ctx.source, false)
                        })
                    )

                    // /parley lang <code>  — set target language, e.g. /parley lang ja
                    .then(literal("lang")
                        .then(argument("code", StringArgumentType.word())
                            .executes { ctx ->
                                val requested = StringArgumentType.getString(ctx, "code")
                                val code = Languages.canonicalCode(requested)
                                if (code == null) {
                                    ctx.source.sendFeedback(Component.literal(
                                        "§c[Parley] Unknown language §e$requested§c. Use §f/parley languages <filter>§c to find a code."
                                    ))
                                    return@executes 0
                                }
                                ParleyConfig.instance.targetLanguage = code
                                ParleyConfig.save()
                                TranslationManager.clearCache()
                                ctx.source.sendFeedback(Component.literal(
                                    "§b[Parley] Target language set to §e${code.uppercase()}§b. Cache cleared."
                                ))
                                1
                            }
                        )
                    )

                    // /parley provider <name>  — switch provider: google | deepl | libre
                    .then(literal("provider")
                        .then(argument("name", StringArgumentType.word())
                            .executes { ctx ->
                                val name = StringArgumentType.getString(ctx, "name").trim().uppercase()
                                val provider = when (name) {
                                    "GOOGLE", "GOOGLETRANSLATE" -> ParleyConfig.ProviderType.GOOGLE
                                    "DEEPL"                     -> ParleyConfig.ProviderType.DEEPL
                                    "LIBRE", "LIBRETRANSLATE"   -> ParleyConfig.ProviderType.LIBRE_TRANSLATE
                                    else -> {
                                        ctx.source.sendFeedback(Component.literal(
                                            "§c[Parley] Unknown provider §e$name§c. Use: google, deepl, libre"
                                        ))
                                        return@executes 0
                                    }
                                }
                                ParleyConfig.instance.provider = provider
                                ParleyConfig.save()
                                TranslationManager.clearCache()
                                ctx.source.sendFeedback(Component.literal(
                                    "§b[Parley] Provider set to §e${provider.name}§b."
                                ))
                                1
                            }
                        )
                    )

                    // /parley player <name>
                    .then(literal("player")
                        .then(argument("name", StringArgumentType.word())
                            .executes { ctx ->
                                val name = StringArgumentType.getString(ctx, "name")
                                PlayerTranslateMemory.cycle(name)
                                val override = PlayerTranslateMemory.getOverride(name)
                                val msg = when (override) {
                                    PlayerTranslateMemory.PlayerOverride.ALWAYS  -> "§b[Parley] Always translating §e$name§b."
                                    PlayerTranslateMemory.PlayerOverride.NEVER   -> "§b[Parley] Ignoring translations from §e$name§b."
                                    PlayerTranslateMemory.PlayerOverride.DEFAULT -> "§b[Parley] Reset translation for §e$name§b."
                                }
                                ctx.source.sendFeedback(Component.literal(msg))
                                1
                            }
                        )
                    )

                    // /parley cache clear
                    .then(literal("cache")
                        .then(literal("clear").executes { ctx ->
                            TranslationManager.clearCache()
                            ctx.source.sendFeedback(Component.literal("§7[Parley] Cache cleared."))
                            1
                        })
                    )

                    // /parley languages [filter]  — list all language codes, optionally filtered
                    .then(literal("languages")
                        .executes { ctx ->
                            sendLanguageList(ctx.source, "")
                            1
                        }
                        .then(argument("filter", StringArgumentType.greedyString())
                            .executes { ctx ->
                                val filter = StringArgumentType.getString(ctx, "filter")
                                sendLanguageList(ctx.source, filter)
                                1
                            }
                        )
                    )

                    // /parley test  — verify the configured provider can reach the translation API
                    .then(literal("test").executes { ctx ->
                        val cfg = ParleyConfig.instance
                        TranslationManager.configurationProblem()?.let { problem ->
                            ctx.source.sendFeedback(Component.literal("§c[Parley] $problem"))
                            return@executes 0
                        }
                        ctx.source.sendFeedback(Component.literal(
                            "§7[Parley] Testing ${cfg.provider.name} → ${cfg.targetLanguage.uppercase()}…"
                        ))
                        TranslationManager.forceTranslate(
                            rawText = "Hello, world!",
                            onResult = { result ->
                                ctx.source.sendFeedback(Component.literal(
                                    "§a[Parley] Provider OK §8— §r\"Hello, world!\" §8→§r ${result.translatedText}"
                                ))
                            },
                            onFailure = {
                                ctx.source.sendFeedback(Component.literal(
                                    "§c[Parley] Provider FAILED. Check network, provider, and API key settings."
                                ))
                            }
                        )
                        1
                    })

                    // /parley translate <text>  — translate text and send as a chat message in the target language
                    .then(literal("translate")
                        .then(argument("text", StringArgumentType.greedyString())
                            .executes { ctx ->
                                val text = StringArgumentType.getString(ctx, "text")
                                TranslationManager.configurationProblem()?.let { problem ->
                                    ctx.source.sendFeedback(Component.literal("§c[Parley] $problem"))
                                    return@executes 0
                                }
                                TranslationManager.forceTranslate(
                                    rawText = text,
                                    onResult = { result ->
                                        val player = Minecraft.getInstance().player
                                        if (player == null) {
                                            ctx.source.sendFeedback(Component.literal(
                                                "§c[Parley] Not in a world — cannot send chat."
                                            ))
                                            return@forceTranslate
                                        }
                                        val message = chatSafeMessage(result.translatedText)
                                        if (message.isEmpty()) {
                                            ctx.source.sendFeedback(Component.literal("§c[Parley] Translation produced no sendable text."))
                                            return@forceTranslate
                                        }
                                        player.connection.sendChat(message)
                                        ctx.source.sendFeedback(Component.literal("§a[Parley] Sent translated message."))
                                    },
                                    onFailure = {
                                        ctx.source.sendFeedback(Component.literal(
                                            "§c[Parley] Translation failed. Check network or provider settings."
                                        ))
                                    }
                                )
                                1
                            }
                        )
                    )
            )
        }
    }

    private fun sendLanguageList(
        source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource,
        filter: String
    ) {
        val matches = Languages.search(filter)
        val current = ParleyConfig.instance.targetLanguage.lowercase()

        if (matches.isEmpty()) {
            source.sendFeedback(Component.literal(
                "§c[Parley] No languages match \"$filter\"."
            ))
            return
        }

        val header = if (filter.isBlank())
            "§b[Parley]§r §7Supported languages (${matches.size}) — use §f/parley lang <code>§7 to set:"
        else
            "§b[Parley]§r §7Languages matching \"§f$filter§7\" (${matches.size}):"
        source.sendFeedback(Component.literal(header))

        // Three columns per line keeps the chat tidy.
        matches.chunked(3).forEach { row ->
            val line = row.joinToString("   §8|§r   ") { (code, name) ->
                val codeFmt = if (code.equals(current, ignoreCase = true)) "§a§l$code§r" else "§e$code§r"
                "$codeFmt §7- §f$name"
            }
            source.sendFeedback(Component.literal(line))
        }
    }

    private fun chatSafeMessage(text: String): String {
        val clean = text
            .replace(Regex("(?i)§[0-9a-fk-or]"), "")
            .replace(Regex("[\\u0000-\\u001F\\u007F]+"), " ")
            .trim()
        if (clean.codePointCount(0, clean.length) <= MAX_CHAT_CODE_POINTS) return clean

        // Keep the truncation marker inside the server's 256-code-point limit.
        val end = clean.offsetByCodePoints(0, MAX_CHAT_CODE_POINTS - 1)
        return clean.substring(0, end).trimEnd() + "…"
    }

    private const val MAX_CHAT_CODE_POINTS = 256

    private fun sendCurrentServerStatus(source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource) {
        val server = currentServerAddress()
        if (server == null) {
            source.sendFeedback(Component.literal("§c[Parley] Join a multiplayer server first."))
            return
        }

        val cfg = ParleyConfig.instance
        val state = when {
            server in cfg.disabledServers -> "§cdisabled"
            cfg.enabledOnAllServers -> "§aenabled"
            server in cfg.enabledServers -> "§aenabled"
            else -> "§cdisabled"
        }
        source.sendFeedback(Component.literal("§b[Parley]§r $server: $state§r. Use §f/parley server on|off§r to change it."))
    }

    private fun setCurrentServerEnabled(
        source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource,
        enabled: Boolean
    ): Int {
        val server = currentServerAddress()
        if (server == null) {
            source.sendFeedback(Component.literal("§c[Parley] Join a multiplayer server first."))
            return 0
        }

        val cfg = ParleyConfig.instance
        cfg.disabledServers.removeAll { it.equals(server, ignoreCase = true) }
        cfg.enabledServers.removeAll { it.equals(server, ignoreCase = true) }
        if (enabled) cfg.enabledServers.add(server) else cfg.disabledServers.add(server)
        ParleyConfig.save()

        val state = if (enabled) "§aenabled" else "§cdisabled"
        source.sendFeedback(Component.literal("§b[Parley]§r $server is now $state§r."))
        return 1
    }

    private fun currentServerAddress(): String? = Minecraft.getInstance().getCurrentServer()?.ip
        ?.trim()
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() }

    private fun toggleMessageType(
        source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource,
        systemMessages: Boolean
    ): Int {
        val cfg = ParleyConfig.instance
        val enabled = if (systemMessages) !cfg.translateSystemMessages else !cfg.translatePlayerChat
        return setMessageType(source, systemMessages, enabled)
    }

    private fun setMessageType(
        source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource,
        systemMessages: Boolean,
        enabled: Boolean
    ): Int {
        val cfg = ParleyConfig.instance
        if (systemMessages) cfg.translateSystemMessages = enabled else cfg.translatePlayerChat = enabled
        ParleyConfig.save()
        val type = if (systemMessages) "System-message" else "Player-message"
        val state = if (enabled) "§aenabled" else "§cdisabled"
        source.sendFeedback(Component.literal("§b[Parley]§r $type translation $state§b."))
        return 1
    }

    private fun sendMessageTypeStatus(
        source: net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource,
        systemMessages: Boolean
    ) {
        val enabled = if (systemMessages) ParleyConfig.instance.translateSystemMessages else ParleyConfig.instance.translatePlayerChat
        val type = if (systemMessages) "System-message" else "Player-message"
        val state = if (enabled) "§aon" else "§coff"
        source.sendFeedback(Component.literal("§b[Parley]§r $type translation is $state§b."))
    }
}
