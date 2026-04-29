package slooth.parley.config

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Vanilla-only fallback shown when Cloth Config isn't installed or its API doesn't match.
 * Uses widgets only — no custom render override (the 26.x rendering pipeline uses
 * GuiGraphicsExtractor and a render-state extraction model, so widgets are the safe path).
 */
class ParleyFallbackScreen(private val parent: Screen) :
    Screen(Component.literal("Parley — Settings unavailable")) {

    override fun init() {
        val cx = width / 2
        val titleY = height / 4

        addRenderableWidget(
            StringWidget(0, titleY, width, 12, title, font)
        )
        addRenderableWidget(
            StringWidget(
                0, titleY + 24, width, 12,
                Component.literal("Install Cloth Config to use the Parley settings GUI."),
                font
            )
        )
        addRenderableWidget(
            StringWidget(
                0, titleY + 38, width, 12,
                Component.literal("All settings still work via /parley commands."),
                font
            )
        )

        addRenderableWidget(
            Button.builder(Component.literal("Open Modrinth: Cloth Config")) { _ ->
                ConfirmLinkScreen.confirmLinkNow(this, "https://modrinth.com/mod/cloth-config", true)
            }.bounds(cx - 150, height / 2 + 20, 300, 20).build()
        )
        addRenderableWidget(
            Button.builder(Component.literal("Back")) { _ ->
                Minecraft.getInstance().setScreen(parent)
            }.bounds(cx - 100, height / 2 + 50, 200, 20).build()
        )
    }
}
