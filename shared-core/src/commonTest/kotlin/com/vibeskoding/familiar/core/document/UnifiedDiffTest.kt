package com.vibeskoding.familiar.core.document

import kotlin.test.Test
import kotlin.test.assertEquals

class UnifiedDiffTest {
    private fun diff(old: String, new: String) = unifiedDiff(old, new, "theirs", "mine").lines().drop(2).dropLast(1)

    @Test
    fun equalTextsHaveNoDifference() {
        assertEquals("", unifiedDiff("a\nb", "a\nb", "theirs", "mine"))
        assertEquals("", unifiedDiff("", "", "theirs", "mine"))
    }

    @Test
    fun oneChangedLineShowsBothVersions() {
        val text = unifiedDiff("a\nb\nc", "a\nx\nc", "theirs", "mine")
        val expected = """
            |--- theirs
            |+++ mine
            |@@ -1,3 +1,3 @@
            | a
            |-b
            |+x
            | c
            |
        """.trimMargin()
        assertEquals(expected, text)
    }

    @Test
    fun changesFarApartGetTheirOwnHunks() {
        val old = List(20) { "line $it" }
        val new = old.toMutableList().apply {
            set(0, "first")
            removeAt(19)
        }
        val hunks = diff(old.joinToString("\n"), new.joinToString("\n")).filter { it.startsWith("@@") }
        assertEquals(listOf("@@ -1,4 +1,4 @@", "@@ -17,4 +17,3 @@"), hunks)
    }

    @Test
    fun changesWhoseContextTouchesShareOneHunk() {
        val old = List(9) { "line $it" }
        val new = old.toMutableList().apply {
            set(1, "x")
            set(7, "y")
        }
        assertEquals(1, diff(old.joinToString("\n"), new.joinToString("\n")).count { it.startsWith("@@") })
    }

    @Test
    fun insertedAndRemovedLinesAreCounted() {
        assertEquals(listOf("@@ -1,1 +1,2 @@", " a", "+b"), diff("a", "a\nb"))
        assertEquals(listOf("@@ -1,2 +1,1 @@", " a", "-b"), diff("a\nb", "a"))
    }
}
