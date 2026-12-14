package dev.nikk.podhod

import dev.nikk.podhod.util.coachParagraphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachTextTest {

    @Test
    fun splitsIntoParagraphsAndDropsEmptyLines() {
        val raw = "Первый абзац.\n\nВторой абзац.\n   \nТретий."
        assertEquals(
            listOf("Первый абзац.", "Второй абзац.", "Третий."),
            coachParagraphs(raw)
        )
    }

    @Test
    fun removesSimpleMarkdown() {
        val raw = "# Итоги недели\n**Главное**: объём растёт.\n__Хорошо__\n- жим\n* тяга"
        assertEquals(
            listOf("Итоги недели", "Главное: объём растёт.", "Хорошо", "• жим", "• тяга"),
            coachParagraphs(raw)
        )
    }

    @Test
    fun handlesWindowsLineEndings() {
        val raw = "Строка один.\r\n\r\nСтрока два."
        assertEquals(listOf("Строка один.", "Строка два."), coachParagraphs(raw))
    }

    @Test
    fun blankInputGivesEmptyList() {
        assertTrue(coachParagraphs("").isEmpty())
        assertTrue(coachParagraphs("   \n\n ").isEmpty())
    }

    @Test
    fun keepsLongParagraphWhole() {
        val long = "Слово ".repeat(120).trim()
        assertEquals(listOf(long), coachParagraphs(long))
    }
}
