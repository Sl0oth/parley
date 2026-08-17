package slooth.parley.translation

/**
 * Supported BCP-47 language codes for Google Translate.
 * Pair = (code, English display name). Used by `/parley languages` and `/parley lang`.
 */
object Languages {

    val ALL: List<Pair<String, String>> = listOf(
        "af" to "Afrikaans",
        "sq" to "Albanian",
        "am" to "Amharic",
        "ar" to "Arabic",
        "hy" to "Armenian",
        "az" to "Azerbaijani",
        "eu" to "Basque",
        "be" to "Belarusian",
        "bn" to "Bengali",
        "bs" to "Bosnian",
        "bg" to "Bulgarian",
        "ca" to "Catalan",
        "ceb" to "Cebuano",
        "zh" to "Chinese (Simplified)",
        "zh-TW" to "Chinese (Traditional)",
        "co" to "Corsican",
        "hr" to "Croatian",
        "cs" to "Czech",
        "da" to "Danish",
        "nl" to "Dutch",
        "en" to "English",
        "eo" to "Esperanto",
        "et" to "Estonian",
        "fi" to "Finnish",
        "fr" to "French",
        "fy" to "Frisian",
        "gl" to "Galician",
        "ka" to "Georgian",
        "de" to "German",
        "el" to "Greek",
        "gu" to "Gujarati",
        "ht" to "Haitian Creole",
        "ha" to "Hausa",
        "haw" to "Hawaiian",
        "he" to "Hebrew",
        "hi" to "Hindi",
        "hmn" to "Hmong",
        "hu" to "Hungarian",
        "is" to "Icelandic",
        "ig" to "Igbo",
        "id" to "Indonesian",
        "ga" to "Irish",
        "it" to "Italian",
        "ja" to "Japanese",
        "jv" to "Javanese",
        "kn" to "Kannada",
        "kk" to "Kazakh",
        "km" to "Khmer",
        "rw" to "Kinyarwanda",
        "ko" to "Korean",
        "ku" to "Kurdish",
        "ky" to "Kyrgyz",
        "lo" to "Lao",
        "la" to "Latin",
        "lv" to "Latvian",
        "lt" to "Lithuanian",
        "lb" to "Luxembourgish",
        "mk" to "Macedonian",
        "mg" to "Malagasy",
        "ms" to "Malay",
        "ml" to "Malayalam",
        "mt" to "Maltese",
        "mi" to "Maori",
        "mr" to "Marathi",
        "mn" to "Mongolian",
        "my" to "Myanmar (Burmese)",
        "ne" to "Nepali",
        "no" to "Norwegian",
        "ny" to "Nyanja (Chichewa)",
        "or" to "Odia (Oriya)",
        "ps" to "Pashto",
        "fa" to "Persian",
        "pl" to "Polish",
        "pt" to "Portuguese",
        "pa" to "Punjabi",
        "ro" to "Romanian",
        "ru" to "Russian",
        "sm" to "Samoan",
        "gd" to "Scots Gaelic",
        "sr" to "Serbian",
        "st" to "Sesotho",
        "sn" to "Shona",
        "sd" to "Sindhi",
        "si" to "Sinhala",
        "sk" to "Slovak",
        "sl" to "Slovenian",
        "so" to "Somali",
        "es" to "Spanish",
        "su" to "Sundanese",
        "sw" to "Swahili",
        "sv" to "Swedish",
        "tl" to "Tagalog (Filipino)",
        "tg" to "Tajik",
        "ta" to "Tamil",
        "tt" to "Tatar",
        "te" to "Telugu",
        "th" to "Thai",
        "tr" to "Turkish",
        "tk" to "Turkmen",
        "uk" to "Ukrainian",
        "ur" to "Urdu",
        "ug" to "Uyghur",
        "uz" to "Uzbek",
        "vi" to "Vietnamese",
        "cy" to "Welsh",
        "xh" to "Xhosa",
        "yi" to "Yiddish",
        "yo" to "Yoruba",
        "zu" to "Zulu",
    )

    /** Return the human-readable name for a code, or the code itself if unknown. */
    fun nameOf(code: String): String =
        ALL.firstOrNull { it.first.equals(code, ignoreCase = true) }?.second ?: code

    /** Return the canonical supported code, or null when a provider cannot be asked for it. */
    fun canonicalCode(code: String): String? =
        ALL.firstOrNull { it.first.equals(code.trim(), ignoreCase = true) }?.first

    /** Search by code or name fragment. Empty query returns the full list. */
    fun search(query: String): List<Pair<String, String>> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return ALL
        return ALL.filter { (code, name) ->
            code.lowercase().contains(q) || name.lowercase().contains(q)
        }
    }
}
