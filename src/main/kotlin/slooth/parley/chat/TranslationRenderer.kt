package slooth.parley.chat

import slooth.parley.config.ParleyConfig
import slooth.parley.translation.providers.TranslationProvider
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

object TranslationRenderer {

    /**
     * Injects a formatted translation line into the chat HUD directly below the original message.
     */
    fun injectTranslation(result: TranslationProvider.TranslationResult) {
        val cfg = ParleyConfig.instance
        val sourceLang = result.detectedSourceLang.uppercase()
        val targetLang = cfg.targetLanguage.uppercase()

        val indicator = buildIndicator(sourceLang, targetLang, result.confidence, cfg)
        val translatedLine = when (cfg.originalStyle) {
            ParleyConfig.OriginalStyle.INLINE ->
                "  $indicator ${cfg.translationColor}${result.translatedText}"
            ParleyConfig.OriginalStyle.APPEND ->
                "  $indicator ${cfg.translationColor}${result.translatedText}"
            ParleyConfig.OriginalStyle.REPLACE ->
                "$indicator ${cfg.translationColor}${result.translatedText}"
        }

        val text = Component.literal(translatedLine)
        Minecraft.getInstance().gui.getChat().addClientSystemMessage(text)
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
