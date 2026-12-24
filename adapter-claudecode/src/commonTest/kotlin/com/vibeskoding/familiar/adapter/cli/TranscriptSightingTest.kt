package com.vibeskoding.familiar.adapter.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TranscriptSightingTest {
    @Test
    fun theColumnsOfEveryListingAreRead() {
        val path = "/home/a b/.claude/projects/-w/s.jsonl"
        val linux = "1234567 -rw------- 1 1000 1000 98304 Dec 24 22:11 $path"
        val mac = "  1234567 -rw-------@ 1 501  20  98304 Jun  4  2025 $path"
        for (line in listOf(linux, mac)) {
            assertEquals(TranscriptSighting(path, "1234567", 98_304L), transcriptSighting(line))
        }
    }

    @Test
    fun anythingElseIsNoTranscript() {
        val listed = "12 -rw------- 1 1000 1000 5 Dec 24 22:11 "
        for (line in listOf("", "none", listed, "${listed}relative/s.jsonl", "x$listed/s.jsonl")) {
            assertNull(transcriptSighting(line))
        }
        assertNull(transcriptSighting("12 -rw------- 1 0 0 99999999999999999999 Dec 24 22:11 /s.jsonl"))
    }
}
