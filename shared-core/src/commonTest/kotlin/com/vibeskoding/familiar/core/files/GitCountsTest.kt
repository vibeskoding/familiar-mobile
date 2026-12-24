package com.vibeskoding.familiar.core.files

import kotlin.test.Test
import kotlin.test.assertEquals

private const val TAB = "\t"

private fun records(vararg records: String) = records.joinToString("") { "$it\u0000" }

class GitCountsTest {
    @Test
    fun everyFileHasItsSize() {
        val output = records(
            "3\t1\tsrc/a b.kt",
            "-\t-\tlogo.png",
            "0${TAB}0${TAB}你\n好.txt",
            "2${TAB}0${TAB}with${TAB}tab",
        )
        assertEquals(
            mapOf(
                "src/a b.kt" to ChangeSize.Lines(3, 1),
                "logo.png" to ChangeSize.Binary,
                "你\n好.txt" to ChangeSize.Lines(0, 0),
                "with\ttab" to ChangeSize.Lines(2, 0),
            ),
            parseGitCounts(output),
        )
    }

    @Test
    fun aRenamedFileCountsUnderItsNewName() {
        val output = records("1\t2\t", "old.txt", "new.txt", "4\t0\tnext.txt")
        assertEquals(
            mapOf("new.txt" to ChangeSize.Lines(1, 2), "next.txt" to ChangeSize.Lines(4, 0)),
            parseGitCounts(output),
        )
    }

    @Test
    fun aCutRecordIsNotCounted() {
        val whole = records("1\t0\ta")
        listOf("2\t0\tb", "2\t0\t", "2", records("2\t0\t"), records("2\t0\t", "old") + "ne").forEach { cut ->
            assertEquals(mapOf<String, ChangeSize>("a" to ChangeSize.Lines(1, 0)), parseGitCounts(whole + cut), cut)
        }
        assertEquals(emptyMap(), parseGitCounts(""))
    }

    @Test
    fun aStrangeRecordIsSkipped() {
        val output = records("x\t1\ta", "1\tb", "", "-\t1\tc", "99999999999\t1\td", "1\t1\te")
        assertEquals(mapOf<String, ChangeSize>("e" to ChangeSize.Lines(1, 1)), parseGitCounts(output))
    }

    @Test
    fun aFileInConflictKeepsItsLargestSize() {
        val lines = ChangeSize.Lines(5, 1)
        assertEquals(mapOf<String, ChangeSize>("a" to lines), parseGitCounts(records("0\t0\ta", "5\t1\ta")))
        assertEquals(mapOf<String, ChangeSize>("a" to lines), parseGitCounts(records("5\t1\ta", "0\t0\ta")))
    }
}
