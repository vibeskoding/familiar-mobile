package com.vibeskoding.familiar.core.document

import kotlin.test.Test
import kotlin.test.assertEquals

class HexRowTest {
    private val bytes = byteArrayOf(0x41, 0, -1, 0x7E, 0x7F, 0x20)

    @Test
    fun aFullRow() = assertEquals(HexRow("41 00 ff 7e", "A..~"), HexRow.of(bytes, 0, 4))

    @Test
    fun theLastRowKeepsTheWidth() = assertEquals(HexRow("7f 20      ", ". "), HexRow.of(bytes, 4, 4))

    @Test
    fun nothingPastTheEnd() = assertEquals(HexRow("     ", ""), HexRow.of(bytes, 6, 2))

    @Test
    fun offsets() {
        assertEquals("00000010", HexRow.offsetText(16))
        assertEquals("280000000", HexRow.offsetText(10_737_418_240))
    }
}
