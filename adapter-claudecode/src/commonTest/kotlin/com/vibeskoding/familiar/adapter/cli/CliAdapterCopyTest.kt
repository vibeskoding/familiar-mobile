package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.host.agent.AdapterCopy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CliAdapterCopyTest {
    private val copy: AdapterCopy = CliAdapterCopy

    @Test
    fun theWorksWithLabelIsPlainText() {
        assertEquals("Works with Claude Code", copy.worksWithLabel)
    }

    @Test
    fun theLabelCarriesNoLogoGlyphOrControlCharacter() {
        assertTrue(copy.worksWithLabel.all { it.code in PRINTABLE_ASCII }, "ASCII text only")
    }

    private companion object {
        val PRINTABLE_ASCII = 0x20..0x7E
    }
}
