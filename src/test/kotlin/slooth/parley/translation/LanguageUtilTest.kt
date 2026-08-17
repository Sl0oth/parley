package slooth.parley.translation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanguageUtilTest {

    @Test
    fun `formatting and control codes are removed without losing unicode text`() {
        assertEquals("こんにちは world", LanguageUtil.cleanForTranslation("§aこんにちは\nworld\u0000"))
    }

    @Test
    fun `only non-language messages are filtered`() {
        assertTrue(LanguageUtil.isNonLanguageMessage("1234! 🌐"))
        assertTrue(LanguageUtil.isNonLanguageMessage("https://example.com"))
        assertFalse(LanguageUtil.isNonLanguageMessage("hola amigos"))
        assertFalse(LanguageUtil.isNonLanguageMessage("こんにちは"))
    }
}
