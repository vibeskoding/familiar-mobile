package com.vibeskoding.familiar.core.text

import com.vibeskoding.familiar.core.result.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals

class ShellQuoteTest {
    @Test
    fun textsBecomeOneWord() {
        assertEquals(Outcome.Success("''"), shellQuote(""))
        assertEquals(Outcome.Success("'a b'"), shellQuote("a b"))
        val hostile = """$(id) `id` "x" ; & \ ${'$'}HOME *"""
        assertEquals(Outcome.Success("'$hostile'"), shellQuote(hostile))
        assertEquals(Outcome.Success("'a\nb'"), shellQuote("a\nb"))
        assertEquals(Outcome.Success("'-rf'"), shellQuote("-rf"))
    }

    @Test
    fun aSingleQuoteCannotEndTheWord() {
        assertEquals(Outcome.Success("'it'\\''s'"), shellQuote("it's"))
        assertEquals(Outcome.Success("''\\'''\\'''"), shellQuote("''"))
    }

    @Test
    fun nulIsRefused() = assertEquals(Outcome.Failure(ShellQuoteError.HoldsNul), shellQuote("a\u0000b"))
}
