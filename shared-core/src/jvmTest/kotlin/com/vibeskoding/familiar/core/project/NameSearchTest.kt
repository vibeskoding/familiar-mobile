package com.vibeskoding.familiar.core.project

import java.text.Normalizer
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NameSearchTest {
    private val locale = Locale.getDefault()

    @AfterTest
    fun restoreLocale() = Locale.setDefault(locale)

    private fun search(query: String) = NameSearch(query) { Normalizer.normalize(it, Normalizer.Form.NFD) }

    @Test
    fun caseAndAccentsDoNotCount() {
        assertTrue(search("istanbul").isIn("İstanbul"))
        assertTrue(search("İSTANBUL").isIn("istanbul-app"))
        assertTrue(search("strasse").isIn("Straße"))
        assertTrue(search("STRASSE").isIn("straße"))
        assertTrue(search("caf\u00E9").isIn("Cafe\u0301"))
        assertTrue(search("cafe").isIn("CAF\u00C9"))
        assertTrue(search("日本").isIn("私の日本語"))
    }

    @Test
    fun aTurkishPhoneFindsTheSame() {
        Locale.setDefault(Locale.forLanguageTag("tr"))
        assertTrue(search("I").isIn("ı"))
        assertTrue(search("ı").isIn("I"))
        assertTrue(search("title").isIn("TITLE"))
    }

    @Test
    fun aNameIsMatchedInOnePieceAndAProjectWithGaps() {
        assertFalse(search("fmob").isIn("familiar-mobile"))
        assertTrue(search("fmob").isSpreadIn("/w/familiar-mobile"))
        assertFalse(search("bomf").isSpreadIn("/w/familiar-mobile"))
        assertFalse(search("x").isIn("familiar"))
    }

    @Test
    fun anEmptyQueryFindsEverything() {
        assertTrue(search("  ").matchesAll)
        assertTrue(search("").isIn(""))
        assertTrue(search("").isSpreadIn("anything"))
        assertFalse(search("a").isIn(""))
    }
}
