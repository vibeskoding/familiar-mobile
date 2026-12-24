package com.vibeskoding.familiar.app.adapter.ssh

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val LINE_FEED = Char(10).toString()

class LineSplitterTest {
    private val lines = LineSplitter(maxLineBytes = 8)

    private fun add(text: String) = lines.add(text.encodeToByteArray())

    @Test
    fun linesAreCutWhereTheyEndHoweverTheyArrive() {
        assertEquals(emptyList(), add("one"))
        assertEquals(listOf("one", "", "two"), add("~~two~thr".replace("~", LINE_FEED)))
        assertEquals("thr", lines.rest())
        assertNull(lines.rest())
    }

    @Test
    fun aCharacterSplitBetweenTwoReadsStaysWhole() {
        val bytes = "\uD83D\uDC4B\n".encodeToByteArray()
        assertEquals(emptyList(), lines.add(bytes.copyOf(2)))
        assertEquals(listOf("\uD83D\uDC4B"), lines.add(bytes.copyOfRange(2, bytes.size)))
    }

    @Test
    fun onlyAnOpenLineOverTheLimitOverflows() {
        add("12345678")
        assertFalse(lines.overflowed)
        add("9")
        assertTrue(lines.overflowed)
    }
}
