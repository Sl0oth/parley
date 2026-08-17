package slooth.parley

import slooth.parley.chat.ChatTranslationHandler
import slooth.parley.chat.OutgoingTranslationHandler
import slooth.parley.chat.PlayerTranslateMemory
import slooth.parley.command.ParleyCommand
import slooth.parley.config.ParleyConfig
import slooth.parley.translation.TranslationManager
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.api.EnvType
import net.fabricmc.api.Environment
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.network.chat.Component
import com.mojang.blaze3d.platform.InputConstants
import org.lwjgl.glfw.GLFW

@Environment(EnvType.CLIENT)
class ParleyClient : ClientModInitializer {

    companion object {
        lateinit var toggleKey: KeyMapping
        lateinit var clearCacheKey: KeyMapping
    }

    override fun onInitializeClient() {
        ParleyConfig.load()
        PlayerTranslateMemory.load()

        ChatTranslationHandler.register()
        OutgoingTranslationHandler.register()
        ParleyCommand.register()

        toggleKey = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.parley.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.MISC)
        )
        clearCacheKey = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.parley.clear_cache", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.MISC)
        )

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (toggleKey.consumeClick()) {
                ParleyConfig.instance.enabled = !ParleyConfig.instance.enabled
                ParleyConfig.save()
                val status = if (ParleyConfig.instance.enabled) "§aParley enabled" else "§cParley disabled"
                client.gui.getChat().addClientSystemMessage(Component.literal("[Parley] $status"))
            }
            while (clearCacheKey.consumeClick()) {
                TranslationManager.clearCache()
                client.gui.getChat().addClientSystemMessage(Component.literal("§7[Parley] Translation cache cleared."))
            }
        }
    }
}
