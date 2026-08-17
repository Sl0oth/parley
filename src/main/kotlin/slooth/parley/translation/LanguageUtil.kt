package slooth.parley.translation

object LanguageUtil {

    /** Remove chat control characters while preserving normal Unicode text and spacing. */
    fun cleanForTranslation(text: String): String =
        stripMinecraftFormatting(text)
            .replace(Regex("[\\u0000-\\u001F&&[^\\n\\t]]"), "")
            .replace(Regex("[\\n\\t]+"), " ")
            .trim()

    /** Emoji, numbers, punctuation, and links do not benefit from language translation. */
    fun isNonLanguageMessage(text: String): Boolean {
        val clean = cleanForTranslation(text)
        return clean.isEmpty() || clean.startsWith("http://", true) || clean.startsWith("https://", true) ||
            clean.none { Character.isLetter(it) }
    }

    fun hasNonLatinScript(text: String): Boolean {
        return text.any { c ->
            val block = Character.UnicodeBlock.of(c)
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B ||
            block == Character.UnicodeBlock.HIRAGANA ||
            block == Character.UnicodeBlock.KATAKANA ||
            block == Character.UnicodeBlock.HANGUL_SYLLABLES ||
            block == Character.UnicodeBlock.CYRILLIC ||
            block == Character.UnicodeBlock.ARABIC ||
            block == Character.UnicodeBlock.THAI ||
            block == Character.UnicodeBlock.GREEK
        }
    }

    fun stripMinecraftFormatting(text: String): String =
        text.replace(Regex("(?i)§[0-9a-fk-or]"), "")

    fun getScriptHint(text: String): String {
        return when {
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS } -> "CJK"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.HIRAGANA } -> "JA"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.KATAKANA } -> "JA"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.HANGUL_SYLLABLES } -> "KO"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.CYRILLIC } -> "CYRILLIC"
            text.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.ARABIC } -> "ARABIC"
            else -> "LATIN"
        }
    }
}
