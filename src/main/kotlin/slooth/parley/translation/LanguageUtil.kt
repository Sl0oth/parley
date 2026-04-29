package slooth.parley.translation

object LanguageUtil {

    fun isLikelyLatin(text: String): Boolean {
        if (text.isBlank()) return true
        val stripped = stripMinecraftFormatting(text).trim()
        if (stripped.isEmpty()) return true
        val latinCount = stripped.count { c ->
            Character.UnicodeBlock.of(c).let { block ->
                block == Character.UnicodeBlock.BASIC_LATIN ||
                block == Character.UnicodeBlock.LATIN_1_SUPPLEMENT ||
                block == Character.UnicodeBlock.LATIN_EXTENDED_A ||
                block == Character.UnicodeBlock.LATIN_EXTENDED_B
            }
        }
        return (latinCount.toFloat() / stripped.length) > 0.80f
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
        text.replace(Regex("§[0-9a-fk-or]"), "")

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
