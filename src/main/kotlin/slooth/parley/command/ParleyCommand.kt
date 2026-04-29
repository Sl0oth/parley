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
                            "§b[Parley]§r $status §8| §7Provider: ${cfg.provider.name} | Target: ${cfg.targetLanguage} | Cache: ${TranslationManager.cache.size()}/${cfg.cacheSize}"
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

                    // /parley lang <code>  — set target language, e.g. /parley lang ja
                    .then(literal("lang")
                        .then(argument("code", StringArgumentType.word())
                            .executes { ctx ->
                                val code = StringArgumentType.getString(ctx, "code").trim().lowercase()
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
                                        // Strip §-codes; chat input rejects unsafe characters.
                                        val message = result.translatedText
                                            .replace(Regex("§[0-9a-fk-or]"), "")
                                            .take(256)
                                        player.connection.sendChat(message)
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
}
