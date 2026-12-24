package com.vibeskoding.familiar.core.organise

import com.vibeskoding.familiar.core.session.SessionRow
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** On the JVM, because only a platform can take letters apart. */
class SessionSearchTest {
    private val row = SessionRow(name = "Réparer le Parseur", title = "first prompt", cwd = "/srv/work/Straße-app/")

    private fun search(query: String) = SessionSearch(query) { Normalizer.normalize(it, Normalizer.Form.NFD) }

    @Test
    fun everyWordMustBeInTheNameOrTheFolder() {
        listOf("repar", "PARSEUR réparer", "  strasse  parseur ", "app", "", " \n").forEach {
            assertTrue(search(it).matches(row), it)
        }
        listOf("parser", "repar lib", "work", "first", "a".repeat(100_000)).forEach {
            assertFalse(search(it).matches(row), it.take(20))
        }
    }

    @Test
    fun aSessionWithoutANameIsFoundByItsFirstPrompt() {
        assertTrue(search("first").matches(row.copy(name = " \u200B")))
        assertFalse(search("x").matches(SessionRow()))
        assertTrue(search("").matchesAll)
    }

    @Test
    fun theMatchedPartsAreTheOnesOfTheTextAsItIsWritten() {
        assertEquals(listOf(0..4, 11..13), search("repar par").rangesIn("Réparer le Parseur"))
        assertEquals(listOf(4..4), search("ss").rangesIn("Straße"))
        assertEquals(listOf(0..1, 3..4), search("re pa").rangesIn("Re\u0301pa"))
        assertEquals(listOf(3..4), search("😀").rangesIn("ab 😀"))
        assertEquals(emptyList(), search("x").rangesIn("ab"))
        assertEquals(emptyList(), search("").rangesIn("ab"))
        assertEquals(listOf(0..3), search("aa").rangesIn("aaaa"))
    }
}
